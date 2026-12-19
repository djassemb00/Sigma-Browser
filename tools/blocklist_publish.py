#!/usr/bin/env python3
"""Server side of the signed blocklist: generate the key, sign a release, verify it.

The client half lives in the app (`core/data/.../BlocklistUpdater.kt`) and the
protocol is described in `docs/BLOCKLIST_AR.md`. This tool exists so that the one
step a person has to do — publishing — is a command with a verification pass,
not a sequence of `openssl` invocations copied from a document.

Commands
--------
    selftest                              end-to-end check with a throwaway key
    keygen   --out DIR                    create a keypair, show what to compile in
    sign     --rules FILE --key K.pem --version N [--out DIR]
    verify   --dir DIR --public-key P.pem

Trust rules this tool keeps
---------------------------
* The signature covers the **exact bytes** of `manifest.json`. Change one byte
  and verification fails; that is the whole point.
* A private key is never written inside the repository unless `--allow-in-repo`
  is passed explicitly, because a key in a Git history cannot be un-published.
* `verify` recomputes the list hash and size from `rules.txt` instead of
  believing the manifest, so a hand-edited manifest is caught.
"""
from __future__ import annotations

import argparse
import base64
import hashlib
import json
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
MANIFEST = "manifest.json"
SIGNATURE = "manifest.json.sig"
RULES = "rules.txt"
MAX_LIST_BYTES = 4 * 1024 * 1024


class ToolError(Exception):
    """A failure with a message a person can act on."""


def openssl(*args: str, stdin: bytes | None = None) -> bytes:
    binary = shutil.which("openssl")
    if binary is None:
        raise ToolError("openssl is not installed; it is required to sign or verify")
    result = subprocess.run(
        [binary, *args],
        input=stdin,
        capture_output=True,
        check=False,
    )
    if result.returncode != 0:
        detail = result.stderr.decode("utf-8", "replace").strip()
        raise ToolError(f"openssl {' '.join(args)} failed: {detail}")
    return result.stdout


def manifest_bytes(version: int, list_sha256: str, list_bytes: int) -> bytes:
    """Canonical JSON: fixed order, compact separators, one trailing newline.

    Deterministic on purpose — signing bytes that a JSON library might reorder
    is how a release ends up unverifiable.
    """
    payload = {
        "version": version,
        "list_sha256": list_sha256,
        "list_bytes": list_bytes,
    }
    return (json.dumps(payload, separators=(",", ":"), ensure_ascii=True) + "\n").encode("utf-8")


def public_key_to_build_value(public_pem: Path) -> str:
    """Base64 of the DER SubjectPublicKeyInfo — what `-PsigmaBlocklistKey` takes."""
    der = openssl("pkey", "-pubin", "-in", str(public_pem), "-outform", "DER")
    return base64.b64encode(der).decode("ascii")


def inside_repository(path: Path) -> bool:
    try:
        path.resolve().relative_to(ROOT)
    except ValueError:
        return False
    return True


def command_keygen(args: argparse.Namespace) -> int:
    out = Path(args.out).expanduser()
    out.mkdir(parents=True, exist_ok=True)
    private_key = out / "blocklist-private.pem"
    public_key = out / "blocklist-public.pem"
    if private_key.exists() and not args.force:
        raise ToolError(f"{private_key} already exists; pass --force to replace it")
    if inside_repository(private_key) and not args.allow_in_repo:
        raise ToolError(
            f"{private_key} is inside the repository. A private key in Git history cannot be "
            "removed later; choose a directory outside the project, or pass --allow-in-repo "
            "if you really mean it"
        )
    openssl("genrsa", "-out", str(private_key), "3072")
    openssl("rsa", "-in", str(private_key), "-pubout", "-out", str(public_key))
    print(f"private key: {private_key}   (keep it offline; never commit it)")
    print(f"public key : {public_key}")
    print()
    print("compile-time value for the app:")
    print(f"  -PsigmaBlocklistKey={public_key_to_build_value(public_key)}")
    return 0


def command_sign(args: argparse.Namespace) -> int:
    rules = Path(args.rules)
    key = Path(args.key)
    if not rules.is_file():
        raise ToolError(f"{rules} does not exist")
    if not key.is_file():
        raise ToolError(f"{key} does not exist (a private key is required to sign)")
    if args.version < 1:
        raise ToolError("--version must be at least 1: version 0 is rejected by the app")

    list_bytes = rules.read_bytes()
    if not list_bytes:
        raise ToolError(f"{rules} is empty")
    if len(list_bytes) > MAX_LIST_BYTES:
        raise ToolError(f"{rules} is {len(list_bytes)} bytes, over the {MAX_LIST_BYTES} cap")

    out = Path(args.out).expanduser()
    out.mkdir(parents=True, exist_ok=True)
    manifest = manifest_bytes(args.version, hashlib.sha256(list_bytes).hexdigest(), len(list_bytes))

    # Sign the file as written, then let verify read it back: signing one buffer
    # and shipping another is the classic way to publish an unverifiable release.
    (out / MANIFEST).write_bytes(manifest)
    signature = openssl("dgst", "-sha256", "-sign", str(key), str(out / MANIFEST))
    (out / SIGNATURE).write_text(base64.b64encode(signature).decode("ascii") + "\n", encoding="ascii")
    shutil.copyfile(rules, out / RULES)

    print(f"version {args.version}, {len(list_bytes)} bytes, sha256 {hashlib.sha256(list_bytes).hexdigest()[:16]}…")
    for name in (MANIFEST, SIGNATURE, RULES):
        print(f"  wrote {out / name}")
    print("\nverify before uploading:")
    print(f"  python3 tools/blocklist_publish.py verify --dir {out} --public-key <public.pem>")
    return 0


def command_verify(args: argparse.Namespace) -> int:
    directory = Path(args.dir).expanduser()
    public_key = Path(args.public_key)
    if not public_key.is_file():
        raise ToolError(f"{public_key} does not exist")

    manifest_path = directory / MANIFEST
    signature_path = directory / SIGNATURE
    rules_path = directory / RULES
    for path in (manifest_path, signature_path, rules_path):
        if not path.is_file():
            raise ToolError(f"{path} is missing")

    try:
        manifest = json.loads(manifest_path.read_text(encoding="utf-8"))
    except json.JSONDecodeError as error:
        raise ToolError(f"{MANIFEST} is not valid JSON: {error}") from error

    version = manifest.get("version")
    declared_hash = manifest.get("list_sha256")
    declared_bytes = manifest.get("list_bytes")
    if not isinstance(version, int) or version < 1:
        raise ToolError("manifest version must be an integer >= 1")
    if not isinstance(declared_hash, str) or len(declared_hash) != 64:
        raise ToolError("manifest list_sha256 must be 64 hex characters")
    if not isinstance(declared_bytes, int) or not 1 <= declared_bytes <= MAX_LIST_BYTES:
        raise ToolError("manifest list_bytes is out of range")

    list_bytes = rules_path.read_bytes()
    actual_hash = hashlib.sha256(list_bytes).hexdigest()
    if actual_hash != declared_hash.lower():
        raise ToolError(f"{RULES} does not match the manifest hash: {actual_hash} != {declared_hash}")
    if len(list_bytes) != declared_bytes:
        raise ToolError(f"{RULES} is {len(list_bytes)} bytes, the manifest says {declared_bytes}")

    signature_text = signature_path.read_text(encoding="ascii").strip()
    try:
        signature = base64.b64decode(signature_text, validate=True)
    except Exception as error:  # noqa: BLE001 - any decode failure is "not base64"
        raise ToolError(f"{SIGNATURE} is not base64: {error}") from error

    with tempfile.NamedTemporaryFile(suffix=".sig", delete=True) as handle:
        handle.write(signature)
        handle.flush()
        openssl(
            "dgst",
            "-sha256",
            "-verify",
            str(public_key),
            "-signature",
            handle.name,
            str(manifest_path),
        )

    rules_lines = sum(
        1 for line in list_bytes.decode("utf-8", "replace").splitlines()
        if line.strip() and not line.strip().startswith(("#", "!"))
    )
    if rules_lines == 0:
        raise ToolError(f"{RULES} has no usable rule line")

    print(f"OK version {version}, {rules_lines} rules, {declared_bytes} bytes, signature valid for {public_key.name}")
    return 0


def command_selftest(_: argparse.Namespace) -> int:
    """Full round trip with a throwaway key: sign, verify, then try to cheat."""
    with tempfile.TemporaryDirectory() as temporary:
        workspace = Path(temporary)
        keys = workspace / "keys"
        command_keygen_to(argparse.Namespace(out=str(keys)))
        public_key = keys / "blocklist-public.pem"
        private_key = keys / "blocklist-private.pem"

        rules = workspace / "rules.txt"
        rules.write_text("# sample\nads.example\ntracker.example\n", encoding="utf-8")

        signed = workspace / "signed"
        command_sign(
            argparse.Namespace(
                rules=str(rules),
                key=str(private_key),
                version=3,
                out=str(signed),
            ),
        )
        verify_args = argparse.Namespace(dir=str(signed), public_key=str(public_key))
        command_verify(verify_args)
        print("  ok  a well-signed release verifies")

        original_rules = (signed / RULES).read_bytes()
        (signed / RULES).write_bytes(original_rules + b"evil.example\n")
        expect_rejection(verify_args, "a tampered list")
        (signed / RULES).write_bytes(original_rules)

        original_manifest = (signed / MANIFEST).read_bytes()
        (signed / MANIFEST).write_bytes(original_manifest.replace(b'"version":3', b'"version":4'))
        expect_rejection(verify_args, "a tampered manifest")
        (signed / MANIFEST).write_bytes(original_manifest)

        other = workspace / "keys-other"
        command_keygen_to(argparse.Namespace(out=str(other)))
        expect_rejection(
            argparse.Namespace(dir=str(signed), public_key=str(other / "blocklist-public.pem")),
            "a signature from another key",
        )

        print("selftest passed: sign → verify → three ways of cheating all refused")
    return 0


def expect_rejection(verify_args: argparse.Namespace, what: str) -> None:
    """The tool must refuse; anything else means the check is not doing its job."""
    try:
        command_verify(verify_args)
    except ToolError:
        print(f"  ok  {what} rejected")
        return
    raise ToolError(f"{what} was accepted — the signature check is broken")


def command_keygen_to(args: argparse.Namespace) -> None:
    """Quiet keygen used by the selftest."""
    out = Path(args.out)
    out.mkdir(parents=True, exist_ok=True)
    private_key = out / "blocklist-private.pem"
    public_key = out / "blocklist-public.pem"
    openssl("genrsa", "-out", str(private_key), "3072")
    openssl("rsa", "-in", str(private_key), "-pubout", "-out", str(public_key))


def main() -> int:
    parser = argparse.ArgumentParser(description="Sign and verify a blocklist release")
    subparsers = parser.add_subparsers(dest="command", required=True)

    selftest = subparsers.add_parser("selftest", help="round trip with a throwaway key")
    selftest.set_defaults(func=command_selftest)

    keygen = subparsers.add_parser("keygen", help="create a signing keypair")
    keygen.add_argument("--out", required=True, help="directory for the keypair")
    keygen.add_argument("--force", action="store_true", help="replace an existing private key")
    keygen.add_argument("--allow-in-repo", action="store_true", help="allow a key inside the repository")
    keygen.set_defaults(func=command_keygen)

    sign = subparsers.add_parser("sign", help="produce manifest.json, its signature and rules.txt")
    sign.add_argument("--rules", required=True)
    sign.add_argument("--key", required=True, help="private key PEM")
    sign.add_argument("--version", type=int, required=True, help="must increase with every release")
    sign.add_argument("--out", default="blocklist-dist")
    sign.set_defaults(func=command_sign)

    verify = subparsers.add_parser("verify", help="check a directory before uploading it")
    verify.add_argument("--dir", required=True)
    verify.add_argument("--public-key", required=True)
    verify.set_defaults(func=command_verify)

    args = parser.parse_args()
    try:
        return args.func(args)
    except ToolError as error:
        print(f"[FAIL] {error}", file=sys.stderr)
        return 1


if __name__ == "__main__":
    sys.exit(main())

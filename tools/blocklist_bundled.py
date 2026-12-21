#!/usr/bin/env python3
"""Import a blocklist into the bundled rules — no key, no hosting, no network.

Why this exists
---------------
For a personal build, the signed-download machinery (docs/BLOCKLIST_AR.md §٣–٤)
is optional: you rebuild the app yourself anyway. What was missing is a way to
put a freshly downloaded list **into** the build without hand-editing a 170-line
JavaScript array — which is how a typo becomes a browser that blocks the wrong
site.

What it does
------------
`CURATED_HOSTS` in `assets/blocker/background.js` is kept by hand, with the
reason for each group. `IMPORTED_HOSTS` is a generated block between two markers.
This tool rewrites **only** the generated block, sorted and de-duplicated, so a
diff is small and a bulk import can never erase the curated reasoning.

Accepted input lines
--------------------
    ads.example                 plain host
    ||ads.example^              EasyList/ABP host form
    0.0.0.0 ads.example         hosts-file form (0.0.0.0 / 127.0.0.1 only)
    # comment  /  ! comment     ignored
Anything else is rejected and counted, not silently dropped.

Commands
--------
    import --rules FILE [--name LABEL] [--max N] [--dry-run]
    check                       verify the generated block is well formed
    selftest                    round trip against a throwaway copy, using Node
"""
from __future__ import annotations

import argparse
import hashlib
import os
import re
import shutil
import subprocess
import sys
import tempfile
from datetime import date
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
BLOCKER = ROOT / "core/engine/src/main/assets/blocker/background.js"
HARNESS = ROOT / "tools/blocker_test.js"

BEGIN = "// BEGIN GENERATED: tools/blocklist_bundled.py (do not edit by hand)"
END = "// END GENERATED"
MAX_RULES = 50_000

LABEL = re.compile(r"^[a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?$")


class ToolError(Exception):
    """A failure with a message a person can act on."""


def sanitize_host(raw: str) -> str | None:
    """Same rules the app applies (BlocklistUpdate.normalizeHost), in Python."""
    line = raw.strip()
    if not line or line.startswith("#") or line.startswith("!"):
        return None
    # hosts file: "0.0.0.0 ads.example" / "127.0.0.1 ads.example"
    fields = line.split()
    if len(fields) == 2 and fields[0] in {"0.0.0.0", "127.0.0.1"}:
        line = fields[1]
    elif len(fields) != 1:
        return None
    if line.startswith("||"):
        line = line[2:]
        if line.endswith("^"):
            line = line[:-1]
    if len(line) > 253:
        return None
    value = line.lower()
    if len(value) < 3 or "." not in value or value.endswith("."):
        return None
    if "/" in value or "^" in value or "*" in value:
        return None
    labels = value.split(".")
    if any(not label or len(label) > 63 or label.startswith("-") or label.endswith("-") for label in labels):
        return None
    if not all(LABEL.match(label) or label.isdigit() for label in labels):
        return None
    return value


def parse_rules(text: str, max_rules: int = MAX_RULES) -> tuple[list[str], int]:
    """Returns (sorted unique hosts, rejected line count)."""
    hosts: set[str] = set()
    rejected = 0
    for raw in text.splitlines():
        if not raw.strip() or raw.strip().startswith(("#", "!")):
            continue
        host = sanitize_host(raw)
        if host is None:
            rejected += 1
            continue
        if len(hosts) >= max_rules:
            rejected += 1
            continue
        hosts.add(host)
    return sorted(hosts), rejected


def generated_block(hosts: list[str], name: str, source_sha: str) -> str:
    header = (
        f"  // source: {name} · sha256 {source_sha[:16]}… · {date.today().isoformat()} · "
        f"{len(hosts)} rules · regenerate: python3 tools/blocklist_bundled.py import --rules <file>"
    )
    lines = [f"{BEGIN}", "var IMPORTED_HOSTS = ["]
    if hosts:
        lines.append(header)
        for index, host in enumerate(hosts):
            suffix = "," if index < len(hosts) - 1 else ""
            lines.append(f'  "{host}"{suffix}')
    lines.append("];")
    lines.append(END)
    return "\n".join(lines)


def rewrite(source: str, block: str) -> str:
    start = source.find(BEGIN)
    end = source.find(END)
    if start == -1 or end == -1 or end < start:
        raise ToolError(f"markers not found in {BLOCKER.relative_to(ROOT)}; was the file restructured?")
    return source[:start] + block + source[end + len(END):]


def read_block(source: str) -> list[str]:
    start = source.find(BEGIN)
    end = source.find(END)
    if start == -1 or end == -1:
        raise ToolError("generated markers are missing")
    block = source[start:end]
    return re.findall(r'^\s*"([^"]+)",?$', block, flags=re.MULTILINE)


def command_import(args: argparse.Namespace) -> int:
    rules_path = Path(args.rules)
    if not rules_path.is_file():
        raise ToolError(f"{rules_path} does not exist")
    raw = rules_path.read_bytes()
    text = raw.decode("utf-8", "replace")
    hosts, rejected = parse_rules(text, args.max)
    if not hosts:
        raise ToolError(
            f"no usable hosts in {rules_path}: a hosts file or an EasyList-derived list is expected",
        )

    source = BLOCKER.read_text(encoding="utf-8")
    name = args.name or rules_path.name
    block = generated_block(hosts, name, hashlib.sha256(raw).hexdigest())
    updated = rewrite(source, block)

    print(f"imported {len(hosts)} hosts from {name}")
    if rejected:
        print(f"  rejected {rejected} line(s) that are not plain host names (rules with paths, wildcards, IP ranges)")
    if args.dry_run:
        print("  --dry-run: nothing written")
        return 0

    BLOCKER.write_text(updated, encoding="utf-8")
    print(f"  wrote {BLOCKER.relative_to(ROOT)}")
    print("  next: node tools/blocker_test.js   then rebuild the APK")
    return 0


def command_check(_: argparse.Namespace) -> int:
    source = BLOCKER.read_text(encoding="utf-8")
    hosts = read_block(source)
    if hosts != sorted(set(hosts)):
        raise ToolError("IMPORTED_HOSTS is not sorted and unique; run the importer again")
    for host in hosts:
        if sanitize_host(host) != host:
            raise ToolError(f"IMPORTED_HOSTS contains a value that is not a host name: {host!r}")
    if len(hosts) > MAX_RULES:
        raise ToolError(f"IMPORTED_HOSTS has {len(hosts)} rules, over the {MAX_RULES} cap")
    if "var BLOCKED_HOSTS = CURATED_HOSTS.concat(IMPORTED_HOSTS);" not in source:
        raise ToolError("BLOCKED_HOSTS no longer combines the curated and imported lists")
    curated = re.search(r"var CURATED_HOSTS = \[(.*?)\n\];", source, re.S)
    curated_count = len(re.findall(r'^\s*"[^"]+",?$', curated.group(1), flags=re.MULTILINE)) if curated else 0
    print(f"blocklist block: {curated_count} curated + {len(hosts)} imported hosts, all well formed")
    return 0


def command_selftest(_: argparse.Namespace) -> int:
    """Import into a copy, then let the real Node harness prove the host blocks."""
    node = shutil.which("node")
    if node is None:
        raise ToolError("node is not installed; the importer selftest needs it")
    with tempfile.TemporaryDirectory() as temporary:
        workspace = Path(temporary)
        copy = workspace / "background.js"
        shutil.copyfile(BLOCKER, copy)

        sample = workspace / "sample.txt"
        # Host names here must not collide with the fixtures the Node harness
        # already uses (ads.example, tracker.example …), or the harness would be
        # asserting one thing about two different rules.
        sample.write_text(
            "# sample list\nimported-one.example\n||imported-two.example^\n"
            "0.0.0.0 hosts-file.example\nnot a host\nhttps://ignored.example/path\n",
            encoding="utf-8",
        )
        hosts, rejected = parse_rules(sample.read_text(encoding="utf-8"))
        if hosts != ["hosts-file.example", "imported-one.example", "imported-two.example"]:
            raise ToolError(f"parse produced {hosts}")
        if rejected != 2:
            raise ToolError(f"expected 2 rejected lines, got {rejected}")

        block = generated_block(hosts, "sample.txt", "0" * 64)
        copy.write_text(rewrite(copy.read_text(encoding="utf-8"), block), encoding="utf-8")

        # The generated block must be readable back and remain sorted.
        if read_block(copy.read_text(encoding="utf-8")) != hosts:
            raise ToolError("the generated block did not survive a round trip")

        environment = dict(os.environ)
        environment["BLOCKER_JS"] = str(copy)
        environment["BLOCKER_EXTRA_HOST"] = "hosts-file.example"
        result = subprocess.run(
            [node, str(HARNESS)],
            capture_output=True,
            text=True,
            cwd=str(ROOT),
            env=environment,
            check=False,
        )
        if result.returncode != 0:
            tail = "\n".join(result.stdout.strip().splitlines()[-6:])
            raise ToolError(f"the Node harness failed against the imported copy:\n{tail}")
        if "ALL BLOCKER CASES PASS" not in result.stdout:
            raise ToolError("the Node harness did not report success")

    print("selftest passed: import → markers → Node harness blocks the imported host, curated rules intact")
    return 0


def main() -> int:
    parser = argparse.ArgumentParser(description="Import a blocklist into the bundled GeckoView rules")
    subparsers = parser.add_subparsers(dest="command", required=True)

    importer = subparsers.add_parser("import", help="rewrite IMPORTED_HOSTS from a list file")
    importer.add_argument("--rules", required=True, help="hosts file or EasyList-derived list")
    importer.add_argument("--name", default="", help="label recorded in the generated block")
    importer.add_argument("--max", type=int, default=MAX_RULES, help=f"cap on rules (default {MAX_RULES})")
    importer.add_argument("--dry-run", action="store_true", help="print what would change, write nothing")
    importer.set_defaults(func=command_import)

    checker = subparsers.add_parser("check", help="verify the generated block is well formed")
    checker.set_defaults(func=command_check)

    selftest = subparsers.add_parser("selftest", help="round trip with a throwaway copy")
    selftest.set_defaults(func=command_selftest)

    args = parser.parse_args()
    try:
        return args.func(args)
    except ToolError as error:
        print(f"[FAIL] {error}", file=sys.stderr)
        return 1


if __name__ == "__main__":
    sys.exit(main())

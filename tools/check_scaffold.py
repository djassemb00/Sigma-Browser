#!/usr/bin/env python3
"""Static consistency checks for the Sigma Browser scaffold.

This does NOT replace the Gradle build. It catches the mistakes that are easy
to make while editing many modules offline: package/path mismatches, imports
that point nowhere, unbalanced braces, broken XML, and missing resources.

Exit code 0 = clean, 1 = at least one error.
"""

from __future__ import annotations

import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
errors: list[str] = []
warnings: list[str] = []

DECL = re.compile(
    r"^(?:@\w+(?:\([^)]*\))?\s*)*"
    r"(?:(?:public|internal|private|protected|abstract|open|sealed|data|enum|annotation|value|inline|operator|suspend|override|const|lateinit)\s+)*"
    r"(class|interface|object|typealias|fun|val|var)\s+"
    r"(?:<[^>]+>\s*)?"
    r"([A-Za-z_]\w*)",
    re.M,
)


def strip_code(src: str) -> str:
    src = re.sub(r'"""(?:.|\n)*?"""', '""', src)
    src = re.sub(r'"(?:\\.|[^"\\\n])*"', '""', src)
    src = re.sub(r"'(?:\\.|[^'\\\n])'", "''", src)
    src = re.sub(r"/\*(?:.|\n)*?\*/", "", src)
    src = re.sub(r"//[^\n]*", "", src)
    return src


def check_balance(path: Path, src: str) -> None:
    code = strip_code(src)
    for open_ch, close_ch, name in (("{", "}", "braces"), ("(", ")", "parens"), ("[", "]", "brackets")):
        if code.count(open_ch) != code.count(close_ch):
            errors.append(
                f"{path.relative_to(ROOT)}: unbalanced {name} "
                f"({code.count(open_ch)} vs {code.count(close_ch)})"
            )


def _params_inside(text: str, open_index: int) -> str | None:
    depth = 0
    for i in range(open_index, len(text)):
        char = text[i]
        if char == "(":
            depth += 1
        elif char == ")":
            depth -= 1
            if depth == 0:
                return text[open_index + 1 : i]
    return None


def _split_top_level(raw: str) -> list[str]:
    parts: list[str] = []
    depth = 0
    current = ""
    for char in raw:
        if char in "([{":
            depth += 1
        elif char in ")]}":
            depth -= 1
        if char == "," and depth == 0:
            parts.append(current)
            current = ""
        else:
            current += char
    if current.strip():
        parts.append(current)
    return parts


def _declared_functions(sources: dict[Path, str]) -> dict[str, set[str]]:
    """Map unique function/data-class names to their named parameters."""
    declarations: dict[str, list[set[str]]] = {}
    pattern = re.compile(r"\b(?:fun|data class|class)\s+(?:<[^>]*>\s*)?(\w+)\s*\(")
    for src in sources.values():
        # Comments inside a primary constructor ("val x: Int, // why") contain
        # commas and would be mistaken for the start of a new parameter.
        text = strip_code(src)
        for match in pattern.finditer(text):
            raw = _params_inside(text, match.end() - 1)
            if raw is None:
                continue
            names = set()
            for part in _split_top_level(raw):
                name = part.strip().split(":")[0].strip()
                # Annotations may precede the modifier: "@StringRes val noteRes".
                name = re.sub(r"^(?:@\w+(?:\([^)]*\))?\s*)+", "", name)
                for prefix in ("vararg ", "noinline ", "crossinline ", "private ", "val ", "var "):
                    name = name.replace(prefix, "")
                if re.fullmatch(r"\w+", name):
                    names.add(name)
            declarations.setdefault(match.group(1), []).append(names)
    return {
        name: sets[0]
        for name, sets in declarations.items()
        if len(sets) == 1
    }


def check_named_arguments(
    path: Path, src: str, declared: dict[str, set[str]]
) -> None:
    for match in re.finditer(r"(?<![\w.])([A-Z]\w*)\s*\(", src):
        name = match.group(1)
        params = declared.get(name)
        if params is None:
            continue
        raw = _params_inside(src, match.end() - 1)
        if raw is None:
            continue
        for part in _split_top_level(raw):
            arg = part.strip()
            named = re.match(r"(\w+)\s*=(?!=)", arg)
            if named and named.group(1) not in params:
                line = src[: match.start()].count("\n") + 1
                errors.append(
                    f"{path.relative_to(ROOT)}:{line}: "
                    f"{name} has no parameter '{named.group(1)}'"
                )


def check_duplicate_params(path: Path, src: str) -> None:
    for match in re.finditer(r"\bfun\s+(?:<[^>]*>\s*)?\w+\s*\(", src):
        raw = _params_inside(src, match.end() - 1)
        if raw is None:
            continue
        names = []
        for part in _split_top_level(raw):
            name = part.strip().split(":")[0].strip()
            for prefix in ("vararg ", "noinline ", "crossinline "):
                name = name.replace(prefix, "")
            if re.fullmatch(r"\w+", name):
                names.append(name)
        duplicates = {name for name in names if names.count(name) > 1}
        if duplicates:
            line = src[: match.start()].count("\n") + 1
            errors.append(
                f"{path.relative_to(ROOT)}:{line}: duplicate parameter(s) {sorted(duplicates)}"
            )


kt_files = sorted(ROOT.glob("**/src/**/*.kt"))
packages: set[str] = set()
declarations: dict[str, str] = {}
imports: list[tuple[Path, str]] = []
string_refs: list[tuple[Path, str]] = []
sources: dict[Path, str] = {}

for path in kt_files:
    src = path.read_text(encoding="utf-8")
    sources[path] = src
    check_balance(path, src)
    check_duplicate_params(path, src)

    m = re.search(r"^package\s+([\w.]+)", src, re.M)
    if not m:
        errors.append(f"{path.relative_to(ROOT)}: missing package declaration")
        continue
    pkg = m.group(1)
    packages.add(pkg)

    parts = path.parts
    if "kotlin" in parts or "java" in parts:
        anchor = parts.index("kotlin") if "kotlin" in parts else parts.index("java")
        expected = ".".join(parts[anchor + 1 : -1])
        if pkg != expected:
            errors.append(
                f"{path.relative_to(ROOT)}: package '{pkg}' does not match path ('{expected}')"
            )

    for kind, name in DECL.findall(strip_code(src)):
        declarations.setdefault(name, pkg)

    for imp in re.findall(r"^import\s+(app\.sigma\.[\w.]+)", src, re.M):
        imports.append((path, imp))

    for res in re.findall(r"\bR\.(?:string|drawable|mipmap|color|style)\.(\w+)", src):
        string_refs.append((path, res))

for path, imp in imports:
    if imp in packages:
        continue
    symbol = imp.rsplit(".", 1)[-1]
    expected_pkg = imp.rsplit(".", 1)[0]
    actual_pkg = declarations.get(symbol)
    if actual_pkg is None:
        # Nested classes and Compose-style members are not tracked; only warn
        # when the parent package is not one of ours either.
        if expected_pkg not in packages:
            warnings.append(f"{path.relative_to(ROOT)}: import '{imp}' resolves to nothing")
    elif actual_pkg != expected_pkg:
        errors.append(
            f"{path.relative_to(ROOT)}: import '{imp}' but '{symbol}' lives in '{actual_pkg}'"
        )


def values_ids(module: Path) -> set[str]:
    ids: set[str] = set()
    for values in module.glob("src/main/res/values*/*.xml"):
        try:
            tree = ET.parse(values)
        except ET.ParseError as exc:
            errors.append(f"{values.relative_to(ROOT)}: invalid XML ({exc})")
            continue
        for child in tree.getroot():
            name = child.get("name")
            if name:
                ids.add(name)
    return ids


def res_ids(module: Path) -> set[str]:
    ids = values_ids(module)
    for folder in ("drawable", "mipmap-anydpi-v26", "mipmap-hdpi"):
        directory = module / "src/main/res" / folder
        if directory.exists():
            ids.update(p.stem for p in directory.iterdir() if p.is_file())
    return ids


module_cache: dict[Path, set[str]] = {}
for path, res in string_refs:
    module = path
    while module != ROOT and not (module / "src").exists():
        module = module.parent
    if module not in module_cache:
        module_cache[module] = res_ids(module)
    if res not in module_cache[module]:
        errors.append(f"{path.relative_to(ROOT)}: R resource '{res}' not declared in {module.name}")

for xml in sorted(ROOT.glob("**/src/**/*.xml")):
    try:
        ET.parse(xml)
    except ET.ParseError as exc:
        errors.append(f"{xml.relative_to(ROOT)}: invalid XML ({exc})")

manifest = ROOT / "app/src/main/AndroidManifest.xml"
if not manifest.exists():
    errors.append("app/src/main/AndroidManifest.xml is missing")
else:
    app_res = res_ids(ROOT / "app")
    for kind, name in re.findall(r"@(string|style|mipmap|drawable|color)/([\w.]+)", manifest.read_text(encoding="utf-8")):
        if name not in app_res:
            errors.append(f"AndroidManifest.xml references missing @{kind}/{name}")

# Translation parity for modules that ship English strings.
for module in sorted({p for p in ROOT.glob("*/src/main/res/values-en")}):
    base = module.parent / "values"
    ar = {el.get("name") for el in ET.parse(base / "strings.xml").getroot()}
    en = {el.get("name") for el in ET.parse(module / "strings.xml").getroot()}
    if ar != en:
        errors.append(
            f"{module.relative_to(ROOT)}: locale parity mismatch "
            f"(missing en: {sorted(ar - en)}, extra en: {sorted(en - ar)})"
        )

# 4) Every cross-module import must have a real Gradle project dependency.
MODULES = {
    "app.sigma.browser": "app",
    "app.sigma.data": "core/data",
    # The WebView package must win over "app.sigma.engine" (dict order matters).
    "app.sigma.engine.webview": "core/engine-webview",
    # The engine contract moved here; concrete engines live in their own modules.
    "app.sigma.engine": "core/engine-api",
    "app.sigma.designsystem": "core/designsystem",
    "app.sigma.feature.browser": "feature/browser",
    "app.sigma.feature.library": "feature/library",
    "app.sigma.feature.settings": "feature/settings",
}
MODULE_DIRS = sorted(set(MODULES.values()), key=len, reverse=True)


def module_of(path: Path) -> str | None:
    for module in MODULE_DIRS:
        if str(path).startswith(module + "/"):
            return module
    return None


for path, imp in imports:
    owner = next((m for pkg, m in MODULES.items() if imp.startswith(pkg + ".")), None)
    current = module_of(path)
    if owner is None or current is None or owner == current:
        continue
    gradle = ROOT / current / "build.gradle.kts"
    project_path = ":" + owner.replace("/", ":")
    if project_path not in gradle.read_text(encoding="utf-8"):
        errors.append(
            f"{path.relative_to(ROOT)}: imports '{imp}' from {owner} "
            f"but {current}/build.gradle.kts has no {project_path} dependency"
        )

# The version the app reports and the version the changelog announces must be
# the same number: a release that ships 0.33.0 while the notes say 0.32.0 is the
# kind of drift nobody notices until a user quotes the wrong build.
VERSION_NAME = re.search(
    r'versionName\s*=\s*"([0-9]+\.[0-9]+\.[0-9]+)"', (ROOT / "app/build.gradle.kts").read_text()
)
CHANGELOG_TEXT = (ROOT / "CHANGELOG.md").read_text(encoding="utf-8")


def _version_key(text: str) -> tuple[int, ...]:
    return tuple(int(part) for part in text.split("."))


CHANGELOG_VERSIONS = [
    _version_key(m) for m in re.findall(r"^## (\d+\.\d+\.\d+)", CHANGELOG_TEXT, re.MULTILINE)
]
if VERSION_NAME is None:
    errors.append("app/build.gradle.kts: versionName is missing or not x.y.z")
elif not CHANGELOG_VERSIONS:
    errors.append("CHANGELOG.md: no '## x.y.z' section found")
else:
    newest = max(CHANGELOG_VERSIONS)
    if newest != _version_key(VERSION_NAME.group(1)):
        errors.append(
            "CHANGELOG.md: newest section is "
            + ".".join(str(p) for p in newest)
            + f" but app versionName is {VERSION_NAME.group(1)}"
        )

# The About screen tells the user the app is under MPL 2.0. If the LICENSE file
# is missing or replaced, that sentence becomes a lie, so the repository has to
# agree with the UI.
LICENSE_FILE = ROOT / "LICENSE"
LICENSE_HEADER = "Mozilla Public License Version 2.0"
if not LICENSE_FILE.exists():
    errors.append("LICENSE: missing, but the About screen claims MPL 2.0")
elif LICENSE_HEADER not in LICENSE_FILE.read_text(encoding="utf-8")[:400]:
    errors.append(f"LICENSE: does not start with '{LICENSE_HEADER}'")

declared_functions = _declared_functions(sources)
for path, src in sources.items():
    check_named_arguments(path, src, declared_functions)

print(f"Kotlin files: {len(kt_files)}")
print(f"Packages: {len(packages)}")
print(f"Imports checked: {len(imports)}")
print(f"Resource refs checked: {len(string_refs)}")

for w in warnings:
    print(f"WARN  {w}")
for e in errors:
    print(f"ERROR {e}")

if errors:
    print(f"\n{len(errors)} error(s)")
    sys.exit(1)
print("\nScaffold looks consistent.")

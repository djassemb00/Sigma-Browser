#!/usr/bin/env python3
"""Accessibility and localisation gates for the Compose UI.

The Compose compiler cannot tell us whether an icon has a TalkBack label or
whether a button is too small to hit. These checks can, and they run in CI next
to the scaffold check so a regression fails the build instead of shipping.

Rules
-----
A11Y-01  Every `Icon(` call passes `contentDescription` explicitly.
A11Y-02  Icon buttons never shrink below a 48dp touch target. A visually small
         button must add `.minimumInteractiveComponentSize()` instead of a
         hard `.size(<48).dp`.
A11Y-03  `contentDescription` is never a hardcoded literal: it comes from
         `stringResource(...)` (or is null for decorative icons).
I18N-01  `values/strings.xml` and `values-en/strings.xml` expose identical keys.
I18N-02  No unescaped apostrophe in a string: aapt rejects it at build time.
I18N-03  Counts are formatted with `%s`, never `%d`: `%d` renders Arabic-Indic
         digits (١٥) under an `ar` locale, and this app keeps Latin digits.
I18N-04  Every translation keeps the format arguments of the base string, so a
         translator cannot drop %2$s and crash the screen at runtime.
RTL-01   Layout padding is directional (start/end), never left/right.
RTL-02   Arrow icons come from `Icons.AutoMirrored`, so they flip in RTL.

Exit code 0 = clean, 1 = at least one error.
"""

from __future__ import annotations

import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
errors: list[str] = []

MIN_TOUCH_DP = 48

ICON_BUTTONS = (
    "FilledIconButton",
    "FilledTonalIconButton",
    "IconButton",
    "IconToggleButton",
    "OutlinedIconButton",
)

ICON_CALL = re.compile(r"(?<![\w.])Icon\s*\(")
CONTENT_DESC_LITERAL = re.compile(r'contentDescription\s*=\s*"')
SIZE_DP = re.compile(r"(?:(?<![\w])size|width|height)\(\s*(\d+(?:\.\d+)?)\s*\.dp\s*\)")


def strip_comments(src: str) -> str:
    src = re.sub(r"/\*(?:.|\n)*?\*/", "", src)
    return re.sub(r"//[^\n]*", "", src)


def balanced_args(text: str, open_index: int) -> str | None:
    """Return the text between `(` at open_index and its matching `)`."""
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


def call_args(src: str, name: str) -> list[str]:
    """All argument lists of `name(` in src, outermost balanced parens."""
    found: list[str] = []
    pattern = re.compile(rf"(?<![\w.]){re.escape(name)}\s*\(")
    for match in pattern.finditer(src):
        args = balanced_args(src, match.end() - 1)
        if args is not None:
            found.append(args)
    return found


def ui_sources() -> list[Path]:
    files: list[Path] = []
    for path in sorted(ROOT.glob("**/src/main/kotlin/**/*.kt")):
        parts = set(path.parts)
        if "build" in parts:
            continue
        files.append(path)
    return files


def check_digits(path: Path) -> None:
    """I18N-03 — integer format specifiers break Latin digits under `ar`."""
    for node in ET.parse(path).getroot().iter("string"):
        name = node.get("name")
        text = node.text or ""
        if name and INTEGER_FORMAT.search(text):
            errors.append(
                f"{path.parent.parent.name}: I18N-03 '{name}' uses %d — format the"
                " number with %s so Arabic keeps Latin digits (docs/I18N_AR.md)"
            )


def check_rtl(path: Path, src: str, rel: Path) -> None:
    for line_no, line in enumerate(src.splitlines(), start=1):
        if ABSOLUTE_PADDING.search(line):
            errors.append(
                f"{rel}:{line_no}: RTL-01 absolute left/right padding"
                " — use start/end so the layout mirrors"
            )
        if NON_MIRRORED_ARROW.search(line):
            errors.append(
                f"{rel}:{line_no}: RTL-02 non-mirrored arrow icon"
                " — use Icons.AutoMirrored.Filled"
            )


def check_file(path: Path) -> None:
    raw = path.read_text(encoding="utf-8")
    src = strip_comments(raw)
    rel = path.relative_to(ROOT)

    # A11Y-01 — icons need a label (even if the label is "null" on purpose).
    for args in call_args(src, "Icon"):
        if "contentDescription" not in args:
            errors.append(f"{rel}: A11Y-01 Icon() without contentDescription")
            break

    # A11Y-02 — 48dp minimum touch target on icon buttons.
    for name in ICON_BUTTONS:
        for args in call_args(src, name):
            for size in SIZE_DP.findall(args):
                if float(size) < MIN_TOUCH_DP and "minimumInteractiveComponentSize" not in args:
                    errors.append(
                        f"{rel}: A11Y-02 {name} sized {size}dp < {MIN_TOUCH_DP}dp"
                        " — use .size(48.dp) or .minimumInteractiveComponentSize()"
                    )
                    break

    # A11Y-03 — a11y labels are localised, never inline text.
    check_rtl(path, src, rel)

    for line_no, line in enumerate(raw.splitlines(), start=1):
        if CONTENT_DESC_LITERAL.search(line):
            errors.append(
                f"{rel}:{line_no}: A11Y-03 hardcoded contentDescription literal"
            )


def string_keys(path: Path) -> set[str]:
    tree = ET.parse(path)
    keys: set[str] = set()
    for tag in ("string", "plurals", "string-array"):
        for node in tree.getroot().iter(tag):
            name = node.get("name")
            if name:
                keys.add(name)
    return keys


APOSTROPHE = re.compile(r"(?<!\\)'")

FORMAT_ARG = re.compile(r"%(\d+\$)?[sd]")

# `%d`, `%1$d`, `%02d` — any integer conversion in a translatable string.
INTEGER_FORMAT = re.compile(r"%(?:\d+\$)?[0-9#+\-]*d")

ABSOLUTE_PADDING = re.compile(r"(?:padding|absolutePadding)\s*\([^)]*\b(?:left|right)\s*=")
NON_MIRRORED_ARROW = re.compile(r"Icons\.Default\.(?:ArrowBack|ArrowForward)")


def check_apostrophes(path: Path) -> None:
    tree = ET.parse(path)
    for node in tree.getroot().iter("string"):
        name = node.get("name")
        text = node.text or ""
        if name and APOSTROPHE.search(text):
            errors.append(
                f"{path.parent.parent.parent.parent.relative_to(ROOT)}: I18N-02 "
                f"'{name}' contains an unescaped apostrophe"
            )


def format_args(text: str) -> list[str]:
    return sorted(FORMAT_ARG.findall(text or ""))


def check_i18n() -> None:
    """I18N-01/02/03 — every locale keeps exactly the base keys, escaped and digit-safe."""
    for base in sorted(ROOT.glob("**/src/main/res/values/strings.xml")):
        res_dir = base.parent.parent
        check_apostrophes(base)
        check_digits(base)
        base_keys = string_keys(base)
        module = res_dir.parent.parent.parent.relative_to(ROOT)
        # Adding values-fr must not be a way to ship half a translation: any new
        # locale is held to the same key set as the Arabic base.
        for locale_dir in sorted(res_dir.glob("values-*")):
            other = locale_dir / "strings.xml"
            if not other.exists():
                continue
            check_apostrophes(other)
            check_digits(other)
            base_texts = {n.get("name"): (n.text or "") for n in ET.parse(base).getroot().iter("string")}
            for node in ET.parse(other).getroot().iter("string"):
                key = node.get("name")
                expected = format_args(base_texts.get(key, ""))
                found = format_args(node.text or "")
                if expected != found:
                    errors.append(
                        f"{module}: I18N-04 '{key}' in {locale_dir.name} has format"
                        f" arguments {found}, the base has {expected}"
                    )
            keys = string_keys(other)
            for key in sorted(base_keys - keys):
                errors.append(f"{module}: I18N-01 '{key}' missing from {locale_dir.name}")
            for key in sorted(keys - base_keys):
                errors.append(f"{module}: I18N-01 '{key}' in {locale_dir.name} is not in values")


def main() -> int:
    sources = ui_sources()
    for path in sources:
        check_file(path)
    check_i18n()

    for error in errors:
        print(f"error: {error}", file=sys.stderr)
    if errors:
        print(f"\n{len(errors)} accessibility/localisation problem(s).", file=sys.stderr)
        return 1

    print(
        f"a11y: {len(sources)} Compose files clean"
        " (labels, 48dp targets, strings, RTL, digits)."
    )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())

#!/usr/bin/env python3
"""Flags imports that no declared Gradle dependency obviously provides.

Static, best-effort: it maps well-known import prefixes to version-catalog
accessors. Transitive availability can hide a missing line, but an explicit
dependency is cheaper than debugging "Unresolved reference" later.
"""
from __future__ import annotations

import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent

MODULES = {
    "app": ROOT / "app",
    "core:designsystem": ROOT / "core/designsystem",
    "core:data": ROOT / "core/data",
    "core:engine": ROOT / "core/engine",
    "core:engine-api": ROOT / "core/engine-api",
    "core:engine-webview": ROOT / "core/engine-webview",
    "feature:browser": ROOT / "feature/browser",
    "feature:library": ROOT / "feature/library",
    "feature:settings": ROOT / "feature/settings",
}

RULES = [
    (r"^androidx\.compose\.foundation\.", "compose.foundation"),
    (r"^androidx\.compose\.material3\.", "compose.material3"),
    (r"^androidx\.compose\.material\.icons\.", "compose.material.icons.core"),
    (r"^androidx\.compose\.ui\.", "compose.ui"),
    (r"^androidx\.activity\.compose", "androidx.activity.compose"),
    (r"^androidx\.activity\.result\.", "androidx.activity.compose"),
    (r"^androidx\.lifecycle\.compose\.", "androidx.lifecycle.runtime.compose"),
    (r"^androidx\.lifecycle\.viewmodel\.compose\.", "androidx.lifecycle.viewmodel.compose"),
    (r"^androidx\.lifecycle\.ViewModel", "androidx.lifecycle.viewmodel.compose"),
    (r"^org\.mozilla\.geckoview", "geckoview"),
    (r"^kotlinx\.coroutines", "kotlinx.coroutines.android"),
]


def main() -> int:
    problems = 0
    for module, directory in MODULES.items():
        gradle = directory / "build.gradle.kts"
        declared = set(re.findall(r"libs\.([A-Za-z0-9.]+)", gradle.read_text(encoding="utf-8")))
        needed: dict[str, set[str]] = {}
        for source in directory.glob("src/main/**/*.kt"):
            for line in source.read_text(encoding="utf-8").splitlines():
                match = re.match(r"import\s+([\w.]+)", line)
                if not match:
                    continue
                imported = match.group(1)
                for pattern, token in RULES:
                    if re.search(pattern, imported) and token not in declared:
                        needed.setdefault(token, set()).add(str(source.relative_to(ROOT)))
        for token, files in sorted(needed.items()):
            problems += 1
            print(f"{module}: missing libs.{token}")
            for path in sorted(files)[:3]:
                print(f"    used in {path}")
    if problems:
        print(f"\n{problems} possible missing dependency declaration(s).")
        return 1
    print("All module imports have an explicit dependency.")
    return 0


if __name__ == "__main__":
    sys.exit(main())

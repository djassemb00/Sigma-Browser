#!/usr/bin/env python3
"""Consistency gate: the numbers the documents promise must match the repository.

Why this exists
---------------
Three times in this project a release shipped with documents that disagreed with
the code: a stale "57 مهمة" after the backlog grew, a "v0.35.0" download link one
version behind, a "26 من 57" line that nobody re-counted. Each was found by hand,
late. This gate turns that review into a script that runs on every push, so the
drift is caught by CI instead of by a reader.

What it checks (all static, no network, no Gradle):
  1. `docs/backlog.csv` parses, has the documented columns, unique IDs, and only
     the three known statuses.
  2. `README.md`, `docs/REMAINING_AR.md` and `docs/PLAN_AR.md` state counts that
     equal the CSV's own counts.
  3. `README.md` states the same version as `app/build.gradle.kts`, and its
     download link points at that version's release tag.
  4. When a release is dispatched with a tag, that tag is `v` + the version name.
     A tag that disagrees with the build is the one mistake a user cannot see
     until they install the APK and read "about".

Exit code 0 means every promise matched. Anything else prints the file, the
expected value and the found value.
"""
from __future__ import annotations

import argparse
import csv
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
BACKLOG = ROOT / "docs/backlog.csv"
GRADLE = ROOT / "app/build.gradle.kts"
README = ROOT / "README.md"
REMAINING = ROOT / "docs/REMAINING_AR.md"
PLAN = ROOT / "docs/PLAN_AR.md"

COLUMNS = ["ID", "Title", "Description", "Phase", "Priority", "EstimateDays", "Labels", "Status"]
STATUSES = {"DONE", "PARTIAL", "TODO"}

errors: list[str] = []
checked = 0


def fail(message: str) -> None:
    errors.append(message)


def check(condition: bool, message: str) -> None:
    """Counts a check; records the message only when it fails."""
    global checked
    checked += 1
    if not condition:
        fail(message)


def load_backlog() -> list[dict[str, str]]:
    if not BACKLOG.exists():
        fail(f"{BACKLOG.relative_to(ROOT)} is missing")
        return []
    with BACKLOG.open(encoding="utf-8", newline="") as handle:
        rows = list(csv.DictReader(handle))
    check(bool(rows), "docs/backlog.csv has no rows")
    if rows:
        check(
            list(rows[0].keys()) == COLUMNS,
            f"docs/backlog.csv columns changed: {list(rows[0].keys())}",
        )
    ids = [row.get("ID", "") for row in rows]
    duplicates = sorted({item for item in ids if ids.count(item) > 1})
    check(not duplicates, f"docs/backlog.csv has duplicate IDs: {duplicates}")
    unknown = sorted({row.get("Status", "") for row in rows} - STATUSES)
    check(not unknown, f"docs/backlog.csv has unknown statuses: {unknown}")
    return rows


def version_from_gradle() -> str:
    source = GRADLE.read_text(encoding="utf-8")
    match = re.search(r'versionName\s*=\s*"([^"]+)"', source)
    if not match:
        fail("app/build.gradle.kts has no versionName")
        return ""
    return match.group(1)


def check_backlog_counts(rows: list[dict[str, str]]) -> None:
    total = len(rows)
    done = sum(1 for row in rows if row["Status"] == "DONE")
    partial = sum(1 for row in rows if row["Status"] == "PARTIAL")
    todo = sum(1 for row in rows if row["Status"] == "TODO")
    finished = done + partial

    readme = README.read_text(encoding="utf-8")
    remaining = REMAINING.read_text(encoding="utf-8")
    plan = PLAN.read_text(encoding="utf-8")

    match = re.search(r"docs/backlog\.csv\)\s*\|\s*(\d+)\s*مهمة", readme)
    check(
        bool(match) and int(match.group(1)) == total,
        f"README.md backlog row says {match.group(1) if match else 'nothing'}, CSV has {total}",
    )

    match = re.search(r"الخطة\s+(\d+)\s+بندًا:\s*\*\*(\d+)\s+منجز\*\*،\s*\*\*(\d+)\s+جزئي\*\*،\s*\*\*(\d+)\s+لم يبدأ\*\*", remaining)
    if not match:
        fail("docs/REMAINING_AR.md header no longer matches the expected count sentence")
    else:
        stated = tuple(int(value) for value in match.groups())
        check(stated == (total, done, partial, todo), f"docs/REMAINING_AR.md says {stated}, CSV says {(total, done, partial, todo)}")

    match = re.search(r"(\d+)\s+من\s+(\d+)\s+مهمة مكتملة أو جزئية\s*\((\d+)\s+مكتملة،\s*(\d+)\s+جزئية\)", plan)
    if not match:
        fail("docs/PLAN_AR.md no longer matches the expected progress sentence")
    else:
        stated = tuple(int(value) for value in match.groups())
        check(stated == (finished, total, done, partial), f"docs/PLAN_AR.md says {stated}, CSV says {(finished, total, done, partial)}")


def check_version(version: str) -> None:
    readme = README.read_text(encoding="utf-8")
    check(
        f"نسخة v{version}" in readme,
        f"README.md does not state the current version v{version}",
    )
    tags = sorted(set(re.findall(r"releases/tag/(v\d+\.\d+\.\d+)", readme)))
    check(
        tags == [f"v{version}"] or not tags,
        f"README.md links to release tags {tags}, versionName is v{version}",
    )


def check_tag(tag: str, version: str) -> None:
    if not tag:
        return
    check(
        tag == f"v{version}",
        f"dispatched tag {tag} does not match versionName v{version}: the APK would "
        "announce a version the release does not carry",
    )


def main() -> int:
    parser = argparse.ArgumentParser(description="Documentation/repository consistency gate")
    parser.add_argument("--tag", default="", help="release tag from workflow_dispatch, e.g. v0.37.0")
    args = parser.parse_args()

    rows = load_backlog()
    version = version_from_gradle()
    if rows and version:
        check_backlog_counts(rows)
    if version:
        check_version(version)
    check_tag(args.tag, version)

    if errors:
        print("Consistency gate failed:")
        for message in errors:
            print(f"  [FAIL] {message}")
        return 1
    print(f"Consistency: {checked} checks passed (backlog {len(rows)} rows, version {version}).")
    return 0


if __name__ == "__main__":
    sys.exit(main())

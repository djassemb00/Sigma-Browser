#!/usr/bin/env bash
# Runs a Gradle task in CI and republishes failures as GitHub annotations.
# Annotations are the only log channel the agent can read when the log archive
# endpoint is unreachable, so they carry the actual Kotlin/Gradle errors.
set -uo pipefail

if [ "$#" -eq 0 ]; then
  echo "usage: tools/ci_gradle.sh <gradle-task...>" >&2
  exit 2
fi

log=$(mktemp)
./gradlew "$@" --stacktrace 2>&1 | tee "$log"
status=${PIPESTATUS[0]}

if [ "$status" -ne 0 ]; then
  grep -aE "^e: |^error:|What went wrong|Caused by:|> Task .*FAILED|FAILURE:|Unresolved reference|Could not (resolve|find|download)|Test > .*(FAILED|PASSED)|expected:|AssertionError|at app\.sigma\." "$log" \
    | head -60 \
    | while IFS= read -r line; do
        clean=${line//$'\r'/ }
        clean=${clean//%/%25}
        printf '::error title=Gradle::%s\n' "${clean:0:900}"
      done
  echo "::error title=Gradle::'$*' failed with exit code $status"
fi

exit "$status"

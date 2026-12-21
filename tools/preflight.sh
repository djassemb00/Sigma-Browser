#!/usr/bin/env bash
# One entry point for "is this checkout shippable?".
#
# Two halves, in this order:
#   1. static gates — the same scripts CI runs, so a local failure is not a
#      surprise ten minutes into a build;
#   2. environment — JDK/SDK/keystore, which CI has and a fresh machine often
#      does not.
#
# Nothing here builds. A build needs the Android SDK; these gates do not, and
# catching a broken string key before Gradle starts is the whole point.
#
# Usage: tools/preflight.sh
set -u

root="$(cd "$(dirname "$0")/.." && pwd)"
cd "$root" || exit 1

fail=0
ok()   { printf '  [OK]   %s\n' "$1"; }
bad()  { printf '  [FAIL] %s\n' "$1"; fail=1; }
warn() { printf '  [WARN] %s\n' "$1"; }
skip() { printf '  [SKIP] %s\n' "$1"; }

echo "Sigma Browser — preflight"
echo "  repo: $root"

echo
echo "1. Static gates (the same ones CI runs)"
if command -v python3 >/dev/null 2>&1; then
  python3 tools/check_scaffold.py >/tmp/sigma-scaffold.log 2>&1 && ok "scaffold: structure, resources, versions, LICENSE" \
    || { bad "scaffold failed — see /tmp/sigma-scaffold.log"; tail -5 /tmp/sigma-scaffold.log; }
  python3 tools/dep_audit.py >/tmp/sigma-dep.log 2>&1 && ok "dependencies: pinned and audited" \
    || { bad "dependency audit failed — see /tmp/sigma-dep.log"; tail -5 /tmp/sigma-dep.log; }
  python3 tools/a11y_audit.py >/tmp/sigma-a11y.log 2>&1 && ok "a11y + i18n: labels, 48dp, RTL, digits, 3 locales" \
    || { bad "a11y/i18n failed — see /tmp/sigma-a11y.log"; tail -8 /tmp/sigma-a11y.log; }
  python3 tools/consistency_gate.py >/tmp/sigma-consistency.log 2>&1 && ok "consistency: backlog counts, docs numbers, version and tag" \
    || { bad "consistency failed — see /tmp/sigma-consistency.log"; tail -8 /tmp/sigma-consistency.log; }
else
  bad "python3 not found — the static gates cannot run"
fi

if command -v node >/dev/null 2>&1; then
  python3 tools/blocklist_bundled.py check >/tmp/sigma-bundled.log 2>&1 \
    && python3 tools/blocklist_bundled.py selftest >>/tmp/sigma-bundled.log 2>&1 \
    && ok "bundled blocklist: generated block valid, import round trip green" \
    || { bad "bundled blocklist check failed — see /tmp/sigma-bundled.log"; tail -8 /tmp/sigma-bundled.log; }
else
  warn "node not found — bundled blocklist import untested (CI runs it)"
fi

if command -v openssl >/dev/null 2>&1; then
  python3 tools/blocklist_publish.py selftest >/tmp/sigma-blocklist-publish.log 2>&1 \
    && ok "blocklist signing: sign → verify → tampering refused" \
    || { bad "blocklist signing selftest failed — see /tmp/sigma-blocklist-publish.log"; tail -8 /tmp/sigma-blocklist-publish.log; }
else
  warn "openssl not found — blocklist signing untested (CI runs it)"
fi

if command -v node >/dev/null 2>&1; then
  node tools/blocker_test.js >/tmp/sigma-blocker.log 2>&1 && ok "blocker rules: hosts, data saver, media, scripts" \
    || { bad "blocker rules failed — see /tmp/sigma-blocker.log"; tail -8 /tmp/sigma-blocker.log; }
else
  warn "node not found — blocker rules untested (CI runs them)"
fi

echo
echo "2. Toolchain"
if command -v java >/dev/null 2>&1; then
  version=$(java -version 2>&1 | head -1)
  major=$(echo "$version" | sed -E 's/.*version "([0-9]+).*/\1/')
  if [ "${major:-0}" -ge 17 ] 2>/dev/null; then ok "$version"; else bad "$version (need 17+)"; fi
else
  bad "java not found — install Temurin 17"
fi
[ -n "${JAVA_HOME:-}" ] && ok "JAVA_HOME=$JAVA_HOME" || warn "JAVA_HOME is not set (Gradle usually still works)"

sdk="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
if [ -n "$sdk" ] && [ -d "$sdk" ]; then
  ok "SDK at $sdk"
  [ -d "$sdk/platforms/android-36" ] && ok "platform android-36" \
    || bad "missing platform android-36 — sdkmanager \"platforms;android-36\""
  [ -d "$sdk/build-tools/36.0.0" ] && ok "build-tools 36.0.0" \
    || bad "missing build-tools 36.0.0 — sdkmanager \"build-tools;36.0.0\""
else
  bad "ANDROID_HOME / ANDROID_SDK_ROOT not set — no APK can be built here"
fi

echo
echo "3. Signing"
if [ -f keystore.properties ]; then
  ok "keystore.properties found — release uses your upload key"
else
  warn "keystore.properties missing — a release build would use debug signing (Play rejects it)"
fi

echo
echo "4. Wrapper"
[ -f gradlew ] && ok "gradlew present" || bad "gradlew missing"
[ -f gradle/wrapper/gradle-wrapper.jar ] && ok "wrapper jar present" || bad "wrapper jar missing"
chmod +x gradlew 2>/dev/null || true

tests=$(grep -rho "@Test" --include=*.kt . 2>/dev/null | wc -l | tr -d ' ')
blocker=$(grep -c "  \['" tools/blocker_test.js 2>/dev/null || echo 0)

echo
if [ "$fail" -ne 0 ]; then
  echo "Preflight failed. Fix the [FAIL] items above, then run this script again."
  exit 1
fi

cat <<CMDS
Preflight passed — $tests unit tests and $blocker blocker cases are in the tree.

Build (needs the SDK above):

  ./gradlew testDebugUnitTest         # $tests unit tests
  ./gradlew :app:assembleDebug        # installable debug APK
  ./gradlew :app:assembleRelease      # R8 smoke test
  ./gradlew :app:bundleRelease        # AAB for Google Play (needs the upload key)

Long output for a bug report:  ./gradlew assembleDebug --stacktrace 2>&1 | tail -60

Before asking for a release: docs/LAUNCH_CHECKLIST_AR.md
CMDS

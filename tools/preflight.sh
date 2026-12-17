#!/usr/bin/env bash
# Checks the machine can build Sigma Browser, then prints the exact commands.
# Usage: tools/preflight.sh
set -u

fail=0
ok() { printf '  [OK]   %s\n' "$1"; }
bad() { printf '  [FAIL] %s\n' "$1"; fail=1; }
warn() { printf '  [WARN] %s\n' "$1"; }

echo "Sigma Browser — build preflight"

echo
echo "1. JDK 17+"
if command -v java >/dev/null 2>&1; then
  version=$(java -version 2>&1 | head -1)
  major=$(echo "$version" | sed -E 's/.*version "([0-9]+).*/\1/')
  if [ "${major:-0}" -ge 17 ] 2>/dev/null; then ok "$version"; else bad "$version (need 17+)"; fi
else
  bad "java not found — install Temurin 17"
fi
[ -n "${JAVA_HOME:-}" ] && ok "JAVA_HOME=$JAVA_HOME" || warn "JAVA_HOME is not set (Gradle can still work)"

echo
echo "2. Android SDK"
sdk="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
if [ -n "$sdk" ] && [ -d "$sdk" ]; then
  ok "SDK at $sdk"
  [ -d "$sdk/platforms/android-36" ] && ok "platform android-36" || bad "missing platform android-36 — sdkmanager \"platforms;android-36\""
  [ -d "$sdk/build-tools/36.0.0" ] && ok "build-tools 36.0.0" || bad "missing build-tools 36.0.0 — sdkmanager \"build-tools;36.0.0\""
else
  bad "ANDROID_HOME / ANDROID_SDK_ROOT not set"
fi

echo
echo "3. Signing (optional)"
if [ -f keystore.properties ]; then
  ok "keystore.properties found — release will use your upload key"
else
  warn "keystore.properties missing — release falls back to debug signing (Play will reject it)"
fi

echo
echo "4. Gradle wrapper"
[ -f gradlew ] && ok "gradlew present" || bad "gradlew missing"
[ -f gradle/wrapper/gradle-wrapper.jar ] && ok "wrapper jar present" || bad "wrapper jar missing"
chmod +x gradlew 2>/dev/null || true

echo
if [ "$fail" -ne 0 ]; then
  echo "Preflight failed. Fix the [FAIL] items above, then run this script again."
  exit 1
fi

cat <<'CMDS'
Preflight passed. Next:

  ./gradlew testDebugUnitTest      # 24 unit tests
  ./gradlew assembleDebug          # installable debug APK
  ./gradlew :app:assembleRelease   # R8 smoke test
  ./gradlew :app:bundleRelease     # AAB for Google Play

Logs for the agent:  ./gradlew assembleDebug --stacktrace 2>&1 | tail -60
CMDS

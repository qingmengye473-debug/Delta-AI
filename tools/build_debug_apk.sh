#!/usr/bin/env bash
# Reproducible CI/local entry point for the unsigned debug APK.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"

if ! command -v java >/dev/null 2>&1; then
  echo "ERROR: Java is missing. Install JDK 17." >&2; exit 2
fi
JAVA_MAJOR="$(java -version 2>&1 | awk -F '[\".]' '/version/ {print $2; exit}')"
if [[ "${JAVA_MAJOR:-0}" != "17" ]]; then
  echo "ERROR: JDK 17 is required by this build profile; detected major=${JAVA_MAJOR:-unknown}." >&2; exit 2
fi
SDK_ROOT="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
if [[ -z "$SDK_ROOT" || ! -d "$SDK_ROOT" ]]; then
  echo "ERROR: Android SDK is not configured (ANDROID_HOME/ANDROID_SDK_ROOT)." >&2; exit 2
fi
for required in "$SDK_ROOT/platforms/android-35" "$SDK_ROOT/build-tools/35.0.0"; do
  if [[ ! -d "$required" ]]; then
    echo "ERROR: Missing Android SDK component: $required" >&2; exit 2
  fi
done

if [[ -x "$ROOT/gradlew" ]]; then
  cd "$ROOT"
  ./gradlew --version
  ./gradlew assembleDebug --no-daemon
elif command -v gradle >/dev/null 2>&1; then
  gradle --version
  gradle assembleDebug --no-daemon
else
  echo "ERROR: Gradle Wrapper and Gradle executable are both missing." >&2
  exit 2
fi
APK="app/build/outputs/apk/debug/app-debug.apk"
if [[ ! -s "$APK" ]]; then
  echo "ERROR: Gradle returned success but debug APK is missing/empty: $APK" >&2; exit 3
fi
sha256sum "$APK"
echo "DEBUG APK READY: $APK"

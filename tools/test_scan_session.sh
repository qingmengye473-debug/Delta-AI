#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
TMP_DIR="$(mktemp -d)"
trap 'rm -rf "$TMP_DIR"' EXIT
kotlinc "$ROOT/tools/tests/AndroidPrefsStubs.kt" "$ROOT/app/src/main/java/com/example/deltaai/TradingScanSession.kt" "$ROOT/app/src/main/java/com/example/deltaai/TradingScanSessionPreferences.kt" "$ROOT/tools/tests/TradingScanSessionSmokeTest.kt" -include-runtime -d "$TMP_DIR/scan-session-test.jar"
java -jar "$TMP_DIR/scan-session-test.jar"

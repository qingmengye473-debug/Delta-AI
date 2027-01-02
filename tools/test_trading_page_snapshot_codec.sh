#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
TMP_DIR="$(mktemp -d)"
trap 'rm -rf "$TMP_DIR"' EXIT
kotlinc \
  "$ROOT/app/src/main/java/com/example/deltaai/MarketTextParser.kt" \
  "$ROOT/app/src/main/java/com/example/deltaai/TradingPageAccumulator.kt" \
  "$ROOT/app/src/main/java/com/example/deltaai/TradingPageSnapshotCodec.kt" \
  "$ROOT/tools/tests/TradingPageSnapshotCodecSmokeTest.kt" \
  -include-runtime -d "$TMP_DIR/trading-page-snapshot-codec-test.jar"
java -jar "$TMP_DIR/trading-page-snapshot-codec-test.jar"

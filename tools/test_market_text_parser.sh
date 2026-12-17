#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
TMP_DIR="$(mktemp -d)"
trap 'rm -rf "$TMP_DIR"' EXIT
kotlinc "$ROOT/app/src/main/java/com/example/deltaai/MarketTextParser.kt" "$ROOT/tools/tests/MarketTextParserSmokeTest.kt" -include-runtime -d "$TMP_DIR/market-parser-test.jar"
java -jar "$TMP_DIR/market-parser-test.jar"

#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
TMP_DIR="$(mktemp -d)"
trap 'rm -rf "$TMP_DIR"' EXIT
kotlinc "$ROOT/app/src/main/java/com/example/deltaai/PriceComparison.kt" "$ROOT/tools/tests/PriceComparisonSmokeTest.kt" -include-runtime -d "$TMP_DIR/price-comparison-test.jar"
java -jar "$TMP_DIR/price-comparison-test.jar"

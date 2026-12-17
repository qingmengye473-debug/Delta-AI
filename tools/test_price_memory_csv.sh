#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
kotlinc "$ROOT/app/src/main/java/com/example/deltaai/PriceMemoryCsvExporter.kt" "$ROOT/tools/tests/PriceMemoryCsvExporterTest.kt" -include-runtime -d "$TMP/test.jar"
java -jar "$TMP/test.jar"

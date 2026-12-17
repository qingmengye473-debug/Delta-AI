#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
TMP_DIR="$(mktemp -d)"
trap 'rm -rf "$TMP_DIR"' EXIT
kotlinc "$ROOT"/tools/tests/ocr_stubs/android/graphics/Bitmap.kt \
  "$ROOT"/tools/tests/ocr_stubs/com/google/mlkit/vision/common/InputImage.kt \
  "$ROOT"/tools/tests/ocr_stubs/com/google/mlkit/vision/text/chinese/ChineseTextRecognizerOptions.kt \
  "$ROOT"/tools/tests/ocr_stubs/com/google/mlkit/vision/text/Text.kt \
  "$ROOT"/tools/tests/ocr_stubs/com/google/mlkit/vision/text/TextRecognizer.kt \
  "$ROOT/app/src/main/java/com/example/deltaai/MarketTextParser.kt" \
  "$ROOT/app/src/main/java/com/example/deltaai/MarketOcrEngine.kt" \
  "$ROOT/tools/tests/MarketOcrEngineSmokeTest.kt" \
  -include-runtime -d "$TMP_DIR/market-ocr-engine-test.jar"
java -jar "$TMP_DIR/market-ocr-engine-test.jar"

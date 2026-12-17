from pathlib import Path
root = Path(__file__).resolve().parents[1]
gradle = (root / 'app/build.gradle.kts').read_text()
service = (root / 'app/src/main/java/com/example/deltaai/CaptureService.kt').read_text()
engine = (root / 'app/src/main/java/com/example/deltaai/MarketOcrEngine.kt').read_text()
parser = (root / 'app/src/main/java/com/example/deltaai/MarketTextParser.kt').read_text()
activity = (root / 'app/src/main/java/com/example/deltaai/MainActivity.kt').read_text()
screen = (root / 'app/src/main/java/com/example/deltaai/TradingScanScreen.kt').read_text()
settings = (root / 'app/src/main/java/com/example/deltaai/SettingsModel.kt').read_text()
checks = {
    'bundled Chinese ML Kit OCR dependency': 'com.google.mlkit:text-recognition-chinese:16.0.1' in gradle,
    'Chinese text recognizer used': 'ChineseTextRecognizerOptions.Builder().build()' in engine,
    'line confidence is preserved': 'line.confidence' in engine,
    'screen frame OCR is gated by all required switches and active scan session': all(token in service for token in ['masterEnabled(this)', 'isEnabled(this, "screen_capture")', 'isEnabled(this, "trade_scan")', 'isEnabled(this, "trade_ocr")', 'status == TradingScanSessionStatus.RUNNING']),
    'OCR sampling throttle is set to 2.5 seconds': 'OCR_SAMPLE_INTERVAL_MS = 2500L' in service,
    'captured images are converted and cropped for row padding': 'imageToBitmap(image)' in service and 'rowPadding' in service and 'Bitmap.createBitmap(padded' in service,
    'capture listener uses background frame handler': 'HandlerThread("DeltaAI-OCR-Frames")' in service and '}, frameHandler)' in service,
    'preview broadcast is package-targeted': 'ACTION_OCR_RESULT).setPackage(packageName)' in service,
    'activity receives preview broadcast': 'ocrResultReceiver' in activity and 'registerReceiver' in activity and 'EXTRA_OCR_PREVIEW' in activity,
    'OCR preview shown on transaction scan page': '交易行OCR预览' in screen and 'latestOcrText' in screen,
    'capture emits candidates but never writes price memory': 'manual confirmation required before saving' in service and 'PriceMemoryRepository' not in service and '未判断是游戏标价还是交易行价' in parser,
    'OCR setting marked implemented as preview': '中文OCR预览并提取数字候选' in settings and 'implemented = true' in settings,
    'recognized text lines are returned with numeric candidates': 'extractTextLines(lines)' in engine and 'EXTRA_OCR_TEXT_LINES' in service,
    'activity forwards recognized text lines to trading screen': 'getStringArrayListExtra(CaptureService.EXTRA_OCR_TEXT_LINES)' in activity and 'ocrTextLines = ocrTextLines' in activity,
    'recognized text can fill item name only by user tap': '用作物品名' in screen and 'itemName = line' in screen,
}
for name, ok in checks.items():
    print(('PASS' if ok else 'FAIL') + ': ' + name)
if not all(checks.values()):
    raise SystemExit(1)
print(f'Market OCR wiring checks passed: {len(checks)} checks.')

from pathlib import Path
root = Path(__file__).resolve().parents[1]
activity = (root / 'app/src/main/java/com/example/deltaai/MainActivity.kt').read_text()
screen = (root / 'app/src/main/java/com/example/deltaai/TradingScanScreen.kt').read_text()
checks = {
    'trading navigation route': 'currentPage = "trading"' in activity and 'TradingScanScreen(' in activity,
    'scan callbacks wired': all(name in activity for name in ['onStartScan = ::startTradingScan', 'onPauseScan = ::pauseTradingScan', 'onResumeScan = ::resumeTradingScan', 'onFinishScan = ::finishTradingScan', 'onRegisterPage = ::registerTradingPage']),
    'manual page count remains explicitly test-only': '手动登记已查看页面（测试计数）' in screen and '测试计数' in screen,
    'master toggle gates scan start': 'dependenciesReady = master && tradeScanEnabled && screenCaptureEnabled' in screen,
    'trade_scan and screen_capture dependencies required': 'tradeScanEnabled && screenCaptureEnabled' in screen,
    'start control gated': 'enabled = canStart' in screen,
    'pause resume finish controls present': all(text in screen for text in ['enabled = isRunning', 'enabled = isPaused && dependenciesReady', 'enabled = isRunning || isPaused']),
    'OCR preview is surfaced in scan page': 'latestOcrText' in activity and '交易行OCR预览' in screen,
    'restart restores active session paused': 'restoredScan.status == TradingScanSessionStatus.RUNNING' in activity and 'status = TradingScanSessionStatus.PAUSED' in activity,
    'module-off stops scan': 'key == "screen_capture" || key == "trade_scan"' in activity,
}
for name, ok in checks.items():
    print(('PASS' if ok else 'FAIL') + ': ' + name)
if not all(checks.values()):
    raise SystemExit(1)
print(f'Trading scan UI source checks passed: {len(checks)} checks.')

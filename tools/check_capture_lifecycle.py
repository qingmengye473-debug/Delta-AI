from pathlib import Path
p = Path('app/src/main/java/com/example/deltaai/CaptureService.kt').read_text()
checks = {
    'OCR success callback rechecks live switches and RUNNING session': 'projection != null && shouldRunTradingOcr()' in p,
    'OCR error callback rechecks live switches and RUNNING session': 'if (projection != null && shouldRunTradingOcr()) publishOcrError(error)' in p,
    'capture cleanup is idempotent': 'if (stopping) return' in p and '@Volatile private var stopping = false' in p,
    'VirtualDisplay released': 'virtualDisplay?.release()' in p,
    'ImageReader closed': 'imageReader?.close()' in p,
    'projection callback unregistered': 'unregisterCallback(projectionCallback!!)' in p or 'unregisterCallback(it)' in p,
    'MediaProjection stopped': 'projection?.stop()' in p,
    'OCR engine closed': 'marketOcr?.close()' in p,
}
for label, ok in checks.items():
    print(('PASS' if ok else 'FAIL') + ' ' + label)
if not all(checks.values()):
    raise SystemExit(1)

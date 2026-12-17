from pathlib import Path
import re
root = Path(__file__).resolve().parents[1]
profile = (root / "DEVICE_COMPATIBILITY_HYPEROS.md").read_text(encoding="utf-8")
gradle = (root / "app/build.gradle.kts").read_text(encoding="utf-8")
manifest = (root / "app/src/main/AndroidManifest.xml").read_text(encoding="utf-8")
service = (root / "app/src/main/java/com/example/deltaai/CaptureService.kt").read_text(encoding="utf-8")
checks = {
    "confirmed HyperOS profile documented": "HyperOS（用户确认" in profile,
    "unknown SKU and RAM explicitly left unknown": "RAM 容量" in profile and "4G / 5G" in profile,
    "arm64 target documented": "arm64-v8a" in profile,
    "no invented device RAM tuning": "不按未知 RAM 写死" in profile,
    "MediaProjection foreground permission declared": "FOREGROUND_SERVICE_MEDIA_PROJECTION" in manifest,
    "service declares mediaProjection type": 'android:foregroundServiceType="mediaProjection"' in manifest or 'android:foregroundServiceType="mediaProjection|microphone"' in manifest,
    "capture starts foreground with projection type": "FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION" in service,
    "capture cleanup releases virtual display and image reader": "virtualDisplay?.release()" in service and "imageReader?.close()" in service,
    "minimum API baseline remains explicit": bool(re.search(r"minSdk\s*=\s*26", gradle)),
}
for name, ok in checks.items():
    print(("PASS" if ok else "FAIL") + ": " + name)
if not all(checks.values()):
    raise SystemExit(1)
print(f"Device compatibility profile checks: {len(checks)} passed")

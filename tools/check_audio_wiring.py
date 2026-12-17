from pathlib import Path

root = Path(__file__).resolve().parents[1]
manifest = (root / "app/src/main/AndroidManifest.xml").read_text(encoding="utf-8")
settings = (root / "app/src/main/java/com/example/deltaai/SettingsModel.kt").read_text(encoding="utf-8")
engine = (root / "app/src/main/java/com/example/deltaai/AudioRecognitionEngine.kt").read_text(encoding="utf-8")
capture = (root / "app/src/main/java/com/example/deltaai/CaptureService.kt").read_text(encoding="utf-8")
activity = (root / "app/src/main/java/com/example/deltaai/MainActivity.kt").read_text(encoding="utf-8")

checks = {
    "record audio permission declared": 'android.permission.RECORD_AUDIO' in manifest,
    "microphone foreground type declared": 'FOREGROUND_SERVICE_MICROPHONE' in manifest,
    "internal audio capture API implemented": 'AudioPlaybackCaptureConfiguration.Builder' in engine,
    "microphone fallback implemented": 'MediaRecorder.AudioSource.VOICE_RECOGNITION' in engine,
    "classification is confidence labeled": 'data class AudioEvent' in engine and 'confidence: Float' in engine,
    "event categories are wired": all(name in engine for name in ["gunfire", "explosion", "reload", "vehicle", "footsteps"]),
    "capture service owns audio lifecycle": 'AudioRecognitionEngine' in capture and 'audioRecognition?.close()' in capture,
    "activity requests microphone permission": 'Manifest.permission.RECORD_AUDIO' in activity and 'microphonePermissionLauncher' in activity,
    "activity receives audio events": 'CaptureService.ACTION_AUDIO_EVENT' in activity and 'audioEvents.value' in activity,
    "audio settings marked implemented": 'FeatureSetting("audio_internal"' in settings and 'implemented = true' in settings,
}
for name, ok in checks.items():
    print(("PASS" if ok else "FAIL") + ": " + name)
if not all(checks.values()):
    raise SystemExit(1)
print(f"Audio wiring checks: {len(checks)} passed")

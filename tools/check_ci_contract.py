from pathlib import Path
root = Path(__file__).resolve().parents[1]
workflow = (root / ".github/workflows/build.yml").read_text(encoding="utf-8")
checks = {
    "workflow runs on push to main": "push:\n    branches: [ main ]" in workflow,
    "workflow supports manual dispatch": "workflow_dispatch:" in workflow,
    "Java 17 is configured": "java-version: '17'" in workflow,
    "Android API 35 platform and build tools installed": 'android-actions/setup-android@v3' in workflow and '"platforms;android-35"' in workflow and '"build-tools;35.0.0"' in workflow,
    "Gradle 8.11.1 configured": "gradle-version: '8.11.1'" in workflow,
    "source verification runs before Android build": workflow.index("./tools/verify_all.sh") < workflow.index("./tools/build_debug_apk.sh"),
    "build script enforces JDK 17, Gradle, SDK API 35 and verifies APK": all(token in (root / "tools/build_debug_apk.sh").read_text(encoding="utf-8") for token in ["JAVA_MAJOR", "command -v gradle", "platforms/android-35", "build-tools/35.0.0", "app-debug.apk", "sha256sum"]),
    "debug APK artifact is uploaded": "app/build/outputs/apk/debug/app-debug.apk" in workflow,
    "missing APK fails artifact upload": "if-no-files-found: error" in workflow,
}
for label, ok in checks.items():
    print(("PASS" if ok else "FAIL") + ": " + label)
if not all(checks.values()):
    raise SystemExit(1)
print(f"CI contract checks: {len(checks)} passed")

# Build status — V0.2.12 (build-entrypoint hardening, 2026-12-15)

- Android source version remains 0.2.12; no app behavior/version bump was made.
- Added `tools/build_debug_apk.sh` as a single build entry point. It requires JDK 17, Gradle, Android SDK API 35 and build-tools 35.0.0, runs `assembleDebug`, checks the APK is non-empty, and prints its SHA-256.
- GitHub Actions now invokes that script after installing the pinned build prerequisites and running source checks.
- CI contract checker updated for the new build entry point.
- This runner has Java 21, no Gradle executable, and no Android SDK. The build script is therefore expected to stop at its JDK preflight here; `assembleDebug` and APK generation remain NOT VERIFIED.
- Redmi Note 13 Pro target remains Snapdragon 7s Gen 2 / arm64-v8a based on previously confirmed information. 4G/5G SKU, RAM and exact HyperOS build remain unknown.

## Latest user-device feedback (2026-12-19)

- User reports that a downloaded APK installed and launched to the app interface. The exact APK version/commit used for this device test has not yet been identified; do not assume it is the current repository HEAD or V0.2.12 build.
- User reports that the screen-recognition/capture permission control appears greyed out and no permission prompt appears when attempting to start recognition. The user-facing status also shows "关闭" (off). This is a reported runtime/UI blocker, not yet independently reproduced or diagnosed.
- User reports that most modules still display "尚未接入" (not integrated). The only currently usable feature is audio recognition, but its classification is inaccurate: lobby music has been mistaken for gunfire, while some actual gunfire receives low similarity/confidence. Do not treat audio recognition as reliable or release-ready.
- User's explicit priority is to focus next on the marketplace/trading workflow, not to spend the next iteration polishing the unreliable audio feature.
- Immediate investigation order: (1) identify the exact APK/version and compare it with repository HEAD; (2) trace the disabled capture permission/start control and MediaProjection consent/service lifecycle; (3) make the marketplace workflow the primary functional path, including authorized screen capture, OCR candidate extraction, human confirmation of item/reference/market prices, local price-memory writes, and the two-sided 35% comparison; (4) validate each step on the target phone before marking it complete.
- Existing source-level checks and prior verification notes do not prove that the installed APK's runtime permissions, screen capture, OCR, marketplace flow, or audio classifier work on-device. Keep these items marked unverified until a reproducible device test is completed.
- Device baseline remains Redmi Note 13 Pro / Snapdragon 7s Gen 2 / arm64-v8a / HyperOS family. Exact variant, RAM, and HyperOS build remain unconfirmed.

# Build status — V0.2.12 (build-entrypoint hardening, 2026-12-15)

- Android source version remains 0.2.12; no app behavior/version bump was made.
- Added `tools/build_debug_apk.sh` as a single build entry point. It requires JDK 17, Gradle, Android SDK API 35 and build-tools 35.0.0, runs `assembleDebug`, checks the APK is non-empty, and prints its SHA-256.
- GitHub Actions now invokes that script after installing the pinned build prerequisites and running source checks.
- CI contract checker updated for the new build entry point.
- This runner has Java 21, no Gradle executable, and no Android SDK. The build script is therefore expected to stop at its JDK preflight here; `assembleDebug` and APK generation remain NOT VERIFIED.
- Redmi Note 13 Pro target remains Snapdragon 7s Gen 2 / arm64-v8a based on previously confirmed information. 4G/5G SKU, RAM and exact HyperOS build remain unknown.

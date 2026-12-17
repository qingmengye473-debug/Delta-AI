# Delta AI V0.2.12 — Build entrypoint hardening (2026-12-15)

## Changes
- Added `tools/build_debug_apk.sh` to centralize prerequisite checks, Gradle invocation, APK existence validation, and SHA-256 output.
- Updated GitHub Actions to use the same script after provisioning JDK 17, Gradle 8.11.1 and Android SDK API 35/build-tools 35.0.0.
- Updated CI contract checks to cover the build script contract.

## Validation
- CI contract check is run independently in this environment.
- Shell syntax is checked with `bash -n`.
- The Android build itself is not run here: this environment has Java 21, no Gradle executable and no Android SDK. The script intentionally requires JDK 17 and will fail preflight here.
- No APK is claimed or included.

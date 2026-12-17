# Delta AI V0.2.11 — Verification record (2026-12-10)

## Scope

This record documents checks executed against the V0.2.11 source archive. It does not claim an Android APK build or device test.

## Environment

- OpenJDK 21.0.12.1 available
- Kotlin compiler available
- `gradle` executable unavailable
- `gradlew` wrapper script absent from this archive
- Android SDK / `sdkmanager` unavailable
- `ANDROID_HOME` unset

## Checks that passed

- `tools/test_price_comparison.sh`: 8 checks
- `tools/test_price_memory_csv.sh`: 5 checks
- `tools/test_market_text_parser.sh`: 5 checks
- `tools/test_scan_session.sh`: 25 checks
- `tools/test_market_ocr_engine_stub.sh`: stub recognizer-to-preview callback passed (not a real ML Kit/device OCR test)
- `tools/check_settings_catalog.py`: 27 unique modules, dependency IDs resolved, 35% default, global-stop path present
- `tools/test_price_memory_schema.py`: 6 schema checks
- `tools/check_price_memory_wiring.py`: 14 checks
- `tools/check_market_ocr_wiring.py`: 12 checks
- `tools/check_trade_scan_ui.py`: 10 checks
- `tools/check_price_memory_export_wiring.py`: 5 checks
- `tools/check_csv_saf_wiring.py`: 8 checks
- `tools/check_capture_lifecycle.py`: 8 lifecycle assertions
- `tools/check_device_profile.py`: 9 checks
- `tools/check_release_metadata.py`: 4 checks
- `tools/check_ci_contract.py`: 8 checks
- `python3 -m py_compile tools/*.py`: passed
- ZIP archive integrity (`ZipFile.testzip`): passed; 85 entries in source archive

## Important limitation

A full `tools/verify_all.sh` invocation did not finish within the execution window on this runner. The component checks, release metadata check, and CI contract check were run separately and passed. Do not interpret this as a single uninterrupted full-suite pass.

## Not verified

- Android Gradle Plugin / Kotlin / Compose dependency resolution
- `gradle assembleDebug`
- APK generation, signing, installation, or runtime behavior
- Redmi Note 13 Pro / HyperOS behavior
- Real ML Kit OCR accuracy on game screenshots
- Internal game-audio capture availability or accuracy

## Next required build step

Run the checked-in GitHub Actions workflow on the repository's `main` branch or via manual dispatch. The workflow provisions Java 17, Android API 35, Build Tools 35.0.0, and Gradle 8.11.1, then runs source verification and `assembleDebug`. Review the actual job log before treating the APK as buildable.

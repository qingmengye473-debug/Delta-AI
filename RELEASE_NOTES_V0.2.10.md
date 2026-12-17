# Delta AI V0.2.10 — verification pipeline

Date: 2026-12-08

## Changes

- Added `tools/verify_all.sh` as a deterministic, fail-fast source-level verification entry point.
- Included price comparison, CSV export, parser, scan-session, OCR stub, settings catalog, SQLite schema, price-memory wiring, OCR wiring, trading UI, SAF export, capture lifecycle, device profile, and release metadata checks.
- Updated GitHub Actions to run the complete suite instead of a partial selection.
- The workflow still performs `gradle assembleDebug` after source checks; a green source suite is not represented as a successful APK build.

## Verification status

- Source-level checks: run locally for this package; see `VERIFICATION_V0.2.10.md`.
- Android Gradle build: not run in this environment (no Gradle executable, wrapper, or Android SDK available).
- Physical Redmi device / HyperOS validation: not run.

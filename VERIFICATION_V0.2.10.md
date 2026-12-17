# V0.2.10 verification report

Date: 2026-12-08

The following checks were run individually against the included source tree and returned exit code 0:

- Price comparison: 8 checks
- CSV exporter: 5 checks
- Market text parser: 5 checks
- Trading scan session: 25 checks
- OCR engine with stub ML Kit API: callback smoke test passed (stub only; not a real ML Kit/device OCR test)
- Settings catalog: 27 unique modules, dependency IDs, 35% default, global stop path
- Price-memory SQLite schema: 6 checks
- Price-memory wiring: 14 checks
- Market OCR wiring: 12 checks
- Trading scan UI: 10 checks
- Price-memory CSV wiring: 5 checks
- SAF CSV wiring: 8 checks
- Capture lifecycle: 7 checks
- Device profile: 9 checks
- Release metadata: 4 checks

Total explicitly counted assertions across suites: 118, plus the settings catalog inventory of 27 unique modules and the OCR stub callback smoke test.

Not verified:
- Android/Compose full compilation and `assembleDebug`.
- APK installation or runtime behavior.
- MediaProjection, SAF picker, background restrictions, or OCR on a physical Redmi Note 13 Pro.
- Internal game audio capture compatibility with any specific game.

Environment limitation: no `gradle` executable, Gradle wrapper, or Android SDK was present. Java 21 and `kotlinc` were present, but those alone cannot build this Android app.

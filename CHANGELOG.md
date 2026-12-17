# Delta AI Change Log

## V0.2.2 — 2026-11-29
- Added pure Kotlin trading scan-session state machine (IDLE/RUNNING/PAUSED/FINISHED).
- Added persisted session snapshot adapter (session ID, status, start/end/update timestamps, record count).
- Added transition guards and monotonic timestamp behavior.
- Added 25-check scan-session test suite including persistence round-trip via test-only Android SharedPreferences stubs.
- Corrected settings-center copy: the price-memory SQLite core exists, but its UI is not yet connected; settings reset does not erase price history.
- Android version metadata advanced to versionCode 3 / versionName 0.2.2.
- This update does not yet integrate a scan UI or screen OCR.

## V0.2.3 — Trading scan UI integration scaffold
- Added a dedicated Trading Scan navigation page.
- Connected persisted session state machine callbacks to Start/Pause/Resume/Finish controls.
- Added manual page-count registration for session testing; clearly labeled as not OCR.
- Added dependency gate requiring global run, trade_scan, and screen_capture; no dependency is silently enabled.
- Running sessions restored after process restart are converted to PAUSED.
- Bumped Android versionName to 0.2.3 and versionCode to 4.
- Android Gradle build and device validation are still pending.

## V0.2.4 — 2026-12-01
- Added bundled Chinese ML Kit OCR engine and visible text preview on the trading page.
- Sampled MediaProjection frames every 2.5 seconds at most, using a dedicated frame-reader thread.
- OCR only runs when the global switch, screen capture, trading scan, OCR switch, and active scan session are all enabled.
- Extracted numeric tokens as candidates with line confidence; no automatic assignment to price fields or SQLite writes.
- Added package-targeted OCR preview broadcasts, capture/OCR cleanup, parser smoke tests, and static wiring checks.
- Bumped versionCode to 5 and versionName to 0.2.4.
- Full Android Gradle build and device validation remain pending.


## V0.2.5 — 2026-12-02
- Added structured numeric OCR candidate transport with confidence values from the capture service to the trading screen.
- Added manual confirmation form for item name, game reference price, and market price; OCR does not auto-assign fields.
- Connected confirmed observations to local SQLite on a single background executor. Repeat confirmations update latest values and append history.
- Added local price-memory list/search, history count, stability display, manual reference-price correction, and manual market-price correction.
- Preserved manual reference-price lock and appended correction events to history.
- Added dependency gating for saving/correcting: global + screen capture + trade scan + trade OCR + trade memory must be manually enabled.
- Connected the independently switched 35% two-sided alert and fee/supply/authenticity warning.
- Added source wiring checks and expanded SQLite schema tests.
- Advanced Android versionCode to 6 / versionName to 0.2.5.
- Full Android Gradle build, real ML Kit runtime, and device validation are still pending.

## 0.2.6 - 2026-12-03
- Re-check live capture switches and RUNNING scan-session state inside asynchronous OCR success/error callbacks, preventing stale OCR results from being published after pause/finish or module shutdown.
- Make capture cleanup idempotent to guard against duplicate stop paths (user/system projection stop and service destruction).
- Add a focused source check for OCR callback gating and capture resource-release paths.
- Update GitHub Actions to provision Android SDK platform 35/build-tools 35.0.0 before attempting the debug APK build.
- Bump Android app version to 0.2.6 (versionCode 7).


## 0.2.7 - 2026-12-04
- Added a deterministic CSV serializer for local price-memory backups, including current item fields and every supplied observation row.
- CSV export includes UTF-8 BOM, stable column headers, explicit empty values for unknown fields, and RFC-style quoting for commas, quotes, and line breaks.
- Added a repository snapshot method that gathers each item and up to 1,000 history records before serialization; it performs no implicit file write or network request.
- Added five executable Kotlin serialization checks and included them in the core test runner.
- Bumped Android versionCode to 8 and versionName to 0.2.7.
- Android Gradle build, Android document-picker export UI, and device validation remain pending.

## 0.2.8 - 2026-12-05
- Connected the existing CSV snapshot exporter to Android Storage Access Framework using `ActivityResultContracts.CreateDocument`.
- Export snapshot is generated on the existing single-thread database executor; user chooses the destination and filename through the system document picker.
- Cancellation writes nothing; output uses UTF-8 and the CSV's existing BOM. No broad storage permission or network upload is introduced.
- Added static wiring checks for picker, stream, threading, cancellation, and permission scope.
- Bumped Android versionCode to 9 and versionName to 0.2.8.
- Full Android Gradle build and physical-device export validation remain pending.


## V0.2.9.1 — Build metadata and CI guardrails
- Fixed stale Android `versionName` so it matches the project `VERSION` file (0.2.9).
- Added a release metadata consistency check to GitHub Actions.
- Added CI timeout, missing-artifact failure, and 14-day APK artifact retention.
- No feature scope expansion; no Android APK build or physical-device validation was performed in this environment.

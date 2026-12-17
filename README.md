# Delta AI (烽火 AI) — Android observer assistant V0.2.12

## V0.2.5 in this source package
- Added structured OCR candidate transport (numeric values + per-line confidence) from the capture service to the trading UI.
- Added explicit human confirmation fields for item name, game reference price, and market price. OCR never assigns a price field automatically.
- Connected confirmed records to the existing local SQLite repository on a single background executor; every observation is appended to history and the latest confirmed market price is updated.
- Added read-only price-memory list, search, history count, stability display, manual reference-price correction, and manual latest-market-price correction.
- Manual reference prices remain protected from later OCR updates. Corrections append manual history observations.
- Connected the independently controlled 35% two-sided threshold display and separate fee/supply/authenticity warning.
- Price-memory writes and corrections require global run + screen capture + trade scan + trade OCR + trade memory switches. Missing dependencies are not auto-enabled.
- Added source-wiring checks and expanded SQLite schema tests for repeat scans, append-only history, manual reference lock, unique match keys, and cascade delete.

## V0.2.4 in this source package
- Added bundled Chinese-script ML Kit text recognition to the authorized MediaProjection frame stream.
- OCR is sampled no more frequently than every 2.5 seconds and runs on a dedicated frame-reader thread; it is gated by global run, screen capture, trading scan, trade OCR, and an active RUNNING scan session.
- The trading page now shows a text preview and numeric price candidates with OCR line confidence. Candidates are deliberately not mapped to item name/game price/market price and are not written to SQLite yet.
- The OCR result broadcast is package-targeted; capture stop releases the ImageReader, VirtualDisplay, OCR recognizer, and MediaProjection.
- The existing manual page-count button remains explicitly a test counter.
- The Chinese OCR model is bundled for offline availability after installation; this increases APK size.


## V0.2.2 base features
- Kotlin + Jetpack Compose dark tactical dashboard.
- User-approved MediaProjection screen capture scaffold. Only the gated transaction OCR path consumes sampled frames; no screen recording is stored.
- Settings center with search, categories, collapsible groups, independent module toggles, and persisted settings.
- Global run switch and one-tap stop-all; stop-all disables all modules and stops the screen capture service.
- Dependency warnings. Turning on a dependent module never silently enables its prerequisite.
- Performance-mode selection and trade threshold (default 35%) persist. Performance-mode behavior is not yet connected to model/scan scheduling.
- Trading OCR preview is wired; manually confirmed records now connect to local SQLite price memory and two-sided threshold display. External prices are not connected.

## Build
Open this folder in Android Studio, use JDK 17, Gradle 8.11.1 / AGP 8.9.2, and run `assembleDebug`. GitHub Actions is configured to run source/SQLite checks and build a debug APK on push to `main` or manual workflow dispatch. See `BUILD_STATUS.md` for what was and was not verified in this delivery.

Run local non-Android logic/source checks with `./tools/test_delta_core.sh` (requires JDK/Kotlin CLI and Python 3). This does not replace `gradle assembleDebug`.


## Device adaptation
Target device is tentatively Redmi Note 13 Pro. Variant (4G/5G), RAM, and HyperOS version remain unconfirmed. No device-specific performance assumptions are made yet.


## Safety scope
No formal-match live enemy localization assistance, wall vision, game memory reads, client modification, input simulation, auto aim, auto tracking, or auto shooting. Audio direction/range will only be reported if the signal supports it; uncertain results must remain uncertain.


## Android limitations
- MediaProjection requires explicit consent and the user can stop it.
- Internal playback capture depends on Android version and source app capture policy; if blocked, an explicitly granted microphone fallback can be offered.
- Foreground service is used for screen capture. Capture resources are released on stop/system revocation.

## Next milestones
1. Tighten the capture/scan lifecycle so pausing or finishing a scan stops OCR sampling promptly while keeping user-controlled capture state explicit.
2. Improve OCR candidate review with visible source-line context and duplicate-item matching assistance; retain manual confirmation as the write gate.
3. Add a browsable per-item history detail view and data export/delete controls with confirmation.
4. Run the full Android Gradle build and test MediaProjection + real bundled ML Kit on an Android device; Redmi variant/RAM/HyperOS must be confirmed first.
5. Add optional permitted audio input, event classification, time-linked summaries, and evidence-based risk/advice.
6. Performance tuning, release checks, and APK delivery.

## V0.2.3 scan-session UI
- A dedicated trading page is integrated with manual start/pause/resume/finish and manual page-count registration.
- Start is blocked unless global run, `trade_scan`, and `screen_capture` toggles are all enabled; missing prerequisites are shown and are never auto-enabled.
- Restored running sessions are paused on app startup.


## V0.2.5 — manual price confirmation and SQLite UI wiring
- OCR candidate values and confidence arrays are sent separately from preview text.
- Added manual item-name/reference-price/market-price confirmation; no automatic OCR field mapping.
- Confirmed records are written to SQLite on a background executor and keep observation history.
- Added price-memory list/search/history-count/stability display and manual price correction actions.
- Manual reference-price lock is preserved; correction actions are disabled unless the price-memory module and all dependencies are enabled.
- Two-sided 35% comparison and fee/supply/authenticity warning are independently gated by their own module switches.
- Added source wiring checks and expanded SQLite schema tests.
- Bumped versionCode to 6 and versionName to 0.2.5.
- Full Android Gradle build and device validation remain pending.

## V0.2.4 — Chinese OCR preview pipeline
- Added bundled `com.google.mlkit:text-recognition-chinese:16.0.1` and a Chinese `TextRecognizer` engine.
- MediaProjection frames are sampled at 2.5-second minimum intervals, converted to Bitmap with row-padding crop handling, and processed on a dedicated frame-reader thread.
- OCR is gated by global run + `screen_capture` + `trade_scan` + `trade_ocr` + active RUNNING scan session. No OCR is run for paused/finished sessions or disabled modules.
- OCR preview and numeric candidates (with line confidence) are surfaced in the trading page. No numeric field assignment or automatic database write occurs.
- Stop/revocation cleanup closes the capture surface, frame reader, OCR recognizer, and projection.
- Added parser smoke tests and source-wiring checks.


## OCR and capture check
Run:
```bash
./tools/test_market_text_parser.sh
python3 tools/check_market_ocr_wiring.py
python3 tools/test_market_ocr_engine_stub.sh
python3 tools/check_trade_scan_ui.py
python3 tools/check_price_memory_wiring.py
```
These validate pure text parsing and source wiring only; they do not replace an Android build or device test.

## V0.2.2 scan-session core
- Session state machine is implemented separately from the UI and does not capture or OCR the game screen.
- Session status, ID, timestamps, and record count can be persisted with `TradingScanSessionPreferences`.
- `tools/test_scan_session.sh` validates allowed/blocked transitions and record-count behavior.

## Local catalog check
Run `python3 tools/check_settings_catalog.py` to verify that settings keys are unique, dependency IDs resolve, the 35% default remains, and the global-stop path is present. This is a source consistency check only—not a Gradle build or Android UI test.

## V0.2.1 — Local price-memory foundation (new source milestone)
- Added a local SQLite schema and Kotlin `PriceMemoryRepository` for item-name/match-key records, reference prices, latest market prices, source, timestamps, scan count, OCR confidence, and retained observation history.
- Repeat scans update the current price fields while appending observations. Manual reference-price corrections are marked and are not overwritten by later OCR. Low-confidence records remain in history but do not become the promoted latest/reference values.
- Added stability calculation based on the modal value among the latest five valid market observations (only shown after at least two samples).
- Added a two-sided 35% gap comparison utility: both above and below thresholds can be flagged; missing/invalid prices remain unknown and low-confidence prices are explicitly unconfirmed.
- Added local smoke tests. At this 0.2.1 milestone, the database/repository had not yet been wired to the UI; later 0.2.4 added an OCR preview, but database recording still awaits manual confirmation UI.

Run these checks from the project root:
```bash
./tools/test_price_comparison.sh
python3 tools/test_price_memory_schema.py
python3 tools/check_settings_catalog.py
./tools/test_market_text_parser.sh
python3 tools/check_market_ocr_wiring.py
python3 tools/test_market_ocr_engine_stub.sh
python3 tools/check_trade_scan_ui.py
python3 tools/check_price_memory_wiring.py
```

The tests are local logic/schema checks; they are not a full Android build or device test.

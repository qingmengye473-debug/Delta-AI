# Delta AI V1 milestones

- [x] Scope: observation-only assistant; no game controls or cheating features.
- [x] Technical feasibility notes and permissions model.
- [x] Android Compose starter UI.
- [x] Screen-capture consent flow + MediaProjection foreground-service scaffold.
- [ ] Build on a real Android SDK environment and test capture lifecycle.
- [ ] Internal game-audio capture (AudioPlaybackCapture) + microphone fallback, opt-in.
- [ ] Audio event detection prototype and confidence labels.
- [x] Gated frame sampling + Chinese OCR preview integration (visible text/numeric candidates only).
- [ ] Visual HUD/scene/item interpretation and item/price field mapping.
- [ ] Time-linked event timeline, threat estimate, recommendation display.
- [ ] Testing, performance tuning, APK release.

This source scaffold was generated in the development environment, but it has not been compiled or run on an Android device yet.

## V0.2 milestone — independent module settings and local persistence
- [x] Independent module switches for screen capture, visual, audio, analysis, and marketplace functions.
- [x] SharedPreferences persistence for module switches, global switch, performance mode, and marketplace threshold.
- [x] Global stop action disables every module and stops the capture service.
- [x] Dependency warning messages; enabling a child never silently enables a dependency.
- [x] Searchable, category-grouped, collapsible settings center.
- [x] Performance mode selector (configuration only; optimization behavior not wired yet).
- [x] Data-management section and reset confirmation; reset settings does not erase local price history.
- [ ] Build and device test (not yet verified in this environment).

## V0.2.1 — local price-memory core
- [x] SQLite schema for item catalog + append-only scan/correction history.
- [x] Kotlin repository: repeated scan updates latest values and scan count; preserves history.
- [x] Manual reference price override; OCR cannot overwrite manual reference values.
- [x] Confidence gate (0.65 for latest market price; 0.80 for reference price).
- [x] Match-key uniqueness, editable identity, search/list, history, delete with cascade.
- [x] Stability indicator (modal-price share across last five valid market samples; hidden/unknown with fewer than two samples).
- [x] 35% two-sided threshold math, missing-price unknown, low-confidence unconfirmed.
- [x] Python schema smoke test and Kotlin pure logic smoke tests.
- [x] Wire repository to manual-confirm price-memory UI; repeat scans append history and update latest confirmed values.
- [ ] Full Android Gradle build and device test.

## V0.2.2 — Trading scan-session core (2026-11-29)
- [x] Pure Kotlin scan-session state machine: IDLE → RUNNING → PAUSED → RUNNING → FINISHED.
- [x] Reject invalid transitions (double-start, pause while idle, record while paused/finished).
- [x] Count records only while a session is active; timestamps are monotonic within the session.
- [x] SharedPreferences adapter persists session ID/status/timestamps/record count and validates restored state.
- [ ] Integrate controller into the trading UI and manual OCR-entry screen.
- [ ] Wire real visible-page OCR into the scan session; this stage is state management only.

Verification: `tools/test_scan_session.sh` compiles and executes the pure Kotlin state-machine smoke tests. Android SDK/Gradle build remains unavailable in this run environment.


## V0.2.3 progress — Trading session UI scaffold (2026-11-30)
- [x] Dedicated Trading Scan page with start/pause/resume/finish controls.
- [x] Dependency gate: master + trade_scan + screen_capture switches.
- [x] Manual visible-page count for session-control tests, explicitly not OCR.
- [x] Persist session state; restored RUNNING state becomes PAUSED after restart.
- [ ] Connect authorized capture lifecycle to scan session.
- [ ] Implement OCR for item name and both prices.
- [x] Manually confirm OCR candidates, map fields, and wire confirmed observations to SQLite price memory and 35% threshold UI.
- [ ] Full Android Gradle build and device test.


## V0.2.4 — Chinese OCR preview (2026-12-01)
- [x] Added bundled Chinese ML Kit OCR dependency and engine.
- [x] Frame reader uses a dedicated HandlerThread and throttles OCR to at least 2.5 seconds between samples.
- [x] Gate OCR on master, screen capture, trade scan, trade OCR, and RUNNING session status.
- [x] Surface OCR text and numeric candidates in the trading scan page.
- [x] Candidate confidence and source line preserved; candidates are not assigned to item/game-price/market-price fields.
- [x] Added parser smoke test (5 checks) and OCR wiring static check (12 checks).
- [ ] Android Gradle build, MediaProjection/OCR runtime test, and real-device validation.
- [ ] Confirmed OCR candidate-to-field UI and SQLite write with user correction.

Verification for V0.2.4: parser, wiring, trading UI, scan-session, price comparison, price-memory schema, and settings catalog checks passed. Android SDK/Gradle and device validation are still pending.


## V0.2.5 — manual confirmation and price-memory wiring (2026-12-02)
- [x] Capture service sends structured numeric candidates and confidence values separately from preview text.
- [x] Trading page lets the user assign each candidate to reference price or market price; item name and field mapping require human confirmation.
- [x] Confirmed records are written to local SQLite from a single background executor.
- [x] Repeated confirmations update latest confirmed values and append history observations.
- [x] Price list/search, history count, stability, manual reference-price lock, and market-price correction are surfaced.
- [x] Price-memory write/edit actions require all relevant switches; turning off the module leaves the list read-only.
- [x] The 35% high/low alerts and fee/supply/authenticity warnings each obey their own switches.
- [ ] Full Android Gradle build and runtime test with actual ML Kit dependency.
- [ ] MediaProjection and OCR test on Redmi Note 13 Pro after variant/RAM/HyperOS confirmation.

Verification for V0.2.5: local Kotlin smoke tests and Python SQLite/source-wiring checks are run separately. These checks do not replace a full Android Gradle build or device test.

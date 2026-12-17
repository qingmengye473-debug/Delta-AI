# Delta AI V0.2.13 — Price OCR Trial Preparation

## Scope

This iteration advances the transaction-market OCR trial workflow without claiming a packaged APK.

- Chinese ML Kit OCR now returns normalized, de-duplicated visible text lines alongside numeric price candidates.
- The capture service broadcasts those text lines to the app while the existing master/module/session gates are active.
- The trading scan screen lets the user tap a recognized text line to fill the item-name field. The user must still review and confirm all fields before saving; OCR never writes to price memory automatically.
- Version metadata advanced to 0.2.13.

## Verification

Passed in this environment:
- Market text parser smoke tests: 6 checks.
- OCR engine callback smoke test using local ML Kit API stubs. This verifies callback/data plumbing only, not real ML Kit model accuracy.
- Market OCR wiring checks: 12 checks.
- Trading scan UI checks: 10 checks.
- Capture lifecycle checks: 8 checks.

Not verified:
- Android Gradle compilation / APK packaging.
- Real-device MediaProjection capture and Chinese OCR accuracy.
- Redmi Note 13 Pro installation and performance.

## User trial flow (once APK is built)

1. Enable the global switch, screen capture, trading scan, OCR and price memory modules manually.
2. Start a trading scan session, then grant Android screen-capture permission.
3. Open a visible market page.
4. Tap a recognized text line to fill the item name; select numeric candidates as reference or market price.
5. Review and manually confirm before saving to local price memory.

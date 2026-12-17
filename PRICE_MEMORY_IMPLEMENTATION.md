# Delta AI Price-memory implementation note (V0.2.1 core, V0.2.5 UI wiring)

## What is implemented
- `app/src/main/assets/price_memory_schema.sql`: SQLite tables for `price_items` and `price_observations`; indexes; unique match key; foreign-key cascade.
- `app/src/main/java/com/example/deltaai/PriceMemoryDb.kt`: Android `SQLiteOpenHelper` and `PriceMemoryRepository`.
- `PriceScanObservation`: scan input accepts item name/key, optional game/reference and market price, source, confidence, timestamp, session ID, note.
- Scan history is append-only. A duplicate key updates item name, timestamp, source, count, and confidence. Latest market price is promoted only at confidence >= 0.65; reference price only at confidence >= 0.80 and when it is not manually pinned.
- `setReferencePrice` supports manual correction/pinning; pass `null` to clear and let future scans repopulate.
- `correctLatestMarketPrice` adds a manual history row; `updateItemIdentity` edits name/key without silently merging duplicate histories.
- Search/list, item detail, history, delete are provided. Deleting an item cascades to its history.
- Stability percentage is the most frequent value among the last five non-null market-price observations; it remains unknown with fewer than two observations.
- `PriceComparison.kt` computes absolute gap and signed percentage; ABOVE and BELOW both flag at `abs(gap%) >= threshold` (default 35%). Missing/invalid reference is UNKNOWN; confidence below 0.65 is LOW_CONFIDENCE.

## V0.2.5 UI connection
- The trading page now receives structured numeric OCR candidates and confidence values from the authorized capture service.
- OCR candidates remain unclassified. The user must manually enter/confirm the item name and explicitly assign candidates to reference price or market price.
- Only the explicit confirmation action calls `PriceMemoryRepository.recordScan`; the capture service itself never writes to the database.
- Confirmed records are written on a single background executor. Repeated confirmations update the latest accepted market price and append a history row.
- The UI shows local items, search, history count, stability, and 35% ABOVE/BELOW/WITHIN/UNKNOWN states when the separate alerts module is enabled.
- Reference-price and market-price correction actions append manual history rows. Manual reference prices are protected from later OCR updates until cleared.
- Writes and corrections are blocked unless the global, screen-capture, trade-scan, trade-OCR, and trade-memory switches are all enabled. The list remains readable when the write module is off.

No external price provider is used. Missing external values remain unknown; no price or transaction authenticity is invented.


## Confidence policy
- Raw observations retain their source confidence.
- Low-confidence scans can be kept in history for later review but cannot become the latest market price or a reference price.
- A reference price set manually is protected from OCR updates until explicitly cleared.
- This repository is offline/local-only; missing prices stay null, not guessed.

## Validation
- `tools/test_price_memory_schema.py` exercises the schema in SQLite: create, append-only history, latest-price update, manual reference lock, unique key, foreign-key cascade.
- `tools/check_price_memory_wiring.py` checks the explicit manual-confirmation path, independent module gates, correction actions, and history/alert display wiring.
- `tools/test_price_comparison.sh` compiles the pure Kotlin comparison logic and runs boundary/unknown/confidence tests.
- Android repository source was syntax-checked against minimal API stubs. This is not an Android SDK compile.

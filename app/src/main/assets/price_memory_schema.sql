CREATE TABLE IF NOT EXISTS price_items (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    item_name TEXT NOT NULL,
    match_key TEXT NOT NULL UNIQUE,
    reference_price INTEGER,
    reference_is_manual INTEGER NOT NULL DEFAULT 0 CHECK (reference_is_manual IN (0, 1)),
    latest_market_price INTEGER,
    updated_at_ms INTEGER NOT NULL,
    source TEXT NOT NULL DEFAULT 'unknown',
    scan_count INTEGER NOT NULL DEFAULT 0 CHECK (scan_count >= 0),
    last_confidence REAL NOT NULL DEFAULT 0.0 CHECK (last_confidence >= 0.0 AND last_confidence <= 1.0),
    created_at_ms INTEGER NOT NULL
);

CREATE TABLE IF NOT EXISTS price_observations (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    item_id INTEGER NOT NULL REFERENCES price_items(id) ON DELETE CASCADE,
    observed_reference_price INTEGER,
    observed_market_price INTEGER,
    observed_at_ms INTEGER NOT NULL,
    source TEXT NOT NULL,
    confidence REAL NOT NULL CHECK (confidence >= 0.0 AND confidence <= 1.0),
    scan_session_id TEXT,
    is_manual INTEGER NOT NULL DEFAULT 0 CHECK (is_manual IN (0, 1)),
    note TEXT
);


CREATE INDEX IF NOT EXISTS idx_price_observations_item_time
    ON price_observations(item_id, observed_at_ms DESC);
CREATE INDEX IF NOT EXISTS idx_price_items_name
    ON price_items(item_name);

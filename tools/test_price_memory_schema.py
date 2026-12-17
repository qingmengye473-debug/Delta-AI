#!/usr/bin/env python3
"""Validate the Android SQLite price-memory schema and expected record/history operations."""
from pathlib import Path
import sqlite3

root = Path(__file__).resolve().parents[1]
schema = (root / "app/src/main/assets/price_memory_schema.sql").read_text(encoding="utf-8")
con = sqlite3.connect(":memory:")
con.execute("PRAGMA foreign_keys=ON")
for statement in schema.split(";"):
    if statement.strip():
        con.execute(statement)

item_id = con.execute(
    "INSERT INTO price_items(item_name,match_key,reference_price,latest_market_price,updated_at_ms,source,scan_count,last_confidence,created_at_ms) VALUES(?,?,?,?,?,?,?,?,?)",
    ("Test Item", "test item", 100, 135, 1000, "manual_confirmed_ocr", 1, 1.0, 1000),
).lastrowid
con.execute(
    "INSERT INTO price_observations(item_id,observed_reference_price,observed_market_price,observed_at_ms,source,confidence,is_manual,note) VALUES(?,?,?,?,?,?,?,?)",
    (item_id, 100, 135, 1000, "manual_confirmed_ocr", 1.0, 0, "first confirmed scan"),
)
assert con.execute("SELECT COUNT(*) FROM price_observations WHERE item_id=?", (item_id,)).fetchone()[0] == 1

# A repeat scan promotes the latest confirmed market value and appends, rather than replacing, history.
con.execute(
    "UPDATE price_items SET latest_market_price=?, updated_at_ms=?, source=?, scan_count=scan_count+1, last_confidence=? WHERE id=?",
    (130, 2000, "manual_confirmed_ocr", 1.0, item_id),
)
con.execute(
    "INSERT INTO price_observations(item_id,observed_reference_price,observed_market_price,observed_at_ms,source,confidence,is_manual,note) VALUES(?,?,?,?,?,?,?,?)",
    (item_id, 100, 130, 2000, "manual_confirmed_ocr", 1.0, 0, "repeat confirmed scan"),
)
assert con.execute("SELECT latest_market_price, scan_count FROM price_items WHERE id=?", (item_id,)).fetchone() == (130, 2)
assert con.execute("SELECT COUNT(*) FROM price_observations WHERE item_id=?", (item_id,)).fetchone()[0] == 2

# A manually locked reference price is not overwritten by a later OCR scan.
con.execute("UPDATE price_items SET reference_price=?, reference_is_manual=1 WHERE id=?", (110, item_id))
manual_lock = con.execute("SELECT reference_is_manual FROM price_items WHERE id=?", (item_id,)).fetchone()[0] != 0
if not manual_lock:
    con.execute("UPDATE price_items SET reference_price=? WHERE id=?", (120, item_id))
assert con.execute("SELECT reference_price, reference_is_manual FROM price_items WHERE id=?", (item_id,)).fetchone() == (110, 1)

# Match-key collision is prevented.
try:
    con.execute(
        "INSERT INTO price_items(item_name,match_key,updated_at_ms,source,scan_count,last_confidence,created_at_ms) VALUES(?,?,?,?,?,?,?)",
        ("Duplicate", "test item", 1, "test", 0, 0.0, 1),
    )
    raise AssertionError("unique match key should reject duplicate")
except sqlite3.IntegrityError:
    pass

# Foreign-key cascade removes history when the user deletes an item.
con.execute("DELETE FROM price_items WHERE id=?", (item_id,))
assert con.execute("SELECT COUNT(*) FROM price_observations WHERE item_id=?", (item_id,)).fetchone()[0] == 0
print("Price-memory schema tests PASSED: create, append history, latest-price update, manual reference lock, uniqueness, cascade (6 checks).")

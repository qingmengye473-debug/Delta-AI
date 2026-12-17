#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"
./tools/test_price_comparison.sh
./tools/test_price_memory_csv.sh
python3 ./tools/check_price_memory_export_wiring.py
python3 ./tools/test_price_memory_schema.py
python3 ./tools/check_settings_catalog.py
python3 ./tools/check_price_memory_wiring.py
./tools/test_market_text_parser.sh
python3 ./tools/check_market_ocr_wiring.py
./tools/test_market_ocr_engine_stub.sh
python3 ./tools/check_trade_scan_ui.py
./tools/test_scan_session.sh
python3 ./tools/check_csv_saf_wiring.py

#!/usr/bin/env bash
# Deterministic source-level verification. This does NOT replace an Android Gradle build.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"
run() { echo; echo "===== $* ====="; "$@"; }
run bash tools/test_price_comparison.sh
run bash tools/test_price_memory_csv.sh
run bash tools/test_market_text_parser.sh
run bash tools/test_trading_page_accumulator.sh
run bash tools/test_trading_page_snapshot_codec.sh
run bash tools/test_scan_session.sh
run bash tools/test_market_ocr_engine_stub.sh
run python3 tools/check_settings_catalog.py
run python3 tools/test_price_memory_schema.py
run python3 tools/check_price_memory_wiring.py
run python3 tools/check_market_ocr_wiring.py
run python3 tools/check_trade_scan_ui.py
run python3 tools/check_price_memory_export_wiring.py
run python3 tools/check_csv_saf_wiring.py
run python3 tools/check_capture_lifecycle.py
run python3 tools/check_audio_wiring.py
run python3 tools/check_device_profile.py
run python3 tools/check_release_metadata.py
run python3 tools/check_ci_contract.py

echo
echo 'ALL SOURCE-LEVEL CHECKS PASSED.'
echo 'Reminder: Android Gradle assembleDebug and physical-device validation are separate required gates.'

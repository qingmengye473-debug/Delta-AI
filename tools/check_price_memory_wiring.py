#!/usr/bin/env python3
"""Source-level checks for the V0.2.5 manual-confirmation to SQLite path."""
from pathlib import Path

root = Path(__file__).resolve().parents[1]
main = (root / "app/src/main/java/com/example/deltaai/MainActivity.kt").read_text(encoding="utf-8")
screen = (root / "app/src/main/java/com/example/deltaai/TradingScanScreen.kt").read_text(encoding="utf-8")
capture = (root / "app/src/main/java/com/example/deltaai/CaptureService.kt").read_text(encoding="utf-8")
repo = (root / "app/src/main/java/com/example/deltaai/PriceMemoryDb.kt").read_text(encoding="utf-8")
settings = (root / "app/src/main/java/com/example/deltaai/SettingsModel.kt").read_text(encoding="utf-8")

checks = {
    "capture sends numeric OCR candidate values": "EXTRA_OCR_VALUES" in capture and "toLongArray()" in capture,
    "capture sends OCR confidence values": "EXTRA_OCR_CONFIDENCES" in capture and "toFloatArray()" in capture,
    "activity receives structured OCR candidates": "getLongArrayExtra(CaptureService.EXTRA_OCR_VALUES)" in main and "OcrPriceCandidate(value" in main,
    "UI lets user map candidates to both price fields": "referenceInput = candidate.value.toString()" in screen and "marketInput = candidate.value.toString()" in screen,
    "UI requires explicit user confirmation": "确认并写入本地价格记忆" in screen and "未确认的数据不会写入价格记忆" in screen,
    "database writes are performed through repository": "priceMemoryRepository.recordScan(" in main and "PriceScanObservation(" in main,
    "manual confirmation preserves OCR confidence in note": "所选OCR候选最低置信度" in main and "未使用OCR数字候选" in main,
    "price memory requires its own switch and dependencies": 'modules["trade_memory"] == true' in main and 'modules["trade_ocr"] == true' in main,
    "reference and market corrections are wired": "setReferencePrice(itemId, price" in main and "correctLatestMarketPrice(itemId, price" in main,
    "reference manual lock remains protected": "!existing.referenceIsManual" in repo,
    "history count is exposed to UI": "historyCount = historyCountFor(db, id)" in repo and "历史记录：${item.historyCount}" in screen,
    "threshold alerts are independently gated": "if (alertsEnabled)" in screen and 'FeatureSetting("trade_alerts"' in settings,
    "fee and supply warning is independently gated": "if (feeWarningEnabled)" in screen and 'FeatureSetting("trade_fee_warning"' in settings,
    "capture service does not auto-save price memory": "PriceMemoryRepository" not in capture and "recordScan(" not in capture,
}

for name, ok in checks.items():
    print(("PASS" if ok else "FAIL") + ": " + name)
if not all(checks.values()):
    raise SystemExit(1)
print(f"Price-memory wiring checks passed: {len(checks)} checks.")

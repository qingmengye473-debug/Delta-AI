from pathlib import Path
root = Path(__file__).resolve().parents[1]
repo = (root / "app/src/main/java/com/example/deltaai/PriceMemoryDb.kt").read_text()
exporter = (root / "app/src/main/java/com/example/deltaai/PriceMemoryCsvExporter.kt").read_text()
assert "fun exportCsv()" in repo
assert "PriceMemoryCsvExporter.export(items, histories)" in repo
assert "replace(\"\\\"\", \"\\\"\\\"\")" in exporter
assert "\\uFEFF" in exporter
assert "observed_market_price" in exporter
print("Price-memory CSV wiring: 5 source checks passed")

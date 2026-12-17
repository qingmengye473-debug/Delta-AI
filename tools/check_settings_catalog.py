#!/usr/bin/env python3
"""Lightweight consistency checks for the Delta AI V0.2 settings catalog.

This is not an Android build or UI test; it checks catalog IDs and dependencies.
"""
from pathlib import Path
import re
import sys

root = Path(__file__).resolve().parents[1]
model = root / "app/src/main/java/com/example/deltaai/SettingsModel.kt"
activity = root / "app/src/main/java/com/example/deltaai/MainActivity.kt"
text = model.read_text(encoding="utf-8")
main = activity.read_text(encoding="utf-8")
pattern = re.compile(r'FeatureSetting\("([^"\n]+)"[^\n]*?FeatureCategory\.([A-Z]+)(?:,\s*listOf\(([^)]*)\))?(?:,\s*DependencyRule\.([A-Z]+))?', re.M)
entries = pattern.findall(text)
keys = [entry[0] for entry in entries]
errors = []
if not entries:
    errors.append("No FeatureSetting entries parsed")
if len(keys) != len(set(keys)):
    duplicates = sorted({k for k in keys if keys.count(k) > 1})
    errors.append(f"Duplicate keys: {duplicates}")
known = set(keys)
for key, _category, dep_blob, _rule in entries:
    deps = re.findall(r'"([^"]+)"', dep_blob)
    for dep in deps:
        if dep not in known:
            errors.append(f"{key} references missing dependency {dep}")
expected = {"screen_capture", "visual_hud", "audio_internal", "audio_microphone", "audio_classification", "analysis_fusion", "trade_scan", "trade_ocr", "trade_memory", "trade_alerts", "trade_fee_warning"}
missing = expected - known
if missing:
    errors.append(f"Expected modules missing: {sorted(missing)}")
if 'FeatureCatalog.all.forEach { putBoolean("module_${it.key}", false) }' not in text:
    errors.append("stopAll() must turn off every module key")
if 'getInt(KEY_THRESHOLD, 35)' not in text:
    errors.append("Default marketplace threshold must remain 35%")
if 'fun unmetFor(key: String, visiting: Set<String>)' not in main:
    errors.append("Dependency warnings must resolve transitive dependencies")
if 'onStopAll' not in main or 'stopService(Intent(this, CaptureService::class.java))' not in main:
    errors.append("Global stop must stop the capture service")
if errors:
    print("Settings catalog check FAILED:")
    for error in errors:
        print(" -", error)
    sys.exit(1)
print(f"Settings catalog check PASSED: {len(keys)} unique modules, dependency IDs resolved, 35% default, global-stop path present.")

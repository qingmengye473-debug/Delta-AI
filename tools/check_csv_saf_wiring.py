from pathlib import Path
p = Path('app/src/main/java/com/example/deltaai/MainActivity.kt').read_text()
checks = {
    'CreateDocument SAF contract': 'ActivityResultContracts.CreateDocument("text/csv")' in p,
    'user-selected output stream': 'contentResolver.openOutputStream(uri, "wt")' in p,
    'UTF-8 writer': 'bufferedWriter(Charsets.UTF_8)' in p,
    'snapshot generated off main thread': 'priceDbExecutor.execute {\n            val result = runCatching { priceMemoryRepository.exportCsv() }' in p,
    'document picker launched after snapshot': 'csvExportLauncher.launch("DeltaAI_price_memory_' in p,
    'cancel does not write file': 'CSV 导出已取消，未写入文件。' in p,
    'export action exposed in settings': 'Button(onClick = onExportCsv' in p,
    'no broad storage permission added': 'MANAGE_EXTERNAL_STORAGE' not in Path('app/src/main/AndroidManifest.xml').read_text(),
}
for name, ok in checks.items():
    print(('PASS' if ok else 'FAIL') + ' ' + name)
if not all(checks.values()):
    raise SystemExit(1)
print(f'{len(checks)} CSV SAF wiring checks passed')

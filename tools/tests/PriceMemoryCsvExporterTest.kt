package com.example.deltaai

data class PriceMemoryItem(val id: Long, val itemName: String, val matchKey: String, val referencePrice: Long?, val referenceIsManual: Boolean, val latestMarketPrice: Long?, val updatedAtMs: Long, val source: String, val scanCount: Long, val lastConfidence: Float, val stabilityPercent: Int?, val stabilitySamples: Int, val historyCount: Int = 0)
data class PriceHistoryRecord(val id: Long, val referencePrice: Long?, val marketPrice: Long?, val observedAtMs: Long, val source: String, val confidence: Float, val scanSessionId: String?, val isManual: Boolean, val note: String?)

fun main() {
    val item = PriceMemoryItem(7, "医疗,高级", "medical", 100, true, 135, 2000, "manual", 2, 1f, 100, 2, 2)
    val history = listOf(
        PriceHistoryRecord(1, 100, 130, 1000, "screen_ocr", .92f, "session-1", false, "普通记录"),
        PriceHistoryRecord(2, null, 135, 2000, "manual", 1f, null, true, "修正\n含逗号,和\"引号\"")
    )
    val csv = PriceMemoryCsvExporter.export(listOf(item), mapOf(7L to history))
    check(csv.startsWith("\uFEFFitem_id,item_name"))
    check(csv.contains("\"医疗,高级\""))
    check(csv.contains("\"修正\n含逗号,和\"\"引号\"\"\""))
    check(csv.lines().size >= 4)
    check(csv.contains("session-1"))
    println("PriceMemoryCsvExporter: 5 checks passed")
}

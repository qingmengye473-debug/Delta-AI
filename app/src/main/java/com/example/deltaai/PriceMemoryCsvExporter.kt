package com.example.deltaai

/** CSV serialization for user-requested local backup. No network or implicit file writes. */
object PriceMemoryCsvExporter {
    private val headers = listOf(
        "item_id", "item_name", "match_key", "reference_price", "latest_market_price",
        "observed_reference_price", "observed_market_price", "observed_at_ms",
        "source", "confidence", "scan_session_id", "is_manual", "note"
    )

    fun export(items: List<PriceMemoryItem>, histories: Map<Long, List<PriceHistoryRecord>>): String {
        val out = StringBuilder("\uFEFF")
        out.append(headers.joinToString(",", transform = ::cell)).append("\r\n")
        items.sortedBy { it.id }.forEach { item ->
            val records = histories[item.id].orEmpty().sortedWith(compareBy<PriceHistoryRecord> { it.observedAtMs }.thenBy { it.id })
            if (records.isEmpty()) {
                out.append(row(item, null)).append("\r\n")
            } else {
                records.forEach { out.append(row(item, it)).append("\r\n") }
            }
        }
        return out.toString()
    }

    private fun row(item: PriceMemoryItem, record: PriceHistoryRecord?): String = listOf(
        item.id.toString(), item.itemName, item.matchKey,
        item.referencePrice?.toString().orEmpty(), item.latestMarketPrice?.toString().orEmpty(),
        record?.referencePrice?.toString().orEmpty(), record?.marketPrice?.toString().orEmpty(),
        record?.observedAtMs?.toString().orEmpty(), record?.source.orEmpty(),
        record?.confidence?.toString().orEmpty(), record?.scanSessionId.orEmpty(),
        record?.isManual?.let { if (it) "1" else "0" }.orEmpty(), record?.note.orEmpty()
    ).joinToString(",", transform = ::cell)

    private fun cell(value: String): String {
        val escaped = value.replace("\"", "\"\"")
        return if (escaped.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) "\"$escaped\"" else escaped
    }
}

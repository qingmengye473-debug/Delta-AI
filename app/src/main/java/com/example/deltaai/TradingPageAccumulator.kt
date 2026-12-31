package com.example.deltaai

/** Immutable OCR snapshot for one currently visible trading-hall page. */
data class TradingPageSnapshot(
    val sessionId: String,
    val capturedAtMs: Long,
    val textLines: List<String>,
    val candidates: List<OcrPriceCandidate>
) {
    init {
        require(sessionId.isNotBlank()) { "扫描会话不能为空" }
        require(capturedAtMs >= 0L) { "采集时间不能为负数" }
    }

    /** Stable content key: excludes capture time so repeated frames of the same page deduplicate. */
    fun contentKey(): String = buildString {
        append(textLines.joinToString("|") { normalize(it) })
        append("#")
        candidates.forEach { token ->
            append(token.value).append(':')
            append(normalize(token.sourceLine)).append(':')
            append(token.left ?: -1).append(',')
            append(token.top ?: -1).append(',')
            append(token.right ?: -1).append(',')
            append(token.bottom ?: -1).append(';')
        }
    }

    private fun normalize(value: String): String = value.trim().replace(Regex("\\s+"), " ")
}

enum class PageSubmitStatus { ACCEPTED, DUPLICATE, SESSION_MISMATCH, SCANNING_PAUSED }

data class PageSubmitResult(val status: PageSubmitStatus, val acceptedPageCount: Int)

/** In-memory session deduplicator. Persistence and price writes are deliberately separate. */
class TradingPageAccumulator(private val sessionId: String) {
    private val seenKeys = LinkedHashSet<String>()
    val acceptedPageCount: Int get() = seenKeys.size

    init { require(sessionId.isNotBlank()) { "扫描会话不能为空" } }

    fun submit(snapshot: TradingPageSnapshot, sessionRunning: Boolean): PageSubmitResult {
        if (snapshot.sessionId != sessionId) return PageSubmitResult(PageSubmitStatus.SESSION_MISMATCH, acceptedPageCount)
        if (!sessionRunning) return PageSubmitResult(PageSubmitStatus.SCANNING_PAUSED, acceptedPageCount)
        val added = seenKeys.add(snapshot.contentKey())
        return PageSubmitResult(if (added) PageSubmitStatus.ACCEPTED else PageSubmitStatus.DUPLICATE, acceptedPageCount)
    }

    fun reset() { seenKeys.clear() }
}

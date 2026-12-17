package com.example.deltaai

/** Pure text helpers shared by OCR and tests. Numeric matches remain candidates, not field assignments. */
data class OcrPriceCandidate(val value: Long, val confidence: Float)

data class MarketPriceToken(
    val raw: String,
    val value: Long,
    val sourceLine: String,
    val lineConfidence: Float
)

object MarketTextParser {
    private val priceTokenRegex = Regex("(?<![\\d.,])(?:[¥￥$]\\s*)?(\\d{1,3}(?:,\\d{3})+|\\d{1,9})(?![\\d.,])")

    fun extractTextLines(lines: List<Pair<String, Float>>, maxLines: Int = 24): List<String> =
        lines.asSequence()
            .map { normalizeVisibleText(it.first) }
            .filter { it.isNotBlank() }
            .distinct()
            .take(maxLines.coerceAtLeast(0))
            .toList()

    fun extractPriceTokens(lines: List<Pair<String, Float>>): List<MarketPriceToken> {
        val tokens = mutableListOf<MarketPriceToken>()
        lines.forEach lineLoop@{ (line, confidence) ->
            priceTokenRegex.findAll(line).forEach tokenLoop@{ match ->
                val raw = match.groupValues[1]
                val value = raw.replace(",", "").toLongOrNull() ?: return@tokenLoop
                if (value > 0L) tokens.add(MarketPriceToken(raw, value, line, confidence.coerceIn(0f, 1f)))
            }
        }
        return tokens
    }


    /** Conservative display cleanup only; no automatic item identity is inferred. */
    fun normalizeVisibleText(text: String): String = text
        .replace(Regex("[\\t ]+"), " ")
        .trim()

    fun preview(lines: List<Pair<String, Float>>, maxLines: Int = 12): String {
        val cleaned = lines.map { normalizeVisibleText(it.first) }.filter(String::isNotBlank).take(maxLines)
        val candidates = extractPriceTokens(lines).take(20)
        return buildString {
            append("识别文本（仅预览，未自动归类）:\n")
            if (cleaned.isEmpty()) append("未识别到文字\n") else cleaned.forEach { append("• ").append(it).append('\n') }
            append("\n数字候选（未判断是游戏标价还是交易行价）:\n")
            if (candidates.isEmpty()) append("无可靠数字候选") else candidates.forEach {
                append("• ").append(it.value).append(" · 置信度 ").append(String.format(java.util.Locale.ROOT, "%.2f", it.lineConfidence)).append('\n')
            }
        }.trimEnd()
    }
}

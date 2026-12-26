package com.example.deltaai

/** OCR line with bitmap-relative pixel bounds from ML Kit. Bounds may be null when OCR has no geometry. */
data class MarketOcrLine(
    val text: String,
    val confidence: Float,
    val left: Int?,
    val top: Int?,
    val right: Int?,
    val bottom: Int?
)

/** Numeric candidates retain their originating OCR line and geometry; they are not price-field assignments. */
data class OcrPriceCandidate(
    val value: Long,
    val confidence: Float,
    val sourceLine: String = "",
    val left: Int? = null,
    val top: Int? = null,
    val right: Int? = null,
    val bottom: Int? = null
)

data class MarketPriceToken(
    val raw: String,
    val value: Long,
    val sourceLine: String,
    val lineConfidence: Float,
    val left: Int? = null,
    val top: Int? = null,
    val right: Int? = null,
    val bottom: Int? = null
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

    fun extractPriceTokens(lines: List<Pair<String, Float>>): List<MarketPriceToken> =
        extractPriceTokensWithBounds(lines.map { MarketOcrLine(it.first, it.second, null, null, null, null) })

    fun extractPriceTokensWithBounds(lines: List<MarketOcrLine>): List<MarketPriceToken> {
        val tokens = mutableListOf<MarketPriceToken>()
        lines.forEach lineLoop@{ line ->
            priceTokenRegex.findAll(line.text).forEach tokenLoop@{ match ->
                val raw = match.groupValues[1]
                val value = raw.replace(",", "").toLongOrNull() ?: return@tokenLoop
                if (value > 0L) tokens.add(
                    MarketPriceToken(
                        raw = raw,
                        value = value,
                        sourceLine = line.text,
                        lineConfidence = line.confidence.coerceIn(0f, 1f),
                        left = line.left,
                        top = line.top,
                        right = line.right,
                        bottom = line.bottom
                    )
                )
            }
        }
        return tokens
    }

    /**
     * Rebuilds candidates from the parallel arrays carried by the OCR broadcast.
     * Missing or short metadata arrays remain unknown; values are never shifted or guessed.
     */
    fun restoreCandidates(
        values: LongArray,
        confidences: FloatArray,
        sourceLines: List<String>,
        left: IntArray,
        top: IntArray,
        right: IntArray,
        bottom: IntArray
    ): List<OcrPriceCandidate> = values.mapIndexed { index, value ->
        fun bound(array: IntArray): Int? = array.getOrNull(index)?.takeIf { it >= 0 }
        OcrPriceCandidate(
            value = value,
            confidence = confidences.getOrNull(index)?.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0f,
            sourceLine = sourceLines.getOrNull(index).orEmpty(),
            left = bound(left),
            top = bound(top),
            right = bound(right),
            bottom = bound(bottom)
        )
    }

    /** Conservative display cleanup only; no automatic item identity or price type is inferred. */
    fun normalizeVisibleText(text: String): String = text
        .replace(Regex("[\\t ]+"), " ")
        .trim()

    fun preview(lines: List<Pair<String, Float>>, maxLines: Int = 12): String {
        val cleaned = lines.map { normalizeVisibleText(it.first) }.filter(String::isNotBlank).take(maxLines)
        val candidates = extractPriceTokens(lines).take(20)
        return buildString {
            append("识别文本（仅预览，未自动归类）：\n")
            if (cleaned.isEmpty()) append("未识别到文字\n") else cleaned.forEach { append("• ").append(it).append('\n') }
            append("\n数字候选（未判断是游戏标价还是交易行价）：\n")
            if (candidates.isEmpty()) append("无可靠数字候选") else candidates.forEach {
                append("• ").append(it.value).append(" · 置信度 ").append(String.format(java.util.Locale.ROOT, "%.2f", it.lineConfidence)).append('\n')
            }
        }.trimEnd()
    }
}

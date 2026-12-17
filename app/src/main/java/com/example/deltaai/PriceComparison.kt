package com.example.deltaai

/** Two-sided price-gap flagging with explicit uncertainty. */
enum class PriceGapStatus { ABOVE, BELOW, WITHIN, UNKNOWN, LOW_CONFIDENCE }

data class PriceGapResult(
    val status: PriceGapStatus,
    val absoluteGap: Long?,
    val signedPercent: Double?,
    val thresholdPercent: Int,
    val confidence: Float,
    val explanation: String
)

object PriceComparison {
    const val DEFAULT_THRESHOLD_PERCENT = 35
    const val MIN_CONFIDENCE = 0.65f


    fun compare(referencePrice: Long?, marketPrice: Long?, thresholdPercent: Int = DEFAULT_THRESHOLD_PERCENT,
                confidence: Float = 1.0f): PriceGapResult {
        val threshold = thresholdPercent.coerceIn(1, 300)
        val safeConfidence = if (confidence.isFinite()) confidence.coerceIn(0f, 1f) else 0f
        if (referencePrice == null || marketPrice == null || referencePrice <= 0 || marketPrice < 0) {
            return PriceGapResult(PriceGapStatus.UNKNOWN, null, null, threshold, safeConfidence,
                "参考价或交易行价格缺失/无效，暂不计算")
        }
        val gap = if (marketPrice >= referencePrice) marketPrice - referencePrice else referencePrice - marketPrice
        val signed = ((marketPrice.toDouble() - referencePrice.toDouble()) / referencePrice.toDouble()) * 100.0
        if (safeConfidence < MIN_CONFIDENCE) {
            return PriceGapResult(PriceGapStatus.LOW_CONFIDENCE, gap, signed, threshold, safeConfidence,
                "价格差已计算，但识别置信度不足；需人工核对")
        }
        val status = when {
            signed >= threshold.toDouble() -> PriceGapStatus.ABOVE
            signed <= -threshold.toDouble() -> PriceGapStatus.BELOW
            else -> PriceGapStatus.WITHIN
        }
        val explanation = when (status) {
            PriceGapStatus.ABOVE -> "交易行价格高于参考价，达到阈值；不代表保证成交或利润"
            PriceGapStatus.BELOW -> "交易行价格低于参考价，达到阈值；需核对供需和费用"
            PriceGapStatus.WITHIN -> "价格差未达到阈值"
            else -> "暂无法判定"
        }
        return PriceGapResult(status, gap, signed, threshold, safeConfidence, explanation)
    }
}

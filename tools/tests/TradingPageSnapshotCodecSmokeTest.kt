package com.example.deltaai

fun main() {
    val original = TradingPageSnapshot(
        sessionId = "scan-甲",
        capturedAtMs = 1_735_000_123L,
        textLines = listOf("稀有装备", "交易行价格 | 25000", "第二行\n测试"),
        candidates = listOf(
            OcrPriceCandidate(25000L, 0.93f, "交易行价格 | 25000", 10, 20, 310, 58),
            OcrPriceCandidate(1200L, 0.0f, "参考价 1200", null, null, null, null)
        )
    )
    val encoded = TradingPageSnapshotCodec.encode(original)
    val decoded = TradingPageSnapshotCodec.decode(encoded)
    check(decoded == original)
    check(decoded.contentKey() == original.contentKey())
    check(TradingPageSnapshotCodec.decode(TradingPageSnapshotCodec.encode(decoded)) == original)

    check(runCatching { TradingPageSnapshotCodec.decode("0") }.isFailure)
    check(runCatching { TradingPageSnapshotCodec.decode("zz") }.isFailure)
    check(runCatching { TradingPageSnapshotCodec.decode(encoded.dropLast(2)) }.isFailure)
    check(runCatching { TradingPageSnapshotCodec.decode(encoded + "00") }.isFailure)

    val empty = TradingPageSnapshot("empty-session", 0L, emptyList(), emptyList())
    check(TradingPageSnapshotCodec.decode(TradingPageSnapshotCodec.encode(empty)) == empty)
    check(runCatching {
        TradingPageSnapshotCodec.encode(TradingPageSnapshot("too-many-lines", 0L, List(10_001) { "line" }, emptyList()))
    }.isFailure)
    check(runCatching {
        TradingPageSnapshotCodec.encode(TradingPageSnapshot("too-many-candidates", 0L, emptyList(),
            List(10_001) { OcrPriceCandidate(it.toLong(), 0.5f) }))
    }.isFailure)
    println("TradingPageSnapshotCodecSmokeTest: 10 checks passed")
}

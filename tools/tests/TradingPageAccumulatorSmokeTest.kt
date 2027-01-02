package com.example.deltaai

fun main() {
    val candidate = OcrPriceCandidate(
        value = 25000L, confidence = 0.91f, sourceLine = "交易行价格 25000",
        left = 10, top = 80, right = 210, bottom = 112
    )
    val first = TradingPageSnapshot("session-A", 1000L, listOf("战术背心", "交易行价格 25000"), listOf(candidate))
    val repeated = first.copy(capturedAtMs = 1800L)
    val changed = first.copy(textLines = listOf("战术背心", "交易行价格 26000"))
    val accumulator = TradingPageAccumulator("session-A")

    check(accumulator.submit(first, true).status == PageSubmitStatus.ACCEPTED)
    check(accumulator.acceptedPageCount == 1)
    check(accumulator.submit(repeated, true).status == PageSubmitStatus.DUPLICATE)
    check(accumulator.acceptedPageCount == 1)
    check(accumulator.submit(changed, true).status == PageSubmitStatus.ACCEPTED)
    check(accumulator.acceptedPageCount == 2)
    check(accumulator.submit(first.copy(sessionId = "session-B"), true).status == PageSubmitStatus.SESSION_MISMATCH)
    check(accumulator.submit(first, false).status == PageSubmitStatus.SCANNING_PAUSED)
    check(accumulator.acceptedPageCount == 2)
    check(first.contentKey() == repeated.contentKey())
    check(first.contentKey() != changed.contentKey())

    // Delimiter characters inside OCR text must not make distinct line lists collide.
    val oneLine = TradingPageSnapshot("session-A", 2000L, listOf("A|B"), emptyList())
    val twoLines = TradingPageSnapshot("session-A", 2000L, listOf("A", "B"), emptyList())
    check(oneLine.contentKey() != twoLines.contentKey())
    check(accumulator.submit(oneLine, true).status == PageSubmitStatus.ACCEPTED)
    check(accumulator.submit(twoLines, true).status == PageSubmitStatus.ACCEPTED)

    accumulator.reset()
    check(accumulator.acceptedPageCount == 0)
    check(accumulator.submit(first, true).status == PageSubmitStatus.ACCEPTED)
    println("TradingPageAccumulatorSmokeTest: 14 checks passed")
}

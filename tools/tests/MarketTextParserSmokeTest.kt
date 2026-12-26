package com.example.deltaai

fun main() {
    val parsed = MarketTextParser.extractPriceTokens(
        listOf(
            "游戏标价：18,000" to 0.92f,
            "交易行价格 ¥25,000" to 0.88f,
            "折扣 35%" to 0.71f,
            "小数 12.5 不作为游戏整数价" to 0.95f,
            "没有价格" to 0.0f
        )
    )
    check(parsed.map { it.value } == listOf(18000L, 25000L, 35L)) { "Unexpected token values: ${parsed.map { it.value }}" }
    check(parsed.first().raw == "18,000")
    check(parsed[1].sourceLine.contains("交易行价格"))
    check(parsed[0].lineConfidence in 0f..1f)
    check(MarketTextParser.normalizeVisibleText("  装备   名称  ") == "装备 名称")
    val textLines = MarketTextParser.extractTextLines(listOf("  战术背心  " to 0.9f, "  战术背心  " to 0.8f, "交易行价格 25000" to 0.91f))
    check(textLines == listOf("战术背心", "交易行价格 25000"))
    val preview = MarketTextParser.preview(listOf("交易行价格：1,250" to 0.87f))
    check(preview.contains("1250") && preview.contains("未判断"))

    val geometryLines = listOf(
        MarketOcrLine("游戏标价 18000", 0.91f, 12, 30, 210, 58),
        MarketOcrLine("交易行价格 25000", 0.88f, 14, 90, 220, 118),
        MarketOcrLine("无边界价格 32000", 0.40f, null, null, null, null)
    )
    val geometryTokens = MarketTextParser.extractPriceTokensWithBounds(geometryLines)
    check(geometryTokens.map { it.value } == listOf(18000L, 25000L, 32000L))
    check(geometryTokens[0].left == 12 && geometryTokens[0].top == 30)
    check(geometryTokens[0].right == 210 && geometryTokens[0].bottom == 58)
    check(geometryTokens[1].sourceLine.contains("交易行价格"))
    check(geometryTokens[1].left == 14 && geometryTokens[1].top == 90)
    check(geometryTokens[2].left == null && geometryTokens[2].bottom == null)
    check(geometryTokens[2].lineConfidence < 0.65f)
    val restored = MarketTextParser.restoreCandidates(
        longArrayOf(18000L, 25000L, 32000L),
        floatArrayOf(0.91f, Float.NaN),
        listOf("游戏标价 18000", "交易行价格 25000"),
        intArrayOf(12, 14), intArrayOf(30, 90), intArrayOf(210), intArrayOf(58, 118, -1)
    )
    check(restored.map { it.value } == listOf(18000L, 25000L, 32000L))
    check(restored[0].sourceLine == "游戏标价 18000" && restored[0].left == 12 && restored[0].bottom == 58)
    check(restored[1].sourceLine == "交易行价格 25000" && restored[1].left == 14 && restored[1].confidence == 0f)
    check(restored[2].sourceLine.isEmpty() && restored[2].left == null && restored[2].right == null && restored[2].bottom == null)
    println("MarketTextParserSmokeTest: 17 checks passed")
}

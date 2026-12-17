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
    println("MarketTextParserSmokeTest: 6 checks passed")
}

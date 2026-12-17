package com.example.deltaai
import android.graphics.Bitmap
fun main() {
    var gotPreview = false
    var gotTokens = false
    var gotError = false
    var gotTextLines = false
    MarketOcrEngine().recognize(Bitmap(), { preview, tokens, textLines ->
        gotPreview = preview.contains("交易行价格")
        gotTokens = tokens.any { it.value == 25000L && it.lineConfidence == 0.91f }
        gotTextLines = textLines.contains("交易行价格 25000")
    }, { gotError = true })
    check(gotPreview && gotTokens && gotTextLines && !gotError)
    println("MarketOcrEngineSmokeTest: recognizer-to-preview-and-selectable-lines callback passed (stub API)")
}

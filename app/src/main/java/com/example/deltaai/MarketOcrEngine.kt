package com.example.deltaai

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions

/** Bundled on-device Chinese OCR. Caller controls sampling and closes the engine with the capture lifecycle. */
class MarketOcrEngine {
    private val recognizer: TextRecognizer = TextRecognition.getClient(
        ChineseTextRecognizerOptions.Builder().build()
    )

    fun recognize(bitmap: Bitmap, onResult: (String, List<MarketPriceToken>, List<String>) -> Unit, onError: (Exception) -> Unit) {
        recognizer.process(InputImage.fromBitmap(bitmap, 0))
            .addOnSuccessListener { result ->
                val lines = result.textBlocks.flatMap { it.lines }.map { line ->
                    line.text to line.confidence
                }
                val tokens = MarketTextParser.extractPriceTokens(lines)
                onResult(MarketTextParser.preview(lines), tokens, MarketTextParser.extractTextLines(lines))
            }
            .addOnFailureListener { error -> onError(error) }
    }

    fun close() = recognizer.close()
}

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
                // ML Kit bounds are relative to the supplied bitmap, not the physical display.
                // Keep geometry attached to each token so later matching can use layout evidence.
                val lines = result.textBlocks.flatMap { block ->
                    block.lines.map { line ->
                        val bounds = line.boundingBox
                        MarketOcrLine(
                            text = line.text,
                            confidence = line.confidence ?: 0f,
                            left = bounds?.left,
                            top = bounds?.top,
                            right = bounds?.right,
                            bottom = bounds?.bottom
                        )
                    }
                }
                val previewLines = lines.map { it.text to it.confidence }
                val tokens = MarketTextParser.extractPriceTokensWithBounds(lines)
                onResult(
                    MarketTextParser.preview(previewLines),
                    tokens,
                    MarketTextParser.extractTextLines(previewLines)
                )
            }
            .addOnFailureListener { error -> onError(error) }
    }

    fun close() = recognizer.close()
}

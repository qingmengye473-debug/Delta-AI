package com.google.mlkit.vision.text
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
class TextRecognizer {
    fun process(image: InputImage) = FakeTask(Text(listOf(TextBlock(listOf(TextLine("交易行价格 25000", 0.91f))))))
    fun close() {}
}
class FakeTask<T>(private val result: T) {
    fun addOnSuccessListener(listener: (T) -> Unit): FakeTask<T> { listener(result); return this }
    fun addOnFailureListener(listener: (Exception) -> Unit): FakeTask<T> = this
}
object TextRecognition {
    fun getClient(options: ChineseTextRecognizerOptions) = TextRecognizer()
}

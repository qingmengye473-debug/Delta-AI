package com.google.mlkit.vision.text
class Text(val textBlocks: List<TextBlock>)
class TextBlock(val lines: List<TextLine>)
class TextLine(val text: String, val confidence: Float)

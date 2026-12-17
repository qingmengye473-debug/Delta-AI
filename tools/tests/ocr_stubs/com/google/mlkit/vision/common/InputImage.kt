package com.google.mlkit.vision.common
import android.graphics.Bitmap
class InputImage {
    companion object { fun fromBitmap(bitmap: Bitmap, rotation: Int) = InputImage() }
}

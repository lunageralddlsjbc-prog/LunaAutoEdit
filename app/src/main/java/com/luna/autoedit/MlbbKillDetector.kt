package com.luna.autoedit

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

object MlbbKillDetector {
    private val keywords = listOf("KILLING SPREE", "DOUBLE KILL", "TRIPLE KILL", "MANIAC", "SAVAGE", "VICTORY")
    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    fun isHighlightFrame(bitmap: Bitmap, onResult: (Boolean) -> Unit) {
        val image = InputImage.fromBitmap(bitmap, 0)
        recognizer.process(image)
            .addOnSuccessListener { result ->
                val upper = result.text.uppercase()
                onResult(keywords.any { upper.contains(it) })
            }
            .addOnFailureListener { onResult(false) }
    }
}

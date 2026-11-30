package com.example.camera

import android.graphics.RectF
import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

data class RecognizedBlockOverlay(
    val text: String,
    val normalizedBounds: RectF
)

data class OcrFrameResult(
    val fullText: String,
    val blocks: List<RecognizedBlockOverlay>,
    val imageWidth: Float,
    val imageHeight: Float,
    val timestampMs: Long
)

class TextRecognitionAnalyzer(
    private val onResult: (OcrFrameResult) -> Unit
) : ImageAnalysis.Analyzer {

    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    @Volatile
    private var lastProcessedMs = 0L

    @OptIn(ExperimentalGetImage::class)
    override fun analyze(imageProxy: ImageProxy) {
        val now = System.currentTimeMillis()
        if (now - lastProcessedMs < 350L) {
            imageProxy.close()
            return
        }

        val mediaImage = imageProxy.image
        if (mediaImage == null) {
            imageProxy.close()
            return
        }

        lastProcessedMs = now
        val rotation = imageProxy.imageInfo.rotationDegrees
        val inputImage = InputImage.fromMediaImage(mediaImage, rotation)

        val uprightWidth = if (rotation == 90 || rotation == 270) {
            imageProxy.height.toFloat()
        } else {
            imageProxy.width.toFloat()
        }.coerceAtLeast(1f)

        val uprightHeight = if (rotation == 90 || rotation == 270) {
            imageProxy.width.toFloat()
        } else {
            imageProxy.height.toFloat()
        }.coerceAtLeast(1f)

        recognizer.process(inputImage)
            .addOnSuccessListener { visionText ->
                val blocks = visionText.textBlocks
                    .mapNotNull { block ->
                        val cleaned = block.text.replace(Regex("\\s+"), " ").trim()
                        val box = block.boundingBox
                        if (cleaned.length < 2 || box == null) {
                            null
                        } else {
                            RecognizedBlockOverlay(
                                text = cleaned,
                                normalizedBounds = RectF(
                                    (box.left / uprightWidth).coerceIn(0f, 1f),
                                    (box.top / uprightHeight).coerceIn(0f, 1f),
                                    (box.right / uprightWidth).coerceIn(0f, 1f),
                                    (box.bottom / uprightHeight).coerceIn(0f, 1f)
                                )
                            )
                        }
                    }
                    .sortedBy { it.normalizedBounds.top }

                val combined = blocks.joinToString("\n") { it.text }.trim()
                onResult(
                    OcrFrameResult(
                        fullText = combined,
                        blocks = blocks,
                        imageWidth = uprightWidth,
                        imageHeight = uprightHeight,
                        timestampMs = System.currentTimeMillis()
                    )
                )
            }
            .addOnCompleteListener {
                imageProxy.close()
            }
    }

    fun close() {
        runCatching { recognizer.close() }
    }
}

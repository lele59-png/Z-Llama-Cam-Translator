package com.example.camera

import android.graphics.RectF
import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.util.concurrent.atomic.AtomicBoolean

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
    private val isClosed = AtomicBoolean(false)
    private val isProcessing = AtomicBoolean(false)

    @Volatile
    var isPaused: Boolean = false

    @Volatile
    private var lastProcessedMs = 0L

    @OptIn(ExperimentalGetImage::class)
    override fun analyze(imageProxy: ImageProxy) {
        if (isClosed.get() || isPaused) {
            imageProxy.close()
            return
        }

        val now = System.currentTimeMillis()
        if (now - lastProcessedMs < 550L || !isProcessing.compareAndSet(false, true)) {
            imageProxy.close()
            return
        }

        val mediaImage = imageProxy.image
        if (mediaImage == null) {
            isProcessing.set(false)
            imageProxy.close()
            return
        }

        lastProcessedMs = now
        val rotation = imageProxy.imageInfo.rotationDegrees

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

        try {
            val inputImage = InputImage.fromMediaImage(mediaImage, rotation)
            recognizer.process(inputImage)
                .addOnSuccessListener { visionText ->
                    if (isClosed.get() || isPaused) return@addOnSuccessListener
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
                    isProcessing.set(false)
                    imageProxy.close()
                }
        } catch (_: Throwable) {
            isProcessing.set(false)
            imageProxy.close()
        }
    }

    fun close() {
        if (isClosed.compareAndSet(false, true)) {
            runCatching { recognizer.close() }
        }
    }
}

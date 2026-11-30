package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.example.camera.RecognizedBlockOverlay
import com.example.ui.theme.CrimsonRed
import com.example.ui.theme.PureWhite
import kotlin.math.max

@Composable
fun HudOverlay(
    blocks: List<RecognizedBlockOverlay>,
    imageWidth: Float,
    imageHeight: Float,
    isScanning: Boolean,
    isFrozen: Boolean,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "hud_scan")
    val scanProgress by infiniteTransition.animateFloat(
        initialValue = 0.22f,
        targetValue = 0.68f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scan_y"
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        // Match PreviewView.ScaleType.FILL_CENTER aspect-ratio cropping
        val imgW = imageWidth.coerceAtLeast(1f)
        val imgH = imageHeight.coerceAtLeast(1f)
        val scale = max(w / imgW, h / imgH)
        val scaledW = imgW * scale
        val scaledH = imgH * scale
        val offsetX = (w - scaledW) / 2f
        val offsetY = (h - scaledH) / 2f

        blocks.take(18).forEach { block ->
            val rect = block.normalizedBounds
            val left = offsetX + rect.left * scaledW
            val top = offsetY + rect.top * scaledH
            val boxW = (rect.width() * scaledW).coerceAtLeast(16f)
            val boxH = (rect.height() * scaledH).coerceAtLeast(12f)

            drawRoundRect(
                color = CrimsonRed.copy(alpha = 0.14f),
                topLeft = Offset(left, top),
                size = Size(boxW, boxH),
                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
            )
            drawRoundRect(
                color = if (isFrozen) PureWhite.copy(alpha = 0.9f) else CrimsonRed.copy(alpha = 0.9f),
                topLeft = Offset(left, top),
                size = Size(boxW, boxH),
                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                style = Stroke(width = 1.6.dp.toPx())
            )
        }

        // Precision tactical reticle corners in center viewfinder zone
        val frameLeft = w * 0.10f
        val frameRight = w * 0.90f
        val frameTop = h * 0.22f
        val frameBottom = h * 0.66f
        val cornerLen = 22.dp.toPx()
        val strokePx = 2.5.dp.toPx()
        val bracketColor = if (isFrozen) PureWhite else CrimsonRed

        // Top-Left
        drawPath(
            path = Path().apply {
                moveTo(frameLeft, frameTop + cornerLen)
                lineTo(frameLeft, frameTop)
                lineTo(frameLeft + cornerLen, frameTop)
            },
            color = bracketColor,
            style = Stroke(width = strokePx, cap = StrokeCap.Square)
        )
        // Top-Right
        drawPath(
            path = Path().apply {
                moveTo(frameRight - cornerLen, frameTop)
                lineTo(frameRight, frameTop)
                lineTo(frameRight, frameTop + cornerLen)
            },
            color = PureWhite.copy(alpha = 0.9f),
            style = Stroke(width = strokePx, cap = StrokeCap.Square)
        )
        // Bottom-Left
        drawPath(
            path = Path().apply {
                moveTo(frameLeft, frameBottom - cornerLen)
                lineTo(frameLeft, frameBottom)
                lineTo(frameLeft + cornerLen, frameBottom)
            },
            color = PureWhite.copy(alpha = 0.9f),
            style = Stroke(width = strokePx, cap = StrokeCap.Square)
        )
        // Bottom-Right
        drawPath(
            path = Path().apply {
                moveTo(frameRight - cornerLen, frameBottom)
                lineTo(frameRight, frameBottom)
                lineTo(frameRight, frameBottom - cornerLen)
            },
            color = bracketColor,
            style = Stroke(width = strokePx, cap = StrokeCap.Square)
        )

        if (isScanning && !isFrozen) {
            val scanY = h * scanProgress
            drawLine(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        CrimsonRed.copy(alpha = 0.85f),
                        PureWhite.copy(alpha = 0.95f),
                        CrimsonRed.copy(alpha = 0.85f),
                        Color.Transparent
                    ),
                    startX = frameLeft,
                    endX = frameRight
                ),
                start = Offset(frameLeft, scanY),
                end = Offset(frameRight, scanY),
                strokeWidth = 2.dp.toPx()
            )
        }
    }
}

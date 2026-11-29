package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.CrimsonRed
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PureWhite

/**
 * Custom vector-drawn Canvas mark combining Camera viewfinder corners,
 * geometric Llama ear/head silhouette, and crisp Crimson "Z" streak.
 */
@Composable
fun LlamaZBadge(
    modifier: Modifier = Modifier,
    size: Dp = 36.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height

        // Obsidian badge plate
        drawRoundRect(
            color = ObsidianBlack,
            topLeft = Offset.Zero,
            size = Size(w, h),
            cornerRadius = CornerRadius(w * 0.24f, w * 0.24f)
        )

        // Camera viewfinder outer border brackets in white & crimson
        val pad = w * 0.14f
        val bracket = w * 0.20f
        val strokeW = w * 0.075f

        val bracketStroke = Stroke(width = strokeW, cap = StrokeCap.Square, join = StrokeJoin.Miter)

        // Top-left white bracket
        drawPath(
            path = Path().apply {
                moveTo(pad, pad + bracket)
                lineTo(pad, pad)
                lineTo(pad + bracket, pad)
            },
            color = PureWhite,
            style = bracketStroke
        )
        // Top-right crimson bracket
        drawPath(
            path = Path().apply {
                moveTo(w - pad - bracket, pad)
                lineTo(w - pad, pad)
                lineTo(w - pad, pad + bracket)
            },
            color = CrimsonRed,
            style = bracketStroke
        )
        // Bottom-left crimson bracket
        drawPath(
            path = Path().apply {
                moveTo(pad, h - pad - bracket)
                lineTo(pad, h - pad)
                lineTo(pad + bracket, h - pad)
            },
            color = CrimsonRed,
            style = bracketStroke
        )
        // Bottom-right white bracket
        drawPath(
            path = Path().apply {
                moveTo(w - pad - bracket, h - pad)
                lineTo(w - pad, h - pad)
                lineTo(w - pad, h - pad - bracket)
            },
            color = PureWhite,
            style = bracketStroke
        )

        // Stylized geometric Llama silhouette (ears + snout) in crisp white
        val llamaPath = Path().apply {
            moveTo(w * 0.30f, h * 0.72f)
            lineTo(w * 0.30f, h * 0.30f)
            lineTo(w * 0.37f, h * 0.22f)
            lineTo(w * 0.42f, h * 0.34f)
            lineTo(w * 0.49f, h * 0.22f)
            lineTo(w * 0.54f, h * 0.36f)
            lineTo(w * 0.66f, h * 0.39f)
            lineTo(w * 0.66f, h * 0.49f)
            lineTo(w * 0.48f, h * 0.51f)
            lineTo(w * 0.48f, h * 0.72f)
            close()
        }
        drawPath(path = llamaPath, color = PureWhite)

        // Sharp geometric "Z" in Crimson Red overlaid on lower-right
        val zPath = Path().apply {
            moveTo(w * 0.53f, h * 0.56f)
            lineTo(w * 0.75f, h * 0.56f)
            lineTo(w * 0.53f, h * 0.76f)
            lineTo(w * 0.75f, h * 0.76f)
        }
        drawPath(
            path = zPath,
            color = CrimsonRed,
            style = Stroke(width = w * 0.085f, cap = StrokeCap.Square, join = StrokeJoin.Miter)
        )
    }
}

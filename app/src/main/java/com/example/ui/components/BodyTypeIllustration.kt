package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Clean, minimal geometric body-shape silhouette illustrations that change based
 * on the selected gender answer and adapt automatically to light/dark themes.
 */
@Composable
fun BodyTypeIllustration(
    bodyType: String,
    gender: String,
    strokeColor: Color,
    fillColor: Color,
    modifier: Modifier = Modifier,
    size: Dp = 64.dp,
) {
    // Hand-made figure art (BodyTypeArt). Falls back to the simple canvas drawing for unknown types.
    val art = BodyTypeArt.keyFor(bodyType, gender)?.let { BodyTypeArt.vector(it) }
    if (art != null) {
        Image(
            imageVector = art,
            contentDescription = "$bodyType body type",
            modifier = modifier
                .height(size * 1.7f)
                .aspectRatio(200f / 420f),
        )
        return
    }
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w * 0.5f

        val strokeStyle = Stroke(
            width = w * 0.042f,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
        )

        if (bodyType.equals("Not sure", ignoreCase = true)) {
            // Subtle dashed-feel circle with minimal question mark
            drawCircle(
                color = fillColor,
                radius = w * 0.34f,
                center = Offset(cx, h * 0.5f),
            )
            drawCircle(
                color = strokeColor,
                radius = w * 0.34f,
                center = Offset(cx, h * 0.5f),
                style = strokeStyle,
            )
            val qPath = Path().apply {
                moveTo(cx - w * 0.08f, h * 0.40f)
                cubicTo(cx - w * 0.08f, h * 0.28f, cx + w * 0.11f, h * 0.28f, cx + w * 0.10f, h * 0.42f)
                cubicTo(cx + w * 0.09f, h * 0.50f, cx, h * 0.50f, cx, h * 0.57f)
            }
            drawPath(qPath, strokeColor, style = strokeStyle)
            drawCircle(strokeColor, w * 0.032f, Offset(cx, h * 0.67f))
            return@Canvas
        }

        // Small minimalist head circle above shoulders
        drawCircle(fillColor, w * 0.09f, Offset(cx, h * 0.15f))
        drawCircle(strokeColor, w * 0.09f, Offset(cx, h * 0.15f), style = strokeStyle)

        val isMale = gender == "Male"
        val (shoulderHalf, waistHalf, hipHalf) = shapeProportions(bodyType, isMale)

        val topY = h * 0.29f
        val waistY = h * 0.56f
        val hipY = h * 0.85f

        val bodyPath = Path().apply {
            moveTo(cx - w * shoulderHalf, topY)
            lineTo(cx + w * shoulderHalf, topY)
            if (isMale) {
                cubicTo(
                    cx + w * shoulderHalf * 1.02f, h * 0.44f,
                    cx + w * waistHalf * 1.04f, h * 0.49f,
                    cx + w * waistHalf, waistY,
                )
                cubicTo(
                    cx + w * waistHalf * 0.98f, h * 0.68f,
                    cx + w * hipHalf * 1.02f, h * 0.76f,
                    cx + w * hipHalf, hipY,
                )
                lineTo(cx - w * hipHalf, hipY)
                cubicTo(
                    cx - w * hipHalf * 1.02f, h * 0.76f,
                    cx - w * waistHalf * 0.98f, h * 0.68f,
                    cx - w * waistHalf, waistY,
                )
                cubicTo(
                    cx - w * waistHalf * 1.04f, h * 0.49f,
                    cx - w * shoulderHalf * 1.02f, h * 0.44f,
                    cx - w * shoulderHalf, topY,
                )
            } else {
                cubicTo(
                    cx + w * shoulderHalf * 0.95f, h * 0.42f,
                    cx + w * waistHalf * 0.98f, h * 0.48f,
                    cx + w * waistHalf, waistY,
                )
                cubicTo(
                    cx + w * hipHalf * 1.02f, h * 0.67f,
                    cx + w * hipHalf * 1.05f, h * 0.77f,
                    cx + w * hipHalf * 0.90f, hipY,
                )
                lineTo(cx - w * hipHalf * 0.90f, hipY)
                cubicTo(
                    cx - w * hipHalf * 1.05f, h * 0.77f,
                    cx - w * hipHalf * 1.02f, h * 0.67f,
                    cx - w * waistHalf, waistY,
                )
                cubicTo(
                    cx - w * waistHalf * 0.98f, h * 0.48f,
                    cx - w * shoulderHalf * 0.95f, h * 0.42f,
                    cx - w * shoulderHalf, topY,
                )
            }
            close()
        }

        drawPath(bodyPath, color = fillColor, style = Fill)
        drawPath(bodyPath, color = strokeColor, style = strokeStyle)

        // Subtle horizontal waist guide line to highlight silhouette ratio
        drawLine(
            color = strokeColor.copy(alpha = 0.35f),
            start = Offset(cx - w * waistHalf * 0.78f, waistY),
            end = Offset(cx + w * waistHalf * 0.78f, waistY),
            strokeWidth = w * 0.024f,
            cap = StrokeCap.Round,
        )
    }
}

private fun shapeProportions(bodyType: String, isMale: Boolean): Triple<Float, Float, Float> =
    when (bodyType.trim().lowercase()) {
        // Women silhouettes
        "hourglass" -> Triple(0.28f, 0.14f, 0.30f)
        "pear" -> Triple(0.19f, 0.18f, 0.34f)
        "apple" -> Triple(0.25f, 0.32f, 0.22f)
        // Men silhouettes
        "triangle" -> Triple(0.20f, 0.26f, 0.31f)
        "oval" -> Triple(0.23f, 0.34f, 0.23f)
        "trapezoid" -> Triple(0.32f, 0.24f, 0.21f)
        // Shared
        "inverted triangle" -> if (isMale) Triple(0.34f, 0.21f, 0.18f) else Triple(0.32f, 0.19f, 0.19f)
        "rectangle" -> if (isMale) Triple(0.26f, 0.25f, 0.25f) else Triple(0.24f, 0.22f, 0.24f)
        else -> Triple(0.25f, 0.22f, 0.25f)
    }

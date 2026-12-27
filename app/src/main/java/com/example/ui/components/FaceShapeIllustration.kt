package com.example.ui.components

import androidx.compose.foundation.Canvas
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
 * Clean, minimal geometric face-shape silhouette illustrations that adapt to light and dark themes.
 */
@Composable
fun FaceShapeIllustration(
    faceShape: String,
    strokeColor: Color,
    fillColor: Color,
    modifier: Modifier = Modifier,
    size: Dp = 64.dp,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w * 0.5f
        val stroke = Stroke(
            width = w * 0.042f,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
        )

        if (faceShape.equals("Not sure", ignoreCase = true)) {
            drawCircle(fillColor, w * 0.34f, Offset(cx, h * 0.5f))
            drawCircle(strokeColor, w * 0.34f, Offset(cx, h * 0.5f), style = stroke)
            val qPath = Path().apply {
                moveTo(cx - w * 0.08f, h * 0.40f)
                cubicTo(cx - w * 0.08f, h * 0.28f, cx + w * 0.11f, h * 0.28f, cx + w * 0.10f, h * 0.42f)
                cubicTo(cx + w * 0.09f, h * 0.50f, cx, h * 0.50f, cx, h * 0.57f)
            }
            drawPath(qPath, strokeColor, style = stroke)
            drawCircle(strokeColor, w * 0.032f, Offset(cx, h * 0.67f))
            return@Canvas
        }

        val path = buildFacePath(faceShape.trim().lowercase(), w, h, cx)
        drawPath(path, fillColor, style = Fill)
        drawPath(path, strokeColor, style = stroke)

        // Subtle serene facial guideline (eyes + gentle smile arc)
        val eyeY = h * 0.46f
        val eyeOffset = w * 0.115f
        val eyeRadius = w * 0.024f
        drawCircle(strokeColor.copy(alpha = 0.65f), eyeRadius, Offset(cx - eyeOffset, eyeY))
        drawCircle(strokeColor.copy(alpha = 0.65f), eyeRadius, Offset(cx + eyeOffset, eyeY))

        val smile = Path().apply {
            moveTo(cx - w * 0.07f, h * 0.62f)
            quadraticTo(cx, h * 0.67f, cx + w * 0.07f, h * 0.62f)
        }
        drawPath(
            smile,
            strokeColor.copy(alpha = 0.45f),
            style = Stroke(width = w * 0.026f, cap = StrokeCap.Round),
        )
    }
}

private fun buildFacePath(key: String, w: Float, h: Float, cx: Float): Path {
    return Path().apply {
        when (key) {
            "round" -> {
                moveTo(cx, h * 0.16f)
                cubicTo(cx + w * 0.34f, h * 0.16f, cx + w * 0.36f, h * 0.42f, cx + w * 0.35f, h * 0.52f)
                cubicTo(cx + w * 0.34f, h * 0.72f, cx + w * 0.22f, h * 0.84f, cx, h * 0.84f)
                cubicTo(cx - w * 0.22f, h * 0.84f, cx - w * 0.34f, h * 0.72f, cx - w * 0.35f, h * 0.52f)
                cubicTo(cx - w * 0.36f, h * 0.42f, cx - w * 0.34f, h * 0.16f, cx, h * 0.16f)
            }
            "square" -> {
                moveTo(cx, h * 0.16f)
                cubicTo(cx + w * 0.26f, h * 0.16f, cx + w * 0.32f, h * 0.22f, cx + w * 0.32f, h * 0.38f)
                lineTo(cx + w * 0.32f, h * 0.66f)
                cubicTo(cx + w * 0.32f, h * 0.79f, cx + w * 0.20f, h * 0.83f, cx, h * 0.83f)
                cubicTo(cx - w * 0.20f, h * 0.83f, cx - w * 0.32f, h * 0.79f, cx - w * 0.32f, h * 0.66f)
                lineTo(cx - w * 0.32f, h * 0.38f)
                cubicTo(cx - w * 0.32f, h * 0.22f, cx - w * 0.26f, h * 0.16f, cx, h * 0.16f)
            }
            "heart" -> {
                moveTo(cx, h * 0.14f)
                cubicTo(cx + w * 0.28f, h * 0.14f, cx + w * 0.35f, h * 0.28f, cx + w * 0.32f, h * 0.47f)
                cubicTo(cx + w * 0.28f, h * 0.68f, cx + w * 0.13f, h * 0.84f, cx, h * 0.87f)
                cubicTo(cx - w * 0.13f, h * 0.84f, cx - w * 0.28f, h * 0.68f, cx - w * 0.32f, h * 0.47f)
                cubicTo(cx - w * 0.35f, h * 0.28f, cx - w * 0.28f, h * 0.14f, cx, h * 0.14f)
            }
            "diamond" -> {
                moveTo(cx, h * 0.13f)
                cubicTo(cx + w * 0.17f, h * 0.13f, cx + w * 0.26f, h * 0.28f, cx + w * 0.34f, h * 0.49f)
                cubicTo(cx + w * 0.27f, h * 0.70f, cx + w * 0.15f, h * 0.84f, cx, h * 0.88f)
                cubicTo(cx - w * 0.15f, h * 0.84f, cx - w * 0.27f, h * 0.70f, cx - w * 0.34f, h * 0.49f)
                cubicTo(cx - w * 0.26f, h * 0.28f, cx - w * 0.17f, h * 0.13f, cx, h * 0.13f)
            }
            "oblong" -> {
                moveTo(cx, h * 0.08f)
                cubicTo(cx + w * 0.22f, h * 0.08f, cx + w * 0.25f, h * 0.22f, cx + w * 0.25f, h * 0.42f)
                lineTo(cx + w * 0.25f, h * 0.64f)
                cubicTo(cx + w * 0.25f, h * 0.82f, cx + w * 0.16f, h * 0.91f, cx, h * 0.91f)
                cubicTo(cx - w * 0.16f, h * 0.91f, cx - w * 0.25f, h * 0.82f, cx - w * 0.25f, h * 0.64f)
                lineTo(cx - w * 0.25f, h * 0.42f)
                cubicTo(cx - w * 0.25f, h * 0.22f, cx - w * 0.22f, h * 0.08f, cx, h * 0.08f)
            }
            else -> { // oval
                moveTo(cx, h * 0.12f)
                cubicTo(cx + w * 0.26f, h * 0.12f, cx + w * 0.30f, h * 0.30f, cx + w * 0.29f, h * 0.50f)
                cubicTo(cx + w * 0.28f, h * 0.72f, cx + w * 0.17f, h * 0.88f, cx, h * 0.88f)
                cubicTo(cx - w * 0.17f, h * 0.88f, cx - w * 0.28f, h * 0.72f, cx - w * 0.29f, h * 0.50f)
                cubicTo(cx - w * 0.30f, h * 0.30f, cx - w * 0.26f, h * 0.12f, cx, h * 0.12f)
            }
        }
        close()
    }
}

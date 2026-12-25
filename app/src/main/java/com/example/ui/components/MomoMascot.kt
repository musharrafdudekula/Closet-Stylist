package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.MascotMood
import com.example.ui.theme.ClosetTheme
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun MomoMascot(
    mood: MascotMood,
    size: Dp = 84.dp,
    modifier: Modifier = Modifier,
) {
    val colors = ClosetTheme.colors
    val primary = MaterialTheme.colorScheme.primary
    val mutedFg = colors.mutedForeground
    val fur = colors.mascotFur
    val light = colors.mascotFurLight
    val ink = colors.mascotInk
    val pink = colors.mascotPink

    val moodDesc = when (mood) {
        MascotMood.IDLE -> "waiting"
        MascotMood.THINKING -> "thinking"
        MascotMood.HAPPY -> "delighted"
        MascotMood.SLEEPY -> "dozing"
        MascotMood.SHY -> "covering its eyes"
    }

    val infinite = rememberInfiniteTransition(label = "momo")

    val bodyBob by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (mood) {
                    MascotMood.IDLE -> 3200
                    MascotMood.HAPPY -> 2200
                    MascotMood.SLEEPY -> 4200
                    else -> 1800
                },
                easing = LinearEasing,
            ),
            repeatMode = RepeatMode.Restart,
        ),
        label = "bodyBob",
    )

    val tailAngle by infinite.animateFloat(
        initialValue = -8f,
        targetValue = 14f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (mood == MascotMood.HAPPY) 300 else 1100,
                easing = FastOutSlowInEasing,
            ),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "tailAngle",
    )

    val scarfSwing by infinite.animateFloat(
        initialValue = -4f,
        targetValue = 6f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1300, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "scarfSwing",
    )

    val headTilt by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = 5000
                0f at 0
                0f at 3500
                -4f at 4000
                0f at 4500
                0f at 5000
            },
            repeatMode = RepeatMode.Restart,
        ),
        label = "headTilt",
    )

    val blinkScaleY by infinite.animateFloat(
        initialValue = 1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = 3600
                1f at 0
                1f at 3312
                0.1f at 3456
                1f at 3600
            },
            repeatMode = RepeatMode.Restart,
        ),
        label = "blink",
    )

    val dotPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "thinkDots",
    )

    val heartPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "hearts",
    )

    val zPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "sleepZ",
    )

    val pawLift by animateFloatAsState(
        targetValue = if (mood == MascotMood.SHY) 1f else 0f,
        animationSpec = spring(stiffness = 380f, dampingRatio = 0.62f),
        label = "pawLift",
    )

    val wholeY = when (mood) {
        MascotMood.IDLE -> -3f * sin(bodyBob * PI).toFloat().coerceAtLeast(0f)
        MascotMood.HAPPY -> {
            if (bodyBob < 0.41f) {
                val t = bodyBob / 0.41f
                when {
                    t < 0.35f -> -12f * (t / 0.35f)
                    t < 0.65f -> -12f * (1f - (t - 0.35f) / 0.3f)
                    t < 0.85f -> -5f * ((t - 0.65f) / 0.2f)
                    else -> -5f * (1f - (t - 0.85f) / 0.15f)
                }
            } else {
                0f
            }
        }
        MascotMood.SLEEPY -> 2f * sin(bodyBob * PI).toFloat()
        else -> 0f
    }

    val wholeRotate = when (mood) {
        MascotMood.THINKING -> -5f + 10f * ((sin(bodyBob * 2f * PI) + 1f) / 2f).toFloat()
        else -> 0f
    }

    Box(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = "Momo the cat, $moodDesc" },
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val sx = this.size.width / 120f
            val sy = this.size.height / 124f

            withTransform({
                scale(sx, sy, Offset.Zero)
                translate(top = wholeY)
                rotate(degrees = wholeRotate, pivot = Offset(60f, 98f))
            }) {
                // 1. Shadow
                drawOval(
                    color = ink.copy(alpha = 0.12f),
                    topLeft = Offset(34f, 114f),
                    size = Size(52f, 8f),
                )

                // 2. Tail
                val activeTail = if (mood == MascotMood.SLEEPY) 0f else tailAngle
                rotate(degrees = activeTail, pivot = Offset(82f, 104f)) {
                    val tailPath = Path().apply {
                        moveTo(82f, 104f)
                        cubicTo(102f, 104f, 106f, 86f, 97f, 77f)
                    }
                    drawPath(
                        path = tailPath,
                        color = fur,
                        style = Stroke(width = 9f, cap = StrokeCap.Round),
                    )
                }

                // 3. Body & belly
                drawOval(
                    color = fur,
                    topLeft = Offset(35f, 79f),
                    size = Size(50f, 38f),
                )
                drawOval(
                    color = light,
                    topLeft = Offset(46f, 90f),
                    size = Size(28f, 24f),
                )

                // 4. Head group
                val tilt = if (mood == MascotMood.IDLE) headTilt else 0f
                rotate(degrees = tilt, pivot = Offset(60f, 86f)) {
                    // Ears
                    val leftEar = Path().apply {
                        moveTo(30f, 46f)
                        lineTo(27f, 16f)
                        quadraticTo(27f, 12f, 31f, 14f)
                        lineTo(54f, 29f)
                        close()
                    }
                    val rightEar = Path().apply {
                        moveTo(90f, 46f)
                        lineTo(93f, 16f)
                        quadraticTo(93f, 12f, 89f, 14f)
                        lineTo(66f, 29f)
                        close()
                    }
                    drawPath(leftEar, fur)
                    drawPath(rightEar, fur)

                    val leftInner = Path().apply {
                        moveTo(34f, 37f)
                        lineTo(33f, 22f)
                        lineTo(45f, 30f)
                        close()
                    }
                    val rightInner = Path().apply {
                        moveTo(86f, 37f)
                        lineTo(87f, 22f)
                        lineTo(75f, 30f)
                        close()
                    }
                    drawPath(leftInner, pink)
                    drawPath(rightInner, pink)

                    // Head
                    drawOval(
                        color = fur,
                        topLeft = Offset(25f, 28f),
                        size = Size(70f, 58f),
                    )
                    // Cheeks
                    drawOval(
                        color = pink.copy(alpha = 0.6f),
                        topLeft = Offset(31f, 63.5f),
                        size = Size(12f, 7f),
                    )
                    drawOval(
                        color = pink.copy(alpha = 0.6f),
                        topLeft = Offset(77f, 63.5f),
                        size = Size(12f, 7f),
                    )

                    // Eyes
                    when (mood) {
                        MascotMood.IDLE, MascotMood.THINKING, MascotMood.SHY -> {
                            val eyeShiftX = if (mood == MascotMood.THINKING) 2f else 0f
                            val eyeShiftY = if (mood == MascotMood.THINKING) -3f else 0f
                            translate(left = eyeShiftX, top = eyeShiftY) {
                                scale(scaleX = 1f, scaleY = blinkScaleY, pivot = Offset(60f, 57f)) {
                                    drawCircle(ink, radius = 4.6f, center = Offset(47f, 57f))
                                    drawCircle(ink, radius = 4.6f, center = Offset(73f, 57f))
                                    drawCircle(light, radius = 1.5f, center = Offset(48.6f, 55.4f))
                                    drawCircle(light, radius = 1.5f, center = Offset(74.6f, 55.4f))
                                }
                            }
                        }
                        MascotMood.HAPPY -> {
                            val lArc = Path().apply {
                                moveTo(42f, 59f)
                                quadraticTo(47f, 51f, 52f, 59f)
                            }
                            val rArc = Path().apply {
                                moveTo(68f, 59f)
                                quadraticTo(73f, 51f, 78f, 59f)
                            }
                            val st = Stroke(width = 3f, cap = StrokeCap.Round)
                            drawPath(lArc, ink, style = st)
                            drawPath(rArc, ink, style = st)
                        }
                        MascotMood.SLEEPY -> {
                            val lArc = Path().apply {
                                moveTo(42f, 57f)
                                quadraticTo(47f, 61f, 52f, 57f)
                            }
                            val rArc = Path().apply {
                                moveTo(68f, 57f)
                                quadraticTo(73f, 61f, 78f, 57f)
                            }
                            val st = Stroke(width = 3f, cap = StrokeCap.Round)
                            drawPath(lArc, ink, style = st)
                            drawPath(rArc, ink, style = st)
                        }
                    }

                    // Nose & mouth
                    val nose = Path().apply {
                        moveTo(57.5f, 63f)
                        lineTo(62.5f, 63f)
                        lineTo(60f, 66f)
                        close()
                    }
                    drawPath(nose, ink)

                    val mouth = Path().apply {
                        moveTo(54f, 68f)
                        quadraticTo(57f, 71f, 60f, 68f)
                        quadraticTo(63f, 71f, 66f, 68f)
                    }
                    drawPath(mouth, ink, style = Stroke(width = 1.8f, cap = StrokeCap.Round))
                }

                // 5. Scarf
                rotate(degrees = scarfSwing, pivot = Offset(63f, 90f)) {
                    val scarfTail = Path().apply {
                        moveTo(68f, 90f)
                        lineTo(79f, 105f)
                        lineTo(70f, 108f)
                        lineTo(63f, 93f)
                        close()
                    }
                    drawPath(scarfTail, primary.copy(alpha = 0.82f))
                }
                val scarfBand = Path().apply {
                    moveTo(36f, 79f)
                    quadraticTo(60f, 92f, 84f, 79f)
                    lineTo(86f, 87f)
                    quadraticTo(60f, 101f, 34f, 87f)
                    close()
                }
                drawPath(scarfBand, primary)

                // 6. Paws (lift up over eyes when shy)
                val lPawX = 49f - 2f * pawLift
                val lPawY = 114f - 57f * pawLift
                val rPawX = 71f + 2f * pawLift
                val rPawY = 114f - 57f * pawLift
                drawOval(
                    color = light,
                    topLeft = Offset(lPawX - 8f, lPawY - 5.5f),
                    size = Size(16f, 11f),
                )
                drawOval(
                    color = light,
                    topLeft = Offset(rPawX - 8f, rPawY - 5.5f),
                    size = Size(16f, 11f),
                )

                // 7. Thinking dots
                if (mood == MascotMood.THINKING) {
                    val dots = listOf(
                        Triple(95f, 26f, 2.6f),
                        Triple(103f, 18f, 3.8f),
                        Triple(113f, 8f, 5.4f),
                    )
                    dots.forEachIndexed { idx, (cx, cy, r) ->
                        val p = ((dotPhase - idx * 0.15f) + 1f) % 1f
                        val wave = ((sin(p * 2f * PI) + 1f) / 2f).toFloat()
                        val alpha = 0.25f + 0.75f * wave
                        val sc = 0.8f + 0.3f * wave
                        drawCircle(fur.copy(alpha = alpha), radius = r * sc, center = Offset(cx, cy))
                    }
                }

                // 8. Happy floating hearts
                if (mood == MascotMood.HAPPY) {
                    drawFloatingHeart(12f, 30f, heartPhase, primary)
                    drawFloatingHeart(100f, 24f, (heartPhase + 0.31f) % 1f, primary)
                }
            }
        }

        // 9. Sleepy floating "z"
        if (mood == MascotMood.SLEEPY) {
            val zAlpha = sin(zPhase * PI).toFloat() * 0.8f
            val zY = (-8f * zPhase).dp
            Text(
                text = "z",
                color = mutedFg.copy(alpha = zAlpha),
                fontSize = (size.value * 0.15f).sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = (-size.value * 0.14f).dp, y = (size.value * 0.12f).dp + zY),
            )
        }
    }
}

private fun DrawScope.drawFloatingHeart(x: Float, y: Float, phase: Float, color: Color) {
    val alpha = sin(phase * PI).toFloat().coerceIn(0f, 1f)
    val dy = 4f - 16f * phase
    translate(left = x, top = y + dy) {
        val heart = Path().apply {
            moveTo(0f, 0f)
            cubicTo(-2f, -4f, -8f, -2f, -6f, 3f)
            cubicTo(-5f, 6f, 0f, 9f, 0f, 9f)
            cubicTo(0f, 9f, 5f, 6f, 6f, 3f)
            cubicTo(8f, -2f, 2f, -4f, 0f, 0f)
            close()
        }
        drawPath(heart, color.copy(alpha = alpha))
    }
}

@Composable
fun MascotGlyph(
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    tint: Color = LocalContentColor.current,
    strokeWidth: Float = 1.8f,
    filled: Boolean = false,
    innerColor: Color = Color.Transparent,
) {
    Canvas(modifier = modifier.size(size)) {
        val s = this.size.minDimension / 24f
        withTransform({ scale(s, s, Offset.Zero) }) {
            val head = Path().apply {
                moveTo(5f, 9.2f)
                lineTo(4.4f, 3.6f)
                lineTo(9f, 6.3f)
                quadraticTo(12f, 5.4f, 15f, 6.3f)
                lineTo(19.6f, 3.6f)
                lineTo(19f, 9.2f)
                quadraticTo(21f, 11.3f, 21f, 14f)
                cubicTo(21f, 18.3f, 17f, 21f, 12f, 21f)
                cubicTo(7f, 21f, 3f, 18.3f, 3f, 14f)
                quadraticTo(3f, 11.3f, 5f, 9.2f)
                close()
            }
            if (filled) {
                drawPath(head, color = tint)
                drawPath(
                    head,
                    color = tint,
                    style = Stroke(width = strokeWidth * 0.55f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            } else {
                drawPath(
                    head,
                    color = tint,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }
            val detailColor = if (filled) innerColor else tint
            drawLine(
                color = detailColor,
                start = Offset(9f, 13.0f),
                end = Offset(9f, 14.0f),
                strokeWidth = if (filled) 2.4f else 2.2f,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = detailColor,
                start = Offset(15f, 13.0f),
                end = Offset(15f, 14.0f),
                strokeWidth = if (filled) 2.4f else 2.2f,
                cap = StrokeCap.Round,
            )
            val mouth = Path().apply {
                moveTo(10.2f, 16.5f)
                quadraticTo(11.1f, 17.5f, 12f, 16.5f)
                quadraticTo(12.9f, 17.5f, 13.8f, 16.5f)
            }
            drawPath(
                mouth,
                color = detailColor,
                style = Stroke(width = if (filled) 1.7f else 1.5f, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
    }
}

@Composable
fun MascotSays(
    mood: MascotMood,
    line: String,
    onTap: () -> Unit,
    modifier: Modifier = Modifier,
    extraContent: (@Composable () -> Unit)? = null,
) {
    val colors = ClosetTheme.colors
    var tapCount by remember { mutableIntStateOf(0) }
    val bounceScale by animateFloatAsState(
        targetValue = if (tapCount % 2 == 0) 1f else 0.90f,
        animationSpec = spring(stiffness = 420f, dampingRatio = 0.42f),
        finishedListener = { if (tapCount % 2 == 1) tapCount++ },
        label = "boopScale",
    )
    val bounceRotate by animateFloatAsState(
        targetValue = if (tapCount % 2 == 0) 0f else -10f,
        animationSpec = spring(stiffness = 420f, dampingRatio = 0.42f),
        label = "boopRot",
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .offset(y = 4.dp)
                .clip(RoundedCornerShape(28.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    role = Role.Button,
                    onClick = {
                        tapCount++
                        onTap()
                    },
                )
                .scale(bounceScale)
                .rotate(bounceRotate)
                .semantics { contentDescription = "Say hi to Momo" }
                .testTag("momo_boop_button"),
        ) {
            MomoMascot(mood = mood, size = 84.dp)
        }

        Surface(
            modifier = Modifier
                .weight(1f)
                .padding(bottom = 12.dp)
                .shadow(
                    elevation = 10.dp,
                    shape = RoundedCornerShape(
                        topStart = 28.dp,
                        topEnd = 28.dp,
                        bottomEnd = 28.dp,
                        bottomStart = 16.dp,
                    ),
                    ambientColor = Color.Black.copy(alpha = 0.08f),
                    spotColor = Color.Black.copy(alpha = 0.12f),
                ),
            shape = RoundedCornerShape(
                topStart = 28.dp,
                topEnd = 28.dp,
                bottomEnd = 28.dp,
                bottomStart = 16.dp,
            ),
            color = colors.card,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                AnimatedContent(
                    targetState = line,
                    transitionSpec = {
                        (fadeIn(tween(180)) + slideInVertically(tween(180)) { 12 }) togetherWith
                            (fadeOut(tween(150)) + slideOutVertically(tween(150)) { -12 })
                    },
                    label = "momoLine",
                ) { text ->
                    Text(
                        text = text,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            lineHeight = 20.6.sp,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                if (extraContent != null) {
                    extraContent()
                }
            }
        }
    }
}

package com.example.frost

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Pure-symbol seasonal and festival Canvas drawers matching the scale, translucency,
 * layering, and smoothness of the existing pixel-art winter frost scenes.
 * No people or deities are drawn in any festival scene.
 */
internal object SeasonalSceneDrawers {
    private val reusedPath = Path()

    fun drawScene(
        scope: DrawScope,
        theme: SeasonalSceneTheme,
        seed: Long,
        islandTop: Float,
        islandW: Float,
        islandH: Float,
        elapsed: Float,
        duration: Float,
        isDark: Boolean,
    ) {
        val t = (elapsed / duration.coerceAtLeast(1f)).coerceIn(0f, 1f)
        val rng = Random(seed)

        when (theme) {
            SeasonalSceneTheme.SPRING ->
                drawSpring(scope, rng, islandTop, islandW, islandH, elapsed, isDark)
            SeasonalSceneTheme.SUMMER ->
                drawSummer(scope, rng, islandTop, islandW, islandH, elapsed, isDark)
            SeasonalSceneTheme.AUTUMN ->
                drawAutumn(scope, rng, islandTop, islandW, islandH, elapsed)
            SeasonalSceneTheme.WINTER ->
                Unit // Handled by existing FrostSceneDrawers

            SeasonalSceneTheme.PONGAL ->
                drawPongal(scope, rng, islandTop, islandW, islandH, elapsed, t, isDark)
            SeasonalSceneTheme.DIWALI ->
                drawDiwali(scope, rng, islandTop, islandW, islandH, elapsed)
            SeasonalSceneTheme.HOLI ->
                drawHoli(scope, rng, islandTop, islandW, islandH, elapsed)
            SeasonalSceneTheme.EID, SeasonalSceneTheme.RAMADAN ->
                drawEidOrRamadan(scope, rng, islandTop, islandW, islandH, elapsed, isRamadan = theme == SeasonalSceneTheme.RAMADAN)
            SeasonalSceneTheme.ONAM ->
                drawOnam(scope, rng, islandTop, islandW, islandH, elapsed, isDark)
            SeasonalSceneTheme.CHRISTMAS ->
                drawChristmas(scope, rng, islandTop, islandW, islandH, elapsed, isDark)
            SeasonalSceneTheme.NEW_YEAR ->
                drawFireworkShowcase(scope, rng, islandTop, islandW, islandH, elapsed, colorful = true)
            SeasonalSceneTheme.LUNAR_NEW_YEAR ->
                drawLunarNewYear(scope, rng, islandTop, islandW, islandH, elapsed)
            SeasonalSceneTheme.GANESH_CHATURTHI ->
                drawMarigoldToranScene(scope, rng, islandTop, islandW, islandH, elapsed, accent = Color(0xFFFF7043), hasLotus = true)
            SeasonalSceneTheme.NAVRATRI_DUSSEHRA ->
                drawNavratri(scope, rng, islandTop, islandW, islandH, elapsed)
            SeasonalSceneTheme.DURGA_PUJA ->
                drawDurgaPuja(scope, rng, islandTop, islandW, islandH, elapsed, isDark)
            SeasonalSceneTheme.BIHU ->
                drawBihu(scope, rng, islandTop, islandW, islandH, elapsed, isDark)
            SeasonalSceneTheme.UGADI ->
                drawUgadi(scope, rng, islandTop, islandW, islandH, elapsed, isDark)
            SeasonalSceneTheme.LOHRI ->
                drawLohri(scope, rng, islandTop, islandW, islandH, elapsed)
            SeasonalSceneTheme.MAKAR_SANKRANTI ->
                drawMakarSankranti(scope, rng, islandTop, islandW, islandH, elapsed, isDark)
            SeasonalSceneTheme.INDEPENDENCE_DAY, SeasonalSceneTheme.REPUBLIC_DAY ->
                drawTricolorFestival(scope, rng, islandTop, islandW, islandH, elapsed, isDark, showWheel = theme == SeasonalSceneTheme.INDEPENDENCE_DAY)
            SeasonalSceneTheme.HALLOWEEN ->
                drawHalloween(scope, rng, islandTop, islandW, islandH, elapsed)
            SeasonalSceneTheme.THANKSGIVING ->
                drawThanksgiving(scope, rng, islandTop, islandW, islandH, elapsed)
        }
    }

    // -------------------------------------------------------------------------
    // SEASONS
    // -------------------------------------------------------------------------

    private fun drawSpring(
        s: DrawScope,
        rng: Random,
        oy: Float,
        w: Float,
        h: Float,
        elapsed: Float,
        isDark: Boolean,
    ) {
        val petalColors = listOf(Color(0xFFFFB7D1), Color(0xFFFFD8E7), Color(0xFFFF9EC2), Color(0xFFFFFFFF))
        // Subtle corner blossom clusters
        drawBlossomBranch(s, 0f, oy + h * 0.25f, w * 0.22f, oy + h * 0.12f, isDark, elapsed)
        drawBlossomBranch(s, w, oy + h * 0.72f, w * 0.79f, oy + h * 0.62f, isDark, elapsed + 1.2f)

        val count = 16 + rng.nextInt(8)
        val driftDir = if (rng.nextBoolean()) 1f else -1f
        for (i in 0 until count) {
            val baseX = rng.nextFloat()
            val speed = 0.08f + rng.nextFloat() * 0.11f
            val fallSpeed = 0.11f + rng.nextFloat() * 0.10f
            val phase = rng.nextFloat()
            val px = ((baseX + driftDir * elapsed * speed + sin(elapsed * 1.4f + i) * 0.03f) % 1f + 1f) % 1f
            val py = ((phase + elapsed * fallSpeed) % 1.15f) - 0.08f
            val size = 3.2f + rng.nextFloat() * 2.8f
            val rot = (elapsed * (45f + rng.nextFloat() * 55f) * driftDir + i * 37f) % 360f
            drawPetal(
                s = s,
                center = Offset(px * w, oy + py * h),
                radius = size,
                rotationDeg = rot,
                color = petalColors[i % petalColors.size].copy(alpha = 0.85f),
            )
        }
        // Soft sunlit sparkles
        drawTwinkleStars(s, rng, oy, w, h, elapsed, Color(0xFFFFF7E1), 7, 2.2f)
    }

    private fun drawBlossomBranch(
        s: DrawScope,
        startX: Float,
        startY: Float,
        endX: Float,
        endY: Float,
        isDark: Boolean,
        elapsed: Float,
    ) {
        val sway = sin(elapsed * 1.2f) * 2.2f
        val twig = (if (isDark) Color(0xFF9C7B7A) else Color(0xFF7D5A58)).copy(alpha = 0.55f)
        s.drawLine(twig, Offset(startX, startY), Offset(endX, endY + sway), strokeWidth = 2f, cap = StrokeCap.Round)
        val blossoms = listOf(0.32f, 0.62f, 0.90f)
        for ((idx, frac) in blossoms.withIndex()) {
            val bx = startX + (endX - startX) * frac
            val by = startY + (endY + sway - startY) * frac + if (idx == 1) -4f else 2f
            drawSimpleFlower(s, Offset(bx, by), 4.8f, Color(0xFFFFC2DA), Color(0xFFFFE57F), elapsed * 14f + idx * 40f)
        }
    }

    private fun drawSummer(
        s: DrawScope,
        rng: Random,
        oy: Float,
        w: Float,
        h: Float,
        elapsed: Float,
        isDark: Boolean,
    ) {
        val sunOnLeft = rng.nextBoolean()
        val sunCenter = Offset(if (sunOnLeft) w * 0.14f else w * 0.86f, oy + h * 0.22f)
        val pulse = 1f + sin(elapsed * 2.1f) * 0.08f
        val haloRadius = h * 1.45f * pulse
        s.drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFFFEE9C).copy(alpha = if (isDark) 0.55f else 0.78f),
                    Color(0xFFFFC757).copy(alpha = 0.26f),
                    Color.Transparent,
                ),
                center = sunCenter,
                radius = haloRadius,
            ),
            radius = haloRadius,
            center = sunCenter,
        )
        // Rotating soft rays
        val rayColor = Color(0xFFFFF1AD).copy(alpha = 0.30f)
        for (i in 0 until 8) {
            val angle = (i * 45f + elapsed * 10f) * (PI / 180.0)
            val r1 = h * 0.24f
            val r2 = h * 0.72f * pulse
            s.drawLine(
                color = rayColor,
                start = Offset(sunCenter.x + (cos(angle) * r1).toFloat(), sunCenter.y + (sin(angle) * r1).toFloat()),
                end = Offset(sunCenter.x + (cos(angle) * r2).toFloat(), sunCenter.y + (sin(angle) * r2).toFloat()),
                strokeWidth = 2.4f,
                cap = StrokeCap.Round,
            )
        }
        // Subtle heat shimmer waves
        val shimmerColor = Color(0xFFFFF4C7).copy(alpha = if (isDark) 0.18f else 0.30f)
        for (row in 0 until 4) {
            val baseY = oy + h * (0.34f + row * 0.16f)
            reusedPath.reset()
            val steps = 20
            for (k in 0..steps) {
                val x = (k.toFloat() / steps) * w
                val wave = sin(x * 0.045f - elapsed * (2.6f + row * 0.35f) + row) * 2.5f
                if (k == 0) reusedPath.moveTo(x, baseY + wave) else reusedPath.lineTo(x, baseY + wave)
            }
            s.drawPath(reusedPath, color = shimmerColor, style = Stroke(width = 1.6f, cap = StrokeCap.Round))
        }
        // Floating golden dust motes
        val motes = 12 + rng.nextInt(6)
        for (i in 0 until motes) {
            val mx = ((rng.nextFloat() + elapsed * 0.03f * (if (i % 2 == 0) 1f else -1f)) % 1f + 1f) % 1f
            val my = 0.18f + rng.nextFloat() * 0.68f + sin(elapsed * 1.5f + i) * 0.04f
            val alpha = 0.25f + 0.45f * (0.5f + 0.5f * sin(elapsed * 2.5f + i * 1.3f))
            s.drawCircle(Color(0xFFFFF5C2).copy(alpha = alpha), 1.6f + rng.nextFloat() * 1.6f, Offset(mx * w, oy + my * h))
        }
    }

    private fun drawAutumn(
        s: DrawScope,
        rng: Random,
        oy: Float,
        w: Float,
        h: Float,
        elapsed: Float,
    ) {
        val leafColors = listOf(Color(0xFFD94F2B), Color(0xFFE8862C), Color(0xFFF2B830), Color(0xFFB53A27), Color(0xFFC96A2A))
        val drift = if (rng.nextBoolean()) 1f else -1f
        // Gentle breeze ribbons
        for (b in 0 until 2) {
            val bx = (((elapsed * 0.16f + b * 0.55f) % 1.4f) - 0.2f) * w
            val by = oy + h * (0.30f + b * 0.36f)
            s.drawLine(
                color = Color(0xFFFFE0B2).copy(alpha = 0.24f),
                start = Offset(bx, by),
                end = Offset(bx + drift * 34f, by + sin(elapsed * 3f + b) * 3f),
                strokeWidth = 1.4f,
                cap = StrokeCap.Round,
            )
        }
        val count = 14 + rng.nextInt(6)
        for (i in 0 until count) {
            val startX = rng.nextFloat()
            val fallSpeed = 0.14f + rng.nextFloat() * 0.12f
            val swayFreq = 1.4f + rng.nextFloat() * 1.2f
            val px = ((startX + drift * elapsed * 0.06f + sin(elapsed * swayFreq + i) * 0.045f) % 1f + 1f) % 1f
            val py = ((rng.nextFloat() + elapsed * fallSpeed) % 1.2f) - 0.1f
            val size = 4.2f + rng.nextFloat() * 3.0f
            val rot = (elapsed * (50f + rng.nextFloat() * 65f) * drift + i * 43f) % 360f
            drawLeaf(s, Offset(px * w, oy + py * h), size, rot, leafColors[i % leafColors.size].copy(alpha = 0.88f))
        }
    }

    // -------------------------------------------------------------------------
    // FESTIVALS (SYMBOL-ONLY)
    // -------------------------------------------------------------------------

    private fun drawPongal(
        s: DrawScope,
        rng: Random,
        oy: Float,
        w: Float,
        h: Float,
        elapsed: Float,
        @Suppress("UNUSED_PARAMETER") t: Float,
        isDark: Boolean,
    ) {
        val kolamColor = (if (isDark) Color(0xFFFFF8E1) else Color(0xFFFFFFFF)).copy(alpha = 0.72f)
        // Left & right kolam dot-grid diamonds
        drawKolamPattern(s, Offset(w * 0.22f, oy + h * 0.56f), h * 0.28f, kolamColor, elapsed)
        drawKolamPattern(s, Offset(w * 0.78f, oy + h * 0.56f), h * 0.28f, kolamColor, -elapsed * 0.8f)

        // Sugarcane stalks on both edges
        drawSugarcaneStalk(s, w * 0.07f, oy + h, h * 0.86f, tiltDeg = 10f, elapsed = elapsed)
        drawSugarcaneStalk(s, w * 0.93f, oy + h, h * 0.86f, tiltDeg = -10f, elapsed = elapsed + 0.8f)

        // Center clay Pongal pot boiling over with steam
        val cx = w * 0.5f
        val potY = oy + h * 0.66f
        val potR = h * 0.22f
        val glow = 0.35f + 0.15f * sin(elapsed * 4f)
        s.drawCircle(Color(0xFFFFD54F).copy(alpha = glow), potR * 1.9f, Offset(cx, potY))

        // Terracotta pot body
        s.drawOval(Color(0xFFC25E31), Offset(cx - potR * 1.05f, potY - potR * 0.65f), Size(potR * 2.1f, potR * 1.45f))
        // Decorative cream band
        s.drawLine(Color(0xFFFFECB3), Offset(cx - potR * 0.88f, potY + potR * 0.05f), Offset(cx + potR * 0.88f, potY + potR * 0.05f), strokeWidth = 2f)
        // Pot rim
        s.drawRoundRect(
            color = Color(0xFFD67342),
            topLeft = Offset(cx - potR * 0.72f, potY - potR * 0.85f),
            size = Size(potR * 1.44f, potR * 0.32f),
            cornerRadius = CornerRadius(3f, 3f),
        )
        // Boiling milk/pongal froth overflowing symmetrically
        val frothPulse = 0.85f + 0.18f * sin(elapsed * 5.2f)
        s.drawCircle(Color(0xFFFFFBF0), potR * 0.38f * frothPulse, Offset(cx, potY - potR * 0.92f))
        s.drawCircle(Color(0xFFFFFBF0), potR * 0.26f * frothPulse, Offset(cx - potR * 0.34f, potY - potR * 0.78f))
        s.drawCircle(Color(0xFFFFFBF0), potR * 0.26f * frothPulse, Offset(cx + potR * 0.34f, potY - potR * 0.78f))
        // Overflow drips
        val dripLen = ((elapsed * 0.8f) % 1f) * potR * 0.48f
        s.drawLine(Color(0xFFFFFBF0), Offset(cx - potR * 0.45f, potY - potR * 0.62f), Offset(cx - potR * 0.48f, potY - potR * 0.32f + dripLen), 2.5f, StrokeCap.Round)
        s.drawLine(Color(0xFFFFFBF0), Offset(cx + potR * 0.45f, potY - potR * 0.62f), Offset(cx + potR * 0.48f, potY - potR * 0.32f + dripLen * 0.7f), 2.5f, StrokeCap.Round)
        // Rising steam curls
        for (k in 0 until 3) {
            val phase = (elapsed * 0.55f + k * 0.33f) % 1f
            val sx = cx + (k - 1) * potR * 0.42f + sin(phase * 6f + k) * 3f
            val sy = potY - potR * 1.0f - phase * h * 0.38f
            s.drawCircle(Color.White.copy(alpha = (1f - phase) * 0.55f), 2.5f + phase * 3.2f, Offset(sx, sy))
        }
        drawTwinkleStars(s, rng, oy, w, h, elapsed, Color(0xFFFFE082), 5, 2.0f)
    }

    private fun drawDiwali(
        s: DrawScope,
        rng: Random,
        oy: Float,
        w: Float,
        h: Float,
        elapsed: Float,
    ) {
        // Fireworks bursting gently in the upper zone
        drawFireworkShowcase(s, rng, oy, w, h, elapsed, colorful = false)
        // Warm glowing row of earthen diyas along the bottom edge
        val diyaCount = 5
        for (i in 0 until diyaCount) {
            val dx = w * (0.14f + i * 0.18f)
            val dy = oy + h * 0.76f
            drawDiya(s, Offset(dx, dy), scale = h / 56f, elapsed = elapsed + i * 0.65f)
        }
    }

    private fun drawHoli(
        s: DrawScope,
        rng: Random,
        oy: Float,
        w: Float,
        h: Float,
        elapsed: Float,
    ) {
        val colors = listOf(
            Color(0xFFFF2D95), // Gulal magenta
            Color(0xFFFFD600), // Marigold yellow
            Color(0xFF00D4FF), // Peacock cyan
            Color(0xFFFF6D00), // Vibrant orange
            Color(0xFF76FF03), // Spring lime
            Color(0xFFAA4BFF), // Festive violet
        )
        val bursts = 4
        for (b in 0 until bursts) {
            val period = 2.6f + (b % 2) * 0.5f
            val local = ((elapsed + b * 0.85f) % period) / period
            val bx = w * (0.16f + ((b * 0.27f + rng.nextFloat() * 0.1f) % 0.70f))
            val by = oy + h * (0.30f + rng.nextFloat() * 0.42f)
            val c = colors[(b + (elapsed / period).toInt()) % colors.size]
            val maxR = h * 0.58f
            val r = maxR * (0.2f + local * 0.8f)
            val alpha = (1f - local) * 0.62f
            s.drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(c.copy(alpha = alpha), c.copy(alpha = alpha * 0.25f), Color.Transparent),
                    center = Offset(bx, by),
                    radius = r.coerceAtLeast(1f),
                ),
                radius = r.coerceAtLeast(1f),
                center = Offset(bx, by),
            )
            // Powder droplets fanning outward
            for (p in 0 until 10) {
                val angle = (p * 36f + b * 19f) * (PI / 180.0)
                val dist = r * (0.65f + (p % 3) * 0.16f)
                val px = bx + (cos(angle) * dist).toFloat()
                val py = by + (sin(angle) * dist).toFloat()
                s.drawCircle(c.copy(alpha = alpha * 1.1f), 2.2f + (p % 2), Offset(px, py))
            }
        }
        // Drifting powder motes
        for (i in 0 until 18) {
            val mx = ((rng.nextFloat() + elapsed * 0.04f) % 1f) * w
            val my = oy + ((rng.nextFloat() + sin(elapsed + i) * 0.08f) % 1f + 1f) % 1f * h
            s.drawCircle(colors[i % colors.size].copy(alpha = 0.55f), 2f + (i % 3) * 0.7f, Offset(mx, my))
        }
    }

    private fun drawEidOrRamadan(
        s: DrawScope,
        rng: Random,
        oy: Float,
        w: Float,
        h: Float,
        elapsed: Float,
        isRamadan: Boolean,
    ) {
        val gold = Color(0xFFFFE082)
        val moonOnLeft = rng.nextBoolean()
        val moonPos = Offset(if (moonOnLeft) w * 0.18f else w * 0.82f, oy + h * 0.42f)
        drawCrescentMoon(s, moonPos, h * 0.25f, gold)

        // Swaying warm brass hanging lanterns
        val lanternXs = if (isRamadan) listOf(0.38f, 0.54f, 0.68f) else listOf(0.34f, 0.50f, 0.66f, 0.80f)
        for ((idx, frac) in lanternXs.withIndex()) {
            val lx = if (moonOnLeft) frac * w else (1f - frac) * w
            val cordLen = h * (0.24f + (idx % 2) * 0.15f)
            val swayDeg = sin(elapsed * (1.3f + idx * 0.18f) + idx) * 6.5f
            drawHangingLantern(s, Offset(lx, oy), cordLen, swayDeg, gold, Color(0xFFFFB74D))
        }
        drawTwinkleStars(s, rng, oy, w, h, elapsed, Color(0xFFFFF3C4), if (isRamadan) 10 else 14, 2.8f)
    }

    private fun drawOnam(
        s: DrawScope,
        rng: Random,
        oy: Float,
        w: Float,
        h: Float,
        elapsed: Float,
        @Suppress("UNUSED_PARAMETER") isDark: Boolean,
    ) {
        val rings = listOf(Color(0xFFFFFFFF), Color(0xFFFFD600), Color(0xFFFF6F00), Color(0xFFC62828), Color(0xFF2E7D32))
        // Two rotating pookalam flower mandalas + smaller center bloom
        drawPookalam(s, Offset(w * 0.22f, oy + h * 0.50f), h * 0.34f, rings, elapsed * 8f)
        drawPookalam(s, Offset(w * 0.78f, oy + h * 0.50f), h * 0.34f, rings, -elapsed * 8f)
        drawPookalam(s, Offset(w * 0.50f, oy + h * 0.50f), h * 0.24f, rings.reversed(), elapsed * 11f)

        // Drifting marigold & jasmine petals
        for (i in 0 until 12) {
            val px = ((rng.nextFloat() + elapsed * 0.05f * (if (i % 2 == 0) 1f else -1f)) % 1f + 1f) % 1f
            val py = ((rng.nextFloat() + elapsed * 0.10f) % 1.1f) - 0.05f
            drawPetal(s, Offset(px * w, oy + py * h), 3.2f, elapsed * 60f + i * 35f, rings[i % rings.size].copy(alpha = 0.85f))
        }
    }

    private fun drawChristmas(
        s: DrawScope,
        rng: Random,
        oy: Float,
        w: Float,
        h: Float,
        elapsed: Float,
        isDark: Boolean,
    ) {
        // Fairy lights draped softly along the top rim
        val lightColors = listOf(Color(0xFFFF5252), Color(0xFFFFD740), Color(0xFF69F0AE), Color(0xFF80D8FF), Color(0xFFFFE57F))
        val wireColor = (if (isDark) Color(0xFFE0F2FE) else Color(0xFF334155)).copy(alpha = 0.45f)
        reusedPath.reset()
        val bulblCount = 9
        for (k in 0..24) {
            val fx = k / 24f
            val sag = sin(fx * PI).toFloat() * h * 0.22f
            if (k == 0) reusedPath.moveTo(fx * w, oy + 4f + sag) else reusedPath.lineTo(fx * w, oy + 4f + sag)
        }
        s.drawPath(reusedPath, wireColor, style = Stroke(width = 1.3f))
        for (i in 1..bulblCount) {
            val fx = i.toFloat() / (bulblCount + 1)
            val sag = sin(fx * PI).toFloat() * h * 0.22f
            val twinkle = 0.45f + 0.55f * (0.5f + 0.5f * sin(elapsed * 3.8f + i * 1.4f))
            val c = lightColors[i % lightColors.size]
            s.drawCircle(c.copy(alpha = twinkle * 0.40f), 7f, Offset(fx * w, oy + 6f + sag))
            s.drawCircle(c.copy(alpha = twinkle), 2.5f, Offset(fx * w, oy + 6f + sag))
        }
        // Crisp falling snowflakes
        val flakes = 18 + rng.nextInt(8)
        for (i in 0 until flakes) {
            val sx = ((rng.nextFloat() + sin(elapsed * 1.1f + i) * 0.03f) % 1f + 1f) % 1f
            val sy = ((rng.nextFloat() + elapsed * (0.10f + (i % 4) * 0.03f)) % 1.12f) - 0.06f
            drawSnowflake(s, Offset(sx * w, oy + sy * h), 2.6f + (i % 3) * 1.1f, Color.White.copy(alpha = 0.85f), elapsed * 25f + i * 21f)
        }
    }

    private fun drawFireworkShowcase(
        s: DrawScope,
        rng: Random,
        oy: Float,
        w: Float,
        h: Float,
        elapsed: Float,
        colorful: Boolean,
    ) {
        val palette = if (colorful) {
            listOf(Color(0xFFFFD54F), Color(0xFFFF5252), Color(0xFF40C4FF), Color(0xFFFF80AB), Color(0xFF69F0AE))
        } else {
            listOf(Color(0xFFFFD54F), Color(0xFFFFB74D), Color(0xFFFF8A65), Color(0xFFFFF59D))
        }
        val count = 4
        for (b in 0 until count) {
            val cycle = 2.2f + (b % 2) * 0.45f
            val phase = ((elapsed + b * 0.62f) % cycle) / cycle
            val cx = w * (0.16f + ((b * 0.24f + rng.nextFloat() * 0.08f) % 0.72f))
            val cy = oy + h * (0.24f + rng.nextFloat() * 0.30f)
            val color = palette[(b + ((elapsed + b * 0.62f) / cycle).toInt()) % palette.size]

            if (phase < 0.22f) {
                val u = phase / 0.22f
                val ry = oy + h * 0.88f - (oy + h * 0.88f - cy) * u
                s.drawCircle(color.copy(alpha = 0.9f), 2f, Offset(cx, ry))
            } else {
                val u = (phase - 0.22f) / 0.78f
                val maxR = h * 0.46f
                val alpha = (1f - u) * 0.92f
                val rays = 12
                for (r in 0 until rays) {
                    val angle = (r * (360f / rays) + b * 17f) * (PI / 180.0)
                    val inner = maxR * u * 0.32f
                    val outer = maxR * u
                    s.drawLine(
                        color = color.copy(alpha = alpha),
                        start = Offset(cx + (cos(angle) * inner).toFloat(), cy + (sin(angle) * inner).toFloat()),
                        end = Offset(cx + (cos(angle) * outer).toFloat(), cy + (sin(angle) * outer).toFloat()),
                        strokeWidth = 2f,
                        cap = StrokeCap.Round,
                    )
                    s.drawCircle(Color.White.copy(alpha = alpha * 0.85f), 1.4f, Offset(cx + (cos(angle) * outer).toFloat(), cy + (sin(angle) * outer).toFloat()))
                }
            }
        }
    }

    private fun drawLunarNewYear(
        s: DrawScope,
        rng: Random,
        oy: Float,
        w: Float,
        h: Float,
        elapsed: Float,
    ) {
        val xs = listOf(0.18f, 0.42f, 0.64f, 0.84f)
        for ((idx, frac) in xs.withIndex()) {
            val cord = h * (0.18f + (idx % 2) * 0.16f)
            val sway = sin(elapsed * (1.6f + idx * 0.12f) + idx) * 7f
            drawRedLantern(s, Offset(frac * w, oy), cord, sway, h * 0.22f)
        }
        drawTwinkleStars(s, rng, oy, w, h, elapsed, Color(0xFFFFD54F), 10, 2.3f)
        for (i in 0 until 8) {
            val px = ((rng.nextFloat() + elapsed * 0.05f) % 1f) * w
            val py = ((rng.nextFloat() + elapsed * 0.10f) % 1.1f) - 0.05f
            drawPetal(s, Offset(px, oy + py * h), 2.8f, elapsed * 50f + i * 33f, Color(0xFFFFCCD5).copy(alpha = 0.8f))
        }
    }

    private fun drawMarigoldToranScene(
        s: DrawScope,
        rng: Random,
        oy: Float,
        w: Float,
        h: Float,
        elapsed: Float,
        accent: Color,
        hasLotus: Boolean,
    ) {
        // Marigold & mango-leaf toran across the top
        drawToranGarland(s, oy, w, h, elapsed)
        drawDiya(s, Offset(w * 0.22f, oy + h * 0.74f), h / 58f, elapsed)
        drawDiya(s, Offset(w * 0.78f, oy + h * 0.74f), h / 58f, elapsed + 0.9f)
        if (hasLotus) {
            drawSimpleFlower(s, Offset(w * 0.50f, oy + h * 0.62f), h * 0.20f, Color(0xFFFFA6C9), Color(0xFFFFE066), sin(elapsed) * 6f)
        }
        drawTwinkleStars(s, rng, oy, w, h, elapsed, accent.copy(alpha = 0.9f), 8, 2.2f)
    }

    private fun drawNavratri(
        s: DrawScope,
        rng: Random,
        oy: Float,
        w: Float,
        h: Float,
        elapsed: Float,
    ) {
        val ringColors = listOf(Color(0xFFFFB74D), Color(0xFFFF4081), Color(0xFFFFEB3B), Color(0xFFAB47BC))
        drawPookalam(s, Offset(w * 0.5f, oy + h * 0.52f), h * 0.36f, ringColors, elapsed * 14f)
        // Crossed tapping dandiya sticks on left & right sides
        for (side in listOf(-1f, 1f)) {
            val baseX = w * (0.5f + side * 0.32f)
            val baseY = oy + h * 0.52f
            val tap = sin(elapsed * 5.2f + if (side > 0) 0f else 1.5f) * 16f
            s.rotate(degrees = 32f + tap, pivot = Offset(baseX, baseY)) {
                drawRoundRect(Color(0xFFFFD54F), Offset(baseX - 2.2f, baseY - h * 0.24f), Size(4.4f, h * 0.48f), CornerRadius(2f, 2f))
            }
            s.rotate(degrees = -32f - tap, pivot = Offset(baseX, baseY)) {
                drawRoundRect(Color(0xFFFF4081), Offset(baseX - 2.2f, baseY - h * 0.24f), Size(4.4f, h * 0.48f), CornerRadius(2f, 2f))
            }
        }
        drawTwinkleStars(s, rng, oy, w, h, elapsed, Color(0xFFFFF59D), 8, 2.2f)
    }

    private fun drawDurgaPuja(
        s: DrawScope,
        rng: Random,
        oy: Float,
        w: Float,
        h: Float,
        elapsed: Float,
        isDark: Boolean,
    ) {
        val alpona = (if (isDark) Color(0xFFFFF8F2) else Color(0xFF9B1C2E)).copy(alpha = 0.58f)
        // Symmetric alpona lotus arcs
        for (fx in listOf(0.20f, 0.50f, 0.80f)) {
            s.drawCircle(alpona, h * 0.26f, Offset(w * fx, oy + h * 0.92f), style = Stroke(width = 1.8f))
            s.drawCircle(Color(0xFFD32F2F).copy(alpha = 0.6f), h * 0.14f, Offset(w * fx, oy + h * 0.92f))
        }
        drawSimpleFlower(s, Offset(w * 0.35f, oy + h * 0.46f), h * 0.19f, Color(0xFFFFB2C8), Color(0xFFFFE082), elapsed * 8f)
        drawSimpleFlower(s, Offset(w * 0.65f, oy + h * 0.46f), h * 0.19f, Color(0xFFFFB2C8), Color(0xFFFFE082), -elapsed * 8f)
        drawDiya(s, Offset(w * 0.50f, oy + h * 0.66f), h / 56f, elapsed)
        drawTwinkleStars(s, rng, oy, w, h, elapsed, Color(0xFFFFD54F), 8, 2.0f)
    }

    private fun drawBihu(
        s: DrawScope,
        rng: Random,
        oy: Float,
        w: Float,
        h: Float,
        elapsed: Float,
        isDark: Boolean,
    ) {
        // Woven red-white gamosa diamond border
        val red = Color(0xFFD32F2F).copy(alpha = 0.82f)
        val white = (if (isDark) Color(0xFFFFF8F0) else Color.White).copy(alpha = 0.72f)
        val bandY = oy + h * 0.82f
        s.drawLine(red, Offset(w * 0.06f, bandY), Offset(w * 0.94f, bandY), 2.5f)
        for (i in 0 until 9) {
            val dx = w * (0.12f + i * 0.095f)
            s.rotate(45f, Offset(dx, bandY)) {
                drawRect(if (i % 2 == 0) red else white, Offset(dx - 3.5f, bandY - 3.5f), Size(7f, 7f))
            }
        }
        // Floating spring orchid blooms & glowing lamps
        for (i in 0 until 10) {
            val px = ((rng.nextFloat() + elapsed * 0.05f) % 1f) * w
            val py = ((rng.nextFloat() + elapsed * 0.09f) % 1.05f) - 0.03f
            drawPetal(s, Offset(px, oy + py * h), 3.0f, elapsed * 45f + i * 31f, Color(0xFFFFCBD8).copy(alpha = 0.85f))
        }
        drawDiya(s, Offset(w * 0.28f, oy + h * 0.62f), h / 60f, elapsed)
        drawDiya(s, Offset(w * 0.72f, oy + h * 0.62f), h / 60f, elapsed + 0.7f)
    }

    private fun drawUgadi(
        s: DrawScope,
        rng: Random,
        oy: Float,
        w: Float,
        h: Float,
        elapsed: Float,
        @Suppress("UNUSED_PARAMETER") isDark: Boolean,
    ) {
        drawToranGarland(s, oy, w, h, elapsed)
        // Festive brass pot glow in center
        val cx = w * 0.5f
        val cy = oy + h * 0.68f
        s.drawCircle(Color(0xFFFFE082).copy(alpha = 0.35f + 0.12f * sin(elapsed * 3.5f)), h * 0.30f, Offset(cx, cy))
        s.drawOval(Color(0xFFDAA520), Offset(cx - 10f, cy - 8f), Size(20f, 16f))
        s.drawOval(Color(0xFF4CAF50), Offset(cx - 12f, cy - 13f), Size(9f, 6f))
        s.drawOval(Color(0xFF4CAF50), Offset(cx + 3f, cy - 13f), Size(9f, 6f))
        s.drawCircle(Color(0xFFFFF5E1), 4.5f, Offset(cx, cy - 11f))
        // Floating neem/jasmine blossoms
        for (i in 0 until 12) {
            val px = ((rng.nextFloat() + elapsed * 0.04f) % 1f) * w
            val py = ((rng.nextFloat() + elapsed * 0.09f) % 1.1f) - 0.05f
            drawPetal(s, Offset(px, oy + py * h), 2.8f, elapsed * 50f + i * 29f, Color(0xFFFFFFE0).copy(alpha = 0.85f))
        }
    }

    private fun drawLohri(
        s: DrawScope,
        rng: Random,
        oy: Float,
        w: Float,
        h: Float,
        elapsed: Float,
    ) {
        val cx = w * 0.5f
        val baseY = oy + h * 0.80f
        val flicker = 1f + sin(elapsed * 9.5f) * 0.12f
        s.drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFFF9800).copy(alpha = 0.55f), Color.Transparent),
                center = Offset(cx, baseY - h * 0.16f),
                radius = h * 0.85f * flicker,
            ),
            radius = h * 0.85f * flicker,
            center = Offset(cx, baseY - h * 0.16f),
        )
        // Crossed wooden logs
        s.rotate(-14f, Offset(cx, baseY)) {
            drawRoundRect(Color(0xFF5D4037), Offset(cx - 18f, baseY - 3f), Size(36f, 6f), CornerRadius(3f, 3f))
        }
        s.rotate(14f, Offset(cx, baseY)) {
            drawRoundRect(Color(0xFF4E342E), Offset(cx - 18f, baseY - 3f), Size(36f, 6f), CornerRadius(3f, 3f))
        }
        // Layered flames
        drawFlame(s, Offset(cx, baseY - 4f), h * 0.44f * flicker, h * 0.28f, Color(0xFFFF5722))
        drawFlame(s, Offset(cx, baseY - 4f), h * 0.30f * flicker, h * 0.18f, Color(0xFFFFB300))
        drawFlame(s, Offset(cx, baseY - 4f), h * 0.18f * flicker, h * 0.10f, Color(0xFFFFF59D))
        // Rising embers & popcorn sparks
        for (i in 0 until 16) {
            val phase = (elapsed * (0.45f + (i % 4) * 0.11f) + rng.nextFloat()) % 1f
            val ex = cx + (rng.nextFloat() - 0.5f) * w * 0.72f + sin(elapsed * 3f + i) * 6f
            val ey = baseY - phase * h * 0.85f
            val c = if (i % 3 == 0) Color(0xFFFFF3E0) else Color(0xFFFFAB40)
            s.drawCircle(c.copy(alpha = (1f - phase) * 0.9f), 1.8f + (i % 2) * 0.9f, Offset(ex, ey))
        }
    }

    private fun drawMakarSankranti(
        s: DrawScope,
        rng: Random,
        oy: Float,
        w: Float,
        h: Float,
        elapsed: Float,
        isDark: Boolean,
    ) {
        val kiteColors = listOf(Color(0xFFFF5252), Color(0xFFFFD600), Color(0xFF29B6F6), Color(0xFF66BB6A), Color(0xFFFF7043))
        val stringColor = (if (isDark) Color(0xFFE0F2FE) else Color(0xFF334155)).copy(alpha = 0.55f)
        val kiteCount = 3
        for (i in 0 until kiteCount) {
            val kx = w * (0.20f + i * 0.30f) + sin(elapsed * (1.2f + i * 0.2f) + i) * 14f
            // Soar gently into the headroom right above the nav pill!
            val ky = oy - 6f - (i % 2) * 14f + cos(elapsed * (1.5f + i * 0.18f) + i) * 6f
            val anchor = Offset(w * (0.15f + i * 0.35f), oy + h * 0.85f)
            reusedPath.reset()
            reusedPath.moveTo(anchor.x, anchor.y)
            reusedPath.quadraticTo((anchor.x + kx) * 0.5f - 10f, (anchor.y + ky) * 0.55f, kx, ky)
            s.drawPath(reusedPath, stringColor, style = Stroke(width = 1.2f))

            val size = 10f + (i % 2) * 2.5f
            val tilt = sin(elapsed * 2.1f + i) * 12f
            val color = kiteColors[(i + (rng.nextInt(kiteColors.size))) % kiteColors.size]
            s.rotate(tilt, Offset(kx, ky)) {
                reusedPath.reset()
                reusedPath.moveTo(kx, ky - size)
                reusedPath.lineTo(kx + size * 0.82f, ky)
                reusedPath.lineTo(kx, ky + size)
                reusedPath.lineTo(kx - size * 0.82f, ky)
                reusedPath.close()
                drawPath(reusedPath, color)
                drawLine(Color.White.copy(alpha = 0.7f), Offset(kx, ky - size), Offset(kx, ky + size), 1f)
                drawLine(Color.White.copy(alpha = 0.7f), Offset(kx - size * 0.82f, ky), Offset(kx + size * 0.82f, ky), 1f)
                // Tail bow
                drawLine(color.copy(alpha = 0.9f), Offset(kx, ky + size), Offset(kx + sin(elapsed * 5f + i) * 6f, ky + size + 10f), 1.8f, StrokeCap.Round)
            }
        }
    }

    private fun drawTricolorFestival(
        s: DrawScope,
        rng: Random,
        oy: Float,
        w: Float,
        h: Float,
        elapsed: Float,
        isDark: Boolean,
        showWheel: Boolean,
    ) {
        val bands = listOf(Color(0xFFFF9933), Color(0xFFFFFFFF), Color(0xFF138808))
        for ((idx, color) in bands.withIndex()) {
            val baseY = oy + h * (0.28f + idx * 0.22f)
            reusedPath.reset()
            for (k in 0..24) {
                val x = (k / 24f) * w
                val y = baseY + sin(x * 0.032f - elapsed * 2.2f + idx * 0.5f) * 4.5f
                if (k == 0) reusedPath.moveTo(x, y) else reusedPath.lineTo(x, y)
            }
            s.drawPath(reusedPath, color.copy(alpha = if (isDark) 0.58f else 0.75f), style = Stroke(width = 5f, cap = StrokeCap.Round))
        }
        if (showWheel) {
            val center = Offset(w * 0.5f, oy + h * 0.50f)
            val r = h * 0.20f
            val wheelColor = Color(0xFF000080).copy(alpha = if (isDark) 0.65f else 0.82f)
            s.drawCircle(wheelColor, r, center, style = Stroke(width = 2f))
            for (i in 0 until 12) {
                val angle = (i * 30f + elapsed * 14f) * (PI / 180.0)
                s.drawLine(
                    wheelColor,
                    center,
                    Offset(center.x + (cos(angle) * r).toFloat(), center.y + (sin(angle) * r).toFloat()),
                    1.2f,
                )
            }
        }
        drawTwinkleStars(s, rng, oy, w, h, elapsed, Color(0xFFFFF8E1), 8, 2.0f)
    }

    private fun drawHalloween(
        s: DrawScope,
        rng: Random,
        oy: Float,
        w: Float,
        h: Float,
        elapsed: Float,
    ) {
        // Subtle smiling glowing jack-o'-lanterns
        drawJackOLantern(s, Offset(w * 0.18f, oy + h * 0.66f), h * 0.22f, elapsed)
        drawJackOLantern(s, Offset(w * 0.82f, oy + h * 0.66f), h * 0.22f, elapsed + 1.1f)
        // Tiny fluttering bat silhouettes
        for (i in 0 until 3) {
            val bx = (((elapsed * (0.14f + i * 0.03f) + i * 0.35f) % 1.2f) - 0.1f) * w
            val by = oy + h * (0.28f + (i % 2) * 0.20f) + sin(elapsed * 4f + i) * 5f
            val wing = sin(elapsed * 14f + i * 2f) * 5f
            val batColor = Color(0xFF1A1026).copy(alpha = 0.85f)
            s.drawLine(batColor, Offset(bx - 8f, by - wing), Offset(bx, by + 1f), 2.2f, StrokeCap.Round)
            s.drawLine(batColor, Offset(bx + 8f, by - wing), Offset(bx, by + 1f), 2.2f, StrokeCap.Round)
        }
        drawTwinkleStars(s, rng, oy, w, h, elapsed, Color(0xFFFFB74D), 8, 2.2f)
    }

    private fun drawThanksgiving(
        s: DrawScope,
        rng: Random,
        oy: Float,
        w: Float,
        h: Float,
        elapsed: Float,
    ) {
        drawAutumn(s, rng, oy, w, h, elapsed)
        drawHangingLantern(s, Offset(w * 0.20f, oy), h * 0.28f, sin(elapsed * 1.4f) * 5f, Color(0xFFFFE082), Color(0xFFFF9800))
        drawHangingLantern(s, Offset(w * 0.80f, oy), h * 0.28f, sin(elapsed * 1.4f + 1.2f) * 5f, Color(0xFFFFE082), Color(0xFFFF9800))
    }

    // -------------------------------------------------------------------------
    // SHARED SYMBOL PRIMITIVES
    // -------------------------------------------------------------------------

    private fun drawPetal(s: DrawScope, center: Offset, radius: Float, rotationDeg: Float, color: Color) {
        s.rotate(rotationDeg, center) {
            drawOval(color, Offset(center.x - radius, center.y - radius * 0.56f), Size(radius * 2f, radius * 1.12f))
        }
    }

    private fun drawLeaf(s: DrawScope, center: Offset, size: Float, rotationDeg: Float, color: Color) {
        s.rotate(rotationDeg, center) {
            reusedPath.reset()
            reusedPath.moveTo(center.x - size, center.y)
            reusedPath.quadraticTo(center.x, center.y - size * 0.78f, center.x + size, center.y)
            reusedPath.quadraticTo(center.x, center.y + size * 0.78f, center.x - size, center.y)
            reusedPath.close()
            drawPath(reusedPath, color)
            drawLine(color.copy(alpha = 0.45f), Offset(center.x - size, center.y), Offset(center.x + size * 0.7f, center.y), 0.9f)
        }
    }

    private fun drawSimpleFlower(s: DrawScope, center: Offset, r: Float, petalColor: Color, coreColor: Color, rotDeg: Float) {
        s.rotate(rotDeg, center) {
            for (i in 0 until 5) {
                val angle = (i * 72f) * (PI / 180.0)
                val px = center.x + (cos(angle) * r * 0.55f).toFloat()
                val py = center.y + (sin(angle) * r * 0.55f).toFloat()
                drawCircle(petalColor, r * 0.42f, Offset(px, py))
            }
            drawCircle(coreColor, r * 0.30f, center)
        }
    }

    private fun drawSnowflake(s: DrawScope, center: Offset, r: Float, color: Color, rotDeg: Float) {
        s.rotate(rotDeg, center) {
            for (i in 0 until 3) {
                val a = (i * 60f) * (PI / 180.0)
                val dx = (cos(a) * r).toFloat()
                val dy = (sin(a) * r).toFloat()
                drawLine(color, Offset(center.x - dx, center.y - dy), Offset(center.x + dx, center.y + dy), 1.3f, StrokeCap.Round)
            }
        }
    }

    private fun drawTwinkleStars(s: DrawScope, rng: Random, oy: Float, w: Float, h: Float, elapsed: Float, color: Color, count: Int, maxR: Float) {
        for (i in 0 until count) {
            val sx = (0.06f + rng.nextFloat() * 0.88f) * w
            val sy = oy + (0.14f + rng.nextFloat() * 0.72f) * h
            val tw = 0.25f + 0.75f * (0.5f + 0.5f * sin(elapsed * (2.6f + (i % 3) * 0.8f) + i * 1.7f))
            val r = maxR * tw
            s.drawLine(color.copy(alpha = tw), Offset(sx - r, sy), Offset(sx + r, sy), 1.4f, StrokeCap.Round)
            s.drawLine(color.copy(alpha = tw), Offset(sx, sy - r), Offset(sx, sy + r), 1.4f, StrokeCap.Round)
        }
    }

    private fun drawDiya(s: DrawScope, center: Offset, scale: Float, elapsed: Float) {
        val sc = scale.coerceIn(0.75f, 1.35f)
        val flicker = 0.88f + 0.16f * sin(elapsed * 8.5f)
        // Glow halo
        s.drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFFFD54F).copy(alpha = 0.55f * flicker), Color.Transparent),
                center = Offset(center.x, center.y - 8f * sc),
                radius = 18f * sc * flicker,
            ),
            radius = 18f * sc * flicker,
            center = Offset(center.x, center.y - 8f * sc),
        )
        // Flame
        drawFlame(s, Offset(center.x, center.y - 2f * sc), 10f * sc * flicker, 6.2f * sc, Color(0xFFFF9800))
        drawFlame(s, Offset(center.x, center.y - 2f * sc), 6.2f * sc * flicker, 3.6f * sc, Color(0xFFFFF59D))
        // Terracotta lamp bowl
        reusedPath.reset()
        reusedPath.moveTo(center.x - 10f * sc, center.y)
        reusedPath.quadraticTo(center.x, center.y + 8.5f * sc, center.x + 10f * sc, center.y)
        reusedPath.close()
        s.drawPath(reusedPath, Color(0xFFC85D2F))
        s.drawLine(Color(0xFFFFCC80), Offset(center.x - 9f * sc, center.y), Offset(center.x + 9f * sc, center.y), 1.4f * sc)
    }

    private fun drawFlame(s: DrawScope, base: Offset, height: Float, width: Float, color: Color) {
        reusedPath.reset()
        reusedPath.moveTo(base.x, base.y)
        reusedPath.quadraticTo(base.x - width, base.y - height * 0.45f, base.x, base.y - height)
        reusedPath.quadraticTo(base.x + width, base.y - height * 0.45f, base.x, base.y)
        reusedPath.close()
        s.drawPath(reusedPath, color)
    }

    private fun drawCrescentMoon(s: DrawScope, center: Offset, r: Float, color: Color) {
        s.drawCircle(color.copy(alpha = 0.25f), r * 1.65f, center)
        s.drawCircle(color, r, center)
        // Punch crescent cutout using deep sky tint matching the bar
        s.drawCircle(Color(0xFF153245), r * 0.84f, Offset(center.x + r * 0.36f, center.y - r * 0.16f))
    }

    private fun drawHangingLantern(s: DrawScope, top: Offset, cordLen: Float, swayDeg: Float, frameColor: Color, glowColor: Color) {
        s.rotate(swayDeg, top) {
            drawLine(frameColor.copy(alpha = 0.7f), top, Offset(top.x, top.y + cordLen), 1.2f)
            val ly = top.y + cordLen + 5f
            drawCircle(glowColor.copy(alpha = 0.35f), 11f, Offset(top.x, ly))
            drawRoundRect(glowColor, Offset(top.x - 4.5f, ly - 5f), Size(9f, 10f), CornerRadius(3f, 3f))
            drawRoundRect(frameColor, Offset(top.x - 4.5f, ly - 5f), Size(9f, 10f), CornerRadius(3f, 3f), style = Stroke(1.3f))
        }
    }

    private fun drawRedLantern(s: DrawScope, top: Offset, cordLen: Float, swayDeg: Float, r: Float) {
        s.rotate(swayDeg, top) {
            drawLine(Color(0xFFFFD54F), top, Offset(top.x, top.y + cordLen), 1.2f)
            val cy = top.y + cordLen + r * 0.78f
            drawCircle(Color(0xFFFF5252).copy(alpha = 0.32f), r * 1.6f, Offset(top.x, cy))
            drawOval(Color(0xFFD50000), Offset(top.x - r * 0.9f, cy - r * 0.7f), Size(r * 1.8f, r * 1.4f))
            drawLine(Color(0xFFFFD54F), Offset(top.x - r * 0.45f, cy - r * 0.68f), Offset(top.x + r * 0.45f, cy - r * 0.68f), 2f)
            drawLine(Color(0xFFFFD54F), Offset(top.x - r * 0.45f, cy + r * 0.68f), Offset(top.x + r * 0.45f, cy + r * 0.68f), 2f)
            drawLine(Color(0xFFFFD54F), Offset(top.x, cy + r * 0.7f), Offset(top.x, cy + r * 1.35f), 1.8f, StrokeCap.Round)
        }
    }

    private fun drawKolamPattern(s: DrawScope, center: Offset, radius: Float, color: Color, elapsed: Float) {
        s.rotate(sin(elapsed * 0.5f) * 8f, center) {
            // Interlaced diamond loops
            drawCircle(color, radius * 0.85f, center, style = Stroke(1.4f))
            rotate(45f, center) {
                drawRect(color, Offset(center.x - radius * 0.62f, center.y - radius * 0.62f), Size(radius * 1.24f, radius * 1.24f), style = Stroke(1.3f))
            }
            // Classic 3x3 kolam dot grid
            for (r in -1..1) {
                for (c in -1..1) {
                    drawCircle(color, 1.8f, Offset(center.x + c * radius * 0.42f, center.y + r * radius * 0.42f))
                }
            }
        }
    }

    private fun drawSugarcaneStalk(s: DrawScope, baseX: Float, baseY: Float, len: Float, tiltDeg: Float, elapsed: Float) {
        val sway = sin(elapsed * 1.6f) * 2.5f
        s.rotate(tiltDeg + sway, Offset(baseX, baseY)) {
            drawLine(Color(0xFF43A047), Offset(baseX, baseY), Offset(baseX, baseY - len), 5f, StrokeCap.Round)
            for (seg in 1..4) {
                val ny = baseY - len * (seg / 5f)
                drawLine(Color(0xFFC5E1A5), Offset(baseX - 3f, ny), Offset(baseX + 3f, ny), 1.6f)
            }
            // Arching sugarcane leaves at top
            drawLine(Color(0xFF66BB6A), Offset(baseX, baseY - len), Offset(baseX + 12f, baseY - len - 8f), 2.2f, StrokeCap.Round)
            drawLine(Color(0xFF81C784), Offset(baseX, baseY - len + 4f), Offset(baseX - 11f, baseY - len - 6f), 2.0f, StrokeCap.Round)
        }
    }

    private fun drawPookalam(s: DrawScope, center: Offset, radius: Float, colors: List<Color>, rotDeg: Float) {
        s.rotate(rotDeg, center) {
            for (i in colors.indices) {
                val frac = 1f - (i.toFloat() / colors.size) * 0.78f
                val r = radius * frac
                drawCircle(colors[i].copy(alpha = 0.88f), r, center)
                if (i == 0 || i == 2) {
                    val dots = 8 + (colors.size - i) * 2
                    for (d in 0 until dots) {
                        val a = (d * (360f / dots)) * (PI / 180.0)
                        drawCircle(Color(0xFFFFF8E1).copy(alpha = 0.72f), 1.5f, Offset(center.x + (cos(a) * r * 0.86f).toFloat(), center.y + (sin(a) * r * 0.86f).toFloat()))
                    }
                }
            }
        }
    }

    private fun drawToranGarland(s: DrawScope, oy: Float, w: Float, h: Float, elapsed: Float) {
        val count = 11
        for (i in 0 until count) {
            val fx = (i + 0.5f) / count
            val sag = sin((fx * 2f % 1f) * PI).toFloat() * h * 0.14f
            val x = fx * w
            val y = oy + 6f + sag + sin(elapsed * 1.4f + i) * 1.2f
            // Mango leaf
            s.drawOval(Color(0xFF2E7D32), Offset(x - 3f, y), Size(6f, 11f))
            // Marigold bloom on alternating nodes
            if (i % 2 == 0) {
                s.drawCircle(Color(0xFFFFA000), 4.8f, Offset(x, y + 1f))
                s.drawCircle(Color(0xFFFFD54F), 2.4f, Offset(x, y + 1f))
            }
        }
    }

    private fun drawJackOLantern(s: DrawScope, center: Offset, r: Float, elapsed: Float) {
        val glow = 0.82f + 0.18f * sin(elapsed * 7.2f)
        s.drawCircle(Color(0xFFFF9800).copy(alpha = 0.30f * glow), r * 1.8f, center)
        s.drawRect(Color(0xFF4E342E), Offset(center.x - 2f, center.y - r * 1.15f), Size(4f, r * 0.45f))
        s.drawOval(Color(0xFFEF6C00), Offset(center.x - r * 1.1f, center.y - r * 0.82f), Size(r * 2.2f, r * 1.65f))
        val eyeColor = Color(0xFFFFEB3B).copy(alpha = glow)
        s.drawCircle(eyeColor, r * 0.18f, Offset(center.x - r * 0.36f, center.y - r * 0.16f))
        s.drawCircle(eyeColor, r * 0.18f, Offset(center.x + r * 0.36f, center.y - r * 0.16f))
        s.drawArc(eyeColor, 15f, 150f, false, Offset(center.x - r * 0.52f, center.y + r * 0.05f), Size(r * 1.04f, r * 0.52f), style = Stroke(2.2f, cap = StrokeCap.Round))
    }
}

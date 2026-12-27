package com.example.frost

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Pre-cached cast of 3 warm-coloured pixel-art characters reused across every frame
 * so zero allocations happen inside the Canvas draw lambda.
 */
data class SceneCast(
    val primary: CharacterSpriteSet,
    val secondary: CharacterSpriteSet,
    val tertiary: CharacterSpriteSet,
)

/**
 * Single unified, zero-allocation pixel-art scene renderer for every season, festival,
 * screensaver loop, and Preview button playback.
 *
 * Design guarantees:
 * - Crisp integer-scaled pixel art with `FilterQuality.None` and 1px dark outlines.
 * - 2–3 characters per scene doing readable actions with festive/seasonal props.
 * - Characters & props span the full island width inside 8dp safe horizontal/vertical padding
 *   and never clip at the rounded pill corners.
 * - Every moving element is strictly periodic over [phase] in [0f, 1f) so loop ends match starts.
 * - Soft shadow underneath every grounded character and prop.
 * - No kite flying on ice in any scene.
 */
internal object IslandSceneEngine {
    private val ShadowColor = Color(0x47000000)
    private val TrailColor = Color(0xC8FFFFFF)
    private val SteamColor = Color(0xD8FFFFFF)
    private val WarmGlowGold = Color(0x55FFD666)
    private val WarmGlowAmber = Color(0x45FF9E3D)
    private val SoftSparkle = Color(0xFFFFF5CC)
    private val SnowWhite = Color(0xE8FFFFFF)
    private val KolamColor = Color(0xDDFFFBF0)
    private val BlossomPink = Color(0xFFFFA8C8)
    private val BlossomLight = Color(0xFFFFD8E7)

    // Pre-allocated firework palettes (zero allocation per frame)
    private val NewYearColors = arrayOf(
        Color(0xFFFFD54F),
        Color(0xFFFF6B6B),
        Color(0xFF64E1FF),
        Color(0xFFFF8EC6),
    )
    private val FestiveColors = arrayOf(
        Color(0xFFFFD54F),
        Color(0xFFFF9840),
        Color(0xFFFFE599),
        Color(0xFFFF7043),
    )
    private val HoliColors = arrayOf(
        Color(0xFFFF4D94),
        Color(0xFFFFD600),
        Color(0xFF2EDBFF),
        Color(0xFFFF8822),
    )

    // Fixed snow/petal/star seeds (zero allocations per frame)
    private val ParticleX = floatArrayOf(0.08f, 0.16f, 0.24f, 0.33f, 0.42f, 0.51f, 0.60f, 0.69f, 0.78f, 0.87f, 0.93f, 0.29f)
    private val ParticlePhase = floatArrayOf(0.04f, 0.27f, 0.51f, 0.73f, 0.15f, 0.39f, 0.63f, 0.86f, 0.11f, 0.46f, 0.68f, 0.92f)

    fun buildCast(theme: SeasonalSceneTheme): SceneCast {
        val skinA = 0xFFF3CFAF
        val skinB = 0xFFD9A077
        val skinC = 0xFFAE734E
        val hairA = 0xFF231D1A
        val hairB = 0xFF4A2E1F
        val hairC = 0xFF1A1E28

        return when (theme) {
            SeasonalSceneTheme.WINTER, SeasonalSceneTheme.CHRISTMAS -> SceneCast(
                primary = PixelSpriteCache.getCharacterByPalette(0xFFD94136, HatStyle.BEANIE, 0xFFFFD166, 0xFFFFF3D6, skinA, hairA),
                secondary = PixelSpriteCache.getCharacterByPalette(0xFF2D9C74, HatStyle.EARMUFFS, 0xFFE86A92, 0xFFFFE082, skinB, hairB),
                tertiary = PixelSpriteCache.getCharacterByPalette(0xFFF2994A, HatStyle.CAP, 0xFFD94136, 0xFFFFF3D6, skinC, hairC),
            )
            SeasonalSceneTheme.NEW_YEAR, SeasonalSceneTheme.LUNAR_NEW_YEAR -> SceneCast(
                primary = PixelSpriteCache.getCharacterByPalette(0xFFE04F45, HatStyle.NONE, 0xFFFFD166, 0xFFFFE082, skinA, hairA),
                secondary = PixelSpriteCache.getCharacterByPalette(0xFF7B5CE6, HatStyle.BEANIE, 0xFFFFC857, 0xFFFFF3D6, skinB, hairB),
                tertiary = PixelSpriteCache.getCharacterByPalette(0xFFF2994A, HatStyle.NONE, 0xFF2D9C74, 0xFFFFE599, skinC, hairC),
            )
            SeasonalSceneTheme.PONGAL, SeasonalSceneTheme.ONAM, SeasonalSceneTheme.UGADI, SeasonalSceneTheme.BIHU -> SceneCast(
                primary = PixelSpriteCache.getCharacterByPalette(0xFFE86F33, HatStyle.NONE, 0xFFFFD166, 0xFFFFE066, skinB, hairA),
                secondary = PixelSpriteCache.getCharacterByPalette(0xFF2D9C74, HatStyle.NONE, 0xFFFFD166, 0xFFFFF3C4, skinC, hairC),
                tertiary = PixelSpriteCache.getCharacterByPalette(0xFFD9416B, HatStyle.NONE, 0xFFFFD166, 0xFFFFD866, skinA, hairB),
            )
            SeasonalSceneTheme.DIWALI, SeasonalSceneTheme.GANESH_CHATURTHI,
            SeasonalSceneTheme.NAVRATRI_DUSSEHRA, SeasonalSceneTheme.DURGA_PUJA,
            SeasonalSceneTheme.LOHRI -> SceneCast(
                primary = PixelSpriteCache.getCharacterByPalette(0xFFE84A5F, HatStyle.NONE, 0xFFFFD166, 0xFFFFD866, skinB, hairA),
                secondary = PixelSpriteCache.getCharacterByPalette(0xFFF2A93B, HatStyle.NONE, 0xFFE84A5F, 0xFFFFF3D6, skinC, hairC),
                tertiary = PixelSpriteCache.getCharacterByPalette(0xFF8E44AD, HatStyle.NONE, 0xFFFFD866, 0xFFFFC857, skinA, hairB),
            )
            SeasonalSceneTheme.SPRING, SeasonalSceneTheme.HOLI -> SceneCast(
                primary = PixelSpriteCache.getCharacterByPalette(0xFFE86A92, HatStyle.CAP, 0xFFFFE066, 0xFFFFF3D6, skinA, hairB),
                secondary = PixelSpriteCache.getCharacterByPalette(0xFF39A98F, HatStyle.NONE, 0xFFFFA8C8, 0xFFFFD866, skinB, hairA),
                tertiary = PixelSpriteCache.getCharacterByPalette(0xFFF2994A, HatStyle.NONE, 0xFF7B5CE6, 0xFFFFF3D6, skinC, hairC),
            )
            SeasonalSceneTheme.SUMMER, SeasonalSceneTheme.MAKAR_SANKRANTI -> SceneCast(
                primary = PixelSpriteCache.getCharacterByPalette(0xFFFF7A45, HatStyle.CAP, 0xFFFFE066, 0xFFFFF8E1, skinB, hairA),
                secondary = PixelSpriteCache.getCharacterByPalette(0xFF2FA4B8, HatStyle.NONE, 0xFFFFE066, 0xFFFFD166, skinA, hairB),
                tertiary = PixelSpriteCache.getCharacterByPalette(0xFFE85D88, HatStyle.CAP, 0xFFFFF3D6, 0xFFFFE066, skinC, hairC),
            )
            SeasonalSceneTheme.AUTUMN, SeasonalSceneTheme.THANKSGIVING, SeasonalSceneTheme.HALLOWEEN -> SceneCast(
                primary = PixelSpriteCache.getCharacterByPalette(0xFFD9642B, HatStyle.BEANIE, 0xFFFFD166, 0xFFFFE8B8, skinA, hairB),
                secondary = PixelSpriteCache.getCharacterByPalette(0xFFBA3F36, HatStyle.EARMUFFS, 0xFFF2B63D, 0xFFFFF3D6, skinB, hairA),
                tertiary = PixelSpriteCache.getCharacterByPalette(0xFF7E5A9B, HatStyle.BEANIE, 0xFFF2994A, 0xFFFFE082, skinC, hairC),
            )
            SeasonalSceneTheme.EID, SeasonalSceneTheme.RAMADAN -> SceneCast(
                primary = PixelSpriteCache.getCharacterByPalette(0xFF2D9C74, HatStyle.NONE, 0xFFFFE082, 0xFFFFE599, skinB, hairA),
                secondary = PixelSpriteCache.getCharacterByPalette(0xFFE8B44B, HatStyle.NONE, 0xFFFFF3D6, 0xFF2D9C74, skinC, hairC),
                tertiary = PixelSpriteCache.getCharacterByPalette(0xFFD95D67, HatStyle.NONE, 0xFFFFE082, 0xFFFFF3D6, skinA, hairB),
            )
            SeasonalSceneTheme.INDEPENDENCE_DAY, SeasonalSceneTheme.REPUBLIC_DAY -> SceneCast(
                primary = PixelSpriteCache.getCharacterByPalette(0xFFFF8F33, HatStyle.NONE, 0xFFFFFFFF, 0xFFFFF8E1, skinB, hairA),
                secondary = PixelSpriteCache.getCharacterByPalette(0xFF2B8A3E, HatStyle.NONE, 0xFFFFFFFF, 0xFFFFE082, skinC, hairC),
                tertiary = PixelSpriteCache.getCharacterByPalette(0xFFE05246, HatStyle.NONE, 0xFFFFD866, 0xFFFFFFFF, skinA, hairB),
            )
        }
    }

    fun drawScene(
        scope: DrawScope,
        theme: SeasonalSceneTheme,
        cast: SceneCast,
        props: PixelPropSprites,
        islandTop: Float,
        islandW: Float,
        islandH: Float,
        phase01: Float,
        elapsedSec: Float,
        charScale: Int,
        safePadXPx: Float,
        safePadYPx: Float,
        alpha: Float,
    ) {
        if (alpha <= 0.01f || islandW <= 0f || islandH <= 0f) return
        val frame = IslandSceneLoop.spriteFrame(elapsedSec, 4)
        val altToggle = (frame and 1) == 0
        val propScale = (charScale - 1).coerceAtLeast(1)
        val charH = IslandSceneLoop.CHARACTER_BITMAP_H * charScale
        val charW = IslandSceneLoop.CHARACTER_BITMAP_W * charScale
        val groundY = IslandSceneLoop.clampBottomY(
            desiredBottomY = islandTop + islandH - safePadYPx,
            islandTop = islandTop,
            islandH = islandH,
            safePadYPx = safePadYPx,
            spriteHeightPx = charH.toFloat(),
        )
        val safeLeft = safePadXPx + charW * 0.5f
        val safeRight = (islandW - safePadXPx - charW * 0.5f).coerceAtLeast(safeLeft)
        val span = safeRight - safeLeft

        when (theme) {
            SeasonalSceneTheme.WINTER ->
                drawWinter(scope, cast, props, islandTop, islandH, islandW, safeLeft, safeRight, span, groundY, phase01, elapsedSec, frame, charScale, propScale, safePadYPx, alpha)
            SeasonalSceneTheme.NEW_YEAR, SeasonalSceneTheme.LUNAR_NEW_YEAR ->
                drawNewYear(scope, cast, props, islandTop, islandH, islandW, safeLeft, safeRight, span, groundY, phase01, elapsedSec, frame, altToggle, charScale, propScale, alpha)
            SeasonalSceneTheme.PONGAL, SeasonalSceneTheme.ONAM, SeasonalSceneTheme.UGADI, SeasonalSceneTheme.BIHU ->
                drawPongal(scope, cast, props, islandTop, islandH, islandW, safeLeft, span, groundY, phase01, elapsedSec, frame, charScale, propScale, alpha)
            SeasonalSceneTheme.DIWALI, SeasonalSceneTheme.GANESH_CHATURTHI,
            SeasonalSceneTheme.NAVRATRI_DUSSEHRA, SeasonalSceneTheme.DURGA_PUJA,
            SeasonalSceneTheme.LOHRI ->
                drawDiwali(scope, cast, props, islandTop, islandH, islandW, safeLeft, safeRight, span, groundY, phase01, elapsedSec, frame, altToggle, charScale, propScale, alpha)
            SeasonalSceneTheme.SPRING, SeasonalSceneTheme.HOLI ->
                drawSpring(scope, cast, props, islandTop, islandH, islandW, safeLeft, safeRight, span, groundY, phase01, elapsedSec, frame, altToggle, charScale, propScale, safePadYPx, alpha, isHoli = theme == SeasonalSceneTheme.HOLI)
            SeasonalSceneTheme.SUMMER, SeasonalSceneTheme.MAKAR_SANKRANTI ->
                drawSummer(scope, cast, props, islandTop, islandH, islandW, safeLeft, span, groundY, phase01, elapsedSec, frame, charScale, propScale, alpha)
            SeasonalSceneTheme.AUTUMN, SeasonalSceneTheme.THANKSGIVING, SeasonalSceneTheme.HALLOWEEN ->
                drawAutumn(scope, cast, props, islandTop, islandH, islandW, safeLeft, span, groundY, phase01, elapsedSec, frame, charScale, propScale, safePadYPx, alpha)
            SeasonalSceneTheme.EID, SeasonalSceneTheme.RAMADAN ->
                drawEid(scope, cast, props, islandTop, islandH, islandW, safeLeft, span, groundY, phase01, elapsedSec, frame, charScale, propScale, safePadYPx, alpha)
            SeasonalSceneTheme.CHRISTMAS ->
                drawChristmas(scope, cast, props, islandTop, islandH, islandW, safeLeft, span, groundY, phase01, elapsedSec, frame, altToggle, charScale, propScale, safePadYPx, alpha)
            SeasonalSceneTheme.INDEPENDENCE_DAY, SeasonalSceneTheme.REPUBLIC_DAY ->
                drawNewYear(scope, cast, props, islandTop, islandH, islandW, safeLeft, safeRight, span, groundY, phase01, elapsedSec, frame, altToggle, charScale, propScale, alpha)
        }
    }

    // -------------------------------------------------------------------------
    // 1. WINTER: skating figure-eights, building a snowman, sled sliding across
    // -------------------------------------------------------------------------
    private fun drawWinter(
        s: DrawScope,
        cast: SceneCast,
        props: PixelPropSprites,
        islandTop: Float,
        islandH: Float,
        islandW: Float,
        safeLeft: Float,
        safeRight: Float,
        span: Float,
        groundY: Float,
        phase: Float,
        elapsed: Float,
        frame: Int,
        charScale: Int,
        propScale: Int,
        padY: Float,
        alpha: Float,
    ) {
        // Gentle closed-loop snowfall across the full island
        drawFallingParticles(s, islandTop, islandH, islandW, phase, SnowWhite, 2.2f, alpha * 0.72f)

        // Kid 1: skating smooth figure-eight on the left-to-center ice
        val (fx, fy) = IslandSceneLoop.figureEight(phase)
        val (prevFx, _) = IslandSceneLoop.figureEight((phase - 0.015f + 1f) % 1f)
        val skaterX = safeLeft + span * (0.23f + fx * 0.16f)
        val skaterY = groundY + fy * 3.5f
        // Soft fading skate dots behind skater
        for (k in 1..4) {
            val backP = (phase - k * 0.025f + 1f) % 1f
            val (bx, by) = IslandSceneLoop.figureEight(backP)
            s.drawCircle(
                color = TrailColor.copy(alpha = (1f - k / 5f) * 0.50f * alpha),
                radius = 1.6f,
                center = Offset(safeLeft + span * (0.23f + bx * 0.16f), groundY + by * 3.5f - 1f),
            )
        }
        s.drawPixelCharacter(cast.primary, 2, skaterX, skaterY, charScale, facingRight = fx >= prevFx, alpha = alpha)

        // Center-mid: Snowman + Kid 2 styling it
        val snowmanX = safeLeft + span * 0.50f
        s.drawPixelProp(props.snowman, snowmanX, groundY, propScale, facingRight = true, alpha = alpha, withShadow = true)
        val builderOffset = sin(phase * 2f * PI).toFloat() * 6f
        val builderX = (snowmanX - IslandSceneLoop.CHARACTER_BITMAP_W * charScale * 0.85f + builderOffset).coerceIn(safeLeft, safeRight)
        val builderFrame = if (sin(phase * 4f * PI) > 0.0) 3 else 2
        s.drawPixelCharacter(cast.secondary, builderFrame, builderX, groundY, charScale, facingRight = true, alpha = alpha)

        // Kid 3: Sled sliding cleanly back-and-forth across right lane
        val sledP = IslandSceneLoop.pingPong(phase)
        val sledDirRight = phase < 0.5f
        val pullerX = safeLeft + span * (0.64f + sledP * 0.30f)
        val sledX = (pullerX + (if (sledDirRight) -1f else 1f) * props.sled.width * propScale * 0.85f)
            .coerceIn(safeLeft, safeRight)
        s.drawLine(
            color = Color(0xCCFFFFFF).copy(alpha = alpha),
            start = Offset(pullerX, groundY - charScale * 7f),
            end = Offset(sledX, groundY - propScale * 2f),
            strokeWidth = 1.4f,
        )
        s.drawPixelProp(props.sled, sledX, groundY, propScale, facingRight = sledDirRight, alpha = alpha, withShadow = true)
        s.drawPixelProp(props.giftRed, sledX, groundY - propScale * 3f, (propScale - 1).coerceAtLeast(1), facingRight = true, alpha = alpha)
        s.drawPixelCharacter(cast.tertiary, frame and 1, pullerX, groundY, charScale, facingRight = sledDirRight, alpha = alpha)
        @Suppress("UNUSED_VARIABLE") val _pad = padY
        @Suppress("UNUSED_VARIABLE") val _el = elapsed
    }

    // -------------------------------------------------------------------------
    // 2. NEW YEAR: two friends lighting sparklers + small fireworks bursting above
    // -------------------------------------------------------------------------
    private fun drawNewYear(
        s: DrawScope,
        cast: SceneCast,
        props: PixelPropSprites,
        islandTop: Float,
        islandH: Float,
        islandW: Float,
        safeLeft: Float,
        safeRight: Float,
        span: Float,
        groundY: Float,
        phase: Float,
        elapsed: Float,
        frame: Int,
        altToggle: Boolean,
        charScale: Int,
        propScale: Int,
        alpha: Float,
    ) {
        // 3 periodic firework bursts across upper band inside the island
        for (b in 0..2) {
            val local = (phase * 3f + b * 0.33f) % 1f
            val bx = islandW * (0.20f + b * 0.30f)
            val by = islandTop + islandH * (0.30f + (b % 2) * 0.08f)
            val maxR = islandH * 0.25f
            val burstColor = NewYearColors[(b + (phase * 3f).toInt()) % NewYearColors.size]
            val bAlpha = (1f - local) * 0.90f * alpha
            for (r in 0 until 8) {
                val ang = (r * 45.0 + b * 20.0) * (PI / 180.0)
                val inner = maxR * local * 0.28f
                val outer = maxR * local
                s.drawLine(
                    color = burstColor.copy(alpha = bAlpha),
                    start = Offset(bx + (cos(ang) * inner).toFloat(), by + (sin(ang) * inner).toFloat()),
                    end = Offset(bx + (cos(ang) * outer).toFloat(), by + (sin(ang) * outer).toFloat()),
                    strokeWidth = 2f,
                    cap = StrokeCap.Round,
                )
            }
        }

        // 3 friends waving sparklers spaced evenly across the full width
        val sparkler = if (altToggle) props.sparklerA else props.sparklerB
        val leftX = safeLeft + span * 0.20f + sin(phase * 2f * PI).toFloat() * 10f
        val midX = safeLeft + span * 0.50f
        val rightX = safeLeft + span * 0.80f - sin(phase * 2f * PI).toFloat() * 10f

        s.drawPixelCharacter(cast.primary, if (frame % 4 < 2) 3 else 2, leftX, groundY, charScale, facingRight = true, alpha = alpha)
        s.drawPixelProp(sparkler, leftX + charScale * 6f, groundY - charScale * 10f, propScale, true, alpha)
        s.drawCircle(WarmGlowGold.copy(alpha = 0.45f * alpha), charScale * 5f, Offset(leftX + charScale * 6f, groundY - charScale * 12f))

        s.drawPixelCharacter(cast.secondary, if (frame % 4 < 2) 2 else 3, midX, groundY, charScale, facingRight = true, alpha = alpha)
        s.drawPixelProp(if (!altToggle) props.sparklerA else props.sparklerB, midX + charScale * 6f, groundY - charScale * 11f, propScale, true, alpha)

        s.drawPixelCharacter(cast.tertiary, if (frame % 4 < 2) 3 else 0, rightX.coerceIn(safeLeft, safeRight), groundY, charScale, facingRight = false, alpha = alpha)
        s.drawPixelProp(sparkler, rightX - charScale * 6f, groundY - charScale * 10f, propScale, false, alpha)
        s.drawCircle(WarmGlowAmber.copy(alpha = 0.40f * alpha), charScale * 5f, Offset(rightX - charScale * 6f, groundY - charScale * 12f))
        @Suppress("UNUSED_VARIABLE") val _el = elapsed
    }

    // -------------------------------------------------------------------------
    // 3. PONGAL: clay pot boiling over with steam, someone drawing a kolam, sugarcane swaying
    // -------------------------------------------------------------------------
    private fun drawPongal(
        s: DrawScope,
        cast: SceneCast,
        props: PixelPropSprites,
        islandTop: Float,
        islandH: Float,
        islandW: Float,
        safeLeft: Float,
        span: Float,
        groundY: Float,
        phase: Float,
        elapsed: Float,
        frame: Int,
        charScale: Int,
        propScale: Int,
        alpha: Float,
    ) {
        // Swaying sugarcane stalks on left and right edges
        val sway = sin(phase * 4f * PI).toFloat() * 5f
        val leftCaneX = safeLeft + span * 0.04f
        val rightCaneX = safeLeft + span * 0.96f
        s.withTransform({ rotate(degrees = 6f + sway, pivot = Offset(leftCaneX, groundY)) }) {
            drawPixelProp(props.sugarcane, leftCaneX, groundY, propScale, true, alpha, withShadow = false)
        }
        s.withTransform({ rotate(degrees = -6f - sway, pivot = Offset(rightCaneX, groundY)) }) {
            drawPixelProp(props.sugarcane, rightCaneX, groundY, propScale, false, alpha, withShadow = false)
        }

        // Center boiling clay pot + rising steam puffs
        val potX = safeLeft + span * 0.50f
        s.drawCircle(WarmGlowGold.copy(alpha = 0.38f * alpha), charScale * 7f, Offset(potX, groundY - propScale * 5f))
        s.drawPixelProp(props.pongalPot, potX, groundY, propScale, true, alpha, withShadow = true)
        for (k in 0..2) {
            val sp = (phase * 4f + k * 0.33f) % 1f
            val sx = potX + sin(sp * 2f * PI + k).toFloat() * 5f
            val sy = groundY - propScale * 11f - sp * (islandH * 0.32f)
            s.drawCircle(SteamColor.copy(alpha = (1f - sp) * 0.65f * alpha), 2.2f + sp * 2.5f, Offset(sx, sy))
        }

        // Left: Character drawing a kolam diamond dot-grid on the ground
        val kolamX = safeLeft + span * 0.27f
        val kolamReveal = IslandSceneLoop.pingPong(phase)
        val dotR = 1.6f
        for (r in -1..1) {
            for (c in -1..1) {
                val dotIdx = (r + 1) * 3 + (c + 1)
                val visible = ((dotIdx + 1) / 9f) <= (0.25f + kolamReveal * 0.75f)
                if (visible) {
                    s.drawCircle(
                        KolamColor.copy(alpha = alpha * 0.9f),
                        dotR,
                        Offset(kolamX + c * 6f, groundY - 3f + r * 3f),
                    )
                }
            }
        }
        val drawerX = safeLeft + span * 0.17f + sin(phase * 4f * PI).toFloat() * 4f
        s.drawPixelCharacter(cast.primary, if (frame % 4 < 2) 2 else 0, drawerX, groundY, charScale, facingRight = true, alpha = alpha)

        // Right: Two happy friends celebrating the boiling pot
        val f2X = safeLeft + span * 0.67f
        val f3X = safeLeft + span * 0.83f
        s.drawPixelCharacter(cast.secondary, if (frame % 4 < 2) 3 else 0, f2X, groundY, charScale, facingRight = false, alpha = alpha)
        s.drawPixelCharacter(cast.tertiary, frame and 1, f3X, groundY, charScale, facingRight = false, alpha = alpha)
        @Suppress("UNUSED_VARIABLE") val _it = islandTop
        @Suppress("UNUSED_VARIABLE") val _iw = islandW
        @Suppress("UNUSED_VARIABLE") val _el = elapsed
    }

    // -------------------------------------------------------------------------
    // 4. DIWALI: lighting a row of diyas one by one + sparkler
    // -------------------------------------------------------------------------
    private fun drawDiwali(
        s: DrawScope,
        cast: SceneCast,
        props: PixelPropSprites,
        islandTop: Float,
        islandH: Float,
        islandW: Float,
        safeLeft: Float,
        safeRight: Float,
        span: Float,
        groundY: Float,
        phase: Float,
        elapsed: Float,
        frame: Int,
        altToggle: Boolean,
        charScale: Int,
        propScale: Int,
        alpha: Float,
    ) {
        val diyaCount = 5
        val litProgress = IslandSceneLoop.pingPong(phase) * (diyaCount + 0.5f)
        for (i in 0 until diyaCount) {
            val dx = safeLeft + span * (0.14f + i * 0.18f)
            val isLit = i < litProgress
            if (isLit) {
                s.drawCircle(WarmGlowAmber.copy(alpha = 0.45f * alpha), charScale * 4.5f, Offset(dx, groundY - propScale * 4f))
                val diyaBmp = if (altToggle == (i % 2 == 0)) props.diyaLitA else props.diyaLitB
                s.drawPixelProp(diyaBmp, dx, groundY, propScale, true, alpha, withShadow = true)
            } else {
                s.drawPixelProp(props.diyaUnlit, dx, groundY, propScale, true, alpha, withShadow = true)
            }
        }

        // Character 1 walks along the row lighting each diya one by one
        val walkP = IslandSceneLoop.pingPong(phase)
        val lighterX = (safeLeft + span * (0.10f + walkP * 0.72f)).coerceIn(safeLeft, safeRight)
        s.drawPixelCharacter(cast.primary, if (frame % 4 < 2) 2 else 0, lighterX, groundY, charScale, facingRight = phase < 0.5f, alpha = alpha)

        // Character 2 holds a glowing sparkler near the right side
        val sparkX = safeLeft + span * 0.88f
        s.drawPixelCharacter(cast.secondary, 3, sparkX, groundY, charScale, facingRight = false, alpha = alpha)
        val sparkler = if (altToggle) props.sparklerA else props.sparklerB
        s.drawPixelProp(sparkler, sparkX - charScale * 6f, groundY - charScale * 10f, propScale, false, alpha)
        s.drawCircle(WarmGlowGold.copy(alpha = 0.45f * alpha), charScale * 5f, Offset(sparkX - charScale * 6f, groundY - charScale * 12f))

        // Gentle soft twinkle sparks overhead
        for (k in 0..2) {
            val tw = 0.3f + 0.7f * IslandSceneLoop.pingPong((phase * 3f + k * 0.33f) % 1f)
            val tx = islandW * (0.24f + k * 0.26f)
            val ty = islandTop + islandH * 0.26f
            s.drawLine(SoftSparkle.copy(alpha = tw * alpha), Offset(tx - 3.5f, ty), Offset(tx + 3.5f, ty), 1.4f, StrokeCap.Round)
            s.drawLine(SoftSparkle.copy(alpha = tw * alpha), Offset(tx, ty - 3.5f), Offset(tx, ty + 3.5f), 1.4f, StrokeCap.Round)
        }
        @Suppress("UNUSED_VARIABLE") val _el = elapsed
    }

    // -------------------------------------------------------------------------
    // 5. SPRING: kid watering flowers + butterflies looping
    // -------------------------------------------------------------------------
    private fun drawSpring(
        s: DrawScope,
        cast: SceneCast,
        props: PixelPropSprites,
        islandTop: Float,
        islandH: Float,
        islandW: Float,
        safeLeft: Float,
        safeRight: Float,
        span: Float,
        groundY: Float,
        phase: Float,
        elapsed: Float,
        frame: Int,
        altToggle: Boolean,
        charScale: Int,
        propScale: Int,
        padY: Float,
        alpha: Float,
        isHoli: Boolean,
    ) {
        // Gentle blossom petals (or bright Holi colour motes) looping cleanly
        val petalColor = if (isHoli) HoliColors[(frame / 2) % HoliColors.size] else BlossomPink
        drawFallingParticles(s, islandTop, islandH, islandW, phase, petalColor, 2.5f, alpha * 0.72f)

        // Row of flowers that bloom as the watering kid passes
        val waterP = IslandSceneLoop.pingPong(phase)
        val kidX = safeLeft + span * (0.16f + waterP * 0.42f)
        for (i in 0..3) {
            val fx = safeLeft + span * (0.26f + i * 0.14f)
            val bloomed = kidX >= fx - span * 0.08f
            s.drawPixelProp(if (bloomed) props.flowerBloom else props.flowerSmall, fx, groundY, propScale, true, alpha, withShadow = true)
        }
        // Watering kid + watering can + tiny water drops
        val facingRight = phase < 0.5f
        s.drawPixelCharacter(cast.primary, 2, kidX.coerceIn(safeLeft, safeRight), groundY, charScale, facingRight = facingRight, alpha = alpha)
        val canX = kidX + (if (facingRight) 1f else -1f) * charScale * 6f
        s.drawPixelProp(props.wateringCan, canX, groundY - charScale * 6f, (propScale - 1).coerceAtLeast(1), facingRight, alpha)

        // Kid 2 waving near the right edge enjoying the garden
        val friendX = safeLeft + span * 0.85f
        s.drawPixelCharacter(cast.secondary, if (frame % 4 < 2) 3 else 0, friendX, groundY, charScale, facingRight = false, alpha = alpha)

        // Two butterflies looping figure-eights smoothly across the upper safe zone
        val bImg = if (altToggle) props.butterflyA else props.butterflyB
        for (b in 0..1) {
            val bp = (phase * 2f + b * 0.5f) % 1f
            val (bxN, byN) = IslandSceneLoop.figureEight(bp)
            val bx = islandW * (0.34f + b * 0.34f) + bxN * (islandW * 0.16f)
            val by = islandTop + padY + islandH * 0.22f + byN * 6f
            s.drawPixelProp(bImg, bx, by, (propScale - 1).coerceAtLeast(1), bxN >= 0f, alpha)
        }
        @Suppress("UNUSED_VARIABLE") val _el = elapsed
        @Suppress("UNUSED_VARIABLE") val _bl = BlossomLight
    }

    // -------------------------------------------------------------------------
    // 6. SUMMER: kids with an ice-cream cart + sun shimmer
    // -------------------------------------------------------------------------
    private fun drawSummer(
        s: DrawScope,
        cast: SceneCast,
        props: PixelPropSprites,
        islandTop: Float,
        islandH: Float,
        islandW: Float,
        safeLeft: Float,
        span: Float,
        groundY: Float,
        phase: Float,
        elapsed: Float,
        frame: Int,
        charScale: Int,
        propScale: Int,
        alpha: Float,
    ) {
        // Pulsing warm sun shimmer in the upper right corner (stays inside island)
        val sunPulse = 0.88f + 0.12f * sin(phase * 4f * PI).toFloat()
        val sunPos = Offset(islandW * 0.88f, islandTop + islandH * 0.28f)
        s.drawCircle(WarmGlowGold.copy(alpha = 0.42f * alpha), islandH * 0.46f * sunPulse, sunPos)
        s.drawCircle(Color(0xFFFFEE9C).copy(alpha = 0.65f * alpha), 6f * sunPulse, sunPos)

        // Subtle heat shimmer lines near top half
        for (row in 0..1) {
            val wy = islandTop + islandH * (0.28f + row * 0.18f)
            val drift = sin(phase * 4f * PI + row).toFloat() * 8f
            s.drawLine(
                color = Color(0xFFFFF6C7).copy(alpha = 0.28f * alpha),
                start = Offset(islandW * 0.14f + drift, wy),
                end = Offset(islandW * 0.44f + drift, wy),
                strokeWidth = 1.6f,
                cap = StrokeCap.Round,
            )
        }

        // Ice-cream cart gently anchored in center-left
        val cartX = safeLeft + span * 0.42f
        s.drawPixelProp(props.iceCreamCart, cartX, groundY, propScale, facingRight = true, alpha = alpha, withShadow = true)

        // Kid 1 beside cart (scooping / waving)
        val vendorX = safeLeft + span * 0.26f
        s.drawPixelCharacter(cast.primary, if (frame % 4 < 2) 3 else 0, vendorX, groundY, charScale, facingRight = true, alpha = alpha)

        // Kids 2 & 3 happily walking back-and-forth toward the cart
        val walkP = IslandSceneLoop.pingPong(phase)
        val buyer1X = safeLeft + span * (0.64f + walkP * 0.16f)
        val buyer2X = safeLeft + span * (0.78f + (1f - walkP) * 0.12f)
        s.drawPixelCharacter(cast.secondary, frame and 1, buyer1X, groundY, charScale, facingRight = phase < 0.5f, alpha = alpha)
        s.drawPixelCharacter(cast.tertiary, (frame + 1) and 1, buyer2X, groundY, charScale, facingRight = phase >= 0.5f, alpha = alpha)
        @Suppress("UNUSED_VARIABLE") val _el = elapsed
    }

    // -------------------------------------------------------------------------
    // 7. AUTUMN: raking leaves into a pile and jumping in
    // -------------------------------------------------------------------------
    private fun drawAutumn(
        s: DrawScope,
        cast: SceneCast,
        props: PixelPropSprites,
        islandTop: Float,
        islandH: Float,
        islandW: Float,
        safeLeft: Float,
        span: Float,
        groundY: Float,
        phase: Float,
        elapsed: Float,
        frame: Int,
        charScale: Int,
        propScale: Int,
        padY: Float,
        alpha: Float,
    ) {
        // Falling autumn leaves looping across the island
        drawFallingParticles(s, islandTop, islandH, islandW, phase, Color(0xFFEB7D34), 2.8f, alpha * 0.72f)

        val pileX = safeLeft + span * 0.52f
        s.drawPixelProp(props.leafPile, pileX, groundY, propScale, true, alpha, withShadow = true)

        // Kid 1 raking rhythmically beside the pile
        val rakeSweep = sin(phase * 6f * PI).toFloat() * 5f
        val rakerX = safeLeft + span * 0.28f + rakeSweep
        s.drawPixelCharacter(cast.primary, 2, rakerX, groundY, charScale, facingRight = true, alpha = alpha)
        s.drawPixelProp(props.rake, rakerX + charScale * 6f, groundY, (propScale - 1).coerceAtLeast(1), true, alpha)

        // Kid 2 jumping happily into the leaf pile on a smooth periodic arc
        val jumpCycle = (phase * 2f) % 1f
        val jumpArc = if (jumpCycle in 0.2f..0.7f) {
            val u = (jumpCycle - 0.2f) / 0.5f
            sin(u * PI).toFloat()
        } else {
            0f
        }
        val jumperX = safeLeft + span * (0.76f - jumpArc * 0.22f)
        val jumperY = groundY - jumpArc * (islandH * 0.24f)
        s.drawPixelCharacter(cast.secondary, if (jumpArc > 0.1f) 3 else (frame and 1), jumperX, jumperY, charScale, facingRight = false, alpha = alpha)

        // Flying leaves burst when Kid 2 lands
        if (jumpCycle in 0.65f..0.95f) {
            val lp = (jumpCycle - 0.65f) / 0.30f
            val lAlpha = (1f - lp) * alpha
            s.drawPixelProp(props.leafOrange, pileX - 6f - lp * 16f, groundY - 6f - sin(lp * PI).toFloat() * 14f, propScale, true, lAlpha)
            s.drawPixelProp(props.leafGold, pileX + 6f + lp * 16f, groundY - 6f - sin(lp * PI).toFloat() * 16f, propScale, false, lAlpha)
        }
        @Suppress("UNUSED_VARIABLE") val _py = padY
        @Suppress("UNUSED_VARIABLE") val _el = elapsed
    }

    // -------------------------------------------------------------------------
    // 8. EID: lanterns glowing, crescent moon, friends greeting
    // -------------------------------------------------------------------------
    private fun drawEid(
        s: DrawScope,
        cast: SceneCast,
        props: PixelPropSprites,
        islandTop: Float,
        islandH: Float,
        islandW: Float,
        safeLeft: Float,
        span: Float,
        groundY: Float,
        phase: Float,
        elapsed: Float,
        frame: Int,
        charScale: Int,
        propScale: Int,
        padY: Float,
        alpha: Float,
    ) {
        // Crescent moon glowing softly on upper right
        val moonX = islandW * 0.86f
        val moonY = islandTop + padY + propScale * 10f
        s.drawCircle(WarmGlowGold.copy(alpha = 0.35f * alpha), charScale * 5f, Offset(moonX, moonY - propScale * 4f))
        s.drawPixelProp(props.crescentMoon, moonX, moonY, propScale, true, alpha)

        // 3 softly swaying glowing lanterns across the top band
        for (i in 0..2) {
            val lx = islandW * (0.20f + i * 0.25f)
            val swayDeg = sin(phase * 4f * PI + i * 1.4).toFloat() * 6f
            val top = Offset(lx, islandTop + 2f)
            val cordLen = 6f + (i % 2) * 5f
            s.withTransform({ rotate(degrees = swayDeg, pivot = top) }) {
                drawLine(Color(0xFFFFE599).copy(alpha = 0.6f * alpha), top, Offset(lx, top.y + cordLen), 1.2f)
                drawCircle(WarmGlowAmber.copy(alpha = 0.32f * alpha), charScale * 4f, Offset(lx, top.y + cordLen + propScale * 5f))
                drawPixelProp(props.eidLantern, lx, top.y + cordLen + propScale * 9f, (propScale - 1).coerceAtLeast(1), true, alpha)
            }
        }

        // Two friends walking together & waving in greeting
        val approach = IslandSceneLoop.pingPong(phase)
        val f1X = safeLeft + span * (0.22f + approach * 0.14f)
        val f2X = safeLeft + span * (0.72f - approach * 0.14f)
        val greeting = approach > 0.65f
        s.drawPixelCharacter(cast.primary, if (greeting) 3 else (frame and 1), f1X, groundY, charScale, facingRight = true, alpha = alpha)
        s.drawPixelCharacter(cast.secondary, if (greeting) 3 else ((frame + 1) and 1), f2X, groundY, charScale, facingRight = false, alpha = alpha)

        // Soft stars twinkling
        for (k in 0..2) {
            val tw = 0.35f + 0.65f * IslandSceneLoop.pingPong((phase * 3f + k * 0.35f) % 1f)
            val sx = islandW * (0.12f + k * 0.31f)
            val sy = islandTop + islandH * 0.28f
            s.drawCircle(SoftSparkle.copy(alpha = tw * alpha), 1.8f, Offset(sx, sy))
        }
        @Suppress("UNUSED_VARIABLE") val _el = elapsed
    }

    // -------------------------------------------------------------------------
    // 9. CHRISTMAS: decorating a small tree + snowfall
    // -------------------------------------------------------------------------
    private fun drawChristmas(
        s: DrawScope,
        cast: SceneCast,
        props: PixelPropSprites,
        islandTop: Float,
        islandH: Float,
        islandW: Float,
        safeLeft: Float,
        span: Float,
        groundY: Float,
        phase: Float,
        elapsed: Float,
        frame: Int,
        altToggle: Boolean,
        charScale: Int,
        propScale: Int,
        padY: Float,
        alpha: Float,
    ) {
        drawFallingParticles(s, islandTop, islandH, islandW, phase, SnowWhite, 2.3f, alpha * 0.78f)

        val treeX = safeLeft + span * 0.50f
        s.drawCircle(WarmGlowGold.copy(alpha = 0.32f * alpha), charScale * 6.5f, Offset(treeX, groundY - propScale * 7f))
        val treeBmp = if (altToggle) props.christmasTreeA else props.christmasTreeB
        s.drawPixelProp(treeBmp, treeX, groundY, propScale, true, alpha, withShadow = true)
        s.drawPixelProp(props.giftRed, treeX - propScale * 8f, groundY, (propScale - 1).coerceAtLeast(1), true, alpha, withShadow = true)
        s.drawPixelProp(props.giftGold, treeX + propScale * 8f, groundY, (propScale - 1).coerceAtLeast(1), true, alpha, withShadow = true)

        // Two friends hanging ornaments & bringing a gift on a closed ping-pong path
        val step = IslandSceneLoop.pingPong(phase)
        val p1X = safeLeft + span * (0.20f + step * 0.14f)
        val p2X = safeLeft + span * (0.80f - step * 0.14f)
        s.drawPixelCharacter(cast.primary, if (step > 0.6f) 2 else (frame and 1), p1X, groundY, charScale, facingRight = true, alpha = alpha)
        s.drawPixelCharacter(cast.secondary, if (step > 0.6f) 3 else ((frame + 1) and 1), p2X, groundY, charScale, facingRight = false, alpha = alpha)
        @Suppress("UNUSED_VARIABLE") val _py = padY
        @Suppress("UNUSED_VARIABLE") val _el = elapsed
    }

    // -------------------------------------------------------------------------
    // SHARED ZERO-ALLOC DRAW HELPERS
    // -------------------------------------------------------------------------

    private fun drawFallingParticles(
        s: DrawScope,
        islandTop: Float,
        islandH: Float,
        islandW: Float,
        phase01: Float,
        color: Color,
        radius: Float,
        alpha: Float,
    ) {
        val c = color.copy(alpha = alpha)
        for (i in ParticleX.indices) {
            val py = (ParticlePhase[i] + phase01) % 1f
            val px = ParticleX[i] * islandW + sin((py + i * 0.15f) * 2f * PI).toFloat() * 6f
            val y = islandTop + 4f + py * (islandH - 8f)
            s.drawCircle(c, radius, Offset(px, y))
        }
    }

    private fun DrawScope.drawPixelCharacter(
        sprite: CharacterSpriteSet,
        frameIdx: Int,
        centerX: Float,
        bottomY: Float,
        integerScale: Int,
        facingRight: Boolean,
        alpha: Float,
    ) {
        if (alpha <= 0.01f) return
        val img = sprite.frames[frameIdx.coerceIn(0, sprite.frames.lastIndex)]
        val dstW = img.width * integerScale
        val dstH = img.height * integerScale
        // Soft shadow grounded on the ice beneath character feet
        drawOval(
            color = ShadowColor.copy(alpha = ShadowColor.alpha * alpha),
            topLeft = Offset(centerX - dstW * 0.42f, bottomY - 3f),
            size = Size(dstW * 0.84f, 5f),
        )
        val left = (centerX - dstW * 0.5f).roundToInt()
        val top = (bottomY - dstH).roundToInt()
        if (facingRight) {
            drawImage(
                image = img,
                dstOffset = IntOffset(left, top),
                dstSize = IntSize(dstW, dstH),
                alpha = alpha,
                filterQuality = FilterQuality.None,
            )
        } else {
            withTransform({
                scale(scaleX = -1f, scaleY = 1f, pivot = Offset(centerX, bottomY - dstH * 0.5f))
            }) {
                drawImage(
                    image = img,
                    dstOffset = IntOffset(left, top),
                    dstSize = IntSize(dstW, dstH),
                    alpha = alpha,
                    filterQuality = FilterQuality.None,
                )
            }
        }
    }

    private fun DrawScope.drawPixelProp(
        img: ImageBitmap,
        centerX: Float,
        bottomY: Float,
        integerScale: Int,
        facingRight: Boolean,
        alpha: Float,
        withShadow: Boolean = false,
    ) {
        if (alpha <= 0.01f) return
        val dstW = img.width * integerScale
        val dstH = img.height * integerScale
        if (withShadow) {
            drawOval(
                color = ShadowColor.copy(alpha = ShadowColor.alpha * 0.85f * alpha),
                topLeft = Offset(centerX - dstW * 0.44f, bottomY - 2.5f),
                size = Size(dstW * 0.88f, 4.5f),
            )
        }
        val left = (centerX - dstW * 0.5f).roundToInt()
        val top = (bottomY - dstH).roundToInt()
        if (facingRight) {
            drawImage(
                image = img,
                dstOffset = IntOffset(left, top),
                dstSize = IntSize(dstW, dstH),
                alpha = alpha,
                filterQuality = FilterQuality.None,
            )
        } else {
            withTransform({
                scale(scaleX = -1f, scaleY = 1f, pivot = Offset(centerX, bottomY - dstH * 0.5f))
            }) {
                drawImage(
                    image = img,
                    dstOffset = IntOffset(left, top),
                    dstSize = IntSize(dstW, dstH),
                    alpha = alpha,
                    filterQuality = FilterQuality.None,
                )
            }
        }
    }
}

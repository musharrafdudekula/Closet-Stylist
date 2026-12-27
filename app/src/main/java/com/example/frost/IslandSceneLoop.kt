package com.example.frost

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Pure-Kotlin timing, scaling, and closed-loop motion helpers shared by every island scene
 * (seasons, festivals, screensaver, and Preview). Fully unit-testable on JVM.
 */
object IslandSceneLoop {
    const val LOOP_DURATION_MIN_SEC = 12f
    const val LOOP_DURATION_MAX_SEC = 20f
    const val DEFAULT_LOOP_DURATION_SEC = 16f
    const val CROSSFADE_DURATION_SEC = 1.5f
    const val FADE_IN_OUT_SEC = 0.40f
    const val FROST_TINT_ALPHA = 0.35f
    const val SAFE_PADDING_DP = 8f
    const val TARGET_SPRITE_HEIGHT_DP = 23f
    const val SPRITE_FRAME_FPS = 9f
    const val CHARACTER_BITMAP_W = 14
    const val CHARACTER_BITMAP_H = 18

    /** Canonical playlist of distinct scenes shown back-to-back in screensaver mode. */
    val SCREENSAVER_ORDER: List<SeasonalSceneTheme> = listOf(
        SeasonalSceneTheme.WINTER,
        SeasonalSceneTheme.NEW_YEAR,
        SeasonalSceneTheme.PONGAL,
        SeasonalSceneTheme.DIWALI,
        SeasonalSceneTheme.SPRING,
        SeasonalSceneTheme.SUMMER,
        SeasonalSceneTheme.AUTUMN,
        SeasonalSceneTheme.EID,
        SeasonalSceneTheme.CHRISTMAS,
    )

    /** Returns normalized periodic phase in [0f, 1f) so t=0 and t=1 map identically. */
    fun loopPhase(elapsedSec: Float, durationSec: Float): Float {
        val d = durationSec.coerceIn(LOOP_DURATION_MIN_SEC, LOOP_DURATION_MAX_SEC)
        val raw = (elapsedSec % d) / d
        return if (raw < 0f) raw + 1f else raw
    }

    /** Smooth closed ping-pong wave in [0f, 1f] starting and ending at 0f. */
    fun pingPong(phase01: Float): Float =
        0.5f - 0.5f * cos(phase01 * 2f * PI).toFloat()

    /** Smooth figure-eight coordinates (x, y) in [-1f, 1f], strictly closed at phase 0 == 1. */
    fun figureEight(phase01: Float): Pair<Float, Float> {
        val angle = phase01 * 2f * PI
        val x = sin(angle).toFloat()
        val y = sin(angle * 2.0).toFloat() * 0.5f
        return x to y
    }

    /** Deterministic 9 fps discrete sprite frame index. */
    fun spriteFrame(elapsedSec: Float, frameCount: Int = 4): Int {
        if (frameCount <= 0) return 0
        val idx = floor(elapsedSec * SPRITE_FRAME_FPS).toInt()
        val mod = idx % frameCount
        return if (mod < 0) mod + frameCount else mod
    }

    /** Number of full seamless loops a scene plays before crossfading (2 or 3). */
    fun loopsBeforeSwitch(seed: Long): Int = if ((seed and 1L) == 0L) 2 else 3

    /** Loop duration clamped to 12..20s, deterministically varied per scene seed. */
    fun loopDurationForSeed(seed: Long): Float {
        val bucket = ((seed ushr 3) and 0x7FL).toFloat() / 127f
        return LOOP_DURATION_MIN_SEC + bucket * (LOOP_DURATION_MAX_SEC - LOOP_DURATION_MIN_SEC)
    }

    /**
     * Picks the next scene in the continuous screensaver cycle, prioritizing the currently active
     * seasonal/festival theme first and never repeating back-to-back.
     */
    fun nextScreensaverTheme(current: SeasonalSceneTheme): SeasonalSceneTheme {
        val idx = SCREENSAVER_ORDER.indexOf(current)
        return if (idx >= 0) {
            SCREENSAVER_ORDER[(idx + 1) % SCREENSAVER_ORDER.size]
        } else {
            SCREENSAVER_ORDER.first()
        }
    }

    /**
     * Computes whole-number integer pixel scale so pixel art stays razor-sharp (FilterQuality.None)
     * around 22–26dp tall while guaranteed to fit inside island height minus 2× safe padding.
     */
    fun computeIntegerScale(
        targetHeightPx: Float,
        islandHeightPx: Float,
        safePadYPx: Float,
        bitmapHeightPx: Int = CHARACTER_BITMAP_H,
    ): Int {
        val maxAvail = (islandHeightPx - 2f * safePadYPx).coerceAtLeast(bitmapHeightPx.toFloat())
        val maxScale = (maxAvail / bitmapHeightPx.toFloat()).toInt().coerceAtLeast(1)
        val ideal = (targetHeightPx / bitmapHeightPx.toFloat()).roundToInt().coerceAtLeast(1)
        return ideal.coerceIn(1, maxScale)
    }

    /** Clamps a sprite's center X strictly inside [safePadX + halfW, islandW - safePadX - halfW]. */
    fun clampCenterX(
        desiredCenterX: Float,
        islandW: Float,
        safePadXPx: Float,
        spriteWidthPx: Float,
    ): Float {
        val minX = safePadXPx + spriteWidthPx * 0.5f
        val maxX = islandW - safePadXPx - spriteWidthPx * 0.5f
        return if (maxX <= minX) islandW * 0.5f else desiredCenterX.coerceIn(minX, maxX)
    }

    /** Clamps a sprite's bottom Y strictly inside [islandTop + safePadY + spriteH, islandTop + islandH - safePadY]. */
    fun clampBottomY(
        desiredBottomY: Float,
        islandTop: Float,
        islandH: Float,
        safePadYPx: Float,
        spriteHeightPx: Float,
    ): Float {
        val minY = islandTop + safePadYPx + spriteHeightPx
        val maxY = islandTop + islandH - safePadYPx
        return if (maxY <= minY) islandTop + islandH * 0.5f + spriteHeightPx * 0.5f else desiredBottomY.coerceIn(minY, maxY)
    }

    /**
     * Smooth eased progress in [0f, 1f] for the 1.5s character/prop crossfade or 0.4s thaw fade.
     */
    fun smoothStep(progress01: Float): Float {
        val t = progress01.coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }
}

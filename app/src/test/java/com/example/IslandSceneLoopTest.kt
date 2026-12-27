package com.example

import com.example.frost.IslandSceneLoop
import com.example.frost.SeasonalSceneTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IslandSceneLoopTest {

    @Test
    fun loopTimingConstants_matchSpecification() {
        assertEquals(12f, IslandSceneLoop.LOOP_DURATION_MIN_SEC, 0.001f)
        assertEquals(20f, IslandSceneLoop.LOOP_DURATION_MAX_SEC, 0.001f)
        assertEquals(1.5f, IslandSceneLoop.CROSSFADE_DURATION_SEC, 0.001f)
        assertEquals(0.40f, IslandSceneLoop.FADE_IN_OUT_SEC, 0.001f)
        assertEquals(0.35f, IslandSceneLoop.FROST_TINT_ALPHA, 0.001f)
        assertEquals(8f, IslandSceneLoop.SAFE_PADDING_DP, 0.001f)
    }

    @Test
    fun closedLoopMath_matchesAtStartAndEnd_noJump() {
        val duration = 16f
        val p0 = IslandSceneLoop.loopPhase(0f, duration)
        val pEnd = IslandSceneLoop.loopPhase(duration, duration)
        assertEquals(p0, pEnd, 0.0001f)

        assertEquals(IslandSceneLoop.pingPong(0f), IslandSceneLoop.pingPong(1f), 0.0001f)
        val (x0, y0) = IslandSceneLoop.figureEight(0f)
        val (x1, y1) = IslandSceneLoop.figureEight(1f)
        assertEquals(x0, x1, 0.0001f)
        assertEquals(y0, y1, 0.0001f)
    }

    @Test
    fun spriteScaleAndPadding_keepCharactersInsideSafeBounds() {
        // 3.0x density: island = 180px, pad = 24px, target sprite = 69px
        val scale = IslandSceneLoop.computeIntegerScale(
            targetHeightPx = 69f,
            islandHeightPx = 180f,
            safePadYPx = 24f,
            bitmapHeightPx = IslandSceneLoop.CHARACTER_BITMAP_H,
        )
        assertTrue("Expected integer scale >= 3, got $scale", scale >= 3)
        assertTrue(
            "Scaled sprite must fit within island minus 2*8dp padding",
            scale * IslandSceneLoop.CHARACTER_BITMAP_H <= 180f - 48f,
        )

        val spriteW = IslandSceneLoop.CHARACTER_BITMAP_W * scale.toFloat()
        val clampedLeft = IslandSceneLoop.clampCenterX(-100f, 1000f, 24f, spriteW)
        val clampedRight = IslandSceneLoop.clampCenterX(2000f, 1000f, 24f, spriteW)
        assertTrue(clampedLeft - spriteW * 0.5f >= 23.9f)
        assertTrue(clampedRight + spriteW * 0.5f <= 976.1f)
    }

    @Test
    fun screensaverOrder_cyclesWithoutRepeatingBackToBack() {
        val all = IslandSceneLoop.SCREENSAVER_ORDER
        assertEquals(9, all.size)
        var current: SeasonalSceneTheme = all.first()
        val visited = mutableSetOf<SeasonalSceneTheme>()
        repeat(all.size) {
            visited.add(current)
            val next = IslandSceneLoop.nextScreensaverTheme(current)
            assertNotEquals(current, next)
            current = next
        }
        assertEquals(all.toSet(), visited)
        assertEquals(all.first(), current)
    }

    @Test
    fun loopsAndDurations_stayWithinRequiredRanges() {
        for (seed in 0L..100L) {
            val dur = IslandSceneLoop.loopDurationForSeed(seed * 7919L)
            assertTrue("Duration out of 12..20s: $dur", dur in 12f..20f)
            val loops = IslandSceneLoop.loopsBeforeSwitch(seed)
            assertTrue("Loops before switch must be 2 or 3, got $loops", loops in 2..3)
        }
    }
}

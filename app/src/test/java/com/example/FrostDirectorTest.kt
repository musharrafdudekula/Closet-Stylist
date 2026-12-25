package com.example

import com.example.frost.FrostCorner
import com.example.frost.FrostDirection
import com.example.frost.FrostDirector
import com.example.frost.FrostEdge
import com.example.frost.FrostExit
import com.example.frost.FrostPathKind
import com.example.frost.HatStyle
import com.example.frost.HolidaySceneType
import com.example.frost.SeasonalFrostConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class FrostDirectorTest {

    @Test
    fun fiftyPlans_neverRepeatBackToBack_andCoverAllRandomizedOptions() {
        val seedRng = Random(12345L)
        val director = FrostDirector(seedProvider = { seedRng.nextLong() })

        val plans = List(50) { director.nextPlan() }
        val counts = mutableMapOf<HolidaySceneType, Int>()

        for (i in plans.indices) {
            val plan = plans[i]
            if (i > 0) {
                assertNotEquals(
                    "Plan $i repeated scene ${plan.sceneType} back-to-back",
                    plans[i - 1].sceneType,
                    plan.sceneType,
                )
            }
            val newCount = (counts[plan.sceneType] ?: 0) + 1
            counts[plan.sceneType] = newCount

            // Verify every scene appears at least once before any type hits count 3
            if (newCount >= 3) {
                val unseen = HolidaySceneType.entries.filter { (counts[it] ?: 0) == 0 }
                assertTrue(
                    "Scene ${plan.sceneType} hit count $newCount while unseen scenes remain: $unseen",
                    unseen.isEmpty(),
                )
            }

            assertTrue("Scene duration out of 8..14s: ${plan.sceneDurationSec}", plan.sceneDurationSec in 8f..14f)
            assertTrue("Cracks should be generated", plan.cracks.isNotEmpty())
            assertTrue("Must have at least 1 character", plan.characters.isNotEmpty())
        }

        // Verify broad randomized coverage across all 50 plans
        assertEquals("All scene types should appear", HolidaySceneType.entries.toSet(), plans.map { it.sceneType }.toSet())
        assertEquals("Both directions should appear", FrostDirection.entries.toSet(), plans.map { it.direction }.toSet())
        assertEquals("All freeze corners should appear", FrostCorner.entries.toSet(), plans.map { it.freezeCorner }.toSet())

        val allChars = plans.flatMap { it.characters }
        assertEquals("All entry edges should appear", FrostEdge.entries.toSet(), allChars.map { it.entry }.toSet())
        assertEquals("All exit modes should appear", FrostExit.entries.toSet(), allChars.map { it.exit }.toSet())
        assertEquals("All path kinds should appear", FrostPathKind.entries.toSet(), allChars.map { it.pathKind }.toSet())
        assertEquals("All hat styles should appear", HatStyle.entries.toSet(), allChars.map { it.hatStyle }.toSet())

        // Character count variance & laneY variance
        val distinctCounts = plans.map { it.characters.size }.toSet()
        assertTrue("Expected varied character counts across 50 plans, got $distinctCounts", distinctCounts.size >= 4)

        val minLane = allChars.minOf { it.laneY }
        val maxLane = allChars.maxOf { it.laneY }
        assertTrue("Expected lanes spread inside island safe area, got $minLane..$maxLane", maxLane - minLane > 0.25f)

        val distinctOutfits = allChars.map { it.outfitColorArgb }.toSet()
        assertEquals(
            "All festive outfit colors should appear",
            SeasonalFrostConfig.WINTER_HOLIDAY.festivePaletteArgb.toSet(),
            distinctOutfits,
        )
    }

    @Test
    fun winterSeasonConfig_matchesDec15ThroughJan6Inclusive() {
        val season = SeasonalFrostConfig.WINTER_HOLIDAY
        assertFalse(season.isDateInSeason(12, 14))
        assertTrue(season.isDateInSeason(12, 15))
        assertTrue(season.isDateInSeason(12, 24))
        assertTrue(season.isDateInSeason(12, 31))
        assertTrue(season.isDateInSeason(1, 1))
        assertTrue(season.isDateInSeason(1, 6))
        assertFalse(season.isDateInSeason(1, 7))
        assertFalse(season.isDateInSeason(7, 4))
    }

    @Test
    fun describePlan_containsKeyDiagnostics() {
        val director = FrostDirector()
        val plan = director.nextPlan(explicitSeed = 999L)
        val desc = FrostDirector.describePlan(plan)
        assertTrue(desc.startsWith("FrostDirector: scene="))
        assertTrue(desc.contains("dir="))
        assertTrue(desc.contains("entry="))
        assertTrue(desc.contains("count=${plan.characters.size}"))
    }

    @Test
    fun inactivityTimeout_isThreeMinutesAndResetsOnInteraction() {
        assertEquals(180_000L, SeasonalFrostConfig.INACTIVITY_TIMEOUT_MS)

        var nowMs = 1_000L
        val controller = com.example.frost.IslandFrostController(clockMs = { nowMs })
        assertEquals(0L, controller.elapsedSinceLastInteractionMs())

        nowMs += 120_000L
        assertEquals(120_000L, controller.elapsedSinceLastInteractionMs())

        // User interacts after 2 minutes -> timer resets to 0
        controller.recordUserInteraction()
        assertEquals(0L, controller.elapsedSinceLastInteractionMs())

        // Another 3 minutes pass with no interaction
        nowMs += 180_000L
        assertTrue(controller.elapsedSinceLastInteractionMs() >= SeasonalFrostConfig.INACTIVITY_TIMEOUT_MS)
    }
}

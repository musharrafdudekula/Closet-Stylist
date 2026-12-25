package com.example

import com.example.notifications.NotificationSettingsStore
import com.example.notifications.NudgeFrequency
import com.example.notifications.NudgePhraseBank
import com.example.notifications.NudgeSignalType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import kotlin.random.Random

class NotificationsLogicTest {

    @Test
    fun phraseBank_hasAtLeast60TemplatesCoveringAllSignals() {
        assertTrue(
            "Expected at least 60 templates, found ${NudgePhraseBank.templates.size}",
            NudgePhraseBank.templates.size >= 60,
        )
        val uniqueIds = NudgePhraseBank.templates.map { it.id }.toSet()
        assertEquals("Template IDs must be unique", NudgePhraseBank.templates.size, uniqueIds.size)

        for (type in NudgeSignalType.entries) {
            val count = NudgePhraseBank.templates.count { it.type == type }
            assertTrue("Expected templates for $type", count >= 10)
        }
    }

    @Test
    fun fillTemplate_andEnforceLimits_respectMaxLengths() {
        val filled = NudgePhraseBank.fillTemplate(
            "{item} has been chilling for {days} days in {city}.",
            mapOf("item" to "White linen shirt", "days" to "28", "city" to "Mumbai"),
        )
        assertEquals("White linen shirt has been chilling for 28 days in Mumbai.", filled)

        val longTitle = "This notification title is definitely much longer than forty characters total"
        val longBody = "This notification body keeps rambling on and on far beyond one hundred and ten characters " +
            "so that our length enforcement helper trims it gracefully."
        val (safeTitle, safeBody) = NudgePhraseBank.enforceLimits(longTitle, longBody)
        assertTrue(safeTitle.length <= NudgePhraseBank.MAX_TITLE_LENGTH)
        assertTrue(safeBody.length <= NudgePhraseBank.MAX_BODY_LENGTH)
        assertTrue(safeTitle.endsWith("…"))
        assertTrue(safeBody.endsWith("…"))
    }

    @Test
    fun buildCopy_neverExceedsLimitsWithLongVariables() {
        val vars = mapOf(
            "item" to "Super oversized embroidered ivory cotton kurta set",
            "days" to "124",
            "look" to "Festive monochrome wedding weekend outfit board",
            "city" to "Thiruvananthapuram",
            "temp" to "39",
            "rain" to "85",
            "day" to "Wednesday",
            "count" to "148",
            "looks" to "32",
            "topCategory" to "accessories",
            "topCount" to "44",
        )
        for (type in NudgeSignalType.entries) {
            val copy = NudgePhraseBank.buildCopy(type, vars, recentIds = emptyList(), random = Random(42))
            assertTrue("Title too long for ${copy.templateId}: ${copy.title.length}", copy.title.length <= 40)
            assertTrue("Body too long for ${copy.templateId}: ${copy.body.length}", copy.body.length <= 110)
        }
    }

    @Test
    fun pickTemplate_doesNotRepeatLast20Templates() {
        val rng = Random(7)
        val recent = mutableListOf<String>()
        val signals = NudgeSignalType.entries
        for (step in 0 until 40) {
            val type = signals[step % signals.size]
            val picked = NudgePhraseBank.pickTemplate(type, recent, rng)
            assertFalse(
                "Step $step repeated recent template ${picked.id}",
                picked.id in recent.takeLast(NotificationSettingsStore.MAX_RECENT_TEMPLATES),
            )
            recent.add(picked.id)
        }
    }

    @Test
    fun isQuietHours_enforces10pmTo8amWindow() {
        assertTrue(NudgePhraseBank.isQuietHours(22))
        assertTrue(NudgePhraseBank.isQuietHours(23))
        assertTrue(NudgePhraseBank.isQuietHours(0))
        assertTrue(NudgePhraseBank.isQuietHours(3))
        assertTrue(NudgePhraseBank.isQuietHours(7))

        assertFalse(NudgePhraseBank.isQuietHours(8))
        assertFalse(NudgePhraseBank.isQuietHours(12))
        assertFalse(NudgePhraseBank.isQuietHours(21))
    }

    @Test
    fun shouldRunOnDay_respectsDailyAndMonWedFri() {
        val allDays = listOf(
            Calendar.SUNDAY,
            Calendar.MONDAY,
            Calendar.TUESDAY,
            Calendar.WEDNESDAY,
            Calendar.THURSDAY,
            Calendar.FRIDAY,
            Calendar.SATURDAY,
        )
        for (day in allDays) {
            assertTrue(NudgePhraseBank.shouldRunOnDay(NudgeFrequency.DAILY, day))
        }

        assertTrue(NudgePhraseBank.shouldRunOnDay(NudgeFrequency.THREE_PER_WEEK, Calendar.MONDAY))
        assertTrue(NudgePhraseBank.shouldRunOnDay(NudgeFrequency.THREE_PER_WEEK, Calendar.WEDNESDAY))
        assertTrue(NudgePhraseBank.shouldRunOnDay(NudgeFrequency.THREE_PER_WEEK, Calendar.FRIDAY))

        assertFalse(NudgePhraseBank.shouldRunOnDay(NudgeFrequency.THREE_PER_WEEK, Calendar.TUESDAY))
        assertFalse(NudgePhraseBank.shouldRunOnDay(NudgeFrequency.THREE_PER_WEEK, Calendar.THURSDAY))
        assertFalse(NudgePhraseBank.shouldRunOnDay(NudgeFrequency.THREE_PER_WEEK, Calendar.SATURDAY))
        assertFalse(NudgePhraseBank.shouldRunOnDay(NudgeFrequency.THREE_PER_WEEK, Calendar.SUNDAY))
    }
}

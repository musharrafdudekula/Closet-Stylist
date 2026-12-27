package com.example

import com.example.notifications.ActivityBucket
import com.example.notifications.NotificationSettings
import com.example.notifications.NotificationSettingsStore
import com.example.notifications.NudgeFrequency
import com.example.notifications.NudgePhraseBank
import com.example.notifications.NudgeSignalType
import com.example.notifications.SmartNudgePlanner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone
import java.util.concurrent.TimeUnit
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
    fun isQuietHours_enforces10pmTo7amWindow() {
        assertTrue(NudgePhraseBank.isQuietHours(22))
        assertTrue(NudgePhraseBank.isQuietHours(23))
        assertTrue(NudgePhraseBank.isQuietHours(0))
        assertTrue(NudgePhraseBank.isQuietHours(3))
        assertTrue(NudgePhraseBank.isQuietHours(6))

        assertFalse(NudgePhraseBank.isQuietHours(7))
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

    @Test
    fun nudgesEnabled_defaultsOnAndRespectsExplicitOff() {
        assertTrue(NotificationSettings().nudgesEnabled)
        assertTrue(NotificationSettingsStore.resolveNudgesEnabled(null))
        assertTrue(NotificationSettingsStore.resolveNudgesEnabled(true))
        assertFalse(NotificationSettingsStore.resolveNudgesEnabled(false))
    }

    @Test
    fun postSignUpPrompt_showsOnceOnlyWhenNeededOnAndroid13Plus() {
        val fresh = NotificationSettings()

        assertTrue(
            NotificationSettingsStore.shouldShowPostSignUpNotificationPrompt(
                isAndroid13Plus = true,
                hasPermission = false,
                settings = fresh,
            ),
        )
        assertFalse(
            NotificationSettingsStore.shouldShowPostSignUpNotificationPrompt(
                isAndroid13Plus = false,
                hasPermission = false,
                settings = fresh,
            ),
        )
        assertFalse(
            NotificationSettingsStore.shouldShowPostSignUpNotificationPrompt(
                isAndroid13Plus = true,
                hasPermission = true,
                settings = fresh,
            ),
        )
        assertFalse(
            NotificationSettingsStore.shouldShowPostSignUpNotificationPrompt(
                isAndroid13Plus = true,
                hasPermission = false,
                settings = fresh.copy(nudgesEnabled = false),
            ),
        )
        assertFalse(
            NotificationSettingsStore.shouldShowPostSignUpNotificationPrompt(
                isAndroid13Plus = true,
                hasPermission = false,
                settings = fresh.copy(askedPostSignUpPrompt = true),
            ),
        )
        assertFalse(
            NotificationSettingsStore.shouldShowPostSignUpNotificationPrompt(
                isAndroid13Plus = true,
                hasPermission = false,
                settings = fresh.copy(askedFirstItemPrompt = true),
            ),
        )
    }

    @Test
    fun smartPlanner_usesDefaultUntil7ActiveDaysAndPrunesBeyond30Days() {
        val tz = TimeZone.getTimeZone("UTC")
        val now = Calendar.getInstance(tz).apply {
            set(2026, Calendar.DECEMBER, 26, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val sixDays = (1..6).map { daysAgo ->
            val ts = now - TimeUnit.DAYS.toMillis(daysAgo.toLong())
            val dow = Calendar.getInstance(tz).apply { timeInMillis = ts }.get(Calendar.DAY_OF_WEEK)
            ActivityBucket(timestampMs = ts, dayOfWeek = dow, hour = 10, count = 2)
        }
        val oldEntry = ActivityBucket(
            timestampMs = now - TimeUnit.DAYS.toMillis(35),
            dayOfWeek = Calendar.MONDAY,
            hour = 11,
            count = 5,
        )

        val pruned = SmartNudgePlanner.pruneOldBuckets(sixDays + oldEntry, now)
        assertEquals(6, pruned.size)

        val schedule = SmartNudgePlanner.computeSmartSchedule(sixDays + oldEntry, now, timeZone = tz)
        assertFalse(schedule.isPersonalized)
        assertEquals(6, schedule.activeDaysCount)
        assertEquals(8, schedule.hour)
        assertEquals(30, schedule.minute)
    }

    @Test
    fun smartPlanner_schedules15MinBeforeFirstActiveHourAndIgnoresRareOutliers() {
        val tz = TimeZone.getTimeZone("UTC")
        val now = Calendar.getInstance(tz).apply {
            set(2026, Calendar.DECEMBER, 26, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val buckets = mutableListOf<ActivityBucket>()
        // 10 recent days active around 9 AM (count 4) and 7 PM (count 3)
        for (daysAgo in 0..9) {
            val cal = Calendar.getInstance(tz).apply {
                timeInMillis = now - TimeUnit.DAYS.toMillis(daysAgo.toLong())
            }
            val dow = cal.get(Calendar.DAY_OF_WEEK)
            cal.set(Calendar.HOUR_OF_DAY, 9)
            buckets.add(ActivityBucket(cal.timeInMillis, dow, 9, count = 4))
            cal.set(Calendar.HOUR_OF_DAY, 19)
            buckets.add(ActivityBucket(cal.timeInMillis, dow, 19, count = 3))
        }
        // Single rare 2 AM outlier should be ignored
        val outlierCal = Calendar.getInstance(tz).apply {
            timeInMillis = now - TimeUnit.DAYS.toMillis(2)
            set(Calendar.HOUR_OF_DAY, 2)
        }
        buckets.add(ActivityBucket(outlierCal.timeInMillis, outlierCal.get(Calendar.DAY_OF_WEEK), 2, count = 1))

        val schedule = SmartNudgePlanner.computeSmartSchedule(
            buckets = buckets,
            nowMillis = now,
            targetDayOfWeek = Calendar.MONDAY,
            timeZone = tz,
        )
        assertTrue(schedule.isPersonalized)
        assertEquals(8, schedule.hour)
        assertEquals(45, schedule.minute)
    }

    @Test
    fun smartPlanner_weightsRecentDaysHigherThanOlderDays() {
        val tz = TimeZone.getTimeZone("UTC")
        val now = Calendar.getInstance(tz).apply {
            set(2026, Calendar.DECEMBER, 26, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val buckets = mutableListOf<ActivityBucket>()
        // Older habit (20-26 days ago): active at 7 AM (weight decays heavily)
        for (daysAgo in 20..26) {
            val ts = now - TimeUnit.DAYS.toMillis(daysAgo.toLong())
            buckets.add(ActivityBucket(ts, Calendar.TUESDAY, 7, count = 2))
        }
        // Recent habit (0-6 days ago): active at 11 AM (much higher weight)
        for (daysAgo in 0..6) {
            val ts = now - TimeUnit.DAYS.toMillis(daysAgo.toLong())
            buckets.add(ActivityBucket(ts, Calendar.TUESDAY, 11, count = 4))
        }

        val schedule = SmartNudgePlanner.computeSmartSchedule(
            buckets = buckets,
            nowMillis = now,
            targetDayOfWeek = Calendar.TUESDAY,
            timeZone = tz,
        )
        assertTrue(schedule.isPersonalized)
        assertEquals(10, schedule.hour)
        assertEquals(45, schedule.minute)
    }

    @Test
    fun smartPlanner_clampsQuietHoursAndPicksTopThreeWeekdays() {
        // 5:45 AM -> nearest allowed is 7:00 AM (420)
        assertEquals(7 * 60, SmartNudgePlanner.clampToAllowedMinutes(5 * 60 + 45))
        // 10:45 PM -> nearest allowed is 9:59 PM (1319)
        assertEquals(21 * 60 + 59, SmartNudgePlanner.clampToAllowedMinutes(22 * 60 + 45))
        // 12:15 AM -> closer to 9:59 PM than 7:00 AM
        assertEquals(21 * 60 + 59, SmartNudgePlanner.clampToAllowedMinutes(15))
        // 9:30 AM -> untouched
        assertEquals(9 * 60 + 30, SmartNudgePlanner.clampToAllowedMinutes(9 * 60 + 30))

        val tz = TimeZone.getTimeZone("UTC")
        val now = Calendar.getInstance(tz).apply {
            set(2026, Calendar.DECEMBER, 26, 6, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val buckets = (0..7).map { daysAgo ->
            val ts = now - TimeUnit.DAYS.toMillis(daysAgo.toLong())
            val dow = when (daysAgo % 4) {
                0 -> Calendar.TUESDAY
                1 -> Calendar.THURSDAY
                2 -> Calendar.SATURDAY
                else -> Calendar.SUNDAY
            }
            val count = if (dow == Calendar.SUNDAY) 1 else 5
            ActivityBucket(ts, dow, hour = 6, count = count)
        }
        val schedule = SmartNudgePlanner.computeSmartSchedule(buckets, now, targetDayOfWeek = Calendar.TUESDAY, timeZone = tz)
        assertEquals(7, schedule.hour)
        assertEquals(0, schedule.minute)
        assertEquals(setOf(Calendar.TUESDAY, Calendar.THURSDAY, Calendar.SATURDAY), schedule.activeWeekdays)

        // Ensure ±10 min variation never lands in quiet hours
        val rng = Random(123)
        repeat(50) {
            val nextMs = SmartNudgePlanner.computeNextScheduledMillis(
                buckets = buckets,
                frequency = NudgeFrequency.THREE_PER_WEEK,
                nowMillis = now,
                timeZone = tz,
                random = rng,
            )
            val nextCal = Calendar.getInstance(tz).apply { timeInMillis = nextMs }
            assertFalse("Scheduled inside quiet hours: ${nextCal.time}", SmartNudgePlanner.isQuietHours(nextCal.get(Calendar.HOUR_OF_DAY)))
            assertTrue("Scheduled on non-top weekday: ${nextCal.get(Calendar.DAY_OF_WEEK)}", nextCal.get(Calendar.DAY_OF_WEEK) in schedule.activeWeekdays)
        }
    }
}

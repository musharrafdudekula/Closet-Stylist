package com.example

import com.example.data.AiUsageHelper
import com.example.data.PerMinuteRateLimiter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

class AiUsageHelperTest {

    @Test
    fun currentPacificDayKey_respectsPacificTimezoneBoundary() {
        // 2026-12-22 07:30:00 UTC is 2026-12-21 23:30:00 PST (UTC-8)
        val utcBeforeMidnight = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(2026, Calendar.DECEMBER, 22, 7, 30, 0)
        }.timeInMillis
        assertEquals("2026-12-21", AiUsageHelper.currentPacificDayKey(utcBeforeMidnight))

        // 2026-12-22 08:00:00 UTC is 2026-12-22 00:00:00 PST (UTC-8)
        val utcAtMidnight = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(2026, Calendar.DECEMBER, 22, 8, 0, 0)
        }.timeInMillis
        assertEquals("2026-12-22", AiUsageHelper.currentPacificDayKey(utcAtMidnight))
    }

    @Test
    fun cutoffDayKey_keepsLastSevenDaysInclusive() {
        val now = Calendar.getInstance(TimeZone.getTimeZone("America/Los_Angeles")).apply {
            clear()
            set(2026, Calendar.DECEMBER, 21, 14, 0, 0)
        }.timeInMillis
        // 7 days inclusive: Dec 15, 16, 17, 18, 19, 20, 21 -> cutoff is Dec 15
        assertEquals("2026-12-15", AiUsageHelper.cutoffDayKey(daysToKeep = 7, nowMillis = now))
    }

    @Test
    fun nextPacificMidnightMillis_andLocalFormatting() {
        val now = Calendar.getInstance(TimeZone.getTimeZone("America/Los_Angeles")).apply {
            clear()
            set(2026, Calendar.DECEMBER, 21, 15, 0, 0)
        }.timeInMillis
        val nextMidnight = AiUsageHelper.nextPacificMidnightMillis(now)
        assertEquals("2026-12-22", AiUsageHelper.currentPacificDayKey(nextMidnight))

        val diffHours = (nextMidnight - now) / (1000.0 * 60.0 * 60.0)
        assertEquals(9.0, diffHours, 0.001)

        val formattedIst = AiUsageHelper.formatLocalResetTime(
            nowMillis = now,
            localTimeZone = TimeZone.getTimeZone("Asia/Kolkata"),
            locale = Locale.US,
        )
        // Midnight PST (UTC-8) = 08:00 UTC = 1:30 PM IST (UTC+5:30)
        assertTrue("Expected 1:30 PM in IST, got $formattedIst", formattedIst.contains("1:30"))
    }

    @Test
    fun perMinuteRateLimiter_allowsUpToTenThenBlocksUntilWindowPasses() {
        var fakeNow = 1_000_000L
        val limiter = PerMinuteRateLimiter(
            maxRequestsPerMinute = 10,
            windowMillis = 60_000L,
            clock = { fakeNow },
        )

        repeat(10) {
            assertTrue("Request #$it should be allowed", limiter.tryAcquire())
            fakeNow += 1_000L
        }
        assertFalse("11th request within 60s should be blocked", limiter.tryAcquire())
        assertTrue(limiter.millisUntilNextSlot() > 0L)

        // Advance past the first timestamp's 60s window
        fakeNow = 1_060_001L
        assertTrue("Slot should free up after 60s", limiter.tryAcquire())
    }

    @Test
    fun quotaErrorClassification_distinguishesDailyVsPerMinute() {
        val dailyErr = RuntimeException("429 RESOURCE_EXHAUSTED: GenerateRequestsPerDayPerProjectPerModel-FreeTier exceeded")
        assertTrue(AiUsageHelper.isQuotaOrRateLimitError(dailyErr))
        assertTrue(AiUsageHelper.isDailyQuotaError(dailyErr))
        assertFalse(AiUsageHelper.isPerMinuteQuotaError(dailyErr))

        val rpmErr = RuntimeException("429 Too Many Requests: Rate limit exceeded per minute (RPM)")
        assertTrue(AiUsageHelper.isQuotaOrRateLimitError(rpmErr))
        assertFalse(AiUsageHelper.isDailyQuotaError(rpmErr))
        assertTrue(AiUsageHelper.isPerMinuteQuotaError(rpmErr))

        val otherErr = RuntimeException("Network timeout")
        assertFalse(AiUsageHelper.isQuotaOrRateLimitError(otherErr))
        assertFalse(AiUsageHelper.isDailyQuotaError(otherErr))
        assertFalse(AiUsageHelper.isPerMinuteQuotaError(otherErr))
    }
}

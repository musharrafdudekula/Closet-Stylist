package com.example.notifications

import java.util.Calendar
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import kotlin.math.exp
import kotlin.math.ln
import kotlin.random.Random

/**
 * One aggregated device-only app-open bucket for a specific local calendar hour.
 * Stored exclusively in DataStore on the device and never uploaded to Firestore.
 */
data class ActivityBucket(
    val timestampMs: Long,
    val dayOfWeek: Int,
    val hour: Int,
    val count: Int = 1,
) {
    fun encode(): String = "$timestampMs:$dayOfWeek:$hour:$count"

    companion object {
        fun decode(raw: String): ActivityBucket? {
            val parts = raw.trim().split(":")
            if (parts.size < 3) return null
            val ts = parts[0].toLongOrNull() ?: return null
            val dow = parts[1].toIntOrNull()?.takeIf { it in Calendar.SUNDAY..Calendar.SATURDAY } ?: return null
            val hour = parts[2].toIntOrNull()?.takeIf { it in 0..23 } ?: return null
            val count = parts.getOrNull(3)?.toIntOrNull()?.coerceAtLeast(1) ?: 1
            return ActivityBucket(timestampMs = ts, dayOfWeek = dow, hour = hour, count = count)
        }
    }
}

data class SmartSchedule(
    val hour: Int = SmartNudgePlanner.DEFAULT_HOUR,
    val minute: Int = SmartNudgePlanner.DEFAULT_MINUTE,
    val activeWeekdays: Set<Int> = SmartNudgePlanner.DEFAULT_ACTIVE_WEEKDAYS,
    val isPersonalized: Boolean = false,
    val activeDaysCount: Int = 0,
)

object SmartNudgePlanner {
    const val DEFAULT_HOUR = 8
    const val DEFAULT_MINUTE = 30
    const val MIN_DAYS_FOR_PERSONALIZATION = 7
    const val RETENTION_DAYS = 30L
    const val LEAD_MINUTES_BEFORE_ACTIVE = 15
    const val JITTER_MINUTES = 10

    // Quiet hours: 10:00 PM (22:00) through 6:59 AM (06:59). Allowed window: 07:00–21:59.
    const val QUIET_START_HOUR = 22
    const val QUIET_END_HOUR = 7
    private const val ALLOWED_START_MINUTES = QUIET_END_HOUR * 60 // 420 (7:00 AM)
    private const val ALLOWED_END_MINUTES = QUIET_START_HOUR * 60 - 1 // 1319 (9:59 PM)
    private const val MINUTES_PER_DAY = 24 * 60
    private const val RECENCY_HALF_LIFE_DAYS = 14.0
    private const val ACTIVE_WINDOW_RATIO = 0.35

    private val DAY_MS = TimeUnit.DAYS.toMillis(1)
    private val RETENTION_MS = TimeUnit.DAYS.toMillis(RETENTION_DAYS)

    val DEFAULT_ACTIVE_WEEKDAYS: Set<Int> = setOf(
        Calendar.MONDAY,
        Calendar.WEDNESDAY,
        Calendar.FRIDAY,
    )

    private val DEFAULT_DAY_TIE_BREAK_ORDER: List<Int> = listOf(
        Calendar.MONDAY,
        Calendar.WEDNESDAY,
        Calendar.FRIDAY,
        Calendar.TUESDAY,
        Calendar.THURSDAY,
        Calendar.SATURDAY,
        Calendar.SUNDAY,
    )

    fun isQuietHours(hourOfDay: Int): Boolean {
        val h = hourOfDay.coerceIn(0, 23)
        return h >= QUIET_START_HOUR || h < QUIET_END_HOUR
    }

    fun pruneOldBuckets(
        buckets: List<ActivityBucket>,
        nowMillis: Long,
    ): List<ActivityBucket> {
        val cutoff = nowMillis - RETENTION_MS
        return buckets.filter { it.timestampMs in cutoff..nowMillis + DAY_MS }
    }

    fun recordForegroundOpen(
        existing: List<ActivityBucket>,
        nowMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): List<ActivityBucket> {
        val pruned = pruneOldBuckets(existing, nowMillis).toMutableList()
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = nowMillis }
        val dayKey = localDayKey(cal)
        val dow = cal.get(Calendar.DAY_OF_WEEK)
        val hour = cal.get(Calendar.HOUR_OF_DAY)

        val matchIndex = pruned.indexOfFirst { bucket ->
            val bCal = Calendar.getInstance(timeZone).apply { timeInMillis = bucket.timestampMs }
            localDayKey(bCal) == dayKey && bucket.hour == hour
        }
        if (matchIndex >= 0) {
            val prev = pruned[matchIndex]
            pruned[matchIndex] = prev.copy(
                timestampMs = nowMillis,
                dayOfWeek = dow,
                count = prev.count + 1,
            )
        } else {
            pruned.add(ActivityBucket(timestampMs = nowMillis, dayOfWeek = dow, hour = hour, count = 1))
        }
        return pruned
    }

    fun decodeBuckets(raw: String): List<ActivityBucket> {
        if (raw.isBlank()) return emptyList()
        return raw.split(",").mapNotNull { ActivityBucket.decode(it) }
    }

    fun encodeBuckets(buckets: List<ActivityBucket>): String =
        buckets.joinToString(",") { it.encode() }

    fun decodeWeekdays(raw: String): Set<Int> {
        if (raw.isBlank()) return DEFAULT_ACTIVE_WEEKDAYS
        val parsed = raw.split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it in Calendar.SUNDAY..Calendar.SATURDAY }
            .toSet()
        return if (parsed.size == 3) parsed else DEFAULT_ACTIVE_WEEKDAYS
    }

    fun encodeWeekdays(days: Set<Int>): String =
        days.sorted().joinToString(",")

    /**
     * Moves any minute-of-day that lands in quiet hours (10:00 PM–6:59 AM)
     * to the nearest allowed minute inside 07:00–21:59.
     */
    fun clampToAllowedMinutes(totalMinutesOfDay: Int): Int {
        val wrapped = ((totalMinutesOfDay % MINUTES_PER_DAY) + MINUTES_PER_DAY) % MINUTES_PER_DAY
        if (wrapped in ALLOWED_START_MINUTES..ALLOWED_END_MINUTES) return wrapped

        val distToEnd = if (wrapped > ALLOWED_END_MINUTES) {
            wrapped - ALLOWED_END_MINUTES
        } else {
            wrapped + (MINUTES_PER_DAY - ALLOWED_END_MINUTES)
        }
        val distToStart = if (wrapped < ALLOWED_START_MINUTES) {
            ALLOWED_START_MINUTES - wrapped
        } else {
            (MINUTES_PER_DAY - wrapped) + ALLOWED_START_MINUTES
        }
        return if (distToStart <= distToEnd) ALLOWED_START_MINUTES else ALLOWED_END_MINUTES
    }

    fun computeSmartSchedule(
        buckets: List<ActivityBucket>,
        nowMillis: Long,
        targetDayOfWeek: Int? = null,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): SmartSchedule {
        val pruned = pruneOldBuckets(buckets, nowMillis)
        val cal = Calendar.getInstance(timeZone)
        val distinctDays = pruned.map { bucket ->
            cal.timeInMillis = bucket.timestampMs
            localDayKey(cal)
        }.toSet().size

        if (distinctDays < MIN_DAYS_FOR_PERSONALIZATION) {
            return SmartSchedule(
                hour = DEFAULT_HOUR,
                minute = DEFAULT_MINUTE,
                activeWeekdays = DEFAULT_ACTIVE_WEEKDAYS,
                isPersonalized = false,
                activeDaysCount = distinctDays,
            )
        }

        val weekdayHourWeights = Array(8) { DoubleArray(24) }
        val globalHourWeights = DoubleArray(24)
        val weekdayTotals = DoubleArray(8)
        val decayLambda = ln(2.0) / RECENCY_HALF_LIFE_DAYS

        for (bucket in pruned) {
            val ageDays = ((nowMillis - bucket.timestampMs).coerceAtLeast(0L)).toDouble() / DAY_MS.toDouble()
            val weight = bucket.count * exp(-decayLambda * ageDays)
            val dow = bucket.dayOfWeek.coerceIn(Calendar.SUNDAY, Calendar.SATURDAY)
            val hour = bucket.hour.coerceIn(0, 23)
            weekdayHourWeights[dow][hour] += weight
            globalHourWeights[hour] += weight
            weekdayTotals[dow] += weight
        }

        val topWeekdays = (Calendar.SUNDAY..Calendar.SATURDAY)
            .sortedWith(
                compareByDescending<Int> { weekdayTotals[it] }
                    .thenBy { DEFAULT_DAY_TIE_BREAK_ORDER.indexOf(it) },
            )
            .take(3)
            .toSet()

        val resolvedDay = targetDayOfWeek ?: Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMillis
        }.get(Calendar.DAY_OF_WEEK)

        val dayWeights = weekdayHourWeights[resolvedDay]
        val useWeights = if (dayWeights.sum() > 0.0) dayWeights else globalHourWeights
        val firstActiveHour = pickFirstActiveHour(useWeights)

        val (hour, minute) = if (firstActiveHour != null) {
            val targetMinutes = clampToAllowedMinutes(firstActiveHour * 60 - LEAD_MINUTES_BEFORE_ACTIVE)
            targetMinutes / 60 to targetMinutes % 60
        } else {
            DEFAULT_HOUR to DEFAULT_MINUTE
        }

        return SmartSchedule(
            hour = hour,
            minute = minute,
            activeWeekdays = topWeekdays,
            isPersonalized = true,
            activeDaysCount = distinctDays,
        )
    }

    /**
     * Picks the earliest hour that is part of the user's regular active window
     * (hours with weighted activity >= 35% of their peak hour, filtering rare outliers).
     */
    internal fun pickFirstActiveHour(hourWeights: DoubleArray): Int? {
        val peak = hourWeights.maxOrNull() ?: return null
        if (peak <= 0.0) return null
        val threshold = peak * ACTIVE_WINDOW_RATIO
        return hourWeights.indices.firstOrNull { hourWeights[it] >= threshold }
    }

    /**
     * Computes the exact epoch timestamp for the next scheduled nudge, honoring
     * frequency (Daily or 3x/week on the user's top 3 active weekdays), smart
     * time per weekday, ±10 minute variation, and quiet hours (10 PM–7 AM).
     */
    fun computeNextScheduledMillis(
        buckets: List<ActivityBucket>,
        frequency: NudgeFrequency,
        nowMillis: Long,
        activeWeekdaysOverride: Set<Int>? = null,
        timeZone: TimeZone = TimeZone.getDefault(),
        random: Random = Random.Default,
    ): Long {
        val baseSchedule = computeSmartSchedule(buckets, nowMillis, timeZone = timeZone)
        val allowedDays = activeWeekdaysOverride ?: baseSchedule.activeWeekdays

        val candidate = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMillis
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        for (dayOffset in 0..7) {
            val dayCal = (candidate.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, dayOffset)
            }
            val dow = dayCal.get(Calendar.DAY_OF_WEEK)
            if (frequency == NudgeFrequency.THREE_PER_WEEK && dow !in allowedDays) {
                continue
            }

            val daySchedule = computeSmartSchedule(
                buckets = buckets,
                nowMillis = nowMillis,
                targetDayOfWeek = dow,
                timeZone = timeZone,
            )
            val baseMinutes = daySchedule.hour * 60 + daySchedule.minute
            val jitter = random.nextInt(-JITTER_MINUTES, JITTER_MINUTES + 1)
            val finalMinutes = clampToAllowedMinutes(baseMinutes + jitter)

            dayCal.set(Calendar.HOUR_OF_DAY, finalMinutes / 60)
            dayCal.set(Calendar.MINUTE, finalMinutes % 60)
            dayCal.set(Calendar.SECOND, 0)
            dayCal.set(Calendar.MILLISECOND, 0)

            if (dayCal.timeInMillis > nowMillis + 60_000L) {
                return dayCal.timeInMillis
            }
        }

        // Safe fallback: tomorrow at default smart time
        val fallbackMinutes = clampToAllowedMinutes(DEFAULT_HOUR * 60 + DEFAULT_MINUTE)
        return Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, fallbackMinutes / 60)
            set(Calendar.MINUTE, fallbackMinutes % 60)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    private fun localDayKey(cal: Calendar): Int =
        cal.get(Calendar.YEAR) * 1000 + cal.get(Calendar.DAY_OF_YEAR)
}

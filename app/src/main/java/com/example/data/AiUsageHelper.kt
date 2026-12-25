package com.example.data

import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class UsageKind {
    STYLE,
    TAG
}

object AiUsageHelper {
    const val PACIFIC_TZ_ID = "America/Los_Angeles"
    const val DEFAULT_STYLE_DAILY = 15
    const val DEFAULT_TAG_DAILY = 30
    const val MAX_REQUESTS_PER_MINUTE = 10
    const val PER_MINUTE_RETRY_DELAY_MS = 60_000L
    const val USAGE_RETENTION_DAYS = 7

    private val pacificTimeZone: TimeZone
        get() = TimeZone.getTimeZone(PACIFIC_TZ_ID)

    /**
     * Returns the current day key in Pacific Time formatted as "YYYY-MM-DD",
     * API 24+ safe (no java.time dependency).
     */
    fun currentPacificDayKey(nowMillis: Long = System.currentTimeMillis()): String {
        val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = pacificTimeZone
        }
        return formatter.format(Date(nowMillis))
    }

    /**
     * Returns the cutoff day key for pruning usage documents older than [daysToKeep] days.
     * Any usage doc with key < cutoffDayKey should be deleted.
     */
    fun cutoffDayKey(
        daysToKeep: Int = USAGE_RETENTION_DAYS,
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        val cal = Calendar.getInstance(pacificTimeZone).apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_YEAR, -(daysToKeep - 1).coerceAtLeast(0))
        }
        val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = pacificTimeZone
        }
        return formatter.format(cal.time)
    }

    /**
     * Computes the exact timestamp (epoch millis) of the next midnight in America/Los_Angeles.
     */
    fun nextPacificMidnightMillis(nowMillis: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance(pacificTimeZone).apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_YEAR, 1)
        }
        return cal.timeInMillis
    }

    /**
     * Formats the next Pacific midnight reset time in the user's own local timezone.
     */
    fun formatLocalResetTime(
        nowMillis: Long = System.currentTimeMillis(),
        localTimeZone: TimeZone = TimeZone.getDefault(),
        locale: Locale = Locale.getDefault()
    ): String {
        val resetMillis = nextPacificMidnightMillis(nowMillis)
        val formatter = DateFormat.getTimeInstance(DateFormat.SHORT, locale).apply {
            timeZone = localTimeZone
        }
        return formatter.format(Date(resetMillis))
    }

    /**
     * Returns true when [error] represents a per-day quota exhaustion (RPD / daily quota)
     * rather than a transient per-minute rate limit (RPM).
     */
    fun isDailyQuotaError(error: Throwable?): Boolean {
        var cur: Throwable? = error
        var depth = 0
        while (cur != null && depth < 6) {
            val msg = (cur.message ?: "").lowercase(Locale.US)
            if (msg.contains("per day") ||
                msg.contains("perday") ||
                msg.contains("per_day") ||
                msg.contains("daily") ||
                msg.contains("requestsperday") ||
                msg.contains("tokensperday") ||
                msg.contains("generaterequestsperday") ||
                msg.contains("rpd")
            ) {
                return true
            }
            cur = cur.cause
            depth++
        }
        return false
    }

    /**
     * Returns true when [error] represents a rate limit / quota HTTP 429 or RESOURCE_EXHAUSTED error.
     */
    fun isQuotaOrRateLimitError(error: Throwable?): Boolean {
        var cur: Throwable? = error
        var depth = 0
        while (cur != null && depth < 6) {
            val className = cur.javaClass.simpleName.lowercase(Locale.US)
            val msg = (cur.message ?: "").lowercase(Locale.US)
            if (className.contains("quota") ||
                msg.contains("429") ||
                msg.contains("quota") ||
                msg.contains("resource_exhausted") ||
                msg.contains("resource exhausted") ||
                msg.contains("rate limit") ||
                msg.contains("too many requests") ||
                msg.contains("per minute") ||
                msg.contains("perminute") ||
                msg.contains("rpm")
            ) {
                return true
            }
            cur = cur.cause
            depth++
        }
        return false
    }

    /**
     * Returns true if the error is a transient per-minute quota error (safe to retry after 60s).
     */
    fun isPerMinuteQuotaError(error: Throwable?): Boolean {
        return isQuotaOrRateLimitError(error) && !isDailyQuotaError(error)
    }
}

/**
 * Thread-safe sliding window limiter enforcing at most [maxRequestsPerMinute] calls
 * within any rolling 60-second window.
 */
class PerMinuteRateLimiter(
    private val maxRequestsPerMinute: Int = AiUsageHelper.MAX_REQUESTS_PER_MINUTE,
    private val windowMillis: Long = 60_000L,
    private val clock: () -> Long = { System.currentTimeMillis() }
) {
    private val timestamps = ArrayDeque<Long>()

    @Synchronized
    fun tryAcquire(): Boolean {
        val now = clock()
        prune(now)
        if (timestamps.size >= maxRequestsPerMinute) {
            return false
        }
        timestamps.addLast(now)
        return true
    }

    @Synchronized
    fun millisUntilNextSlot(): Long {
        val now = clock()
        prune(now)
        if (timestamps.size < maxRequestsPerMinute) return 0L
        val oldest = timestamps.firstOrNull() ?: return 0L
        return (oldest + windowMillis - now).coerceAtLeast(0L)
    }

    private fun prune(now: Long) {
        val threshold = now - windowMillis
        while (timestamps.isNotEmpty() && timestamps.first() <= threshold) {
            timestamps.removeFirst()
        }
    }
}

class UserDailyLimitException(
    val kind: UsageKind,
    val limit: Int,
    val resetTime: String
) : Exception(
    when (kind) {
        UsageKind.STYLE -> "That's all the styling for today. I'll be fresh again at $resetTime."
        UsageKind.TAG -> "You've used today's $limit photo reads. The rest will continue after $resetTime."
    }
)

class SharedDailyLimitException(
    val resetTime: String
) : Exception("Today's free AI limit is used up for everyone. It resets at $resetTime.")

class PerMinuteRateLimitException(
    val retryAfterSeconds: Int = 60
) : Exception("Too many requests right now. Please wait ${retryAfterSeconds}s and try again.")

package com.example.notifications

import android.content.Context
import android.util.Log
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.google.firebase.Firebase
import com.google.firebase.messaging.messaging
import java.util.concurrent.TimeUnit

object NudgeScheduler {
    private const val TAG = "NudgeScheduler"
    const val UNIQUE_WORK_NAME = "closet_style_nudges"
    const val UNIQUE_RECALC_WORK_NAME = "closet_smart_nudge_recalc"
    const val KEY_IS_TEST = "is_test_nudge"

    fun schedulePeriodic(context: Context, settings: NotificationSettings) {
        val workManager = WorkManager.getInstance(context.applicationContext)
        if (!settings.nudgesEnabled) {
            workManager.cancelUniqueWork(UNIQUE_WORK_NAME)
            return
        }

        ensureDailyRecalculation(context)
        enqueueNext(context, settings, ExistingWorkPolicy.REPLACE)
    }

    /**
     * Runs once a day via WorkManager to prune >30 day local activity logs,
     * recalculate smart timing, and reschedule the next nudge.
     */
    fun ensureDailyRecalculation(context: Context) {
        val recalcRequest = PeriodicWorkRequestBuilder<SmartNudgeRecalcWorker>(
            1,
            TimeUnit.DAYS,
        ).build()

        WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
            UNIQUE_RECALC_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            recalcRequest,
        )
    }

    /**
     * Called by [NudgeWorker] at the start of each scheduled run so the next nudge
     * uses the freshly recalculated smart time and ±10 minute variation without drift.
     * APPEND_OR_REPLACE waits for the running job instead of cancelling it.
     */
    fun scheduleNextFromWorker(context: Context, settings: NotificationSettings) {
        if (!settings.nudgesEnabled) return
        enqueueNext(context, settings, ExistingWorkPolicy.APPEND_OR_REPLACE)
    }

    private fun enqueueNext(
        context: Context,
        settings: NotificationSettings,
        policy: ExistingWorkPolicy,
    ) {
        val nowMs = System.currentTimeMillis()
        val targetMs = SmartNudgePlanner.computeNextScheduledMillis(
            buckets = settings.activityBuckets,
            frequency = settings.frequency,
            nowMillis = nowMs,
            activeWeekdaysOverride = settings.smartActiveWeekdays,
        )
        val delayMs = (targetMs - nowMs).coerceAtLeast(60_000L)

        val request = OneTimeWorkRequestBuilder<NudgeWorker>()
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .setInputData(Data.Builder().putBoolean(KEY_IS_TEST, false).build())
            .build()

        WorkManager.getInstance(context.applicationContext)
            .enqueueUniqueWork(UNIQUE_WORK_NAME, policy, request)
    }

    fun cancelPeriodic(context: Context) {
        WorkManager.getInstance(context.applicationContext).cancelUniqueWork(UNIQUE_WORK_NAME)
    }

    fun enqueueTestNudge(context: Context) {
        val request = OneTimeWorkRequestBuilder<NudgeWorker>()
            .setInputData(Data.Builder().putBoolean(KEY_IS_TEST, true).build())
            .build()
        WorkManager.getInstance(context.applicationContext).enqueue(request)
    }

    // QA-38: remember the last topic state we synced and when a sync last failed, so an app
    // resume doesn't re-subscribe every time (and a device without Play services backs off).
    @Volatile private var lastSyncedState: Pair<Boolean, Boolean>? = null
    @Volatile private var lastFailureAtMs: Long = 0L
    private const val FAILURE_BACKOFF_MS = 30 * 60_000L

    fun syncFcmTopics(signedIn: Boolean, trendsEnabled: Boolean) {
        val state = signedIn to trendsEnabled
        val now = System.currentTimeMillis()
        if (state == lastSyncedState) return
        if (now - lastFailureAtMs < FAILURE_BACKOFF_MS) return
        lastSyncedState = state
        val markFailed: (Exception) -> Unit = {
            lastSyncedState = null
            lastFailureAtMs = System.currentTimeMillis()
        }
        runCatching {
            val messaging = Firebase.messaging
            if (!signedIn) {
                messaging.unsubscribeFromTopic(NotificationChannels.TOPIC_ALL_USERS)
                    .addOnFailureListener { Log.w(TAG, "Unsubscribe all_users failed: ${it.message}"); markFailed(it) }
                messaging.unsubscribeFromTopic(NotificationChannels.TOPIC_TRENDS)
                    .addOnFailureListener { Log.w(TAG, "Unsubscribe trends failed: ${it.message}"); markFailed(it) }
                return
            }

            messaging.subscribeToTopic(NotificationChannels.TOPIC_ALL_USERS)
                .addOnFailureListener { Log.w(TAG, "Subscribe all_users failed: ${it.message}"); markFailed(it) }

            if (trendsEnabled) {
                messaging.subscribeToTopic(NotificationChannels.TOPIC_TRENDS)
                    .addOnFailureListener { Log.w(TAG, "Subscribe trends failed: ${it.message}"); markFailed(it) }
            } else {
                messaging.unsubscribeFromTopic(NotificationChannels.TOPIC_TRENDS)
                    .addOnFailureListener { Log.w(TAG, "Unsubscribe trends failed: ${it.message}"); markFailed(it) }
            }
        }.onFailure {
            Log.w(TAG, "FCM topic sync skipped: ${it.message}")
        }
    }
}

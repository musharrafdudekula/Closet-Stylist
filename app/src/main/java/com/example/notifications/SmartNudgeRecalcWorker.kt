package com.example.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

/**
 * Runs once a day via WorkManager to prune >30 day local activity logs,
 * recalculate the user's smart nudge time and top 3 active weekdays, and
 * reschedule the next nudge if enabled and permitted.
 */
class SmartNudgeRecalcWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    private val settingsStore = NotificationSettingsStore(appContext)

    override suspend fun doWork(): Result {
        val settings = settingsStore.recalculateSmartSchedule()
        if (settings.nudgesEnabled && NotificationChannels.hasNotificationPermission(applicationContext)) {
            NudgeScheduler.schedulePeriodic(applicationContext, settings)
        } else {
            NudgeScheduler.cancelPeriodic(applicationContext)
        }
        return Result.success()
    }
}

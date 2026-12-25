package com.example.notifications

import android.content.Context
import android.util.Log
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.google.firebase.Firebase
import com.google.firebase.messaging.messaging
import java.util.concurrent.TimeUnit

object NudgeScheduler {
    private const val TAG = "NudgeScheduler"
    const val UNIQUE_WORK_NAME = "closet_style_nudges"
    const val KEY_IS_TEST = "is_test_nudge"

    fun schedulePeriodic(context: Context, settings: NotificationSettings) {
        val workManager = WorkManager.getInstance(context.applicationContext)
        if (!settings.nudgesEnabled) {
            workManager.cancelUniqueWork(UNIQUE_WORK_NAME)
            return
        }

        val initialDelayMs = NudgePhraseBank.computeInitialDelayMillis(
            nowMillis = System.currentTimeMillis(),
            targetHour = settings.hour,
            targetMinute = settings.minute,
        )

        val request = PeriodicWorkRequestBuilder<NudgeWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(initialDelayMs, TimeUnit.MILLISECONDS)
            .setInputData(Data.Builder().putBoolean(KEY_IS_TEST, false).build())
            .build()

        workManager.enqueueUniquePeriodicWork(
            UNIQUE_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request,
        )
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

    fun syncFcmTopics(signedIn: Boolean, trendsEnabled: Boolean) {
        runCatching {
            val messaging = Firebase.messaging
            if (!signedIn) {
                messaging.unsubscribeFromTopic(NotificationChannels.TOPIC_ALL_USERS)
                    .addOnFailureListener { Log.w(TAG, "Unsubscribe all_users failed: ${it.message}") }
                messaging.unsubscribeFromTopic(NotificationChannels.TOPIC_TRENDS)
                    .addOnFailureListener { Log.w(TAG, "Unsubscribe trends failed: ${it.message}") }
                return
            }

            messaging.subscribeToTopic(NotificationChannels.TOPIC_ALL_USERS)
                .addOnFailureListener { Log.w(TAG, "Subscribe all_users failed: ${it.message}") }

            if (trendsEnabled) {
                messaging.subscribeToTopic(NotificationChannels.TOPIC_TRENDS)
                    .addOnFailureListener { Log.w(TAG, "Subscribe trends failed: ${it.message}") }
            } else {
                messaging.unsubscribeFromTopic(NotificationChannels.TOPIC_TRENDS)
                    .addOnFailureListener { Log.w(TAG, "Unsubscribe trends failed: ${it.message}") }
            }
        }.onFailure {
            Log.w(TAG, "FCM topic sync skipped: ${it.message}")
        }
    }
}

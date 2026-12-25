package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat

object NotificationChannels {
    const val CHANNEL_NUDGES = "style_nudges"
    const val CHANNEL_TRENDS = "trends"

    const val EXTRA_TARGET_TYPE = "notif_target_type"
    const val EXTRA_ITEM_ID = "notif_item_id"
    const val EXTRA_LOOK_ID = "notif_look_id"
    const val EXTRA_SCREEN = "screen"
    const val EXTRA_NOTIFICATION_ID = "notif_id"

    const val TARGET_TODAY = "today"
    const val TARGET_ITEM = "item"
    const val TARGET_LOOK = "look"

    const val ACTION_NOT_TODAY = "com.example.ACTION_NOT_TODAY"

    const val TOPIC_ALL_USERS = "all_users"
    const val TOPIC_TRENDS = "trends"

    const val NUDGE_NOTIFICATION_ID = 4101
    const val TREND_NOTIFICATION_BASE_ID = 4200

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        val nudgesChannel = NotificationChannel(
            CHANNEL_NUDGES,
            "Style nudges",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Witty outfit reminders tailored to your closet"
        }

        val trendsChannel = NotificationChannel(
            CHANNEL_TRENDS,
            "Trends & updates",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Seasonal picks, trend alerts, and app news"
        }

        manager.createNotificationChannel(nudgesChannel)
        manager.createNotificationChannel(trendsChannel)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun openNotificationSettings(context: Context) {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = android.net.Uri.fromParts("package", context.packageName, null)
            }
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }
}

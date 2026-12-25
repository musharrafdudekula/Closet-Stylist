package com.example.notifications

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

class ClosetMessagingService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        // Free plan: log only; do not write FCM tokens to Firestore.
        Log.d(TAG, "FCM registration token refreshed (length=${token.length})")
    }

    override fun onMessageReceived(message: RemoteMessage) {
        if (!NotificationChannels.hasNotificationPermission(this)) return
        NotificationChannels.ensureChannels(this)

        val title = message.notification?.title
            ?: message.data["title"]
            ?: "Closet Stylist"
        val body = message.notification?.body
            ?: message.data["body"]
            ?: "Fresh outfit inspo waiting in your closet."
        val screen = message.data[NotificationChannels.EXTRA_SCREEN]
            ?.trim()
            ?.lowercase()
            ?.takeIf { it in ALLOWED_SCREENS }
            ?: "today"

        val notifId = NotificationChannels.TREND_NOTIFICATION_BASE_ID +
            ((System.currentTimeMillis() % 500).toInt())

        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(NotificationChannels.EXTRA_SCREEN, screen)
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            notifId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val accent = ContextCompat.getColor(this, R.color.notification_accent)
        val notification = NotificationCompat.Builder(this, NotificationChannels.CHANNEL_TRENDS)
            .setSmallIcon(R.drawable.ic_stat_closet)
            .setColor(accent)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        val manager = getSystemService(NotificationManager::class.java)
        manager?.notify(notifId, notification)
    }

    companion object {
        private const val TAG = "ClosetMessagingService"
        private val ALLOWED_SCREENS = setOf("today", "wardrobe", "looks", "favorites", "profile")
    }
}

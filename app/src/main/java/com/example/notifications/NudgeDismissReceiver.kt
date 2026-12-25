package com.example.notifications

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class NudgeDismissReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val notifId = intent.getIntExtra(
            NotificationChannels.EXTRA_NOTIFICATION_ID,
            NotificationChannels.NUDGE_NOTIFICATION_ID,
        )
        val manager = context.getSystemService(NotificationManager::class.java)
        manager?.cancel(notifId)
    }
}

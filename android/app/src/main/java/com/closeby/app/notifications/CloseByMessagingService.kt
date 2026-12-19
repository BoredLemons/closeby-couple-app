package com.closeby.app.notifications

import com.closeby.app.worker.SyncWorker
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

class CloseByMessagingService : FirebaseMessagingService() {

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val data = message.data
        val type = data["type"] ?: ""
        val title = message.notification?.title ?: data["title"] ?: "CloseBy"
        val body = message.notification?.body ?: data["body"] ?: "New update from your partner!"

        when (type) {
            "low_battery" -> {
                val name = data["partnerName"] ?: "Partner"
                val pct = data["batteryLevel"]?.toIntOrNull() ?: 20
                CloseByNotifications.showLowBatteryAlert(applicationContext, name, pct)
            }
            "milestone" -> CloseByNotifications.showMilestoneReminder(applicationContext, title, body)
            else -> CloseByNotifications.showReactionAlert(applicationContext, title, body)
        }

        SyncWorker.enqueueImmediateSync(applicationContext)
    }
}

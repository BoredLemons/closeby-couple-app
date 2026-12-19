package com.closeby.app.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.closeby.app.MainActivity
import com.closeby.app.R
import com.closeby.app.data.model.AppTab

object CloseByNotifications {
    const val CHANNEL_LOW_BATTERY = "alerts_low_battery"
    const val CHANNEL_REACTIONS = "alerts_reactions"
    const val CHANNEL_MILESTONES = "alerts_milestones"

    private const val ID_LOW_BATTERY = 1001
    private const val ID_REACTION = 1002
    private const val ID_MILESTONE = 1003

    fun createChannels(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val lowBattery = NotificationChannel(
            CHANNEL_LOW_BATTERY,
            "Partner Low Battery",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Alerts when your partner's battery drops to 20% or below."
        }
        val reactions = NotificationChannel(
            CHANNEL_REACTIONS,
            "Pokes & Hearts",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Alerts when your partner sends a poke or heart in the living room."
        }
        val milestones = NotificationChannel(
            CHANNEL_MILESTONES,
            "Anniversary & Milestones",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Gentle reminders for upcoming couple milestones."
        }
        manager.createNotificationChannels(listOf(lowBattery, reactions, milestones))
    }

    fun hasPostPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun showLowBatteryAlert(context: Context, partnerName: String, batteryPct: Int) {
        if (!hasPostPermission(context)) return
        val intent = openTabIntent(context, AppTab.LOCATION)
        val notification = NotificationCompat.Builder(context, CHANNEL_LOW_BATTERY)
            .setSmallIcon(R.drawable.ic_launcher_clay)
            .setContentTitle("Low Battery • $partnerName ($batteryPct%)")
            .setContentText("$partnerName's phone is running low. Remind them to plug in!")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(intent)
            .build()
        NotificationManagerCompat.from(context).notify(ID_LOW_BATTERY, notification)
    }

    fun showReactionAlert(context: Context, title: String, body: String) {
        if (!hasPostPermission(context)) return
        val intent = openTabIntent(context, AppTab.ROOM)
        val notification = NotificationCompat.Builder(context, CHANNEL_REACTIONS)
            .setSmallIcon(R.drawable.ic_launcher_clay)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(intent)
            .build()
        NotificationManagerCompat.from(context).notify(ID_REACTION, notification)
    }

    fun showMilestoneReminder(context: Context, title: String, body: String) {
        if (!hasPostPermission(context)) return
        val intent = openTabIntent(context, AppTab.US)
        val notification = NotificationCompat.Builder(context, CHANNEL_MILESTONES)
            .setSmallIcon(R.drawable.ic_launcher_clay)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(intent)
            .build()
        NotificationManagerCompat.from(context).notify(ID_MILESTONE, notification)
    }

    private fun openTabIntent(context: Context, tab: AppTab): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_START_TAB, tab.routeKey)
        }
        return PendingIntent.getActivity(
            context,
            tab.ordinal + 200,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}

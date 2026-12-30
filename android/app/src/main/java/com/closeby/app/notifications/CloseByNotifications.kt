package com.closeby.app.notifications

import android.Manifest
import android.app.Notification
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
import com.closeby.app.data.model.PicDropType

object CloseByNotifications {
    const val CHANNEL_LOW_BATTERY = "alerts_low_battery"
    const val CHANNEL_REACTIONS = "alerts_reactions"
    const val CHANNEL_MILESTONES = "alerts_milestones"
    const val CHANNEL_ROOM_UPDATES = "alerts_room_updates"
    const val CHANNEL_PIC_DROP = "alerts_pic_drop"
    const val CHANNEL_GAMES = "alerts_games"
    const val CHANNEL_CHAT = "alerts_chat"

    private const val ID_LOW_BATTERY = 1001
    private const val ID_POKE = 1002
    private const val ID_MILESTONE = 1003
    private const val ID_HEART = 1004
    private const val ID_FRIDGE_NOTE = 1005
    private const val ID_LATTE_PHOTO = 1006
    private const val ID_LATTE_COMMENT = 1007
    private const val ID_PARTNER_STATUS = 1008
    private const val ID_LIGHTING = 1009
    private const val ID_MILESTONE_ADDED = 1010
    private const val ID_MOOD = 1011
    private const val ID_PHOTO = 1012
    private const val ID_PIC_DROP = 1013
    private const val ID_DRAW_GUESS = 1014
    private const val ID_CHAT = 1015
    private const val ID_COUPLE_QUIZ = 1016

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
        val roomUpdates = NotificationChannel(
            CHANNEL_ROOM_UPDATES,
            "Room & Activity Updates",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Alerts for fridge notes, latte art, café notes, status, and lighting changes."
        }
        val milestones = NotificationChannel(
            CHANNEL_MILESTONES,
            "Anniversary & Milestones",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Reminders and updates for couple milestones."
        }
        val picDrop = NotificationChannel(
            CHANNEL_PIC_DROP,
            "Pic Drop",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Alerts when your partner drops a new photo, sketch, or note."
        }
        val games = NotificationChannel(
            CHANNEL_GAMES,
            "Games & Challenges",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Alerts for Draw & Guess and Couple Quiz rounds."
        }
        val chat = NotificationChannel(
            CHANNEL_CHAT,
            "Private Chat",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Preview-free alerts when your partner sends a private message."
            lockscreenVisibility = Notification.VISIBILITY_PRIVATE
        }
        manager.createNotificationChannels(listOf(lowBattery, reactions, roomUpdates, milestones, picDrop, games, chat))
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
        notify(
            context, CHANNEL_LOW_BATTERY, ID_LOW_BATTERY,
            "Low Battery • $partnerName ($batteryPct%)",
            "$partnerName's phone is running low. Remind them to plug in!",
            AppTab.LOCATION, NotificationCompat.PRIORITY_HIGH
        )
    }

    fun showPokeAlert(context: Context, fromName: String) {
        notify(
            context, CHANNEL_REACTIONS, ID_POKE,
            "Poke from $fromName 👉",
            "$fromName poked you in the living room!",
            AppTab.ROOM, NotificationCompat.PRIORITY_HIGH
        )
    }

    fun showHeartAlert(context: Context, fromName: String) {
        notify(
            context, CHANNEL_REACTIONS, ID_HEART,
            "Heart from $fromName 💖",
            "$fromName sent you a heart!",
            AppTab.ROOM, NotificationCompat.PRIORITY_HIGH
        )
    }

    fun showReactionAlert(context: Context, title: String, body: String) {
        notify(context, CHANNEL_REACTIONS, ID_POKE, title, body, AppTab.ROOM, NotificationCompat.PRIORITY_HIGH)
    }

    fun showFridgeNoteAlert(context: Context, authorName: String, preview: String) {
        notify(
            context, CHANNEL_ROOM_UPDATES, ID_FRIDGE_NOTE,
            "New Fridge Note • $authorName 📝",
            preview.take(120),
            AppTab.ROOM, NotificationCompat.PRIORITY_DEFAULT
        )
    }

    fun showLatteArtPhotoAlert(context: Context, authorName: String, caption: String) {
        notify(
            context, CHANNEL_ROOM_UPDATES, ID_LATTE_PHOTO,
            "Today's Pour • $authorName ☕",
            caption.ifBlank { "Fresh pour is waiting on the café counter!" }.take(120),
            AppTab.ROOM, NotificationCompat.PRIORITY_DEFAULT
        )
    }

    fun showMoodLoggedAlert(context: Context, authorName: String, emoji: String, moodLabel: String, reason: String) {
        val body = if (reason.isNotBlank()) "$emoji $moodLabel — $reason" else "$emoji Feeling $moodLabel today"
        notify(
            context, CHANNEL_ROOM_UPDATES, ID_MOOD,
            "$authorName updated their mood",
            body.take(140),
            AppTab.ROOM, NotificationCompat.PRIORITY_DEFAULT
        )
    }

    fun showRoomPhotoAlert(context: Context, authorName: String, slotLabel: String) {
        notify(
            context, CHANNEL_ROOM_UPDATES, ID_PHOTO,
            "New Photo • $slotLabel 🖼️",
            "$authorName updated $slotLabel in your room!",
            AppTab.ROOM, NotificationCompat.PRIORITY_DEFAULT
        )
    }

    fun showLatteArtCommentAlert(context: Context, authorName: String, comment: String) {
        notify(
            context, CHANNEL_ROOM_UPDATES, ID_LATTE_COMMENT,
            "Café Note • $authorName 💛",
            comment.take(120),
            AppTab.ROOM, NotificationCompat.PRIORITY_DEFAULT
        )
    }

    fun showPartnerStatusAlert(context: Context, partnerName: String, isFree: Boolean) {
        val body = if (isFree) "$partnerName is free to hang out! ✨" else "$partnerName switched to Work."
        notify(
            context, CHANNEL_ROOM_UPDATES, ID_PARTNER_STATUS,
            "$partnerName is ${if (isFree) "Free" else "Working"}",
            body,
            AppTab.ROOM, NotificationCompat.PRIORITY_DEFAULT
        )
    }

    fun showLightingChangedAlert(context: Context, isNight: Boolean) {
        val label = if (isNight) "Night Mode 🌙" else "Day Mode ☀️"
        notify(
            context, CHANNEL_ROOM_UPDATES, ID_LIGHTING,
            "Room switched to $label",
            "Your shared room lighting was updated.",
            AppTab.ROOM, NotificationCompat.PRIORITY_DEFAULT
        )
    }

    fun showMilestoneAddedAlert(context: Context, title: String) {
        notify(
            context, CHANNEL_MILESTONES, ID_MILESTONE_ADDED,
            "New Milestone Added ✨",
            title.take(100),
            AppTab.US, NotificationCompat.PRIORITY_DEFAULT
        )
    }

    fun showMilestoneReminder(context: Context, title: String, body: String) {
        notify(context, CHANNEL_MILESTONES, ID_MILESTONE, title, body, AppTab.US, NotificationCompat.PRIORITY_DEFAULT)
    }

    fun showPicDropAlert(context: Context, authorName: String, type: PicDropType, previewText: String) {
        val (title, fallback) = when (type) {
            PicDropType.PHOTO -> "New Pic Drop • $authorName 📷" to "$authorName dropped a new photo!"
            PicDropType.SKETCH -> "New Sketch • $authorName ✏️" to "$authorName dropped a new drawing!"
            PicDropType.NOTE -> "New Note Drop • $authorName 📝" to "$authorName dropped a sticky note!"
        }
        val body = previewText.trim().ifBlank { fallback }.take(140)
        notify(
            context,
            CHANNEL_PIC_DROP,
            ID_PIC_DROP,
            title,
            body,
            AppTab.ROOM,
            NotificationCompat.PRIORITY_DEFAULT,
            openModal = MainActivity.MODAL_PIC_DROP
        )
    }

    fun showDrawGuessAlert(context: Context, title: String, body: String) {
        notify(
            context,
            CHANNEL_GAMES,
            ID_DRAW_GUESS,
            title,
            body.take(140),
            AppTab.US,
            NotificationCompat.PRIORITY_DEFAULT,
            openModal = MainActivity.MODAL_DRAW_GUESS
        )
    }

    fun showCoupleQuizAlert(context: Context, title: String, body: String) {
        notify(
            context,
            CHANNEL_GAMES,
            ID_COUPLE_QUIZ,
            title,
            body.take(140),
            AppTab.US,
            NotificationCompat.PRIORITY_DEFAULT,
            openModal = MainActivity.MODAL_COUPLE_QUIZ
        )
    }

    /**
     * Strictly preview-free private chat alert. Never includes message text or photo details.
     */
    fun showChatAlert(context: Context, partnerName: String) {
        val safeName = partnerName.ifBlank { "Partner" }
        if (!hasPostPermission(context)) return
        val intent = openTabIntent(context, AppTab.ROOM, MainActivity.MODAL_CHAT)
        val notification = NotificationCompat.Builder(context, CHANNEL_CHAT)
            .setSmallIcon(R.drawable.ic_launcher_clay)
            .setContentTitle("CloseBy")
            .setContentText("New message from $safeName")
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(intent)
            .build()
        NotificationManagerCompat.from(context).notify(ID_CHAT, notification)
    }

    private fun notify(
        context: Context,
        channelId: String,
        notificationId: Int,
        title: String,
        body: String,
        tab: AppTab,
        priority: Int,
        openModal: String? = null
    ) {
        if (!hasPostPermission(context)) return
        val intent = openTabIntent(context, tab, openModal)
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_launcher_clay)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(priority)
            .setAutoCancel(true)
            .setContentIntent(intent)
            .build()
        NotificationManagerCompat.from(context).notify(notificationId, notification)
    }

    private fun openTabIntent(context: Context, tab: AppTab, openModal: String? = null): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_START_TAB, tab.routeKey)
            if (openModal != null) {
                putExtra(MainActivity.EXTRA_OPEN_MODAL, openModal)
            }
        }
        val reqCode = tab.ordinal + 200 + (if (openModal != null) 50 else 0)
        return PendingIntent.getActivity(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}

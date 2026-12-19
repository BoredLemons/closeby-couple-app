package com.closeby.app.util

import com.closeby.app.data.model.Milestone
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.TimeUnit

object DateUtils {
    private val displayFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US)

    private val shortTimeFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("h:mm a", Locale.US)

    fun todayEpochDay(): Long = LocalDate.now().toEpochDay()

    fun daysTogether(startEpochDay: Long, todayEpochDay: Long = todayEpochDay()): Long {
        return (todayEpochDay - startEpochDay).coerceAtLeast(0L)
    }

    fun daysUntil(targetEpochDay: Long, todayEpochDay: Long = todayEpochDay()): Long {
        return targetEpochDay - todayEpochDay
    }

    fun nextUpcomingMilestone(
        milestones: List<Milestone>,
        todayEpochDay: Long = todayEpochDay()
    ): Milestone? {
        return milestones
            .filter { it.targetEpochDay >= todayEpochDay }
            .minByOrNull { it.targetEpochDay }
            ?: milestones.maxByOrNull { it.targetEpochDay }
    }

    fun sortMilestones(
        milestones: List<Milestone>,
        todayEpochDay: Long = todayEpochDay()
    ): List<Milestone> {
        val upcoming = milestones.filter { it.targetEpochDay >= todayEpochDay }
            .sortedBy { it.targetEpochDay }
        val past = milestones.filter { it.targetEpochDay < todayEpochDay }
            .sortedByDescending { it.targetEpochDay }
        return upcoming + past
    }

    fun formatDate(epochDay: Long): String {
        return LocalDate.ofEpochDay(epochDay).format(displayFormatter)
    }

    fun formatRelativeTime(timestampMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
        if (timestampMillis <= 0L) return "Not yet"
        val diffMillis = (nowMillis - timestampMillis).coerceAtLeast(0L)
        val minutes = TimeUnit.MILLISECONDS.toMinutes(diffMillis)
        val hours = TimeUnit.MILLISECONDS.toHours(diffMillis)
        val days = TimeUnit.MILLISECONDS.toDays(diffMillis)
        return when {
            minutes < 1 -> "Just now"
            minutes < 60 -> "${minutes}m ago"
            hours < 24 -> "${hours}h ago"
            days == 1L -> "Yesterday"
            else -> "${days}d ago"
        }
    }

    fun formatTime(timestampMillis: Long): String {
        val time = Instant.ofEpochMilli(timestampMillis).atZone(ZoneId.systemDefault())
        return time.format(shortTimeFormatter)
    }
}

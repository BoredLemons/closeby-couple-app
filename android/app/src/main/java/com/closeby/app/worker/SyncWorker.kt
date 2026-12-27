package com.closeby.app.worker

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.closeby.app.BuildConfig
import com.closeby.app.data.chat.ChatRepository
import com.closeby.app.data.local.CloseByPreferences
import com.closeby.app.data.repo.CloseByRepository
import com.closeby.app.notifications.CloseByNotifications
import com.closeby.app.notifications.PartnerActionNotifier
import com.closeby.app.util.DateUtils
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

class SyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return runCatching {
            val prefs = CloseByPreferences(applicationContext)
            val settings = prefs.settingsFlow.first()
            val isDemo = BuildConfig.ENABLE_DEMO_MODE && settings.demoModeForced
            if (!isDemo && settings.coupleId.isBlank()) {
                return@runCatching Result.success()
            }

            val repo = CloseByRepository(applicationContext)
            // refreshMyTelemetry(force = false) uses lightweight one-shot reads and calls syncWidgetSnapshot() once
            val state = repo.refreshMyTelemetry(force = false)
            val now = System.currentTimeMillis()

            PartnerActionNotifier.processStateChanges(
                applicationContext,
                prefs,
                state,
                isAppInForeground = false
            )

            // Preview-free private E2EE chat background pull & ACK
            if (!isDemo && settings.coupleId.isNotBlank() && state.me.uid.isNotBlank()) {
                runCatching {
                    ChatRepository(applicationContext).syncIncomingInBackground(
                        coupleId = settings.coupleId,
                        myUid = state.me.uid,
                        partnerName = state.partner.name
                    )
                }
            }

            // Low-battery alert (<= 20%, debounced 2 hours)
            val partnerBat = state.partner.batteryLevel
            if (partnerBat <= 20 && !state.partner.isCharging) {
                if (now - settings.lastLowBatteryAlertMillis > TWO_HOURS_MILLIS) {
                    CloseByNotifications.showLowBatteryAlert(
                        applicationContext,
                        state.partner.name,
                        partnerBat
                    )
                    prefs.markLowBatteryAlertSent(now)
                }
            }

            // Upcoming milestone reminder (today or tomorrow, once per day/milestone)
            val next = DateUtils.nextUpcomingMilestone(state.milestones)
            if (next != null) {
                val today = DateUtils.todayEpochDay()
                val daysLeft = DateUtils.daysUntil(next.targetEpochDay, today)
                val alertKey = "${next.id}_$today"
                if (daysLeft in 0L..1L && settings.lastMilestoneAlertKey != alertKey) {
                    val body = if (daysLeft == 0L) {
                        "Today is ${next.title}!"
                    } else {
                        "Tomorrow is ${next.title}!"
                    }
                    CloseByNotifications.showMilestoneReminder(
                        applicationContext,
                        "CloseBy • ${next.title}",
                        body
                    )
                    prefs.markMilestoneAlertSent(alertKey)
                }
            }

            Result.success()
        }.getOrElse {
            Result.retry()
        }
    }

    companion object {
        private const val PERIODIC_WORK_NAME = "closeby_periodic_sync"
        private const val IMMEDIATE_WORK_NAME = "closeby_immediate_sync"
        private const val TWO_HOURS_MILLIS = 2L * 60L * 60L * 1000L

        fun schedulePeriodicSync(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = PeriodicWorkRequestBuilder<SyncWorker>(15, TimeUnit.MINUTES)
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }

        fun enqueueImmediateSync(context: Context) {
            val request = OneTimeWorkRequestBuilder<SyncWorker>().build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                IMMEDIATE_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                request
            )
        }
    }
}

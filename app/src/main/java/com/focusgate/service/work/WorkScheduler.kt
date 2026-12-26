package com.focusgate.service.work

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

/**
 * Schedules the recurring background work.
 *
 * Both jobs are periodic and cheap: the usage sync reads what the system already knows,
 * and the reminder posts at most one notification per interval.
 */
object WorkScheduler {

    const val USAGE_SYNC_WORK = "focusgate_usage_sync"
    const val REMINDER_WORK = "focusgate_reminder"

    fun scheduleUsageSync(context: Context) {
        val request = PeriodicWorkRequestBuilder<UsageSyncWorker>(15, TimeUnit.MINUTES)
            .setConstraints(Constraints.Builder().setRequiresBatteryNotLow(false).build())
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            USAGE_SYNC_WORK,
            ExistingPeriodicWorkPolicy.KEEP,
            request,
        )
    }

    fun scheduleReminder(context: Context, frequencyMinutes: Int) {
        val request = PeriodicWorkRequestBuilder<ReminderWorker>(
            frequencyMinutes.coerceAtLeast(15).toLong(),
            TimeUnit.MINUTES,
        ).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            REMINDER_WORK,
            ExistingPeriodicWorkPolicy.UPDATE,
            request,
        )
    }

    fun cancelReminder(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(REMINDER_WORK)
    }

    fun cancelAll(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(USAGE_SYNC_WORK)
        WorkManager.getInstance(context).cancelUniqueWork(REMINDER_WORK)
    }
}

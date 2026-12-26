package com.focusgate.service.work

import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Build
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.focusgate.core.permission.PermissionChecker
import com.focusgate.data.repository.UsageRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Synchronises the real foreground time of every application into the local database.
 *
 * The worker is the only place where `UsageStatsManager` is used, and it does nothing at
 * all when the user did not grant the usage-access permission.
 */
@HiltWorker
class UsageSyncWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val usageRepository: UsageRepository,
    private val permissionChecker: PermissionChecker,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        if (!permissionChecker.isUsageAccessGranted()) {
            // Without the permission there is nothing to read - this is not an error.
            return Result.success()
        }

        val manager = applicationContext.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return Result.success()

        val zone = ZoneId.systemDefault()
        val today = LocalDate.now()
        val startOfDay = ZonedDateTime.of(today, LocalTime.MIDNIGHT, zone).toInstant().toEpochMilli()
        val now = System.currentTimeMillis()

        val stats = try {
            manager.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, startOfDay, now)
        } catch (error: SecurityException) {
            return Result.success()
        } catch (error: Exception) {
            return Result.retry()
        }

        stats.forEach { entry ->
            val packageName = entry.packageName ?: return@forEach
            if (packageName == applicationContext.packageName) return@forEach
            val millis = entry.totalTimeInForeground
            if (millis <= 0) return@forEach
            usageRepository.setForegroundTime(
                packageName = packageName,
                millis = millis,
                day = today.toEpochDay(),
            )
        }

        usageRepository.persistStatistics(today.toEpochDay())
        return Result.success()
    }
}

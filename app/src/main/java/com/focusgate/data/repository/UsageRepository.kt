package com.focusgate.data.repository

import com.focusgate.core.model.AppUsage
import com.focusgate.core.model.BlockKind
import com.focusgate.core.model.DailyStatistics
import com.focusgate.data.local.db.dao.UsageDao
import com.focusgate.data.local.db.entity.BlockEventEntity
import com.focusgate.data.local.db.entity.DailyStatisticsEntity
import com.focusgate.data.local.db.entity.ScrollEventEntity
import com.focusgate.data.local.db.entity.UsageRecordEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The single source of truth for every number shown on the dashboard.
 *
 * Nothing in the UI is hard-coded: screen time, blocked Reels, blocked Shorts and
 * prevented scrolling sessions are all derived from rows that were actually persisted.
 */
@Singleton
class UsageRepository @Inject constructor(
    private val usageDao: UsageDao,
) {

    // ------------------------------------------------------------------ usage

    fun observeUsageForDay(day: Long): Flow<List<AppUsage>> =
        usageDao.observeForDay(day).map { rows ->
            rows.map {
                AppUsage(
                    packageName = it.packageName,
                    dateEpochDay = it.dateEpochDay,
                    foregroundMillis = it.foregroundMillis,
                    scrollMillis = it.scrollMillis,
                )
            }
        }

    fun observeTodayUsage(): Flow<List<AppUsage>> = observeUsageForDay(todayEpochDay())

    /**
     * Adds foreground time to an application's record for today. Writes are additive so
     * that the worker can report deltas without double counting.
     */
    suspend fun addForegroundTime(packageName: String, millis: Long, day: Long = todayEpochDay()) {
        if (millis <= 0) return
        val existing = usageDao.getForPackageAndDay(packageName, day)
        usageDao.upsertUsage(
            UsageRecordEntity(
                id = existing?.id ?: 0L,
                packageName = packageName,
                dateEpochDay = day,
                foregroundMillis = (existing?.foregroundMillis ?: 0L) + millis,
                scrollMillis = existing?.scrollMillis ?: 0L,
                updatedAt = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun addScrollTime(packageName: String, millis: Long, day: Long = todayEpochDay()) {        if (millis <= 0) return
        val existing = usageDao.getForPackageAndDay(packageName, day)
        usageDao.upsertUsage(
            UsageRecordEntity(
                id = existing?.id ?: 0L,
                packageName = packageName,
                dateEpochDay = day,
                foregroundMillis = existing?.foregroundMillis ?: 0L,
                scrollMillis = (existing?.scrollMillis ?: 0L) + millis,
                updatedAt = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun foregroundMillisToday(packageName: String): Long =
        usageDao.getForPackageAndDay(packageName, todayEpochDay())?.foregroundMillis ?: 0L

    /**
     * Stores the absolute foreground time of an application.
     *
     * The usage sync worker uses this because `UsageStatsManager` already returns the
     * absolute value - adding it to the existing value would count the same time twice.
     */
    suspend fun setForegroundTime(packageName: String, millis: Long, day: Long = todayEpochDay()) {
        if (millis <= 0) return
        val existing = usageDao.getForPackageAndDay(packageName, day)
        usageDao.upsertUsage(
            UsageRecordEntity(
                id = existing?.id ?: 0L,
                packageName = packageName,
                dateEpochDay = day,
                foregroundMillis = millis,
                scrollMillis = existing?.scrollMillis ?: 0L,
                updatedAt = System.currentTimeMillis(),
            ),
        )
    }

    // ------------------------------------------------------------ scroll events

    suspend fun recordScrollEvent(
        packageName: String,
        timestamp: Long,
        burstDurationMillis: Long,
        gestureCount: Int,
        triggeredIntervention: Boolean,
    ) {
        usageDao.insertScrollEvent(
            ScrollEventEntity(
                packageName = packageName,
                timestamp = timestamp,
                burstDurationMillis = burstDurationMillis,
                gestureCount = gestureCount,
                triggeredIntervention = triggeredIntervention,
            ),
        )
    }

    // ------------------------------------------------------------- block events

    suspend fun recordBlock(packageName: String, kind: BlockKind, reason: String) {
        usageDao.insertBlockEvent(
            BlockEventEntity(
                packageName = packageName,
                kind = kind.name,
                timestamp = System.currentTimeMillis(),
                reason = reason,
            ),
        )
    }

    suspend fun recordBreakTaken() {
        usageDao.insertBlockEvent(
            BlockEventEntity(
                packageName = FOCUSGATE_PACKAGE,
                kind = BlockKind.BREAK.name,
                timestamp = System.currentTimeMillis(),
                reason = "Break taken",
            ),
        )
    }

    // --------------------------------------------------------- daily statistics

    /**
     * Live statistics for a day, computed from the persisted records themselves.
     */
    fun observeStatisticsForDay(day: Long): Flow<DailyStatistics> {
        val since = dayStartMillis(day)
        val blockCounts = combine(
            usageDao.observeBlockCount(BlockKind.REELS.name, since),
            usageDao.observeBlockCount(BlockKind.SHORTS.name, since),
            usageDao.observeBlockCount(BlockKind.WEBSITE.name, since),
            usageDao.observeScrollInterruptions(since),
            usageDao.observeBlockCount(BlockKind.BREAK.name, since),
        ) { reels, shorts, websites, scrollInterruptions, breaks ->
            BlockCounts(
                reels = reels,
                shorts = shorts,
                websites = websites,
                scrollInterruptions = scrollInterruptions,
                breaks = breaks,
            )
        }
        return combine(usageDao.observeForDay(day), blockCounts) { usageRows, counts ->
            DailyStatistics(
                dateEpochDay = day,
                screenTimeMillis = usageRows.sumOf { it.foregroundMillis },
                blockedReels = counts.reels,
                blockedShorts = counts.shorts,
                blockedWebsites = counts.websites,
                scrollInterruptions = counts.scrollInterruptions,
                breaksTaken = counts.breaks,
                distinctApps = usageRows.count { it.foregroundMillis > 0 },
            )
        }
    }

    private data class BlockCounts(
        val reels: Int,
        val shorts: Int,
        val websites: Int,
        val scrollInterruptions: Int,
        val breaks: Int,
    )

    fun observeTodayStatistics(): Flow<DailyStatistics> = observeStatisticsForDay(todayEpochDay())

    /** Persists the aggregate row for a day so that history survives app restarts. */
    suspend fun persistStatistics(day: Long = todayEpochDay()) {
        val stats = observeStatisticsForDay(day).first()
        usageDao.upsertDailyStatistics(
            DailyStatisticsEntity(
                dateEpochDay = day,
                screenTimeMillis = stats.screenTimeMillis,
                blockedReels = stats.blockedReels,
                blockedShorts = stats.blockedShorts,
                blockedWebsites = stats.blockedWebsites,
                scrollInterruptions = stats.scrollInterruptions,
                breaksTaken = stats.breaksTaken,
                distinctApps = stats.distinctApps,
                updatedAt = System.currentTimeMillis(),
            ),
        )
    }

    fun observePersistedHistory(): Flow<List<DailyStatisticsEntity>> = usageDao.observeDailyStatistics()

    /** Removes records older than [keepDays] to keep the database small. */
    suspend fun prune(keepDays: Int = 90) {
        val cutoff = todayEpochDay() - keepDays
        usageDao.deleteOlderThan(cutoff)
        usageDao.deleteScrollEventsBefore(dayStartMillis(cutoff))
        usageDao.deleteBlockEventsBefore(dayStartMillis(cutoff))
        usageDao.deleteDailyStatisticsBefore(cutoff)
    }

    companion object {
        const val FOCUSGATE_PACKAGE = "com.focusgate"

        fun todayEpochDay(): Long = LocalDate.now().toEpochDay()

        fun dayStartMillis(day: Long): Long {
            val zone = java.time.ZoneId.systemDefault()
            val date = java.time.LocalDate.ofEpochDay(day)
            val startOfDay = java.time.ZonedDateTime.of(date, java.time.LocalTime.MIDNIGHT, zone)
            return startOfDay.toInstant().toEpochMilli()
        }
    }
}

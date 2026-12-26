package com.focusgate.data.local.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import com.focusgate.data.local.db.entity.BlockEventEntity
import com.focusgate.data.local.db.entity.DailyStatisticsEntity
import com.focusgate.data.local.db.entity.ScrollEventEntity
import com.focusgate.data.local.db.entity.UsageRecordEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface UsageDao {

    // ---------------------------------------------------------------- usage records

    @Query("SELECT * FROM usage_record WHERE dateEpochDay = :day ORDER BY foregroundMillis DESC")
    fun observeForDay(day: Long): Flow<List<UsageRecordEntity>>

    @Query("SELECT * FROM usage_record WHERE dateEpochDay = :day ORDER BY foregroundMillis DESC")
    suspend fun getForDay(day: Long): List<UsageRecordEntity>

    @Query("SELECT * FROM usage_record WHERE dateEpochDay = :day AND packageName = :packageName")
    suspend fun getForPackageAndDay(packageName: String, day: Long): UsageRecordEntity?

    @Upsert
    suspend fun upsertUsage(record: UsageRecordEntity)

    @Upsert
    suspend fun upsertUsage(records: List<UsageRecordEntity>)

    @Query("SELECT COALESCE(SUM(foregroundMillis), 0) FROM usage_record WHERE dateEpochDay = :day")
    fun observeScreenTime(day: Long): Flow<Long>

    @Query("SELECT COALESCE(SUM(foregroundMillis), 0) FROM usage_record WHERE dateEpochDay = :day")
    suspend fun screenTimeForDay(day: Long): Long

    @Query("SELECT COUNT(DISTINCT packageName) FROM usage_record WHERE dateEpochDay = :day AND foregroundMillis > 0")
    suspend fun distinctAppsForDay(day: Long): Int

    @Query("DELETE FROM usage_record WHERE dateEpochDay < :beforeDay")
    suspend fun deleteOlderThan(beforeDay: Long)

    // ---------------------------------------------------------------- scroll events

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertScrollEvent(event: ScrollEventEntity)

    @Query("SELECT * FROM scroll_event WHERE packageName = :packageName AND timestamp >= :since")
    suspend fun scrollEventsSince(packageName: String, since: Long): List<ScrollEventEntity>

    @Query("SELECT * FROM scroll_event WHERE timestamp >= :since")
    suspend fun allScrollEventsSince(since: Long): List<ScrollEventEntity>

    @Query("SELECT COALESCE(SUM(burstDurationMillis), 0) FROM scroll_event WHERE packageName = :packageName AND timestamp >= :since")
    suspend fun scrollMillisSince(packageName: String, since: Long): Long

    @Query("DELETE FROM scroll_event WHERE timestamp < :before")
    suspend fun deleteScrollEventsBefore(before: Long)

    // ---------------------------------------------------------------- block events

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertBlockEvent(event: BlockEventEntity)

    @Query("SELECT COUNT(*) FROM block_event WHERE kind = :kind AND timestamp >= :since")
    suspend fun countBlockEvents(kind: String, since: Long): Int

    @Query("SELECT COUNT(*) FROM block_event WHERE kind = :kind AND timestamp >= :since")
    fun observeBlockCount(kind: String, since: Long): Flow<Int>

    @Query("SELECT COUNT(*) FROM block_event WHERE kind IN ('SCROLL') AND timestamp >= :since")
    fun observeScrollInterruptions(since: Long): Flow<Int>

    @Query("SELECT COUNT(*) FROM block_event WHERE kind IN ('SCROLL') AND timestamp >= :since")
    suspend fun scrollInterruptionsSince(since: Long): Int

    @Query("DELETE FROM block_event WHERE timestamp < :before")
    suspend fun deleteBlockEventsBefore(before: Long)

    // ---------------------------------------------------------------- daily stats

    @Query("SELECT * FROM daily_statistics ORDER BY dateEpochDay DESC")
    fun observeDailyStatistics(): Flow<List<DailyStatisticsEntity>>

    @Query("SELECT * FROM daily_statistics WHERE dateEpochDay = :day")
    fun observeDailyStatistics(day: Long): Flow<DailyStatisticsEntity?>

    @Query("SELECT * FROM daily_statistics WHERE dateEpochDay = :day")
    suspend fun getDailyStatistics(day: Long): DailyStatisticsEntity?

    @Upsert
    suspend fun upsertDailyStatistics(statistics: DailyStatisticsEntity)

    @Query("DELETE FROM daily_statistics WHERE dateEpochDay < :beforeDay")
    suspend fun deleteDailyStatisticsBefore(beforeDay: Long)
}

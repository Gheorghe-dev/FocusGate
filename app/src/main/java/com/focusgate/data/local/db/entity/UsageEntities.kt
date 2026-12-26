package com.focusgate.data.local.db.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Foreground time for one application on one day.
 *
 * Written in batches by the usage sync worker and used as the only source of the
 * "daily screen time" number shown in the dashboard.
 */
@Entity(
    tableName = "usage_record",
    indices = [Index(value = ["packageName", "dateEpochDay"], unique = true)],
)
data class UsageRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val packageName: String,
    /** Days since the Unix epoch. */
    val dateEpochDay: Long,
    /** Total foreground time in milliseconds. */
    val foregroundMillis: Long = 0L,
    /** Time spent scrolling inside this application, in milliseconds. */
    val scrollMillis: Long = 0L,
    val updatedAt: Long = 0L,
)

/**
 * A recorded scroll burst. A burst is a group of scroll gestures that happen close to
 * each other; the burst duration is what the AntiScroll analyser compares against the
 * user's "maximum continuous scrolling" limit.
 */
@Entity(
    tableName = "scroll_event",
    indices = [Index(value = ["packageName", "timestamp"])],
)
data class ScrollEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val packageName: String,
    val timestamp: Long,
    /** Duration of the scroll burst this event belongs to, in milliseconds. */
    val burstDurationMillis: Long = 0L,
    /** Number of individual scroll gestures in the burst. */
    val gestureCount: Int = 1,
    /** True when the burst triggered an intervention. */
    val triggeredIntervention: Boolean = false,
)

/** A recorded block/intervention. Drives the "blocked Reels / Shorts" counters. */
@Entity(
    tableName = "block_event",
    indices = [Index(value = ["packageName", "timestamp"]), Index(value = ["kind"])],
)
data class BlockEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val packageName: String,
    /** Name of the [com.focusgate.core.model.BlockKind] that was blocked. */
    val kind: String,
    val timestamp: Long,
    /** Human readable reason, stored so statistics can be explained. */
    val reason: String = "",
)

/**
 * Pre-computed daily aggregate. The values are derived from [UsageRecordEntity],
 * [ScrollEventEntity] and [BlockEventEntity] - never hard-coded.
 */
@Entity(tableName = "daily_statistics")
data class DailyStatisticsEntity(
    /** Days since the Unix epoch. */
    @PrimaryKey val dateEpochDay: Long,
    val screenTimeMillis: Long = 0L,
    val blockedReels: Int = 0,
    val blockedShorts: Int = 0,
    val blockedWebsites: Int = 0,
    val scrollInterruptions: Int = 0,
    val breaksTaken: Int = 0,
    val distinctApps: Int = 0,
    val updatedAt: Long = 0L,
)

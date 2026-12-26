package com.focusgate.core.model

/** Daily aggregates derived from persisted usage, scroll and block records. */
data class DailyStatistics(
    /** Days since the Unix epoch. */
    val dateEpochDay: Long,
    val screenTimeMillis: Long = 0L,
    val blockedReels: Int = 0,
    val blockedShorts: Int = 0,
    val blockedWebsites: Int = 0,
    val scrollInterruptions: Int = 0,
    val breaksTaken: Int = 0,
    val distinctApps: Int = 0,
) {
    val screenTimeHours: Float get() = screenTimeMillis / 3_600_000f
}

/** Per-application usage inside a single day. */
data class AppUsage(
    val packageName: String,
    val dateEpochDay: Long,
    val foregroundMillis: Long,
    val scrollMillis: Long = 0L,
    val blockedCount: Int = 0,
)

/** A single recorded intervention, used to build the daily statistics. */
enum class BlockKind {
    REELS,
    SHORTS,
    FEED,
    EXPLORE,
    STORIES,
    COMMENTS,
    SCROLL,
    WEBSITE,
    APP,

    /** The user accepted a break suggestion - counted separately from interruptions. */
    BREAK,
}

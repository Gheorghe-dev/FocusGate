package com.focusgate.data.local.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/** A recorded focus session. */
@Entity(tableName = "focus_session")
data class FocusSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val startedAt: Long,
    val endedAt: Long? = null,
    val plannedDurationMinutes: Int = 30,
    /** Comma separated list of blocked package names. */
    val blockedPackages: Set<String> = emptySet(),
    val status: String = "ACTIVE",
    val interruptions: Int = 0,
    val note: String = "",
)

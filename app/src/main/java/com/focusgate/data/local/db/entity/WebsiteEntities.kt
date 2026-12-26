package com.focusgate.data.local.db.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** A domain the user asked FocusGate to block in the browser. */
@Entity(
    tableName = "blocked_website",
    indices = [Index(value = ["domain"], unique = true)],
)
data class BlockedWebsiteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val domain: String,
    val addedAt: Long = 0L,
)

/**
 * A domain that is always allowed, even when it would otherwise be matched by a
 * broad rule. Safe websites take precedence over blocked websites.
 */
@Entity(
    tableName = "safe_website",
    indices = [Index(value = ["domain"], unique = true)],
)
data class SafeWebsiteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val domain: String,
    val addedAt: Long = 0L,
)

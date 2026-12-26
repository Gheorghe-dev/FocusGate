package com.focusgate.data.local.db.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** What kind of pause attempt was made. */
enum class ChallengeType {
    /** The user tried to turn the whole protection off. */
    DISABLE_PROTECTION,

    /** The user tried to pause the protection service. */
    PAUSE_SERVICE,

    /** The user tried to stop a focus session early. */
    END_FOCUS_SESSION,
}

/**
 * A recorded pause / protection-disable attempt.
 *
 * The counter of unresolved attempts drives the Anti-Pause confirmation challenge.
 */
@Entity(
    tableName = "protection_challenge",
    indices = [Index(value = ["timestamp"])],
)
data class ProtectionChallengeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val type: String,
    val timestamp: Long,
    /** True when the user successfully completed the typed confirmation. */
    val resolved: Boolean = false,
    /** How many attempts had been made when this row was written. */
    val attemptNumber: Int = 0,
    /** True when the attempt was blocked by the cooldown window. */
    val blockedByCooldown: Boolean = false,
)

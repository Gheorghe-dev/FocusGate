package com.focusgate.data.local.db.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * A mindful message shown by the reminder system.
 *
 * A message with a non-null [packageName] is an application-specific message; a message
 * with a null [packageName] is a general rotating message.
 */
@Entity(
    tableName = "reminder_message",
    indices = [Index(value = ["packageName"])],
)
data class ReminderMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val text: String,
    val enabled: Boolean = true,
    /** Application this message is bound to, or null for a general message. */
    val packageName: String? = null,
    /** True when the user created the message (built-in messages can be disabled but not deleted). */
    val custom: Boolean = false,
    /** Category used to group messages in the UI. */
    val category: String = "GENERAL",
    val createdAt: Long = 0L,
    val lastShownAt: Long = 0L,
    val timesShown: Int = 0,
)

package com.focusgate.data.local.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * One row per supported application. Every application owns an independent row, so a
 * change to one application's switches can never affect another application's settings.
 */
@Entity(tableName = "app_configuration")
data class AppConfigurationEntity(
    @PrimaryKey val packageName: String,

    val enabled: Boolean = true,

    // Short-form video
    val hideReelsOnHome: Boolean = true,
    val blockReelsPlayer: Boolean = true,
    val blockShortsFeed: Boolean = true,
    val hideShortsShelf: Boolean = true,

    // Feeds
    val blockMainFeed: Boolean = false,
    val autoOpenDirectMessages: Boolean = false,
    val allowReelsInDirectMessages: Boolean = true,
    val feedRedirect: String = "HOME",
    val hideExploreFeed: Boolean = false,
    val keepSearchFunctional: Boolean = true,

    // Engagement traps
    val blockPostComments: Boolean = false,
    val blockStories: Boolean = false,

    // Reddit / LinkedIn
    val hideDistractingContent: Boolean = false,
    val preventEndlessScrolling: Boolean = false,
    val preserveMessaging: Boolean = true,
    val preserveJobSearch: Boolean = true,
    val preserveNotifications: Boolean = true,

    val detectorVersion: Int = 1,
    val detectorVerified: Boolean = false,
    val updatedAt: Long = 0L,
)

package com.focusgate.data.local.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Structured user preferences that must stay internally consistent (they are updated
 * together and read by the blocking engine on every accessibility event).
 *
 * Simple UI-level preferences (theme, language, haptics, sound) live in DataStore;
 * everything that changes blocking behaviour lives here so that it is persisted
 * transactionally.
 */
@Entity(tableName = "user_preferences")
data class UserPreferencesEntity(
    @PrimaryKey val id: Int = SINGLETON_ID,

    // ---- Global protection -------------------------------------------------------
    /** Master switch for the whole FocusGate protection system. */
    val protectionEnabled: Boolean = true,
    /** Master switch for the "Block Reels/Shorts" feature group. */
    val blockShortFormEnabled: Boolean = true,

    // ---- Anti-Pause Protection ---------------------------------------------------
    val antiPauseEnabled: Boolean = true,
    /** Number of pause/disable attempts before the confirmation challenge appears. */
    val antiPauseThreshold: Int = 3,
    /** The sentence the user must type to disable protection. */
    val antiPauseSentence: String = "I choose to stop protecting myself",
    /** Message shown while the challenge is active. */
    val antiPauseMessage: String = "You have paused protection several times. Type the sentence to continue.",
    /** Cooldown before protection may be disabled again, in minutes. */
    val antiPauseCooldownMinutes: Int = 10,

    // ---- AntiScroll thresholds ---------------------------------------------------
    val maxContinuousScrollMinutes: Int = 5,
    val maxDailyUsageMinutes: Int = 120,
    val breakIntervalMinutes: Int = 30,
    val warningThresholdPercent: Int = 80,
    val interventionIntensity: String = "BALANCED",
    val cooldownMinutes: Int = 15,
    val prolongedScrollWarningMinutes: Int = 3,
    val monitoredPackages: Set<String> = emptySet(),

    // ---- Reminders ---------------------------------------------------------------
    val remindersEnabled: Boolean = true,
    val reminderFrequencyMinutes: Int = 60,

    // ---- Security ----------------------------------------------------------------
    val securityEnabled: Boolean = false,
    val requireAuthToDisableProtection: Boolean = true,
    val requireAuthForCriticalSettings: Boolean = false,

    // ---- Intervention behaviour --------------------------------------------------
    /** Show the overlay as soon as a blocked section is detected. */
    val showOverlayOnBlock: Boolean = true,
    /** Automatically redirect the user instead of only showing the overlay. */
    val autoRedirect: Boolean = true,
    /** Show the break reminder inside FocusGate as well as over other apps. */
    val breakRemindersEnabled: Boolean = true,

    // ---- Website & adult blocking ------------------------------------------------
    /** Block known pornographic and adult websites in supported browsers. */
    val blockAdultWebsites: Boolean = false,

    val updatedAt: Long = 0L,
) {
    companion object {
        const val SINGLETON_ID = 0
    }
}

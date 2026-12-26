package com.focusgate.data.local.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.focusgate.core.model.ThemeMode
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/** Interface-level preferences that are not part of the blocking policy. */
data class UiPreferences(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val dynamicColor: Boolean = false,
    /** "system", "en" or a BCP-47 tag. */
    val language: String = "system",
    val hapticsEnabled: Boolean = true,
    val soundEnabled: Boolean = false,
    val notificationsEnabled: Boolean = true,
    val onboardingCompleted: Boolean = false,
    val reviewUrl: String = "",
    val feedbackUrl: String = "",
    val supportEmail: String = "",
    val lastReminderAt: Long = 0L,
    val lastUsageSyncAt: Long = 0L,
)

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "focusgate_prefs")

/**
 * DataStore-backed store for simple, flat preferences.
 *
 * The structured blocking policy lives in Room; this store keeps the flat UI-level
 * preferences that do not need transactional guarantees.
 */
@Singleton
class UserPreferencesStore @Inject constructor(
    @ApplicationContext private val context: Context,
) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val LANGUAGE = stringPreferencesKey("language")
        val HAPTICS = booleanPreferencesKey("haptics_enabled")
        val SOUND = booleanPreferencesKey("sound_enabled")
        val NOTIFICATIONS = booleanPreferencesKey("notifications_enabled")
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_completed")
        val REVIEW_URL = stringPreferencesKey("review_url")
        val FEEDBACK_URL = stringPreferencesKey("feedback_url")
        val SUPPORT_EMAIL = stringPreferencesKey("support_email")
        val LAST_REMINDER = longPreferencesKey("last_reminder_at")
        val LAST_USAGE_SYNC = longPreferencesKey("last_usage_sync_at")
    }

    val preferences: Flow<UiPreferences> = context.dataStore.data
        .catch { throwable ->
            // A corrupted preferences file must not crash the app - fall back to defaults.
            if (throwable is IOException) emit(androidx.datastore.preferences.core.emptyPreferences()) else throw throwable
        }
        .map { prefs ->
            UiPreferences(
                themeMode = runCatching { ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: ThemeMode.DARK.name) }
                    .getOrDefault(ThemeMode.DARK),
                dynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: false,
                language = prefs[Keys.LANGUAGE] ?: "system",
                hapticsEnabled = prefs[Keys.HAPTICS] ?: true,
                soundEnabled = prefs[Keys.SOUND] ?: false,
                notificationsEnabled = prefs[Keys.NOTIFICATIONS] ?: true,
                onboardingCompleted = prefs[Keys.ONBOARDING_DONE] ?: false,
                reviewUrl = prefs[Keys.REVIEW_URL].orEmpty(),
                feedbackUrl = prefs[Keys.FEEDBACK_URL].orEmpty(),
                supportEmail = prefs[Keys.SUPPORT_EMAIL].orEmpty(),
                lastReminderAt = prefs[Keys.LAST_REMINDER] ?: 0L,
                lastUsageSyncAt = prefs[Keys.LAST_USAGE_SYNC] ?: 0L,
            )
        }

    suspend fun setThemeMode(mode: ThemeMode) = edit { it[Keys.THEME_MODE] = mode.name }

    suspend fun setDynamicColor(enabled: Boolean) = edit { it[Keys.DYNAMIC_COLOR] = enabled }

    suspend fun setLanguage(language: String) = edit { it[Keys.LANGUAGE] = language }

    suspend fun setHaptics(enabled: Boolean) = edit { it[Keys.HAPTICS] = enabled }

    suspend fun setSound(enabled: Boolean) = edit { it[Keys.SOUND] = enabled }

    suspend fun setNotifications(enabled: Boolean) = edit { it[Keys.NOTIFICATIONS] = enabled }

    suspend fun setOnboardingCompleted(completed: Boolean) = edit { it[Keys.ONBOARDING_DONE] = completed }

    suspend fun setReviewUrl(url: String) = edit { it[Keys.REVIEW_URL] = url }

    suspend fun setFeedbackUrl(url: String) = edit { it[Keys.FEEDBACK_URL] = url }

    suspend fun setSupportEmail(email: String) = edit { it[Keys.SUPPORT_EMAIL] = email }

    suspend fun setLastReminderAt(timestamp: Long) = edit { it[Keys.LAST_REMINDER] = timestamp }

    suspend fun setLastUsageSyncAt(timestamp: Long) = edit { it[Keys.LAST_USAGE_SYNC] = timestamp }

    private suspend fun edit(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.dataStore.edit(block)
    }
}

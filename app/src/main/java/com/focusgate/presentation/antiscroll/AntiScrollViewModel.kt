package com.focusgate.presentation.antiscroll

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.focusgate.core.model.AntiScrollConfig
import com.focusgate.core.model.AppConfiguration
import com.focusgate.core.model.DailyStatistics
import com.focusgate.core.model.FocusSession
import com.focusgate.core.model.InterventionIntensity
import com.focusgate.core.model.SupportedApp
import com.focusgate.data.local.db.entity.UserPreferencesEntity
import com.focusgate.data.repository.FocusRepository
import com.focusgate.data.repository.ProtectionRepository
import com.focusgate.data.repository.UsageRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Everything the AntiScroll screen renders.
 *
 * Every value in here comes from a repository - there are no hard coded counters,
 * thresholds or application lists.
 */
data class AntiScrollUiState(
    /** True until the first repository emission has been received. */
    val isLoading: Boolean = true,
    /** The persisted AntiScroll configuration. */
    val config: AntiScrollConfig = AntiScrollConfig(),
    /** In-app break reminders (`UserPreferencesEntity.breakRemindersEnabled`). */
    val breakRemindersEnabled: Boolean = false,
    /** The applications the user may pick for monitoring. */
    val knownApps: List<SupportedApp> = emptyList(),
    /** Packages that are enabled in the application rules - blocked during a session. */
    val enabledPackages: Set<String> = emptySet(),
    /** The running focus session, if there is one. */
    val activeSession: FocusSession? = null,
    /** The most recent finished focus sessions, newest first. */
    val recentSessions: List<FocusSession> = emptyList(),
    /** Live figures for today. */
    val todayStatistics: DailyStatistics? = null,
    /** Current wall clock, used for the session countdown. */
    val now: Long = 0L,
    /** Message of the last failed write, if any. */
    val errorMessage: String? = null,
)

/**
 * Owns the AntiScroll screen.
 *
 * Reads come from [ProtectionRepository], [FocusRepository] and [UsageRepository];
 * writes always go back through the matching repository so that the blocking engine
 * sees exactly the same values the user sees on the screen.
 */
@HiltViewModel
class AntiScrollViewModel @Inject constructor(
    private val protectionRepository: ProtectionRepository,
    private val focusRepository: FocusRepository,
    private val usageRepository: UsageRepository,
) : ViewModel() {

    /** Message of the last failed write. */
    private val actionError = MutableStateFlow<String?>(null)

    /** One second ticker so that the session countdown stays live. */
    private val ticker: Flow<Long> = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(1_000L)
        }
    }

    private val configFlow: Flow<ConfigData> = combine(
        protectionRepository.antiScrollConfig(),
        protectionRepository.preferences,
        protectionRepository.appConfigurations,
    ) { config, preferences, appConfigurations ->
        ConfigData(config, preferences, appConfigurations)
    }

    private val sessionFlow: Flow<SessionData> = combine(
        focusRepository.activeSession,
        focusRepository.sessions,
        usageRepository.observeTodayStatistics(),
        actionError,
    ) { activeSession, sessions, statistics, error ->
        SessionData(activeSession, sessions, statistics, error)
    }

    /**
     * The single state the screen renders from.
     */
    val uiState: StateFlow<AntiScrollUiState> = combine(
        configFlow,
        sessionFlow,
        ticker,
    ) { config, session, now ->
        AntiScrollUiState(
            isLoading = false,
            config = config.config,
            breakRemindersEnabled = config.preferences.breakRemindersEnabled,
            knownApps = config.appConfigurations.toKnownApps(),
            enabledPackages = config.appConfigurations
                .filter { it.enabled }
                .map { it.packageName }
                .toSet(),
            activeSession = session.activeSession,
            recentSessions = session.sessions
                .filter { it.id != session.activeSession?.id }
                .take(RECENT_SESSION_LIMIT),
            todayStatistics = session.statistics,
            now = now,
            errorMessage = session.error,
        )
    }
        .catch { throwable ->
            emit(
                AntiScrollUiState(
                    isLoading = false,
                    errorMessage = throwable.message ?: "The AntiScroll data could not be loaded.",
                ),
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = AntiScrollUiState(),
        )

    // ------------------------------------------------------------------- limits

    fun setMaxContinuousScrollMinutes(value: Int) = updateConfig {
        it.copy(maxContinuousScrollMinutes = value)
    }

    fun setMaxDailyUsageMinutes(value: Int) = updateConfig {
        it.copy(maxDailyUsageMinutes = value)
    }

    fun setBreakIntervalMinutes(value: Int) = updateConfig {
        it.copy(breakIntervalMinutes = value)
    }

    fun setWarningThresholdPercent(value: Int) = updateConfig {
        it.copy(warningThresholdPercent = value)
    }

    fun setCooldownMinutes(value: Int) = updateConfig {
        it.copy(cooldownMinutes = value)
    }

    fun setProlongedScrollWarningMinutes(value: Int) = updateConfig {
        it.copy(prolongedScrollWarningMinutes = value)
    }

    fun setInterventionIntensity(intensity: InterventionIntensity) = updateConfig {
        it.copy(interventionIntensity = intensity)
    }

    /** Adds or removes one package from the monitored applications. */
    fun setPackageMonitored(packageName: String, monitored: Boolean) = updateConfig { config ->
        val packages = config.monitoredPackages
        config.copy(
            monitoredPackages = if (monitored) packages + packageName else packages - packageName,
        )
    }

    /** System notification reminders (`AntiScrollConfig.remindersEnabled`). */
    fun setNotificationRemindersEnabled(enabled: Boolean) = updateConfig {
        it.copy(remindersEnabled = enabled)
    }

    /** In-app break reminders (`UserPreferencesEntity.breakRemindersEnabled`). */
    fun setBreakRemindersEnabled(enabled: Boolean) {
        viewModelScope.launch {
            try {
                protectionRepository.updatePreferences { preferences ->
                    preferences.copy(breakRemindersEnabled = enabled)
                }
                actionError.value = null
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                actionError.value = error.message ?: "The reminder setting could not be saved."
            }
        }
    }

    // ----------------------------------------------------------- focus sessions

    /**
     * Starts a focus session. Every application that is enabled in the application
     * rules is blocked for the duration of the session.
     */
    fun startSession(durationMinutes: Int, note: String) {
        viewModelScope.launch {
            try {
                val blockedPackages = protectionRepository.appConfigurations.first()
                    .filter { it.enabled }
                    .map { it.packageName }
                    .toSet()
                focusRepository.startSession(durationMinutes, blockedPackages, note.trim())
                actionError.value = null
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                actionError.value = error.message ?: "The focus session could not be started."
            }
        }
    }

    fun endSession(id: Long) {
        viewModelScope.launch {
            try {
                focusRepository.endSession(id)
                actionError.value = null
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                actionError.value = error.message ?: "The focus session could not be ended."
            }
        }
    }

    fun deleteSession(id: Long) {
        viewModelScope.launch {
            try {
                focusRepository.deleteSession(id)
                actionError.value = null
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                actionError.value = error.message ?: "The focus session could not be deleted."
            }
        }
    }

    // ------------------------------------------------------------------ helpers

    private fun updateConfig(transform: (AntiScrollConfig) -> AntiScrollConfig) {
        viewModelScope.launch {
            try {
                protectionRepository.updateAntiScroll(transform)
                actionError.value = null
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                actionError.value = error.message ?: "The AntiScroll setting could not be saved."
            }
        }
    }

    private companion object {
        /** How many finished sessions are listed on the screen. */
        const val RECENT_SESSION_LIMIT = 10
    }
}

/**
 * The applications FocusGate already knows about.
 *
 * The primary source is the persisted application configuration. When no row exists
 * yet - the defaults are created lazily by the protection engine - the known
 * applications of the domain model are used instead, so the picker is never empty.
 */
private fun List<AppConfiguration>.toKnownApps(): List<SupportedApp> {
    val configured = mapNotNull { it.app }.distinctBy { it.packageName }
    if (configured.isEmpty()) return SupportedApp.entries.toList()
    return configured.sortedBy { it.displayName }
}

private data class ConfigData(
    val config: AntiScrollConfig,
    val preferences: UserPreferencesEntity,
    val appConfigurations: List<AppConfiguration>,
)

private data class SessionData(
    val activeSession: FocusSession?,
    val sessions: List<FocusSession>,
    val statistics: DailyStatistics,
    val error: String?,
)

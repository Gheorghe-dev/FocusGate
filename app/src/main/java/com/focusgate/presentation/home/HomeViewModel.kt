package com.focusgate.presentation.home

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.focusgate.core.model.AppConfiguration
import com.focusgate.core.model.AppUsage
import com.focusgate.core.model.DailyStatistics
import com.focusgate.core.model.FocusSession
import com.focusgate.core.model.FocusSessionStatus
import com.focusgate.core.model.SupportedApp
import com.focusgate.core.model.VerificationStatus
import com.focusgate.core.permission.PermissionChecker
import com.focusgate.core.state.FocusGateServiceState
import com.focusgate.core.state.ServiceState
import com.focusgate.data.local.db.entity.ChallengeType
import com.focusgate.data.local.db.entity.ReminderMessageEntity
import com.focusgate.data.local.db.entity.UserPreferencesEntity
import com.focusgate.data.repository.FocusRepository
import com.focusgate.data.repository.ProtectionRepository
import com.focusgate.data.repository.ReminderRepository
import com.focusgate.data.repository.SecurityRepository
import com.focusgate.data.repository.UsageRepository
import com.focusgate.data.repository.WebsiteRepository
import com.focusgate.domain.challenge.ChallengeRequirement
import com.focusgate.domain.challenge.ProtectionGuard
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** One protected application as it is rendered on the dashboard. */
data class ProtectedAppUi(
    val packageName: String,
    val displayName: String,
    /** True when the user enabled FocusGate for this application. */
    val enabled: Boolean,
    /** Verification status of the detector for this application. */
    val verification: VerificationStatus,
    /** True when the application is actually installed on this device. */
    val installed: Boolean,
)

/** One application's usage of today. */
data class AppUsageUi(
    val packageName: String,
    val displayName: String,
    val foregroundMillis: Long,
)

/** The runtime permission snapshot the dashboard renders. */
data class PermissionSnapshot(
    val accessibilityGranted: Boolean = false,
    val overlayGranted: Boolean = false,
    val usageAccessGranted: Boolean = false,
)

/**
 * Everything the home dashboard renders.
 *
 * Every value is derived from a repository flow - nothing here is hard-coded.
 */
data class HomeUiState(
    /** True until the first database emission arrived. */
    val isLoading: Boolean = true,
    /** The persisted master switch of the protection system. */
    val protectionEnabled: Boolean = false,
    /** True while the accessibility service is connected. */
    val serviceConnected: Boolean = false,
    /** True while the service is connected *and* the protection is switched on. */
    val serviceProtectionActive: Boolean = false,
    val permissions: PermissionSnapshot = PermissionSnapshot(),
    val protectedApps: List<ProtectedAppUi> = emptyList(),
    /** Today's live statistics, or null while they are still loading. */
    val statistics: DailyStatistics? = null,
    /** The most used applications of today, most used first. */
    val todayUsage: List<AppUsageUi> = emptyList(),
    /** The running focus session, if any. */
    val activeSession: FocusSession? = null,
    /** A session row that is still marked active although its time is over. */
    val staleSession: FocusSession? = null,
    val sessionRemainingMillis: Long = 0L,
    val sessionProgress: Float = 0f,
    /** The currently shown mindful message, rotated every 30 seconds. */
    val motivationalMessage: String? = null,
    /** Configured break interval, in minutes. */
    val breakIntervalMinutes: Int = 30,
    /** Duration the user picked for the next focus session, in minutes. */
    val selectedDurationMinutes: Int = 30,
    /** Number of custom blocked domains configured. */
    val blockedWebsitesCount: Int = 0,
    /** True when the offline adult/porn website filter is enabled. */
    val blockAdultWebsites: Boolean = false,
)

/** Pending PIN verification dialog on Home. */
sealed interface HomePinAction {
    data object DisableProtection : HomePinAction
    data object DisableAdultFilter : HomePinAction
}

/** UI state for the PIN prompt shown from Home. */
data class HomePinPrompt(
    val title: String,
    val message: String,
    val error: String? = null,
    val action: HomePinAction,
)

/**
 * Drives the home dashboard.
 *
 * The view model only reads and writes through the repositories - it never keeps its own
 * copy of a statistic, of a permission or of a configuration.
 */
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val protectionRepository: ProtectionRepository,
    private val usageRepository: UsageRepository,
    private val focusRepository: FocusRepository,
    private val reminderRepository: ReminderRepository,
    private val websiteRepository: WebsiteRepository,
    private val securityRepository: SecurityRepository,
    private val permissionChecker: PermissionChecker,
    private val serviceState: FocusGateServiceState,
    private val protectionGuard: ProtectionGuard,
    @ApplicationContext private val context: Context,
) : ViewModel() {

    private val _permissions = MutableStateFlow(PermissionSnapshot())
    private val _selectedDurationMinutes = MutableStateFlow(30)

    /** Non-null while the Anti-Pause confirmation dialog has to be shown. */
    private val _challengeRequirement = MutableStateFlow<ChallengeRequirement?>(null)
    val challengeRequirement: StateFlow<ChallengeRequirement?> = _challengeRequirement.asStateFlow()

    /** Non-null while a PIN/password verification dialog is shown. */
    private val _pinPrompt = MutableStateFlow<HomePinPrompt?>(null)
    val pinPrompt: StateFlow<HomePinPrompt?> = _pinPrompt.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 4)

    /** One-off messages for the snackbar. */
    val events: SharedFlow<String> = _events.asSharedFlow()

    /** Ticks once per second so that a running session can count down. */
    private val sessionTicker: Flow<Long> = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(SESSION_TICK_MILLIS)
        }
    }

    /** Rotation counter for the mindful message. */
    private val rotationIndex: StateFlow<Long> = flow {
        var index = 0L
        while (true) {
            emit(index)
            index += 1L
            delay(MESSAGE_ROTATION_MILLIS)
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, 0L)

    private val protectedApps: Flow<List<ProtectedAppUi>> =
        protectionRepository.appConfigurations.map { configurations ->
            configurations
                .sortedBy { configuration ->
                    val index = SupportedApp.entries.indexOfFirst { entry ->
                        entry.packageName == configuration.packageName
                    }
                    if (index >= 0) index else Int.MAX_VALUE
                }
                .map { configuration -> configuration.toUi() }
        }

    private val todayUsage: Flow<List<AppUsageUi>> =
        usageRepository.observeTodayUsage().map { usages ->
            usages
                .sortedByDescending { usage -> usage.foregroundMillis }
                .take(TOP_USAGE_COUNT)
                .map { usage -> usage.toUi() }
        }

    private val preferencesAndApps: Flow<Pair<UserPreferencesEntity, List<ProtectedAppUi>>> =
        combine(protectionRepository.preferences, protectedApps) { preferences, apps ->
            preferences to apps
        }

    private val statisticsAndUsage: Flow<Pair<DailyStatistics, List<AppUsageUi>>> =
        combine(usageRepository.observeTodayStatistics(), todayUsage) { statistics, usages ->
            statistics to usages
        }

    private val sessionAndNow: Flow<Triple<FocusSession?, Long, Int>> =
        combine(focusRepository.activeSession, sessionTicker, _selectedDurationMinutes) { session, now, duration ->
            Triple(session, now, duration)
        }

    private val messagesAndIndex: Flow<Pair<List<ReminderMessageEntity>, Long>> =
        combine(reminderRepository.messages, rotationIndex) { messages, index ->
            messages to index
        }

    private val serviceAndPermissions: Flow<Triple<ServiceState, PermissionSnapshot, Int>> =
        combine(
            serviceState.state,
            _permissions,
            websiteRepository.blocked.map { it.size },
        ) { service, permissions, blockedCount ->
            Triple(service, permissions, blockedCount)
        }

    /** The single state the dashboard renders from. */
    val uiState: StateFlow<HomeUiState> = combine(
        preferencesAndApps,
        statisticsAndUsage,
        sessionAndNow,
        messagesAndIndex,
        serviceAndPermissions,
    ) { preferencesAndAppsValue, statisticsAndUsageValue, sessionAndNowValue, messagesAndIndexValue, serviceAndPermissionsValue ->
        val (preferences, apps) = preferencesAndAppsValue
        val (statistics, usages) = statisticsAndUsageValue
        val (session, now, duration) = sessionAndNowValue
        val (reminderMessages, index) = messagesAndIndexValue
        val (service, permissions, blockedCount) = serviceAndPermissionsValue

        val running = session?.takeIf { it.isActive(now) }
        val generalMessages = reminderMessages.filter { it.enabled && it.packageName == null }
        val message = if (generalMessages.isEmpty()) {
            null
        } else {
            generalMessages[(index % generalMessages.size).toInt()].text
        }

        HomeUiState(
            isLoading = false,
            protectionEnabled = preferences.protectionEnabled,
            serviceConnected = service.connected,
            serviceProtectionActive = service.connected && service.protectionEnabled,
            permissions = permissions,
            protectedApps = apps,
            statistics = statistics,
            todayUsage = usages,
            activeSession = running,
            staleSession = session?.takeIf { !it.isActive(now) },
            sessionRemainingMillis = running?.remainingMillis(now) ?: 0L,
            sessionProgress = running?.progress(now) ?: 0f,
            motivationalMessage = message,
            breakIntervalMinutes = preferences.breakIntervalMinutes,
            selectedDurationMinutes = duration,
            blockedWebsitesCount = blockedCount,
            blockAdultWebsites = preferences.blockAdultWebsites,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = HomeUiState(),
    )

    init {
        viewModelScope.launch { protectionRepository.ensureDefaults() }
        viewModelScope.launch { reminderRepository.ensureDefaults() }
        refreshPermissions()
    }

    // ------------------------------------------------------------- permissions

    /** Re-reads the runtime permissions; called when the screen comes back to the front. */
    fun refreshPermissions() {
        _permissions.value = PermissionSnapshot(
            accessibilityGranted = permissionChecker.isAccessibilityServiceEnabled(),
            overlayGranted = permissionChecker.isOverlayPermissionGranted(),
            usageAccessGranted = permissionChecker.isUsageAccessGranted(),
        )
    }

    fun openAccessibilitySettings() = launchSettings(permissionChecker.accessibilitySettingsIntent())

    fun openOverlaySettings() = launchSettings(permissionChecker.overlaySettingsIntent())

    fun openUsageAccessSettings() = launchSettings(permissionChecker.usageAccessSettingsIntent())

    private fun launchSettings(intent: Intent) {
        try {
            context.startActivity(intent)
        } catch (error: Exception) {
            _events.tryEmit("Could not open the system settings screen")
        }
    }

    // -------------------------------------------------------------- protection

    /**
     * Persists the master protection switch.
     *
     * Switching the protection *off* goes through the Anti-Pause protection: after a
     * configurable number of attempts the user has to type the confirmation sentence
     * before the protection is really disabled.
     */
    fun setProtectionEnabled(enabled: Boolean) {
        viewModelScope.launch {
            if (!enabled) {
                val prefs = protectionRepository.currentPreferences()
                if (prefs.securityEnabled && prefs.requireAuthToDisableProtection && securityRepository.hasCredential()) {
                    _pinPrompt.value = HomePinPrompt(
                        title = "Confirm to pause protection",
                        message = "Enter your PIN or password before disabling FocusGate protection.",
                        action = HomePinAction.DisableProtection,
                    )
                    return@launch
                }
                proceedToDisableProtection()
                return@launch
            }
            protectionRepository.updatePreferences { preferences ->
                preferences.copy(protectionEnabled = true)
            }
            serviceState.setProtectionEnabled(true)
            _events.tryEmit("Protection enabled")
        }
    }

    /** Toggles the offline adult/porn website filter. */
    fun setBlockAdultWebsites(enabled: Boolean) {
        viewModelScope.launch {
            if (!enabled) {
                val prefs = protectionRepository.currentPreferences()
                if (prefs.securityEnabled && prefs.requireAuthForCriticalSettings && securityRepository.hasCredential()) {
                    _pinPrompt.value = HomePinPrompt(
                        title = "Confirm to disable adult filter",
                        message = "Enter your PIN or password to turn off porn & adult website blocking.",
                        action = HomePinAction.DisableAdultFilter,
                    )
                    return@launch
                }
            }
            protectionRepository.updatePreferences { it.copy(blockAdultWebsites = enabled) }
            _events.tryEmit(
                if (enabled) "Porn & adult website blocking enabled" else "Porn & adult website blocking disabled",
            )
        }
    }

    fun confirmPin(secret: String) {
        val current = _pinPrompt.value ?: return
        viewModelScope.launch {
            if (!securityRepository.verify(secret)) {
                _pinPrompt.value = current.copy(error = "Incorrect PIN or password.")
                return@launch
            }
            _pinPrompt.value = null
            when (current.action) {
                HomePinAction.DisableProtection -> proceedToDisableProtection()
                HomePinAction.DisableAdultFilter -> {
                    protectionRepository.updatePreferences { it.copy(blockAdultWebsites = false) }
                    _events.tryEmit("Porn & adult website blocking disabled")
                }
            }
        }
    }

    fun dismissPinPrompt() {
        _pinPrompt.value = null
    }

    private suspend fun proceedToDisableProtection() {
        val requirement = protectionGuard.request(ChallengeType.DISABLE_PROTECTION)
        if (requirement != null) {
            _challengeRequirement.value = requirement
            _events.tryEmit("Confirm before you pause the protection")
            return
        }
        protectionRepository.updatePreferences { preferences ->
            preferences.copy(protectionEnabled = false)
        }
        serviceState.setProtectionEnabled(false)
        _events.tryEmit("Protection disabled")
    }

    /** The user typed the confirmation sentence: the protection may be disabled now. */
    fun confirmChallenge(typed: String) {
        val requirement = _challengeRequirement.value ?: return
        viewModelScope.launch {
            if (!protectionGuard.matches(typed, requirement.sentence)) {
                _events.tryEmit("The sentence does not match")
                return@launch
            }
            protectionGuard.confirm()
            _challengeRequirement.value = null
            protectionRepository.updatePreferences { preferences ->
                preferences.copy(protectionEnabled = false)
            }
            serviceState.setProtectionEnabled(false)
            _events.tryEmit("Protection disabled")
        }
    }

    /** The user cancelled the confirmation: the protection stays on. */
    fun dismissChallenge() {
        _challengeRequirement.value = null
    }

    // ----------------------------------------------------------- focus session

    /** Picks the duration of the next focus session. */
    fun selectDuration(minutes: Int) {
        _selectedDurationMinutes.value = minutes
    }

    /**
     * Starts a focus session that blocks every application the user enabled in the
     * AntiReels section.
     */
    fun startFocusSession() {
        viewModelScope.launch {
            val duration = _selectedDurationMinutes.value
            val existing = focusRepository.currentActiveSession()
            if (existing != null && existing.isActive(System.currentTimeMillis())) {
                _events.tryEmit("A focus session is already running")
                return@launch
            }
            if (existing != null) {
                // The previous session ran out but was never closed - close it first.
                focusRepository.endSession(existing.id, FocusSessionStatus.CANCELLED)
            }
            val blockedPackages = protectionRepository.appConfigurations.first()
                .filter { configuration -> configuration.enabled }
                .map { configuration -> configuration.packageName }
                .toSet()
            focusRepository.startSession(
                durationMinutes = duration,
                blockedPackages = blockedPackages,
                note = "Focus session started from Home",
            )
            _events.tryEmit("Focus session started for $duration minutes")
        }
    }

    /** Ends the running focus session. */
    fun endFocusSession() {
        viewModelScope.launch {
            val session = focusRepository.currentActiveSession() ?: return@launch
            focusRepository.endSession(session.id, FocusSessionStatus.COMPLETED)
            _events.tryEmit("Focus session ended")
        }
    }

    // ------------------------------------------------------------------ breaks

    /** Records that the user took a break. */
    fun recordBreakTaken() {
        viewModelScope.launch {
            usageRepository.recordBreakTaken()
            _events.tryEmit("Break recorded - good job")
        }
    }

    // ----------------------------------------------------------------- mapping

    private fun AppConfiguration.toUi(): ProtectedAppUi {
        val app = SupportedApp.fromPackageName(packageName)
        return ProtectedAppUi(
            packageName = packageName,
            displayName = app?.displayName ?: appLabel(packageName),
            enabled = enabled,
            verification = app?.verification ?: VerificationStatus.NOT_IMPLEMENTED,
            installed = isInstalled(packageName),
        )
    }

    private fun AppUsage.toUi(): AppUsageUi = AppUsageUi(
        packageName = packageName,
        displayName = SupportedApp.fromPackageName(packageName)?.displayName ?: appLabel(packageName),
        foregroundMillis = foregroundMillis,
    )

    /** True when the package is present on this device. */
    private fun isInstalled(packageName: String): Boolean = try {
        packageInfo(packageName)
        true
    } catch (error: PackageManager.NameNotFoundException) {
        false
    } catch (error: Exception) {
        false
    }

    /** The label the system shows for an installed application, or the package name. */
    private fun appLabel(packageName: String): String = try {
        val manager = context.packageManager
        val info = packageInfo(packageName)
        val applicationInfo = info.applicationInfo
        if (applicationInfo == null) {
            packageName
        } else {
            manager.getApplicationLabel(applicationInfo).toString().ifBlank { packageName }
        }
    } catch (error: Exception) {
        packageName
    }

    @Suppress("DEPRECATION")
    private fun packageInfo(packageName: String): android.content.pm.PackageInfo {
        val manager = context.packageManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            manager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0L))
        } else {
            manager.getPackageInfo(packageName, 0)
        }
    }

    private companion object {
        const val SESSION_TICK_MILLIS = 1_000L
        const val MESSAGE_ROTATION_MILLIS = 30_000L
        const val STOP_TIMEOUT_MILLIS = 5_000L
        const val TOP_USAGE_COUNT = 5
    }
}

package com.focusgate.presentation.settings

import android.content.Intent
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.focusgate.core.model.ThemeMode
import com.focusgate.core.permission.PermissionChecker
import com.focusgate.data.local.db.entity.ChallengeType
import com.focusgate.data.local.prefs.UiPreferences
import com.focusgate.data.local.prefs.UserPreferencesStore
import com.focusgate.data.repository.ProtectionRepository
import com.focusgate.domain.challenge.ChallengeRequirement
import com.focusgate.domain.challenge.ProtectionGuard
import com.focusgate.presentation.components.ChallengeDialog
import com.focusgate.presentation.components.InfoBanner
import com.focusgate.presentation.components.PermissionCard
import com.focusgate.presentation.components.SwitchRow
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** The languages the user can choose from. */
private data class LanguageOption(val value: String, val label: String)

private val LANGUAGE_OPTIONS = listOf(
    LanguageOption("system", "System"),
    LanguageOption("en", "English"),
    LanguageOption("ro", "Romanian"),
)

/** State of the general settings screen. */
data class SettingsGeneralUiState(
    val loading: Boolean = true,
    val protectionEnabled: Boolean = false,
    val accessibilityEnabled: Boolean = false,
    val preferences: UiPreferences = UiPreferences(),
)

@HiltViewModel
class SettingsGeneralViewModel @Inject constructor(
    private val protectionRepository: ProtectionRepository,
    private val preferencesStore: UserPreferencesStore,
    private val permissionChecker: PermissionChecker,
    private val protectionGuard: ProtectionGuard,
) : ViewModel() {

    private val accessibilityEnabled = MutableStateFlow(permissionChecker.isAccessibilityServiceEnabled())

    /** Non-null while the Anti-Pause confirmation dialog has to be shown. */
    private val _challengeRequirement = MutableStateFlow<ChallengeRequirement?>(null)
    val challengeRequirement: StateFlow<ChallengeRequirement?> = _challengeRequirement.asStateFlow()

    val uiState: StateFlow<SettingsGeneralUiState> = combine(
        protectionRepository.preferences,
        preferencesStore.preferences,
        accessibilityEnabled,
    ) { protection, ui, accessibility ->
        SettingsGeneralUiState(
            loading = false,
            protectionEnabled = protection.protectionEnabled,
            accessibilityEnabled = accessibility,
            preferences = ui,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsGeneralUiState(),
    )

    fun refreshPermissionStates() {
        accessibilityEnabled.value = permissionChecker.isAccessibilityServiceEnabled()
    }

    /**
     * Persists the protection master switch.
     *
     * Switching it off goes through the Anti-Pause protection: after a configurable
     * number of attempts the confirmation sentence has to be typed first.
     */
    fun setProtectionEnabled(enabled: Boolean) = viewModelScope.launch {
        if (!enabled) {
            val requirement = protectionGuard.request(ChallengeType.DISABLE_PROTECTION)
            if (requirement != null) {
                _challengeRequirement.value = requirement
                return@launch
            }
        }
        protectionRepository.updatePreferences { it.copy(protectionEnabled = enabled) }
    }

    /** The user typed the confirmation sentence: the protection may be disabled now. */
    fun confirmChallenge(typed: String) = viewModelScope.launch {
        val requirement = _challengeRequirement.value ?: return@launch
        if (!protectionGuard.matches(typed, requirement.sentence)) return@launch
        protectionGuard.confirm()
        _challengeRequirement.value = null
        protectionRepository.updatePreferences { it.copy(protectionEnabled = false) }
    }

    /** The user cancelled the confirmation: the protection stays on. */
    fun dismissChallenge() {
        _challengeRequirement.value = null
    }

    fun setNotificationsEnabled(enabled: Boolean) = viewModelScope.launch {
        preferencesStore.setNotifications(enabled)
    }

    fun setLanguage(language: String) = viewModelScope.launch {
        preferencesStore.setLanguage(language)
    }

    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch {
        preferencesStore.setThemeMode(mode)
    }

    fun setHapticsEnabled(enabled: Boolean) = viewModelScope.launch {
        preferencesStore.setHaptics(enabled)
    }

    fun setSoundEnabled(enabled: Boolean) = viewModelScope.launch {
        preferencesStore.setSound(enabled)
    }

    fun setDynamicColorEnabled(enabled: Boolean) = viewModelScope.launch {
        preferencesStore.setDynamicColor(enabled)
    }

    /** The intent that opens the system page where the service is switched on. */
    fun accessibilitySettingsIntent(): Intent = permissionChecker.accessibilitySettingsIntent()
}

/** General settings: protection master switch, permissions, language, theme and feedback. */
@Composable
fun SettingsGeneralScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsGeneralViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val challengeRequirement by viewModel.challengeRequirement.collectAsStateWithLifecycle()
    val context = LocalContext.current
    OnResumeEffect { viewModel.refreshPermissionStates() }

    SettingsSubScaffold(
        title = "General",
        onBack = onBack,
        modifier = modifier,
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = padding,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    Spacer(Modifier.height(8.dp))
                    SettingsSection(title = "Protection") {
                        SwitchRow(
                            title = "Enable protection",
                            description = "The master switch. When it is off FocusGate does not block anything.",
                            checked = state.protectionEnabled,
                            onCheckedChange = viewModel::setProtectionEnabled,
                        )
                    }
                }
            }

            item {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    SettingsSection(
                        title = "Accessibility permission",
                        subtitle = "Required for every blocking feature",
                    ) {
                        PermissionCard(
                            title = "FocusGate accessibility service",
                            description = "The service reads the accessibility tree of the screen to recognise " +
                                "the short-form video players and feeds. It is the only way Android lets an " +
                                "ordinary app see what happens inside another app - and therefore the only " +
                                "way FocusGate can block anything. Nothing is sent to a server; everything " +
                                "happens on this device.",
                            granted = state.accessibilityEnabled,
                            actionLabel = "Open accessibility settings",
                            onAction = {
                                context.startActivitySafely(
                                    viewModel.accessibilitySettingsIntent(),
                                )
                            },
                        )
                    }
                }
            }

            item {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    SettingsSection(title = "Notifications") {
                        SwitchRow(
                            title = "Enable notifications",
                            description = "Break reminders and blocking notices are shown as system notifications.",
                            checked = state.preferences.notificationsEnabled,
                            onCheckedChange = viewModel::setNotificationsEnabled,
                        )
                    }
                }
            }

            item {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    SettingsSection(title = "Language") {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            LANGUAGE_OPTIONS.forEach { option ->
                                FilterChip(
                                    selected = state.preferences.language == option.value,
                                    onClick = { viewModel.setLanguage(option.value) },
                                    label = { Text(text = option.label) },
                                )
                            }
                        }
                    }
                }
            }

            item {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    SettingsSection(title = "Appearance") {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            ThemeMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = state.preferences.themeMode == mode,
                                    onClick = { viewModel.setThemeMode(mode) },
                                    label = { Text(text = mode.label) },
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        SwitchRow(
                            title = "Dynamic colour",
                            description = "Follow the colours of the system wallpaper (Android 12 and newer).",
                            checked = state.preferences.dynamicColor,
                            onCheckedChange = viewModel::setDynamicColorEnabled,
                        )
                    }
                }
            }

            item {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    SettingsSection(title = "Feedback") {
                        SwitchRow(
                            title = "Haptic feedback",
                            description = "A short vibration when FocusGate steps in.",
                            checked = state.preferences.hapticsEnabled,
                            onCheckedChange = viewModel::setHapticsEnabled,
                        )
                        SwitchRow(
                            title = "Sound",
                            description = "Play a sound when FocusGate steps in.",
                            checked = state.preferences.soundEnabled,
                            onCheckedChange = viewModel::setSoundEnabled,
                        )
                    }
                }
            }

            item {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    InfoBanner(
                        text = "FocusGate works completely offline. No account, no tracking, no data " +
                            "leaving this device.",
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }

    // The Anti-Pause protection makes it deliberate to switch the protection off.
    challengeRequirement?.let { requirement ->
        ChallengeDialog(
            requirement = requirement,
            onConfirm = { typed ->
                viewModel.confirmChallenge(typed)
                true
            },
            onDismiss = { viewModel.dismissChallenge() },
        )
    }
}

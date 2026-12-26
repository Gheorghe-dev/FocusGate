package com.focusgate.presentation.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.focusgate.core.model.AntiScrollConfig
import com.focusgate.data.local.db.entity.UserPreferencesEntity
import com.focusgate.data.repository.ChallengeRepository
import com.focusgate.data.repository.ProtectionRepository
import com.focusgate.presentation.components.InfoBanner
import com.focusgate.presentation.components.SettingsRow
import com.focusgate.presentation.components.SwitchRow
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** State of the protection settings screen. */
data class SettingsProtectionUiState(
    val loading: Boolean = true,
    val preferences: UserPreferencesEntity = UserPreferencesEntity(),
    val antiScroll: AntiScrollConfig = AntiScrollConfig(),
    val unresolvedAttempts: Int = 0,
)

@HiltViewModel
class SettingsProtectionViewModel @Inject constructor(
    private val protectionRepository: ProtectionRepository,
    private val challengeRepository: ChallengeRepository,
) : ViewModel() {

    private var sentenceJob: Job? = null
    private var messageJob: Job? = null

    val uiState: StateFlow<SettingsProtectionUiState> = combine(
        protectionRepository.preferences,
        protectionRepository.antiScrollConfig(),
        challengeRepository.unresolvedAttempts,
    ) { preferences, antiScroll, attempts ->
        SettingsProtectionUiState(
            loading = false,
            preferences = preferences,
            antiScroll = antiScroll,
            unresolvedAttempts = attempts,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsProtectionUiState(),
    )

    // ------------------------------------------------------------------ anti-pause

    fun setAntiPauseEnabled(enabled: Boolean) = viewModelScope.launch {
        protectionRepository.updatePreferences { it.copy(antiPauseEnabled = enabled) }
    }

    fun setAntiPauseThreshold(value: Int) = viewModelScope.launch {
        protectionRepository.updatePreferences {
            it.copy(antiPauseThreshold = value.coerceIn(1, 10))
        }
    }

    fun setAntiPauseCooldownMinutes(value: Int) = viewModelScope.launch {
        protectionRepository.updatePreferences {
            it.copy(antiPauseCooldownMinutes = value.coerceAtLeast(0))
        }
    }

    /** The sentence is written after the user stopped typing. */
    fun setAntiPauseSentence(value: String) {
        sentenceJob?.cancel()
        sentenceJob = viewModelScope.launch {
            delay(400)
            protectionRepository.updatePreferences { it.copy(antiPauseSentence = value) }
        }
    }

    /** The confirmation message is written after the user stopped typing. */
    fun setAntiPauseMessage(value: String) {
        messageJob?.cancel()
        messageJob = viewModelScope.launch {
            delay(400)
            protectionRepository.updatePreferences { it.copy(antiPauseMessage = value) }
        }
    }

    // --------------------------------------------------------------- intervention

    fun setShowOverlayOnBlock(enabled: Boolean) = viewModelScope.launch {
        protectionRepository.updatePreferences { it.copy(showOverlayOnBlock = enabled) }
    }

    fun setAutoRedirect(enabled: Boolean) = viewModelScope.launch {
        protectionRepository.updatePreferences { it.copy(autoRedirect = enabled) }
    }

    fun setBreakRemindersEnabled(enabled: Boolean) = viewModelScope.launch {
        protectionRepository.updatePreferences { it.copy(breakRemindersEnabled = enabled) }
    }

    // --------------------------------------------------------------- anti-scroll

    fun setMaxContinuousScrollMinutes(value: Int) = viewModelScope.launch {
        protectionRepository.updateAntiScroll { it.copy(maxContinuousScrollMinutes = value.coerceAtLeast(1)) }
    }

    fun setMaxDailyUsageMinutes(value: Int) = viewModelScope.launch {
        protectionRepository.updateAntiScroll { it.copy(maxDailyUsageMinutes = value.coerceAtLeast(1)) }
    }

    fun setBreakIntervalMinutes(value: Int) = viewModelScope.launch {
        protectionRepository.updateAntiScroll { it.copy(breakIntervalMinutes = value.coerceAtLeast(1)) }
    }

    fun setWarningThresholdPercent(value: Int) = viewModelScope.launch {
        protectionRepository.updateAntiScroll {
            it.copy(warningThresholdPercent = value.coerceIn(10, 100))
        }
    }

    fun setCooldownMinutes(value: Int) = viewModelScope.launch {
        protectionRepository.updateAntiScroll { it.copy(cooldownMinutes = value.coerceAtLeast(0)) }
    }

    // ------------------------------------------------------------------ reminders

    fun setReminderFrequencyMinutes(value: Int) = viewModelScope.launch {
        protectionRepository.updatePreferences {
            it.copy(reminderFrequencyMinutes = value.coerceAtLeast(5))
        }
    }

    // ------------------------------------------------------------------- attempts

    fun resetAttempts() = viewModelScope.launch {
        challengeRepository.reset()
    }
}

/** Anti-Pause protection, intervention behaviour, thresholds and reminders. */
@Composable
fun SettingsProtectionScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsProtectionViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val preferences = state.preferences

    var sentenceText by remember { mutableStateOf(preferences.antiPauseSentence) }
    LaunchedEffect(preferences.antiPauseSentence) { sentenceText = preferences.antiPauseSentence }

    var messageText by remember { mutableStateOf(preferences.antiPauseMessage) }
    LaunchedEffect(preferences.antiPauseMessage) { messageText = preferences.antiPauseMessage }

    SettingsSubScaffold(
        title = "Protection",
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
                    SettingsSection(
                        title = "Anti-Pause protection",
                        subtitle = "Makes it harder to switch the protection off on a whim",
                    ) {
                        SwitchRow(
                            title = "Enable Anti-Pause",
                            description = "Every attempt to pause or disable the protection is counted.",
                            checked = preferences.antiPauseEnabled,
                            onCheckedChange = viewModel::setAntiPauseEnabled,
                        )
                        Spacer(Modifier.height(4.dp))
                        SettingsSliderRow(
                            title = "Pauses before the challenge",
                            description = "How many attempts are allowed before the sentence has to be typed.",
                            value = preferences.antiPauseThreshold,
                            valueRange = 1f..10f,
                            steps = 8,
                            valueLabel = "${preferences.antiPauseThreshold} attempts",
                            onValueChange = viewModel::setAntiPauseThreshold,
                        )
                        Spacer(Modifier.height(8.dp))
                        SettingsTextField(
                            value = sentenceText,
                            onValueChange = {
                                sentenceText = it
                                viewModel.setAntiPauseSentence(it)
                            },
                            label = "Confirmation sentence",
                            supportingText = "You have to type this sentence exactly to switch the protection off.",
                            minLines = 2,
                            singleLine = false,
                        )
                        Spacer(Modifier.height(10.dp))
                        SettingsTextField(
                            value = messageText,
                            onValueChange = {
                                messageText = it
                                viewModel.setAntiPauseMessage(it)
                            },
                            label = "Confirmation message",
                            supportingText = "The text shown while the challenge is active.",
                            minLines = 2,
                            singleLine = false,
                        )
                        Spacer(Modifier.height(4.dp))
                        SettingsSliderRow(
                            title = "Cooldown",
                            description = "How long the protection stays switched off after the sentence was typed.",
                            value = preferences.antiPauseCooldownMinutes,
                            valueRange = 0f..60f,
                            steps = 11,
                            valueLabel = "${preferences.antiPauseCooldownMinutes} min",
                            onValueChange = viewModel::setAntiPauseCooldownMinutes,
                        )
                        Spacer(Modifier.height(6.dp))
                        InfoBanner(
                            text = "How it works: every attempt to pause or disable the protection is " +
                                "counted. As soon as the number of attempts reaches the threshold, " +
                                "FocusGate shows the confirmation message and asks you to type the " +
                                "sentence. After a successful confirmation the protection stays off " +
                                "for the cooldown time.",
                        )
                    }
                }
            }

            item {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    SettingsSection(title = "Protection behaviour") {
                        SwitchRow(
                            title = "Show overlay when something is blocked",
                            description = "A card explains what was blocked and why.",
                            checked = preferences.showOverlayOnBlock,
                            onCheckedChange = viewModel::setShowOverlayOnBlock,
                        )
                        SwitchRow(
                            title = "Redirect automatically",
                            description = "Send the user back to the home surface instead of only showing the overlay.",
                            checked = preferences.autoRedirect,
                            onCheckedChange = viewModel::setAutoRedirect,
                        )
                        SwitchRow(
                            title = "Break reminders",
                            description = "Remind the user to take a break, also outside of FocusGate.",
                            checked = preferences.breakRemindersEnabled,
                            onCheckedChange = viewModel::setBreakRemindersEnabled,
                        )
                    }
                }
            }

            item {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    SettingsSection(
                        title = "Scrolling thresholds",
                        subtitle = "AntiScroll: when and how strongly FocusGate interrupts",
                    ) {
                        SettingsSliderRow(
                            title = "Maximum continuous scrolling",
                            description = "Uninterrupted scrolling time before an intervention.",
                            value = state.antiScroll.maxContinuousScrollMinutes,
                            valueRange = 1f..60f,
                            valueLabel = "${state.antiScroll.maxContinuousScrollMinutes} min",
                            onValueChange = viewModel::setMaxContinuousScrollMinutes,
                        )
                        SettingsSliderRow(
                            title = "Maximum daily usage",
                            description = "Total time per day in a monitored application.",
                            value = state.antiScroll.maxDailyUsageMinutes,
                            valueRange = 15f..480f,
                            valueLabel = "${state.antiScroll.maxDailyUsageMinutes} min",
                            onValueChange = viewModel::setMaxDailyUsageMinutes,
                        )
                        SettingsSliderRow(
                            title = "Break interval",
                            description = "How long the user is expected to work before a break.",
                            value = state.antiScroll.breakIntervalMinutes,
                            valueRange = 5f..120f,
                            valueLabel = "${state.antiScroll.breakIntervalMinutes} min",
                            onValueChange = viewModel::setBreakIntervalMinutes,
                        )
                        SettingsSliderRow(
                            title = "Warning threshold",
                            description = "Share of the limit at which a gentle warning appears.",
                            value = state.antiScroll.warningThresholdPercent,
                            valueRange = 10f..100f,
                            valueLabel = "${state.antiScroll.warningThresholdPercent} %",
                            onValueChange = viewModel::setWarningThresholdPercent,
                        )
                        SettingsSliderRow(
                            title = "Cooldown after an intervention",
                            description = "How long FocusGate stays quiet after it interrupted.",
                            value = state.antiScroll.cooldownMinutes,
                            valueRange = 0f..60f,
                            valueLabel = "${state.antiScroll.cooldownMinutes} min",
                            onValueChange = viewModel::setCooldownMinutes,
                        )
                    }
                }
            }

            item {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    SettingsSection(title = "Reminders") {
                        SettingsSliderRow(
                            title = "Reminder frequency",
                            description = "How often FocusGate reminds the user to take a break.",
                            value = preferences.reminderFrequencyMinutes,
                            valueRange = 5f..240f,
                            valueLabel = "${preferences.reminderFrequencyMinutes} min",
                            onValueChange = viewModel::setReminderFrequencyMinutes,
                        )
                    }
                }
            }

            item {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    SettingsSection(
                        title = "Unresolved attempts",
                        subtitle = "Attempts that were not confirmed with the sentence",
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "Open attempts",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = state.unresolvedAttempts.toString(),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        SettingsRow(
                            title = "Reset attempts",
                            description = "Clears the counter so the next attempt starts from zero.",
                            trailing = {
                                OutlinedButton(onClick = viewModel::resetAttempts) { Text(text = "Reset") }
                            },
                        )
                    }
                }
            }

            item { Spacer(Modifier.height(8.dp)) }
        }
    }
}

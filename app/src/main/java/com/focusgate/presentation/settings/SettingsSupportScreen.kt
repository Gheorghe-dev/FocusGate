package com.focusgate.presentation.settings

import android.content.Intent
import android.net.Uri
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.focusgate.data.local.prefs.UserPreferencesStore
import com.focusgate.presentation.components.InfoBanner
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** The marker that is shown when no contact address has been configured yet. */
private const val NOT_CONFIGURED = "Not configured - add your feedback address in this screen"

/** State of the support screen. */
data class SettingsSupportUiState(
    val loading: Boolean = true,
    val feedbackUrl: String = "",
    val supportEmail: String = "",
)

@HiltViewModel
class SettingsSupportViewModel @Inject constructor(
    private val preferencesStore: UserPreferencesStore,
) : ViewModel() {

    private var feedbackJob: Job? = null
    private var emailJob: Job? = null

    val uiState: StateFlow<SettingsSupportUiState> = preferencesStore.preferences
        .map {
            SettingsSupportUiState(
                loading = false,
                feedbackUrl = it.feedbackUrl,
                supportEmail = it.supportEmail,
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = SettingsSupportUiState(),
        )

    /** The feedback address is written after the user stopped typing. */
    fun setFeedbackUrl(url: String) {
        feedbackJob?.cancel()
        feedbackJob = viewModelScope.launch {
            delay(500)
            preferencesStore.setFeedbackUrl(url.trim())
        }
    }

    /** The support address is written after the user stopped typing. */
    fun setSupportEmail(email: String) {
        emailJob?.cancel()
        emailJob = viewModelScope.launch {
            delay(500)
            preferencesStore.setSupportEmail(email.trim())
        }
    }
}

/** Feedback, bug reports, feature requests and the contact details behind them. */
@Composable
fun SettingsSupportScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsSupportViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var feedbackUrlText by remember { mutableStateOf(state.feedbackUrl) }
    LaunchedEffect(state.feedbackUrl) { feedbackUrlText = state.feedbackUrl }

    var supportEmailText by remember { mutableStateOf(state.supportEmail) }
    LaunchedEffect(state.supportEmail) { supportEmailText = state.supportEmail }

    var feedbackMessage by remember { mutableStateOf("") }
    var bugMessage by remember { mutableStateOf("") }
    var featureMessage by remember { mutableStateOf("") }

    val feedbackConfigured = state.feedbackUrl.isNotBlank()
    val emailConfigured = state.supportEmail.isNotBlank()

    SettingsSubScaffold(
        title = "Contact & support",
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
                    InfoBanner(
                        text = "FocusGate is not published by a company, so there is no contact address " +
                            "baked into the app. Add your own address below - it is stored on this " +
                            "device and nowhere else.",
                    )
                }
            }

            item {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    SettingsSection(
                        title = "Contact details",
                        subtitle = "Where your feedback should go",
                    ) {
                        SettingsTextField(
                            value = feedbackUrlText,
                            onValueChange = {
                                feedbackUrlText = it
                                viewModel.setFeedbackUrl(it)
                            },
                            label = "Feedback address (URL)",
                            placeholder = "https://example.com/focusgate-feedback",
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (feedbackConfigured) {
                                "Feedback is sent to ${state.feedbackUrl}."
                            } else {
                                NOT_CONFIGURED
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(12.dp))
                        SettingsTextField(
                            value = supportEmailText,
                            onValueChange = {
                                supportEmailText = it
                                viewModel.setSupportEmail(it)
                            },
                            label = "Support address (e-mail)",
                            placeholder = "you@example.com",
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (emailConfigured) {
                                "Support e-mails go to ${state.supportEmail}."
                            } else {
                                "Not configured - add your support address in this screen"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            item {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    SettingsSection(
                        title = "Feedback",
                        subtitle = "What could be better?",
                    ) {
                        SettingsTextField(
                            value = feedbackMessage,
                            onValueChange = { feedbackMessage = it },
                            label = "Your feedback",
                            placeholder = "FocusGate works, but the overlay appears too late.",
                            singleLine = false,
                            minLines = 3,
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    context.copyToClipboard("FocusGate feedback", feedbackMessage)
                                },
                                enabled = feedbackMessage.isNotBlank(),
                            ) { Text(text = "Copy") }
                            OutlinedButton(
                                onClick = {
                                    context.openWebUrl(state.feedbackUrl)
                                },
                                enabled = feedbackConfigured,
                            ) { Text(text = "Open feedback form") }
                        }
                        if (!feedbackConfigured) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = NOT_CONFIGURED,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            item {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    SettingsSection(
                        title = "Bug report",
                        subtitle = "Something is broken - please describe it",
                    ) {
                        SettingsTextField(
                            value = bugMessage,
                            onValueChange = { bugMessage = it },
                            label = "What happened?",
                            placeholder = "Reels are not blocked on Instagram since the last update.",
                            singleLine = false,
                            minLines = 3,
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    context.copyToClipboard("FocusGate bug report", bugMessage)
                                },
                                enabled = bugMessage.isNotBlank(),
                            ) { Text(text = "Copy") }
                            OutlinedButton(
                                onClick = {
                                    context.openWebUrl(state.feedbackUrl)
                                },
                                enabled = feedbackConfigured,
                            ) { Text(text = "Open report form") }
                        }
                        if (!feedbackConfigured) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = NOT_CONFIGURED,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            item {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    SettingsSection(
                        title = "Feature request",
                        subtitle = "What should FocusGate be able to do?",
                    ) {
                        SettingsTextField(
                            value = featureMessage,
                            onValueChange = { featureMessage = it },
                            label = "Your idea",
                            placeholder = "A weekly report of how much time I saved.",
                            singleLine = false,
                            minLines = 3,
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    context.copyToClipboard("FocusGate feature request", featureMessage)
                                },
                                enabled = featureMessage.isNotBlank(),
                            ) { Text(text = "Copy") }
                            OutlinedButton(
                                onClick = {
                                    context.openWebUrl(state.feedbackUrl)
                                },
                                enabled = feedbackConfigured,
                            ) { Text(text = "Open request form") }
                        }
                        if (!feedbackConfigured) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = NOT_CONFIGURED,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            item {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    SettingsSection(
                        title = "E-mail support",
                        subtitle = "Writes a message with the text you typed above",
                    ) {
                        val body = listOf(feedbackMessage, bugMessage, featureMessage)
                            .filter { it.isNotBlank() }
                            .joinToString("\n\n")
                        OutlinedButton(
                            onClick = {
                                val uri = Uri.Builder()
                                    .scheme("mailto")
                                    .opaquePart(state.supportEmail)
                                    .build()
                                val intent = Intent(Intent.ACTION_SENDTO, uri).apply {
                                    putExtra(Intent.EXTRA_SUBJECT, "FocusGate support")
                                    putExtra(Intent.EXTRA_TEXT, body)
                                }
                                context.startActivitySafely(intent)
                            },
                            enabled = emailConfigured,
                        ) { Text(text = "Write an e-mail") }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = if (emailConfigured) {
                                "Opens your e-mail app with a message to ${state.supportEmail}."
                            } else {
                                "Not configured - add your support address in this screen"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            item { Spacer(Modifier.height(8.dp)) }
        }
    }
}

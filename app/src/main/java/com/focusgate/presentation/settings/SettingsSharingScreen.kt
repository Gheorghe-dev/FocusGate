package com.focusgate.presentation.settings

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.focusgate.core.permission.PermissionChecker
import com.focusgate.core.state.FocusGateServiceState
import com.focusgate.data.repository.ProtectionRepository
import com.focusgate.presentation.components.InfoBanner
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** State of the sharing screen. */
data class SettingsSharingUiState(
    val loading: Boolean = true,
    val report: String? = null,
)

@HiltViewModel
class SettingsSharingViewModel @Inject constructor(
    private val permissionChecker: PermissionChecker,
    private val serviceState: FocusGateServiceState,
    private val protectionRepository: ProtectionRepository,
    @ApplicationContext private val context: Context,
) : ViewModel() {

    private val report = MutableStateFlow<String?>(null)

    val uiState: StateFlow<SettingsSharingUiState> = report
        .map { value -> SettingsSharingUiState(loading = false, report = value) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = SettingsSharingUiState(),
        )

    /** Builds the same diagnostics report the troubleshooting screen offers. */
    fun createDiagnosticsReport() = viewModelScope.launch {
        val configurations = protectionRepository.appConfigurations.first()
        val current = serviceState.state.value
        report.value = buildDiagnosticsReport(
            context = context,
            permissions = DiagnosticsPermissions(
                accessibilityEnabled = permissionChecker.isAccessibilityServiceEnabled(),
                overlayGranted = permissionChecker.isOverlayPermissionGranted(),
                usageAccessGranted = permissionChecker.isUsageAccessGranted(),
                notificationsGranted = permissionChecker.isNotificationPermissionGranted(),
                ignoringBatteryOptimisations = permissionChecker.isIgnoringBatteryOptimisations(),
                backgroundRestricted = permissionChecker.isBackgroundRestricted(),
            ),
            service = DiagnosticsServiceState(
                connected = current.connected,
                foregroundPackage = current.foregroundPackage,
                lastEventAt = current.lastEventAt,
                interventionCount = current.interventionCount,
            ),
            apps = configurations,
            installedPackages = emptyMap(),
        )
    }

    fun dismissReport() {
        report.value = null
    }
}

/** The text that is shared when the user recommends FocusGate. */
private val SHARE_TEXT = buildString {
    appendLine("I use FocusGate to keep the short-form video feeds out of my day.")
    appendLine()
    appendLine("FocusGate is an Android app that blocks Reels, Shorts and endless feeds directly " +
        "in the application, works completely offline and needs no account.")
    appendLine()
    appendLine("It is free and open to everyone who wants to try it.")
}

/** Sharing the app and the diagnostics report. */
@Composable
fun SettingsSharingScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsSharingViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    SettingsSubScaffold(
        title = "Sharing",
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
                        title = "Share FocusGate",
                        subtitle = "Everything is shared through the system share sheet",
                    ) {
                        Text(
                            text = SHARE_TEXT,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = {
                                context.shareText(
                                    chooserTitle = "FocusGate",
                                    text = SHARE_TEXT,
                                )
                            },
                        ) { Text(text = "Share the app") }
                    }
                }
            }

            item {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    SettingsSection(
                        title = "Share the diagnostics",
                        subtitle = "Useful when someone reports a problem",
                    ) {
                        Text(
                            text = "The report contains the app version, the device information, the " +
                                "permission states, the state of the accessibility service and the " +
                                "configuration of every supported application. It contains no personal " +
                                "data.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(onClick = viewModel::createDiagnosticsReport) {
                            Text(text = "Create the report")
                        }
                    }
                }
            }

            item {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    InfoBanner(
                        text = "FocusGate never sends anything on its own. Every share only happens " +
                            "when you tap a button here and pick an app in the share sheet.",
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }

    state.report?.let { report ->
        AlertDialog(
            onDismissRequest = viewModel::dismissReport,
            title = { Text(text = "Diagnostics report") },
            text = {
                Text(
                    text = report,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        context.shareText(
                            chooserTitle = "FocusGate diagnostics",
                            text = report,
                        )
                    },
                ) { Text(text = "Share") }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissReport) { Text(text = "Close") }
            },
        )
    }
}

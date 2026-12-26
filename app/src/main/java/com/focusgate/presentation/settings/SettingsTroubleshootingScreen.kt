package com.focusgate.presentation.settings

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.focusgate.core.model.SupportedApp
import com.focusgate.core.permission.PermissionChecker
import com.focusgate.core.state.FocusGateServiceState
import com.focusgate.data.repository.ProtectionRepository
import com.focusgate.presentation.components.InfoBanner
import com.focusgate.presentation.components.SettingsRow
import com.focusgate.presentation.components.StatusChip
import com.focusgate.presentation.components.StatusTone
import com.focusgate.presentation.components.VerificationBadge
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

/** State of the troubleshooting screen. */
data class SettingsTroubleshootingUiState(
    val loading: Boolean = true,
    val permissions: DiagnosticsPermissions = DiagnosticsPermissions(),
    val service: DiagnosticsServiceState = DiagnosticsServiceState(),
    val installedPackages: Map<String, Boolean> = emptyMap(),
    val report: String? = null,
    val statusMessage: String? = null,
)

@HiltViewModel
class SettingsTroubleshootingViewModel @Inject constructor(
    private val permissionChecker: PermissionChecker,
    private val serviceState: FocusGateServiceState,
    private val protectionRepository: ProtectionRepository,
    @ApplicationContext private val context: Context,
) : ViewModel() {

    private data class Feedback(
        val report: String? = null,
        val statusMessage: String? = null,
    )

    private val permissions = MutableStateFlow(readPermissions())
    private val installed = MutableStateFlow(readInstalledPackages())
    private val feedback = MutableStateFlow(Feedback())

    init {
        refresh()
    }

    val uiState: StateFlow<SettingsTroubleshootingUiState> = combine(
        permissions,
        serviceState.state,
        installed,
        feedback,
    ) { permissionState, service, installedPackages, note ->
        SettingsTroubleshootingUiState(
            loading = false,
            permissions = permissionState,
            service = DiagnosticsServiceState(
                connected = service.connected,
                foregroundPackage = service.foregroundPackage,
                lastEventAt = service.lastEventAt,
                interventionCount = service.interventionCount,
            ),
            installedPackages = installedPackages,
            report = note.report,
            statusMessage = note.statusMessage,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsTroubleshootingUiState(),
    )

    fun refresh() {
        permissions.value = readPermissions()
        installed.value = readInstalledPackages()
    }

    // ------------------------------------------------------------------- intents

    fun accessibilitySettingsIntent(): Intent = permissionChecker.accessibilitySettingsIntent()

    fun overlaySettingsIntent(): Intent = permissionChecker.overlaySettingsIntent()

    fun usageAccessSettingsIntent(): Intent = permissionChecker.usageAccessSettingsIntent()

    fun notificationSettingsIntent(): Intent = permissionChecker.notificationSettingsIntent()

    /**
     * Opens the list of apps that can be exempted from the battery optimisation.
     *
     * The app deliberately does not ask for the exemption with a direct system request:
     * that permission is reserved for a few core use cases and the Play Store rejects
     * it for everything else. Sending the user to the list instead is the supported
     * way, and they stay in control of the decision.
     */
    fun batteryOptimisationRequestIntent(): Intent =
        permissionChecker.batteryOptimisationIntent()

    // ------------------------------------------------------------------- report

    fun createDiagnosticsReport() = viewModelScope.launch {
        val configurations = protectionRepository.appConfigurations.first()
        val report = buildDiagnosticsReport(
            context = context,
            permissions = permissions.value,
            service = DiagnosticsServiceState(
                connected = serviceState.state.value.connected,
                foregroundPackage = serviceState.state.value.foregroundPackage,
                lastEventAt = serviceState.state.value.lastEventAt,
                interventionCount = serviceState.state.value.interventionCount,
            ),
            apps = configurations,
            installedPackages = installed.value,
        )
        feedback.value = feedback.value.copy(report = report)
    }

    fun dismissReport() {
        feedback.value = feedback.value.copy(report = null)
    }

    fun dismissStatus() {
        feedback.value = feedback.value.copy(statusMessage = null)
    }

    // ------------------------------------------------------------------ helpers

    private fun readPermissions(): DiagnosticsPermissions = DiagnosticsPermissions(
        accessibilityEnabled = permissionChecker.isAccessibilityServiceEnabled(),
        overlayGranted = permissionChecker.isOverlayPermissionGranted(),
        usageAccessGranted = permissionChecker.isUsageAccessGranted(),
        notificationsGranted = permissionChecker.isNotificationPermissionGranted(),
        ignoringBatteryOptimisations = permissionChecker.isIgnoringBatteryOptimisations(),
        backgroundRestricted = permissionChecker.isBackgroundRestricted(),
    )

    private fun readInstalledPackages(): Map<String, Boolean> = SupportedApp.entries.associate { app ->
        app.packageName to isInstalled(app.packageName)
    }

    private fun isInstalled(packageName: String): Boolean = runCatching {
        context.packageManager.getPackageInfo(packageName, 0)
        true
    }.getOrDefault(false)
}

/** The frequently asked questions, written as plain text. */
private val COMMON_PROBLEMS = listOf(
    "Nothing is blocked" to "Check that the accessibility service is switched on, that the protection " +
        "is enabled and that the application itself is enabled in the application rules.",
    "The overlay does not appear" to "The overlay needs the permission to display over other " +
        "applications. Open the overlay permission and allow FocusGate.",
    "The app is not detected" to "Only the applications listed in the table above are supported. " +
        "The detection rules of an application change with every update of that application.",
    "FocusGate is killed in the background" to "Exclude FocusGate from the battery optimisation. " +
        "Android stops the service of every app that is not exempt from it.",
    "The statistics stay empty" to "The usage access permission is needed to read the screen time. " +
        "Grant it in the special app access settings.",
)

/** Diagnostics, permissions, the supported applications and the common problems. */
@Composable
fun SettingsTroubleshootingScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsTroubleshootingViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    OnResumeEffect { viewModel.refresh() }

    SettingsSubScaffold(
        title = "Troubleshooting",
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
                    SettingsSection(title = "Accessibility service") {
                        SettingsRow(
                            title = "Service enabled",
                            description = "Is the FocusGate accessibility service switched on?",
                            trailing = {
                                StatusChip(
                                    text = if (state.permissions.accessibilityEnabled) "Yes" else "No",
                                    tone = if (state.permissions.accessibilityEnabled) {
                                        StatusTone.ACTIVE
                                    } else {
                                        StatusTone.DANGER
                                    },
                                )
                            },
                        )
                        SettingsRow(
                            title = "Connected",
                            description = "Is the service currently receiving accessibility events?",
                            trailing = {
                                StatusChip(
                                    text = if (state.service.connected) "Connected" else "Not connected",
                                    tone = if (state.service.connected) StatusTone.ACTIVE else StatusTone.WARNING,
                                )
                            },
                        )
                        SettingsRow(
                            title = "Last event",
                            description = "When did the service handle the last event?",
                            trailing = {
                                Text(
                                    text = if (state.service.lastEventAt > 0L) {
                                        timestamp(state.service.lastEventAt)
                                    } else {
                                        "never"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            },
                        )
                        SettingsRow(
                            title = "Interventions",
                            description = "How often did FocusGate step in since the service started?",
                            trailing = {
                                Text(
                                    text = state.service.interventionCount.toString(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            },
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = {
                                context.startActivitySafely(viewModel.accessibilitySettingsIntent())
                            },
                        ) { Text(text = "Open accessibility settings") }
                    }
                }
            }

            item {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    SettingsSection(
                        title = "Permissions",
                        subtitle = "Every check below is read live from Android",
                    ) {
                        PermissionRow(
                            title = "Accessibility service",
                            granted = state.permissions.accessibilityEnabled,
                            actionLabel = "Open",
                            onAction = {
                                context.startActivitySafely(viewModel.accessibilitySettingsIntent())
                            },
                        )
                        PermissionRow(
                            title = "Display over other apps",
                            granted = state.permissions.overlayGranted,
                            actionLabel = "Open",
                            onAction = {
                                context.startActivitySafely(viewModel.overlaySettingsIntent())
                            },
                        )
                        PermissionRow(
                            title = "Usage access",
                            granted = state.permissions.usageAccessGranted,
                            actionLabel = "Open",
                            onAction = {
                                context.startActivitySafely(viewModel.usageAccessSettingsIntent())
                            },
                        )
                        PermissionRow(
                            title = "Notifications",
                            granted = state.permissions.notificationsGranted,
                            actionLabel = "Open",
                            onAction = {
                                context.startActivitySafely(viewModel.notificationSettingsIntent())
                            },
                        )
                    }
                }
            }

            item {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    SettingsSection(
                        title = "Battery optimisation",
                        subtitle = "Android stops services of apps it considers unnecessary",
                    ) {
                        SettingsRow(
                            title = "FocusGate is exempt",
                            description = "When this is off, Android can kill the accessibility service " +
                                "in the background and the blocking stops until the service restarts.",
                            trailing = {
                                StatusChip(
                                    text = if (state.permissions.ignoringBatteryOptimisations) {
                                        "Exempt"
                                    } else {
                                        "Restricted"
                                    },
                                    tone = if (state.permissions.ignoringBatteryOptimisations) {
                                        StatusTone.ACTIVE
                                    } else {
                                        StatusTone.WARNING
                                    },
                                )
                            },
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = {
                                context.startActivitySafely(viewModel.batteryOptimisationRequestIntent())
                            },
                            enabled = !state.permissions.ignoringBatteryOptimisations,
                        ) { Text(text = "Ask Android to exempt FocusGate") }
                    }
                }
            }

            item {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    SettingsSection(
                        title = "Background execution",
                        subtitle = "Whether Android restricts FocusGate in the background",
                    ) {
                        SettingsRow(
                            title = "Background execution",
                            description = "When this is restricted, the service is stopped as soon as " +
                                "FocusGate leaves the foreground.",
                            trailing = {
                                StatusChip(
                                    text = if (state.permissions.backgroundRestricted) {
                                        "Restricted"
                                    } else {
                                        "Allowed"
                                    },
                                    tone = if (state.permissions.backgroundRestricted) {
                                        StatusTone.WARNING
                                    } else {
                                        StatusTone.ACTIVE
                                    },
                                )
                            },
                        )
                    }
                }
            }

            item {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    SettingsSection(
                        title = "Supported applications",
                        subtitle = "What FocusGate knows about every application",
                    ) {
                        SupportedApp.entries.forEach { app ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = app.displayName,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = app.packageName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    VerificationBadge(status = app.verification)
                                }
                                val installed = state.installedPackages[app.packageName] == true
                                StatusChip(
                                    text = if (installed) "Installed" else "Not installed",
                                    tone = if (installed) StatusTone.ACTIVE else StatusTone.NEUTRAL,
                                )
                            }
                        }
                    }
                }
            }

            item {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    SettingsSection(
                        title = "Common problems",
                        subtitle = "Short fixes for the most frequent reports",
                    ) {
                        COMMON_PROBLEMS.forEach { (question, answer) ->
                            Text(
                                text = question,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = answer,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(10.dp))
                        }
                    }
                }
            }

            item {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    SettingsSection(
                        title = "Export diagnostics",
                        subtitle = "A text report with the technical state of the app",
                    ) {
                        Text(
                            text = "The report contains the app version, the device information, the " +
                                "permission states, the state of the service and the configuration of " +
                                "every supported application. It contains no personal data: no reminder " +
                                "text, no website you typed and no account information.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(onClick = viewModel::createDiagnosticsReport) {
                            Text(text = "Create diagnostics report")
                        }
                    }
                }
            }

            state.statusMessage?.let { note ->
                item {
                    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                        InfoBanner(
                            text = note,
                            actionLabel = "Dismiss",
                            onAction = viewModel::dismissStatus,
                        )
                    }
                }
            }

            item { Spacer(Modifier.height(8.dp)) }
        }
    }

    state.report?.let { report ->
        AlertDialog(
            onDismissRequest = viewModel::dismissReport,
            title = { Text(text = "Diagnostics report") },
            text = {
                Column(modifier = Modifier.heightIn(max = 360.dp)) {
                    Text(
                        text = report,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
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

@Composable
private fun PermissionRow(
    title: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit,
) {
    SettingsRow(
        title = title,
        description = if (granted) "Granted" else "Not granted",
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusChip(
                    text = if (granted) "Granted" else "Missing",
                    tone = if (granted) StatusTone.ACTIVE else StatusTone.DANGER,
                )
                Spacer(Modifier.height(4.dp))
                TextButton(onClick = onAction) { Text(text = actionLabel) }
            }
        },
    )
}

private fun timestamp(millis: Long): String =
    SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(millis))

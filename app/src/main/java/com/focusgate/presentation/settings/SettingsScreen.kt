package com.focusgate.presentation.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import com.focusgate.presentation.theme.DarkHeroEnd
import com.focusgate.presentation.theme.DarkHeroStart
import com.focusgate.presentation.theme.LightHeroEnd
import com.focusgate.presentation.theme.LightHeroStart
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.focusgate.core.permission.PermissionChecker
import com.focusgate.data.repository.ProtectionRepository
import com.focusgate.presentation.components.FocusGateCard
import com.focusgate.presentation.components.NavigationRow
import com.focusgate.presentation.components.SectionHeader
import com.focusgate.presentation.components.StatusChip
import com.focusgate.presentation.components.StatusTone
import com.focusgate.presentation.navigation.Routes
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** State of the settings overview. */
data class SettingsOverviewUiState(
    val loading: Boolean = true,
    val protectionEnabled: Boolean = false,
    val accessibilityEnabled: Boolean = false,
)

@HiltViewModel
class SettingsOverviewViewModel @Inject constructor(
    private val protectionRepository: ProtectionRepository,
    private val permissionChecker: PermissionChecker,
) : ViewModel() {

    private val accessibilityEnabled = MutableStateFlow(permissionChecker.isAccessibilityServiceEnabled())

    val uiState: StateFlow<SettingsOverviewUiState> = combine(
        protectionRepository.preferences,
        accessibilityEnabled,
    ) { preferences, accessibility ->
        SettingsOverviewUiState(
            loading = false,
            protectionEnabled = preferences.protectionEnabled,
            accessibilityEnabled = accessibility,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsOverviewUiState(),
    )

    /** Re-reads the runtime permissions after the user visited the system settings. */
    fun refreshPermissionStates() {
        accessibilityEnabled.value = permissionChecker.isAccessibilityServiceEnabled()
    }
}

/**
 * The settings overview, organized into Blocking & rules, Preferences & security,
 * and Support & diagnostics.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsOverviewViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    OnResumeEffect { viewModel.refreshPermissionStates() }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            Column {
                TopAppBar(
                    title = { Text(text = "Settings", style = MaterialTheme.typography.titleLarge) },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                )
                HorizontalDivider(
                    thickness = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                )
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = padding.calculateTopPadding() + 14.dp,
                bottom = padding.calculateBottomPadding() + 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(key = "status") {
                val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
                val active = state.protectionEnabled && state.accessibilityEnabled
                val heroBrush = if (active) {
                    Brush.linearGradient(
                        if (isDark) listOf(DarkHeroStart, DarkHeroEnd) else listOf(LightHeroStart, LightHeroEnd),
                    )
                } else {
                    Brush.linearGradient(
                        listOf(
                            MaterialTheme.colorScheme.surfaceContainer,
                            MaterialTheme.colorScheme.surfaceContainer,
                        ),
                    )
                }
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    border = BorderStroke(
                        1.dp,
                        if (active) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
                        } else {
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                        },
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(heroBrush)
                            .padding(18.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(13.dp))
                                    .background(
                                        if (active) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainerHigh
                                        },
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Shield,
                                    contentDescription = null,
                                    tint = if (active) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = "Protection status",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            StatusChip(
                                text = if (state.protectionEnabled) "Protection on" else "Protection off",
                                tone = if (state.protectionEnabled) StatusTone.ACTIVE else StatusTone.DANGER,
                                icon = if (state.protectionEnabled) {
                                    Icons.Filled.CheckCircle
                                } else {
                                    Icons.Filled.WarningAmber
                                },
                            )
                            StatusChip(
                                text = if (state.accessibilityEnabled) {
                                    "Accessibility on"
                                } else {
                                    "Accessibility off"
                                },
                                tone = if (state.accessibilityEnabled) StatusTone.ACTIVE else StatusTone.WARNING,
                                icon = if (state.accessibilityEnabled) {
                                    Icons.Filled.CheckCircle
                                } else {
                                    Icons.Filled.WarningAmber
                                },
                            )
                        }
                        if (!state.accessibilityEnabled) {
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "Enable the FocusGate accessibility service in system settings so " +
                                    "rules and website blocking can run.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            item(key = "preferences-security") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(title = "Preferences & protection")
                    FocusGateCard {
                        NavigationRow(
                            title = "General",
                            subtitle = "Language, theme, notifications and permissions",
                            icon = Icons.Filled.Tune,
                            onClick = { onNavigate(Routes.SETTINGS_GENERAL) },
                        )
                        SettingsRowDivider()
                        NavigationRow(
                            title = "Protection",
                            subtitle = "Anti-Pause, intervention behaviour and thresholds",
                            icon = Icons.Filled.Shield,
                            onClick = { onNavigate(Routes.SETTINGS_PROTECTION) },
                        )
                        SettingsRowDivider()
                        NavigationRow(
                            title = "Application rules",
                            subtitle = "What is blocked in each application",
                            icon = Icons.Filled.Apps,
                            onClick = { onNavigate(Routes.SETTINGS_APP_RULES) },
                        )
                        SettingsRowDivider()
                        NavigationRow(
                            title = "Blocked & safe websites",
                            subtitle = "Block custom websites and porn/adult sites",
                            icon = Icons.Filled.Block,
                            onClick = { onNavigate(Routes.SETTINGS_WEBSITES) },
                        )
                        SettingsRowDivider()
                        NavigationRow(
                            title = "Security",
                            subtitle = "PIN protection and uninstall prevention",
                            icon = Icons.Filled.Lock,
                            onClick = { onNavigate(Routes.SETTINGS_SECURITY) },
                        )
                    }
                }
            }

            item(key = "support-diagnostics") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(title = "Support & diagnostics")
                    FocusGateCard {
                        NavigationRow(
                            title = "Tips",
                            subtitle = "Your why, goals, rules and reminders",
                            icon = Icons.Filled.Lightbulb,
                            onClick = { onNavigate(Routes.SETTINGS_TIPS) },
                        )
                        SettingsRowDivider()
                        NavigationRow(
                            title = "Troubleshooting",
                            subtitle = "Diagnostics, permissions and common problems",
                            icon = Icons.Filled.Build,
                            onClick = { onNavigate(Routes.SETTINGS_TROUBLESHOOTING) },
                        )
                        SettingsRowDivider()
                        NavigationRow(
                            title = "Sharing",
                            subtitle = "Share FocusGate and its diagnostics report",
                            icon = Icons.Filled.Share,
                            onClick = { onNavigate(Routes.SETTINGS_SHARING) },
                        )
                        SettingsRowDivider()
                        NavigationRow(
                            title = "Leave a review",
                            subtitle = "Open your own review link",
                            icon = Icons.Filled.Star,
                            onClick = { onNavigate(Routes.SETTINGS_REVIEW) },
                        )
                        SettingsRowDivider()
                        NavigationRow(
                            title = "Contact & support",
                            subtitle = "Feedback, bug reports and feature requests",
                            icon = Icons.Filled.SupportAgent,
                            onClick = { onNavigate(Routes.SETTINGS_SUPPORT) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsRowDivider() {
    HorizontalDivider(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
    )
}

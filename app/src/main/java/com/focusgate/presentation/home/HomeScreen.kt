package com.focusgate.presentation.home

import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoAwesomeMotion
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Coffee
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.focusgate.core.model.DailyStatistics
import com.focusgate.presentation.components.ChallengeDialog
import com.focusgate.presentation.components.EmptyState
import com.focusgate.presentation.components.FocusGateCard
import com.focusgate.presentation.components.InfoBanner
import com.focusgate.presentation.components.LoadingState
import com.focusgate.presentation.components.NavigationRow
import com.focusgate.presentation.components.PermissionCard
import com.focusgate.presentation.components.PinVerificationDialog
import com.focusgate.presentation.components.SectionHeader
import com.focusgate.presentation.components.SettingsRow
import com.focusgate.presentation.components.StatTile
import com.focusgate.presentation.components.StatusChip
import com.focusgate.presentation.components.StatusTone
import com.focusgate.presentation.components.SwitchRow
import com.focusgate.presentation.components.fgClickable
import com.focusgate.presentation.theme.DarkHeroEnd
import com.focusgate.presentation.theme.DarkHeroStart
import com.focusgate.presentation.theme.LightHeroEnd
import com.focusgate.presentation.theme.LightHeroStart
import java.util.Locale

/**
 * The home dashboard.
 *
 * Designed as a calm, modern, scannable control center: a hero protection status card,
 * a balanced bento summary of today's activity, 1-tap website & adult blocking,
 * focus sessions, and compact app & break summaries.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onNavigateToAntiReels: () -> Unit,
    onNavigateToAntiScroll: () -> Unit,
    onNavigateToSettings: () -> Unit,
    modifier: Modifier = Modifier,
    onNavigateToWebsites: () -> Unit = {},
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val challengeRequirement by viewModel.challengeRequirement.collectAsStateWithLifecycle()
    val pinPrompt by viewModel.pinPrompt.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Text(
                            text = "FocusGate",
                            style = MaterialTheme.typography.titleLarge,
                        )
                    },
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
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = innerPadding.calculateTopPadding() + 14.dp,
                bottom = innerPadding.calculateBottomPadding() + 28.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item(key = "hero-protection") {
                ProtectionHeroCard(
                    state = state,
                    onToggleProtection = viewModel::setProtectionEnabled,
                    onOpenAccessibilitySettings = viewModel::openAccessibilitySettings,
                    onOpenOverlaySettings = viewModel::openOverlaySettings,
                    onOpenUsageAccessSettings = viewModel::openUsageAccessSettings,
                )
            }

            item(key = "stats-section") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(
                        title = "Today at a glance",
                        subtitle = "Live activity on this device",
                    )
                    StatisticsBentoGrid(statistics = state.statistics)
                }
            }

            item(key = "websites-section") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(
                        title = "Website & adult blocking",
                        subtitle = "Private, offline protection in supported browsers",
                    )
                    FocusGateCard {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatusChip(
                                text = if (state.blockAdultWebsites) "Adult filter on" else "Adult filter off",
                                tone = if (state.blockAdultWebsites) StatusTone.ACTIVE else StatusTone.NEUTRAL,
                                icon = Icons.Filled.Shield,
                            )
                            StatusChip(
                                text = "${state.blockedWebsitesCount} blocked",
                                tone = if (state.blockedWebsitesCount > 0) StatusTone.ACTIVE else StatusTone.NEUTRAL,
                                icon = Icons.Filled.Public,
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        SwitchRow(
                            title = "Block porn & adult websites",
                            description = "Blocks adult domains and explicit URLs with zero history stored.",
                            checked = state.blockAdultWebsites,
                            onCheckedChange = viewModel::setBlockAdultWebsites,
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 4.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                        )
                        NavigationRow(
                            title = "Manage blocked websites",
                            subtitle = "Add any site to block or allow",
                            icon = Icons.Filled.Block,
                            onClick = onNavigateToWebsites,
                        )
                    }
                }
            }

            item(key = "focus-session") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(title = "Focus session")
                    FocusSessionCard(
                        state = state,
                        onSelectDuration = viewModel::selectDuration,
                        onStart = viewModel::startFocusSession,
                        onEnd = viewModel::endFocusSession,
                    )
                }
            }

            item(key = "apps-summary") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(
                        title = "Protected apps",
                        subtitle = "Tap to customize Reels, Shorts & feeds",
                    )
                    ProtectedAppsSummaryCard(
                        apps = state.protectedApps,
                        onOpenAntiReels = onNavigateToAntiReels,
                    )
                }
            }

            item(key = "breaks-usage") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(title = "Breaks & usage")
                    FocusGateCard {
                        SettingsRow(
                            title = "Breaks taken today",
                            description = "Suggested every ${state.breakIntervalMinutes} min of scrolling.",
                            trailing = {
                                StatusChip(
                                    text = (state.statistics?.breaksTaken ?: 0).toString(),
                                    tone = StatusTone.INFO,
                                )
                            },
                        )
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = viewModel::recordBreakTaken,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Coffee,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Take a break")
                        }
                        Spacer(Modifier.height(10.dp))
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                        )
                        NavigationRow(
                            title = "Configure scroll limits",
                            subtitle = "Break intervals, daily caps & intensity",
                            icon = Icons.Filled.Timeline,
                            onClick = onNavigateToAntiScroll,
                        )
                    }

                    if (state.todayUsage.isNotEmpty()) {
                        FocusGateCard {
                            Text(
                                text = "Most used today",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(Modifier.height(8.dp))
                            state.todayUsage.forEachIndexed { index, usage ->
                                if (index > 0) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(vertical = 4.dp),
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                                    )
                                }
                                AppUsageRow(usage = usage)
                            }
                        }
                    } else if (!state.permissions.usageAccessGranted) {
                        FocusGateCard {
                            EmptyState(
                                title = "Track daily screen time",
                                message = "Grant Usage access to see your most used apps today.",
                                icon = Icons.Filled.Schedule,
                                actionLabel = "Grant access",
                                onAction = viewModel::openUsageAccessSettings,
                            )
                        }
                    }
                }
            }

            state.motivationalMessage?.let { message ->
                item(key = "mindful-note") {
                    FocusGateCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .width(4.dp)
                                    .height(44.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(MaterialTheme.colorScheme.primary),
                            )
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Filled.AutoAwesome,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(15.dp),
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "Mindful reminder",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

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

    pinPrompt?.let { prompt ->
        PinVerificationDialog(
            title = prompt.title,
            message = prompt.message,
            error = prompt.error,
            onConfirm = viewModel::confirmPin,
            onDismiss = viewModel::dismissPinPrompt,
        )
    }
}

/** Calm gradient hero card showing live protection status and missing permissions. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProtectionHeroCard(
    state: HomeUiState,
    onToggleProtection: (Boolean) -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onOpenUsageAccessSettings: () -> Unit,
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val borderColor by animateColorAsState(
        targetValue = if (state.protectionEnabled) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)
        } else {
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
        },
        label = "hero-border",
    )
    val heroBrush = if (state.protectionEnabled) {
        Brush.linearGradient(
            colors = if (isDark) listOf(DarkHeroStart, DarkHeroEnd) else listOf(LightHeroStart, LightHeroEnd),
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                MaterialTheme.colorScheme.surfaceContainer,
                MaterialTheme.colorScheme.surfaceContainer,
            ),
        )
    }
    val headline = when {
        state.serviceProtectionActive -> "Protection active"
        state.protectionEnabled -> "Protection on"
        else -> "Protection paused"
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, borderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(heroBrush)
                .padding(20.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(
                            if (state.protectionEnabled) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (state.protectionEnabled) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                                },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Shield,
                            contentDescription = null,
                            tint = if (state.protectionEnabled) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = headline,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = if (state.protectionEnabled) {
                            "Guarding your focus across apps & web"
                        } else {
                            "Tap the switch to resume blocking"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(10.dp))
                Switch(
                    checked = state.protectionEnabled,
                    onCheckedChange = onToggleProtection,
                )
            }

            Spacer(Modifier.height(16.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StatusChip(
                    text = if (state.protectionEnabled) "Protection on" else "Protection off",
                    tone = if (state.protectionEnabled) StatusTone.ACTIVE else StatusTone.NEUTRAL,
                    icon = if (state.protectionEnabled) Icons.Filled.CheckCircle else Icons.Filled.RemoveCircleOutline,
                )
                StatusChip(
                    text = if (state.serviceProtectionActive) "Service active" else "Service inactive",
                    tone = if (state.serviceProtectionActive) StatusTone.ACTIVE else StatusTone.WARNING,
                    icon = if (state.serviceProtectionActive) Icons.Filled.CheckCircle else Icons.Filled.WarningAmber,
                )
                StatusChip(
                    text = if (state.permissions.accessibilityGranted) {
                        "Accessibility ready"
                    } else {
                        "Accessibility needed"
                    },
                    tone = if (state.permissions.accessibilityGranted) StatusTone.ACTIVE else StatusTone.WARNING,
                    icon = if (state.permissions.accessibilityGranted) Icons.Filled.CheckCircle else Icons.Filled.WarningAmber,
                )
            }

            if (!state.permissions.accessibilityGranted) {
                Spacer(Modifier.height(14.dp))
                PermissionCard(
                    title = "Accessibility service",
                    description = "Required to detect Reels, Shorts, feeds & browser URLs.",
                    granted = false,
                    actionLabel = "Enable",
                    onAction = onOpenAccessibilitySettings,
                )
            }

            if (!state.permissions.overlayGranted) {
                Spacer(Modifier.height(12.dp))
                PermissionCard(
                    title = "Overlay permission",
                    description = "Displays the calm blocking card over distracting screens.",
                    granted = false,
                    actionLabel = "Enable",
                    onAction = onOpenOverlaySettings,
                )
            }

            if (!state.permissions.usageAccessGranted) {
                Spacer(Modifier.height(12.dp))
                PermissionCard(
                    title = "Usage access",
                    description = "Measures screen time and detects endless scrolling.",
                    granted = false,
                    actionLabel = "Enable",
                    onAction = onOpenUsageAccessSettings,
                )
            }
        }
    }
}

/** Balanced bento summary of today's live numbers. */
@Composable
private fun StatisticsBentoGrid(statistics: DailyStatistics?) {
    if (statistics == null) {
        LoadingState(label = "Loading statistics...")
        return
    }
    val totalBlocked = statistics.blockedReels + statistics.blockedShorts + statistics.blockedWebsites
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile(
                label = "Screen time",
                value = formatDuration(statistics.screenTimeMillis),
                icon = Icons.Filled.Schedule,
                modifier = Modifier.weight(1f),
            )
            StatTile(
                label = "Total blocked",
                value = totalBlocked.toString(),
                icon = Icons.Filled.Shield,
                modifier = Modifier.weight(1f),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile(
                label = "Scroll stops",
                value = statistics.scrollInterruptions.toString(),
                icon = Icons.Filled.Timeline,
                modifier = Modifier.weight(1f),
            )
            StatTile(
                label = "Breaks taken",
                value = statistics.breaksTaken.toString(),
                icon = Icons.Filled.Coffee,
                modifier = Modifier.weight(1f),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile(
                label = "Blocked websites",
                value = statistics.blockedWebsites.toString(),
                icon = Icons.Filled.Public,
                modifier = Modifier.weight(1f),
            )
            StatTile(
                label = "Reels & Shorts",
                value = (statistics.blockedReels + statistics.blockedShorts).toString(),
                icon = Icons.Filled.Block,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/** Compact summary of the top 4 protected apps with monogram badges. */
@Composable
private fun ProtectedAppsSummaryCard(
    apps: List<ProtectedAppUi>,
    onOpenAntiReels: () -> Unit,
) {
    FocusGateCard {
        if (apps.isEmpty()) {
            EmptyState(
                title = "No applications yet",
                message = "FocusGate creates a configuration for every supported application.",
                icon = Icons.Filled.Info,
            )
        } else {
            apps.take(PREVIEW_APP_COUNT).forEachIndexed { index, app ->
                if (index > 0) {
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 4.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fgClickable(onOpenAntiReels)
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (app.enabled) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = app.displayName.take(1).uppercase(Locale.getDefault()),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (app.enabled) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = app.displayName,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = if (app.installed) app.verification.label else "Not installed",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    StatusChip(
                        text = if (app.enabled) "Protected" else "Off",
                        tone = if (app.enabled) StatusTone.ACTIVE else StatusTone.NEUTRAL,
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            NavigationRow(
                title = "Manage all ${apps.size} apps",
                subtitle = "Customize Reels, Shorts & feed rules",
                icon = Icons.Filled.AutoAwesomeMotion,
                onClick = onOpenAntiReels,
            )
        }
    }
}

@Composable
private fun AppUsageRow(usage: AppUsageUi) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = usage.displayName,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = usage.packageName,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        StatusChip(
            text = formatDuration(usage.foregroundMillis),
            tone = StatusTone.INFO,
        )
    }
}

/** Effortless focus session card with pill progress bar and rounded CTA. */
@Composable
private fun FocusSessionCard(
    state: HomeUiState,
    onSelectDuration: (Int) -> Unit,
    onStart: () -> Unit,
    onEnd: () -> Unit,
) {
    FocusGateCard {
        val session = state.activeSession
        if (session != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Session active",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = formatCountdown(state.sessionRemainingMillis),
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                StatusChip(
                    text = "${session.blockedPackages.size} apps locked",
                    tone = StatusTone.ACTIVE,
                )
            }
            Spacer(Modifier.height(14.dp))
            LinearProgressIndicator(
                progress = { state.sessionProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(50)),
            )
            Spacer(Modifier.height(16.dp))
            OutlinedButton(
                onClick = onEnd,
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text("End session")
            }
        } else {
            Text(
                text = "Lock distracting apps",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Pick a duration to block every enabled app in AntiReels.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (state.staleSession != null) {
                Spacer(Modifier.height(10.dp))
                InfoBanner(
                    text = "Your previous focus session finished and was closed automatically.",
                    icon = Icons.Filled.Info,
                )
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(15, 30, 60).forEach { minutes ->
                    FilterChip(
                        selected = state.selectedDurationMinutes == minutes,
                        onClick = { onSelectDuration(minutes) },
                        shape = RoundedCornerShape(50),
                        label = { Text("$minutes min") },
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Button(
                onClick = onStart,
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text("Start focus session")
            }
        }
    }
}

private const val PREVIEW_APP_COUNT = 4

private fun formatDuration(millis: Long): String {
    if (millis <= 0L) return "0m"
    val totalMinutes = millis / 60_000L
    if (totalMinutes < 1L) return "<1m"
    val hours = totalMinutes / 60L
    val minutes = totalMinutes % 60L
    return if (hours > 0L) {
        String.format(Locale.getDefault(), "%dh %02dm", hours, minutes)
    } else {
        String.format(Locale.getDefault(), "%dm", minutes)
    }
}

private fun formatCountdown(millis: Long): String {
    val totalSeconds = (millis / 1_000L).coerceAtLeast(0L)
    val hours = totalSeconds / 3_600L
    val minutes = (totalSeconds % 3_600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.getDefault(), "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.getDefault(), "%d:%02d", minutes, seconds)
    }
}

package com.focusgate.presentation.antiscroll

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.focusgate.core.model.AntiScrollConfig
import com.focusgate.core.model.FocusSession
import com.focusgate.core.model.FocusSessionStatus
import com.focusgate.core.model.InterventionIntensity
import com.focusgate.core.model.SupportedApp
import com.focusgate.presentation.components.EmptyState
import com.focusgate.presentation.components.ErrorState
import com.focusgate.presentation.components.FocusGateCard
import com.focusgate.presentation.components.LoadingState
import com.focusgate.presentation.components.SectionHeader
import com.focusgate.presentation.components.SettingsRow
import com.focusgate.presentation.components.StatTile
import com.focusgate.presentation.components.StatusChip
import com.focusgate.presentation.components.StatusTone
import com.focusgate.presentation.components.SwitchRow
import com.focusgate.presentation.components.fgClickable
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

/**
 * The AntiScroll section: flat daily metrics, progressive-disclosure limits,
 * segmented intensity control, monitored apps, focus sessions, and reminders.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AntiScrollScreen(
    modifier: Modifier = Modifier,
    viewModel: AntiScrollViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val errorMessage = state.errorMessage

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Text(
                            text = "AntiScroll",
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
    ) { innerPadding ->
        if (state.isLoading) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                verticalArrangement = Arrangement.Center,
            ) {
                LoadingState(label = "Loading your AntiScroll settings...")
            }
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            if (errorMessage != null) {
                item(key = "error") {
                    ErrorState(message = errorMessage)
                }
            }

            item(key = "today") {
                TodaySection(state)
            }

            item(key = "limits") {
                LimitsSection(state.config, viewModel)
            }

            item(key = "intensity") {
                InterventionIntensitySection(state.config, viewModel)
            }

            item(key = "monitored") {
                MonitoredAppsSection(state, viewModel)
            }

            item(key = "session") {
                FocusSessionSection(state, viewModel)
            }

            item(key = "sessions") {
                RecentSessionsSection(state.recentSessions, viewModel)
            }

            item(key = "reminders") {
                RemindersSection(state, viewModel)
            }
        }
    }
}

// --------------------------------------------------------------------- today

@Composable
private fun TodaySection(state: AntiScrollUiState) {
    val statistics = state.todayStatistics
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionHeader(
            title = "Today",
            subtitle = "Live figures recorded on this device",
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile(
                label = "Screen time",
                value = statistics?.let { formatMillis(it.screenTimeMillis) } ?: NOT_AVAILABLE,
                icon = Icons.Filled.Schedule,
                modifier = Modifier.weight(1f),
            )
            StatTile(
                label = "Scroll stops",
                value = statistics?.scrollInterruptions?.toString() ?: NOT_AVAILABLE,
                icon = Icons.Filled.Speed,
                modifier = Modifier.weight(1f),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile(
                label = "Breaks taken",
                value = statistics?.breaksTaken?.toString() ?: NOT_AVAILABLE,
                icon = Icons.Filled.SelfImprovement,
                modifier = Modifier.weight(1f),
            )
            StatTile(
                label = "Apps used",
                value = statistics?.distinctApps?.toString() ?: NOT_AVAILABLE,
                icon = Icons.Filled.Apps,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

// -------------------------------------------------------------------- limits

@Composable
private fun LimitsSection(config: AntiScrollConfig, viewModel: AntiScrollViewModel) {
    var showAdvanced by rememberSaveable { mutableStateOf(false) }

    FocusGateCard {
        SectionHeader(
            title = "Limits",
            subtitle = "Saved automatically as you adjust",
        )
        Spacer(Modifier.height(6.dp))

        LimitSlider(
            title = "Max continuous scrolling",
            description = "Intervenes after uninterrupted scrolling.",
            value = config.maxContinuousScrollMinutes,
            range = 1..30,
            valueLabel = formatMinutes(config.maxContinuousScrollMinutes),
            onCommit = viewModel::setMaxContinuousScrollMinutes,
        )

        LimitSlider(
            title = "Max daily usage",
            description = "Daily foreground limit per monitored app.",
            value = config.maxDailyUsageMinutes,
            range = 15..480,
            valueLabel = formatMinutes(config.maxDailyUsageMinutes),
            onCommit = viewModel::setMaxDailyUsageMinutes,
        )

        Spacer(Modifier.height(4.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .fgClickable { showAdvanced = !showAdvanced }
                .padding(top = 12.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (showAdvanced) "Hide fine-tuning" else "Fine-tune timing (4)",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = if (showAdvanced) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                contentDescription = if (showAdvanced) "Collapse timing options" else "Expand timing options",
                tint = MaterialTheme.colorScheme.primary,
            )
        }

        AnimatedVisibility(
            visible = showAdvanced,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            Column(modifier = Modifier.padding(top = 6.dp)) {
                LimitSlider(
                    title = "Break interval",
                    description = "Recommended break duration between sessions.",
                    value = config.breakIntervalMinutes,
                    range = 5..120,
                    valueLabel = formatMinutes(config.breakIntervalMinutes),
                    onCommit = viewModel::setBreakIntervalMinutes,
                )

                LimitSlider(
                    title = "Warning threshold",
                    description = "When a gentle heads-up appears.",
                    value = config.warningThresholdPercent,
                    range = 50..100,
                    valueLabel = "${config.warningThresholdPercent}%",
                    onCommit = viewModel::setWarningThresholdPercent,
                )

                LimitSlider(
                    title = "Cooldown after intervention",
                    description = "How long FocusGate stays quiet afterwards.",
                    value = config.cooldownMinutes,
                    range = 1..120,
                    valueLabel = formatMinutes(config.cooldownMinutes),
                    onCommit = viewModel::setCooldownMinutes,
                )

                LimitSlider(
                    title = "Prolonged scroll warning",
                    description = "Suggests a break after continuous scrolling.",
                    value = config.prolongedScrollWarningMinutes,
                    range = 1..30,
                    valueLabel = formatMinutes(config.prolongedScrollWarningMinutes),
                    onCommit = viewModel::setProlongedScrollWarningMinutes,
                )
            }
        }
    }
}

@Composable
private fun LimitSlider(
    title: String,
    description: String,
    value: Int,
    range: IntRange,
    valueLabel: String,
    onCommit: (Int) -> Unit,
) {
    var dragging by remember { mutableStateOf(false) }
    var sliderValue by remember { mutableFloatStateOf(value.toFloat()) }

    LaunchedEffect(value) {
        if (!dragging) sliderValue = value.toFloat()
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        SettingsRow(
            title = title,
            description = description,
            trailing = {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Text(
                        text = valueLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    )
                }
            },
        )
        Slider(
            value = sliderValue,
            onValueChange = { raw ->
                dragging = true
                sliderValue = raw.roundToInt()
                    .coerceIn(range.first, range.last)
                    .toFloat()
            },
            onValueChangeFinished = {
                dragging = false
                onCommit(sliderValue.roundToInt())
            },
            valueRange = range.first.toFloat()..range.last.toFloat(),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

// ----------------------------------------------------------------- intensity

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InterventionIntensitySection(
    config: AntiScrollConfig,
    viewModel: AntiScrollViewModel,
) {
    FocusGateCard {
        SectionHeader(
            title = "Intervention intensity",
            subtitle = "How firmly FocusGate steps in at your limit",
        )
        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            InterventionIntensity.entries.forEach { intensity ->
                val selected = config.interventionIntensity == intensity
                val bg by animateColorAsState(
                    targetValue = if (selected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    label = "intensity-bg",
                )
                val fg by animateColorAsState(
                    targetValue = if (selected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    label = "intensity-fg",
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(bg)
                        .fgClickable { viewModel.setInterventionIntensity(intensity) }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = intensity.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = fg,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .padding(12.dp),
        ) {
            Text(
                text = config.interventionIntensity.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(Modifier.height(10.dp))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            StatusChip(
                text = "Warns at ${config.warningThresholdPercent}%",
                tone = StatusTone.INFO,
            )
            StatusChip(
                text = "Cooldown ${formatMinutes(config.cooldownMinutes)}",
                tone = StatusTone.NEUTRAL,
                icon = Icons.Filled.Timer,
            )
        }
    }
}

// ------------------------------------------------------------ monitored apps

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MonitoredAppsSection(state: AntiScrollUiState, viewModel: AntiScrollViewModel) {
    FocusGateCard {
        SectionHeader(
            title = "Monitored apps",
            subtitle = "Choose which apps watch scrolling behaviour",
            trailing = {
                StatusChip(
                    text = "${state.config.monitoredPackages.size} selected",
                    tone = if (state.config.monitoredPackages.isEmpty()) {
                        StatusTone.NEUTRAL
                    } else {
                        StatusTone.ACTIVE
                    },
                )
            },
        )
        Spacer(Modifier.height(12.dp))
        if (state.knownApps.isEmpty()) {
            EmptyState(
                title = "No applications known yet",
                message = "FocusGate has no application configuration to offer.",
                icon = Icons.Filled.Apps,
            )
        } else {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                state.knownApps.forEach { app ->
                    MonitoredAppChip(
                        app = app,
                        monitored = app.packageName in state.config.monitoredPackages,
                        onToggle = { monitored ->
                            viewModel.setPackageMonitored(app.packageName, monitored)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun MonitoredAppChip(
    app: SupportedApp,
    monitored: Boolean,
    onToggle: (Boolean) -> Unit,
) {
    FilterChip(
        selected = monitored,
        onClick = { onToggle(!monitored) },
        shape = RoundedCornerShape(50),
        label = { Text(app.displayName) },
        leadingIcon = if (monitored) {
            {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
            }
        } else {
            null
        },
    )
}

// ------------------------------------------------------------- focus sessions

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FocusSessionSection(state: AntiScrollUiState, viewModel: AntiScrollViewModel) {
    val session = state.activeSession
    val sessionActive = session != null && session.isActive(state.now)

    var selectedDuration by rememberSaveable { mutableIntStateOf(30) }
    var note by rememberSaveable { mutableStateOf("") }
    var startedSessionId by remember { mutableStateOf<Long?>(null) }

    LaunchedEffect(session?.id) {
        val id = session?.id
        if (id != null && id != startedSessionId) {
            startedSessionId = id
            note = ""
        }
    }

    FocusGateCard {
        SectionHeader(
            title = "Focus session",
            subtitle = if (sessionActive) {
                "Blocking ${state.enabledPackages.size} enabled apps right now."
            } else {
                "Temporarily lock enabled apps for deep focus."
            },
            trailing = session?.let {
                {
                    StatusChip(
                        text = statusLabel(it.status),
                        tone = statusTone(it.status, sessionActive),
                        icon = if (sessionActive) Icons.Filled.Bolt else Icons.Filled.Stop,
                    )
                }
            },
        )

        if (session != null) {
            Spacer(Modifier.height(14.dp))
            LinearProgressIndicator(
                progress = { session.progress(state.now) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(50)),
            )
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (sessionActive) {
                        "${formatClock(session.remainingMillis(state.now))} remaining"
                    } else {
                        "This session has ended."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = "${session.plannedDurationMinutes} min · ${session.interruptions} interruptions",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(12.dp))
            OutlinedButton(
                onClick = { viewModel.endSession(session.id) },
                enabled = sessionActive,
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
            ) {
                Icon(Icons.Filled.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("End session")
            }
        }

        if (session == null || !sessionActive) {
            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            Spacer(Modifier.height(12.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                SESSION_DURATIONS.forEach { minutes ->
                    FilterChip(
                        selected = selectedDuration == minutes,
                        onClick = { selectedDuration = minutes },
                        shape = RoundedCornerShape(50),
                        label = { Text("$minutes min") },
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Note (optional)") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(14.dp))
            Button(
                onClick = { viewModel.startSession(selectedDuration, note) },
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Start $selectedDuration min session")
            }
        }
    }
}

@Composable
private fun RecentSessionsSection(
    sessions: List<FocusSession>,
    viewModel: AntiScrollViewModel,
) {
    FocusGateCard {
        SectionHeader(
            title = "Recent sessions",
            subtitle = "Recorded focus sessions",
        )
        Spacer(Modifier.height(6.dp))
        if (sessions.isEmpty()) {
            EmptyState(
                title = "No sessions yet",
                message = "Start a focus session and it will appear here.",
                icon = Icons.Filled.Bolt,
            )
        } else {
            sessions.forEachIndexed { index, session ->
                if (index > 0) {
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 4.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = formatTimestamp(session.startedAt),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "${session.plannedDurationMinutes} min · " +
                                "${statusLabel(session.status)} · ${session.interruptions} interruptions",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = { viewModel.deleteSession(session.id) }) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = "Delete session",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ reminders

@Composable
private fun RemindersSection(state: AntiScrollUiState, viewModel: AntiScrollViewModel) {
    FocusGateCard {
        SectionHeader(
            title = "Reminders",
            subtitle = "How FocusGate nudges you to pause",
        )
        Spacer(Modifier.height(4.dp))
        SwitchRow(
            title = "Break reminders",
            description = "Send a gentle notification when a break is due.",
            checked = state.config.remindersEnabled,
            onCheckedChange = { viewModel.setNotificationRemindersEnabled(it) },
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
        SwitchRow(
            title = "Prolonged scrolling warnings",
            description = "Warn after ${formatMinutes(state.config.prolongedScrollWarningMinutes)} of scrolling.",
            checked = state.breakRemindersEnabled,
            onCheckedChange = { viewModel.setBreakRemindersEnabled(it) },
        )
    }
}

// ------------------------------------------------------------------- helpers

private val SESSION_DURATIONS = listOf(15, 30, 60, 120)

private const val NOT_AVAILABLE = "—"

private fun formatMillis(millis: Long): String {
    val totalMinutes = millis / 60_000L
    val hours = totalMinutes / 60L
    val minutes = totalMinutes % 60L
    return when {
        hours > 0L -> "${hours}h ${minutes}m"
        minutes > 0L -> "${minutes}m"
        else -> "0m"
    }
}

private fun formatMinutes(minutes: Int): String {
    if (minutes < 60) return "$minutes min"
    val hours = minutes / 60
    val rest = minutes % 60
    return if (rest == 0) "$hours h" else "$hours h $rest min"
}

private fun formatClock(millis: Long): String {
    val totalSeconds = millis / 1_000L
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return "$minutes:${seconds.toString().padStart(2, '0')}"
}

private fun formatTimestamp(epochMillis: Long): String =
    Instant.ofEpochMilli(epochMillis)
        .atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("d MMM, HH:mm"))

private fun statusLabel(status: FocusSessionStatus): String = when (status) {
    FocusSessionStatus.ACTIVE -> "Active"
    FocusSessionStatus.COMPLETED -> "Completed"
    FocusSessionStatus.CANCELLED -> "Cancelled"
    FocusSessionStatus.INTERRUPTED -> "Interrupted"
}

private fun statusTone(status: FocusSessionStatus, isActive: Boolean): StatusTone = when {
    isActive -> StatusTone.ACTIVE
    status == FocusSessionStatus.INTERRUPTED -> StatusTone.WARNING
    status == FocusSessionStatus.COMPLETED -> StatusTone.NEUTRAL
    else -> StatusTone.NEUTRAL
}

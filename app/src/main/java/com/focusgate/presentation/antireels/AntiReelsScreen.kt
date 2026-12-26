package com.focusgate.presentation.antireels

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesomeMotion
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.focusgate.core.model.AppConfiguration
import com.focusgate.core.model.ContentSection
import com.focusgate.core.model.FeedRedirect
import com.focusgate.core.model.SupportedApp
import com.focusgate.core.model.VerificationStatus
import com.focusgate.data.local.db.entity.BlockingRuleEntity
import com.focusgate.presentation.components.EmptyState
import com.focusgate.presentation.components.ErrorState
import com.focusgate.presentation.components.FocusGateCard
import com.focusgate.presentation.components.InfoBanner
import com.focusgate.presentation.components.LoadingState
import com.focusgate.presentation.components.SectionHeader
import com.focusgate.presentation.components.StatusChip
import com.focusgate.presentation.components.StatusTone
import com.focusgate.presentation.components.SwitchRow
import com.focusgate.presentation.components.VerificationBadge
import com.focusgate.presentation.components.fgClickable
import com.focusgate.presentation.theme.DarkHeroEnd
import com.focusgate.presentation.theme.DarkHeroStart
import com.focusgate.presentation.theme.LightHeroEnd
import com.focusgate.presentation.theme.LightHeroStart
import java.util.Locale

/**
 * AntiReels - clean, collapsible control centre for short-form content blocking.
 *
 * Every primary app starts collapsed for easy scanning. Users can toggle an app in one
 * tap or expand it to customize per-section rules.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AntiReelsScreen(
    modifier: Modifier = Modifier,
    viewModel: AntiReelsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showMoreApps by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        modifier = modifier,
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Text(
                            text = "AntiReels",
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
        val errorMessage = state.errorMessage
        when {
            state.isLoading -> LoadingState(modifier = Modifier.padding(innerPadding))

            errorMessage != null && state.primaryApps.isEmpty() -> ErrorState(
                message = errorMessage,
                modifier = Modifier.padding(innerPadding),
            )

            state.primaryApps.isEmpty() -> EmptyState(
                title = "No applications yet",
                message = "FocusGate does not know any application to protect yet.",
                modifier = Modifier.padding(innerPadding),
            )

            else -> {
                val controlsEnabled = state.blockShortFormEnabled
                val enabledCount = state.primaryApps.count { it.configuration.enabled }
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    item(key = "master") {
                        MasterSwitchHeroCard(
                            enabled = state.blockShortFormEnabled,
                            enabledAppsCount = enabledCount,
                            totalAppsCount = state.primaryApps.size,
                            onEnabledChange = viewModel::setBlockShortFormEnabled,
                        )
                    }

                    if (errorMessage != null) {
                        item(key = "error") {
                            InfoBanner(text = errorMessage)
                        }
                    }

                    item(key = "apps-header") {
                        SectionHeader(
                            title = "Applications",
                            subtitle = "Toggle directly or tap an app to customize rules.",
                        )
                    }

                    items(
                        items = state.primaryApps,
                        key = { it.app.packageName },
                    ) { appUi ->
                        when (appUi.app) {
                            SupportedApp.INSTAGRAM -> CollapsibleAppCard(
                                appUi = appUi,
                                controlsEnabled = controlsEnabled,
                                onToggleApp = { viewModel.setAppEnabled(appUi.app.packageName, it) },
                            ) { configuration ->
                                InstagramOptions(configuration, controlsEnabled, viewModel)
                            }

                            SupportedApp.YOUTUBE -> CollapsibleAppCard(
                                appUi = appUi,
                                controlsEnabled = controlsEnabled,
                                onToggleApp = { viewModel.setAppEnabled(appUi.app.packageName, it) },
                            ) { configuration ->
                                YouTubeOptions(configuration, controlsEnabled, viewModel)
                            }

                            SupportedApp.FACEBOOK -> CollapsibleAppCard(
                                appUi = appUi,
                                controlsEnabled = controlsEnabled,
                                onToggleApp = { viewModel.setAppEnabled(appUi.app.packageName, it) },
                            ) { configuration ->
                                FacebookOptions(configuration, controlsEnabled, viewModel)
                            }

                            SupportedApp.REDDIT -> CollapsibleAppCard(
                                appUi = appUi,
                                controlsEnabled = controlsEnabled,
                                onToggleApp = { viewModel.setAppEnabled(appUi.app.packageName, it) },
                            ) { configuration ->
                                RedditOptions(configuration, controlsEnabled, viewModel)
                            }

                            SupportedApp.LINKEDIN -> CollapsibleAppCard(
                                appUi = appUi,
                                controlsEnabled = controlsEnabled,
                                onToggleApp = { viewModel.setAppEnabled(appUi.app.packageName, it) },
                            ) { configuration ->
                                LinkedInOptions(configuration, controlsEnabled, viewModel)
                            }

                            else -> AdditionalAppCard(
                                appUi = appUi,
                                controlsEnabled = controlsEnabled,
                                onToggleApp = { viewModel.setAppEnabled(appUi.app.packageName, it) },
                            )
                        }
                    }

                    item(key = "show-more") {
                        OutlinedButton(
                            onClick = { showMoreApps = !showMoreApps },
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                        ) {
                            Icon(
                                imageVector = if (showMoreApps) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                contentDescription = null,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(if (showMoreApps) "Show fewer apps" else "Show more apps")
                        }
                    }

                    item(key = "more-apps") {
                        AnimatedVisibility(
                            visible = showMoreApps,
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut() + shrinkVertically(),
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                SectionHeader(
                                    title = "More applications",
                                    subtitle = "Detectors that are not verified against the live app yet.",
                                )
                                state.additionalApps.forEach { appUi ->
                                    AdditionalAppCard(
                                        appUi = appUi,
                                        controlsEnabled = controlsEnabled,
                                        onToggleApp = { viewModel.setAppEnabled(appUi.app.packageName, it) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- master switch

@Composable
private fun MasterSwitchHeroCard(
    enabled: Boolean,
    enabledAppsCount: Int,
    totalAppsCount: Int,
    onEnabledChange: (Boolean) -> Unit,
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val borderColor by animateColorAsState(
        targetValue = if (enabled) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
        } else {
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
        },
        label = "antireels-hero-border",
    )
    val heroBrush = if (enabled) {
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

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, borderColor),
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
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (enabled) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesomeMotion,
                        contentDescription = null,
                        tint = if (enabled) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Block Reels/Shorts",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = if (enabled) {
                            "Master switch active for all app rules"
                        } else {
                            "Short-form video blocking is paused"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(10.dp))
                Switch(
                    checked = enabled,
                    onCheckedChange = onEnabledChange,
                )
            }
            Spacer(Modifier.height(12.dp))
            StatusChip(
                text = "$enabledAppsCount of $totalAppsCount apps enabled",
                tone = if (enabled && enabledAppsCount > 0) StatusTone.ACTIVE else StatusTone.NEUTRAL,
            )
            if (!enabled) {
                Spacer(Modifier.height(10.dp))
                InfoBanner(
                    text = "Turn the master switch back on to activate your per-app rules.",
                )
            }
        }
    }
}

// ------------------------------------------------------------ collapsible app card

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CollapsibleAppCard(
    appUi: AntiReelsAppUi,
    controlsEnabled: Boolean,
    onToggleApp: (Boolean) -> Unit,
    options: @Composable ColumnScope.(AppConfiguration) -> Unit,
) {
    val configuration = appUi.configuration
    val alpha = if (controlsEnabled) 1f else 0.6f
    var expanded by rememberSaveable(appUi.app.packageName) { mutableStateOf(false) }
    var showRuleList by rememberSaveable(appUi.app.packageName) { mutableStateOf(false) }

    FocusGateCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .fgClickable { expanded = !expanded },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        if (configuration.enabled && controlsEnabled) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = appUi.app.displayName.take(1).uppercase(Locale.getDefault()),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (configuration.enabled && controlsEnabled) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = appUi.app.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha),
                )
                Text(
                    text = appUi.app.primaryDistraction,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha),
                )
            }
            Spacer(Modifier.width(8.dp))
            Switch(
                checked = configuration.enabled,
                onCheckedChange = onToggleApp,
                enabled = controlsEnabled,
            )
        }

        Spacer(Modifier.height(10.dp))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            VerificationBadge(appUi.app.verification)
            if (appUi.installed) {
                StatusChip(
                    text = "Installed",
                    tone = StatusTone.ACTIVE,
                    icon = Icons.Filled.CheckCircle,
                )
            } else {
                StatusChip(
                    text = "Not installed",
                    tone = StatusTone.NEUTRAL,
                    icon = Icons.Filled.RemoveCircleOutline,
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .fgClickable { expanded = !expanded }
                .padding(top = 10.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (expanded) "Hide rules" else "Customize rules",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                contentDescription = if (expanded) "Collapse rules" else "Expand rules",
                tint = MaterialTheme.colorScheme.primary,
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            Column(modifier = Modifier.padding(top = 8.dp)) {
                if (appUi.app.verification == VerificationStatus.REQUIRES_APP_SPECIFIC_WORK) {
                    InfoBanner(
                        text = "These rules are not verified against the live ${appUi.app.displayName} app yet.",
                    )
                    Spacer(Modifier.height(8.dp))
                }

                options(configuration)

                Spacer(Modifier.height(4.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                TextButton(
                    onClick = { showRuleList = !showRuleList },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        if (showRuleList) {
                            "Hide active rule list"
                        } else {
                            "Show active rule list (${appUi.rules.size})"
                        },
                    )
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        imageVector = if (showRuleList) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = null,
                    )
                }

                AnimatedVisibility(visible = showRuleList) {
                    RuleList(rules = appUi.rules)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdditionalAppCard(
    appUi: AntiReelsAppUi,
    controlsEnabled: Boolean,
    onToggleApp: (Boolean) -> Unit,
) {
    FocusGateCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = appUi.app.displayName.take(1).uppercase(Locale.getDefault()),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = appUi.app.displayName,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = appUi.app.primaryDistraction,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = appUi.configuration.enabled,
                onCheckedChange = onToggleApp,
                enabled = controlsEnabled,
            )
        }
        Spacer(Modifier.height(10.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            VerificationBadge(appUi.app.verification)
            if (appUi.installed) {
                StatusChip(
                    text = "Installed",
                    tone = StatusTone.ACTIVE,
                    icon = Icons.Filled.CheckCircle,
                )
            } else {
                StatusChip(
                    text = "Not installed",
                    tone = StatusTone.NEUTRAL,
                    icon = Icons.Filled.RemoveCircleOutline,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        InfoBanner(
            text = "Detector rules for ${appUi.app.displayName} are not verified against the live app yet.",
        )
    }
}

// -------------------------------------------------------------------- Instagram

@Composable
private fun InstagramOptions(
    configuration: AppConfiguration,
    enabled: Boolean,
    viewModel: AntiReelsViewModel,
) {
    val packageName = SupportedApp.INSTAGRAM.packageName

    SwitchRow(
        title = "Hide Reels on Home",
        description = "Removes the Reels entry point from the Instagram home screen.",
        checked = configuration.hideReelsOnHome,
        onCheckedChange = { viewModel.setHideReelsOnHome(packageName, it) },
        enabled = enabled,
    )

    SwitchRow(
        title = "Block Main Feed",
        description = "Blocks the Instagram main feed. Stories stay visible.",
        checked = configuration.blockMainFeed,
        onCheckedChange = { viewModel.setBlockMainFeed(packageName, it) },
        enabled = enabled,
    )

    if (configuration.blockMainFeed) {
        ChoiceGroup(
            title = "When the main feed is blocked",
            description = "Choose what opens instead of the feed.",
            labels = listOf("Hide Feed", "Auto-open DMs"),
            selectedIndex = if (configuration.autoOpenDirectMessages) 1 else 0,
            enabled = enabled,
            onSelect = { index ->
                viewModel.setAutoOpenDirectMessages(packageName, index == 1)
            },
        )

        SwitchRow(
            title = "Allow Reels in DMs",
            description = "Lets Reels opened from a chat thread play normally.",
            checked = configuration.allowReelsInDirectMessages,
            onCheckedChange = { viewModel.setAllowReelsInDirectMessages(packageName, it) },
            enabled = enabled,
        )
    }

    SwitchRow(
        title = "Block Stories",
        description = "Hides the Stories tray and story viewer.",
        checked = configuration.blockStories,
        onCheckedChange = { viewModel.setBlockStories(packageName, it) },
        enabled = enabled,
    )

    SwitchRow(
        title = "Block Post Comments",
        description = "Blocks the comment sheet under posts.",
        checked = configuration.blockPostComments,
        onCheckedChange = { viewModel.setBlockPostComments(packageName, it) },
        enabled = enabled,
    )

    SwitchRow(
        title = "Hide Explore Feed",
        description = "Removes the Explore grid.",
        checked = configuration.hideExploreFeed,
        onCheckedChange = { viewModel.setHideExploreFeed(packageName, it) },
        enabled = enabled,
    )

    SwitchRow(
        title = "Keep Search Functional",
        description = "Keeps Instagram search reachable.",
        checked = configuration.keepSearchFunctional,
        onCheckedChange = { viewModel.setKeepSearchFunctional(packageName, it) },
        enabled = enabled,
    )
}

// ----------------------------------------------------------------------- YouTube

@Composable
private fun YouTubeOptions(
    configuration: AppConfiguration,
    enabled: Boolean,
    viewModel: AntiReelsViewModel,
) {
    val packageName = SupportedApp.YOUTUBE.packageName

    SwitchRow(
        title = "Block Shorts",
        description = "Prevents the vertical Shorts feed from opening.",
        checked = configuration.blockShortsFeed,
        onCheckedChange = { viewModel.setBlockShortsFeed(packageName, it) },
        enabled = enabled,
    )

    SwitchRow(
        title = "Hide Shorts Shelf",
        description = "Removes the Shorts shelf from the regular feed.",
        checked = configuration.hideShortsShelf,
        onCheckedChange = { viewModel.setHideShortsShelf(packageName, it) },
        enabled = enabled,
    )

    SwitchRow(
        title = "Prevent Shorts Feed Access",
        description = "Blocks the Shorts player even from direct links.",
        checked = configuration.blockReelsPlayer,
        onCheckedChange = { viewModel.setBlockReelsPlayer(packageName, it) },
        enabled = enabled,
    )

    Spacer(Modifier.height(6.dp))
    InfoBanner(
        text = "Regular videos, subscriptions, search, playlists and channels stay available.",
    )
}

// --------------------------------------------------------------------- Facebook

@Composable
private fun FacebookOptions(
    configuration: AppConfiguration,
    enabled: Boolean,
    viewModel: AntiReelsViewModel,
) {
    val packageName = SupportedApp.FACEBOOK.packageName

    SwitchRow(
        title = "Block the main feed",
        description = "Blocks the Facebook home feed.",
        checked = configuration.blockMainFeed,
        onCheckedChange = { viewModel.setBlockMainFeed(packageName, it) },
        enabled = enabled,
    )

    if (configuration.blockMainFeed) {
        ChoiceGroup(
            title = "Redirect destination",
            description = "Where FocusGate sends you instead of the feed.",
            labels = listOf(FeedRedirect.HOME.label, FeedRedirect.PROFILE.label),
            selectedIndex = when (configuration.feedRedirect) {
                FeedRedirect.HOME -> 0
                FeedRedirect.PROFILE -> 1
                FeedRedirect.MESSAGES -> -1
            },
            enabled = enabled,
            onSelect = { index ->
                viewModel.setFeedRedirect(
                    packageName,
                    if (index == 1) FeedRedirect.PROFILE else FeedRedirect.HOME,
                )
            },
        )
    }

    SwitchRow(
        title = "Allow Reels in messages",
        description = "Reels opened inside chat threads stay available.",
        checked = configuration.allowReelsInDirectMessages,
        onCheckedChange = { viewModel.setAllowReelsInDirectMessages(packageName, it) },
        enabled = enabled,
    )
}

// ----------------------------------------------------------------------- Reddit

@Composable
private fun RedditOptions(
    configuration: AppConfiguration,
    enabled: Boolean,
    viewModel: AntiReelsViewModel,
) {
    val packageName = SupportedApp.REDDIT.packageName

    SwitchRow(
        title = "Block the main feed",
        description = "Blocks the Reddit home feed.",
        checked = configuration.blockMainFeed,
        onCheckedChange = { viewModel.setBlockMainFeed(packageName, it) },
        enabled = enabled,
    )

    SwitchRow(
        title = "Hide distracting content",
        description = "Hides individual distracting posts.",
        checked = configuration.hideDistractingContent,
        onCheckedChange = { viewModel.setHideDistractingContent(packageName, it) },
        enabled = enabled,
    )

    SwitchRow(
        title = "Prevent endless scrolling",
        description = "Stops the feed from pulling you down.",
        checked = configuration.preventEndlessScrolling,
        onCheckedChange = { viewModel.setPreventEndlessScrolling(packageName, it) },
        enabled = enabled,
    )

    SwitchRow(
        title = "Keep search",
        description = "Keeps Reddit search reachable.",
        checked = configuration.keepSearchFunctional,
        onCheckedChange = { viewModel.setKeepSearchFunctional(packageName, it) },
        enabled = enabled,
    )

    SwitchRow(
        title = "Keep messages",
        description = "Keeps Reddit chat reachable.",
        checked = configuration.preserveMessaging,
        onCheckedChange = { viewModel.setPreserveMessaging(packageName, it) },
        enabled = enabled,
    )

    SwitchRow(
        title = "Keep notifications",
        description = "Keeps notifications reachable.",
        checked = configuration.preserveNotifications,
        onCheckedChange = { viewModel.setPreserveNotifications(packageName, it) },
        enabled = enabled,
    )
}

// --------------------------------------------------------------------- LinkedIn

@Composable
private fun LinkedInOptions(
    configuration: AppConfiguration,
    enabled: Boolean,
    viewModel: AntiReelsViewModel,
) {
    val packageName = SupportedApp.LINKEDIN.packageName

    SwitchRow(
        title = "Hide the main feed",
        description = "Hides the LinkedIn home feed.",
        checked = configuration.blockMainFeed,
        onCheckedChange = { viewModel.setBlockMainFeed(packageName, it) },
        enabled = enabled,
    )

    SwitchRow(
        title = "Prevent endless scrolling",
        description = "Stops endless scrolling on the feed.",
        checked = configuration.preventEndlessScrolling,
        onCheckedChange = { viewModel.setPreventEndlessScrolling(packageName, it) },
        enabled = enabled,
    )

    SwitchRow(
        title = "Keep messaging",
        description = "Keeps LinkedIn messaging reachable.",
        checked = configuration.preserveMessaging,
        onCheckedChange = { viewModel.setPreserveMessaging(packageName, it) },
        enabled = enabled,
    )

    SwitchRow(
        title = "Keep job search",
        description = "Keeps job search reachable.",
        checked = configuration.preserveJobSearch,
        onCheckedChange = { viewModel.setPreserveJobSearch(packageName, it) },
        enabled = enabled,
    )

    SwitchRow(
        title = "Keep notifications",
        description = "Keeps notifications reachable.",
        checked = configuration.preserveNotifications,
        onCheckedChange = { viewModel.setPreserveNotifications(packageName, it) },
        enabled = enabled,
    )
}

// -------------------------------------------------------------------- rule list

@Composable
private fun RuleList(rules: List<BlockingRuleEntity>) {
    Column(
        modifier = Modifier.padding(top = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (rules.isEmpty()) {
            Text(
                text = "No rules are stored for this application yet.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            rules.forEach { rule -> RuleRow(rule) }
        }
    }
}

@Composable
private fun RuleRow(rule: BlockingRuleEntity) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = sectionLabel(rule.section),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (rule.description.isNotBlank()) {
                Text(
                    text = rule.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        val (label, tone) = when {
            !rule.enabled -> "Inactive" to StatusTone.NEUTRAL
            rule.blocked -> "Blocked" to StatusTone.DANGER
            else -> "Allowed" to StatusTone.ACTIVE
        }
        StatusChip(text = label, tone = tone)
    }
}

private fun sectionLabel(section: String): String =
    runCatching { ContentSection.valueOf(section).label }.getOrDefault(section)

// --------------------------------------------------------------- choice group

@Composable
private fun ChoiceGroup(
    title: String,
    description: String?,
    labels: List<String>,
    selectedIndex: Int,
    enabled: Boolean,
    onSelect: (Int) -> Unit,
) {
    Column(modifier = Modifier.padding(vertical = 4.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.55f),
        )
        if (!description.isNullOrBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (enabled) 1f else 0.55f),
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            labels.forEachIndexed { index, label ->
                FilterChip(
                    selected = selectedIndex == index,
                    onClick = { onSelect(index) },
                    enabled = enabled,
                    shape = RoundedCornerShape(50),
                    label = { Text(label) },
                )
            }
        }
    }
}

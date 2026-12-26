package com.focusgate.presentation.settings

import android.content.Context
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.focusgate.core.model.AppConfiguration
import com.focusgate.core.model.ContentSection
import com.focusgate.core.model.FeedRedirect
import com.focusgate.core.model.SupportedApp
import com.focusgate.data.local.db.entity.BlockingRuleEntity
import com.focusgate.data.repository.ProtectionRepository
import com.focusgate.data.repository.WebsiteRepository
import com.focusgate.presentation.components.EmptyState
import com.focusgate.presentation.components.InfoBanner
import com.focusgate.presentation.components.LoadingState
import com.focusgate.presentation.components.SettingsRow
import com.focusgate.presentation.components.StatusChip
import com.focusgate.presentation.components.StatusTone
import com.focusgate.presentation.components.SwitchRow
import com.focusgate.presentation.components.VerificationBadge
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

/** One application together with the rules that belong to it. */
data class AppRuleGroup(
    val configuration: AppConfiguration,
    val rules: List<BlockingRuleEntity>,
)

/** State of the application rules screen. */
data class SettingsAppRulesUiState(
    val loading: Boolean = true,
    val apps: List<AppRuleGroup> = emptyList(),
    val exportJson: String? = null,
    val exportFileName: String? = null,
    val importError: String? = null,
    val statusMessage: String? = null,
    /** Increases after every successful import so that the screen can close its dialog. */
    val importCompletedToken: Int = 0,
)

@HiltViewModel
class SettingsAppRulesViewModel @Inject constructor(
    private val protectionRepository: ProtectionRepository,
    private val websiteRepository: WebsiteRepository,
    @ApplicationContext private val context: Context,
) : ViewModel() {

    private data class DialogState(
        val exportJson: String? = null,
        val exportFileName: String? = null,
        val importError: String? = null,
        val statusMessage: String? = null,
        val importCompletedToken: Int = 0,
    )

    private val dialogState = MutableStateFlow(DialogState())

    /** The rules of every configured application, read through `rulesForPackage`. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val rulesFlow: Flow<List<BlockingRuleEntity>> = protectionRepository.appConfigurations
        .flatMapLatest { configurations ->
            if (configurations.isEmpty()) {
                flowOf(emptyList<BlockingRuleEntity>())
            } else {
                combine(
                    configurations.map { protectionRepository.rulesForPackage(it.packageName) },
                ) { array: Array<List<BlockingRuleEntity>> -> array.flatMap { it } }
            }
        }

    val uiState: StateFlow<SettingsAppRulesUiState> = combine(
        protectionRepository.appConfigurations,
        rulesFlow,
        dialogState,
    ) { configurations, rules, dialogs ->
        val byPackage = rules.groupBy { it.packageName }
        SettingsAppRulesUiState(
            loading = false,
            apps = configurations.map { configuration ->
                AppRuleGroup(
                    configuration = configuration,
                    rules = byPackage[configuration.packageName].orEmpty(),
                )
            },
            exportJson = dialogs.exportJson,
            exportFileName = dialogs.exportFileName,
            importError = dialogs.importError,
            statusMessage = dialogs.statusMessage,
            importCompletedToken = dialogs.importCompletedToken,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsAppRulesUiState(),
    )

    // ------------------------------------------------------------------- editing

    fun setApplicationEnabled(packageName: String, enabled: Boolean) = viewModelScope.launch {
        protectionRepository.updateAppConfiguration(packageName) { it.copy(enabled = enabled) }
    }

    fun setRuleBlocked(packageName: String, section: String, blocked: Boolean) = viewModelScope.launch {
        protectionRepository.updateAppConfiguration(packageName) { it.withRuleBlocked(section, blocked) }
    }

    fun setHideReelsOnHome(packageName: String, value: Boolean) = viewModelScope.launch {
        protectionRepository.updateAppConfiguration(packageName) { it.copy(hideReelsOnHome = value) }
    }

    fun setBlockShortsFeed(packageName: String, value: Boolean) = viewModelScope.launch {
        protectionRepository.updateAppConfiguration(packageName) { it.copy(blockShortsFeed = value) }
    }

    fun setHideShortsShelf(packageName: String, value: Boolean) = viewModelScope.launch {
        protectionRepository.updateAppConfiguration(packageName) { it.copy(hideShortsShelf = value) }
    }

    fun setAutoOpenDirectMessages(packageName: String, value: Boolean) = viewModelScope.launch {
        protectionRepository.updateAppConfiguration(packageName) {
            it.copy(autoOpenDirectMessages = value)
        }
    }

    fun setAllowReelsInDirectMessages(packageName: String, value: Boolean) = viewModelScope.launch {
        protectionRepository.updateAppConfiguration(packageName) {
            it.copy(allowReelsInDirectMessages = value)
        }
    }

    fun setHideDistractingContent(packageName: String, value: Boolean) = viewModelScope.launch {
        protectionRepository.updateAppConfiguration(packageName) {
            it.copy(hideDistractingContent = value)
        }
    }

    fun setPreventEndlessScrolling(packageName: String, value: Boolean) = viewModelScope.launch {
        protectionRepository.updateAppConfiguration(packageName) {
            it.copy(preventEndlessScrolling = value)
        }
    }

    fun setFeedRedirect(packageName: String, redirect: FeedRedirect) = viewModelScope.launch {
        protectionRepository.updateAppConfiguration(packageName) { it.copy(feedRedirect = redirect) }
    }

    // -------------------------------------------------------------------- export

    /** Builds the JSON document and writes it into the cache directory. */
    fun exportConfiguration() = viewModelScope.launch {
        val configurations = protectionRepository.appConfigurations.first()
        val rules = protectionRepository.blockingRules.first()
        val prefs = protectionRepository.currentPreferences()
        val blocked = websiteRepository.blockedDomains().sorted()
        val safe = websiteRepository.safeDomains().sorted()
        val json = SettingsConfigJson.encode(
            apps = configurations,
            rules = rules,
            blockAdultWebsites = prefs.blockAdultWebsites,
            blockedWebsites = blocked,
            safeWebsites = safe,
        )
        val fileName = "focusgate-config-${timestamp()}.json"
        runCatching { File(context.cacheDir, fileName).writeText(json) }
        dialogState.value = dialogState.value.copy(
            exportJson = json,
            exportFileName = fileName,
            importError = null,
            statusMessage = "Configuration exported to $fileName in the app cache.",
        )
    }

    fun dismissExport() {
        dialogState.value = dialogState.value.copy(exportJson = null)
    }

    fun dismissStatus() {
        dialogState.value = dialogState.value.copy(statusMessage = null)
    }

    // -------------------------------------------------------------------- import

    fun importConfiguration(raw: String) = viewModelScope.launch {
        val decoded = SettingsConfigJson.decode(raw)
        val payload = decoded.getOrElse { error ->
            dialogState.value = dialogState.value.copy(
                importError = "The document could not be read: " +
                    (error.message ?: "invalid JSON"),
            )
            return@launch
        }

        var appliedApps = 0
        payload.apps.forEach { exported ->
            val packageName = exported.packageName.trim()
            if (packageName.isEmpty()) return@forEach
            protectionRepository.updateAppConfiguration(packageName) { current ->
                exported.applyTo(current)
            }
            appliedApps += 1
        }

        val now = System.currentTimeMillis()
        val merged = mutableListOf<BlockingRuleEntity>()
        val index = mutableMapOf<Pair<String, String>, Int>()
        protectionRepository.allRules().forEach { rule ->
            index[rule.packageName to rule.section] = merged.size
            merged += rule
        }
        var appliedRules = 0
        payload.rules.forEach { exported ->
            val packageName = exported.packageName.trim()
            if (packageName.isEmpty()) return@forEach
            val section = runCatching { ContentSection.valueOf(exported.section.trim()) }
                .getOrNull() ?: return@forEach
            val key = packageName to section.name
            val existing = index[key]?.let { merged[it] }
            val blocked = exported.blocked ?: existing?.blocked ?: true
            val updated = (existing ?: BlockingRuleEntity(
                packageName = packageName,
                section = section.name,
                blocked = blocked,
                enabled = true,
                description = section.label,
            )).copy(blocked = blocked, updatedAt = now)
            val position = index[key]
            if (position == null) {
                index[key] = merged.size
                merged += updated
            } else {
                merged[position] = updated
            }
            appliedRules += 1
        }
        protectionRepository.replaceAllRules(merged)

        payload.blockAdultWebsites?.let { enabled ->
            protectionRepository.updatePreferences { it.copy(blockAdultWebsites = enabled) }
        }
        payload.blockedWebsites.forEach { domain -> websiteRepository.addBlocked(domain) }
        payload.safeWebsites.forEach { domain -> websiteRepository.addSafe(domain) }

        dialogState.value = dialogState.value.copy(
            importError = null,
            statusMessage = "Imported $appliedApps application(s) and $appliedRules rule(s).",
            importCompletedToken = dialogState.value.importCompletedToken + 1,
        )
    }

    fun clearImportError() {
        dialogState.value = dialogState.value.copy(importError = null)
    }

    private fun timestamp(): String =
        SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
}

/** Per-application rules, plus the configuration export and import. */
@Composable
fun SettingsAppRulesScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsAppRulesViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showImportDialog by remember { mutableStateOf(false) }

    // A successful import closes the dialog and leaves the summary in the screen.
    LaunchedEffect(state.importCompletedToken) {
        if (state.importCompletedToken > 0) {
            showImportDialog = false
            viewModel.clearImportError()
        }
    }

    SettingsSubScaffold(
        title = "Application rules",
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
                    SettingsSection(title = "Configuration") {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = viewModel::exportConfiguration) {
                                Text(text = "Export configuration")
                            }
                            OutlinedButton(onClick = { showImportDialog = true }) {
                                Text(text = "Import configuration")
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "The export is a JSON document with the applications and their rules. " +
                                "Import it on another device to copy the same setup.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            state.statusMessage?.let { message ->
                item {
                    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                        InfoBanner(
                            text = message,
                            actionLabel = "Dismiss",
                            onAction = viewModel::dismissStatus,
                        )
                    }
                }
            }

            if (state.loading) {
                item {
                    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                        LoadingState()
                    }
                }
            } else if (state.apps.isEmpty()) {
                item {
                    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                        EmptyState(
                            title = "No applications configured",
                            message = "FocusGate creates the configuration for every supported " +
                                "application when it starts for the first time.",
                        )
                    }
                }
            } else {
                items(state.apps, key = { it.configuration.packageName }) { group ->
                    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                        AppRuleCard(group = group, viewModel = viewModel)
                    }
                }
            }

            item { Spacer(Modifier.height(8.dp)) }
        }
    }

    state.exportJson?.let { json ->
        AlertDialog(
            onDismissRequest = viewModel::dismissExport,
            title = { Text(text = "Export configuration") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        text = state.exportFileName.orEmpty(),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = json,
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
                            chooserTitle = "FocusGate configuration",
                            text = json,
                            mimeType = "application/json",
                        )
                    },
                ) { Text(text = "Share") }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissExport) { Text(text = "Close") }
            },
        )
    }

    if (showImportDialog) {
        ImportConfigurationDialog(
            error = state.importError,
            onDismiss = {
                showImportDialog = false
                viewModel.clearImportError()
            },
            onImport = viewModel::importConfiguration,
        )
    }
}

@Composable
private fun AppRuleCard(
    group: AppRuleGroup,
    viewModel: SettingsAppRulesViewModel,
) {
    val configuration = group.configuration
    val supportedApp = SupportedApp.fromPackageName(configuration.packageName)
    var expanded by remember(configuration.packageName) { mutableStateOf(false) }

    SettingsSection(
        title = supportedApp?.displayName ?: configuration.packageName,
        subtitle = configuration.packageName,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (supportedApp != null) {
                VerificationBadge(status = supportedApp.verification)
            } else {
                StatusChip(
                    text = "Custom application",
                    tone = StatusTone.NEUTRAL,
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        SwitchRow(
            title = "Protection for this application",
            description = supportedApp?.primaryDistraction ?: "Everything FocusGate knows about this app",
            checked = configuration.enabled,
            onCheckedChange = { viewModel.setApplicationEnabled(configuration.packageName, it) },
        )

        Spacer(Modifier.height(4.dp))
        Text(
            text = "Rules",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        if (group.rules.isEmpty()) {
            Text(
                text = "No rules stored for this application.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            group.rules.forEach { rule ->
                SettingsRow(
                    title = ruleSectionLabel(rule.section),
                    description = rule.description,
                    trailing = {
                        Switch(
                            checked = rule.blocked,
                            onCheckedChange = {
                                viewModel.setRuleBlocked(configuration.packageName, rule.section, it)
                            },
                        )
                    },
                )
            }
        }

        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "More options",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { expanded = !expanded }) {
                Icon(
                    imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = if (expanded) "Hide options" else "Show options",
                )
            }
        }

        if (expanded) {
            SwitchRow(
                title = "Hide Reels on the home screen",
                checked = configuration.hideReelsOnHome,
                onCheckedChange = { viewModel.setHideReelsOnHome(configuration.packageName, it) },
            )
            SwitchRow(
                title = "Block the Shorts feed",
                checked = configuration.blockShortsFeed,
                onCheckedChange = { viewModel.setBlockShortsFeed(configuration.packageName, it) },
            )
            SwitchRow(
                title = "Hide the Shorts shelf",
                checked = configuration.hideShortsShelf,
                onCheckedChange = { viewModel.setHideShortsShelf(configuration.packageName, it) },
            )
            SwitchRow(
                title = "Open direct messages automatically",
                checked = configuration.autoOpenDirectMessages,
                onCheckedChange = { viewModel.setAutoOpenDirectMessages(configuration.packageName, it) },
            )
            SwitchRow(
                title = "Allow Reels inside direct messages",
                checked = configuration.allowReelsInDirectMessages,
                onCheckedChange = { viewModel.setAllowReelsInDirectMessages(configuration.packageName, it) },
            )
            SwitchRow(
                title = "Hide distracting posts",
                checked = configuration.hideDistractingContent,
                onCheckedChange = { viewModel.setHideDistractingContent(configuration.packageName, it) },
            )
            SwitchRow(
                title = "Stop the endless feed",
                checked = configuration.preventEndlessScrolling,
                onCheckedChange = { viewModel.setPreventEndlessScrolling(configuration.packageName, it) },
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Redirect to",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FeedRedirect.entries.forEach { redirect ->
                    FilterChip(
                        selected = configuration.feedRedirect == redirect,
                        onClick = { viewModel.setFeedRedirect(configuration.packageName, redirect) },
                        label = { Text(text = redirect.label) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ImportConfigurationDialog(
    error: String?,
    onDismiss: () -> Unit,
    onImport: (String) -> Unit,
) {
    var text by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = "Import configuration") },
        text = {
            Column {
                Text(
                    text = "Paste the exported JSON document here.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                SettingsTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = "Configuration JSON",
                    placeholder = "{\"apps\":[...],\"rules\":[...]}",
                    isError = error != null,
                    singleLine = false,
                    minLines = 6,
                    modifier = Modifier.heightIn(max = 220.dp),
                )
                if (error != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onImport(text) },
                enabled = text.isNotBlank(),
            ) { Text(text = "Import") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(text = "Cancel") }
        },
    )
}

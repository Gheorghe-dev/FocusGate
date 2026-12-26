package com.focusgate.presentation.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.focusgate.presentation.theme.DarkHeroEnd
import com.focusgate.presentation.theme.DarkHeroStart
import com.focusgate.presentation.theme.LightHeroEnd
import com.focusgate.presentation.theme.LightHeroStart
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.focusgate.data.repository.ProtectionRepository
import com.focusgate.data.repository.SecurityRepository
import com.focusgate.data.repository.WebsiteRepository
import com.focusgate.domain.website.AdultWebsiteCatalog
import com.focusgate.domain.website.WebsiteUrlNormalizer
import com.focusgate.presentation.components.InfoBanner
import com.focusgate.presentation.components.LoadingState
import com.focusgate.presentation.components.PinVerificationDialog
import com.focusgate.presentation.components.SettingsRow
import com.focusgate.presentation.components.StatusChip
import com.focusgate.presentation.components.StatusTone
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Pending critical website action awaiting PIN verification. */
sealed interface WebsitePendingAction {
    data object DisableAdultFilter : WebsitePendingAction
    data class RemoveBlocked(val domain: String) : WebsitePendingAction
    data class AddSafe(val domain: String) : WebsitePendingAction
}

/** PIN dialog state for website protection changes. */
data class WebsitePinPrompt(
    val title: String,
    val message: String,
    val error: String? = null,
    val action: WebsitePendingAction,
)

/** State of the websites screen. */
data class SettingsWebsitesUiState(
    val loading: Boolean = true,
    val blockAdultWebsites: Boolean = false,
    val adultCatalogCount: Int = AdultWebsiteCatalog.domainCount,
    val blocked: List<String> = emptyList(),
    val safe: List<String> = emptyList(),
    val message: String? = null,
    val pinPrompt: WebsitePinPrompt? = null,
)

@HiltViewModel
class SettingsWebsitesViewModel @Inject constructor(
    private val websiteRepository: WebsiteRepository,
    private val protectionRepository: ProtectionRepository,
    private val securityRepository: SecurityRepository,
) : ViewModel() {

    private val message = MutableStateFlow<String?>(null)
    private val pinPrompt = MutableStateFlow<WebsitePinPrompt?>(null)

    val uiState: StateFlow<SettingsWebsitesUiState> = combine(
        websiteRepository.blocked,
        websiteRepository.safe,
        protectionRepository.preferences,
        message,
        pinPrompt,
    ) { blocked, safe, preferences, note, prompt ->
        SettingsWebsitesUiState(
            loading = false,
            blockAdultWebsites = preferences.blockAdultWebsites,
            adultCatalogCount = AdultWebsiteCatalog.domainCount,
            blocked = blocked.map { it.domain },
            safe = safe.map { it.domain },
            message = note,
            pinPrompt = prompt,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsWebsitesUiState(),
    )

    fun setBlockAdultWebsites(enabled: Boolean) = viewModelScope.launch {
        if (!enabled && requiresCriticalAuth()) {
            pinPrompt.value = WebsitePinPrompt(
                title = "Confirm to disable adult filter",
                message = "Enter your PIN or password to turn off porn & adult website blocking.",
                action = WebsitePendingAction.DisableAdultFilter,
            )
            return@launch
        }
        applyAdultBlocking(enabled)
    }

    fun addBlocked(rawInput: String) = viewModelScope.launch {
        val added = websiteRepository.addBlockedBatch(rawInput)
        if (added.isEmpty()) {
            message.value = "Enter a valid domain such as example.com."
            return@launch
        }
        message.value = if (added.size == 1) {
            "${added.first()} is now blocked."
        } else {
            "Added ${added.size} websites to your blocked list."
        }
    }

    fun removeBlocked(domain: String) = viewModelScope.launch {
        if (requiresCriticalAuth()) {
            pinPrompt.value = WebsitePinPrompt(
                title = "Confirm to unblock website",
                message = "Enter your PIN or password to remove $domain from your blocked list.",
                action = WebsitePendingAction.RemoveBlocked(domain),
            )
            return@launch
        }
        applyRemoveBlocked(domain)
    }

    fun addSafe(domain: String) = viewModelScope.launch {
        val normalized = WebsiteUrlNormalizer.normalizeDomain(domain)
        if (normalized.isEmpty()) {
            message.value = "Enter a valid domain such as example.com."
            return@launch
        }
        if (requiresCriticalAuth()) {
            pinPrompt.value = WebsitePinPrompt(
                title = "Confirm to allow website",
                message = "Enter your PIN or password to add $normalized to your safe list.",
                action = WebsitePendingAction.AddSafe(normalized),
            )
            return@launch
        }
        applyAddSafe(normalized)
    }

    fun removeSafe(domain: String) = viewModelScope.launch {
        websiteRepository.removeSafe(domain)
        message.value = "$domain is not on the safe list any more."
    }

    fun confirmPin(secret: String) = viewModelScope.launch {
        val current = pinPrompt.value ?: return@launch
        if (!securityRepository.verify(secret)) {
            pinPrompt.value = current.copy(error = "Incorrect PIN or password.")
            return@launch
        }
        pinPrompt.value = null
        when (val action = current.action) {
            WebsitePendingAction.DisableAdultFilter -> applyAdultBlocking(false)
            is WebsitePendingAction.RemoveBlocked -> applyRemoveBlocked(action.domain)
            is WebsitePendingAction.AddSafe -> applyAddSafe(action.domain)
        }
    }

    fun dismissPinPrompt() {
        pinPrompt.value = null
    }

    fun dismissMessage() {
        message.value = null
    }

    private suspend fun requiresCriticalAuth(): Boolean {
        val prefs = protectionRepository.currentPreferences()
        return prefs.securityEnabled &&
            prefs.requireAuthForCriticalSettings &&
            securityRepository.hasCredential()
    }

    private suspend fun applyAdultBlocking(enabled: Boolean) {
        protectionRepository.updatePreferences { it.copy(blockAdultWebsites = enabled) }
        message.value = if (enabled) {
            "Porn & adult website blocking is now active."
        } else {
            "Porn & adult website blocking was turned off."
        }
    }

    private suspend fun applyRemoveBlocked(domain: String) {
        websiteRepository.removeBlocked(domain)
        message.value = "$domain is not blocked any more."
    }

    private suspend fun applyAddSafe(normalizedDomain: String) {
        websiteRepository.addSafe(normalizedDomain)
        message.value = "$normalizedDomain is always allowed."
    }
}

private val QUICK_SUGGESTIONS = listOf(
    "reddit.com",
    "x.com",
    "tiktok.com",
    "twitch.tv",
    "9gag.com",
)

/** Blocked websites, porn/adult site filter, and safe websites. */
@Composable
fun SettingsWebsitesScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsWebsitesViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var blockedInput by rememberSaveable { mutableStateOf("") }
    var safeInput by rememberSaveable { mutableStateOf("") }

    val submitBlocked = {
        if (blockedInput.isNotBlank()) {
            val valid = WebsiteUrlNormalizer.parseBatch(blockedInput).isNotEmpty()
            viewModel.addBlocked(blockedInput)
            if (valid) blockedInput = ""
        }
    }
    val submitSafe = {
        if (safeInput.isNotBlank()) {
            val valid = WebsiteUrlNormalizer.normalizeDomain(safeInput).isNotEmpty()
            viewModel.addSafe(safeInput)
            if (valid) safeInput = ""
        }
    }

    SettingsSubScaffold(
        title = "Websites",
        onBack = onBack,
        modifier = modifier,
    ) { padding ->
        if (state.loading) {
            LoadingState(
                modifier = Modifier.padding(padding),
                label = "Loading website rules...",
            )
            return@SettingsSubScaffold
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = padding.calculateTopPadding() + 14.dp,
                bottom = padding.calculateBottomPadding() + 28.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            state.message?.let { note ->
                item(key = "feedback") {
                    InfoBanner(
                        text = note,
                        actionLabel = "Dismiss",
                        onAction = viewModel::dismissMessage,
                    )
                }
            }

            item(key = "adult-hero") {
                val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
                val borderColor by animateColorAsState(
                    targetValue = if (state.blockAdultWebsites) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)
                    } else {
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    },
                    label = "adult-border",
                )
                val heroBrush = if (state.blockAdultWebsites) {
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
                                    .size(50.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (state.blockAdultWebsites) {
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainerHigh
                                        },
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            if (state.blockAdultWebsites) {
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
                                        tint = if (state.blockAdultWebsites) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Block porn & adult sites",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "${state.adultCatalogCount}+ adult domains, .xxx/.porn/.sex/.adult TLDs & explicit URLs",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Switch(
                                checked = state.blockAdultWebsites,
                                onCheckedChange = viewModel::setBlockAdultWebsites,
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatusChip(
                                text = if (state.blockAdultWebsites) "Adult filter active" else "Adult filter off",
                                tone = if (state.blockAdultWebsites) StatusTone.ACTIVE else StatusTone.NEUTRAL,
                                icon = Icons.Filled.Shield,
                            )
                            StatusChip(
                                text = "100% offline",
                                tone = StatusTone.INFO,
                            )
                        }
                    }
                }
            }

            item(key = "blocked-list") {
                SettingsSection(
                    title = "Blocked websites",
                    subtitle = "Block any domain you choose in supported browsers",
                ) {
                    StatusChip(
                        text = "${state.blocked.size} blocked",
                        tone = if (state.blocked.isNotEmpty()) StatusTone.ACTIVE else StatusTone.NEUTRAL,
                    )
                    Spacer(Modifier.height(10.dp))
                    SettingsTextField(
                        value = blockedInput,
                        onValueChange = { blockedInput = it },
                        label = "Website or domain to block",
                        placeholder = "e.g. reddit.com, tiktok.com",
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Uri,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(onDone = { submitBlocked() }),
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = submitBlocked,
                        enabled = blockedInput.isNotBlank(),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                    ) {
                        Text(text = "Block website")
                    }

                    val availableSuggestions = QUICK_SUGGESTIONS.filter { it !in state.blocked }
                    if (availableSuggestions.isNotEmpty()) {
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "Quick add",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            availableSuggestions.forEach { suggestion ->
                                AssistChip(
                                    onClick = { viewModel.addBlocked(suggestion) },
                                    shape = RoundedCornerShape(50),
                                    label = { Text(suggestion) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Filled.Add,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    },
                                )
                            }
                        }
                    }

                    if (state.blocked.isEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "No custom website is blocked yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        Spacer(Modifier.height(8.dp))
                        state.blocked.forEachIndexed { index, domain ->
                            if (index > 0) {
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                                )
                            }
                            WebsiteRow(
                                domain = domain,
                                onRemove = { viewModel.removeBlocked(domain) },
                            )
                        }
                    }
                }
            }

            item(key = "safe-list") {
                SettingsSection(
                    title = "Safe websites",
                    subtitle = "Always allowed, even over custom blocks or the adult filter",
                ) {
                    SettingsTextField(
                        value = safeInput,
                        onValueChange = { safeInput = it },
                        label = "Domain to allow",
                        placeholder = "example.com",
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Uri,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(onDone = { submitSafe() }),
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = submitSafe,
                        enabled = safeInput.isNotBlank(),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                    ) { Text(text = "Add safe website") }
                    if (state.safe.isEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "No domain is on the safe list yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        Spacer(Modifier.height(6.dp))
                        state.safe.forEachIndexed { index, domain ->
                            if (index > 0) {
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                                )
                            }
                            WebsiteRow(
                                domain = domain,
                                onRemove = { viewModel.removeSafe(domain) },
                            )
                        }
                    }
                }
            }

            item(key = "honest-limit") {
                InfoBanner(
                    text = "Android limit: FocusGate blocks sites by reading the address bar of " +
                        "supported browsers through the accessibility service and never stores " +
                        "browsing history. Private-mode or in-app browsers that hide the URL bar " +
                        "cannot be intercepted.",
                )
            }
        }
    }

    state.pinPrompt?.let { prompt ->
        PinVerificationDialog(
            title = prompt.title,
            message = prompt.message,
            error = prompt.error,
            onConfirm = viewModel::confirmPin,
            onDismiss = viewModel::dismissPinPrompt,
        )
    }
}

@Composable
private fun WebsiteRow(
    domain: String,
    onRemove: () -> Unit,
) {
    SettingsRow(
        title = domain,
        trailing = {
            IconButton(onClick = onRemove) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = "Remove $domain",
                    tint = MaterialTheme.colorScheme.error,
                )
            }
        },
    )
}

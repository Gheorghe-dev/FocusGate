package com.focusgate.presentation.settings

import android.app.admin.DevicePolicyManager
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.focusgate.data.repository.ProtectionRepository
import com.focusgate.data.repository.SecurityRepository
import com.focusgate.presentation.components.InfoBanner
import com.focusgate.presentation.components.SwitchRow
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Pending security action awaiting current PIN verification. */
sealed interface SecurityPinAction {
    data object RemoveCredential : SecurityPinAction
    data object DisableAuthForProtection : SecurityPinAction
    data object DisableAuthForCriticalSettings : SecurityPinAction
}

/** UI state for the PIN prompt shown on the security screen. */
data class SecurityPinPrompt(
    val title: String,
    val message: String,
    val error: String? = null,
    val action: SecurityPinAction,
)

/** State of the security screen. */
data class SettingsSecurityUiState(
    val loading: Boolean = true,
    val credentialEnabled: Boolean = false,
    val requireAuthToDisableProtection: Boolean = true,
    val requireAuthForCriticalSettings: Boolean = false,
    val recoveryCode: String? = null,
    val error: String? = null,
    val info: String? = null,
    val isDeviceOwner: Boolean = false,
    val pinPrompt: SecurityPinPrompt? = null,
)

@HiltViewModel
class SettingsSecurityViewModel @Inject constructor(
    private val securityRepository: SecurityRepository,
    private val protectionRepository: ProtectionRepository,
    @ApplicationContext private val context: Context,
) : ViewModel() {

    private data class Feedback(
        val recoveryCode: String? = null,
        val error: String? = null,
        val info: String? = null,
        val pinPrompt: SecurityPinPrompt? = null,
    )

    private val feedback = MutableStateFlow(Feedback())
    private val deviceOwner = MutableStateFlow(isDeviceOwnerApp())

    init {
        viewModelScope.launch {
            // Makes sure the cached "is a credential stored" flag matches the store.
            securityRepository.refreshEnabledState()
        }
    }

    val uiState: StateFlow<SettingsSecurityUiState> = combine(
        protectionRepository.preferences,
        securityRepository.enabledFlow,
        feedback,
        deviceOwner,
    ) { preferences, credentialEnabled, note, owner ->
        SettingsSecurityUiState(
            loading = false,
            credentialEnabled = credentialEnabled,
            requireAuthToDisableProtection = preferences.requireAuthToDisableProtection,
            requireAuthForCriticalSettings = preferences.requireAuthForCriticalSettings,
            recoveryCode = note.recoveryCode,
            error = note.error,
            info = note.info,
            isDeviceOwner = owner,
            pinPrompt = note.pinPrompt,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsSecurityUiState(),
    )

    // ----------------------------------------------------------------- credential

    fun setCredential(secret: String, confirmation: String) = viewModelScope.launch {
        if (secret.length < MINIMUM_LENGTH) {
            feedback.value = feedback.value.copy(error = "Use at least $MINIMUM_LENGTH characters.")
            return@launch
        }
        if (secret != confirmation) {
            feedback.value = feedback.value.copy(error = "The two entries do not match.")
            return@launch
        }
        securityRepository.setCredential(secret)
            .onSuccess { code ->
                protectionRepository.updatePreferences { it.copy(securityEnabled = true) }
                feedback.value = feedback.value.copy(
                    recoveryCode = code,
                    error = null,
                    info = "The credential was saved. Store the recovery code somewhere safe.",
                )
            }
            .onFailure { error ->
                feedback.value = feedback.value.copy(
                    error = error.message ?: "The credential could not be stored.",
                )
            }
    }

    fun changeCredential(oldSecret: String, newSecret: String, confirmation: String) =
        viewModelScope.launch {
            if (newSecret.length < MINIMUM_LENGTH) {
                feedback.value = feedback.value.copy(error = "Use at least $MINIMUM_LENGTH characters.")
                return@launch
            }
            if (newSecret != confirmation) {
                feedback.value = feedback.value.copy(error = "The two entries do not match.")
                return@launch
            }
            securityRepository.changeCredential(oldSecret, newSecret)
                .onSuccess { code ->
                    protectionRepository.updatePreferences { it.copy(securityEnabled = true) }
                    feedback.value = feedback.value.copy(
                        recoveryCode = code,
                        error = null,
                        info = "The credential was changed. The previous recovery code does not work any more.",
                    )
                }
                .onFailure { error ->
                    feedback.value = feedback.value.copy(
                        error = error.message ?: "The credential could not be changed.",
                    )
                }
        }

    fun requestClearCredential() {
        feedback.value = feedback.value.copy(
            pinPrompt = SecurityPinPrompt(
                title = "Confirm current PIN",
                message = "Enter your current PIN or password to remove credential protection.",
                action = SecurityPinAction.RemoveCredential,
            ),
        )
    }

    fun confirmPinAction(secret: String) = viewModelScope.launch {
        val prompt = feedback.value.pinPrompt ?: return@launch
        if (!securityRepository.verify(secret)) {
            feedback.value = feedback.value.copy(
                pinPrompt = prompt.copy(error = "Incorrect PIN or password."),
            )
            return@launch
        }
        when (prompt.action) {
            SecurityPinAction.RemoveCredential -> clearCredential()
            SecurityPinAction.DisableAuthForProtection -> {
                protectionRepository.updatePreferences {
                    it.copy(requireAuthToDisableProtection = false)
                }
                feedback.value = feedback.value.copy(pinPrompt = null)
            }
            SecurityPinAction.DisableAuthForCriticalSettings -> {
                protectionRepository.updatePreferences {
                    it.copy(requireAuthForCriticalSettings = false)
                }
                feedback.value = feedback.value.copy(pinPrompt = null)
            }
        }
    }

    fun dismissPinPrompt() {
        feedback.value = feedback.value.copy(pinPrompt = null)
    }

    fun clearCredential() = viewModelScope.launch {
        securityRepository.clearCredential()
        protectionRepository.updatePreferences { it.copy(securityEnabled = false) }
        feedback.value = feedback.value.copy(
            recoveryCode = null,
            error = null,
            info = "The credential was removed.",
            pinPrompt = null,
        )
    }

    /** Checks the recovery code and removes the credential when it matches. */
    fun verifyRecoveryCode(code: String) = viewModelScope.launch {
        if (code.isBlank()) {
            feedback.value = feedback.value.copy(error = "Enter the recovery code.")
            return@launch
        }
        if (securityRepository.verifyRecoveryCode(code)) {
            securityRepository.clearCredential()
            protectionRepository.updatePreferences { it.copy(securityEnabled = false) }
            feedback.value = feedback.value.copy(
                recoveryCode = null,
                error = null,
                info = "The recovery code was correct. The credential was removed.",
            )
        } else {
            feedback.value = feedback.value.copy(error = "That recovery code is not correct.")
        }
    }

    fun dismissRecoveryCode() {
        feedback.value = feedback.value.copy(recoveryCode = null)
    }

    fun dismissMessages() {
        feedback.value = feedback.value.copy(error = null, info = null)
    }

    // ------------------------------------------------------------------ switches

    fun setRequireAuthToDisableProtection(enabled: Boolean) = viewModelScope.launch {
        if (!enabled && securityRepository.hasCredential()) {
            feedback.value = feedback.value.copy(
                pinPrompt = SecurityPinPrompt(
                    title = "Confirm current PIN",
                    message = "Enter your PIN or password before turning off protection verification.",
                    action = SecurityPinAction.DisableAuthForProtection,
                ),
            )
            return@launch
        }
        protectionRepository.updatePreferences {
            it.copy(requireAuthToDisableProtection = enabled)
        }
    }

    fun setRequireAuthForCriticalSettings(enabled: Boolean) = viewModelScope.launch {
        if (!enabled && securityRepository.hasCredential()) {
            feedback.value = feedback.value.copy(
                pinPrompt = SecurityPinPrompt(
                    title = "Confirm current PIN",
                    message = "Enter your PIN or password before turning off critical-settings verification.",
                    action = SecurityPinAction.DisableAuthForCriticalSettings,
                ),
            )
            return@launch
        }
        protectionRepository.updatePreferences {
            it.copy(requireAuthForCriticalSettings = enabled)
        }
    }

    // ------------------------------------------------------------------ intents

    /** The intent that opens the system page with the device policy settings. */
    fun devicePolicySettingsIntent(): Intent {
        val candidates = listOf(
            Intent("android.settings.DEVICE_POLICY_SETTINGS"),
            Intent(Settings.ACTION_SECURITY_SETTINGS),
        )
        return candidates.firstOrNull { it.resolveActivity(context.packageManager) != null }
            ?: Intent(Settings.ACTION_SECURITY_SETTINGS)
    }

    private fun isDeviceOwnerApp(): Boolean = runCatching {
        val manager = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
        manager?.isDeviceOwnerApp(context.packageName) == true
    }.getOrDefault(false)

    private companion object {
        const val MINIMUM_LENGTH = 4
    }
}

/** PIN protection, recovery code and the honest uninstall prevention panel. */
@Composable
fun SettingsSecurityScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsSecurityViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var newSecret by remember { mutableStateOf("") }
    var newSecretConfirmation by remember { mutableStateOf("") }
    var oldSecret by remember { mutableStateOf("") }
    var changeSecret by remember { mutableStateOf("") }
    var changeSecretConfirmation by remember { mutableStateOf("") }
    var recoveryInput by remember { mutableStateOf("") }

    SettingsSubScaffold(
        title = "Security",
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
                        text = "The credential is never stored as plain text. FocusGate derives a salted " +
                            "PBKDF2 hash of it, encrypts that hash with a key that lives inside the " +
                            "Android Keystore, and stores only the encrypted blob. The plain text " +
                            "never leaves this screen.",
                    )
                }
            }

            state.error?.let { error ->
                item {
                    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                        InfoBanner(
                            text = error,
                            actionLabel = "Dismiss",
                            onAction = viewModel::dismissMessages,
                        )
                    }
                }
            }

            state.info?.let { info ->
                item {
                    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                        InfoBanner(
                            text = info,
                            actionLabel = "Dismiss",
                            onAction = viewModel::dismissMessages,
                        )
                    }
                }
            }

            item {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    SettingsSection(
                        title = "Credential",
                        subtitle = if (state.credentialEnabled) {
                            "A credential is set on this device"
                        } else {
                            "No credential is set on this device"
                        },
                    ) {
                        if (!state.credentialEnabled) {
                            SettingsTextField(
                                value = newSecret,
                                onValueChange = { newSecret = it },
                                label = "New PIN or password",
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            )
                            Spacer(Modifier.height(8.dp))
                            SettingsTextField(
                                value = newSecretConfirmation,
                                onValueChange = { newSecretConfirmation = it },
                                label = "Repeat it",
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            )
                            Spacer(Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = {
                                    viewModel.setCredential(newSecret, newSecretConfirmation)
                                    newSecret = ""
                                    newSecretConfirmation = ""
                                },
                                enabled = newSecret.isNotEmpty(),
                            ) { Text(text = "Set credential") }
                        } else {
                            SettingsTextField(
                                value = oldSecret,
                                onValueChange = { oldSecret = it },
                                label = "Current PIN or password",
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            )
                            Spacer(Modifier.height(8.dp))
                            SettingsTextField(
                                value = changeSecret,
                                onValueChange = { changeSecret = it },
                                label = "New PIN or password",
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            )
                            Spacer(Modifier.height(8.dp))
                            SettingsTextField(
                                value = changeSecretConfirmation,
                                onValueChange = { changeSecretConfirmation = it },
                                label = "Repeat the new one",
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            )
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        viewModel.changeCredential(
                                            oldSecret,
                                            changeSecret,
                                            changeSecretConfirmation,
                                        )
                                        oldSecret = ""
                                        changeSecret = ""
                                        changeSecretConfirmation = ""
                                    },
                                    enabled = oldSecret.isNotEmpty() && changeSecret.isNotEmpty(),
                                ) { Text(text = "Change credential") }
                                OutlinedButton(onClick = viewModel::requestClearCredential) {
                                    Text(text = "Remove credential")
                                }
                            }
                        }
                    }
                }
            }

            item {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    SettingsSection(
                        title = "Forgotten PIN",
                        subtitle = "The recovery code is the only way back in",
                    ) {
                        SettingsTextField(
                            value = recoveryInput,
                            onValueChange = { recoveryInput = it },
                            label = "Recovery code",
                            placeholder = "XXXX-XXXX",
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = {
                                viewModel.verifyRecoveryCode(recoveryInput)
                                recoveryInput = ""
                            },
                            enabled = recoveryInput.isNotBlank(),
                        ) { Text(text = "Verify and remove the credential") }
                    }
                }
            }

            item {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    SettingsSection(
                        title = "Verification before critical changes",
                        subtitle = "FocusGate asks for the credential before these actions",
                    ) {
                        SwitchRow(
                            title = "Ask before the protection is switched off",
                            description = "The Anti-Pause challenge and the credential are used together.",
                            checked = state.requireAuthToDisableProtection,
                            onCheckedChange = viewModel::setRequireAuthToDisableProtection,
                        )
                        SwitchRow(
                            title = "Ask before critical settings are changed",
                            description = "Protects the rules, the thresholds and the credential itself.",
                            checked = state.requireAuthForCriticalSettings,
                            onCheckedChange = viewModel::setRequireAuthForCriticalSettings,
                        )
                    }
                }
            }

            item {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    SettingsSection(
                        title = "Uninstall prevention",
                        subtitle = "Honest answer: Android does not allow this",
                    ) {
                        Text(
                            text = "An Android application cannot prevent its own uninstall. There is no " +
                                "API for it and asking for one is not possible. Two mechanisms exist " +
                                "that come close, and both are outside the control of a normal app:",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "1. Device owner / MDM: only on a managed device (company phone, " +
                                "school tablet) can a device policy block the uninstall. The policy is " +
                                "installed by the organisation, not by FocusGate.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "2. Accessibility warning: FocusGate can show a warning before it " +
                                "is closed, because the accessibility service sees the app drawer. " +
                                "This is a warning, not a block - the user can always confirm.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = if (state.isDeviceOwner) {
                                "This device is set up as a device owner: a device policy can block " +
                                    "the uninstall."
                            } else {
                                "This device is not set up as a device owner, so the device policy " +
                                    "route is not available here."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = {
                                val started = context.startActivitySafely(
                                    viewModel.devicePolicySettingsIntent(),
                                )
                                if (!started) {
                                    // Nothing on this device can open the page.
                                }
                            },
                        ) { Text(text = "Open device policy settings") }
                    }
                }
            }

            item { Spacer(Modifier.height(8.dp)) }
        }
    }

    state.pinPrompt?.let { prompt ->
        com.focusgate.presentation.components.PinVerificationDialog(
            title = prompt.title,
            message = prompt.message,
            error = prompt.error,
            onConfirm = viewModel::confirmPinAction,
            onDismiss = viewModel::dismissPinPrompt,
        )
    }

    state.recoveryCode?.let { code ->
        AlertDialog(
            onDismissRequest = viewModel::dismissRecoveryCode,
            title = { Text(text = "Your recovery code") },
            text = {
                Column {
                    Text(
                        text = code,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "This code is shown exactly once. Without it a forgotten PIN cannot " +
                            "be recovered - FocusGate does not store your PIN and cannot send it to " +
                            "you.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { context.copyToClipboard("FocusGate recovery code", code) }) {
                    Text(text = "Copy")
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissRecoveryCode) { Text(text = "I stored it") }
            },
        )
    }
}

package com.focusgate.presentation.settings

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.focusgate.data.local.db.entity.ReminderMessageEntity
import com.focusgate.data.repository.ReminderRepository
import com.focusgate.presentation.components.EmptyState
import com.focusgate.presentation.components.InfoBanner
import com.focusgate.presentation.components.SettingsRow
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** The categories FocusGate uses for the personal sections. */
object TipsCategories {
    const val WHY = "WHY"
    const val GOAL = "GOAL"
    const val RULE = "RULE"
    const val ALTERNATIVE = "ALTERNATIVE"
    const val CUSTOM = "CUSTOM"
}

/** Suggestions the user can add as an alternative to scrolling. */
private val ALTERNATIVE_SUGGESTIONS = listOf(
    "Read one chapter of a book",
    "Take a ten minute walk",
    "Write three lines in a journal",
    "Make a tea and drink it slowly",
    "Do twenty push-ups",
    "Call somebody you care about",
    "Look at something far away for 20 seconds",
    "Learn one new thing for 15 minutes",
)

/** State of the tips screen. */
data class SettingsTipsUiState(
    val loading: Boolean = true,
    val why: List<ReminderMessageEntity> = emptyList(),
    val goals: List<ReminderMessageEntity> = emptyList(),
    val rules: List<ReminderMessageEntity> = emptyList(),
    val alternatives: List<ReminderMessageEntity> = emptyList(),
    val reminders: List<ReminderMessageEntity> = emptyList(),
    val custom: List<ReminderMessageEntity> = emptyList(),
)

@HiltViewModel
class SettingsTipsViewModel @Inject constructor(
    private val reminderRepository: ReminderRepository,
) : ViewModel() {

    val uiState: StateFlow<SettingsTipsUiState> = reminderRepository.messages
        .map { messages ->
            SettingsTipsUiState(
                loading = false,
                why = messages.filter { it.category == TipsCategories.WHY },
                goals = messages.filter { it.category == TipsCategories.GOAL },
                rules = messages.filter { it.category == TipsCategories.RULE },
                alternatives = messages.filter { it.category == TipsCategories.ALTERNATIVE },
                reminders = messages.filter {
                    it.category != TipsCategories.WHY &&
                        it.category != TipsCategories.GOAL &&
                        it.category != TipsCategories.RULE &&
                        it.category != TipsCategories.ALTERNATIVE
                },
                custom = messages.filter { it.category == TipsCategories.CUSTOM },
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = SettingsTipsUiState(),
        )

    fun addMessage(text: String, category: String) = viewModelScope.launch {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return@launch
        reminderRepository.addMessage(trimmed, packageName = null, category = category)
    }

    fun updateMessage(message: ReminderMessageEntity, text: String) = viewModelScope.launch {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return@launch
        reminderRepository.updateMessage(message.copy(text = trimmed))
    }

    fun deleteMessage(message: ReminderMessageEntity) = viewModelScope.launch {
        reminderRepository.deleteMessage(message)
    }

    fun setEnabled(message: ReminderMessageEntity, enabled: Boolean) = viewModelScope.launch {
        reminderRepository.setEnabled(message, enabled)
    }
}

/** Personal statements, goals, rules, alternatives and the reminder list. */
@Composable
fun SettingsTipsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsTipsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    var whyInput by remember { mutableStateOf("") }
    var goalInput by remember { mutableStateOf("") }
    var ruleInput by remember { mutableStateOf("") }
    var customInput by remember { mutableStateOf("") }

    var editing by remember { mutableStateOf<ReminderMessageEntity?>(null) }
    var editingText by remember { mutableStateOf("") }

    SettingsSubScaffold(
        title = "Tips",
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
                        text = "Everything you write here stays on this device. FocusGate shows these " +
                            "words when it interrupts you.",
                    )
                }
            }

            item {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    SettingsSection(
                        title = "Your why",
                        subtitle = "The reason you started. Write it down once, read it often.",
                    ) {
                        SettingsTextField(
                            value = whyInput,
                            onValueChange = { whyInput = it },
                            label = "Why do you want to protect your attention?",
                            placeholder = "I want to finish my project before the summer.",
                            singleLine = false,
                            minLines = 2,
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = {
                                viewModel.addMessage(whyInput, TipsCategories.WHY)
                                whyInput = ""
                            },
                            enabled = whyInput.isNotBlank(),
                        ) { Text(text = "Save") }
                        state.why.forEach { message ->
                            MessageRow(
                                message = message,
                                onEdit = {
                                    editing = message
                                    editingText = message.text
                                },
                                onDelete = { viewModel.deleteMessage(message) },
                            )
                        }
                    }
                }
            }

            item {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    SettingsSection(
                        title = "Personal goals",
                        subtitle = "What you want to finish",
                    ) {
                        SettingsTextField(
                            value = goalInput,
                            onValueChange = { goalInput = it },
                            label = "A goal for this week",
                            placeholder = "Ship the first version of the app.",
                            singleLine = false,
                            minLines = 2,
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = {
                                viewModel.addMessage(goalInput, TipsCategories.GOAL)
                                goalInput = ""
                            },
                            enabled = goalInput.isNotBlank(),
                        ) { Text(text = "Save") }
                        state.goals.forEach { message ->
                            MessageRow(
                                message = message,
                                onEdit = {
                                    editing = message
                                    editingText = message.text
                                },
                                onDelete = { viewModel.deleteMessage(message) },
                            )
                        }
                    }
                }
            }

            item {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    SettingsSection(
                        title = "Personal rules",
                        subtitle = "The lines you do not want to cross",
                    ) {
                        SettingsTextField(
                            value = ruleInput,
                            onValueChange = { ruleInput = it },
                            label = "A rule for yourself",
                            placeholder = "No short-form video before 18:00.",
                            singleLine = false,
                            minLines = 2,
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = {
                                viewModel.addMessage(ruleInput, TipsCategories.RULE)
                                ruleInput = ""
                            },
                            enabled = ruleInput.isNotBlank(),
                        ) { Text(text = "Save") }
                        state.rules.forEach { message ->
                            MessageRow(
                                message = message,
                                onEdit = {
                                    editing = message
                                    editingText = message.text
                                },
                                onDelete = { viewModel.deleteMessage(message) },
                            )
                        }
                    }
                }
            }

            item {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    SettingsSection(
                        title = "Alternatives to scrolling",
                        subtitle = "Pick one of these when the urge comes",
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            ALTERNATIVE_SUGGESTIONS.forEach { suggestion ->
                                AssistChip(
                                    onClick = {
                                        viewModel.addMessage(suggestion, TipsCategories.ALTERNATIVE)
                                    },
                                    label = { Text(text = suggestion) },
                                )
                            }
                        }
                        state.alternatives.forEach { message ->
                            MessageRow(
                                message = message,
                                onEdit = {
                                    editing = message
                                    editingText = message.text
                                },
                                onDelete = { viewModel.deleteMessage(message) },
                            )
                        }
                    }
                }
            }

            item {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    SettingsSection(
                        title = "Daily reminders",
                        subtitle = "Switch the messages FocusGate shows you on and off",
                    ) {
                        if (state.reminders.isEmpty()) {
                            EmptyState(
                                title = "No reminders",
                                message = "The built-in reminders appear after the first start.",
                            )
                        } else {
                            state.reminders.forEach { message ->
                                SettingsRow(
                                    title = message.text,
                                    description = if (message.custom) "Your own message" else "Built-in message",
                                    trailing = {
                                        Switch(
                                            checked = message.enabled,
                                            onCheckedChange = { viewModel.setEnabled(message, it) },
                                        )
                                    },
                                )
                            }
                        }
                    }
                }
            }

            item {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    SettingsSection(
                        title = "Custom messages",
                        subtitle = "Your own reminders",
                    ) {
                        SettingsTextField(
                            value = customInput,
                            onValueChange = { customInput = it },
                            label = "A new reminder",
                            placeholder = "Put the phone down and pick up your intention.",
                            singleLine = false,
                            minLines = 2,
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = {
                                viewModel.addMessage(customInput, TipsCategories.CUSTOM)
                                customInput = ""
                            },
                            enabled = customInput.isNotBlank(),
                        ) { Text(text = "Add") }
                        state.custom.forEach { message ->
                            SettingsRow(
                                title = message.text,
                                description = if (message.enabled) "Shown" else "Hidden",
                                trailing = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = {
                                                editing = message
                                                editingText = message.text
                                            },
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Edit,
                                                contentDescription = "Edit",
                                            )
                                        }
                                        IconButton(onClick = { viewModel.deleteMessage(message) }) {
                                            Icon(
                                                imageVector = Icons.Filled.Delete,
                                                contentDescription = "Delete",
                                                tint = MaterialTheme.colorScheme.error,
                                            )
                                        }
                                    }
                                },
                            )
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(8.dp)) }
        }
    }

    editing?.let { message ->
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text(text = "Edit message") },
            text = {
                SettingsTextField(
                    value = editingText,
                    onValueChange = { editingText = it },
                    label = "Message",
                    singleLine = false,
                    minLines = 2,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.updateMessage(message, editingText)
                        editing = null
                    },
                    enabled = editingText.isNotBlank(),
                ) { Text(text = "Save") }
            },
            dismissButton = {
                TextButton(onClick = { editing = null }) { Text(text = "Cancel") }
            },
        )
    }
}

@Composable
private fun MessageRow(
    message: ReminderMessageEntity,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    SettingsRow(
        title = message.text,
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onEdit) {
                    Icon(imageVector = Icons.Filled.Edit, contentDescription = "Edit")
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = "Delete",
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
    )
}

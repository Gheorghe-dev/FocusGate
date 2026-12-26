package com.focusgate.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.focusgate.domain.challenge.ChallengeRequirement
import com.focusgate.presentation.theme.ConfirmationTextStyle

/**
 * The Anti-Pause confirmation dialog.
 *
 * The user has to type the configured sentence before the protection can be switched
 * off. The dialog never traps the user: it can always be cancelled.
 */
@Composable
fun ChallengeDialog(
    requirement: ChallengeRequirement,
    onConfirm: (String) -> Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var typed by remember(requirement) { mutableStateOf("") }
    val error = remember(requirement, typed) {
        if (typed.isNotEmpty() && !matchesRequirement(typed, requirement.sentence)) {
            "The sentence does not match yet."
        } else {
            null
        }
    }

    AlertDialog(
        modifier = modifier,
        onDismissRequest = onDismiss,
        title = { Text("Confirm before you pause") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = requirement.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (requirement.sentence.isNotBlank()) {
                    Text(
                        text = "Type this sentence to continue:",
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Text(
                        text = requirement.sentence,
                        style = ConfirmationTextStyle,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    OutlinedTextField(
                        value = typed,
                        onValueChange = { typed = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Confirmation") },
                        singleLine = false,
                        isError = error != null,
                        visualTransformation = PasswordVisualTransformation(),
                    )
                    if (error != null) {
                        Text(
                            text = error,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(typed) },
                enabled = requirement.sentence.isBlank() || matchesRequirement(typed, requirement.sentence),
            ) {
                Text("Continue")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Keep protection on") }
        },
    )
}

private fun matchesRequirement(typed: String, expected: String): Boolean =
    typed.trim().replace(Regex("\\s+"), " ").equals(expected.trim().replace(Regex("\\s+"), " "), ignoreCase = true)

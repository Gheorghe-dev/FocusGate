package com.focusgate.presentation.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.focusgate.data.local.prefs.UserPreferencesStore
import com.focusgate.presentation.components.InfoBanner
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** State of the review screen. */
data class SettingsReviewUiState(
    val loading: Boolean = true,
    val reviewUrl: String = "",
)

@HiltViewModel
class SettingsReviewViewModel @Inject constructor(
    private val preferencesStore: UserPreferencesStore,
) : ViewModel() {

    private var urlJob: Job? = null

    val uiState: StateFlow<SettingsReviewUiState> = preferencesStore.preferences
        .map { SettingsReviewUiState(loading = false, reviewUrl = it.reviewUrl) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = SettingsReviewUiState(),
        )

    /** The link is written after the user stopped typing. */
    fun setReviewUrl(url: String) {
        urlJob?.cancel()
        urlJob = viewModelScope.launch {
            delay(500)
            preferencesStore.setReviewUrl(url.trim())
        }
    }
}

/** The review link - FocusGate is not published on a store, so the link is yours. */
@Composable
fun SettingsReviewScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsReviewViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var urlText by remember { mutableStateOf(state.reviewUrl) }
    LaunchedEffect(state.reviewUrl) { urlText = state.reviewUrl }

    val isValidLink = urlText.trim().startsWith("http://") || urlText.trim().startsWith("https://")

    SettingsSubScaffold(
        title = "Leave a review",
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
                    SettingsSection(
                        title = "Your review link",
                        subtitle = "FocusGate is not published on an app store",
                    ) {
                        Text(
                            text = "There is no store listing for FocusGate yet, so the app cannot open a " +
                                "review page on its own. Paste the link of the place where you want to " +
                                "leave a review - a store page, a forum post or an issue tracker. The link " +
                                "is stored on this device only.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(10.dp))
                        SettingsTextField(
                            value = urlText,
                            onValueChange = {
                                urlText = it
                                viewModel.setReviewUrl(it)
                            },
                            label = "Review link",
                            placeholder = "https://play.google.com/store/apps/details?id=...",
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = {
                                context.openWebUrl(urlText)
                            },
                            enabled = isValidLink,
                        ) { Text(text = "Leave a review") }
                        if (!isValidLink && urlText.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "The link has to start with http:// or https://.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }

            item {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    InfoBanner(
                        text = "A review helps other people find FocusGate - but only if you want to. " +
                            "Nothing is ever sent automatically.",
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }
}

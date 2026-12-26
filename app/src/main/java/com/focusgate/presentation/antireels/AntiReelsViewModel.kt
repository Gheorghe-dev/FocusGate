package com.focusgate.presentation.antireels

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.focusgate.core.model.AppConfiguration
import com.focusgate.core.model.FeedRedirect
import com.focusgate.core.model.SupportedApp
import com.focusgate.data.local.db.entity.BlockingRuleEntity
import com.focusgate.data.repository.ProtectionRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * One application as the AntiReels screen renders it.
 *
 * @param configuration the persisted per-application configuration (one row per package).
 * @param installed whether the application is present on this device.
 * @param rules the live rule rows stored for this package.
 */
data class AntiReelsAppUi(
    val app: SupportedApp,
    val configuration: AppConfiguration,
    val installed: Boolean,
    val rules: List<BlockingRuleEntity>,
)

/**
 * Everything the AntiReels screen needs in order to draw itself.
 */
data class AntiReelsUiState(
    val isLoading: Boolean = true,
    /** Master switch: `UserPreferencesEntity.blockShortFormEnabled`. */
    val blockShortFormEnabled: Boolean = false,
    /** The applications that always have their own card (Instagram, YouTube, ...). */
    val primaryApps: List<AntiReelsAppUi> = emptyList(),
    /** The applications behind the "Show more" expander. */
    val additionalApps: List<AntiReelsAppUi> = emptyList(),
    /** Non-null when something went wrong while loading or saving. */
    val errorMessage: String? = null,
)

/**
 * Backs the AntiReels control centre.
 *
 * Every control in the screen writes through [ProtectionRepository]; nothing is kept in
 * memory only. Changing one application's options only ever rewrites that application's
 * row, because every mutation goes through
 * [ProtectionRepository.updateAppConfiguration] with a single package name.
 */
@HiltViewModel
class AntiReelsViewModel @Inject constructor(
    private val protectionRepository: ProtectionRepository,
    @ApplicationContext private val context: Context,
) : ViewModel() {

    private val errorMessages = MutableStateFlow<String?>(null)

    /** The live rule rows of every supported application, in [SupportedApp] order. */
    private val ruleFlows: List<Flow<List<BlockingRuleEntity>>> = SupportedApp.entries.map { app ->
        protectionRepository.rulesForPackage(app.packageName)
    }

    val uiState: StateFlow<AntiReelsUiState> = combine(
        protectionRepository.preferences,
        protectionRepository.appConfigurations,
        combine(ruleFlows) { values -> values.toList() },
        errorMessages,
    ) { preferences, configurations, ruleSets, error ->
        val configurationsByPackage = configurations.associateBy { it.packageName }
        val rulesByPackage = SupportedApp.entries
            .mapIndexed { index, app -> app.packageName to ruleSets.getOrElse(index) { emptyList() } }
            .toMap()

        val apps = SupportedApp.entries.map { app ->
            AntiReelsAppUi(
                app = app,
                configuration = configurationsByPackage[app.packageName]
                    ?: AppConfiguration.defaultFor(app),
                installed = isInstalled(app.packageName),
                rules = rulesByPackage[app.packageName].orEmpty(),
            )
        }

        AntiReelsUiState(
            isLoading = false,
            blockShortFormEnabled = preferences.blockShortFormEnabled,
            primaryApps = apps.filter { it.app in PRIMARY_APPS },
            additionalApps = apps.filter { it.app in ADDITIONAL_APPS },
            errorMessage = error,
        )
    }
        .catch { error ->
            emit(
                AntiReelsUiState(
                    isLoading = false,
                    errorMessage = error.message ?: "The protection rules could not be loaded.",
                ),
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = AntiReelsUiState(),
        )

    init {
        // Makes sure every supported application has a configuration row and a rule list.
        viewModelScope.launch {
            try {
                protectionRepository.ensureDefaults()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Throwable) {
                errorMessages.value = "The per-application configuration could not be prepared."
            }
        }
    }

    // ------------------------------------------------------------ master switch

    /** Master switch "Block Reels/Shorts" -> `blockShortFormEnabled`. */
    fun setBlockShortFormEnabled(enabled: Boolean) = launchGuarded(
        "The master switch could not be saved.",
    ) {
        protectionRepository.updatePreferences { it.copy(blockShortFormEnabled = enabled) }
    }

    // ------------------------------------------------------- per application

    /** Per-application master switch -> `AppConfiguration.enabled`. */
    fun setAppEnabled(packageName: String, enabled: Boolean) = updateConfiguration(packageName) {
        it.copy(enabled = enabled)
    }

    fun setHideReelsOnHome(packageName: String, value: Boolean) = updateConfiguration(packageName) {
        it.copy(hideReelsOnHome = value)
    }

    fun setBlockReelsPlayer(packageName: String, value: Boolean) = updateConfiguration(packageName) {
        it.copy(blockReelsPlayer = value)
    }

    fun setBlockShortsFeed(packageName: String, value: Boolean) = updateConfiguration(packageName) {
        it.copy(blockShortsFeed = value)
    }

    fun setHideShortsShelf(packageName: String, value: Boolean) = updateConfiguration(packageName) {
        it.copy(hideShortsShelf = value)
    }

    fun setBlockMainFeed(packageName: String, value: Boolean) = updateConfiguration(packageName) {
        it.copy(blockMainFeed = value)
    }

    fun setAutoOpenDirectMessages(packageName: String, value: Boolean) = updateConfiguration(packageName) {
        it.copy(autoOpenDirectMessages = value)
    }

    fun setAllowReelsInDirectMessages(packageName: String, value: Boolean) = updateConfiguration(packageName) {
        it.copy(allowReelsInDirectMessages = value)
    }

    fun setFeedRedirect(packageName: String, redirect: FeedRedirect) = updateConfiguration(packageName) {
        it.copy(feedRedirect = redirect)
    }

    fun setHideExploreFeed(packageName: String, value: Boolean) = updateConfiguration(packageName) {
        it.copy(hideExploreFeed = value)
    }

    fun setKeepSearchFunctional(packageName: String, value: Boolean) = updateConfiguration(packageName) {
        it.copy(keepSearchFunctional = value)
    }

    fun setBlockPostComments(packageName: String, value: Boolean) = updateConfiguration(packageName) {
        it.copy(blockPostComments = value)
    }

    fun setBlockStories(packageName: String, value: Boolean) = updateConfiguration(packageName) {
        it.copy(blockStories = value)
    }

    fun setHideDistractingContent(packageName: String, value: Boolean) = updateConfiguration(packageName) {
        it.copy(hideDistractingContent = value)
    }

    fun setPreventEndlessScrolling(packageName: String, value: Boolean) = updateConfiguration(packageName) {
        it.copy(preventEndlessScrolling = value)
    }

    fun setPreserveMessaging(packageName: String, value: Boolean) = updateConfiguration(packageName) {
        it.copy(preserveMessaging = value)
    }

    fun setPreserveJobSearch(packageName: String, value: Boolean) = updateConfiguration(packageName) {
        it.copy(preserveJobSearch = value)
    }

    fun setPreserveNotifications(packageName: String, value: Boolean) = updateConfiguration(packageName) {
        it.copy(preserveNotifications = value)
    }

    // ----------------------------------------------------------------- helpers

    /** Writes one application's row only - no other application is touched. */
    private fun updateConfiguration(
        packageName: String,
        transform: (AppConfiguration) -> AppConfiguration,
    ) = launchGuarded("The settings for $packageName could not be saved.") {
        protectionRepository.updateAppConfiguration(packageName, transform)
    }

    private fun launchGuarded(failureMessage: String, block: suspend () -> Unit) {
        viewModelScope.launch {
            errorMessages.value = null
            try {
                block()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Throwable) {
                errorMessages.value = failureMessage
            }
        }
    }

    /**
     * Reports whether the application is installed on this device.
     *
     * Note: on Android 11+ the package manager only exposes packages the app declares in
     * `<queries>`; without such a declaration the lookup fails and the application is
     * reported as "Not installed".
     */
    private fun isInstalled(packageName: String): Boolean = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(packageName, 0)
        }
        true
    } catch (notFound: PackageManager.NameNotFoundException) {
        false
    }

    companion object {
        /** Applications that always get their own card. */
        val PRIMARY_APPS: List<SupportedApp> = listOf(
            SupportedApp.INSTAGRAM,
            SupportedApp.YOUTUBE,
            SupportedApp.FACEBOOK,
            SupportedApp.REDDIT,
            SupportedApp.LINKEDIN,
        )

        /** Applications behind the "Show more" expander. */
        val ADDITIONAL_APPS: List<SupportedApp> = listOf(
            SupportedApp.TIKTOK,
            SupportedApp.SNAPCHAT,
            SupportedApp.INSTAGRAM_LITE,
            SupportedApp.FACEBOOK_LITE,
        )
    }
}

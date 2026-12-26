package com.focusgate.presentation.settings

import com.focusgate.core.model.AppConfiguration
import com.focusgate.core.model.ContentSection
import com.focusgate.core.model.FeedRedirect
import com.focusgate.data.local.db.entity.BlockingRuleEntity
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * The JSON payload used by the configuration export / import.
 *
 * Every field is nullable on purpose: a field that is missing from an imported document
 * keeps the value the user currently has, instead of silently resetting it to a default.
 *
 * ```json
 * {
 *   "apps": [
 *     {
 *       "packageName": "com.instagram.android",
 *       "enabled": true,
 *       "blockReelsPlayer": true,
 *       "feedRedirect": "HOME"
 *     }
 *   ],
 *   "rules": [
 *     { "packageName": "com.instagram.android", "section": "REELS", "blocked": true }
 *   ]
 * }
 * ```
 */
@Serializable
data class SettingsConfigExport(
    val apps: List<SettingsAppExport> = emptyList(),
    val rules: List<SettingsRuleExport> = emptyList(),
    val blockAdultWebsites: Boolean? = null,
    val blockedWebsites: List<String> = emptyList(),
    val safeWebsites: List<String> = emptyList(),
)

@Serializable
data class SettingsAppExport(
    val packageName: String,
    val enabled: Boolean? = null,
    val hideReelsOnHome: Boolean? = null,
    val blockReelsPlayer: Boolean? = null,
    val blockShortsFeed: Boolean? = null,
    val hideShortsShelf: Boolean? = null,
    val blockMainFeed: Boolean? = null,
    val autoOpenDirectMessages: Boolean? = null,
    val allowReelsInDirectMessages: Boolean? = null,
    val feedRedirect: String? = null,
    val hideExploreFeed: Boolean? = null,
    val keepSearchFunctional: Boolean? = null,
    val blockPostComments: Boolean? = null,
    val blockStories: Boolean? = null,
    val hideDistractingContent: Boolean? = null,
    val preventEndlessScrolling: Boolean? = null,
    val preserveMessaging: Boolean? = null,
    val preserveJobSearch: Boolean? = null,
    val preserveNotifications: Boolean? = null,
)

@Serializable
data class SettingsRuleExport(
    val packageName: String,
    val section: String,
    val blocked: Boolean? = null,
)

/** Result of an import attempt. */
sealed interface ConfigImportResult {
    data class Success(val appCount: Int, val ruleCount: Int) : ConfigImportResult
    data class Failure(val message: String) : ConfigImportResult
}

/** The JSON codec used for the export / import round trip. */
object SettingsConfigJson {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = false
    }

    fun encode(
        apps: List<AppConfiguration>,
        rules: List<BlockingRuleEntity>,
        blockAdultWebsites: Boolean? = null,
        blockedWebsites: List<String> = emptyList(),
        safeWebsites: List<String> = emptyList(),
    ): String =
        json.encodeToString(
            SettingsConfigExport.serializer(),
            SettingsConfigExport(
                apps = apps.map { it.toExport() },
                rules = rules.map { it.toExport() },
                blockAdultWebsites = blockAdultWebsites,
                blockedWebsites = blockedWebsites,
                safeWebsites = safeWebsites,
            ),
        )

    /** Parses [raw]; never throws - malformed input is reported as a failure. */
    fun decode(raw: String): Result<SettingsConfigExport> = try {
        Result.success(json.decodeFromString(SettingsConfigExport.serializer(), raw))
    } catch (error: Exception) {
        Result.failure(error)
    }
}

private fun AppConfiguration.toExport() = SettingsAppExport(
    packageName = packageName,
    enabled = enabled,
    hideReelsOnHome = hideReelsOnHome,
    blockReelsPlayer = blockReelsPlayer,
    blockShortsFeed = blockShortsFeed,
    hideShortsShelf = hideShortsShelf,
    blockMainFeed = blockMainFeed,
    autoOpenDirectMessages = autoOpenDirectMessages,
    allowReelsInDirectMessages = allowReelsInDirectMessages,
    feedRedirect = feedRedirect.name,
    hideExploreFeed = hideExploreFeed,
    keepSearchFunctional = keepSearchFunctional,
    blockPostComments = blockPostComments,
    blockStories = blockStories,
    hideDistractingContent = hideDistractingContent,
    preventEndlessScrolling = preventEndlessScrolling,
    preserveMessaging = preserveMessaging,
    preserveJobSearch = preserveJobSearch,
    preserveNotifications = preserveNotifications,
)

private fun BlockingRuleEntity.toExport() = SettingsRuleExport(
    packageName = packageName,
    section = section,
    blocked = blocked,
)

/** Applies the imported values on top of the configuration the user currently has. */
fun SettingsAppExport.applyTo(current: AppConfiguration): AppConfiguration = current.copy(
    enabled = enabled ?: current.enabled,
    hideReelsOnHome = hideReelsOnHome ?: current.hideReelsOnHome,
    blockReelsPlayer = blockReelsPlayer ?: current.blockReelsPlayer,
    blockShortsFeed = blockShortsFeed ?: current.blockShortsFeed,
    hideShortsShelf = hideShortsShelf ?: current.hideShortsShelf,
    blockMainFeed = blockMainFeed ?: current.blockMainFeed,
    autoOpenDirectMessages = autoOpenDirectMessages ?: current.autoOpenDirectMessages,
    allowReelsInDirectMessages = allowReelsInDirectMessages ?: current.allowReelsInDirectMessages,
    feedRedirect = feedRedirect?.let { name ->
        runCatching { FeedRedirect.valueOf(name) }.getOrDefault(current.feedRedirect)
    } ?: current.feedRedirect,
    hideExploreFeed = hideExploreFeed ?: current.hideExploreFeed,
    keepSearchFunctional = keepSearchFunctional ?: current.keepSearchFunctional,
    blockPostComments = blockPostComments ?: current.blockPostComments,
    blockStories = blockStories ?: current.blockStories,
    hideDistractingContent = hideDistractingContent ?: current.hideDistractingContent,
    preventEndlessScrolling = preventEndlessScrolling ?: current.preventEndlessScrolling,
    preserveMessaging = preserveMessaging ?: current.preserveMessaging,
    preserveJobSearch = preserveJobSearch ?: current.preserveJobSearch,
    preserveNotifications = preserveNotifications ?: current.preserveNotifications,
)

/**
 * Translates a rule toggle back into the configuration flag that produced it.
 *
 * The rule table is regenerated from the configuration on every write, so a rule can
 * only be changed through the matching configuration field.
 */
fun AppConfiguration.withRuleBlocked(section: String, blocked: Boolean): AppConfiguration =
    when (section) {
        ContentSection.REELS.name -> copy(blockReelsPlayer = blocked)
        ContentSection.HOME_FEED.name -> copy(blockMainFeed = blocked)
        ContentSection.EXPLORE_FEED.name -> copy(hideExploreFeed = blocked)
        ContentSection.STORIES.name -> copy(blockStories = blocked)
        ContentSection.POST_COMMENTS.name -> copy(blockPostComments = blocked)
        ContentSection.SEARCH.name -> copy(keepSearchFunctional = !blocked)
        ContentSection.MESSAGES.name -> copy(preserveMessaging = !blocked)
        ContentSection.NOTIFICATIONS.name -> copy(preserveNotifications = !blocked)
        ContentSection.JOB_SEARCH.name -> copy(preserveJobSearch = !blocked)
        else -> this
    }

/** The human readable label of a rule section. */
fun ruleSectionLabel(section: String): String =
    runCatching { ContentSection.valueOf(section).label }.getOrDefault(section)

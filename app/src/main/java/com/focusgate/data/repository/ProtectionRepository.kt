package com.focusgate.data.repository

import com.focusgate.core.model.AppConfiguration
import com.focusgate.core.model.AntiScrollConfig
import com.focusgate.core.model.ContentSection
import com.focusgate.core.model.FeedRedirect
import com.focusgate.core.model.InterventionIntensity
import com.focusgate.core.model.SupportedApp
import com.focusgate.data.local.db.dao.AppConfigurationDao
import com.focusgate.data.local.db.dao.BlockingRuleDao
import com.focusgate.data.local.db.dao.UserPreferencesDao
import com.focusgate.data.local.db.entity.AppConfigurationEntity
import com.focusgate.data.local.db.entity.BlockingRuleEntity
import com.focusgate.data.local.db.entity.UserPreferencesEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Single entry point for everything that describes *what* FocusGate blocks.
 *
 * The repository is the only component allowed to write to the configuration tables, and
 * it guarantees that the per-application configuration and the human readable rule list
 * stay consistent.
 */
@Singleton
class ProtectionRepository @Inject constructor(
    private val userPreferencesDao: UserPreferencesDao,
    private val appConfigurationDao: AppConfigurationDao,
    private val blockingRuleDao: BlockingRuleDao,
) {

    // ---------------------------------------------------------------- preferences

    val preferences: Flow<UserPreferencesEntity> = userPreferencesDao.observe().map { it ?: DEFAULT_PREFERENCES }

    suspend fun currentPreferences(): UserPreferencesEntity =
        userPreferencesDao.get() ?: DEFAULT_PREFERENCES.also { userPreferencesDao.upsert(it) }

    suspend fun updatePreferences(transform: (UserPreferencesEntity) -> UserPreferencesEntity) {
        val current = currentPreferences()
        userPreferencesDao.upsert(
            transform(current).copy(updatedAt = System.currentTimeMillis()),
        )
    }

    /** Convenience wrapper used by the AntiScroll screen. */
    suspend fun updateAntiScroll(transform: (AntiScrollConfig) -> AntiScrollConfig) {
        updatePreferences { prefs ->
            val current = prefs.toAntiScrollConfig()
            val updated = transform(current)
            prefs.copy(
                maxContinuousScrollMinutes = updated.maxContinuousScrollMinutes,
                maxDailyUsageMinutes = updated.maxDailyUsageMinutes,
                breakIntervalMinutes = updated.breakIntervalMinutes,
                warningThresholdPercent = updated.warningThresholdPercent,
                interventionIntensity = updated.interventionIntensity.name,
                monitoredPackages = updated.monitoredPackages,
                cooldownMinutes = updated.cooldownMinutes,
                prolongedScrollWarningMinutes = updated.prolongedScrollWarningMinutes,
                remindersEnabled = updated.remindersEnabled,
            )
        }
    }

    fun antiScrollConfig(): Flow<AntiScrollConfig> = preferences.map { it.toAntiScrollConfig() }

    // ------------------------------------------------------- app configuration

    val appConfigurations: Flow<List<AppConfiguration>> =
        appConfigurationDao.observeAll().map { list -> list.map { it.toDomain() } }

    fun appConfiguration(packageName: String): Flow<AppConfiguration?> =
        appConfigurationDao.observe(packageName).map { it?.toDomain() }

    suspend fun currentAppConfiguration(packageName: String): AppConfiguration {
        val entity = appConfigurationDao.get(packageName)
        if (entity != null) return entity.toDomain()
        val app = SupportedApp.fromPackageName(packageName)
        val defaults = if (app != null) {
            AppConfiguration.defaultFor(app)
        } else {
            AppConfiguration(packageName = packageName)
        }
        val entity2 = defaults.toEntity()
        appConfigurationDao.upsert(entity2)
        blockingRuleDao.deleteForPackage(packageName)
        blockingRuleDao.insertAll(defaults.toRules())
        return defaults
    }

    /**
     * A one-shot read of every application configuration.
     *
     * The reactive variant is [appConfigurations]; this one is used where a single
     * snapshot is needed (the accessibility service, the diagnostics export).
     */
    suspend fun currentAppConfigurations(): List<AppConfiguration> =
        appConfigurationDao.getAll().map { it.toDomain() }

    /** A one-shot read of the AntiScroll configuration. */
    suspend fun currentAntiScrollConfig(): AntiScrollConfig =
        currentPreferences().toAntiScrollConfig()

    /** A one-shot read of the rules of one application. */
    suspend fun currentRules(packageName: String): List<BlockingRuleEntity> =
        blockingRuleDao.getAll().filter { it.packageName == packageName }

    /**
     * Updates one application's configuration. Only the given application's row is
     * touched - other applications are never affected.
     */
    suspend fun updateAppConfiguration(
        packageName: String,
        transform: (AppConfiguration) -> AppConfiguration,
    ) {
        val current = currentAppConfiguration(packageName)
        val updated = transform(current).copy(updatedAt = System.currentTimeMillis())
        appConfigurationDao.upsert(updated.toEntity())
        blockingRuleDao.deleteForPackage(packageName)
        blockingRuleDao.insertAll(updated.toRules())
    }

    /** Creates a configuration row for every supported application. */
    suspend fun ensureDefaults() {
        appConfigurationDao.getAll()
            .map { it.packageName }
            .toSet()
            .let { existing ->
                SupportedApp.entries
                    .filter { it.packageName !in existing }
                    .forEach { app ->
                        val config = AppConfiguration.defaultFor(app)
                        appConfigurationDao.upsert(config.toEntity())
                        blockingRuleDao.deleteForPackage(app.packageName)
                        blockingRuleDao.insertAll(config.toRules())
                    }
            }
    }

    // ------------------------------------------------------------- blocking rules

    val blockingRules: Flow<List<BlockingRuleEntity>> = blockingRuleDao.observeAll()

    fun rulesForPackage(packageName: String): Flow<List<BlockingRuleEntity>> =
        blockingRuleDao.observeForPackage(packageName)

    suspend fun allRules(): List<BlockingRuleEntity> = blockingRuleDao.getAll()

    /** Applies an imported rule set, replacing the current rules. */
    suspend fun replaceAllRules(rules: List<BlockingRuleEntity>) {
        blockingRuleDao.deleteAll()
        blockingRuleDao.insertAll(rules)
    }

    // ------------------------------------------------------------------- mapping

    private fun AppConfigurationEntity.toDomain() = AppConfiguration(
        packageName = packageName,
        enabled = enabled,
        hideReelsOnHome = hideReelsOnHome,
        blockReelsPlayer = blockReelsPlayer,
        blockShortsFeed = blockShortsFeed,
        hideShortsShelf = hideShortsShelf,
        blockMainFeed = blockMainFeed,
        autoOpenDirectMessages = autoOpenDirectMessages,
        allowReelsInDirectMessages = allowReelsInDirectMessages,
        feedRedirect = runCatching { FeedRedirect.valueOf(feedRedirect) }.getOrDefault(FeedRedirect.HOME),
        hideExploreFeed = hideExploreFeed,
        keepSearchFunctional = keepSearchFunctional,
        blockPostComments = blockPostComments,
        blockStories = blockStories,
        hideDistractingContent = hideDistractingContent,
        preventEndlessScrolling = preventEndlessScrolling,
        preserveMessaging = preserveMessaging,
        preserveJobSearch = preserveJobSearch,
        preserveNotifications = preserveNotifications,
        detectorVersion = detectorVersion,
        detectorVerified = detectorVerified,
        updatedAt = updatedAt,
    )

    private fun AppConfiguration.toEntity() = AppConfigurationEntity(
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
        detectorVersion = detectorVersion,
        detectorVerified = detectorVerified,
        updatedAt = updatedAt,
    )

    private fun UserPreferencesEntity.toAntiScrollConfig() = AntiScrollConfig(
        maxContinuousScrollMinutes = maxContinuousScrollMinutes,
        maxDailyUsageMinutes = maxDailyUsageMinutes,
        breakIntervalMinutes = breakIntervalMinutes,
        warningThresholdPercent = warningThresholdPercent,
        interventionIntensity = runCatching { InterventionIntensity.valueOf(interventionIntensity) }
            .getOrDefault(InterventionIntensity.BALANCED),
        monitoredPackages = monitoredPackages,
        cooldownMinutes = cooldownMinutes,
        prolongedScrollWarningMinutes = prolongedScrollWarningMinutes,
        remindersEnabled = remindersEnabled,
    )

    private companion object {
        val DEFAULT_PREFERENCES = UserPreferencesEntity()
    }
}

/**
 * Converts an application configuration into the human readable rule rows that the app
 * displays and that configuration export/import operates on.
 */
fun AppConfiguration.toRules(): List<BlockingRuleEntity> {
    val now = System.currentTimeMillis()
    return buildList {
        fun add(section: ContentSection, blocked: Boolean, description: String) {
            add(
                BlockingRuleEntity(
                    packageName = packageName,
                    section = section.name,
                    blocked = blocked,
                    enabled = enabled,
                    description = description,
                    updatedAt = now,
                ),
            )
        }
        add(ContentSection.REELS, blockReelsPlayer, "Block the short-form video player")
        add(ContentSection.HOME_FEED, blockMainFeed, "Block the main feed")
        add(ContentSection.EXPLORE_FEED, hideExploreFeed, "Hide the explore feed")
        add(ContentSection.STORIES, blockStories, "Block stories")
        add(ContentSection.POST_COMMENTS, blockPostComments, "Block post comments")
        add(ContentSection.SEARCH, !keepSearchFunctional, "Keep search functional")
        add(ContentSection.MESSAGES, !preserveMessaging, "Keep messaging available")
        add(ContentSection.NOTIFICATIONS, !preserveNotifications, "Keep notifications available")
        add(ContentSection.JOB_SEARCH, !preserveJobSearch, "Keep job search available")
    }
}

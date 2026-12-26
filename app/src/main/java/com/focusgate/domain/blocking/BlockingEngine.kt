package com.focusgate.domain.blocking

import com.focusgate.core.model.AppConfiguration
import com.focusgate.core.model.BlockAction
import com.focusgate.core.model.BlockDecision
import com.focusgate.core.model.BlockReason
import com.focusgate.core.model.ContentSection
import com.focusgate.core.model.FocusSession
import com.focusgate.core.model.OverlayKind
import com.focusgate.core.model.SupportedApp
import com.focusgate.data.local.db.entity.UserPreferencesEntity
import com.focusgate.domain.detector.Detection
import com.focusgate.domain.detector.DetectionFlag
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Turns a detection plus the user's configuration into a [BlockDecision].
 *
 * The engine is deliberately free of any Android API: it takes plain data and returns
 * plain data, which makes every rule unit testable.
 */
@Singleton
class BlockingEngine @Inject constructor() {

    /**
     * Evaluates the current screen.
     *
     * @param detection what the detector found on screen
     * @param config the configuration of the application that is in the foreground
     * @param preferences the global protection preferences
     * @param activeSession the focus session that is currently running, if any
     */
    fun evaluate(
        app: SupportedApp,
        detection: Detection,
        config: AppConfiguration,
        preferences: UserPreferencesEntity,
        activeSession: FocusSession? = null,
        now: Long = System.currentTimeMillis(),
    ): BlockDecision {
        // 1. The user turned the whole protection off.
        if (!preferences.protectionEnabled) return BlockDecision.allow(detection.sections)

        // 2. A focus session can block a whole application.
        if (activeSession != null && activeSession.isActive(now)) {
            if (activeSession.blockedPackages.contains(app.packageName)) {
                return BlockDecision.block(
                    reason = BlockReason.FOCUS_SESSION,
                    overlayKind = OverlayKind.APP_BLOCKED,
                    action = BlockAction.DISMISS_ON_LEAVE,
                    severity = BlockDecision.Severity.STRONG,
                    message = "This app is blocked during your focus session.",
                    detail = "Your focus session lasts until ${formatEnd(activeSession, now)}. " +
                        "End the session in FocusGate if you want to use the app.",
                    sections = detection.sections,
                )
            }
        }

        // 3. The user disabled protection for this application.
        if (!config.enabled) return BlockDecision.allow(detection.sections)

        // 4. Application specific rules.
        val decision = when (app) {
            SupportedApp.INSTAGRAM -> evaluateInstagram(detection, config, preferences)
            SupportedApp.YOUTUBE -> evaluateYouTube(detection, config, preferences)
            SupportedApp.FACEBOOK -> evaluateFacebook(detection, config, preferences)
            SupportedApp.REDDIT -> evaluateReddit(detection, config, preferences)
            SupportedApp.LINKEDIN -> evaluateLinkedIn(detection, config, preferences)
            else -> evaluateGeneric(detection, config, preferences)
        }

        return decision ?: BlockDecision.allow(detection.sections)
    }

    // ------------------------------------------------------------------ Instagram

    private fun evaluateInstagram(
        detection: Detection,
        config: AppConfiguration,
        preferences: UserPreferencesEntity,
    ): BlockDecision? {
        val hide = mutableSetOf<ContentSection>()

        // The Reels entry point on the home screen can be hidden with a scrim.
        if (preferences.blockShortFormEnabled && config.hideReelsOnHome && detection.availableTabs.contains(ContentSection.REELS)) {
            hide += ContentSection.REELS
        }

        // The Reels player itself is blocked - unless the user allows Reels inside a DM.
        if (detection.hasFlag(DetectionFlag.IN_REELS_PLAYER)) {
            val insideDirectMessages = detection.hasFlag(DetectionFlag.IN_DIRECT_MESSAGES)
            if (insideDirectMessages && config.allowReelsInDirectMessages) {
                return BlockDecision.allow(detection.sections)
            }
            if (preferences.blockShortFormEnabled && config.blockReelsPlayer) {
                return BlockDecision.block(
                    reason = BlockReason.REELS_BLOCKED,
                    overlayKind = OverlayKind.BLOCKED_REELS,
                    action = BlockAction.NAVIGATE_BACK,
                    severity = BlockDecision.Severity.WARNING,
                    message = "Reels are blocked",
                    detail = "Your focus is more valuable than one more reel. Reels you receive in a direct message " +
                        "stay available when you allow them.",
                    sections = setOf(ContentSection.REELS),
                )
            }
        }

        // The main feed.
        if (detection.hasFlag(DetectionFlag.IN_MAIN_FEED) && config.blockMainFeed) {
            return if (config.autoOpenDirectMessages) {
                BlockDecision.block(
                    reason = BlockReason.FEED_BLOCKED,
                    overlayKind = OverlayKind.BLOCKED_FEED,
                    action = BlockAction.REDIRECT_TO_MESSAGES,
                    severity = BlockDecision.Severity.INFO,
                    message = "Opening your messages",
                    detail = "The main feed is blocked, so FocusGate is taking you to your direct messages instead.",
                    sections = setOf(ContentSection.HOME_FEED),
                )
            } else {
                BlockDecision.block(
                    reason = BlockReason.FEED_BLOCKED,
                    overlayKind = OverlayKind.BLOCKED_FEED,
                    action = BlockAction.DISMISS_ON_LEAVE,
                    severity = BlockDecision.Severity.WARNING,
                    message = "The main feed is blocked",
                    detail = "Stories, messages, search and your profile are still available.",
                    sections = setOf(ContentSection.HOME_FEED),
                )
            }
        }

        if (detection.has(ContentSection.EXPLORE_FEED) && config.hideExploreFeed) {
            return BlockDecision.block(
                reason = BlockReason.EXPLORE_BLOCKED,
                overlayKind = OverlayKind.BLOCKED_EXPLORE,
                action = BlockAction.NAVIGATE_BACK,
                severity = BlockDecision.Severity.WARNING,
                message = "The explore feed is hidden",
                detail = "Search still works, so you can still look for the things you actually came for.",
                sections = setOf(ContentSection.EXPLORE_FEED),
            )
        }

        if (detection.has(ContentSection.STORIES) && config.blockStories) {
            return BlockDecision.block(
                reason = BlockReason.STORIES_BLOCKED,
                overlayKind = OverlayKind.BLOCKED_STORIES,
                action = BlockAction.DISMISS_ON_LEAVE,
                severity = BlockDecision.Severity.WARNING,
                message = "Stories are blocked",
                detail = "Turn this off in FocusGate if you want your stories back.",
                sections = setOf(ContentSection.STORIES),
            )
        }

        if (detection.has(ContentSection.POST_COMMENTS) && config.blockPostComments) {
            return BlockDecision.block(
                reason = BlockReason.COMMENTS_BLOCKED,
                overlayKind = OverlayKind.BLOCKED_COMMENTS,
                action = BlockAction.DISMISS_ON_LEAVE,
                severity = BlockDecision.Severity.INFO,
                message = "Comments are blocked",
                detail = "Comment threads are one of the easiest places to lose an afternoon.",
                sections = setOf(ContentSection.POST_COMMENTS),
            )
        }

        return if (hide.isNotEmpty()) BlockDecision.hide(hide) else null
    }

    // ------------------------------------------------------------------- YouTube

    private fun evaluateYouTube(
        detection: Detection,
        config: AppConfiguration,
        preferences: UserPreferencesEntity,
    ): BlockDecision? {
        val hide = mutableSetOf<ContentSection>()

        if (preferences.blockShortFormEnabled && config.hideShortsShelf && detection.hasFlag(DetectionFlag.IN_SHORTS_SHELF)) {
            hide += ContentSection.SHORTS_SHELF
        }

        if (detection.hasFlag(DetectionFlag.IN_SHORTS_PLAYER)) {
            if (preferences.blockShortFormEnabled && config.blockShortsFeed) {
                return BlockDecision.block(
                    reason = BlockReason.SHORTS_BLOCKED,
                    overlayKind = OverlayKind.BLOCKED_SHORTS,
                    action = BlockAction.REDIRECT_TO_HOME,
                    severity = BlockDecision.Severity.WARNING,
                    message = "Shorts are blocked",
                    detail = "Regular videos, subscriptions, playlists and channels stay available.",
                    sections = setOf(ContentSection.SHORTS),
                )
            }
        }

        return if (hide.isNotEmpty()) BlockDecision.hide(hide) else null
    }

    // ------------------------------------------------------------------ Facebook

    private fun evaluateFacebook(
        detection: Detection,
        config: AppConfiguration,
        preferences: UserPreferencesEntity,
    ): BlockDecision? {
        val hide = mutableSetOf<ContentSection>()

        if (preferences.blockShortFormEnabled && config.hideReelsOnHome && detection.availableTabs.contains(ContentSection.REELS)) {
            hide += ContentSection.REELS
        }

        if (detection.hasFlag(DetectionFlag.IN_REELS_PLAYER)) {
            val insideMessages = detection.hasFlag(DetectionFlag.IN_DIRECT_MESSAGES)
            if (insideMessages && config.allowReelsInDirectMessages) {
                return BlockDecision.allow(detection.sections)
            }
            if (preferences.blockShortFormEnabled && config.blockReelsPlayer) {
                return BlockDecision.block(
                    reason = BlockReason.REELS_BLOCKED,
                    overlayKind = OverlayKind.BLOCKED_REELS,
                    action = BlockAction.REDIRECT_TO_HOME,
                    severity = BlockDecision.Severity.WARNING,
                    message = "Reels are blocked",
                    detail = "FocusGate is taking you back to the Home tab.",
                    sections = setOf(ContentSection.REELS),
                )
            }
        }

        if (detection.hasFlag(DetectionFlag.IN_MAIN_FEED) && config.blockMainFeed) {
            val action = when (config.feedRedirect) {
                com.focusgate.core.model.FeedRedirect.HOME -> BlockAction.REDIRECT_TO_HOME
                com.focusgate.core.model.FeedRedirect.PROFILE -> BlockAction.REDIRECT_TO_PROFILE
                com.focusgate.core.model.FeedRedirect.MESSAGES -> BlockAction.REDIRECT_TO_MESSAGES
            }
            return BlockDecision.block(
                reason = BlockReason.FEED_BLOCKED,
                overlayKind = OverlayKind.BLOCKED_FEED,
                action = action,
                severity = BlockDecision.Severity.WARNING,
                message = "The main feed is blocked",
                detail = "You are being redirected to ${config.feedRedirect.label}.",
                sections = setOf(ContentSection.HOME_FEED),
            )
        }

        return if (hide.isNotEmpty()) BlockDecision.hide(hide) else null
    }

    // -------------------------------------------------------------------- Reddit

    private fun evaluateReddit(
        detection: Detection,
        config: AppConfiguration,
        preferences: UserPreferencesEntity,
    ): BlockDecision? {
        if (detection.hasFlag(DetectionFlag.IN_MAIN_FEED) && config.blockMainFeed) {
            return BlockDecision.block(
                reason = BlockReason.FEED_BLOCKED,
                overlayKind = OverlayKind.BLOCKED_FEED,
                action = BlockAction.NAVIGATE_BACK,
                severity = BlockDecision.Severity.WARNING,
                message = "The Reddit feed is blocked",
                detail = "Search, subreddits, messages and profiles are still available.",
                sections = setOf(ContentSection.HOME_FEED),
            )
        }
        return null
    }

    // ------------------------------------------------------------------ LinkedIn

    private fun evaluateLinkedIn(
        detection: Detection,
        config: AppConfiguration,
        preferences: UserPreferencesEntity,
    ): BlockDecision? {
        if (detection.hasFlag(DetectionFlag.IN_MAIN_FEED) && config.blockMainFeed) {
            return BlockDecision.block(
                reason = BlockReason.FEED_BLOCKED,
                overlayKind = OverlayKind.BLOCKED_FEED,
                action = BlockAction.NAVIGATE_BACK,
                severity = BlockDecision.Severity.WARNING,
                message = "The LinkedIn feed is hidden",
                detail = "Messaging, job search, notifications and profiles stay available.",
                sections = setOf(ContentSection.HOME_FEED),
            )
        }
        return null
    }

    // -------------------------------------------------------------------- generic

    private fun evaluateGeneric(
        detection: Detection,
        config: AppConfiguration,
        preferences: UserPreferencesEntity,
    ): BlockDecision? {
        val hide = mutableSetOf<ContentSection>()
        if (preferences.blockShortFormEnabled && config.hideReelsOnHome && detection.availableTabs.contains(ContentSection.REELS)) {
            hide += ContentSection.REELS
        }
        if (preferences.blockShortFormEnabled && config.blockReelsPlayer && detection.hasFlag(DetectionFlag.IN_REELS_PLAYER)) {
            return BlockDecision.block(
                reason = BlockReason.REELS_BLOCKED,
                overlayKind = OverlayKind.BLOCKED_REELS,
                action = BlockAction.NAVIGATE_BACK,
                severity = BlockDecision.Severity.WARNING,
                message = "Short-form video is blocked",
                detail = "This application's detector is not fully verified yet, so the rules may need adjusting.",
                sections = setOf(ContentSection.REELS),
            )
        }
        return if (hide.isNotEmpty()) BlockDecision.hide(hide) else null
    }

    private fun formatEnd(session: FocusSession, now: Long): String {
        val remaining = session.remainingMillis(now) / 60_000L
        return if (remaining > 0) "in $remaining more minutes" else "any moment now"
    }
}

package com.focusgate.domain.blocking

import com.focusgate.core.model.AppConfiguration
import com.focusgate.core.model.BlockReason
import com.focusgate.core.model.ContentSection
import com.focusgate.core.model.FocusSession
import com.focusgate.core.model.FocusSessionStatus
import com.focusgate.core.model.OverlayKind
import com.focusgate.core.model.SupportedApp
import com.focusgate.data.local.db.entity.UserPreferencesEntity
import com.focusgate.domain.detector.Detection
import com.focusgate.domain.detector.DetectionFlag
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests for the blocking engine - every user facing rule has to be honoured. */
class BlockingEngineTest {

    private val engine = BlockingEngine()
    private val now = 1_700_000_000_000L

    private val preferences = UserPreferencesEntity(
        protectionEnabled = true,
        blockShortFormEnabled = true,
    )

    private fun instagramConfig(
        hideReelsOnHome: Boolean = true,
        blockReelsPlayer: Boolean = true,
        blockMainFeed: Boolean = false,
        autoOpenDirectMessages: Boolean = false,
        allowReelsInDirectMessages: Boolean = true,
        hideExploreFeed: Boolean = false,
        blockStories: Boolean = false,
        blockPostComments: Boolean = false,
    ) = AppConfiguration(
        packageName = SupportedApp.INSTAGRAM.packageName,
        enabled = true,
        hideReelsOnHome = hideReelsOnHome,
        blockReelsPlayer = blockReelsPlayer,
        blockMainFeed = blockMainFeed,
        autoOpenDirectMessages = autoOpenDirectMessages,
        allowReelsInDirectMessages = allowReelsInDirectMessages,
        hideExploreFeed = hideExploreFeed,
        blockStories = blockStories,
        blockPostComments = blockPostComments,
    )

    @Test
    fun `allows everything when the protection is switched off`() {
        val decision = engine.evaluate(
            app = SupportedApp.INSTAGRAM,
            detection = Detection(
                app = SupportedApp.INSTAGRAM,
                sections = setOf(ContentSection.REELS),
                flags = setOf(DetectionFlag.IN_REELS_PLAYER),
            ),
            config = instagramConfig(),
            preferences = preferences.copy(protectionEnabled = false),
            now = now,
        )

        assertTrue(decision.allowed)
    }

    @Test
    fun `blocks the reels player`() {
        val decision = engine.evaluate(
            app = SupportedApp.INSTAGRAM,
            detection = Detection(
                app = SupportedApp.INSTAGRAM,
                sections = setOf(ContentSection.REELS),
                flags = setOf(DetectionFlag.IN_REELS_PLAYER),
            ),
            config = instagramConfig(),
            preferences = preferences,
            now = now,
        )

        assertFalse(decision.allowed)
        assertEquals(BlockReason.REELS_BLOCKED, decision.reason)
        assertEquals(OverlayKind.BLOCKED_REELS, decision.overlayKind)
    }

    @Test
    fun `allows reels inside a direct message when the user wants it`() {
        val decision = engine.evaluate(
            app = SupportedApp.INSTAGRAM,
            detection = Detection(
                app = SupportedApp.INSTAGRAM,
                sections = setOf(ContentSection.REELS),
                flags = setOf(DetectionFlag.IN_REELS_PLAYER, DetectionFlag.IN_DIRECT_MESSAGES),
            ),
            config = instagramConfig(allowReelsInDirectMessages = true),
            preferences = preferences,
            now = now,
        )

        assertTrue(decision.allowed)
    }

    @Test
    fun `blocks reels inside a direct message when the user switched that off`() {
        val decision = engine.evaluate(
            app = SupportedApp.INSTAGRAM,
            detection = Detection(
                app = SupportedApp.INSTAGRAM,
                sections = setOf(ContentSection.REELS),
                flags = setOf(DetectionFlag.IN_REELS_PLAYER, DetectionFlag.IN_DIRECT_MESSAGES),
            ),
            config = instagramConfig(allowReelsInDirectMessages = false),
            preferences = preferences,
            now = now,
        )

        assertFalse(decision.allowed)
        assertEquals(BlockReason.REELS_BLOCKED, decision.reason)
    }

    @Test
    fun `redirects to the direct messages when the feed is blocked`() {
        val decision = engine.evaluate(
            app = SupportedApp.INSTAGRAM,
            detection = Detection(
                app = SupportedApp.INSTAGRAM,
                flags = setOf(DetectionFlag.IN_MAIN_FEED),
            ),
            config = instagramConfig(blockMainFeed = true, autoOpenDirectMessages = true),
            preferences = preferences,
            now = now,
        )

        assertFalse(decision.allowed)
        assertEquals(BlockReason.FEED_BLOCKED, decision.reason)
        assertEquals(com.focusgate.core.model.BlockAction.REDIRECT_TO_MESSAGES, decision.action)
    }

    @Test
    fun `hides the reels entry without blocking the player`() {
        val decision = engine.evaluate(
            app = SupportedApp.INSTAGRAM,
            detection = Detection(
                app = SupportedApp.INSTAGRAM,
                availableTabs = setOf(ContentSection.REELS),
            ),
            config = instagramConfig(hideReelsOnHome = true, blockReelsPlayer = false),
            preferences = preferences,
            now = now,
        )

        assertTrue(decision.allowed)
        assertTrue(decision.hideSections.contains(ContentSection.REELS))
    }

    @Test
    fun `does not hide the reels entry when the user switched that off`() {
        val decision = engine.evaluate(
            app = SupportedApp.INSTAGRAM,
            detection = Detection(
                app = SupportedApp.INSTAGRAM,
                availableTabs = setOf(ContentSection.REELS),
            ),
            config = instagramConfig(hideReelsOnHome = false, blockReelsPlayer = false),
            preferences = preferences,
            now = now,
        )

        assertTrue(decision.allowed)
        assertTrue(decision.hideSections.isEmpty())
    }

    @Test
    fun `respects the global reels switch`() {
        val decision = engine.evaluate(
            app = SupportedApp.YOUTUBE,
            detection = Detection(
                app = SupportedApp.YOUTUBE,
                sections = setOf(ContentSection.SHORTS),
                flags = setOf(DetectionFlag.IN_SHORTS_PLAYER),
            ),
            config = AppConfiguration(packageName = SupportedApp.YOUTUBE.packageName),
            preferences = preferences.copy(blockShortFormEnabled = false),
            now = now,
        )

        assertTrue(decision.allowed)
    }

    @Test
    fun `blocks the whole application during a focus session`() {
        val session = FocusSession(
            id = 1L,
            startedAt = now,
            plannedDurationMinutes = 30,
            blockedPackages = setOf(SupportedApp.INSTAGRAM.packageName),
            status = FocusSessionStatus.ACTIVE,
        )

        val decision = engine.evaluate(
            app = SupportedApp.INSTAGRAM,
            detection = Detection(app = SupportedApp.INSTAGRAM),
            config = instagramConfig(),
            preferences = preferences,
            activeSession = session,
            now = now,
        )

        assertFalse(decision.allowed)
        assertEquals(BlockReason.FOCUS_SESSION, decision.reason)
        assertEquals(OverlayKind.APP_BLOCKED, decision.overlayKind)
    }

    @Test
    fun `does not block an application that is not part of the focus session`() {
        val session = FocusSession(
            id = 1L,
            startedAt = now,
            plannedDurationMinutes = 30,
            blockedPackages = setOf(SupportedApp.YOUTUBE.packageName),
            status = FocusSessionStatus.ACTIVE,
        )

        val decision = engine.evaluate(
            app = SupportedApp.INSTAGRAM,
            detection = Detection(app = SupportedApp.INSTAGRAM),
            config = instagramConfig(),
            preferences = preferences,
            activeSession = session,
            now = now,
        )

        assertTrue(decision.allowed)
    }

    @Test
    fun `allows everything when the application is disabled`() {
        val decision = engine.evaluate(
            app = SupportedApp.INSTAGRAM,
            detection = Detection(
                app = SupportedApp.INSTAGRAM,
                flags = setOf(DetectionFlag.IN_REELS_PLAYER),
            ),
            config = instagramConfig().copy(enabled = false),
            preferences = preferences,
            now = now,
        )

        assertTrue(decision.allowed)
    }

    @Test
    fun `blocks the comment sheet when the user asked for it`() {
        val decision = engine.evaluate(
            app = SupportedApp.INSTAGRAM,
            detection = Detection(
                app = SupportedApp.INSTAGRAM,
                sections = setOf(ContentSection.POST_COMMENTS),
            ),
            config = instagramConfig(blockPostComments = true),
            preferences = preferences,
            now = now,
        )

        assertFalse(decision.allowed)
        assertEquals(BlockReason.COMMENTS_BLOCKED, decision.reason)
    }

    @Test
    fun `keeps the comments when the user did not ask for it`() {
        val decision = engine.evaluate(
            app = SupportedApp.INSTAGRAM,
            detection = Detection(
                app = SupportedApp.INSTAGRAM,
                sections = setOf(ContentSection.POST_COMMENTS),
            ),
            config = instagramConfig(blockPostComments = false),
            preferences = preferences,
            now = now,
        )

        assertTrue(decision.allowed)
    }
}

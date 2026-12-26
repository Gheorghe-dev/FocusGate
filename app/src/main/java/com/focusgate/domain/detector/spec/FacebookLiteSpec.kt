package com.focusgate.domain.detector.spec

import com.focusgate.core.model.ContentSection
import com.focusgate.core.model.SupportedApp
import com.focusgate.domain.detector.AppSpec
import com.focusgate.domain.detector.CueKind
import com.focusgate.domain.detector.DetectionCue

/**
 * Detection configuration for Facebook Lite.
 *
 * Wired up and ready, but not yet validated against a live installation.
 */
object FacebookLiteSpec {

    private fun cd(value: String) = DetectionCue(value, CueKind.CONTENT_DESCRIPTION, verified = false)
    private fun tx(value: String) = DetectionCue(value, CueKind.TEXT, verified = false)
    private fun id(value: String) = DetectionCue(value, CueKind.RESOURCE_ID, verified = false)

    val spec = AppSpec(
        app = SupportedApp.FACEBOOK_LITE,
        packageNames = setOf("com.facebook.lite"),
        tabCues = mapOf(
            ContentSection.REELS to listOf(cd("Reels"), cd("Reels, tab"), tx("Reels")),
            ContentSection.HOME_FEED to listOf(cd("Home"), tx("Home")),
            ContentSection.MESSAGES to listOf(cd("Messenger"), cd("Chats"), cd("Messages")),
            ContentSection.NOTIFICATIONS to listOf(cd("Notifications"), cd("Alerts")),
            ContentSection.PROFILE to listOf(cd("Profile")),
        ),
        playerResourceCues = listOf(
            id("com.facebook.lite:id/video_viewer_container"),
            id("com.facebook.lite:id/reels_player_view"),
        ),
        feedResourceCues = listOf(
            id("com.facebook.lite:id/newsfeed_list"),
            id("com.facebook.lite:id/feed_contextual_feed"),
        ),
        tabBarResourceCues = listOf(
            id("com.facebook.lite:id/tab_bar"),
        ),
        messageTabCues = listOf(cd("Messenger"), cd("Chats")),
        homeTabCues = listOf(cd("Home")),
        profileTabCues = listOf(cd("Profile")),
        notificationTabCues = listOf(cd("Notifications")),
    )
}

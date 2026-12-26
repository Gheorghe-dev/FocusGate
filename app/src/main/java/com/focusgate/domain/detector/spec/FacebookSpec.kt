package com.focusgate.domain.detector.spec

import com.focusgate.core.model.ContentSection
import com.focusgate.core.model.SupportedApp
import com.focusgate.domain.detector.AppSpec
import com.focusgate.domain.detector.CueKind
import com.focusgate.domain.detector.DetectionCue

/** Detection configuration for Facebook. */
object FacebookSpec {

    private fun cd(value: String, note: String = "") =
        DetectionCue(value, CueKind.CONTENT_DESCRIPTION, verified = false, note = note)

    private fun tx(value: String, note: String = "") =
        DetectionCue(value, CueKind.TEXT, verified = false, note = note)

    private fun id(value: String, note: String = "") =
        DetectionCue(value, CueKind.RESOURCE_ID, verified = false, note = note)

    val spec = AppSpec(
        app = SupportedApp.FACEBOOK,
        packageNames = setOf("com.facebook.katana"),
        tabCues = mapOf(
            ContentSection.REELS to listOf(
                cd("Reels"),
                cd("Reels, tab"),
                cd("Reels tab"),
                tx("Reels"),
            ),
            ContentSection.HOME_FEED to listOf(
                cd("Home"),
                cd("Home, tab"),
                tx("Home"),
            ),
            ContentSection.MESSAGES to listOf(
                cd("Messenger"),
                cd("Messages"),
                cd("Chats"),
                cd("Inbox"),
                tx("Chats"),
            ),
            ContentSection.NOTIFICATIONS to listOf(
                cd("Notifications"),
                cd("Alerts"),
            ),
            ContentSection.PROFILE to listOf(
                cd("Profile"),
                cd("Your profile"),
            ),
        ),
        resourceCues = mapOf(
            ContentSection.REELS to listOf(
                id("com.facebook.katana:id/tab_reels", "Reels navigation entry"),
                id("com.facebook.katana:id/reels_tab"),
            ),
            ContentSection.HOME_FEED to listOf(
                id("com.facebook.katana:id/newsfeed_list", "Main news feed"),
                id("com.facebook.katana:id/feed_contextual_feed"),
            ),
        ),
        markerCues = mapOf(
            ContentSection.REELS to listOf(cd("Reels"), tx("Reels")),
        ),
        playerResourceCues = listOf(
            id("com.facebook.katana:id/video_viewer_container", "Reels video surface"),
            id("com.facebook.katana:id/reels_player_view"),
        ),
        feedResourceCues = listOf(
            id("com.facebook.katana:id/newsfeed_list"),
            id("com.facebook.katana:id/feed_contextual_feed"),
        ),
        tabBarResourceCues = listOf(
            id("com.facebook.katana:id/tab_bar"),
            id("com.facebook.katana:id/navigation_bar"),
        ),
        messageTabCues = listOf(cd("Messenger"), cd("Chats"), cd("Messages")),
        homeTabCues = listOf(cd("Home")),
        profileTabCues = listOf(cd("Profile")),
        notificationTabCues = listOf(cd("Notifications"), cd("Alerts")),
    )
}

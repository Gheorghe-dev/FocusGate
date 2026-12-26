package com.focusgate.domain.detector.spec

import com.focusgate.core.model.ContentSection
import com.focusgate.core.model.SupportedApp
import com.focusgate.domain.detector.AppSpec
import com.focusgate.domain.detector.CueKind
import com.focusgate.domain.detector.DetectionCue

/**
 * Detection configuration for Instagram Lite.
 *
 * Instagram Lite reuses a large part of the Instagram view hierarchy, so the tab
 * labels are shared with [InstagramSpec]; the resource ids differ and are kept separate
 * so that one application update cannot break the other.
 */
object InstagramLiteSpec {

    private fun cd(value: String) = DetectionCue(value, CueKind.CONTENT_DESCRIPTION, verified = false)
    private fun tx(value: String) = DetectionCue(value, CueKind.TEXT, verified = false)
    private fun id(value: String) = DetectionCue(value, CueKind.RESOURCE_ID, verified = false)

    val spec = AppSpec(
        app = SupportedApp.INSTAGRAM_LITE,
        packageNames = setOf("com.instagram.lite"),
        tabCues = mapOf(
            ContentSection.REELS to listOf(cd("Reels"), cd("Reels, tab"), tx("Reels")),
            ContentSection.HOME_FEED to listOf(cd("Home"), tx("Home")),
            ContentSection.SEARCH to listOf(cd("Search"), tx("Search")),
            ContentSection.EXPLORE_FEED to listOf(cd("Explore"), cd("Discover"), tx("Explore")),
            ContentSection.PROFILE to listOf(cd("Profile"), tx("Profile")),
            ContentSection.MESSAGES to listOf(cd("Direct"), cd("Messages"), cd("Inbox")),
        ),
        playerResourceCues = listOf(
            id("com.instagram.lite:id/reels_player_view"),
            id("com.instagram.lite:id/clips_viewer_container"),
        ),
        feedResourceCues = listOf(
            id("com.instagram.lite:id/feed_container"),
            id("com.instagram.lite:id/feed_recycler_view"),
        ),
        tabBarResourceCues = listOf(
            id("com.instagram.lite:id/tab_bar"),
            id("com.instagram.lite:id/tab_icon"),
        ),
        messageTabCues = listOf(cd("Direct"), cd("Messages")),
        homeTabCues = listOf(cd("Home")),
        searchTabCues = listOf(cd("Search")),
        profileTabCues = listOf(cd("Profile")),
    )
}

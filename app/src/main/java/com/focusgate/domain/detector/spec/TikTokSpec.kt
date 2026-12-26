package com.focusgate.domain.detector.spec

import com.focusgate.core.model.ContentSection
import com.focusgate.core.model.SupportedApp
import com.focusgate.domain.detector.AppSpec
import com.focusgate.domain.detector.CueKind
import com.focusgate.domain.detector.DetectionCue

/**
 * Detection configuration for TikTok.
 *
 * The module is wired up and ready, but the cues have not been validated against a
 * live installation, so the application is reported as "Needs app-specific work".
 */
object TikTokSpec {

    private fun cd(value: String) = DetectionCue(value, CueKind.CONTENT_DESCRIPTION, verified = false)
    private fun tx(value: String) = DetectionCue(value, CueKind.TEXT, verified = false)
    private fun id(value: String) = DetectionCue(value, CueKind.RESOURCE_ID, verified = false)

    val spec = AppSpec(
        app = SupportedApp.TIKTOK,
        packageNames = setOf("com.zhiliaoapp.musically"),
        tabCues = mapOf(
            ContentSection.FOR_YOU to listOf(cd("For You"), cd("For You, tab"), tx("For You")),
            ContentSection.HOME_FEED to listOf(cd("Following"), cd("Friends"), tx("Following")),
            ContentSection.PROFILE to listOf(cd("Profile"), cd("Me")),
            ContentSection.SEARCH to listOf(cd("Search"), tx("Search")),
            ContentSection.NOTIFICATIONS to listOf(cd("Inbox"), cd("Notifications")),
        ),
        resourceCues = mapOf(
            ContentSection.FOR_YOU to listOf(id("com.zhiliaoapp.musically:id/tab_for_you")),
        ),
        playerResourceCues = listOf(
            id("com.zhiliaoapp.musically:id/ugc_video_player"),
            id("com.zhiliaoapp.musically:id/video_container"),
        ),
        tabBarResourceCues = listOf(id("com.zhiliaoapp.musically:id/tab_bar")),
        homeTabCues = listOf(cd("Following")),
        searchTabCues = listOf(cd("Search")),
        profileTabCues = listOf(cd("Profile")),
        notificationTabCues = listOf(cd("Inbox")),
    )
}

package com.focusgate.domain.detector.spec

import com.focusgate.core.model.ContentSection
import com.focusgate.core.model.SupportedApp
import com.focusgate.domain.detector.AppSpec
import com.focusgate.domain.detector.CueKind
import com.focusgate.domain.detector.DetectionCue

/**
 * Detection configuration for Snapchat.
 *
 * Wired up and ready, but not yet validated against a live installation.
 */
object SnapchatSpec {

    private fun cd(value: String) = DetectionCue(value, CueKind.CONTENT_DESCRIPTION, verified = false)
    private fun tx(value: String) = DetectionCue(value, CueKind.TEXT, verified = false)
    private fun id(value: String) = DetectionCue(value, CueKind.RESOURCE_ID, verified = false)

    val spec = AppSpec(
        app = SupportedApp.SNAPCHAT,
        packageNames = setOf("com.snapchat.android"),
        tabCues = mapOf(
            ContentSection.STORIES to listOf(cd("Stories"), cd("Map"), tx("Stories")),
            ContentSection.MESSAGES to listOf(cd("Chat"), cd("Chats"), tx("Chat")),
            ContentSection.SEARCH to listOf(cd("Search"), cd("Discover"), tx("Discover")),
            ContentSection.PROFILE to listOf(cd("Profile"), cd("Me")),
        ),
        markerCues = mapOf(
            ContentSection.STORIES to listOf(cd("Stories"), tx("Stories")),
        ),
        playerResourceCues = listOf(
            id("com.snapchat.android:id/story_viewer_viewport"),
            id("com.snapchat.android:id/video_view"),
        ),
        tabBarResourceCues = listOf(id("com.snapchat.android:id/inner_app_bar")),
        messageTabCues = listOf(cd("Chat"), cd("Chats")),
        searchTabCues = listOf(cd("Search")),
        profileTabCues = listOf(cd("Profile"), cd("Me")),
    )
}

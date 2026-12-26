package com.focusgate.domain.detector.spec

import com.focusgate.core.model.ContentSection
import com.focusgate.core.model.SupportedApp
import com.focusgate.domain.detector.AppSpec
import com.focusgate.domain.detector.CueKind
import com.focusgate.domain.detector.DetectionCue

/** Detection configuration for Reddit. */
object RedditSpec {

    private fun cd(value: String, note: String = "") =
        DetectionCue(value, CueKind.CONTENT_DESCRIPTION, verified = false, note = note)

    private fun tx(value: String, note: String = "") =
        DetectionCue(value, CueKind.TEXT, verified = false, note = note)

    private fun id(value: String, note: String = "") =
        DetectionCue(value, CueKind.RESOURCE_ID, verified = false, note = note)

    val spec = AppSpec(
        app = SupportedApp.REDDIT,
        packageNames = setOf("com.reddit.frontpage"),
        tabCues = mapOf(
            ContentSection.HOME_FEED to listOf(
                cd("Home"),
                cd("Home, tab"),
                cd("Popular"),
                cd("Feed"),
                tx("Home"),
            ),
            ContentSection.SEARCH to listOf(
                cd("Search"),
                cd("Search, tab"),
                tx("Search"),
            ),
            ContentSection.MESSAGES to listOf(
                cd("Chat"),
                cd("Messages"),
                cd("Inbox"),
                tx("Chat"),
            ),
            ContentSection.PROFILE to listOf(
                cd("Profile"),
                cd("My profile"),
            ),
            ContentSection.SUBREDDIT to listOf(
                tx("r/", "Subreddit navigation"),
            ),
            ContentSection.NOTIFICATIONS to listOf(
                cd("Notifications"),
            ),
        ),
        resourceCues = mapOf(
            ContentSection.HOME_FEED to listOf(
                id("com.reddit.frontpage:id/main_feed", "Main feed list"),
                id("com.reddit.frontpage:id/reddit_feed"),
                id("com.reddit.frontpage:id/feed_list"),
            ),
            ContentSection.SEARCH to listOf(
                id("com.reddit.frontpage:id/search_bar"),
                id("com.reddit.frontpage:id/search_edit_text"),
            ),
            ContentSection.MESSAGES to listOf(
                id("com.reddit.frontpage:id/chat_tab"),
                id("com.reddit.frontpage:id/compose_message_button"),
            ),
        ),
        markerCues = mapOf(
            ContentSection.HOME_FEED to listOf(
                cd("Popular"),
                cd("Feed"),
            ),
        ),
        feedResourceCues = listOf(
            id("com.reddit.frontpage:id/main_feed"),
            id("com.reddit.frontpage:id/reddit_feed"),
        ),
        tabBarResourceCues = listOf(
            id("com.reddit.frontpage:id/tabbed_nav_layout"),
            id("com.reddit.frontpage:id/bottom_nav"),
        ),
        messageTabCues = listOf(cd("Chat"), cd("Messages")),
        homeTabCues = listOf(cd("Home"), cd("Popular")),
        searchTabCues = listOf(cd("Search")),
        profileTabCues = listOf(cd("Profile")),
        notificationTabCues = listOf(cd("Notifications")),
    )
}

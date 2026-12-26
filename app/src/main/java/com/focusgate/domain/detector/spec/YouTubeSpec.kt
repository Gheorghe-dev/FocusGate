package com.focusgate.domain.detector.spec

import com.focusgate.core.model.ContentSection
import com.focusgate.core.model.SupportedApp
import com.focusgate.domain.detector.AppSpec
import com.focusgate.domain.detector.CueKind
import com.focusgate.domain.detector.DetectionCue

/**
 * Detection configuration for YouTube.
 *
 * The Shorts rules are the important part: the navigation entry, the Shorts player and
 * the Shorts shelf inside the regular feed are detected separately so that regular
 * videos, subscriptions, playlists and channels keep working.
 *
 * All cues are candidates and are not yet confirmed against a live installation.
 */
object YouTubeSpec {

    private fun cd(value: String, note: String = "") =
        DetectionCue(value, CueKind.CONTENT_DESCRIPTION, verified = false, note = note)

    private fun tx(value: String, note: String = "") =
        DetectionCue(value, CueKind.TEXT, verified = false, note = note)

    private fun id(value: String, note: String = "") =
        DetectionCue(value, CueKind.RESOURCE_ID, verified = false, note = note)

    val spec = AppSpec(
        app = SupportedApp.YOUTUBE,
        packageNames = setOf("com.google.android.youtube"),
        tabCues = mapOf(
            ContentSection.SHORTS to listOf(
                cd("Shorts"),
                cd("Shorts, tab"),
                cd("Shorts tab"),
                tx("Shorts", "Bottom navigation entry"),
                id("com.google.android.youtube:id/shorts_nav_tab", "Shorts navigation entry"),
            ),
            ContentSection.HOME_FEED to listOf(
                cd("Home"),
                cd("Home, tab"),
                tx("Home"),
            ),
            ContentSection.SUBSCRIPTIONS to listOf(
                cd("Subscriptions"),
                cd("Subscriptions, tab"),
                tx("Subscriptions"),
            ),
            ContentSection.PLAYLISTS to listOf(
                cd("Playlists"),
                cd("Library"),
                cd("You"),
                tx("Library"),
            ),
            ContentSection.SEARCH to listOf(
                cd("Search"),
                cd("Search, tab"),
                cd("Search YouTube"),
                tx("Search"),
            ),
            ContentSection.NOTIFICATIONS to listOf(
                cd("Notifications"),
                cd("Notifications, tab"),
            ),
        ),
        resourceCues = mapOf(
            ContentSection.SHORTS to listOf(
                id("com.google.android.youtube:id/shorts_title"),
                id("com.google.android.youtube:id/shorts_description"),
                id("com.google.android.youtube:id/shorts_lockup_view"),
            ),
            ContentSection.SUBSCRIPTIONS to listOf(
                id("com.google.android.youtube:id/subscriptions_feed_fragment"),
                id("com.google.android.youtube:id/subscription_list"),
            ),
        ),
        markerCues = mapOf(
            ContentSection.SHORTS to listOf(
                cd("Shorts"),
                tx("Shorts", "Shelf header inside the regular feed"),
                cd("Shorts shelf"),
            ),
            ContentSection.SHORTS_SHELF to listOf(
                cd("Shorts"),
                tx("Shorts", "Shelf header inside the regular feed"),
            ),
        ),
        playerResourceCues = listOf(
            id("com.google.android.youtube:id/reel_player_view", "Shorts player"),
            id("com.google.android.youtube:id/shorts_player_view"),
            id("com.google.android.youtube:id/player_view", "Regular player - matched but treated differently"),
        ),
        feedResourceCues = listOf(
            id("com.google.android.youtube:id/browse_feed", "Regular home feed list"),
            id("com.google.android.youtube:id/feed_fragment_root"),
            id("com.google.android.youtube:id/rich_grid_feed"),
        ),
        tabBarResourceCues = listOf(
            id("com.google.android.youtube:id/tab_bar", "Bottom navigation"),
            id("com.google.android.youtube:id/navigation_bar"),
            id("com.google.android.youtube:id/tab_item"),
        ),
        homeTabCues = listOf(
            cd("Home"),
        ),
        searchTabCues = listOf(
            cd("Search"),
        ),
        notificationTabCues = listOf(
            cd("Notifications"),
        ),
        shelfResourceCues = listOf(
            id("com.google.android.youtube:id/shelf_title_text", "Shelf header"),
            id("com.google.android.youtube:id/shorts_shelf_title"),
            id("com.google.android.youtube:id/shelf_content"),
        ),
        playerSection = ContentSection.SHORTS,
        shelfSection = ContentSection.SHORTS_SHELF,
    )
}

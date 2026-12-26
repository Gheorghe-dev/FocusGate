package com.focusgate.domain.detector.spec

import com.focusgate.core.model.ContentSection
import com.focusgate.core.model.SupportedApp
import com.focusgate.domain.detector.AppSpec
import com.focusgate.domain.detector.CueKind
import com.focusgate.domain.detector.DetectionCue

/**
 * Detection configuration for Instagram.
 *
 * All cues below are *candidates* collected from public knowledge of the application.
 * None of them has been confirmed against a live installation yet, which is why every
 * cue is marked `verified = false` and the application is reported as
 * "Implemented, unverified" in the UI.
 *
 * To update the rules after an Instagram release: edit this file only.
 */
object InstagramSpec {

    private fun cd(value: String, note: String = "") =
        DetectionCue(value, CueKind.CONTENT_DESCRIPTION, verified = false, note = note)

    private fun tx(value: String, note: String = "") =
        DetectionCue(value, CueKind.TEXT, verified = false, note = note)

    private fun id(value: String, note: String = "") =
        DetectionCue(value, CueKind.RESOURCE_ID, verified = false, note = note)

    val spec = AppSpec(
        app = SupportedApp.INSTAGRAM,
        packageNames = setOf("com.instagram.android"),
        tabCues = mapOf(
            ContentSection.REELS to listOf(
                cd("Reels", "Bottom navigation entry"),
                cd("Reels tab"),
                cd("Reels, tab"),
                tx("Reels", "Top of feed carousel entry"),
            ),
            ContentSection.EXPLORE_FEED to listOf(
                cd("Explore"),
                cd("Explore, tab"),
                cd("Discover", "Instagram renamed the tab in some versions"),
                cd("Discover, tab"),
                tx("Explore"),
            ),
            ContentSection.SEARCH to listOf(
                cd("Search"),
                cd("Search, tab"),
                cd("Search and explore"),
                tx("Search"),
            ),
            ContentSection.PROFILE to listOf(
                cd("Profile"),
                cd("Profile, tab"),
                cd("Your profile"),
                tx("Profile"),
            ),
            ContentSection.HOME_FEED to listOf(
                cd("Home"),
                cd("Home, tab"),
                cd("Home feed"),
                tx("Home"),
            ),
            ContentSection.MESSAGES to listOf(
                cd("Direct"),
                cd("Direct, tab"),
                cd("Messages"),
                cd("Messenger"),
                cd("Inbox"),
                tx("Messages"),
            ),
        ),
        resourceCues = mapOf(
            ContentSection.POST_COMMENTS to listOf(
                id("com.instagram.android:id/comments_layout", "Comment sheet container"),
                id("com.instagram.android:id/row_comment_textview", "A single comment row"),
                id("com.instagram.android:id/comment_list_view", "Comment list"),
                id("com.instagram.android:id/layout_comment_thread", "Comment thread"),
            ),
            ContentSection.STORIES to listOf(
                id("com.instagram.android:id/reels_tray", "Story tray in the home feed"),
                id("com.instagram.android:id/reel_viewer_title", "Story viewer title"),
                id("com.instagram.android:id/stories_tray"),
            ),
            ContentSection.EXPLORE_FEED to listOf(
                id("com.instagram.android:id/grid_recyclerview", "Explore grid"),
                id("com.instagram.android:id/explore_grid_container"),
            ),
            ContentSection.MESSAGES to listOf(
                id("com.instagram.android:id/thread_list", "Thread list"),
                id("com.instagram.android:id/inbox_recycler_view", "Inbox list"),
            ),
        ),
        markerCues = mapOf(
            ContentSection.POST_COMMENTS to listOf(
                cd("Comment"),
                cd("View all comments"),
                cd("Leave a comment"),
                cd("Add a comment"),
                tx("View all comments"),
                tx("Comment"),
            ),
            ContentSection.STORIES to listOf(
                cd("Your story"),
                cd("See all stories"),
                cd("Stories"),
                tx("Your story"),
            ),
            ContentSection.REELS to listOf(
                cd("Reels"),
                tx("Reels"),
            ),
            ContentSection.EXPLORE_FEED to listOf(
                cd("Explore"),
                cd("Discover"),
                tx("Explore"),
            ),
        ),
        playerResourceCues = listOf(
            id("com.instagram.android:id/reels_player_view", "Reels video surface"),
            id("com.instagram.android:id/clips_viewer_container", "Clips viewer"),
            id("com.instagram.android:id/reel_viewer_container", "Reel viewer"),
            id("com.instagram.android:id/video_player", "Generic video player"),
        ),
        feedResourceCues = listOf(
            id("com.instagram.android:id/feed_container", "Main feed container"),
            id("com.instagram.android:id/feed_recycler_view"),
            id("com.instagram.android:id/main_feed_recycler"),
            id("com.instagram.android:id/row_feed_photo_profile_name", "A row inside the main feed"),
        ),
        tabBarResourceCues = listOf(
            id("com.instagram.android:id/tab_bar", "Bottom navigation"),
            id("com.instagram.android:id/bottom_tab_bar"),
            id("com.instagram.android:id/tab_bar_container"),
            id("com.instagram.android:id/tab_icon", "A single navigation icon"),
        ),
        messageTabCues = listOf(
            cd("Direct"),
            cd("Messages"),
            cd("Messenger"),
            cd("Inbox"),
            id("com.instagram.android:id/action_bar_threads_button", "Direct entry in the action bar"),
        ),
        homeTabCues = listOf(
            cd("Home"),
            cd("Home, tab"),
        ),
        searchTabCues = listOf(
            cd("Search"),
            cd("Search, tab"),
            cd("Search and explore"),
        ),
        profileTabCues = listOf(
            cd("Profile"),
            cd("Your profile"),
        ),
        notificationTabCues = listOf(
            cd("Notifications"),
            cd("Activity"),
        ),
        commentResourceCues = listOf(
            id("com.instagram.android:id/comments_layout"),
            id("com.instagram.android:id/row_comment_textview"),
        ),
        storyResourceCues = listOf(
            id("com.instagram.android:id/reels_tray"),
            id("com.instagram.android:id/reel_viewer_title"),
        ),
    )
}

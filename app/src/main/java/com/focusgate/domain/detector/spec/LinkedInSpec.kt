package com.focusgate.domain.detector.spec

import com.focusgate.core.model.ContentSection
import com.focusgate.core.model.SupportedApp
import com.focusgate.domain.detector.AppSpec
import com.focusgate.domain.detector.CueKind
import com.focusgate.domain.detector.DetectionCue

/**
 * Detection configuration for LinkedIn.
 *
 * LinkedIn keeps its valuable surfaces (messaging, job search, notifications) on
 * separate destinations, which is exactly what the blocking rules protect.
 */
object LinkedInSpec {

    private fun cd(value: String, note: String = "") =
        DetectionCue(value, CueKind.CONTENT_DESCRIPTION, verified = false, note = note)

    private fun tx(value: String, note: String = "") =
        DetectionCue(value, CueKind.TEXT, verified = false, note = note)

    private fun id(value: String, note: String = "") =
        DetectionCue(value, CueKind.RESOURCE_ID, verified = false, note = note)

    val spec = AppSpec(
        app = SupportedApp.LINKEDIN,
        packageNames = setOf("com.linkedin.android"),
        tabCues = mapOf(
            ContentSection.HOME_FEED to listOf(
                cd("Home"),
                cd("Feed"),
                cd("Home, tab"),
                tx("Home"),
            ),
            ContentSection.JOB_SEARCH to listOf(
                cd("Jobs"),
                cd("Job Search"),
                cd("Jobs, tab"),
                cd("My Network"),
                tx("Jobs"),
            ),
            ContentSection.MESSAGES to listOf(
                cd("Messaging"),
                cd("Messages"),
                tx("Messaging"),
            ),
            ContentSection.NOTIFICATIONS to listOf(
                cd("Notifications"),
                cd("My notifications"),
            ),
            ContentSection.PROFILE to listOf(
                cd("Me"),
                cd("Profile"),
            ),
            ContentSection.SEARCH to listOf(
                cd("Search"),
                tx("Search"),
            ),
        ),
        resourceCues = mapOf(
            ContentSection.HOME_FEED to listOf(
                id("com.linkedin.android:id/feed_fragment", "Main feed"),
                id("com.linkedin.android:id/feed_list"),
                id("com.linkedin.android:id/feed_recycler_view"),
            ),
            ContentSection.JOB_SEARCH to listOf(
                id("com.linkedin.android:id/jobs_tab"),
                id("com.linkedin.android:id/jobs_fragment"),
            ),
            ContentSection.MESSAGES to listOf(
                id("com.linkedin.android:id/messaging_tab"),
                id("com.linkedin.android:id/messaging_fragment"),
            ),
        ),
        markerCues = mapOf(
            ContentSection.JOB_SEARCH to listOf(cd("Jobs"), cd("Job Search"), tx("Jobs")),
        ),
        feedResourceCues = listOf(
            id("com.linkedin.android:id/feed_fragment"),
            id("com.linkedin.android:id/feed_list"),
        ),
        tabBarResourceCues = listOf(
            id("com.linkedin.android:id/navigation_bar"),
            id("com.linkedin.android:id/tab_bar"),
        ),
        messageTabCues = listOf(cd("Messaging"), cd("Messages")),
        homeTabCues = listOf(cd("Home"), cd("Feed")),
        searchTabCues = listOf(cd("Search")),
        profileTabCues = listOf(cd("Me"), cd("Profile")),
        notificationTabCues = listOf(cd("Notifications")),
        jobSearchTabCues = listOf(cd("Jobs"), cd("Job Search")),
    )
}

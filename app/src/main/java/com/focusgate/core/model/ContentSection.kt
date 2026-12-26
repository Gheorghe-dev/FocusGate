package com.focusgate.core.model

/**
 * A logical section of a target application, detected by an [com.focusgate.domain.detector.AppDetector].
 *
 * Detectors report *what kind of screen is visible*, never *what to do about it*.
 * The blocking engine is the only component allowed to turn a detection into a decision,
 * which keeps application-specific knowledge and user policy strictly separated.
 */
enum class ContentSection(val label: String) {
    // Short-form video
    REELS("Reels"),
    SHORTS("Shorts"),
    SHORTS_SHELF("Shorts shelf"),
    FOR_YOU("For You feed"),
    STORIES("Stories"),

    // Feeds
    HOME_FEED("Main feed"),
    EXPLORE_FEED("Explore feed"),
    TRENDING("Trending"),
    SUBREDDIT("Subreddit"),

    // Engagement traps
    POST_COMMENTS("Post comments"),

    // Productive surfaces that must survive blocking
    MESSAGES("Messages"),
    SEARCH("Search"),
    PROFILE("Profile"),
    NOTIFICATIONS("Notifications"),
    SUBSCRIPTIONS("Subscriptions"),
    PLAYLISTS("Playlists"),
    CHANNELS("Channels"),
    JOB_SEARCH("Job search"),
    ;

    /** Sections that are never blocked because they carry the useful part of the app. */
    val isProtectedSurface: Boolean
        get() = this in PROTECTED_SURFACES

    companion object {
        val PROTECTED_SURFACES: Set<ContentSection> = setOf(
            MESSAGES,
            SEARCH,
            PROFILE,
            NOTIFICATIONS,
            SUBSCRIPTIONS,
            PLAYLISTS,
            CHANNELS,
            JOB_SEARCH,
        )
    }
}

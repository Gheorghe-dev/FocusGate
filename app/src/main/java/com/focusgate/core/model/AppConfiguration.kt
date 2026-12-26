package com.focusgate.core.model

/** Where the user is sent when a feed is blocked. */
enum class FeedRedirect(val label: String) {
    HOME("Home"),
    PROFILE("Profile"),
    MESSAGES("Messages"),
}

/**
 * Per-application protection configuration.
 *
 * Each supported application owns exactly one row in the `app_configuration` table, so
 * changing one application's switches can never leak into another application's
 * configuration. Options that do not apply to a given application are simply ignored by
 * that application's detector.
 */
data class AppConfiguration(
    val packageName: String,
    /** Master switch for this application. */
    val enabled: Boolean = true,

    // ---- Instagram / short-form video -------------------------------------------
    /** Hide the Reels entry point on the Instagram home screen. */
    val hideReelsOnHome: Boolean = true,
    /** Block the Reels/Shorts player surface itself. */
    val blockReelsPlayer: Boolean = true,
    /** YouTube: prevent opening the Shorts feed at all. */
    val blockShortsFeed: Boolean = true,
    /** YouTube: hide Shorts shelves inside the regular feed. */
    val hideShortsShelf: Boolean = true,

    // ---- Feeds -------------------------------------------------------------------
    /** Block the main feed of the application. */
    val blockMainFeed: Boolean = false,
    /** Instagram: redirect to Direct Messages instead of the main feed. */
    val autoOpenDirectMessages: Boolean = false,
    /** Instagram: allow opening Reels that were received inside a DM thread. */
    val allowReelsInDirectMessages: Boolean = true,
    /** Facebook/Instagram: where to go when the main feed is blocked. */
    val feedRedirect: FeedRedirect = FeedRedirect.HOME,
    /** Hide the explore/discover feed. */
    val hideExploreFeed: Boolean = false,
    /** Keep the search surface reachable. */
    val keepSearchFunctional: Boolean = true,

    // ---- Engagement traps --------------------------------------------------------
    /** Instagram: block the comments sheet under a post. */
    val blockPostComments: Boolean = false,
    /** Instagram: block the Stories tray and viewer. */
    val blockStories: Boolean = false,

    // ---- Reddit / LinkedIn -------------------------------------------------------
    /** Hide individually distracting posts inside a feed. */
    val hideDistractingContent: Boolean = false,
    /** Stop the endless feed from continuing to load more items. */
    val preventEndlessScrolling: Boolean = false,
    /** Keep the messaging surface reachable. */
    val preserveMessaging: Boolean = true,
    /** Keep the job search surface reachable (LinkedIn). */
    val preserveJobSearch: Boolean = true,
    /** Keep the notification surface reachable. */
    val preserveNotifications: Boolean = true,

    // ---- Metadata ----------------------------------------------------------------
    /** Version of the detector rules that last matched for this application. */
    val detectorVersion: Int = 1,
    /** True when the detector for this application has been verified on a device. */
    val detectorVerified: Boolean = false,
    /** Last time the configuration was changed (epoch millis). */
    val updatedAt: Long = 0L,
) {
    val app: SupportedApp? get() = SupportedApp.fromPackageName(packageName)

    companion object {
        /** Defaults for a brand new application: protection on, short-form blocked. */
        fun defaultFor(app: SupportedApp): AppConfiguration = AppConfiguration(
            packageName = app.packageName,
            enabled = true,
            hideReelsOnHome = true,
            blockReelsPlayer = true,
            blockShortsFeed = true,
            hideShortsShelf = true,
            blockMainFeed = false,
            autoOpenDirectMessages = false,
            allowReelsInDirectMessages = true,
            feedRedirect = FeedRedirect.HOME,
            hideExploreFeed = false,
            keepSearchFunctional = true,
            blockPostComments = false,
            blockStories = false,
            hideDistractingContent = false,
            preventEndlessScrolling = false,
            preserveMessaging = true,
            preserveJobSearch = true,
            preserveNotifications = true,
            detectorVerified = app.verification == VerificationStatus.FULLY_VERIFIED,
        )
    }
}

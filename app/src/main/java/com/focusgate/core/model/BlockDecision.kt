package com.focusgate.core.model

/** Why FocusGate decided to intervene. */
enum class BlockReason(val label: String) {
    REELS_BLOCKED("Reels are blocked"),
    SHORTS_BLOCKED("Shorts are blocked"),
    SHORTS_SHELF_BLOCKED("Shorts shelves are hidden"),
    FEED_BLOCKED("The main feed is blocked"),
    EXPLORE_BLOCKED("The explore feed is hidden"),
    STORIES_BLOCKED("Stories are blocked"),
    COMMENTS_BLOCKED("Comments are blocked"),
    SCROLL_LIMIT_REACHED("Scrolling limit reached"),
    CONTINUOUS_SCROLL_LIMIT("Continuous scrolling limit reached"),
    DAILY_USAGE_LIMIT("Daily usage limit reached"),
    FOCUS_SESSION("A focus session is active"),
    BREAK_REMINDER("Time for a break"),
    PROTECTION_CHALLENGE("Protection needs to be confirmed"),
    BLOCKED_WEBSITE("This website is on your blocked list"),
    APP_BLOCKED("This application is blocked during your focus session"),
    MANUAL_OVERRIDE("Blocked by an active focus session"),
}

/** Which overlay screen should be presented for a [BlockReason]. */
enum class OverlayKind {
    BLOCKED_REELS,
    BLOCKED_SHORTS,
    BLOCKED_FEED,
    BLOCKED_EXPLORE,
    BLOCKED_STORIES,
    BLOCKED_COMMENTS,
    BLOCKED_WEBSITE,
    APP_BLOCKED,
    FOCUS_MODE,
    BREAK_REMINDER,
    SCROLL_INTERVENTION,
    CHALLENGE,
}

/**
 * A physical action FocusGate can perform on the offending application.
 *
 * These are implemented with the accessibility API (`ACTION_CLICK` on a resolved node,
 * `GLOBAL_ACTION_BACK`, `GLOBAL_ACTION_HOME`) - never with tap coordinates.
 */
enum class BlockAction {
    /** Do nothing beyond showing the overlay. */
    NONE,

    /** Dismiss the overlay as soon as the user leaves the offending section. */
    DISMISS_ON_LEAVE,

    /** Click the application's "Messages"/"Direct" tab to redirect the user. */
    REDIRECT_TO_MESSAGES,

    /** Click the application's "Home" tab to redirect the user. */
    REDIRECT_TO_HOME,

    /** Click the application's "Profile" tab to redirect the user. */
    REDIRECT_TO_PROFILE,

    /** Navigate back out of the offending section. */
    NAVIGATE_BACK,

    /** Leave the foreground application entirely. */
    LEAVE_APPLICATION,
}

/**
 * The result of evaluating a detection against the user's configuration.
 *
 * A decision is always produced - "allow" is represented by [allowed] = true - so that
 * callers never have to deal with a null decision.
 */
data class BlockDecision(
    val allowed: Boolean,
    val reason: BlockReason? = null,
    val overlayKind: OverlayKind? = null,
    val action: BlockAction = BlockAction.NONE,
    val severity: Severity = Severity.INFO,
    val message: String? = null,
    val detail: String? = null,
    val sections: Set<ContentSection> = emptySet(),
    /** Sections that should be hidden by drawing a scrim over them. */
    val hideSections: Set<ContentSection> = emptySet(),
    /** True when the decision came from a user-visible, persisted rule. */
    val persisted: Boolean = false,
) {
    enum class Severity { INFO, WARNING, STRONG }

    val isBlocking: Boolean get() = !allowed

    companion object {
        fun allow(sections: Set<ContentSection> = emptySet()) = BlockDecision(allowed = true, sections = sections)

        /** Allows the screen but hides the given sections with a scrim. */
        fun hide(sections: Set<ContentSection>) =
            BlockDecision(allowed = true, sections = sections, hideSections = sections)

        fun block(
            reason: BlockReason,
            overlayKind: OverlayKind,
            action: BlockAction = BlockAction.DISMISS_ON_LEAVE,
            severity: Severity = Severity.WARNING,
            message: String? = null,
            detail: String? = null,
            sections: Set<ContentSection> = emptySet(),
        ) = BlockDecision(
            allowed = false,
            reason = reason,
            overlayKind = overlayKind,
            action = action,
            severity = severity,
            message = message,
            detail = detail,
            sections = sections,
            persisted = true,
        )
    }
}

package com.focusgate.domain.detector

import com.focusgate.core.model.ContentSection
import com.focusgate.core.model.SupportedApp

/** The kind of cue a detector can look for. */
enum class CueKind {
    /** Matched against `AccessibilityNodeInfo.viewIdResourceName` (suffix match). */
    RESOURCE_ID,

    /** Matched against the node's content description. */
    CONTENT_DESCRIPTION,

    /** Matched against the node's visible text. */
    TEXT,
}

/**
 * One detection cue.
 *
 * [verified] is false for every cue that has not been confirmed against a live
 * installation of the target application. The UI and the documentation use this flag to
 * report an honest verification status instead of claiming more than has been proven.
 */
data class DetectionCue(
    val value: String,
    val kind: CueKind,
    val verified: Boolean = false,
    val note: String = "",
)

/**
 * The central, per-application description of how a target application can be detected.
 *
 * Every resource id, content description and text label that FocusGate relies on lives
 * here - never inside the detector logic - so that a third-party application update can
 * be handled by editing one spec file without touching anything else.
 */
data class AppSpec(
    val app: SupportedApp,
    /** Package names that belong to this application (for example the Lite variants). */
    val packageNames: Set<String>,
    /** Cues that identify a bottom navigation entry. */
    val tabCues: Map<ContentSection, List<DetectionCue>> = emptyMap(),
    /** Cues that identify a section by its resource id. */
    val resourceCues: Map<ContentSection, List<DetectionCue>> = emptyMap(),
    /** Cues that identify a section anywhere on screen (text / content description). */
    val markerCues: Map<ContentSection, List<DetectionCue>> = emptyMap(),
    /** Cues that identify the full screen short-form video player. */
    val playerResourceCues: List<DetectionCue> = emptyList(),
    /** Cues that identify the main feed container. */
    val feedResourceCues: List<DetectionCue> = emptyList(),
    /** Cues that identify the bottom navigation container. */
    val tabBarResourceCues: List<DetectionCue> = emptyList(),
    /** Cues for the messages / inbox entry. */
    val messageTabCues: List<DetectionCue> = emptyList(),
    /** Cues for the home entry. */
    val homeTabCues: List<DetectionCue> = emptyList(),
    /** Cues for the search entry. */
    val searchTabCues: List<DetectionCue> = emptyList(),
    /** Cues for the profile entry. */
    val profileTabCues: List<DetectionCue> = emptyList(),
    /** Cues for the notifications entry. */
    val notificationTabCues: List<DetectionCue> = emptyList(),
    /** Cues for the job search entry (LinkedIn). */
    val jobSearchTabCues: List<DetectionCue> = emptyList(),
    /** Cues that identify the comment list container. */
    val commentResourceCues: List<DetectionCue> = emptyList(),
    /** Cues that identify the story tray / story viewer. */
    val storyResourceCues: List<DetectionCue> = emptyList(),
    /** Cues that identify a "shelf" / horizontal carousel. */
    val shelfResourceCues: List<DetectionCue> = emptyList(),
    /** The section a full screen player belongs to (Reels for most apps, Shorts for YouTube). */
    val playerSection: ContentSection = ContentSection.REELS,
    /** The section a shelf / carousel belongs to. */
    val shelfSection: ContentSection = ContentSection.SHORTS_SHELF,
) {
    val primaryPackageName: String get() = app.packageName

    /** True when at least one cue of this spec has been verified on a device. */
    val hasVerifiedCue: Boolean
        get() = tabCues.values.flatten().any { it.verified } ||
            resourceCues.values.flatten().any { it.verified } ||
            markerCues.values.flatten().any { it.verified } ||
            playerResourceCues.any { it.verified } ||
            feedResourceCues.any { it.verified }
}

/** Extra, application specific facts a detector can report about the current screen. */
enum class DetectionFlag {
    IN_MAIN_FEED,
    IN_REELS_PLAYER,
    IN_SHORTS_PLAYER,
    IN_EXPLORE,
    IN_STORIES_VIEWER,
    IN_STORY_TRAY,
    IN_POST_COMMENTS,
    IN_DIRECT_MESSAGES,
    IN_SHORTS_SHELF,
    IN_JOB_SEARCH,
    IN_SUBREDDIT,
    IN_NOTIFICATIONS,
}

/** The result of analysing one screen of a target application. */
data class Detection(
    val app: SupportedApp,
    /** Content sections that are currently visible on the screen. */
    val sections: Set<ContentSection> = emptySet(),
    /** Navigation entries that are available (present in the navigation bar). */
    val availableTabs: Set<ContentSection> = emptySet(),
    /** The navigation entry that is currently selected, when it could be determined. */
    val selectedSection: ContentSection? = null,
    /** Additional application specific facts about the screen. */
    val flags: Set<DetectionFlag> = emptySet(),
    /** All navigation labels that were found on the screen. */
    val tabLabels: Set<String> = emptySet(),
    /** The navigation entry that is currently selected, when it could be determined. */
    val selectedTab: String? = null,
    /** The node that identified each section - used to hide or redirect to it. */
    val matchedNodes: Map<ContentSection, AccessibilityNode> = emptyMap(),
    /** The navigation entry node for each destination - used to redirect the user. */
    val navNodes: Map<ContentSection, AccessibilityNode> = emptyMap(),
    /** The node of the full screen short-form player, when one is on screen. */
    val playerNode: AccessibilityNode? = null,
    /** The node of the main feed container, when one is on screen. */
    val feedNode: AccessibilityNode? = null,
    /** Human readable list of the cues that matched. Shown in the diagnostics screen. */
    val cues: List<String> = emptyList(),
    /** True when the detector is confident about what is on screen. */
    val confident: Boolean = false,
) {
    fun has(section: ContentSection): Boolean = sections.contains(section)

    fun hasFlag(flag: DetectionFlag): Boolean = flags.contains(flag)
}

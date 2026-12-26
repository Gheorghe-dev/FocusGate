package com.focusgate.domain.detector

import com.focusgate.core.model.ContentSection

/**
 * The generic, spec driven detector.
 *
 * It knows nothing about any specific application: everything it matches on comes from
 * the [AppSpec]. Application specific refinements live in the subclasses, which only
 * *interpret* the result of the generic matching.
 *
 * The distinction that matters:
 *  - **sections** = content that is currently on screen (the Reels player, the main feed,
 *    the comment sheet).
 *  - **availableTabs** = navigation entries that exist (the "Messages" tab).
 * Keeping the two apart is what allows FocusGate to redirect a user to Messages without
 * pretending that the whole application is a messaging screen.
 */
open class SpecDrivenDetector(override val spec: AppSpec) : AppDetector {

    override fun detect(snapshot: ScreenSnapshot): Detection {
        val root = snapshot.root ?: return Detection(spec.app)

        val visible = root.findAll { it.isVisibleToUser }
        if (visible.isEmpty()) return Detection(spec.app)

        val sections = linkedSetOf<ContentSection>()
        val availableTabs = linkedSetOf<ContentSection>()
        val matchedNodes = linkedMapOf<ContentSection, AccessibilityNode>()
        val cues = mutableListOf<String>()
        val tabLabels = linkedSetOf<String>()
        var selectedSection: ContentSection? = null
        var selectedTab: String? = null

        // ---------------------------------------------------------------- navigation
        spec.tabCues.forEach { (section, tabCues) ->
            val node = visible.firstOrNull { candidate ->
                isTabNode(candidate) && tabCues.any { it.matches(candidate) }
            }
            if (node != null) {
                availableTabs += section
                matchedNodes.putIfAbsent(section, node)
                val label = node.contentDescription ?: node.text
                if (!label.isNullOrBlank()) tabLabels += label
                cues += "tab:${section.name}='${label}'"
                if (node.isSelected) {
                    selectedSection = section
                    selectedTab = label
                }
            }
        }

        // ------------------------------------------------------------- resource ids
        spec.resourceCues.forEach { (section, resourceCues) ->
            val node = visible.firstOrNull { candidate -> resourceCues.any { it.matches(candidate) } }
            if (node != null) {
                sections += section
                matchedNodes.putIfAbsent(section, node)
                cues += "res:${section.name}='${node.viewIdResourceName}'"
            }
        }

        // ------------------------------------------------------------------ markers
        spec.markerCues.forEach { (section, markerCues) ->
            val node = visible.firstOrNull { candidate -> markerCues.any { it.matches(candidate) } }
            if (node != null) {
                sections += section
                matchedNodes.putIfAbsent(section, node)
                cues += "marker:${section.name}='${node.contentDescription ?: node.text}'"
            }
        }

        // ------------------------------------------------------------------- player
        val player = visible.firstOrNull { candidate -> spec.playerResourceCues.any { it.matches(candidate) } }
        if (player != null) {
            sections += spec.playerSection
            matchedNodes.putIfAbsent(spec.playerSection, player)
            cues += "player:'${player.viewIdResourceName}'"
        }

        // --------------------------------------------------------------------- feed
        val feed = visible.firstOrNull { candidate -> spec.feedResourceCues.any { it.matches(candidate) } }
        if (feed != null) {
            sections += ContentSection.HOME_FEED
            matchedNodes.putIfAbsent(ContentSection.HOME_FEED, feed)
            cues += "feed:'${feed.viewIdResourceName}'"
        }

        // -------------------------------------------------------------------- shelf
        val shelf = visible.firstOrNull { candidate -> spec.shelfResourceCues.any { it.matches(candidate) } }
        if (shelf != null) {
            sections += spec.shelfSection
            matchedNodes.putIfAbsent(spec.shelfSection, shelf)
            cues += "shelf:'${shelf.viewIdResourceName}'"
        }

        // --------------------------------------------------- explicit navigation hits
        val navNodes = linkedMapOf<ContentSection, AccessibilityNode>()
        findNavigationTarget(visible, spec.messageTabCues)?.let {
            navNodes[ContentSection.MESSAGES] = it
            cues += "nav:messages"
        }
        findNavigationTarget(visible, spec.homeTabCues)?.let {
            navNodes[ContentSection.HOME_FEED] = it
            cues += "nav:home"
        }
        findNavigationTarget(visible, spec.searchTabCues)?.let {
            navNodes[ContentSection.SEARCH] = it
            cues += "nav:search"
        }
        findNavigationTarget(visible, spec.profileTabCues)?.let {
            navNodes[ContentSection.PROFILE] = it
            cues += "nav:profile"
        }
        findNavigationTarget(visible, spec.notificationTabCues)?.let {
            navNodes[ContentSection.NOTIFICATIONS] = it
            cues += "nav:notifications"
        }
        findNavigationTarget(visible, spec.jobSearchTabCues)?.let {
            navNodes[ContentSection.JOB_SEARCH] = it
            cues += "nav:jobs"
        }

        val base = Detection(
            app = spec.app,
            sections = sections,
            availableTabs = availableTabs,
            selectedSection = selectedSection,
            flags = emptySet(),
            tabLabels = tabLabels,
            selectedTab = selectedTab,
            matchedNodes = matchedNodes,
            navNodes = navNodes,
            playerNode = player,
            feedNode = feed,
            cues = cues,
            confident = cues.isNotEmpty(),
        )

        return refine(base, visible)
    }

    /**
     * Hook for application specific interpretation of the generic result.
     *
     * Subclasses add flags such as "the user is currently in a direct message thread"
     * or "the Shorts shelf is visible inside the regular feed".
     */
    protected open fun refine(detection: Detection, visible: List<AccessibilityNode>): Detection = detection

    // ------------------------------------------------------------------- helpers

    /**
     * A node is considered part of the navigation bar when it is clickable or when its
     * resource id looks like a tab element. This keeps ordinary feed content from being
     * mistaken for a navigation entry.
     */
    protected fun isTabNode(node: AccessibilityNode): Boolean {
        if (node.isClickable) return true
        val id = node.viewIdResourceName?.lowercase() ?: return false
        return id.contains("tab") || id.contains("nav") || id.contains("bottom_bar") || id.contains("menu_item")
    }

    private fun findNavigationTarget(
        visible: List<AccessibilityNode>,
        cues: List<DetectionCue>,
    ): AccessibilityNode? {
        if (cues.isEmpty()) return null
        return visible.firstOrNull { candidate ->
            (candidate.isClickable || candidate.viewIdResourceName != null) && cues.any { it.matches(candidate) }
        }
    }
}

/**
 * Matches a cue against a node.
 *
 * Resource ids are matched as a suffix so that the application prefix
 * (`com.instagram.android:id/...`) does not have to be repeated in every spec.
 */
fun DetectionCue.matches(node: AccessibilityNode): Boolean = when (kind) {
    CueKind.RESOURCE_ID -> {
        val id = node.viewIdResourceName ?: return false
        id.equals(value, ignoreCase = true) || id.endsWith(value, ignoreCase = true) ||
            id.substringAfterLast('/').equals(value, ignoreCase = true)
    }

    CueKind.CONTENT_DESCRIPTION -> {
        val description = node.contentDescription ?: return false
        description.trim().equals(value, ignoreCase = true) ||
            (value.length >= 4 && description.contains(value, ignoreCase = true))
    }

    CueKind.TEXT -> {
        val text = node.text ?: return false
        text.trim().equals(value, ignoreCase = true) ||
            (value.length >= 4 && text.contains(value, ignoreCase = true))
    }
}

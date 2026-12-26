package com.focusgate.domain.detector.apps

import com.focusgate.core.model.ContentSection
import com.focusgate.domain.detector.AccessibilityNode
import com.focusgate.domain.detector.Detection
import com.focusgate.domain.detector.DetectionFlag
import com.focusgate.domain.detector.SpecDrivenDetector
import com.focusgate.domain.detector.hasResourceSuffix
import com.focusgate.domain.detector.spec.InstagramSpec

/**
 * Detector for Instagram.
 *
 * Beyond the generic matching it answers the two questions the blocking rules depend on:
 *  - "is the user looking at Reels?" (the player surface or the selected Reels tab)
 *  - "is the user inside a direct message thread?" (so that Reels received in a DM can
 *    stay available when the user allows it)
 */
class InstagramDetector : SpecDrivenDetector(InstagramSpec.spec) {

    override fun refine(detection: Detection, visible: List<AccessibilityNode>): Detection {
        val flags = detection.flags.toMutableSet()
        val sections = detection.sections.toMutableSet()
        val cues = detection.cues.toMutableList()

        val reelsSelected = detection.selectedSection == ContentSection.REELS

        // ---------------------------------------------------------- Reels player
        // Only the full screen player counts - the Reels *tab* being visible on the home
        // screen does not mean the user is watching a reel.
        val playerNode = detection.playerNode
        if (playerNode != null || reelsSelected) {
            flags += DetectionFlag.IN_REELS_PLAYER
            cues += "flag:reels-player"
        }

        // -------------------------------------------------------- direct messages
        val messagesVisible = detection.has(ContentSection.MESSAGES)
        val messagesSelected = detection.selectedSection == ContentSection.MESSAGES
        val threadHeader = visible.any { node ->
            node.hasResourceSuffix("thread_list") || node.hasResourceSuffix("inbox_recycler_view")
        }
        if (messagesVisible || messagesSelected || threadHeader) {
            flags += DetectionFlag.IN_DIRECT_MESSAGES
            cues += "flag:direct-messages"
        }

        // -------------------------------------------------------------- main feed
        if (detection.has(ContentSection.HOME_FEED) && !reelsSelected && !flags.contains(DetectionFlag.IN_DIRECT_MESSAGES)) {
            flags += DetectionFlag.IN_MAIN_FEED
            cues += "flag:main-feed"
        }

        // ---------------------------------------------------------------- stories
        if (detection.has(ContentSection.STORIES)) {
            flags += DetectionFlag.IN_STORY_TRAY
            cues += "flag:story-tray"
        }

        // --------------------------------------------------------------- comments
        if (detection.has(ContentSection.POST_COMMENTS)) {
            flags += DetectionFlag.IN_POST_COMMENTS
            cues += "flag:post-comments"
        }

        // ---------------------------------------------------------------- explore
        if (detection.has(ContentSection.EXPLORE_FEED)) {
            flags += DetectionFlag.IN_EXPLORE
            cues += "flag:explore"
        }

        return detection.copy(
            sections = sections,
            flags = flags,
            cues = cues,
            confident = cues.isNotEmpty(),
        )
    }
}

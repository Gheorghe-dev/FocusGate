package com.focusgate.domain.detector.apps

import com.focusgate.core.model.ContentSection
import com.focusgate.domain.detector.AccessibilityNode
import com.focusgate.domain.detector.Detection
import com.focusgate.domain.detector.DetectionFlag
import com.focusgate.domain.detector.SpecDrivenDetector
import com.focusgate.domain.detector.spec.FacebookSpec

/** Detector for Facebook. */
class FacebookDetector : SpecDrivenDetector(FacebookSpec.spec) {

    override fun refine(detection: Detection, visible: List<AccessibilityNode>): Detection {
        val flags = detection.flags.toMutableSet()
        val cues = detection.cues.toMutableList()

        val reelsSelected = detection.selectedSection == ContentSection.REELS
        if (reelsSelected || detection.has(ContentSection.REELS)) {
            flags += DetectionFlag.IN_REELS_PLAYER
            cues += "flag:reels"
        }
        if (detection.has(ContentSection.HOME_FEED) && !reelsSelected) {
            flags += DetectionFlag.IN_MAIN_FEED
            cues += "flag:main-feed"
        }
        if (detection.has(ContentSection.MESSAGES)) {
            flags += DetectionFlag.IN_DIRECT_MESSAGES
            cues += "flag:messages"
        }

        return detection.copy(flags = flags, cues = cues, confident = cues.isNotEmpty())
    }
}

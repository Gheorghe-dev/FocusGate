package com.focusgate.domain.detector.apps

import com.focusgate.core.model.ContentSection
import com.focusgate.domain.detector.AccessibilityNode
import com.focusgate.domain.detector.Detection
import com.focusgate.domain.detector.DetectionFlag
import com.focusgate.domain.detector.SpecDrivenDetector
import com.focusgate.domain.detector.spec.RedditSpec

/** Detector for Reddit. */
class RedditDetector : SpecDrivenDetector(RedditSpec.spec) {

    override fun refine(detection: Detection, visible: List<AccessibilityNode>): Detection {
        val flags = detection.flags.toMutableSet()
        val cues = detection.cues.toMutableList()

        if (detection.has(ContentSection.HOME_FEED)) {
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

package com.focusgate.domain.detector.apps

import com.focusgate.core.model.ContentSection
import com.focusgate.domain.detector.AccessibilityNode
import com.focusgate.domain.detector.Detection
import com.focusgate.domain.detector.DetectionFlag
import com.focusgate.domain.detector.SpecDrivenDetector
import com.focusgate.domain.detector.spec.YouTubeSpec

/**
 * Detector for YouTube.
 *
 * It distinguishes the full screen Shorts player from a Shorts shelf inside the regular
 * feed, because the two are handled by different rules:
 *  - the player is blocked with an overlay,
 *  - the shelf is hidden with a scrim drawn over the shelf area.
 */
class YouTubeDetector : SpecDrivenDetector(YouTubeSpec.spec) {

    override fun refine(detection: Detection, visible: List<AccessibilityNode>): Detection {
        val flags = detection.flags.toMutableSet()
        val cues = detection.cues.toMutableList()

        val shortsPlayer = detection.playerNode?.viewIdResourceName
        val isPlayer = shortsPlayer != null && (
            shortsPlayer.contains("reel_player", ignoreCase = true) ||
                shortsPlayer.contains("shorts_player", ignoreCase = true) ||
                shortsPlayer.contains("player_view", ignoreCase = true)
            )

        if (isPlayer || detection.selectedSection == ContentSection.SHORTS) {
            flags += DetectionFlag.IN_SHORTS_PLAYER
            cues += "flag:shorts-player"
        }

        val shelfNode = detection.matchedNodes[ContentSection.SHORTS_SHELF]
        if (shelfNode != null && !isPlayer) {
            flags += DetectionFlag.IN_SHORTS_SHELF
            cues += "flag:shorts-shelf"
        }

        return detection.copy(
            flags = flags,
            cues = cues,
            confident = cues.isNotEmpty(),
        )
    }
}

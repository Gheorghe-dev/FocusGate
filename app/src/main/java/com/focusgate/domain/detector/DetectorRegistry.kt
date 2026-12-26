package com.focusgate.domain.detector

import com.focusgate.core.model.SupportedApp
import com.focusgate.domain.detector.apps.FacebookDetector
import com.focusgate.domain.detector.apps.FacebookLiteDetector
import com.focusgate.domain.detector.apps.InstagramDetector
import com.focusgate.domain.detector.apps.InstagramLiteDetector
import com.focusgate.domain.detector.apps.LinkedInDetector
import com.focusgate.domain.detector.apps.RedditDetector
import com.focusgate.domain.detector.apps.SnapchatDetector
import com.focusgate.domain.detector.apps.TikTokDetector
import com.focusgate.domain.detector.apps.YouTubeDetector
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The registry of all application detectors.
 *
 * Adding a new application means adding one detector and one entry here - no other
 * component has to change.
 */
@Singleton
class DetectorRegistry @Inject constructor() {

    private val detectors: List<AppDetector> = listOf(
        InstagramDetector(),
        YouTubeDetector(),
        FacebookDetector(),
        RedditDetector(),
        LinkedInDetector(),
        TikTokDetector(),
        SnapchatDetector(),
        InstagramLiteDetector(),
        FacebookLiteDetector(),
    )

    /** Every detector FocusGate knows about. */
    fun all(): List<AppDetector> = detectors

    /** The detector that handles [packageName], or null when the app is not supported. */
    fun forPackage(packageName: String?): AppDetector? {
        if (packageName.isNullOrBlank()) return null
        return detectors.firstOrNull { it.handles(packageName) }
    }

    /** The detector for a supported application. */
    fun forApp(app: SupportedApp): AppDetector? =
        detectors.firstOrNull { it.app == app }

    /** The package names FocusGate can currently monitor. */
    fun monitoredPackages(): Set<String> = detectors.flatMap { it.spec.packageNames }.toSet()
}

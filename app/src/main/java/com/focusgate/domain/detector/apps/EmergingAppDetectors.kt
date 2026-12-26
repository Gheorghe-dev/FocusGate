package com.focusgate.domain.detector.apps

import com.focusgate.domain.detector.SpecDrivenDetector
import com.focusgate.domain.detector.spec.FacebookLiteSpec
import com.focusgate.domain.detector.spec.InstagramLiteSpec
import com.focusgate.domain.detector.spec.SnapchatSpec
import com.focusgate.domain.detector.spec.TikTokSpec

/**
 * The detectors of the applications that are wired up but whose rules still need to be
 * validated against a live installation.
 *
 * They are real detectors - they run - but the application is reported as
 * "Needs app-specific work" until the cues have been confirmed on a device.
 */
class TikTokDetector : SpecDrivenDetector(TikTokSpec.spec)

class SnapchatDetector : SpecDrivenDetector(SnapchatSpec.spec)

class InstagramLiteDetector : SpecDrivenDetector(InstagramLiteSpec.spec)

class FacebookLiteDetector : SpecDrivenDetector(FacebookLiteSpec.spec)

package com.focusgate.domain.detector

import com.focusgate.core.model.SupportedApp

/**
 * A snapshot of the screen that is being analysed.
 *
 * The production implementation is created from an `AccessibilityEvent`; unit tests
 * build one from a [com.focusgate.domain.detector.testing.FakeAccessibilityNode] tree.
 */
data class ScreenSnapshot(
    val packageName: String,
    val root: AccessibilityNode?,
    /** The type of the accessibility event that triggered the analysis. */
    val eventType: Int = 0,
    /** The name of the window class that produced the event. */
    val className: String? = null,
) {
    companion object {
        const val EVENT_WINDOW_STATE_CHANGED = 32
        const val EVENT_WINDOW_CONTENT_CHANGED = 2048
        const val EVENT_VIEW_SCROLLED = 4096
    }
}

/**
 * Detects the sections of one target application.
 *
 * A detector only reports *what is on screen*. It never decides what to do about it -
 * that is the job of the blocking engine.
 */
interface AppDetector {

    /** The centralized configuration of the application this detector handles. */
    val spec: AppSpec

    /** The application this detector belongs to. */
    val app: SupportedApp get() = spec.app

    /** Analyses the current screen. */
    fun detect(snapshot: ScreenSnapshot): Detection

    /** True when this detector can handle the given package name. */
    fun handles(packageName: String): Boolean = spec.packageNames.contains(packageName)
}

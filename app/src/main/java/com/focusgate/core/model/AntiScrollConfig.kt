package com.focusgate.core.model

/** How strongly FocusGate reacts when a scrolling limit is reached. */
enum class InterventionIntensity(val label: String, val description: String) {
    GENTLE(
        label = "Gentle",
        description = "A quiet banner appears; the application keeps working.",
    ),
    BALANCED(
        label = "Balanced",
        description = "A dismissible card with a break suggestion appears.",
    ),
    STRICT(
        label = "Strict",
        description = "A blocking overlay asks you to confirm before you continue.",
    ),
}

/**
 * AntiScroll configuration. Every threshold is user configurable and persisted locally.
 */
data class AntiScrollConfig(
    /** Maximum time the user may scroll continuously before an intervention. */
    val maxContinuousScrollMinutes: Int = 5,
    /** Maximum foreground time per day for a monitored application. */
    val maxDailyUsageMinutes: Int = 120,
    /** Suggested break interval in minutes. */
    val breakIntervalMinutes: Int = 30,
    /** Percentage of the limit at which a gentle warning is shown. */
    val warningThresholdPercent: Int = 80,
    /** How strong the reaction is. */
    val interventionIntensity: InterventionIntensity = InterventionIntensity.BALANCED,
    /** Applications the user explicitly opted into monitoring. */
    val monitoredPackages: Set<String> = emptySet(),
    /** Cooldown after an intervention, in minutes. */
    val cooldownMinutes: Int = 15,
    /** Show a break reminder after this much uninterrupted scrolling, in minutes. */
    val prolongedScrollWarningMinutes: Int = 3,
    /** Show break reminders as system notifications as well. */
    val remindersEnabled: Boolean = true,
)

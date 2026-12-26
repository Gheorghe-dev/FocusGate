package com.focusgate.domain.scroll

import com.focusgate.core.model.AntiScrollConfig
import com.focusgate.core.model.InterventionIntensity
import com.focusgate.core.time.TimeProvider
import javax.inject.Inject
import javax.inject.Singleton

/** The result of analysing one scroll gesture. */
data class ScrollSnapshot(
    val packageName: String,
    /** How long the user has been scrolling without a longer pause. */
    val continuousScrollMillis: Long,
    /** Total scrolling time recorded for this application. */
    val totalScrollMillis: Long,
    /** Number of gestures in the current burst. */
    val gestureCount: Int,
    /** True while the application is in the cooldown window after an intervention. */
    val inCooldown: Boolean,
)

/** What the analyser recommends doing about the current scrolling behaviour. */
data class ScrollEvaluation(
    /** True when a gentle warning should be shown. */
    val warn: Boolean,
    /** True when the configured intervention should be triggered. */
    val intervene: Boolean,
    val severity: InterventionIntensity,
    val scrollMillis: Long,
    val limitMillis: Long,
    val inCooldown: Boolean,
)

/**
 * Detects repetitive, prolonged scrolling.
 *
 * The analyser groups scroll gestures into *bursts*: gestures that arrive less than
 * [BURST_GAP_MILLIS] apart belong to the same burst, a longer pause ends it. The
 * duration of the current burst is what the "maximum continuous scrolling" limit is
 * compared against, which is far more meaningful than counting raw gesture events.
 */
@Singleton
class ScrollAnalyzer @Inject constructor(
    private val timeProvider: TimeProvider,
) {

    private data class Burst(
        var start: Long = 0L,
        var last: Long = 0L,
        var gestures: Int = 0,
    )

    private val bursts = mutableMapOf<String, Burst>()
    private val totals = mutableMapOf<String, Long>()
    private val cooldownUntil = mutableMapOf<String, Long>()

    /** Records a scroll gesture and returns the new state of the burst. */
    fun onScrollEvent(packageName: String, timestamp: Long = timeProvider.now()): ScrollSnapshot {
        val burst = bursts.getOrPut(packageName) { Burst(start = timestamp, last = timestamp) }
        val delta = (timestamp - burst.last).coerceAtLeast(0L)
        if (delta > BURST_GAP_MILLIS) {
            // A longer pause: the previous burst ended, a new one starts now.
            burst.start = timestamp
            burst.gestures = 0
        }
        burst.last = timestamp
        burst.gestures += 1

        val continuous = (timestamp - burst.start).coerceAtLeast(0L)
        // Only the time between two gestures counts as scrolling time.
        totals[packageName] = (totals[packageName] ?: 0L) + delta

        return ScrollSnapshot(
            packageName = packageName,
            continuousScrollMillis = continuous,
            totalScrollMillis = totals[packageName] ?: 0L,
            gestureCount = burst.gestures,
            inCooldown = isInCooldown(packageName, timestamp),
        )
    }

    /**
     * Compares the current scrolling behaviour with the user's configuration.
     *
     * @param config the AntiScroll configuration
     * @param dailyUsageMillis how long the application has been used today
     */
    fun evaluate(
        snapshot: ScrollSnapshot,
        config: AntiScrollConfig,
        dailyUsageMillis: Long,
        now: Long = timeProvider.now(),
    ): ScrollEvaluation {
        val continuousLimit = config.maxContinuousScrollMinutes * 60_000L
        val dailyLimit = config.maxDailyUsageMinutes * 60_000L
        val warningAt = (continuousLimit * config.warningThresholdPercent) / 100

        // The cooldown is re-evaluated here: the snapshot may have been taken before the
        // cooldown started.
        val inCooldown = isInCooldown(snapshot.packageName, now)
        if (inCooldown) {
            return ScrollEvaluation(
                warn = false,
                intervene = false,
                severity = config.interventionIntensity,
                scrollMillis = snapshot.continuousScrollMillis,
                limitMillis = continuousLimit,
                inCooldown = true,
            )
        }

        val dailyExceeded = dailyUsageMillis >= dailyLimit
        val continuousExceeded = snapshot.continuousScrollMillis >= continuousLimit

        return ScrollEvaluation(
            warn = !continuousExceeded && snapshot.continuousScrollMillis >= warningAt,
            intervene = continuousExceeded || dailyExceeded,
            severity = config.interventionIntensity,
            scrollMillis = snapshot.continuousScrollMillis,
            limitMillis = continuousLimit,
            inCooldown = false,
        )
    }

    /** Starts the cooldown window for an application. */
    fun startCooldown(packageName: String, minutes: Int, now: Long = timeProvider.now()) {
        cooldownUntil[packageName] = now + minutes * 60_000L
    }

    fun isInCooldown(packageName: String, now: Long = timeProvider.now()): Boolean {
        val until = cooldownUntil[packageName] ?: return false
        return now < until
    }

    /** Milliseconds left in the cooldown window. */
    fun cooldownRemaining(packageName: String, now: Long = timeProvider.now()): Long {
        val until = cooldownUntil[packageName] ?: return 0L
        return (until - now).coerceAtLeast(0L)
    }

    /** The current continuous scrolling time of an application. */
    fun continuousScrollMillis(packageName: String, now: Long = timeProvider.now()): Long {
        val burst = bursts[packageName] ?: return 0L
        return (now - burst.start).coerceAtLeast(0L)
    }

    /** Forgets all state - used when the service restarts. */
    fun reset() {
        bursts.clear()
        totals.clear()
        cooldownUntil.clear()
    }

    companion object {
        /** Two scroll gestures further apart than this end the current burst. */
        const val BURST_GAP_MILLIS = 1_500L
    }
}

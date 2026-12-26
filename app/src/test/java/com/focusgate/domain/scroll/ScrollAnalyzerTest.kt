package com.focusgate.domain.scroll

import com.focusgate.core.model.AntiScrollConfig
import com.focusgate.core.model.InterventionIntensity
import com.focusgate.core.time.FakeTimeProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests for the scrolling behaviour analyser. */
class ScrollAnalyzerTest {

    private val time = FakeTimeProvider(1_000_000L)
    private val analyzer = ScrollAnalyzer(time)

    private val config = AntiScrollConfig(
        maxContinuousScrollMinutes = 5,
        maxDailyUsageMinutes = 120,
        warningThresholdPercent = 80,
        interventionIntensity = InterventionIntensity.BALANCED,
        cooldownMinutes = 15,
    )

    /**
     * Simulates a realistic scroll stream: one gesture every [intervalMillis] for the
     * given [durationMillis]. This is what the accessibility service actually sees.
     */
    private fun scrollFor(
        packageName: String,
        durationMillis: Long,
        intervalMillis: Long = 400L,
        startAt: Long = 0L,
    ): ScrollSnapshot {
        var snapshot = analyzer.onScrollEvent(packageName, startAt)
        var elapsed = 0L
        while (elapsed < durationMillis) {
            elapsed += intervalMillis
            snapshot = analyzer.onScrollEvent(packageName, startAt + elapsed)
        }
        return snapshot
    }

    @Test
    fun `gestures close together belong to the same burst`() {
        analyzer.onScrollEvent("app", 1_000L)
        val snapshot = analyzer.onScrollEvent("app", 1_400L)

        assertEquals(400L, snapshot.continuousScrollMillis)
        assertEquals(2, snapshot.gestureCount)
    }

    @Test
    fun `a longer pause starts a new burst`() {
        analyzer.onScrollEvent("app", 1_000L)
        val snapshot = analyzer.onScrollEvent("app", 1_000L + ScrollAnalyzer.BURST_GAP_MILLIS + 500L)

        assertEquals(0L, snapshot.continuousScrollMillis)
        assertEquals(1, snapshot.gestureCount)
    }

    @Test
    fun `a continuous scroll stream grows the burst`() {
        val snapshot = scrollFor("app", durationMillis = 4 * 60_000L)

        assertEquals(4 * 60_000L, snapshot.continuousScrollMillis)
        assertTrue("the burst should contain many gestures", snapshot.gestureCount > 100)
    }

    @Test
    fun `warns before the limit is reached`() {
        val snapshot = scrollFor("app", durationMillis = 4 * 60_000L)

        val evaluation = analyzer.evaluate(snapshot, config, dailyUsageMillis = 0L)

        assertTrue("a warning is expected at 80% of the limit", evaluation.warn)
        assertFalse(evaluation.intervene)
        assertEquals(4 * 60_000L, evaluation.scrollMillis)
        assertEquals(5 * 60_000L, evaluation.limitMillis)
    }

    @Test
    fun `intervenes when the continuous limit is reached`() {
        val snapshot = scrollFor("app", durationMillis = 6 * 60_000L)

        val evaluation = analyzer.evaluate(snapshot, config, dailyUsageMillis = 0L)

        assertTrue(evaluation.intervene)
        assertFalse(evaluation.warn)
        assertEquals(5 * 60_000L, evaluation.limitMillis)
    }

    @Test
    fun `intervenes when the daily limit is reached`() {
        val snapshot = analyzer.onScrollEvent("app", 0L)

        val evaluation = analyzer.evaluate(
            snapshot,
            config,
            dailyUsageMillis = 120 * 60_000L,
        )

        assertTrue(evaluation.intervene)
    }

    @Test
    fun `the cooldown suppresses further interventions`() {
        val snapshot = scrollFor("app", durationMillis = 6 * 60_000L)
        analyzer.startCooldown("app", minutes = 15, now = 0L)

        val evaluation = analyzer.evaluate(snapshot, config, dailyUsageMillis = 0L, now = 60_000L)

        assertTrue(evaluation.inCooldown)
        assertFalse(evaluation.intervene)
        assertFalse(evaluation.warn)
    }

    @Test
    fun `the cooldown expires`() {
        analyzer.startCooldown("app", minutes = 15, now = 0L)
        assertTrue(analyzer.isInCooldown("app", now = 14 * 60_000L))
        assertFalse(analyzer.isInCooldown("app", now = 16 * 60_000L))
    }

    @Test
    fun `scrolling in two applications is tracked separately`() {
        scrollFor("app.one", durationMillis = 10_000L)
        scrollFor("app.two", durationMillis = 20_000L)

        assertEquals(10_000L, analyzer.continuousScrollMillis("app.one", now = 10_000L))
        assertEquals(20_000L, analyzer.continuousScrollMillis("app.two", now = 20_000L))
    }

    @Test
    fun `reset clears the state`() {
        scrollFor("app", durationMillis = 5_000L)
        analyzer.reset()

        assertEquals(0L, analyzer.continuousScrollMillis("app", now = 60_000L))
    }
}

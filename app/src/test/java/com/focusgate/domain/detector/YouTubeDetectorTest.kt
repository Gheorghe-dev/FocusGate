package com.focusgate.domain.detector

import com.focusgate.core.model.ContentSection
import com.focusgate.domain.detector.apps.YouTubeDetector
import com.focusgate.domain.detector.testing.FakeAccessibilityNode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests for the YouTube detector - Shorts must be blocked, everything else must survive. */
class YouTubeDetectorTest {

    private val detector = YouTubeDetector()

    private fun snapshot(root: FakeAccessibilityNode) = ScreenSnapshot(
        packageName = "com.google.android.youtube",
        root = root,
        eventType = ScreenSnapshot.EVENT_WINDOW_STATE_CHANGED,
    )

    @Test
    fun `detects the shorts navigation entry`() {
        val root = FakeAccessibilityNode.Builder()
            .child(contentDescription = "Home", isClickable = true, isSelected = true)
            .child(contentDescription = "Shorts", isClickable = true)
            .child(contentDescription = "Subscriptions", isClickable = true)
            .build()

        val detection = detector.detect(snapshot(root))

        assertTrue(detection.availableTabs.contains(ContentSection.SHORTS))
        assertTrue(detection.availableTabs.contains(ContentSection.SUBSCRIPTIONS))
        assertEquals(ContentSection.HOME_FEED, detection.selectedSection)
    }

    @Test
    fun `detects the shorts player`() {
        val root = FakeAccessibilityNode.Builder()
            .child(viewIdResourceName = "com.google.android.youtube:id/reel_player_view")
            .child(contentDescription = "Shorts", isClickable = true, isSelected = true)
            .build()

        val detection = detector.detect(snapshot(root))

        assertTrue(detection.has(ContentSection.SHORTS))
        assertTrue(detection.hasFlag(DetectionFlag.IN_SHORTS_PLAYER))
    }

    @Test
    fun `detects a shorts shelf inside the regular feed`() {
        val root = FakeAccessibilityNode.Builder()
            .child(viewIdResourceName = "com.google.android.youtube:id/browse_feed")
            .child(viewIdResourceName = "com.google.android.youtube:id/shelf_title_text")
            .child(contentDescription = "Home", isClickable = true, isSelected = true)
            .build()

        val detection = detector.detect(snapshot(root))

        assertTrue(detection.has(ContentSection.SHORTS_SHELF))
        assertTrue(detection.hasFlag(DetectionFlag.IN_SHORTS_SHELF))
        assertFalse(
            "a shelf is not the full screen player",
            detection.hasFlag(DetectionFlag.IN_SHORTS_PLAYER),
        )
    }

    @Test
    fun `keeps the regular feed available`() {
        val root = FakeAccessibilityNode.Builder()
            .child(viewIdResourceName = "com.google.android.youtube:id/browse_feed")
            .child(contentDescription = "Home", isClickable = true, isSelected = true)
            .child(contentDescription = "Shorts", isClickable = true)
            .build()

        val detection = detector.detect(snapshot(root))

        assertTrue(detection.has(ContentSection.HOME_FEED))
        assertFalse(detection.hasFlag(DetectionFlag.IN_SHORTS_PLAYER))
    }

    @Test
    fun `finds the home entry as a redirect target`() {
        val root = FakeAccessibilityNode.Builder()
            .child(contentDescription = "Home", isClickable = true, isSelected = true)
            .child(contentDescription = "Shorts", isClickable = true)
            .build()

        val detection = detector.detect(snapshot(root))

        val target = detection.navNodes[ContentSection.HOME_FEED]
        assertTrue("the Home entry should be found", target != null)
    }
}

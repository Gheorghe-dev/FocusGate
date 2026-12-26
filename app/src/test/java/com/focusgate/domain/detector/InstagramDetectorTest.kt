package com.focusgate.domain.detector

import com.focusgate.core.model.ContentSection
import com.focusgate.domain.detector.apps.InstagramDetector
import com.focusgate.domain.detector.testing.FakeAccessibilityNode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tests for the Instagram detector.
 *
 * The screens are simulated with synthetic accessibility nodes, which is exactly why the
 * detector works on the [AccessibilityNode] abstraction instead of the Android framework.
 */
class InstagramDetectorTest {

    private val detector = InstagramDetector()

    private fun snapshot(root: FakeAccessibilityNode) = ScreenSnapshot(
        packageName = "com.instagram.android",
        root = root,
        eventType = ScreenSnapshot.EVENT_WINDOW_STATE_CHANGED,
    )

    @Test
    fun `detects the reels navigation entry`() {
        val root = FakeAccessibilityNode.Builder()
            .child(
                viewIdResourceName = "com.instagram.android:id/tab_bar",
                contentDescription = "Home",
                isClickable = true,
                isSelected = true,
            )
            .child(
                viewIdResourceName = "com.instagram.android:id/tab_bar",
                contentDescription = "Reels",
                isClickable = true,
            )
            .child(
                viewIdResourceName = "com.instagram.android:id/tab_bar",
                contentDescription = "Search",
                isClickable = true,
            )
            .build()

        val detection = detector.detect(snapshot(root))

        assertTrue(detection.availableTabs.contains(ContentSection.REELS))
        assertTrue(detection.availableTabs.contains(ContentSection.SEARCH))
        assertEquals(ContentSection.HOME_FEED, detection.selectedSection)
    }

    @Test
    fun `detects the reels player surface`() {
        val root = FakeAccessibilityNode.Builder()
            .child(viewIdResourceName = "com.instagram.android:id/reels_player_view")
            .child(contentDescription = "Reels", isClickable = true)
            .build()

        val detection = detector.detect(snapshot(root))

        assertTrue(detection.has(ContentSection.REELS))
        assertTrue(detection.hasFlag(DetectionFlag.IN_REELS_PLAYER))
    }

    @Test
    fun `detects the main feed`() {
        val root = FakeAccessibilityNode.Builder()
            .child(viewIdResourceName = "com.instagram.android:id/feed_container")
            .child(contentDescription = "Home", isClickable = true, isSelected = true)
            .child(contentDescription = "Reels", isClickable = true)
            .build()

        val detection = detector.detect(snapshot(root))

        assertTrue(detection.has(ContentSection.HOME_FEED))
        assertTrue(detection.hasFlag(DetectionFlag.IN_MAIN_FEED))
        assertFalse(detection.hasFlag(DetectionFlag.IN_REELS_PLAYER))
    }

    @Test
    fun `detects the comment sheet`() {
        val root = FakeAccessibilityNode.Builder()
            .child(viewIdResourceName = "com.instagram.android:id/comments_layout")
            .child(text = "View all comments")
            .build()

        val detection = detector.detect(snapshot(root))

        assertTrue(detection.has(ContentSection.POST_COMMENTS))
        assertTrue(detection.hasFlag(DetectionFlag.IN_POST_COMMENTS))
    }

    @Test
    fun `detects direct messages`() {
        val root = FakeAccessibilityNode.Builder()
            .child(viewIdResourceName = "com.instagram.android:id/thread_list")
            .child(contentDescription = "Direct", isClickable = true)
            .build()

        val detection = detector.detect(snapshot(root))

        assertTrue(detection.hasFlag(DetectionFlag.IN_DIRECT_MESSAGES))
    }

    @Test
    fun `finds the direct entry as a redirect target`() {
        val root = FakeAccessibilityNode.Builder()
            .child(
                viewIdResourceName = "com.instagram.android:id/action_bar_threads_button",
                contentDescription = "Direct",
                isClickable = true,
            )
            .build()

        val detection = detector.detect(snapshot(root))

        val target = detection.navNodes[ContentSection.MESSAGES]
        assertTrue("the Direct entry should be found", target != null)
        assertTrue(target!!.performClick())
        assertTrue((target as FakeAccessibilityNode).clicked)
    }

    @Test
    fun `ignores invisible nodes`() {
        val root = FakeAccessibilityNode.Builder()
            .child(
                contentDescription = "Reels",
                isVisibleToUser = false,
                isClickable = true,
            )
            .build()

        val detection = detector.detect(snapshot(root))

        assertFalse(detection.availableTabs.contains(ContentSection.REELS))
    }

    @Test
    fun `does not treat plain feed text as a navigation entry`() {
        val root = FakeAccessibilityNode.Builder()
            .child(text = "Home decor ideas for small apartments")
            .build()

        val detection = detector.detect(snapshot(root))

        assertFalse(detection.availableTabs.contains(ContentSection.HOME_FEED))
    }
}

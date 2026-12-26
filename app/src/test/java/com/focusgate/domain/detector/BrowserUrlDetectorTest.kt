package com.focusgate.domain.detector

import com.focusgate.domain.detector.testing.FakeAccessibilityNode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests for the browser address bar reader. */
class BrowserUrlDetectorTest {

    @Test
    fun `reads the url from the address bar`() {
        val root = FakeAccessibilityNode.Builder()
            .child(
                viewIdResourceName = "com.android.chrome:id/url_bar",
                contentDescription = "https://example.com/page",
            )
            .build()

        assertEquals("https://example.com/page", BrowserUrlDetector.extractUrl(root))
    }

    @Test
    fun `reads the url when the description contains a title`() {
        val root = FakeAccessibilityNode.Builder()
            .child(
                viewIdResourceName = "com.android.chrome:id/url_bar",
                contentDescription = "https://example.com, Example page",
            )
            .build()

        assertEquals("https://example.com", BrowserUrlDetector.extractUrl(root))
    }

    @Test
    fun `returns null when there is no url`() {
        val root = FakeAccessibilityNode.Builder()
            .child(viewIdResourceName = "com.android.chrome:id/url_bar", contentDescription = "Search or type web address")
            .build()

        assertNull(BrowserUrlDetector.extractUrl(root))
    }

    @Test
    fun `reads the bare host from a collapsed address bar`() {
        // Chrome hides the scheme while the omnibox is collapsed and shows the host only.
        val root = FakeAccessibilityNode.Builder()
            .child(
                viewIdResourceName = "com.android.chrome:id/url_bar",
                contentDescription = "",
                text = "example.com",
            )
            .build()

        assertEquals("example.com", BrowserUrlDetector.extractUrl(root))
    }

    @Test
    fun `reads the host from an address bar that shows a path`() {
        // A page below the root shows the path as well - only the host is relevant.
        val root = FakeAccessibilityNode.Builder()
            .child(
                viewIdResourceName = "com.android.chrome:id/url_bar",
                contentDescription = "",
                text = "example.com/settings?tab=1",
            )
            .build()

        assertEquals("example.com", BrowserUrlDetector.extractUrl(root))
    }

    @Test
    fun `reads the host from an address bar that shows a fragment`() {
        val root = FakeAccessibilityNode.Builder()
            .child(
                viewIdResourceName = "com.android.chrome:id/url_bar",
                contentDescription = "",
                text = "example.com/page#section",
            )
            .build()

        assertEquals("example.com", BrowserUrlDetector.extractUrl(root))
    }

    @Test
    fun `ignores a bare word in the address bar`() {
        val root = FakeAccessibilityNode.Builder()
            .child(
                viewIdResourceName = "com.android.chrome:id/url_bar",
                contentDescription = "",
                text = "Search",
            )
            .build()

        assertNull(BrowserUrlDetector.extractUrl(root))
    }

    @Test
    fun `ignores a bare host outside the address bar`() {
        // A host is only accepted from the address bar node - otherwise ordinary page
        // content would be mistaken for a URL.
        val root = FakeAccessibilityNode.Builder()
            .child(
                viewIdResourceName = "com.android.chrome:id/page_body",
                contentDescription = "",
                text = "example.com",
            )
            .build()

        assertNull(BrowserUrlDetector.extractUrl(root))
    }

    @Test
    fun `knows the common browsers`() {
        assertTrue(BrowserUrlDetector.isKnownBrowser("com.android.chrome"))
        assertTrue(BrowserUrlDetector.isKnownBrowser("com.chrome.beta"))
        assertTrue(BrowserUrlDetector.isKnownBrowser("org.mozilla.firefox"))
        assertTrue(BrowserUrlDetector.isKnownBrowser("org.mozilla.fenix"))
        assertTrue(BrowserUrlDetector.isKnownBrowser("com.vivaldi.browser"))
        assertTrue(!BrowserUrlDetector.isKnownBrowser("com.instagram.android"))
    }

    @Test
    fun `reads url from Firefox toolbar and strips port from bare host`() {
        val firefoxRoot = FakeAccessibilityNode.Builder()
            .child(
                viewIdResourceName = "org.mozilla.firefox:id/mozac_browser_toolbar_url_view",
                contentDescription = "",
                text = "example.com:8443/path",
            )
            .build()

        assertEquals("example.com", BrowserUrlDetector.extractUrl(firefoxRoot))
    }

    @Test
    fun `skips empty location_bar container and reads child url_bar in nested Chrome hierarchy`() {
        val statusIcon = FakeAccessibilityNode(
            viewIdResourceName = "com.android.chrome:id/location_bar_status_icon",
            contentDescription = "Connection is secure",
        )
        val status = FakeAccessibilityNode(
            viewIdResourceName = "com.android.chrome:id/location_bar_status",
            childNodes = listOf(statusIcon),
        )
        val urlBar = FakeAccessibilityNode(
            viewIdResourceName = "com.android.chrome:id/url_bar",
            contentDescription = "",
            text = "example.com",
        )
        val locationBar = FakeAccessibilityNode(
            viewIdResourceName = "com.android.chrome:id/location_bar",
            contentDescription = "",
            text = "",
            childNodes = listOf(status, urlBar),
        )
        val toolbar = FakeAccessibilityNode(
            viewIdResourceName = "com.android.chrome:id/toolbar",
            childNodes = listOf(locationBar),
        )
        val toolbarContainer = FakeAccessibilityNode(
            viewIdResourceName = "com.android.chrome:id/toolbar_container",
            childNodes = listOf(toolbar),
        )
        val root = FakeAccessibilityNode(childNodes = listOf(toolbarContainer))

        assertEquals("example.com", BrowserUrlDetector.extractUrl(root))
    }
}

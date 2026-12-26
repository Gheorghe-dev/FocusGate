package com.focusgate.domain.detector

import java.util.Locale

/**
 * Reads the current address out of a browser's accessibility tree.
 *
 * Android does not allow an application to block a domain system-wide, so the only thing
 * FocusGate can do is observe the URL bar of browsers that expose it and then show an
 * overlay. Browsers that keep the URL out of the accessibility tree simply cannot be
 * covered - this is documented in the "Blocked websites" settings screen.
 */
object BrowserUrlDetector {

    /** Package names of the browsers that are known to expose their address bar. */
    val KNOWN_BROWSERS: Set<String> = setOf(
        "com.android.chrome",
        "com.chrome.beta",
        "com.chrome.dev",
        "com.chrome.canary",
        "com.google.android.googlequicksearchbox",
        "org.mozilla.firefox",
        "org.mozilla.firefox_beta",
        "org.mozilla.fenix",
        "org.mozilla.focus",
        "com.mozilla.firefox",
        "com.brave.browser",
        "com.brave.browser_beta",
        "com.brave.browser_nightly",
        "com.microsoft.emmx",
        "com.opera.browser",
        "com.opera.mini.native",
        "com.opera.gx",
        "com.sec.android.app.sbrowser",
        "com.sec.android.app.sbrowser.beta",
        "com.duckduckgo.mobile.android",
        "com.vivaldi.browser",
        "com.kiwibrowser.browser",
        "com.yandex.browser",
        "mark.via.gp",
        "org.torproject.torbrowser",
        "com.UCMobile.intl",
    )

    /** Resource id fragments that identify an address bar. */
    private val URL_BAR_IDS = listOf(
        "url_bar",
        "urlbar",
        "url_edit",
        "address_bar",
        "addressbar",
        "omnibox",
        "toolbar_url",
        "mozac_browser_toolbar_url_view",
        "location_bar",
        "url_field",
        "search_box_text",
        "search_hint",
        "url_text",
    )

    fun isKnownBrowser(packageName: String): Boolean = KNOWN_BROWSERS.contains(packageName)

    /**
     * Extracts the visible URL from the node tree.
     *
     * @return the URL or null when the address bar could not be read.
     */
    fun extractUrl(root: AccessibilityNode?): String? {
        val nodes = root?.findAll { it.isVisibleToUser } ?: return null

        // 1. The most reliable source: address bar nodes. Iterate through all matches so
        //    empty container views (such as Chrome's `location_bar` ViewGroup) do not mask
        //    the child `url_bar` node that actually holds the URL or bare host.
        nodes.forEach { node ->
            val id = node.viewIdResourceName?.lowercase() ?: return@forEach
            if (URL_BAR_IDS.none { id.contains(it) }) return@forEach
            val candidates = listOfNotNull(node.contentDescription, node.text)
            // A collapsed address bar shows the bare host ("example.com"), an expanded
            // one shows the full URL ("https://example.com"). Both have to be read.
            val fromBar = firstUrl(candidates) ?: firstBareHost(candidates)
            if (fromBar != null) return fromBar
        }

        // 2. Fallback: any node whose content description looks like a URL. Browsers
        //    usually describe the address bar as "https://example.com, page title".
        nodes.forEach { node ->
            val candidate = firstUrl(listOfNotNull(node.contentDescription))
            if (candidate != null) return candidate
        }

        return null
    }

    /**
     * Returns the first value that looks like a bare host name.
     *
     * Only used for the address bar node itself, which is a strong enough signal to
     * accept a host without a scheme. A host has no whitespace, at least one dot and a
     * final label of two or more letters - which is what separates "example.com" from
     * an ordinary word.
     *
     * Only the host part of the value is used: an address bar that shows
     * "example.com/settings" still points at the host "example.com".
     */
    private fun firstBareHost(candidates: List<String>): String? {
        candidates.forEach { raw ->
            val value = raw.trim()
            if (value.isEmpty()) return@forEach
            if (value.any { it.isWhitespace() }) return@forEach
            val lower = value.lowercase(Locale.ROOT)
            if (lower.startsWith("http://") || lower.startsWith("https://")) return@forEach

            val host = value.substringBefore('/').substringBefore('?').substringBefore('#').substringBefore(':')
            if (!host.contains('.')) return@forEach
            val topLevelDomain = host.substringAfterLast('.').lowercase(Locale.ROOT)
            if (topLevelDomain.length < 2) return@forEach
            if (!topLevelDomain.all { it.isLetter() }) return@forEach
            return host
        }
        return null
    }

    /** Returns the first value that looks like an http(s) URL. */
    private fun firstUrl(candidates: List<String>): String? {
        candidates.forEach { raw ->
            val value = raw.trim()
            if (value.isEmpty()) return@forEach
            val lower = value.lowercase(Locale.ROOT)
            if (!lower.startsWith("http://") && !lower.startsWith("https://")) return@forEach
            // Browsers describe the address bar as "<url>, <page title>" - cut at the
            // first separator that cannot be part of a URL.
            val separator = value.indexOfFirst { it == ' ' || it == ',' }
            val url = if (separator > 0) value.substring(0, separator) else value
            if (url.contains('.')) return url
        }
        return null
    }
}

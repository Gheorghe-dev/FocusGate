package com.focusgate.domain.website

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Unit tests for domain normalization, offline adult filtering, and website blocking precedence. */
class WebsiteBlockingEngineTest {

    private val engine = WebsiteBlockingEngine()

    @Test
    fun `normalizes URLs with scheme, www, port, path, query, and fragment`() {
        assertEquals("example.com", WebsiteUrlNormalizer.normalizeDomain("https://www.Example.com:8443/path?a=1#top"))
        assertEquals("sub.example.com", WebsiteUrlNormalizer.normalizeDomain("http://sub.example.com/"))
        assertEquals("example.com", WebsiteUrlNormalizer.normalizeDomain("example.com."))
    }

    @Test
    fun `rejects invalid domains`() {
        assertEquals("", WebsiteUrlNormalizer.normalizeDomain(""))
        assertEquals("", WebsiteUrlNormalizer.normalizeDomain("localhost"))
        assertEquals("", WebsiteUrlNormalizer.normalizeDomain("not a domain"))
        assertEquals("", WebsiteUrlNormalizer.normalizeDomain("foo..bar.com"))
        assertEquals("", WebsiteUrlNormalizer.normalizeDomain(".example.com"))
        assertEquals("", WebsiteUrlNormalizer.normalizeDomain("example.1"))
        assertNull(WebsiteUrlNormalizer.extractHost("localhost"))
    }

    @Test
    fun `parses batch domains separated by commas, semicolons, and newlines`() {
        val parsed = WebsiteUrlNormalizer.parseBatch(
            "https://www.Reddit.com/r/all, tiktok.com; invalid\nx.com, reddit.com",
        )
        assertEquals(listOf("reddit.com", "tiktok.com", "x.com"), parsed)
    }

    @Test
    fun `blocks custom website and its subdomains`() {
        val decision = engine.evaluate(
            url = "https://old.reddit.com/r/kotlin",
            customBlockedDomains = setOf("reddit.com"),
            safeDomains = emptySet(),
            blockAdultWebsites = false,
        )
        assertEquals(WebsiteBlockDecision.Blocked(WebsiteBlockCategory.CUSTOM), decision)
    }

    @Test
    fun `does not block adult website when adult filter is disabled`() {
        val decision = engine.evaluate(
            url = "https://www.pornhub.com",
            customBlockedDomains = emptySet(),
            safeDomains = emptySet(),
            blockAdultWebsites = false,
        )
        assertEquals(WebsiteBlockDecision.Allowed, decision)
    }

    @Test
    fun `blocks known adult domains, subdomains, adult TLDs, and explicit path tokens when enabled`() {
        assertTrue(AdultWebsiteCatalog.domainCount >= 100)

        val catalogHit = engine.evaluate(
            url = "https://m.pornhub.com/video",
            customBlockedDomains = emptySet(),
            safeDomains = emptySet(),
            blockAdultWebsites = true,
        )
        assertEquals(WebsiteBlockDecision.Blocked(WebsiteBlockCategory.ADULT), catalogHit)

        val tldHit = engine.evaluate(
            url = "https://example.xxx",
            customBlockedDomains = emptySet(),
            safeDomains = emptySet(),
            blockAdultWebsites = true,
        )
        assertEquals(WebsiteBlockDecision.Blocked(WebsiteBlockCategory.ADULT), tldHit)

        val adultTldHit = engine.evaluate(
            url = "https://site.porn/watch",
            customBlockedDomains = emptySet(),
            safeDomains = emptySet(),
            blockAdultWebsites = true,
        )
        assertEquals(WebsiteBlockDecision.Blocked(WebsiteBlockCategory.ADULT), adultTldHit)

        val pathHit = engine.evaluate(
            url = "https://search.example.org/search?q=hentai",
            customBlockedDomains = emptySet(),
            safeDomains = emptySet(),
            blockAdultWebsites = true,
        )
        assertEquals(WebsiteBlockDecision.Blocked(WebsiteBlockCategory.ADULT), pathHit)
    }

    @Test
    fun `safe websites override both custom blocks and adult filter`() {
        val safeOverCustom = engine.evaluate(
            url = "https://docs.reddit.com",
            customBlockedDomains = setOf("reddit.com"),
            safeDomains = setOf("docs.reddit.com"),
            blockAdultWebsites = false,
        )
        assertEquals(WebsiteBlockDecision.Allowed, safeOverCustom)

        val safeOverAdult = engine.evaluate(
            url = "https://www.playboy.com/article",
            customBlockedDomains = emptySet(),
            safeDomains = setOf("playboy.com"),
            blockAdultWebsites = true,
        )
        assertEquals(WebsiteBlockDecision.Allowed, safeOverAdult)
    }

    @Test
    fun `adult filter does not false-positive on safe Scunthorpe-problem domains`() {
        val safeUrls = listOf(
            "https://www.essex.ac.uk/courses",
            "https://www.sussex.ac.uk",
            "https://www.middlesex.edu",
            "https://www.classic.com/cars",
            "https://www.therapist.com",
            "https://www.analyst.com",
            "https://en.wikipedia.org/wiki/History_of_Sussex",
            "https://github.com/focusgate",
            "https://www.google.com/search?q=kotlin",
            "https://stackoverflow.com/questions",
            "https://www.bbc.co.uk/news",
        )
        safeUrls.forEach { url ->
            val decision = engine.evaluate(
                url = url,
                customBlockedDomains = emptySet(),
                safeDomains = emptySet(),
                blockAdultWebsites = true,
            )
            assertEquals("Expected $url to be allowed", WebsiteBlockDecision.Allowed, decision)
        }
    }

    @Test
    fun `handles @ in path and query without losing or spoofing host`() {
        assertEquals("tiktok.com", WebsiteUrlNormalizer.normalizeDomain("https://www.tiktok.com/@creator"))
        assertEquals("youtube.com", WebsiteUrlNormalizer.extractHost("https://www.youtube.com/@mkbhd/shorts"))
        assertEquals("google.com", WebsiteUrlNormalizer.extractHost("https://google.com/search?q=user@example.com"))
        assertEquals("example.com", WebsiteUrlNormalizer.normalizeDomain("https://user:pass@example.com:8443/path"))

        val blockedHandle = engine.evaluate(
            url = "https://www.tiktok.com/@creator",
            customBlockedDomains = setOf("tiktok.com"),
            safeDomains = emptySet(),
            blockAdultWebsites = false,
        )
        assertEquals(WebsiteBlockDecision.Blocked(WebsiteBlockCategory.CUSTOM), blockedHandle)

        val safeQueryAt = engine.evaluate(
            url = "https://google.com/search?q=user@example.com",
            customBlockedDomains = setOf("example.com"),
            safeDomains = emptySet(),
            blockAdultWebsites = false,
        )
        assertEquals(WebsiteBlockDecision.Allowed, safeQueryAt)
    }
}

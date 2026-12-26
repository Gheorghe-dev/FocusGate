package com.focusgate.data.repository

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests for the blocked / safe website rules. */
class WebsiteRepositoryTest {

    private val repository = WebsiteRepository(FakeWebsiteDao())

    @Test
    fun `normalises a domain`() {
        assertEquals("example.com", WebsiteRepository.normalize("https://www.Example.com/path"))
        assertEquals("example.com", WebsiteRepository.normalize("  example.com  "))
    }

    @Test
    fun `extracts the host of a url`() {
        assertEquals("example.com", WebsiteRepository.hostOf("https://www.example.com/page?x=1"))
        assertEquals("news.example.com", WebsiteRepository.hostOf("http://news.example.com"))
        assertEquals("example.com", WebsiteRepository.hostOf("example.com"))
    }

    @Test
    fun `returns null when there is no host`() {
        assertNull(WebsiteRepository.hostOf("not a url"))
        assertNull(WebsiteRepository.hostOf("localhost"))
    }

    @Test
    fun `nothing is blocked without a list`() = runTest {
        assertFalse(repository.isBlocked("https://example.com"))
    }

    @Test
    fun `a blocked domain is blocked`() = runTest {
        repository.addBlocked("example.com")

        assertTrue(repository.isBlocked("https://example.com/page"))
        assertTrue(repository.isBlocked("https://news.example.com"))
        assertFalse(repository.isBlocked("https://notexample.com"))
    }

    @Test
    fun `a safe domain wins over a blocked parent domain`() = runTest {
        repository.addBlocked("example.com")
        repository.addSafe("news.example.com")

        assertFalse(repository.isBlocked("https://news.example.com"))
        assertTrue(repository.isBlocked("https://other.example.com"))
    }

    @Test
    fun `removing a domain unblocks it`() = runTest {
        repository.addBlocked("example.com")
        repository.removeBlocked("example.com")

        assertFalse(repository.isBlocked("https://example.com"))
    }

    @Test
    fun `normalizes ports and queries and supports batch additions`() = runTest {
        assertEquals("example.com", WebsiteRepository.normalize("https://www.example.com:8080/page?a=1"))
        assertEquals("", WebsiteRepository.normalize("localhost"))

        val added = repository.addBlockedBatch("reddit.com, https://www.x.com/home; invalid")
        assertEquals(listOf("reddit.com", "x.com"), added)
        assertTrue(repository.isBlocked("https://reddit.com"))
        assertTrue(repository.isBlocked("https://x.com"))
    }
}

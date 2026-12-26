package com.focusgate.domain.website

import java.util.Locale

/**
 * Pure-Kotlin domain and URL normalization helpers for website blocking.
 *
 * Kept free of `android.*` dependencies so the rules are fast and unit testable
 * without a device or Robolectric.
 */
object WebsiteUrlNormalizer {

    private val VALID_HOST_REGEX = Regex("^[a-z0-9.-]+$")
    private val BATCH_DELIMITERS = Regex("[,;\\n\\r]+")

    /**
     * Normalizes user-entered domains or URLs into a bare lowercase host (e.g.
     * `"https://www.Example.com:8080/path?q=1"` -> `"example.com"`).
     *
     * Returns `""` when the input is not a valid domain.
     */
    fun normalizeDomain(input: String): String {
        val trimmed = input.trim().lowercase(Locale.ROOT)
        if (trimmed.isEmpty() || trimmed.any { it.isWhitespace() }) return ""

        val withoutScheme = trimmed
            .removePrefix("https://")
            .removePrefix("http://")
        val authority = withoutScheme
            .substringBefore('/')
            .substringBefore('?')
            .substringBefore('#')
        val hostAndPort = authority.substringAfterLast('@')
        val host = hostAndPort
            .substringBefore(':')
            .removePrefix("www.")
            .trimEnd('.')

        if (!isValidHost(host)) return ""
        return host
    }

    /**
     * Extracts the normalized host from a URL or bare host string, returning `null`
     * when the input does not contain a valid host.
     */
    fun extractHost(url: String): String? = normalizeDomain(url).takeIf { it.isNotEmpty() }

    /**
     * Returns true when [host] equals [domain] or is a subdomain of [domain].
     */
    fun matchesDomain(host: String, domain: String): Boolean {
        if (host.isEmpty() || domain.isEmpty()) return false
        return host == domain || host.endsWith(".$domain")
    }

    /**
     * Parses a comma-, semicolon-, or newline-separated list of domains/URLs into
     * distinct normalized domains, ignoring invalid entries.
     */
    fun parseBatch(raw: String): List<String> = raw
        .split(BATCH_DELIMITERS)
        .map(::normalizeDomain)
        .filter { it.isNotEmpty() }
        .distinct()

    private fun isValidHost(host: String): Boolean {
        if (host.isEmpty()) return false
        if (host.startsWith('.') || host.endsWith('.')) return false
        if (host.contains("..")) return false
        if (!host.contains('.')) return false
        if (!VALID_HOST_REGEX.matches(host)) return false

        val labels = host.split('.')
        if (labels.any { it.isEmpty() || it.startsWith('-') || it.endsWith('-') }) return false

        val tld = labels.last()
        if (tld.length < 2 || !tld.all { it.isLetter() }) return false
        return true
    }
}

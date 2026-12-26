package com.focusgate.domain.website

import javax.inject.Inject
import javax.inject.Singleton

/** Why a website was blocked. */
enum class WebsiteBlockCategory {
    CUSTOM,
    ADULT,
}

/** Result of evaluating a browser URL against website rules and the adult filter. */
sealed interface WebsiteBlockDecision {
    data object Allowed : WebsiteBlockDecision
    data class Blocked(val category: WebsiteBlockCategory) : WebsiteBlockDecision
}

/**
 * Pure-Kotlin decision engine for browser website blocking.
 *
 * Precedence:
 *  1. Safe websites (explicit allowlist) always win.
 *  2. Custom blocked websites added by the user.
 *  3. Offline adult/porn website catalog when [blockAdultWebsites] is enabled.
 */
@Singleton
class WebsiteBlockingEngine @Inject constructor() {

    fun evaluate(
        url: String,
        customBlockedDomains: Set<String>,
        safeDomains: Set<String>,
        blockAdultWebsites: Boolean,
    ): WebsiteBlockDecision {
        val host = WebsiteUrlNormalizer.extractHost(url) ?: return WebsiteBlockDecision.Allowed
        if (safeDomains.any { WebsiteUrlNormalizer.matchesDomain(host, it) }) {
            return WebsiteBlockDecision.Allowed
        }
        if (customBlockedDomains.any { WebsiteUrlNormalizer.matchesDomain(host, it) }) {
            return WebsiteBlockDecision.Blocked(WebsiteBlockCategory.CUSTOM)
        }
        if (blockAdultWebsites && AdultWebsiteCatalog.isAdult(url, host)) {
            return WebsiteBlockDecision.Blocked(WebsiteBlockCategory.ADULT)
        }
        return WebsiteBlockDecision.Allowed
    }
}

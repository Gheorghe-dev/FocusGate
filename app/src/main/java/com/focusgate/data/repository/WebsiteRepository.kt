package com.focusgate.data.repository

import com.focusgate.data.local.db.dao.WebsiteDao
import com.focusgate.data.local.db.entity.BlockedWebsiteEntity
import com.focusgate.data.local.db.entity.SafeWebsiteEntity
import com.focusgate.domain.website.WebsiteBlockDecision
import com.focusgate.domain.website.WebsiteBlockingEngine
import com.focusgate.domain.website.WebsiteUrlNormalizer
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Blocked and safe websites.
 *
 * Android does not allow an application to block a domain system-wide. FocusGate can
 * only observe the address bar of browsers that expose it through the accessibility
 * tree and then show an overlay. This repository therefore stores the user's intent;
 * the browser observer applies it.
 */
@Singleton
class WebsiteRepository @Inject constructor(
    private val websiteDao: WebsiteDao,
) {

    private val engine = WebsiteBlockingEngine()

    val blocked: Flow<List<BlockedWebsiteEntity>> = websiteDao.observeBlocked()
    val safe: Flow<List<SafeWebsiteEntity>> = websiteDao.observeSafe()

    suspend fun addBlocked(domain: String) {
        val normalized = normalize(domain)
        if (normalized.isEmpty()) return
        websiteDao.insertBlocked(BlockedWebsiteEntity(domain = normalized, addedAt = System.currentTimeMillis()))
    }

    /**
     * Parses a comma-, semicolon-, or newline-separated list of domains/URLs and adds
     * each valid entry. Returns the normalized domains that were parsed.
     */
    suspend fun addBlockedBatch(rawInput: String): List<String> {
        val domains = WebsiteUrlNormalizer.parseBatch(rawInput)
        if (domains.isEmpty()) return emptyList()
        val now = System.currentTimeMillis()
        domains.forEach { domain ->
            websiteDao.insertBlocked(BlockedWebsiteEntity(domain = domain, addedAt = now))
        }
        return domains
    }

    suspend fun removeBlocked(domain: String) = websiteDao.deleteBlocked(normalize(domain))

    suspend fun addSafe(domain: String) {
        val normalized = normalize(domain)
        if (normalized.isEmpty()) return
        websiteDao.insertSafe(SafeWebsiteEntity(domain = normalized, addedAt = System.currentTimeMillis()))
    }

    suspend fun removeSafe(domain: String) = websiteDao.deleteSafe(normalize(domain))

    suspend fun blockedDomains(): Set<String> = websiteDao.blockedDomains().map(::normalize).toSet()

    suspend fun safeDomains(): Set<String> = websiteDao.safeDomains().map(::normalize).toSet()

    /**
     * Decides whether a URL should be blocked.
     *
     * A domain matches when it equals the stored domain or is a sub-domain of it.
     * Safe websites always win.
     */
    suspend fun isBlocked(url: String, blockAdultWebsites: Boolean = false): Boolean =
        evaluate(url, blockAdultWebsites) is WebsiteBlockDecision.Blocked

    suspend fun evaluate(url: String, blockAdultWebsites: Boolean = false): WebsiteBlockDecision {
        val blockedSet = blockedDomains()
        val safeSet = safeDomains()
        return engine.evaluate(
            url = url,
            customBlockedDomains = blockedSet,
            safeDomains = safeSet,
            blockAdultWebsites = blockAdultWebsites,
        )
    }

    companion object {
        fun normalize(domain: String): String = WebsiteUrlNormalizer.normalizeDomain(domain)

        /** Extracts the host of a URL, tolerating inputs that are already bare hosts. */
        fun hostOf(url: String): String? = WebsiteUrlNormalizer.extractHost(url)
    }
}

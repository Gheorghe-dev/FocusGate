package com.focusgate.data.repository

import com.focusgate.data.local.db.dao.WebsiteDao
import com.focusgate.data.local.db.entity.BlockedWebsiteEntity
import com.focusgate.data.local.db.entity.SafeWebsiteEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** An in-memory [WebsiteDao] for the unit tests. */
class FakeWebsiteDao : WebsiteDao {

    private val blocked = MutableStateFlow<List<BlockedWebsiteEntity>>(emptyList())
    private val safe = MutableStateFlow<List<SafeWebsiteEntity>>(emptyList())
    private var nextId = 1L

    override fun observeBlocked(): Flow<List<BlockedWebsiteEntity>> = blocked

    override fun observeSafe(): Flow<List<SafeWebsiteEntity>> = safe

    override suspend fun blockedDomains(): List<String> = blocked.value.map { it.domain }

    override suspend fun safeDomains(): List<String> = safe.value.map { it.domain }

    override suspend fun insertBlocked(website: BlockedWebsiteEntity): Long {
        if (blocked.value.none { it.domain == website.domain }) {
            blocked.value = blocked.value + website.copy(id = nextId++)
        }
        return nextId
    }

    override suspend fun insertSafe(website: SafeWebsiteEntity): Long {
        if (safe.value.none { it.domain == website.domain }) {
            safe.value = safe.value + website.copy(id = nextId++)
        }
        return nextId
    }

    override suspend fun deleteBlocked(domain: String) {
        blocked.value = blocked.value.filterNot { it.domain == domain }
    }

    override suspend fun deleteSafe(domain: String) {
        safe.value = safe.value.filterNot { it.domain == domain }
    }
}

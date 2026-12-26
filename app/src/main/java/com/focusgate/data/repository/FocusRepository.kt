package com.focusgate.data.repository

import com.focusgate.core.model.FocusSession
import com.focusgate.core.model.FocusSessionStatus
import com.focusgate.data.local.db.dao.FocusSessionDao
import com.focusgate.data.local.db.entity.FocusSessionEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/** Stores and exposes focus sessions. */
@Singleton
class FocusRepository @Inject constructor(
    private val focusSessionDao: FocusSessionDao,
) {

    val sessions: Flow<List<FocusSession>> = focusSessionDao.observeAll().map { rows -> rows.map { it.toDomain() } }

    val activeSession: Flow<FocusSession?> = focusSessionDao.observeActive().map { it?.toDomain() }

    suspend fun currentActiveSession(): FocusSession? = focusSessionDao.getActive()?.toDomain()

    suspend fun startSession(
        durationMinutes: Int,
        blockedPackages: Set<String>,
        note: String = "",
    ): FocusSession {
        val entity = FocusSessionEntity(
            startedAt = System.currentTimeMillis(),
            plannedDurationMinutes = durationMinutes,
            blockedPackages = blockedPackages,
            status = FocusSessionStatus.ACTIVE.name,
            note = note,
        )
        val id = focusSessionDao.insert(entity)
        return entity.copy(id = id).toDomain()
    }

    suspend fun endSession(id: Long, status: FocusSessionStatus = FocusSessionStatus.COMPLETED) {
        focusSessionDao.finish(id, status.name, System.currentTimeMillis())
    }

    suspend fun recordInterruption(id: Long) = focusSessionDao.incrementInterruptions(id)

    suspend fun deleteSession(id: Long) = focusSessionDao.delete(id)

    suspend fun deleteAll() = focusSessionDao.deleteAll()

    private fun FocusSessionEntity.toDomain() = FocusSession(
        id = id,
        startedAt = startedAt,
        endedAt = endedAt,
        plannedDurationMinutes = plannedDurationMinutes,
        blockedPackages = blockedPackages,
        status = runCatching { FocusSessionStatus.valueOf(status) }.getOrDefault(FocusSessionStatus.CANCELLED),
        interruptions = interruptions,
        note = note,
    )
}

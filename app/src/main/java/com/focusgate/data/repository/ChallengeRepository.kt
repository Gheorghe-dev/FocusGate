package com.focusgate.data.repository

import com.focusgate.data.local.db.dao.ProtectionChallengeDao
import com.focusgate.data.local.db.entity.ChallengeType
import com.focusgate.data.local.db.entity.ProtectionChallengeEntity
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

/** The outcome of a protection-disable attempt. */
sealed interface ChallengeOutcome {
    /** The user may continue immediately. */
    data object Allowed : ChallengeOutcome

    /** The user has to type the confirmation sentence first. */
    data class ConfirmationRequired(
        val attemptNumber: Int,
        val attemptsUntilConfirmation: Int,
        val sentence: String,
        val message: String,
    ) : ChallengeOutcome

    /** The cooldown after a successful confirmation has not expired yet. */
    data class CooldownActive(val remainingMillis: Long) : ChallengeOutcome
}

/**
 * Implements the Anti-Pause protection: after a configurable number of pause or
 * protection-disable attempts the user has to type a confirmation sentence.
 */
@Singleton
class ChallengeRepository @Inject constructor(
    private val challengeDao: ProtectionChallengeDao,
) {

    val unresolvedAttempts: Flow<Int> = challengeDao.observeUnresolvedCount()

    /** A one-shot read of the number of open attempts. */
    suspend fun unresolvedCount(): Int = challengeDao.unresolvedCount()

    /**
     * Records a new pause attempt and decides whether the confirmation challenge has to
     * be presented.
     */
    suspend fun registerAttempt(
        type: ChallengeType,
        threshold: Int,
        sentence: String,
        message: String,
        cooldownMillis: Long,
    ): ChallengeOutcome {
        val count = challengeDao.unresolvedCount()
        val attemptNumber = count + 1
        val challenge = ProtectionChallengeEntity(
            type = type.name,
            timestamp = System.currentTimeMillis(),
            resolved = false,
            attemptNumber = attemptNumber,
            blockedByCooldown = false,
        )
        challengeDao.insert(challenge)

        return if (attemptNumber >= threshold) {
            ChallengeOutcome.ConfirmationRequired(
                attemptNumber = attemptNumber,
                attemptsUntilConfirmation = 0,
                sentence = sentence,
                message = message,
            )
        } else {
            ChallengeOutcome.Allowed
        }
    }

    /** True when the cooldown window after the last attempt is still running. */
    suspend fun cooldownRemainingMillis(cooldownMillis: Long): Long {
        val latest = challengeDao.latestUnresolved() ?: return 0L
        val elapsed = System.currentTimeMillis() - latest.timestamp
        return (cooldownMillis - elapsed).coerceAtLeast(0L)
    }

    /**
     * Resolves every open attempt.
     *
     * A successful confirmation resets the counter completely: the user proved that
     * they meant it, so the next pause attempt starts from zero again.
     */
    suspend fun resolveLatest() {
        challengeDao.resolveAll()
    }

    /** Clears the unresolved attempt counter. */
    suspend fun reset() {
        challengeDao.deleteAll()
    }
}

package com.focusgate.domain.challenge

import com.focusgate.data.local.db.entity.ChallengeType
import com.focusgate.data.repository.ChallengeOutcome
import com.focusgate.data.repository.ChallengeRepository
import com.focusgate.data.repository.ProtectionRepository
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The requirement the user has to fulfil before protection may be switched off.
 */
data class ChallengeRequirement(
    val message: String,
    /** The sentence the user has to type. */
    val sentence: String,
    /** How many attempts have been made so far. */
    val attemptNumber: Int,
    /** True when a cooldown is still running. */
    val cooldownMillis: Long = 0L,
)

/**
 * Implements the Anti-Pause protection.
 *
 * Every attempt to pause or disable the protection goes through [request]. The first
 * attempts are allowed; after the configured number of attempts the user has to type
 * the confirmation sentence before the protection can be switched off. After a successful
 * confirmation a cooldown prevents the protection from being switched off again
 * immediately.
 */
@Singleton
class ProtectionGuard @Inject constructor(
    private val challengeRepository: ChallengeRepository,
    private val protectionRepository: ProtectionRepository,
) {

    /**
     * Registers a pause attempt.
     *
     * @return `null` when the user may continue straight away, otherwise the
     *         requirement that has to be fulfilled.
     */
    suspend fun request(type: ChallengeType): ChallengeRequirement? {
        val preferences = protectionRepository.currentPreferences()
        if (!preferences.antiPauseEnabled) return null

        val outcome = challengeRepository.registerAttempt(
            type = type,
            threshold = preferences.antiPauseThreshold.coerceAtLeast(1),
            sentence = preferences.antiPauseSentence,
            message = preferences.antiPauseMessage,
            cooldownMillis = preferences.antiPauseCooldownMinutes * 60_000L,
        )

        return when (outcome) {
            is ChallengeOutcome.Allowed -> null
            is ChallengeOutcome.ConfirmationRequired -> ChallengeRequirement(
                message = outcome.message,
                sentence = outcome.sentence,
                attemptNumber = outcome.attemptNumber,
            )
            is ChallengeOutcome.CooldownActive -> ChallengeRequirement(
                message = "Protection was recently re-enabled. Try again in " +
                    "${outcome.remainingMillis / 60_000L + 1} minutes.",
                sentence = "",
                attemptNumber = 0,
                cooldownMillis = outcome.remainingMillis,
            )
        }
    }

    /**
     * Verifies the sentence the user typed.
     *
     * The comparison ignores case and extra whitespace, so that the user is not
     * punished for a stray space on a phone keyboard.
     */
    fun matches(typed: String, expected: String): Boolean =
        normalize(typed).equals(normalize(expected), ignoreCase = true)

    /** Marks the attempt as resolved, which resets the counter. */
    suspend fun confirm() = challengeRepository.resolveLatest()

    /** Clears the counter - used by the "reset attempts" action. */
    suspend fun reset() = challengeRepository.reset()

    /** The remaining cooldown in milliseconds. */
    suspend fun cooldownRemaining(): Long {
        val preferences = protectionRepository.currentPreferences()
        return challengeRepository.cooldownRemainingMillis(preferences.antiPauseCooldownMinutes * 60_000L)
    }

    private fun normalize(value: String): String = value.trim().replace(WHITESPACE, " ")

    private companion object {
        val WHITESPACE = Regex("\\s+")
    }
}

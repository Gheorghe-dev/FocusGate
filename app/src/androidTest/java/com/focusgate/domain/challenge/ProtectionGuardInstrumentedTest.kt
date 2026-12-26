package com.focusgate.domain.challenge

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.focusgate.data.local.db.FocusGateDatabase
import com.focusgate.data.local.db.entity.ChallengeType
import com.focusgate.data.repository.ChallengeRepository
import com.focusgate.data.repository.ProtectionRepository
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Instrumented tests for the Anti-Pause protection. */
@RunWith(AndroidJUnit4::class)
class ProtectionGuardInstrumentedTest {

    private lateinit var database: FocusGateDatabase
    private lateinit var guard: ProtectionGuard
    private lateinit var protectionRepository: ProtectionRepository
    private lateinit var challengeRepository: ChallengeRepository

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            FocusGateDatabase::class.java,
        ).allowMainThreadQueries().build()

        protectionRepository = ProtectionRepository(
            userPreferencesDao = database.userPreferencesDao(),
            appConfigurationDao = database.appConfigurationDao(),
            blockingRuleDao = database.blockingRuleDao(),
        )
        challengeRepository = ChallengeRepository(database.protectionChallengeDao())
        guard = ProtectionGuard(challengeRepository, protectionRepository)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun theFirstAttemptsAreAllowed() = runBlocking {
        protectionRepository.updatePreferences { it.copy(antiPauseThreshold = 3) }

        assertNull(guard.request(ChallengeType.DISABLE_PROTECTION))
        assertNull(guard.request(ChallengeType.DISABLE_PROTECTION))
    }

    @Test
    fun theChallengeIsRequiredAfterTheThreshold() = runBlocking {
        protectionRepository.updatePreferences {
            it.copy(
                antiPauseThreshold = 3,
                antiPauseSentence = "I choose to stop",
                antiPauseMessage = "Type the sentence to continue.",
            )
        }

        repeat(2) { guard.request(ChallengeType.DISABLE_PROTECTION) }
        val requirement = guard.request(ChallengeType.DISABLE_PROTECTION)

        assertNotNull(requirement)
        assertEquals("I choose to stop", requirement!!.sentence)
        assertEquals("Type the sentence to continue.", requirement.message)
    }

    @Test
    fun theSentenceComparisonIgnoresCaseAndWhitespace() {
        assertTrue(guard.matches("  i CHOOSE   to stop ", "I choose to stop"))
        assertFalse(guard.matches("i choose to continue", "I choose to stop"))
    }

    @Test
    fun confirmingResetsTheCounter() = runBlocking {
        protectionRepository.updatePreferences { it.copy(antiPauseThreshold = 2) }

        // The first attempt is allowed, the second one needs the confirmation.
        assertNull(guard.request(ChallengeType.DISABLE_PROTECTION))
        assertNotNull(guard.request(ChallengeType.DISABLE_PROTECTION))

        guard.confirm()

        // The counter was reset, so the next attempt is allowed again.
        assertNull(guard.request(ChallengeType.DISABLE_PROTECTION))
    }

    @Test
    fun theChallengeIsSkippedWhenAntiPauseProtectionIsOff() = runBlocking {
        protectionRepository.updatePreferences {
            it.copy(antiPauseEnabled = false, antiPauseThreshold = 1)
        }

        assertNull(guard.request(ChallengeType.DISABLE_PROTECTION))
    }

    @Test
    fun theAttemptCounterIsPersisted() = runBlocking {
        repeat(2) { guard.request(ChallengeType.PAUSE_SERVICE) }

        assertEquals(2, challengeRepository.unresolvedCount())
    }
}

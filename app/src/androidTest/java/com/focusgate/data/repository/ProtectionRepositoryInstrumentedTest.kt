package com.focusgate.data.repository

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.focusgate.core.model.AppConfiguration
import com.focusgate.core.model.FeedRedirect
import com.focusgate.core.model.SupportedApp
import com.focusgate.data.local.db.FocusGateDatabase
import com.focusgate.data.local.db.entity.UserPreferencesEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Instrumented tests for the persistence layer.
 *
 * They run on a real device (or emulator) against a real SQLite database. That is the
 * only place where the behaviour of Room - including the reactive invalidation - can be
 * verified truthfully.
 */
@RunWith(AndroidJUnit4::class)
class ProtectionRepositoryInstrumentedTest {

    private lateinit var database: FocusGateDatabase
    private lateinit var repository: ProtectionRepository

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            FocusGateDatabase::class.java,
        ).allowMainThreadQueries().build()

        repository = ProtectionRepository(
            userPreferencesDao = database.userPreferencesDao(),
            appConfigurationDao = database.appConfigurationDao(),
            blockingRuleDao = database.blockingRuleDao(),
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun defaultsAreCreatedForEverySupportedApplication() = runBlocking {
        repository.ensureDefaults()

        val configurations = repository.appConfigurations.first()
        assertEquals(SupportedApp.entries.size, configurations.size)
    }

    @Test
    fun changingOneApplicationDoesNotChangeAnother() = runBlocking {
        repository.ensureDefaults()
        val instagram = SupportedApp.INSTAGRAM.packageName
        val youtube = SupportedApp.YOUTUBE.packageName

        repository.updateAppConfiguration(instagram) { it.copy(blockReelsPlayer = false) }

        assertFalse(repository.currentAppConfiguration(instagram).blockReelsPlayer)
        assertTrue(repository.currentAppConfiguration(youtube).blockReelsPlayer)
    }

    @Test
    fun theRulesFollowTheConfiguration() = runBlocking {
        repository.ensureDefaults()
        val instagram = SupportedApp.INSTAGRAM.packageName

        repository.updateAppConfiguration(instagram) { it.copy(blockStories = true) }

        val rules = repository.rulesForPackage(instagram).first()
        assertTrue(rules.any { it.section == "STORIES" && it.blocked })
    }

    @Test
    fun thePreferencesSurviveAReadAndWrite() = runBlocking {
        repository.updatePreferences { it.copy(antiPauseThreshold = 7) }

        assertEquals(7, repository.currentPreferences().antiPauseThreshold)
    }

    @Test
    fun theAntiScrollConfigurationIsStoredIndependently() = runBlocking {
        repository.updateAntiScroll { it.copy(maxContinuousScrollMinutes = 12) }

        assertEquals(12, repository.antiScrollConfig().first().maxContinuousScrollMinutes)
    }

    @Test
    fun theFeedRedirectSurvives() = runBlocking {
        repository.ensureDefaults()
        val instagram = SupportedApp.INSTAGRAM.packageName

        repository.updateAppConfiguration(instagram) { it.copy(feedRedirect = FeedRedirect.MESSAGES) }

        assertEquals(
            FeedRedirect.MESSAGES,
            repository.currentAppConfiguration(instagram).feedRedirect,
        )
    }

    @Test
    fun everySupportedApplicationHasItsOwnRow() = runBlocking {
        repository.ensureDefaults()

        val rows = database.appConfigurationDao().getAll()

        assertEquals(SupportedApp.entries.size, rows.size)
        assertEquals(
            SupportedApp.entries.map { it.packageName }.toSet(),
            rows.map { it.packageName }.toSet(),
        )
    }

    @Test
    fun theUserPreferencesAreStoredAsASingleRow() = runBlocking {
        database.userPreferencesDao().upsert(
            UserPreferencesEntity(antiPauseThreshold = 4, maxDailyUsageMinutes = 90),
        )

        val stored = database.userPreferencesDao().get()!!
        assertEquals(4, stored.antiPauseThreshold)
        assertEquals(90, stored.maxDailyUsageMinutes)
    }
}

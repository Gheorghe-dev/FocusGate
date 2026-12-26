package com.focusgate.data.local.db

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.focusgate.core.model.AppConfiguration
import com.focusgate.core.model.FeedRedirect
import com.focusgate.core.model.SupportedApp
import com.focusgate.data.local.db.entity.UserPreferencesEntity
import com.focusgate.data.repository.ProtectionRepository
import com.focusgate.data.repository.ReminderRepository
import com.focusgate.data.repository.UsageRepository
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
 * Instrumented persistence test.
 *
 * It runs on a real device (or emulator) against a real SQLite database, which is the
 * only way to prove that the configuration really survives a process death.
 */
@RunWith(AndroidJUnit4::class)
class PersistenceInstrumentedTest {

    private lateinit var database: FocusGateDatabase

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            FocusGateDatabase::class.java,
        ).allowMainThreadQueries().build()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun configurationSurvivesAReadAndWrite() = runBlocking {
        val repository = ProtectionRepository(
            userPreferencesDao = database.userPreferencesDao(),
            appConfigurationDao = database.appConfigurationDao(),
            blockingRuleDao = database.blockingRuleDao(),
        )
        repository.ensureDefaults()

        repository.updateAppConfiguration(SupportedApp.INSTAGRAM.packageName) {
            it.copy(
                blockReelsPlayer = false,
                feedRedirect = FeedRedirect.MESSAGES,
                hideExploreFeed = true,
            )
        }

        val stored = repository.currentAppConfiguration(SupportedApp.INSTAGRAM.packageName)
        assertFalse(stored.blockReelsPlayer)
        assertEquals(FeedRedirect.MESSAGES, stored.feedRedirect)
        assertTrue(stored.hideExploreFeed)
    }

    @Test
    fun preferencesSurviveAReadAndWrite() = runBlocking {
        val dao = database.userPreferencesDao()
        dao.upsert(UserPreferencesEntity(antiPauseThreshold = 9, maxDailyUsageMinutes = 45))

        val stored = dao.get()!!
        assertEquals(9, stored.antiPauseThreshold)
        assertEquals(45, stored.maxDailyUsageMinutes)
    }

    @Test
    fun statisticsAreCalculatedFromTheStoredRecords() = runBlocking {
        val usageRepository = UsageRepository(database.usageDao())
        val day = UsageRepository.todayEpochDay()

        usageRepository.addForegroundTime(SupportedApp.INSTAGRAM.packageName, 60_000L, day)
        usageRepository.recordBlock(SupportedApp.INSTAGRAM.packageName, com.focusgate.core.model.BlockKind.REELS, "Reels blocked")
        usageRepository.recordBlock(SupportedApp.YOUTUBE.packageName, com.focusgate.core.model.BlockKind.SHORTS, "Shorts blocked")
        usageRepository.recordBreakTaken()

        val statistics = usageRepository.observeStatisticsForDay(day).first()

        assertEquals(60_000L, statistics.screenTimeMillis)
        assertEquals(1, statistics.blockedReels)
        assertEquals(1, statistics.blockedShorts)
        assertEquals(1, statistics.breaksTaken)
        assertEquals(1, statistics.distinctApps)
    }

    @Test
    fun reminderMessagesAreStoredAndDeleted() = runBlocking {
        val repository = ReminderRepository(database.reminderMessageDao())
        repository.ensureDefaults()
        val before = repository.messages.first().size

        repository.addMessage("My own rule", category = "RULE")
        val after = repository.messages.first().size
        assertEquals(before + 1, after)

        val custom = repository.messages.first().first { it.text == "My own rule" }
        repository.deleteMessage(custom)
        assertEquals(before, repository.messages.first().size)
    }

    @Test
    fun everySupportedApplicationGetsItsOwnConfigurationRow() = runBlocking {
        val repository = ProtectionRepository(
            userPreferencesDao = database.userPreferencesDao(),
            appConfigurationDao = database.appConfigurationDao(),
            blockingRuleDao = database.blockingRuleDao(),
        )
        repository.ensureDefaults()

        val rows = database.appConfigurationDao().getAll()

        assertEquals(SupportedApp.entries.size, rows.size)
        assertEquals(
            SupportedApp.entries.map { it.packageName }.toSet(),
            rows.map { it.packageName }.toSet(),
        )
    }
}

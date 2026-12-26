package com.focusgate.data.local.db

import android.content.Context
import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.focusgate.data.local.db.entity.DailyStatisticsEntity
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Instrumented test of the database migration.
 *
 * It creates a real version 1 database (the schema is exported by Room and lives in
 * `app/schemas/`), inserts rows, opens the database with Room - which runs the
 * migration - and verifies that
 *
 *  - the new columns exist,
 *  - the rows that were there before are still there,
 *  - and the new columns have the documented default values.
 *
 * This is the test that proves that an application update does not lose the user's
 * configuration.
 */
@RunWith(AndroidJUnit4::class)
class FocusGateDatabaseMigrationTest {

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        FocusGateDatabase::class.java,
        emptyList(),
        FrameworkSQLiteOpenHelperFactory(),
    )

    private val context: Context
        get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun migratesFromVersion1ToVersion2() = runBlocking {
        helper.createDatabase(TEST_DATABASE, 1).apply {
            execSQL(
                "INSERT INTO user_preferences (id, protectionEnabled, blockShortFormEnabled, " +
                    "antiPauseEnabled, antiPauseThreshold, antiPauseSentence, antiPauseMessage, " +
                    "antiPauseCooldownMinutes, maxContinuousScrollMinutes, maxDailyUsageMinutes, " +
                    "breakIntervalMinutes, warningThresholdPercent, interventionIntensity, " +
                    "cooldownMinutes, prolongedScrollWarningMinutes, monitoredPackages, remindersEnabled, " +
                    "reminderFrequencyMinutes, securityEnabled, requireAuthToDisableProtection, " +
                    "requireAuthForCriticalSettings, showOverlayOnBlock, autoRedirect, " +
                    "breakRemindersEnabled, updatedAt) " +
                    "VALUES (0, 1, 1, 1, 5, 'I choose to stop', 'Type it', 10, 5, 120, 30, 80, " +
                    "'BALANCED', 15, 3, '', 1, 60, 0, 1, 0, 1, 1, 1, 0)",
            )
            execSQL(
                "INSERT INTO focus_session (id, startedAt, endedAt, plannedDurationMinutes, " +
                    "blockedPackages, status, note) " +
                    "VALUES (1, 1700000000000, NULL, 30, 'com.instagram.android', 'ACTIVE', 'test')",
            )
            close()
        }

        // Opening the database with Room runs the migrations to the latest version.
        val database = Room.databaseBuilder(context, FocusGateDatabase::class.java, TEST_DATABASE)
            .addMigrations(*FocusGateDatabase.ALL_MIGRATIONS)
            .build()

        // The old rows survived the migration.
        val preferences = database.userPreferencesDao().get()!!
        assertEquals(5, preferences.antiPauseThreshold)
        assertEquals("I choose to stop", preferences.antiPauseSentence)
        assertEquals(false, preferences.blockAdultWebsites)

        val session = database.focusSessionDao().getById(1L)!!
        assertEquals(30, session.plannedDurationMinutes)
        // The new column exists and has the documented default value.
        assertEquals(0, session.interruptions)

        // The new statistics columns exist as well.
        database.usageDao().upsertDailyStatistics(
            DailyStatisticsEntity(dateEpochDay = 1L, breaksTaken = 3, blockedWebsites = 4),
        )
        val statistics = database.usageDao().getDailyStatistics(1L)!!
        assertEquals(3, statistics.breaksTaken)
        assertEquals(4, statistics.blockedWebsites)

        database.close()
    }

    @Test
    fun migratesFromVersion2ToVersion3() = runBlocking {
        helper.createDatabase(TEST_DATABASE_V2, 2).apply {
            execSQL(
                "INSERT INTO user_preferences (id, protectionEnabled, blockShortFormEnabled, " +
                    "antiPauseEnabled, antiPauseThreshold, antiPauseSentence, antiPauseMessage, " +
                    "antiPauseCooldownMinutes, maxContinuousScrollMinutes, maxDailyUsageMinutes, " +
                    "breakIntervalMinutes, warningThresholdPercent, interventionIntensity, " +
                    "cooldownMinutes, prolongedScrollWarningMinutes, monitoredPackages, remindersEnabled, " +
                    "reminderFrequencyMinutes, securityEnabled, requireAuthToDisableProtection, " +
                    "requireAuthForCriticalSettings, showOverlayOnBlock, autoRedirect, " +
                    "breakRemindersEnabled, updatedAt) " +
                    "VALUES (0, 1, 1, 1, 3, 'Stay focused', 'Pause?', 10, 5, 120, 30, 80, " +
                    "'BALANCED', 15, 3, '', 1, 60, 0, 1, 0, 1, 1, 1, 0)",
            )
            execSQL(
                "INSERT INTO daily_statistics (dateEpochDay, screenTimeMillis, blockedReels, " +
                    "blockedShorts, scrollInterruptions, breaksTaken, distinctApps, updatedAt) " +
                    "VALUES (20000, 120000, 2, 1, 0, 1, 1, 0)",
            )
            close()
        }

        val database = Room.databaseBuilder(context, FocusGateDatabase::class.java, TEST_DATABASE_V2)
            .addMigrations(FocusGateDatabase.MIGRATION_2_3)
            .build()

        val preferences = database.userPreferencesDao().get()!!
        assertEquals("Stay focused", preferences.antiPauseSentence)
        assertEquals(false, preferences.blockAdultWebsites)

        val stats = database.usageDao().getDailyStatistics(20000L)!!
        assertEquals(2, stats.blockedReels)
        assertEquals(1, stats.breaksTaken)
        assertEquals(0, stats.blockedWebsites)

        database.close()
    }

    private companion object {
        const val TEST_DATABASE = "focusgate-migration-test"
        const val TEST_DATABASE_V2 = "focusgate-migration-v2-test"
    }
}

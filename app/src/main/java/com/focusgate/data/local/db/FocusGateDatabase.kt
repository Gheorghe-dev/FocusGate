package com.focusgate.data.local.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.focusgate.data.local.db.dao.AppConfigurationDao
import com.focusgate.data.local.db.dao.BlockingRuleDao
import com.focusgate.data.local.db.dao.FocusSessionDao
import com.focusgate.data.local.db.dao.ProtectionChallengeDao
import com.focusgate.data.local.db.dao.ReminderMessageDao
import com.focusgate.data.local.db.dao.UsageDao
import com.focusgate.data.local.db.dao.UserPreferencesDao
import com.focusgate.data.local.db.dao.WebsiteDao
import com.focusgate.data.local.db.entity.AppConfigurationEntity
import com.focusgate.data.local.db.entity.BlockEventEntity
import com.focusgate.data.local.db.entity.BlockedWebsiteEntity
import com.focusgate.data.local.db.entity.BlockingRuleEntity
import com.focusgate.data.local.db.entity.DailyStatisticsEntity
import com.focusgate.data.local.db.entity.FocusSessionEntity
import com.focusgate.data.local.db.entity.ProtectionChallengeEntity
import com.focusgate.data.local.db.entity.ReminderMessageEntity
import com.focusgate.data.local.db.entity.SafeWebsiteEntity
import com.focusgate.data.local.db.entity.ScrollEventEntity
import com.focusgate.data.local.db.entity.UsageRecordEntity
import com.focusgate.data.local.db.entity.UserPreferencesEntity

@Database(
    entities = [
        UserPreferencesEntity::class,
        AppConfigurationEntity::class,
        BlockingRuleEntity::class,
        FocusSessionEntity::class,
        UsageRecordEntity::class,
        ScrollEventEntity::class,
        BlockEventEntity::class,
        DailyStatisticsEntity::class,
        ReminderMessageEntity::class,
        BlockedWebsiteEntity::class,
        SafeWebsiteEntity::class,
        ProtectionChallengeEntity::class,
    ],
    version = FocusGateDatabase.VERSION,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class FocusGateDatabase : RoomDatabase() {

    abstract fun userPreferencesDao(): UserPreferencesDao
    abstract fun appConfigurationDao(): AppConfigurationDao
    abstract fun blockingRuleDao(): BlockingRuleDao
    abstract fun focusSessionDao(): FocusSessionDao
    abstract fun usageDao(): UsageDao
    abstract fun reminderMessageDao(): ReminderMessageDao
    abstract fun websiteDao(): WebsiteDao
    abstract fun protectionChallengeDao(): ProtectionChallengeDao

    companion object {
        const val VERSION = 3
        const val NAME = "focusgate.db"

        /**
         * v1 -> v2: focus sessions gained an interruption counter and daily statistics
         * gained a break counter. Both are added with defaults so no user data is lost.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE focus_session ADD COLUMN interruptions INTEGER NOT NULL DEFAULT 0",
                )
                db.execSQL(
                    "ALTER TABLE daily_statistics ADD COLUMN breaksTaken INTEGER NOT NULL DEFAULT 0",
                )
            }
        }

        /**
         * v2 -> v3: user preferences gained the offline adult website filter flag and
         * daily statistics gained the blocked websites counter.
         */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE user_preferences ADD COLUMN blockAdultWebsites INTEGER NOT NULL DEFAULT 0",
                )
                db.execSQL(
                    "ALTER TABLE daily_statistics ADD COLUMN blockedWebsites INTEGER NOT NULL DEFAULT 0",
                )
            }
        }

        val ALL_MIGRATIONS: Array<Migration> = arrayOf(MIGRATION_1_2, MIGRATION_2_3)

        fun create(context: Context): FocusGateDatabase =
            Room.databaseBuilder(context.applicationContext, FocusGateDatabase::class.java, NAME)
                .addMigrations(*ALL_MIGRATIONS)
                .build()
    }
}

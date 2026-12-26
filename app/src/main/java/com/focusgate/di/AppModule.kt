package com.focusgate.di

import android.content.Context
import androidx.room.Room
import com.focusgate.core.time.SystemTimeProvider
import com.focusgate.core.time.TimeProvider
import com.focusgate.data.local.db.FocusGateDatabase
import com.focusgate.data.local.db.dao.AppConfigurationDao
import com.focusgate.data.local.db.dao.BlockingRuleDao
import com.focusgate.data.local.db.dao.FocusSessionDao
import com.focusgate.data.local.db.dao.ProtectionChallengeDao
import com.focusgate.data.local.db.dao.ReminderMessageDao
import com.focusgate.data.local.db.dao.UsageDao
import com.focusgate.data.local.db.dao.UserPreferencesDao
import com.focusgate.data.local.db.dao.WebsiteDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import javax.inject.Qualifier
import javax.inject.Singleton

/** Qualifies the application wide coroutine scope. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ApplicationScope

/** Provides the database, its DAOs and the shared singletons. */
@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): FocusGateDatabase =
        FocusGateDatabase.create(context)

    @Provides
    fun provideUserPreferencesDao(database: FocusGateDatabase): UserPreferencesDao =
        database.userPreferencesDao()

    @Provides
    fun provideAppConfigurationDao(database: FocusGateDatabase): AppConfigurationDao =
        database.appConfigurationDao()

    @Provides
    fun provideBlockingRuleDao(database: FocusGateDatabase): BlockingRuleDao =
        database.blockingRuleDao()

    @Provides
    fun provideFocusSessionDao(database: FocusGateDatabase): FocusSessionDao =
        database.focusSessionDao()

    @Provides
    fun provideUsageDao(database: FocusGateDatabase): UsageDao = database.usageDao()

    @Provides
    fun provideReminderMessageDao(database: FocusGateDatabase): ReminderMessageDao =
        database.reminderMessageDao()

    @Provides
    fun provideWebsiteDao(database: FocusGateDatabase): WebsiteDao = database.websiteDao()

    @Provides
    fun provideProtectionChallengeDao(database: FocusGateDatabase): ProtectionChallengeDao =
        database.protectionChallengeDao()

    @Provides
    @Singleton
    fun provideTimeProvider(): TimeProvider = SystemTimeProvider()

    @Provides
    @Singleton
    @ApplicationScope
    fun provideApplicationScope(): CoroutineScope =
        CoroutineScope(SupervisorJob() + Dispatchers.Default)
}

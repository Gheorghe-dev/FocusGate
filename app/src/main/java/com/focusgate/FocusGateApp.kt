package com.focusgate

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.focusgate.data.repository.ProtectionRepository
import com.focusgate.data.repository.ReminderRepository
import com.focusgate.service.notification.Notifier
import com.focusgate.service.work.WorkScheduler
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class FocusGateApp : Application(), Configuration.Provider {

    @Inject lateinit var workerFactory: HiltWorkerFactory
    @Inject lateinit var protectionRepository: ProtectionRepository
    @Inject lateinit var reminderRepository: ReminderRepository
    @Inject lateinit var notifier: Notifier

    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .setMinimumLoggingLevel(android.util.Log.INFO)
            .build()

    override fun onCreate() {
        super.onCreate()
        notifier.createChannels()
        WorkScheduler.scheduleUsageSync(this)

        applicationScope.launch {
            // Make sure the defaults exist before the first event arrives.
            runCatching { protectionRepository.ensureDefaults() }
            runCatching { reminderRepository.ensureDefaults() }
        }

        // Keep the reminder schedule in sync with the user's settings.
        applicationScope.launch {
            protectionRepository.preferences
                .map { it.remindersEnabled to it.reminderFrequencyMinutes }
                .distinctUntilChanged()
                .collect { (enabled, frequency) ->
                    if (enabled) {
                        WorkScheduler.scheduleReminder(this@FocusGateApp, frequency)
                    } else {
                        WorkScheduler.cancelReminder(this@FocusGateApp)
                    }
                }
        }
    }
}

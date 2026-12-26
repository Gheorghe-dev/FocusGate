package com.focusgate.service.work

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.focusgate.data.local.prefs.UserPreferencesStore
import com.focusgate.data.repository.ReminderRepository
import com.focusgate.service.notification.Notifier
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first

/**
 * Shows a rotating mindful reminder.
 *
 * The message is picked from the user's own message list - built-in or custom - and the
 * frequency is configurable, so the reminders never become wallpaper.
 */
@HiltWorker
class ReminderWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val reminderRepository: ReminderRepository,
    private val preferencesStore: UserPreferencesStore,
    private val notifier: Notifier,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val preferences = preferencesStore.preferences.first()
        if (!preferences.notificationsEnabled) return Result.success()
        if (!permissionCheckerAllowsNotifications(applicationContext)) return Result.success()

        val messages = reminderRepository.enabledMessagesFor(null)
        val message = messages.randomOrNull()?.text ?: return Result.success()

        notifier.showReminder("FocusGate", message)
        preferencesStore.setLastReminderAt(System.currentTimeMillis())
        return Result.success()
    }

    private fun permissionCheckerAllowsNotifications(context: Context): Boolean {
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.TIRAMISU) return true
        return context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
    }
}

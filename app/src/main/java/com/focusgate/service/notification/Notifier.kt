package com.focusgate.service.notification

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.focusgate.MainActivity
import com.focusgate.R
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Posts the mindful reminders and the service status notifications.
 *
 * All notifications are optional and can be switched off by the user. The reminders use
 * a rotating message so that the same sentence is not shown over and over again.
 */
@Singleton
class Notifier @Inject constructor(
    @ApplicationContext private val context: Context,
) {

    private val manager = NotificationManagerCompat.from(context)

    fun createChannels() {
        val reminders = NotificationChannel(
            CHANNEL_REMINDERS,
            context.getString(R.string.channel_reminders_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = context.getString(R.string.channel_reminders_desc)
            setShowBadge(false)
        }
        val service = NotificationChannel(
            CHANNEL_SERVICE,
            context.getString(R.string.channel_service_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = context.getString(R.string.channel_service_desc)
            setShowBadge(false)
        }
        manager.createNotificationChannel(reminders)
        manager.createNotificationChannel(service)
    }

    /** Shows a mindful reminder. Returns false when the notification could not be posted. */
    fun showReminder(title: String, message: String, notificationId: Int = NOTIFICATION_REMINDER): Boolean {
        if (!canPostNotifications()) return false
        val notification = buildNotification(CHANNEL_REMINDERS, title, message, notificationId)
        return try {
            manager.notify(notificationId, notification)
            true
        } catch (error: SecurityException) {
            false
        }
    }

    /** Shows the "protection is running" notification. */
    fun showServiceStatus(message: String): Boolean {
        if (!canPostNotifications()) return false
        val notification = buildNotification(CHANNEL_SERVICE, "FocusGate", message, NOTIFICATION_SERVICE)
        return try {
            manager.notify(NOTIFICATION_SERVICE, notification)
            true
        } catch (error: SecurityException) {
            false
        }
    }

    fun cancel(notificationId: Int) {
        manager.cancel(notificationId)
    }

    private fun buildNotification(
        channelId: String,
        title: String,
        message: String,
        notificationId: Int,
    ): Notification {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()
    }

    private fun canPostNotifications(): Boolean {
        if (!manager.areNotificationsEnabled()) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) ==
                android.content.pm.PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }
        return true
    }

    companion object {
        const val CHANNEL_REMINDERS = "focusgate_reminders"
        const val CHANNEL_SERVICE = "focusgate_service"
        const val NOTIFICATION_REMINDER = 1001
        const val NOTIFICATION_SERVICE = 1002
    }
}

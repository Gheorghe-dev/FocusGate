package com.focusgate.core.permission

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.net.toUri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import com.focusgate.service.FocusAccessibilityService
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Central place for every runtime permission state FocusGate depends on.
 *
 * Nothing in the app assumes a permission is granted: each check is performed when the
 * value is needed and the UI reacts to the result.
 */
@Singleton
class PermissionChecker @Inject constructor(
    @ApplicationContext private val context: Context,
) {

    /** True when the user has enabled the FocusGate accessibility service. */
    fun isAccessibilityServiceEnabled(): Boolean {
        val expected = ComponentName(context, FocusAccessibilityService::class.java)
        val enabled = try {
            val enabledServices = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            ).orEmpty()
            val splitter = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) ":" else ","
            enabledServices.split(splitter).any { entry ->
                ComponentName.unflattenFromString(entry.trim()) == expected
            }
        } catch (error: SecurityException) {
            false
        }
        return enabled
    }

    /** True when FocusGate may draw overlays on top of other applications. */
    fun isOverlayPermissionGranted(): Boolean = Settings.canDrawOverlays(context)

    /** True when the user granted the "usage access" special permission. */
    fun isUsageAccessGranted(): Boolean {
        val appOps = try {
            context.getSystemService(Context.APP_OPS_SERVICE) as android.app.AppOpsManager
        } catch (error: Exception) {
            return false
        }
        // FocusGate asks about its own operation, so the regular check is enough.
        // It returns MODE_ERROR instead of throwing when the permission is missing,
        // which simply means "not granted" for us.
        val mode = appOps.checkOpNoThrow(
            android.app.AppOpsManager.OPSTR_GET_USAGE_STATS,
            android.os.Process.myUid(),
            context.packageName,
        )
        return mode == android.app.AppOpsManager.MODE_ALLOWED
    }

    /** True when the user granted the notification permission (Android 13+). */
    fun isNotificationPermissionGranted(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        val granted = try {
            context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) ==
                android.content.pm.PackageManager.PERMISSION_GRANTED
        } catch (error: Exception) {
            false
        }
        return granted
    }

    /** True when battery optimisation is disabled for FocusGate. */
    fun isIgnoringBatteryOptimisations(): Boolean {
        val power = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
        return power.isIgnoringBatteryOptimizations(context.packageName)
    }

    /** True when the device currently restricts background execution for the app. */
    fun isBackgroundRestricted(): Boolean = !isIgnoringBatteryOptimisations()

    // --------------------------------------------------------------- intents

    fun accessibilitySettingsIntent(): Intent =
        Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun overlaySettingsIntent(): Intent =
        Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            "package:${context.packageName}".toUri(),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun usageAccessSettingsIntent(): Intent =
        Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun notificationSettingsIntent(): Intent =
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun batteryOptimisationIntent(): Intent =
        Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun appDetailsIntent(): Intent =
        Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            "package:${context.packageName}".toUri(),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
}

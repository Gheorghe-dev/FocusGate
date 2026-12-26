package com.focusgate.presentation.settings

import android.content.Context
import android.os.Build
import androidx.core.content.pm.PackageInfoCompat
import com.focusgate.core.model.AppConfiguration
import com.focusgate.core.model.SupportedApp
import com.focusgate.core.model.VerificationStatus
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** The runtime permission states that are part of a diagnostics report. */
data class DiagnosticsPermissions(
    val accessibilityEnabled: Boolean = false,
    val overlayGranted: Boolean = false,
    val usageAccessGranted: Boolean = false,
    val notificationsGranted: Boolean = false,
    val ignoringBatteryOptimisations: Boolean = false,
    val backgroundRestricted: Boolean = false,
)

/** The state of the accessibility service at the time of the report. */
data class DiagnosticsServiceState(
    val connected: Boolean = false,
    val foregroundPackage: String? = null,
    val lastEventAt: Long = 0L,
    val interventionCount: Int = 0,
)

/**
 * Builds the diagnostics report.
 *
 * The report deliberately contains **no private user content**: no reminder text, no
 * website the user typed, no account information. It only contains technical state that
 * helps to reproduce a problem.
 */
fun buildDiagnosticsReport(
    context: Context,
    permissions: DiagnosticsPermissions,
    service: DiagnosticsServiceState,
    apps: List<AppConfiguration>,
    installedPackages: Map<String, Boolean>,
): String {
    val builder = StringBuilder()
    builder.appendLine("FocusGate diagnostics report")
    builder.appendLine("Generated: ${timestamp(System.currentTimeMillis())}")
    builder.appendLine()

    builder.appendLine("== Application ==")
    val packageInfo = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0)
    }.getOrNull()
    val versionName = packageInfo?.versionName ?: "unknown"
    val versionCode = packageInfo?.let { PackageInfoCompat.getLongVersionCode(it) } ?: 0L
    builder.appendLine("Package: ${context.packageName}")
    builder.appendLine("Version: $versionName ($versionCode)")
    builder.appendLine()

    builder.appendLine("== Device ==")
    builder.appendLine("Manufacturer: ${Build.MANUFACTURER}")
    builder.appendLine("Model: ${Build.MODEL}")
    builder.appendLine("Device: ${Build.DEVICE}")
    builder.appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
    builder.appendLine("Abi: ${Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown"}")
    builder.appendLine()

    builder.appendLine("== Permissions ==")
    builder.appendLine("Accessibility service: ${yesNo(permissions.accessibilityEnabled)}")
    builder.appendLine("Display over other apps: ${yesNo(permissions.overlayGranted)}")
    builder.appendLine("Usage access: ${yesNo(permissions.usageAccessGranted)}")
    builder.appendLine("Notifications: ${yesNo(permissions.notificationsGranted)}")
    builder.appendLine("Ignores battery optimisation: ${yesNo(permissions.ignoringBatteryOptimisations)}")
    builder.appendLine("Background execution restricted: ${yesNo(permissions.backgroundRestricted)}")
    builder.appendLine()

    builder.appendLine("== Accessibility service ==")
    builder.appendLine("Connected: ${yesNo(service.connected)}")
    builder.appendLine("Foreground package: ${service.foregroundPackage ?: "none"}")
    builder.appendLine("Last event: ${if (service.lastEventAt > 0L) timestamp(service.lastEventAt) else "never"}")
    builder.appendLine("Interventions: ${service.interventionCount}")
    builder.appendLine()

    builder.appendLine("== Supported applications ==")
    SupportedApp.entries.forEach { app ->
        builder.appendLine(
            "${app.displayName} (${app.packageName}): verification=${app.verification.name}, " +
                "installed=${yesNo(installedPackages[app.packageName] == true)}",
        )
    }
    builder.appendLine()

    builder.appendLine("== Per application configuration ==")
    if (apps.isEmpty()) {
        builder.appendLine("No configuration stored yet.")
    } else {
        apps.sortedBy { it.packageName }.forEach { app ->
            builder.appendLine("${app.packageName}:")
            builder.appendLine("  enabled=${app.enabled}")
            builder.appendLine("  blockReelsPlayer=${app.blockReelsPlayer}")
            builder.appendLine("  blockShortsFeed=${app.blockShortsFeed}")
            builder.appendLine("  hideShortsShelf=${app.hideShortsShelf}")
            builder.appendLine("  hideReelsOnHome=${app.hideReelsOnHome}")
            builder.appendLine("  blockMainFeed=${app.blockMainFeed}")
            builder.appendLine("  hideExploreFeed=${app.hideExploreFeed}")
            builder.appendLine("  blockStories=${app.blockStories}")
            builder.appendLine("  blockPostComments=${app.blockPostComments}")
            builder.appendLine("  keepSearchFunctional=${app.keepSearchFunctional}")
            builder.appendLine("  preserveMessaging=${app.preserveMessaging}")
            builder.appendLine("  preserveNotifications=${app.preserveNotifications}")
            builder.appendLine("  preserveJobSearch=${app.preserveJobSearch}")
            builder.appendLine("  hideDistractingContent=${app.hideDistractingContent}")
            builder.appendLine("  preventEndlessScrolling=${app.preventEndlessScrolling}")
            builder.appendLine("  autoOpenDirectMessages=${app.autoOpenDirectMessages}")
            builder.appendLine("  allowReelsInDirectMessages=${app.allowReelsInDirectMessages}")
            builder.appendLine("  feedRedirect=${app.feedRedirect.name}")
            builder.appendLine("  detectorVerified=${app.detectorVerified}")
        }
    }
    builder.appendLine()

    builder.appendLine("== Verification overview ==")
    VerificationStatus.entries.forEach { status ->
        val apps_ = SupportedApp.entries.filter { it.verification == status }
        builder.appendLine("${status.name}: ${apps_.joinToString(", ") { it.displayName }.ifBlank { "none" }}")
    }
    builder.appendLine()
    builder.appendLine("End of report - no personal data is included.")

    return builder.toString()
}

private fun yesNo(value: Boolean): String = if (value) "yes" else "no"

private fun timestamp(millis: Long): String =
    SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", Locale.US).format(Date(millis))

package com.focusgate.presentation.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesomeMotion
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.ui.graphics.vector.ImageVector
import com.focusgate.R

/** Every route in the application. */
object Routes {
    const val HOME = "home"
    const val ANTI_REELS = "antireels"
    const val ANTI_SCROLL = "antiscroll"
    const val SETTINGS = "settings"

    // Settings sub screens
    const val SETTINGS_GENERAL = "settings/general"
    const val SETTINGS_PROTECTION = "settings/protection"
    const val SETTINGS_APP_RULES = "settings/app_rules"
    const val SETTINGS_WEBSITES = "settings/websites"
    const val SETTINGS_SECURITY = "settings/security"
    const val SETTINGS_TIPS = "settings/tips"
    const val SETTINGS_TROUBLESHOOTING = "settings/troubleshooting"
    const val SETTINGS_SHARING = "settings/sharing"
    const val SETTINGS_REVIEW = "settings/review"
    const val SETTINGS_SUPPORT = "settings/support"
}

/** The four main sections shown in the bottom navigation bar. */
enum class MainSection(
    val route: String,
    @StringRes val labelRes: Int,
    val icon: ImageVector,
) {
    HOME(Routes.HOME, R.string.nav_home, Icons.Filled.Home),
    ANTI_REELS(Routes.ANTI_REELS, R.string.nav_antireels, Icons.Filled.AutoAwesomeMotion),
    ANTI_SCROLL(Routes.ANTI_SCROLL, R.string.nav_antiscroll, Icons.Filled.Timeline),
    SETTINGS(Routes.SETTINGS, R.string.nav_settings, Icons.Filled.Settings),
}

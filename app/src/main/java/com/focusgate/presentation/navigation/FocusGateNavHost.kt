package com.focusgate.presentation.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.focusgate.presentation.antireels.AntiReelsScreen
import com.focusgate.presentation.antiscroll.AntiScrollScreen
import com.focusgate.presentation.home.HomeScreen
import com.focusgate.presentation.settings.SettingsAppRulesScreen
import com.focusgate.presentation.settings.SettingsGeneralScreen
import com.focusgate.presentation.settings.SettingsProtectionScreen
import com.focusgate.presentation.settings.SettingsReviewScreen
import com.focusgate.presentation.settings.SettingsScreen
import com.focusgate.presentation.settings.SettingsSecurityScreen
import com.focusgate.presentation.settings.SettingsSharingScreen
import com.focusgate.presentation.settings.SettingsSupportScreen
import com.focusgate.presentation.settings.SettingsTipsScreen
import com.focusgate.presentation.settings.SettingsTroubleshootingScreen
import com.focusgate.presentation.settings.SettingsWebsitesScreen

/**
 * The nested navigation graph.
 *
 * The four main sections are top level routes; every settings sub screen is nested below
 * the settings route so that the back button always returns to the settings overview.
 */
@Composable
fun FocusGateNavHost(
    navController: NavHostController,
    modifier: Modifier = Modifier,
) {
    NavHost(
        navController = navController,
        startDestination = Routes.HOME,
        modifier = modifier,
    ) {
        composable(Routes.HOME) {
            HomeScreen(
                onNavigateToAntiReels = { navController.navigate(Routes.ANTI_REELS) },
                onNavigateToAntiScroll = { navController.navigate(Routes.ANTI_SCROLL) },
                onNavigateToSettings = { navController.navigate(Routes.SETTINGS) },
                onNavigateToWebsites = { navController.navigate(Routes.SETTINGS_WEBSITES) },
            )
        }

        composable(Routes.ANTI_REELS) {
            AntiReelsScreen()
        }

        composable(Routes.ANTI_SCROLL) {
            AntiScrollScreen()
        }

        composable(Routes.SETTINGS) {
            SettingsScreen(onNavigate = { route -> navController.navigate(route) })
        }

        composable(Routes.SETTINGS_GENERAL) {
            SettingsGeneralScreen(onBack = { navController.popBackStack() })
        }

        composable(Routes.SETTINGS_PROTECTION) {
            SettingsProtectionScreen(onBack = { navController.popBackStack() })
        }

        composable(Routes.SETTINGS_APP_RULES) {
            SettingsAppRulesScreen(onBack = { navController.popBackStack() })
        }

        composable(Routes.SETTINGS_WEBSITES) {
            SettingsWebsitesScreen(onBack = { navController.popBackStack() })
        }

        composable(Routes.SETTINGS_SECURITY) {
            SettingsSecurityScreen(onBack = { navController.popBackStack() })
        }

        composable(Routes.SETTINGS_TIPS) {
            SettingsTipsScreen(onBack = { navController.popBackStack() })
        }

        composable(Routes.SETTINGS_TROUBLESHOOTING) {
            SettingsTroubleshootingScreen(onBack = { navController.popBackStack() })
        }

        composable(Routes.SETTINGS_SHARING) {
            SettingsSharingScreen(onBack = { navController.popBackStack() })
        }

        composable(Routes.SETTINGS_REVIEW) {
            SettingsReviewScreen(onBack = { navController.popBackStack() })
        }

        composable(Routes.SETTINGS_SUPPORT) {
            SettingsSupportScreen(onBack = { navController.popBackStack() })
        }
    }
}

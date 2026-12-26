package com.focusgate.presentation

import android.Manifest
import android.os.Build
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObjectNotFoundException
import androidx.test.uiautomator.Until
import com.focusgate.MainActivity
import com.focusgate.core.permission.PermissionChecker
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import javax.inject.Inject

/**
 * Instrumented UI test of the four main sections.
 *
 * The assertions run against the real accessibility tree of the running activity, so
 * they prove that the screens are really rendered - not that a composable exists.
 *
 * UiAutomator is used instead of the Compose test rule on purpose: the Compose test
 * framework of the Compose version this project builds with calls
 * `InputManager.getInstance()` reflectively, and that method no longer exists in
 * Android 16. The application itself is unaffected - only the test harness is.
 */
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class FocusGateUiTest {

    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @Inject
    lateinit var permissionChecker: PermissionChecker

    private lateinit var scenario: ActivityScenario<MainActivity>
    private lateinit var device: UiDevice

    @Before
    fun setUp() {
        hiltRule.inject()
        device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
        grantNotificationPermission()
        scenario = ActivityScenario.launch(MainActivity::class.java)
        device.wait(Until.hasObject(By.text("FocusGate")), LAUNCH_TIMEOUT)
    }

    /**
     * The application asks for the notification permission on its first start. That system
     * dialog would cover the whole window, and UiAutomator can only see the foreground
     * window - so the application under test would be invisible to the assertions.
     *
     * The permission is granted up-front instead, which keeps the test deterministic
     * without changing any application behaviour.
     */
    private fun grantNotificationPermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val targetPackage = instrumentation.targetContext.packageName
        try {
            instrumentation.uiAutomation.grantRuntimePermission(
                targetPackage,
                Manifest.permission.POST_NOTIFICATIONS,
            )
        } catch (error: SecurityException) {
            // The device does not allow the grant; the dialog is dismissed below instead.
        }
        dismissPermissionDialogIfPresent()
    }

    /** Closes a permission dialog that is still in the way, whichever way it was answered. */
    private fun dismissPermissionDialogIfPresent() {
        val allow = device.findObject(By.res("com.android.permissioncontroller", "permission_allow_button"))
        if (allow != null) {
            allow.click()
            return
        }
        val deny = device.findObject(By.res("com.android.permissioncontroller", "permission_deny_button"))
        deny?.click()
    }

    @Test
    fun theFourMainSectionsAreVisible() {
        assertTrue(device.wait(Until.hasObject(By.text("AntiReels")), LAUNCH_TIMEOUT))
        assertTrue(device.hasObject(By.text("AntiScroll")))
        assertTrue(device.hasObject(By.text("Home")))
    }

    @Test
    fun theDashboardShowsTheRealPermissionState() {
        // The dashboard has to report the state that is actually true on this device -
        // it must neither pretend that everything is fine nor claim a problem that does
        // not exist. The accessibility service can be switched on or off outside of the
        // test, so the expected label is derived from the live state.
        val expected = if (permissionChecker.isAccessibilityServiceEnabled()) {
            "Accessibility ready"
        } else {
            "Accessibility needed"
        }

        assertTrue(
            device.wait(Until.hasObject(By.text(expected)), LAUNCH_TIMEOUT),
        )
    }

    @Test
    fun openingAntiReelsShowsTheMasterSwitch() {
        device.findObject(By.text("AntiReels")).click()
        device.wait(Until.hasObject(By.text("Block Reels/Shorts")), LAUNCH_TIMEOUT)

        assertTrue(device.hasObject(By.text("Block Reels/Shorts")))
    }

    @Test
    fun theAntiReelsScreenShowsTheVerificationStatus() {
        device.findObject(By.text("AntiReels")).click()
        device.wait(Until.hasObject(By.text("Instagram")), LAUNCH_TIMEOUT)

        assertTrue(device.hasObject(By.text("Instagram")))
    }

    @Test
    fun openingAntiScrollShowsTheLimits() {
        device.findObject(By.text("AntiScroll")).click()
        device.wait(Until.hasObject(By.text("Limits")), LAUNCH_TIMEOUT)

        assertTrue(scrollUntilVisible("Limits"))
        assertTrue(scrollUntilVisible("Intervention intensity"))
    }

    @Test
    fun openingSettingsShowsTheSections() {
        device.findObject(By.text("Settings")).click()
        device.wait(Until.hasObject(By.text("General")), LAUNCH_TIMEOUT)

        assertTrue(device.hasObject(By.text("General")))
        assertTrue(device.hasObject(By.text("Protection")))
        assertTrue(device.hasObject(By.text("Security")))
    }

    /**
     * Makes sure a text is really on screen.
     *
     * The screens are `LazyColumn`s, so a section that is below the fold is not composed
     * at all and therefore not part of the accessibility tree. The list is scrolled until
     * the text appears - which proves that the section exists and can be reached by the
     * user, instead of only proving that it is the first thing on the screen.
     */
    private fun scrollUntilVisible(text: String): Boolean {
        val target = By.text(text)
        if (device.hasObject(target)) return true

        repeat(MAX_SCROLL_STEPS) {
            val scrollable = device.findObject(By.scrollable(true)) ?: return false
            try {
                scrollable.scroll(Direction.DOWN, SCROLL_PERCENT)
            } catch (error: UiObjectNotFoundException) {
                // The list was recomposed while scrolling - simply look again.
            }
            if (device.hasObject(target)) return true
        }
        return device.hasObject(target)
    }

    private companion object {
        const val LAUNCH_TIMEOUT = 10_000L
        const val MAX_SCROLL_STEPS = 12
        const val SCROLL_PERCENT = 0.5f
    }
}

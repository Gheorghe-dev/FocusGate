# Troubleshooting

## App & Blocking Issues

### Blocking is not happening in apps or browsers

1. Open **Home** or **Settings → Troubleshooting**.
2. Check that **Protection on**, **Service active**, and **Accessibility ready** are all green.
3. If **Accessibility needed** is shown, tap **Enable** and turn on **FocusGate protection**.
4. If the toggle is greyed out on Android 13+ (*"Restricted setting"*):
   - Open **Android Settings → Apps → FocusGate → ⋮ → Allow restricted settings**.
   - Return to Accessibility settings and enable **FocusGate protection**.

### The accessibility service keeps turning off

Android OEM battery savers aggressively stop accessibility services.

- Open **Settings → Troubleshooting → Battery optimisation** and exclude FocusGate (set to **Unrestricted**).
- On Samsung, Xiaomi, OnePlus, Huawei, or Oppo devices, also disable auto-sleep / app killing for FocusGate in vendor battery settings.

### A website is blocked, but no card appears

- Check that **Display over other apps** (`SYSTEM_ALERT_WINDOW`) is granted in **Settings → Troubleshooting**.
- Ensure **Show overlay when something is blocked** is enabled in **Settings → Protection**.
- Remember that FocusGate reads the URL bar exposed by supported browsers; private/incognito modes or in-app browsers that hide the URL bar cannot be intercepted.

### Screen time shows `0m` / "No usage recorded yet"

- Grant **Usage access** (`PACKAGE_USAGE_STATS`) via **Home** or **Settings → Troubleshooting**.
- Usage sync runs periodically via WorkManager; give it a moment after granting permission.

### "App not installed as package conflicts with an existing package"

Your phone has an existing `com.focusgate` installation signed with a different key (for example, an older build with a different keystore). Export your rules if needed (**Settings → Application rules → Export configuration**), uninstall the old app, then install the new signed release APK.

## Developer & Build Issues

### `No production signing key is configured`

`:app:assembleRelease` and `:app:bundleRelease` refuse to fall back to the debug key. Either run `pwsh -File tools/setup-release-signing.ps1`, configure `keystore.properties` / `FOCUSGATE_*` env vars, or opt in explicitly for a throwaway local build with `-PallowDebugSigning=true`.

### Stale Gradle file watcher (`resource mipmap/... not found`)

Run with `--no-watch-fs` or `--rerun-tasks`.

### Lint task file lock (`lintAnalyzeRelease` / `lintAnalyzeReleaseUnitTest`)

`app/build.gradle.kts` orders these with `mustRunAfter`. If a daemon still holds a jar lock, run `.\gradlew.bat --stop`.

### Emulator / ADB quirks

- `adb install -r` and `am force-stop` reset `enabled_accessibility_services` asynchronously. Always re-enable the service *afterward* and confirm with `adb shell dumpsys accessibility`.
- The usage-access app-op name is `android:get_usage_stats` (not `android:usage_stats`).
- If `connectedDebugAndroidTest` reports `INSTALL_FAILED_DUPLICATE_PACKAGE` after a cancelled run, reboot the emulator (`adb reboot`) to clear the pending install session.

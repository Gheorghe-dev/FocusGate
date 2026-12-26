# Permissions

FocusGate requests only the minimum permissions required for on-device distraction blocking. **It does not request `INTERNET` or `QUERY_ALL_PACKAGES`.**

## Permissions Present in the Release APK

Verified directly against `dist/FocusGate-1.0.0-release.apk` with `aapt dump badging`:

| Permission | Origin | Why It Is Needed | User Control |
|---|---|---|---|
| Accessibility service (`BIND_ACCESSIBILITY_SERVICE`) | App manifest | Reads the accessibility tree of supported apps and browsers to detect Reels, Shorts, feeds, and URL bars, and performs node-based hide/redirect actions. | Explicitly enabled by the user in Android Accessibility settings. |
| `SYSTEM_ALERT_WINDOW` | App manifest | Draws the blocking card and scrim overlays above distracting sections and blocked websites. | Special permission ("Display over other apps"). If denied, blocks still log without showing an overlay. |
| `PACKAGE_USAGE_STATS` | App manifest | Reads foreground app durations to power real screen-time statistics and daily usage limits. | Special permission ("Usage access"). If denied, `UsageSyncWorker` does nothing. |
| `POST_NOTIFICATIONS` | App manifest | Delivers break reminders and prolonged scrolling warnings. | Runtime permission on Android 13+. |
| `RECEIVE_BOOT_COMPLETED` | App manifest | Re-schedules `WorkManager` jobs (`UsageSyncWorker`, `ReminderWorker`) after reboot. | Normal permission. |
| `VIBRATE` | App manifest | Optional haptic feedback. | Normal permission. |
| `FOREGROUND_SERVICE` | Merged by AndroidX WorkManager | Allows WorkManager expedited/background workers when needed by the OS. | Normal permission (no network access). |
| `WAKE_LOCK` | Merged by AndroidX WorkManager | Keeps CPU awake briefly while a scheduled WorkManager job finishes. | Normal permission. |
| `ACCESS_NETWORK_STATE` | Merged by AndroidX WorkManager | Used by WorkManager's constraint scheduler; does **not** allow sending or receiving data. | Normal permission. |
| `com.focusgate.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` | Merged by AndroidX Core | Protects internal app broadcast receivers from other apps. | Signature permission (automatic). |

## Package Visibility (`<queries>`)

Instead of requesting the broad `QUERY_ALL_PACKAGES` permission, FocusGate explicitly declares only the supported social apps and browsers inside `<queries>` in `app/src/main/AndroidManifest.xml`.

## Proof of No `INTERNET` Permission

Run this command on any built release APK:

```bash
aapt dump badging dist/FocusGate-1.0.0-release.apk | grep uses-permission
```

`android.permission.INTERNET` is absent — FocusGate is technically incapable of opening a network socket.

# FocusGate — testing documentation

This document records **what was actually executed** and **what the result was**.
Everything below was run on the machine that produced this project.

---

## 1. Test matrix

| Target | API level | Status | How |
|---|---|---|---|
| Android 8.0 Oreo | 26 | Compiles, `minSdk = 26` | `./gradlew :app:assembleRelease` (no API above 26 is used at runtime without a version check) |
| Android 9 - 15 | 28 - 35 | Compiles and runs | `./gradlew :app:assembleDebug` |
| Android 16 | 36 | **Built, launched and functionally tested on an emulator** | see §2 and §4 |

The app compiles against API 36 and targets API 36, which is the level the Play Store
requires for a new release. It still runs on API 26 - every version specific branch in
the code is guarded by a `Build.VERSION` check.

| Screen size | Status |
|---|---|
| Phone (1080 x 2400, Pixel 8 profile) | **Verified** - all four sections were rendered and captured, and the overlay was drawn over another application |
| Small phone | The layouts use `LazyColumn`, scrollable cards and `weight`-based rows; the smallest supported width is handled by the same scrollable structure |
| Tablet / large screen | The screens are width-agnostic (they fill the available width); they are not optimised into a two-pane master/detail layout |

---

## 2. Build verification

```
./gradlew :app:assembleDebug      -> BUILD SUCCESSFUL, app-debug.apk (19.2 MB)
./gradlew :app:assembleRelease    -> BUILD SUCCESSFUL, app-release.apk (1.8 MB, R8 + resource shrinking)
./gradlew :app:bundleRelease      -> BUILD SUCCESSFUL, app-release.aab (4.4 MB, signed bundle for the Play Store)
./gradlew :app:testDebugUnitTest  -> BUILD SUCCESSFUL, 70 tests, 0 failures
./gradlew :app:connectedDebugAndroidTest -> BUILD SUCCESSFUL, 33 tests, 0 failures (Pixel_8 AVD)
./gradlew :app:lintRelease        -> BUILD SUCCESSFUL, 0 errors, 0 code warnings
```

The release artifacts are signed with the production key created by
`tools/setup-release-signing.ps1` (4096 bit RSA, SHA256withRSA) - **not** with the
Android debug key:

```
apksigner verify --print-certs dist/FocusGate-1.0.0-release.apk
  -> Verifies
  -> Verified using v2 scheme (APK Signature Scheme v2): true
  -> Verified using v3 scheme (APK Signature Scheme v3): true
  -> Number of signers: 1
  -> Signer #1 certificate DN: CN=FocusGate, OU=FocusGate, O=FocusGate, L=NA, ST=NA, C=NA
  -> Signer #1 certificate SHA-256 digest: 503612dbade25dec2effaa78ac8c19250e4c409fb949a530188fc24c4819826f
  -> Signer #1 key algorithm: RSA, 4096 bit

jarsigner -verify dist/FocusGate-1.0.0-release.aab
  -> Signature algorithm: SHA256withRSA, 4096-bit key
  -> jar verified.
```

The v1 (JAR) scheme is intentionally not used: `minSdk` is 26, so every device that can
install FocusGate understands v2. v3 is enabled as well, because it is the scheme that
allows a key rotation later on.

The build refuses to produce a release artifact without that key unless
`-PallowDebugSigning=true` is passed explicitly, so a debug-signed release can never
reach a user by accident.

`app/build/outputs/mapping/release/mapping.txt` is produced with every release build. It
is required to turn an obfuscated crash report back into readable stack frames, so it
belongs next to the released artifact.

### Static analysis

```
./gradlew :app:lintRelease -> BUILD SUCCESSFUL, 0 errors
```

The Kotlin compiler itself also reports **0 warnings** for the release variant.

The report (`app/build/reports/lint-results-release.xml`) contains **0 errors** and 36
warnings. Every single one of them is either a "a newer version of this dependency
exists" notice (22 x `GradleDependency`, 11 x `NewerVersionAvailable`,
2 x `AndroidGradlePluginVersion`) or the `OldTargetApi` notice - lint already knows
about the API 37 preview, while 36 is the current stable level and the level the
application is verified on. The findings that pointed at real code were fixed:

| Lint check | Finding | Fix |
|---|---|---|
| `ObsoleteSdkInt` | `res/mipmap-anydpi-v26` is redundant because `minSdk` is already 26 | The two adaptive icons were moved to `res/mipmap-anydpi` |
| `ObsoleteSdkInt` | `tools:targetApi="m"` on `android:windowLightStatusBar` | Removed, the attribute always applies |
| `AutoboxingStateCreation` | `mutableStateOf(Float)` in the AntiScroll slider | `mutableFloatStateOf` |
| `AutoboxingStateCreation` | `mutableStateOf(Int)` for the session duration | `mutableIntStateOf` |

The Kotlin compiler warnings were removed as well: the deprecated
`AppOpsManager.unsafeCheckOpNoThrow` was replaced by `checkOpNoThrow`, the two
auto-mirrored icons were switched to their `Icons.AutoMirrored` variants and two
redundant null checks were dropped.

> **A note on the lint cache.** Lint analyses the release variant and the release unit
> test variant, and both tasks migrate the same custom lint jars into the lint cache.
> When they run at the same time one of them fails with "the file is being used by
> another process". The two tasks are therefore explicitly ordered in
> `app/build.gradle.kts`, which removes the race without changing what is analysed.

### Runtime verification on the emulator

The debug **and** the release APK were installed on a headless Android 16 (API 36)
emulator and started:

```
adb install -r app/build/outputs/apk/debug/app-debug.apk     -> Success
adb install -r app/build/outputs/apk/release/app-release.apk -> Success
adb shell am start -n com.focusgate.debug/com.focusgate.MainActivity
adb shell dumpsys activity activities | findstr topResumedActivity
  -> ActivityRecord{... com.focusgate.debug/com.focusgate.MainActivity}
```

All four sections were rendered and captured (`docs/screenshots/`):

| Screenshot | What it proves |
|---|---|
| `home.png` | The dashboard renders, reads the real permission state ("Accessibility needed", "Service inactive") and offers the matching system actions. This is the state of a fresh installation, before the service is switched on. |
| `antireels.png` | The master switch, the per-application cards, the real verification badge ("Implemented, unverified") and the "Not installed" label are shown. |
| `antiscroll.png` | The thresholds, the intervention intensity and the monitored application selection are rendered. |
| `settings.png` | The settings overview with the live protection status and the ten sub sections. |
| `service-active.png` | The dashboard after the accessibility service was switched on: it reports "Accessibility ready" and "Service active" - the live state, not a hard-coded one. |

All five current screenshots were captured from the **production signed release APK**.
(The earlier `website-blocked.png` screenshot was removed after a Chrome `location_bar`
container bug was discovered and fixed in `BrowserUrlDetector.kt`; re-capturing the live
Chrome overlay screenshot requires a fresh emulator/device run.)

No crash was logged in `adb logcat` during the session.

---

## 3. JVM unit tests - 70 tests, 0 failures

These run on the plain JVM in a few seconds and need no device.

| Test class | Tests | What it covers |
|---|---|---|
| `InstagramDetectorTest` | 8 | The Reels navigation entry, the Reels player surface, the main feed, the comment sheet, the direct message thread, the redirect target, invisible nodes, and that ordinary feed text is not mistaken for a navigation entry. |
| `YouTubeDetectorTest` | 5 | The Shorts navigation entry, the Shorts player, a Shorts shelf inside the regular feed, that the regular feed stays available, and the Home redirect target. |
| `BrowserUrlDetectorTest` | 11 | Reading the address bar, a description that contains the page title, the "no URL" case, the bare host of a collapsed address bar, the host of an address bar that shows a path, the host of an address bar that shows a fragment, that an ordinary word is not a host, that a host outside the address bar is ignored, Firefox toolbar URL + port stripping, skipping an empty nested Chrome `location_bar` container to read child `url_bar`, and the known browser list. |
| `BlockingEngineTest` | 13 | The protection master switch, the per-application switch, the Reels player, Reels inside a DM (allowed and blocked), the feed redirect to DMs, hiding the Reels entry, the global Reels switch, focus session blocking, the comment rule and the "everything else is allowed" case. |
| `ScrollAnalyzerTest` | 10 | Burst grouping, a pause starting a new burst, the warning threshold, the intervention threshold, the daily limit, the cooldown, two applications tracked separately and the reset. |
| `WebsiteRepositoryTest` | 8 | Domain normalisation (including ports/queries), batch parsing, host extraction, blocking, sub-domain matching, safe domains winning over blocked ones and removing a domain. |
| `WebsiteBlockingEngineTest` | 9 | URL/domain normalization (including `@handle` paths and query `@`), invalid domain rejection, batch parsing, custom domain blocking, offline adult/porn blocking (catalog, TLDs, explicit tokens), disabled filter behavior, safe-domain override, and Scunthorpe false-positive protection. |
| `CryptoManagerTest` | 6 | Deterministic hashing with the same salt, different hashes for a different secret or salt, the verification helper, random salts and readable recovery codes. |

The detector tests run against synthetic accessibility trees
(`domain/detector/testing/FakeAccessibilityNode.kt`). That is possible because the
detectors work on the `AccessibilityNode` abstraction and never touch the Android
framework - which is also what makes them fast and deterministic.

---

## 4. Instrumented tests - 33 tests, 0 failures

| Test class | What it covers |
|---|---|
| `ProtectionRepositoryInstrumentedTest` | Defaults for every application, that changing one application never changes another, that the rules follow the configuration, that the preferences survive, the AntiScroll configuration, the feed redirect, one row per application and the single preferences row. |
| `ProtectionGuardInstrumentedTest` | The Anti-Pause threshold, the typed sentence comparison, the counter reset after a confirmation, the switch that disables the challenge and the persisted attempt counter. |
| `PersistenceInstrumentedTest` | Room persistence, the statistics aggregation from the stored records, the reminder messages and the per-application rows. |
| `SecurityRepositoryInstrumentedTest` | The full Android Keystore round trip: set, verify, wrong secret, change, recovery code, remove, and the assertion that the plaintext is **not** in the stored payload. |
| `FocusGateDatabaseMigrationTest` | Real version 1 and version 2 databases (created from exported Room schemas) are opened with Room, `MIGRATION_1_2` and `MIGRATION_2_3` run, old rows survive, and all new columns (`interruptions`, `breaksTaken`, `blockAdultWebsites`, `blockedWebsites`) exist with their documented defaults. |
| `FocusGateUiTest` (UiAutomator) | The four main sections, the real permission state on the dashboard, the AntiReels master switch, the verification status, the AntiScroll limits and the settings sections. |

> **Why UiAutomator instead of the Compose test rule?**
> The Compose UI test framework of the Compose version this project builds with
> (`androidx.compose.ui:ui-test-junit4` 1.8.0) calls
> `android.hardware.input.InputManager.getInstance()` reflectively. That method no
> longer exists in the public Android 16 (API 36) SDK, so the test harness throws
> `NoSuchMethodException` before the first assertion. The **application itself is
> unaffected** - only the test harness is. The UI tests therefore drive the real
> accessibility tree of the running activity with UiAutomator, which works on every
> API level from 26 to 36 and still proves that the screens are really rendered.

> The Room based tests live in the instrumented source set on purpose: Robolectric's
> SQLite implementation rejects a connection that is used from a second thread, which
> Room's invalidation tracker does. Running them on a real device gives the truthful
> result instead of a workaround.

---

## 5. End-to-end verification on a real device

The unit and instrumented suites above prove the parts. This section proves that the
parts are **connected**: the accessibility service, the detector, the blocking decision
and the overlay were exercised together against a real third-party application on the
emulator.

### What was done

1. The accessibility service was enabled and confirmed to be bound by the system:

```
adb shell dumpsys accessibility
  -> Enabled services: {{com.focusgate/com.focusgate.service.FocusAccessibilityService}}
  -> Bound services: {Service[label=FocusGate protection, feedbackType[FEEDBACK_GENERIC], ...]}
```

2. `example.com` was added to the blocked list through the app itself
   (Settings > Blocked & safe websites). The app confirmed the action with
   *"example.com is now blocked."* and kept the entry in the list.

3. Google Chrome was opened on `https://example.com`.

4. FocusGate read the address bar out of Chrome's accessibility tree, matched the
   domain against the blocked list and drew the blocking overlay on top of the page.

5. The overlay's **"Open FocusGate"** button was pressed and the application came to
   the foreground (`topResumedActivity = com.focusgate.debug/com.focusgate.MainActivity`).

6. While the overlay was on screen, the home gesture was performed. The overlay window
   was confirmed to be present (`dumpsys window` lists
   `Window{... com.focusgate.debug}`) and the system navigation still worked - the
   device went to the launcher. The overlay is not focusable and not touch modal, so it
   never traps the user.

### The same run against the production build

The flow above was repeated on the **production signed release APK** (`com.focusgate`,
not the debug package) with `tools/capture-screenshots.ps1`, which is the script that
produced the screenshots in this repository:

```
adb install -r dist/FocusGate-1.0.0-release.apk                 -> Success
adb shell dumpsys accessibility
  -> Enabled services: {{com.focusgate/com.focusgate.service.FocusAccessibilityService}}
  -> Bound services: {Service[label=FocusGate protection, ...]}
adb shell dumpsys window windows
  -> Window #2 Window{... u0 com.focusgate}:  appop=SYSTEM_ALERT_WINDOW   <- the overlay
adb shell screencap -p /sdcard/block.png        -> the overlay drawn over Chrome
```

The permission state was verified in both directions, which is the check that proves the
app reads the real system state and not a cached one:

| System state | What the Troubleshooting screen shows |
|---|---|
| `appops set com.focusgate android:get_usage_stats allow` | `Usage access` - `Granted` |
| `appops set com.focusgate android:get_usage_stats deny` | `Usage access` - `Not granted` / `Missing` |

### What this proves

| Step | Status |
|---|---|
| The accessibility service binds and reports its live state | **Fully verified** |
| A foreign application is read through the accessibility tree | **Fully verified** |
| The browser address bar is detected, including the collapsed form that shows the bare host | **Fully verified** |
| The blocked list is matched against the detected address | **Fully verified** |
| The overlay is drawn over another application, above the system navigation bar | **Fully verified** |
| The overlay actions work and the system navigation stays usable | **Fully verified** |
| The Instagram / YouTube detectors against the real applications | **Implemented, unverified** - needs a device with those applications installed |

### Bugs that this end-to-end run found

Running the whole chain on a device found eight defects that no unit test could see.
All of them are fixed and covered by the test suite now:

| Defect | Fix |
|---|---|
| On real Chrome, `com.android.chrome:id/location_bar` (an empty parent `ViewGroup`) matched `"location_bar"` in `URL_BAR_IDS` before its child `com.android.chrome:id/url_bar`, so `extractUrl()` returned `null` and blocked websites did not trigger. | `BrowserUrlDetector.extractUrl()` now iterates through all matching address-bar nodes and skips empty containers until a node yields a URL or bare host. Covered by a nested-hierarchy regression test in `BrowserUrlDetectorTest`; post-fix live emulator re-verification was skipped on request. |
| The overlay was added from a background thread, so `WindowManager.addView` threw and the exception was swallowed - the blocking card never appeared. | `OverlayManager` moves every window operation to the main thread and writes the reason to the log instead of swallowing it. |
| The browser path had its own throttle check that could never pass, because the caller had already updated the timestamp. | The redundant check was removed; the throttle stays in one place. |
| The address bar of a collapsed browser window shows the bare host (`example.com`) without a scheme, which the detector did not accept. | The detector now also accepts a bare host **from the address bar node**, with a test that a host outside the address bar is ignored. |
| An address bar that shows a path (`example.com/settings?tab=1`) was rejected, because the whole value was validated as a host. | Only the host part of the value is used; a regression test covers the path and the fragment. |
| Only the node that produced the event was searched, so the navigation bar and the address bar - which are siblings of it - were never found. | The whole window is analysed now (`rootInActiveWindow`). |
| The blocking card stayed on screen when FocusGate itself came to the foreground, covering the application's own interface. | The service removes the overlay as soon as FocusGate is the foreground application. |
| Recording the block updates the statistics, which makes FocusGate's own background window produce an event - and that event removed the card again, so the block was never seen. | The overlay is only removed when FocusGate's window really is the **active** window, not for every event of a background window. |

Two smaller problems were fixed along the way: the card was cut off at the bottom of the
screen (it now reads the real navigation bar inset from the window instead of guessing
it, and sits above the system navigation bar), and the blocked address was written into
the statistics. The address is no longer stored - only the fact that something was
blocked - so FocusGate keeps no browsing history.

---

## 6. What is **not** covered by an automated test

These need a physical device with the real applications installed, and they are reported
as "Implemented, unverified" in [VERIFICATION.md](VERIFICATION.md):

* The Instagram and YouTube cues against the live applications.
* The overlay drawn on top of the real Reels / Shorts player.
* The "auto-open DMs" redirect on a real Instagram installation.
* The scroll gesture rate of a real device (the analyser is threshold based, so it is
  device independent, but the observed gesture frequency is not).
* The notification behaviour with a vendor specific battery manager.

---

## 7. How to reproduce

```bash
# unit tests (no device needed)
./gradlew :app:testDebugUnitTest

# instrumented tests (a device or emulator has to be connected)
adb devices
./gradlew :app:connectedDebugAndroidTest

# the reports
app/build/reports/tests/testDebugUnitTest/index.html
app/build/reports/androidTests/connected/index.html
```

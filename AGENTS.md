# AGENTS.md

FocusGate is a free, open-source Android digital-wellbeing app (Kotlin, Jetpack Compose, Material 3) that blocks the *distracting sections* of the apps you still want to use — Instagram Reels, YouTube Shorts, Facebook Reels, Reddit/LinkedIn feeds — while leaving DMs, search, notifications, profiles, subscriptions, playlists and job search alone. Everything runs on the device: no account, no server, no analytics, no ads, **no `INTERNET` permission**.

This file is the project memory. Read it before changing anything here.

---

## 1. Setup commands

Requirements: **JDK 21** (JDK 17+ works for the code, 21 is what is installed here), **Android SDK 36**, and the **PowerShell** shell on Windows.

```powershell
$env:JAVA_HOME = 'C:\Program Files\Android\openjdk\jdk-21.0.8'
Set-Location 'C:\Users\Alex\Desktop\FocusGate'
```

The SDK path comes from `local.properties` (`sdk.dir=C:\Users\Alex\AppData\Local\Android\Sdk`). It is gitignored and machine-local.

| Task | Command |
|---|---|
| Unit tests | `.\gradlew.bat :app:testDebugUnitTest` |
| Instrumented tests | `.\gradlew.bat :app:connectedDebugAndroidTest` (device/emulator required) |
| Debug APK | `.\gradlew.bat :app:assembleDebug` |
| Release APK | `.\gradlew.bat :app:assembleRelease` |
| Play bundle | `.\gradlew.bat :app:bundleRelease` |
| Static analysis | `.\gradlew.bat :app:lintRelease` |
| Everything at once | `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease :app:bundleRelease :app:lintRelease :app:connectedDebugAndroidTest` |
| Package `dist/` | `pwsh -File tools/package-release.ps1` |
| Refresh screenshots | `pwsh -File tools/capture-screenshots.ps1` |
| Create the signing key | `pwsh -File tools/setup-release-signing.ps1` (once) |

**Always run the full verification line before declaring work done.** Current baseline: **58 unit tests, 32 instrumented tests, 0 lint errors, 0 Kotlin warnings.**

`lint { abortOnError = false }` is set on purpose, so lint findings never break a build — you have to read `app/build/reports/lint-results-release.xml` yourself. The remaining 36 warnings are all dependency-currency notices plus `OldTargetApi` (lint knows about the API 37 preview; 36 is current stable).

### Toolchain

AGP 8.13.0 · Gradle 8.14.3 · Kotlin 2.1.20 · KSP 2.1.20-2.0.1 · Hilt 2.56.1 · Room 2.7.1 · Compose BOM 2025.04.01 · Navigation 2.9.0 · WorkManager 2.10.1 · DataStore 1.1.4 · kotlinx-serialization 1.8.1 · minSdk 26 / compileSdk 36 / **targetSdk 36** · JVM target 17.

All versions live in `gradle/libs.versions.toml`. Bump them there, never inline.

---

## 2. Project layout

```
FocusGate/
├── app/                        the only Gradle module
│   ├── src/main/java/com/focusgate/
│   │   ├── core/               framework-independent building blocks
│   │   │   ├── model/          domain models (SupportedApp, AppConfiguration, BlockDecision, …)
│   │   │   ├── permission/     runtime permission checks
│   │   │   ├── state/          live state of the accessibility service
│   │   │   └── time/           injectable clock (TimeProvider / FakeTimeProvider)
│   │   ├── data/               everything that touches storage
│   │   │   ├── local/db/       Room database, entities, DAOs, migrations
│   │   │   ├── local/prefs/    DataStore (UI prefs, encrypted credential blob)
│   │   │   ├── repository/     the single entry point for every piece of state
│   │   │   └── security/       Android Keystore backed credential hashing
│   │   ├── domain/             the rules
│   │   │   ├── detector/       modular detectors + per-application specs
│   │   │   ├── blocking/       the blocking engine
│   │   │   ├── challenge/      the Anti-Pause typed-confirmation guard
│   │   │   └── scroll/         the scrolling analyser
│   │   ├── service/            the parts that run outside the UI
│   │   │   ├── overlay/        the overlay system
│   │   │   ├── notification/   channels and notifications
│   │   │   └── work/           WorkManager jobs, boot receiver
│   │   ├── presentation/       Compose + Material 3
│   │   │   ├── components/     shared rows, cards, status chips
│   │   │   ├── navigation/     the nested navigation graph
│   │   │   ├── theme/          Material 3 colour scheme and typography
│   │   │   └── home/ antireels/ antiscroll/ settings/
│   │   ├── di/AppModule.kt     Hilt wiring
│   │   ├── FocusGateApp.kt     Application class
│   │   └── MainActivity.kt     single activity, applies the theme once
│   ├── src/test/               JVM unit tests (JUnit4 + Robolectric)
│   ├── src/androidTest/        instrumented tests (JUnit4 + UiAutomator + Room testing)
│   └── schemas/                exported Room schemas (app/schemas/<database class>/)
├── docs/API_CONTRACT.md        the contract between the layers — read before adding API
├── docs/TESTING.md             what was actually tested, and how
├── docs/VERIFICATION.md        the honest status of every single feature
├── docs/screenshots/           the screenshots in the README
├── tools/                      PowerShell helper scripts (see §1)
└── gradle/libs.versions.toml   the version catalog
```

---

## 3. Architecture rules

**Dependency direction:** `presentation → domain ← data`, `service → domain + data`.

`domain/` must **not** import `android.*` (only the free `NodeBounds` abstraction). That is what makes the detectors and the blocking engine plain Kotlin and unit testable without a device. If you need Android behaviour in `domain/`, model it behind an interface instead.

`docs/API_CONTRACT.md` is the binding contract between the layers. Extend it in the same change that introduces the API.

### The detection pipeline

```
AccessibilityEvent → FocusAccessibilityService → AndroidAccessibilityNode
   → DetectorRegistry → <App>Detector → Detection
   → BlockingEngine → BlockDecision
   → OverlayManager (card) / scrim (hide) / navigate (redirect)
```

* A **spec** (`domain/detector/spec/<App>Spec.kt`) holds the resource ids, content descriptions and text labels that identify the interesting sections.
* A **detector** (`domain/detector/apps/<App>Detector.kt`) turns a node tree into a `Detection` (sections visible, tabs available, selected section, flags, matched nodes).
* `SpecDrivenDetector` is the generic implementation most detectors reuse.
* The **blocking engine** is the *only* thing that turns a detection into a decision, and it never sees a node tree. Policy (what the user configured) stays strictly separate from application knowledge (how Instagram looks today).

**To support a new app:** add it to `core/model/SupportedApp.kt`, write `spec/<App>Spec.kt` + `apps/<App>Detector.kt`, register it in `DetectorRegistry`, add the package to the `<queries>` block in `AndroidManifest.xml` (never `QUERY_ALL_PACKAGES`), and add a unit test.

**Detection never uses screen coordinates.** Nodes are found by resource id, content description, visible text and structural cues; the resulting node is then clicked or covered.

---

## 4. House rules for every screen

1. **Real data only.** Never hard-code statistics, counters, application lists or status values — everything comes from a repository flow.
2. **Every switch changes real persisted state** through the matching repository method.
3. Every screen handles loading, empty and error states.
4. Use `hiltViewModel()` from `androidx.hilt.navigation.compose` inside the screen.
5. Screen ViewModels live next to their screen, annotated `@HiltViewModel` with an `@Inject constructor`.
6. Do not create files outside the directory you were assigned.
7. Only use APIs that exist in `docs/API_CONTRACT.md` or in the AndroidX libraries listed in `gradle/libs.versions.toml`.
8. Material 3 components only (`Scaffold`, `TopAppBar`, `Card`, `Switch`, `Slider`, `TextField`, `OutlinedTextField`, `AlertDialog`, `FilterChip`, `AssistChip`, `LinearProgressIndicator`). The theme is applied **once** in `MainActivity` — screens must not wrap themselves in it.
9. User-facing strings live in `res/values/strings.xml`; navigation labels are `@StringRes` in `MainSection`.
10. The palette is the muted mint/sand/slate scheme in `presentation/theme/Color.kt`. Do not introduce the default saturated Material look.

---

## 5. The verification-status rule

**A feature is never presented as working before it has actually been exercised against the real application.**

`core/model/SupportedApp.kt` owns the truth via `VerificationStatus`, and the same wording appears in the UI, the README and `docs/VERIFICATION.md`:

| Status | Meaning |
|---|---|
| `FULLY_VERIFIED` | Tested and confirmed to work on a real device |
| `IMPLEMENTED_UNVERIFIED` | Complete, but the cues are not confirmed against the live app |
| `ANDROID_LIMITED` | As far as Android allows; the OS imposes documented limits |
| `REQUIRES_APP_SPECIFIC_WORK` | The rules are not finished yet |
| `NOT_IMPLEMENTED` | No detector exists |

Right now **Instagram, YouTube, Facebook and Reddit are `IMPLEMENTED_UNVERIFIED`**. To promote one:

1. Install the app on a physical device.
2. `adb shell uiautomator dump /sdcard/window.xml`
3. Compare the resource ids and content descriptions with `domain/detector/spec/<App>Spec.kt`.
4. Mark the matching cues `verified = true`.
5. Change the entry in `SupportedApp.kt` to `VerificationStatus.FULLY_VERIFIED`.
6. Enable the accessibility service, open the section, confirm the overlay appears.

Never soften this wording to make the app look more finished than it is.

---

## 6. Testing

* **Unit tests** — `app/src/test/`, JUnit4 + Robolectric. Detectors run against synthetic trees via `domain/detector/testing/FakeAccessibilityNode.kt`, which is why they are fast and deterministic.
* **Instrumented tests** — `app/src/androidTest/`, JUnit4 + UiAutomator + Room testing + Hilt testing.
* **UI tests use UiAutomator, not the Compose test rule.** Compose UI test 1.8.0 calls `InputManager.getInstance()` reflectively; that method is gone from the public API 36 SDK, so the harness throws `NoSuchMethodException` before the first assertion. The app itself is unaffected. Drive the real accessibility tree with UiAutomator instead.
* **Room tests live in `androidTest` on purpose.** Robolectric's SQLite rejects a connection used from a second thread, which Room's invalidation tracker does. A real device gives the truthful result instead of a workaround.
* **Add a test for every new behaviour.** The existing `*Test.kt` files in the same package are the pattern.
* The Room migration test needs the exported schemas inside the instrumentation APK — that is what `sourceSets { getByName("androidTest") { assets.srcDir("$projectDir/schemas") } }` in `app/build.gradle.kts` is for. Do not remove it.

### Emulator and adb gotchas (learned the hard way — read before automating)

* `adb install -r` **resets the accessibility service asynchronously.** Re-issue the `settings put` *after* the install and **verify** with `dumpsys accessibility`.
* `am force-stop <pkg>` also resets `enabled_accessibility_services` to `null` and `accessibility_enabled` to `0`, and that reset lands *late*. Enable the service **after** the force-stop, wait, then verify.
* `settings put secure enabled_accessibility_services ""` fails with "Bad arguments". Use `settings delete secure enabled_accessibility_services`.
* The usage-access app-op string is `android:get_usage_stats`, **not** `android:usage_stats`.
* Chrome's collapsed omnibox node is `com.android.chrome:id/url_bar`; `contentDescription` is `null` and `text` is `"example.com/<path>"`.
* A cold browser start needs several seconds before the address bar exists and the overlay is drawn — poll for the overlay window instead of guessing a delay.

---

## 7. Bugs that are easy to reintroduce

These were found by real end-to-end testing. Each one is documented in `docs/TESTING.md §5`.

1. **All window operations must run on the main thread.** `WindowManager.addView` from a background thread throws, and the failure was silently swallowed — the card simply never appeared.
2. **Do not double-throttle the browser path.** The caller had already updated the timestamp, so the path's own throttle could never pass.
3. **A bare host is only accepted from the address-bar node.** A collapsed omnibox shows `example.com` with no scheme; accepting a bare host from anywhere else produces false positives.
4. **Strip path, query and fragment** before comparing a host (`example.com/settings?tab=1` → `example.com`).
5. **Analyse `rootInActiveWindow`, not only `event.source`.** `event.source` is a subtree and misses most of the page.
6. **The overlay is removed only when FocusGate's window really is the active window** (`rootInActiveWindow?.packageName == packageName`). Recording the block updates the statistics, which makes FocusGate's own background window emit an accessibility event — treating that as "foreground" made every block invisible.
7. **Never persist the intercepted URL.** It is used to decide and then discarded; only "something was blocked" is written to the statistics. Storing it would break the app's own privacy promise.

Also, do not reintroduce: `android.util.Base64`; `sequence {}` with a local suspend `emit`; `LocalDateTime.toInstant(ZoneOffset)`; `FocusGateCard` wrapping content in a `Box`; `Set-Content -Encoding`; `Remove-Item`; `gradle.taskGraph.whenReady { graph -> }` in the Kotlin DSL; the internal `navigation_bar_height` resource; `ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`.

---

## 8. Releasing and signing

```powershell
pwsh -File tools/setup-release-signing.ps1   # once: 4096-bit RSA key + random password
.\gradlew.bat :app:assembleRelease :app:bundleRelease
pwsh -File tools/package-release.ps1         # → dist/ with APK, AAB, mapping, SHA256SUMS.txt
```

* `focusgate-release.jks` and `keystore.properties` live in the project root and are **gitignored**. They are the app's identity — back them up, or a published app can never be updated again.
* **A release build never falls back to the debug key silently.** `packageRelease` and `signReleaseBundle` throw unless a production key exists; `-PallowDebugSigning=true` is the explicit opt-in for throwaway local builds.
* Signing uses **v2 + v3** (v1 is unnecessary at minSdk 26; v3 enables a future key rotation). Current certificate: `CN=FocusGate`, SHA-256 `503612dbade25dec2effaa78ac8c19250e4c409fb949a530188fc24c4819826f`.
* The **R8 mapping file** (`app/build/outputs/mapping/release/mapping.txt`) is a release artifact — without it a published crash report cannot be de-obfuscated. `package-release.ps1` copies it into `dist/` automatically.
* `dist/` is gitignored.
* The release build is **targetSdk 36** because the Play Store requires the current API level.

Verify before shipping:

```powershell
& "$env:ANDROID_HOME\build-tools\36.0.0\apksigner.bat" verify --print-certs dist\FocusGate-1.0.0-release.apk
& "$env:JAVA_HOME\bin\jarsigner.exe" -verify -verbose:summary dist\FocusGate-1.0.0-release.aab
```

---

## 9. Security and privacy rules

These are product promises, not preferences. Breaking one breaks the app's reason to exist.

* **No `INTERNET` permission.** The app cannot open a network connection. Verify against the shipped APK, not just the source: `aapt dump badging dist\FocusGate-1.0.0-release.apk | findstr uses-permission`.
* No analytics, no crash reporting, no ad SDK, no third-party service.
* The database and the preferences are excluded from the Android backup (`res/xml/data_extraction_rules.xml`).
* The PIN is never stored — only a salted PBKDF2 hash inside an Android Keystore encrypted blob (`data/security/CryptoManager.kt`).
* **No browsing history.** The intercepted address decides and is discarded.
* The diagnostics export contains technical information only — never a message, a typed URL or account data.
* Use the `<queries>` block in the manifest for the supported packages instead of `QUERY_ALL_PACKAGES`.
* Battery optimisation exemption is requested by opening the system list, **not** via `ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` (Play policy).

---

## 10. Room and migrations

* Database version is **2**; the exported schemas live in `app/schemas/com.focusgate.data.local.db.FocusGateDatabase/` (`1.json` and `2.json` are both committed).
* **Any schema change requires a migration + a migration test.** `FocusGateDatabaseMigrationTest` creates a real version 1 database from the exported schema, opens it with Room and asserts that the old rows survive and the new columns have their documented defaults.
* `room.schemaLocation` is set through KSP args in `app/build.gradle.kts`. If the exported schema is missing, temporarily downgrade the database version, build, and restore the version — never hand-write the JSON.
* Room DAOs are `suspend` functions; in instrumented tests call them through `runBlocking`.

---

## 11. Environment gotchas on this machine

* **Deletions go through the top-level `rm -- "<path>"` command**, which routes to the recoverable trash. `Remove-Item` is forbidden. It only works as a *single* top-level command — appending `;` statements after it fails with "Windows recoverable-delete plan requires the targets-only trash marker".
* Do not combine `Set-Location` with file writes in one command ("write/delete targets cannot be verified safely after a command working directory change"). Use absolute paths in write commands instead.
* **Gradle's file watcher goes stale** when files are created outside Gradle. Symptom: `AAPT: error: resource mipmap/… not found` for a file that plainly exists. Fix: `.\gradlew.bat --no-watch-fs` or `--rerun-tasks`.
* **Lint task race:** `lintAnalyzeRelease` and `lintAnalyzeReleaseUnitTest` migrate the same jars into the lint cache; running them concurrently fails with "the file is being used by another process". They are ordered in `app/build.gradle.kts` (`mustRunAfter`) — keep that ordering.
* Gradle daemon locks can block `clean` (a lint daemon holds a migrated jar). `.\gradlew.bat --stop` releases them.

---

## 12. Where the truth lives

| Question | File |
|---|---|
| What can I call? Which signature? | `docs/API_CONTRACT.md` |
| What was actually tested? | `docs/TESTING.md` |
| What works, and what does not? | `docs/VERIFICATION.md` |
| How do I install it? | `README.md` |
| What do I need to know before coding? | this file |

**When behaviour changes, update the docs in the same change.** A feature that is not in `docs/VERIFICATION.md` does not exist for the purposes of this project.

---

## 13. Version control

The project is **not yet a git repository**. Initialise it with `git init`, commit the current state as the baseline, and from then on:

* Branch from `main`; never push to it directly.
* Conventional commits: `feat:`, `fix:`, `docs:`, `refactor:`, `test:`, `build:`.
* Keep `AGENTS.md` in the repository — it *is* the agent-facing project definition.
* Never commit `*.jks`, `keystore.properties`, `local.properties` or `dist/`.

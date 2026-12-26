# FocusGate — Project Memory

Last updated: 2026-12-15

## 1. Product & Non-Negotiable Privacy Promises

FocusGate is a 100% on-device, open-source Android digital-wellbeing app (Kotlin, Jetpack Compose, Material 3, `minSdk = 26`, `compileSdk = 36`, `targetSdk = 36`) that blocks distracting app sections (Reels, Shorts, feeds, comments, explore) and websites inside supported browsers while leaving useful surfaces (DMs, search, notifications, subscriptions, playlists, job search) intact.

- **No `INTERNET` permission** — never add it; verify against the built release APK with `aapt dump badging`.
- **No browsing history persisted** — visited URLs and hosts are evaluated in RAM and discarded immediately; only aggregate block counts/reasons (`BlockKind.WEBSITE`, `"Blocked website"` / `"Adult website blocked"`) are recorded.
- **No `QUERY_ALL_PACKAGES`** — supported apps and browsers are declared explicitly under `<queries>` in `app/src/main/AndroidManifest.xml`.
- **Honest verification status** — never mark an app detector `FULLY_VERIFIED` in `SupportedApp.kt` or `docs/VERIFICATION.md` until verified on a real device/emulator (`Instagram`, `YouTube`, `Facebook`, `Reddit` are currently `IMPLEMENTED_UNVERIFIED`).

---

## 2. Architecture & Key Modules

Dependency direction: `presentation -> domain <- data`, `service -> domain + data`.  
**Rule:** `domain/` must never import `android.*` (only `NodeBounds` / `AccessibilityNode` abstractions).

- **App Blocking Pipeline**:
  `AccessibilityEvent` → `FocusAccessibilityService` → `AndroidAccessibilityNode` → `DetectorRegistry` → `<App>Detector` (`SpecDrivenDetector` + `spec/<App>Spec.kt`) → `BlockingEngine` → `BlockDecision` → `OverlayManager` (card/scrim) or accessibility `performClick` / `GLOBAL_ACTION_BACK` / `GLOBAL_ACTION_HOME`.
- **Website & Porn/Adult Blocking (`domain/website/`)**:
  - `WebsiteUrlNormalizer`: pure-Kotlin domain/URL normalization (strips schemes, `www.`, `:port`, `/path`, `?query`, `#fragment`), host/TLD validation, subdomain matching (`host == domain || host.endsWith(".$domain")`), and batch parsing (`parseBatch`).
  - `AdultWebsiteCatalog`: 100% offline catalog of adult/porn domains, adult TLDs (`.xxx`, `.porn`, `.sex`, `.adult`), and unambiguous host/path tokens with Scunthorpe false-positive guards (`essex.ac.uk`, `sussex.ac.uk`, `classic.com`, `therapist.com`, etc.).
  - `WebsiteBlockingEngine`: precedence is **Safe websites (allowlist) > Custom blocked websites > Offline adult filter**.
  - `BrowserUrlDetector`: reads visible URL bars across supported Android browsers (Chrome/Beta/Dev/Canary, Firefox/Fenix/Focus, Brave, Edge, Opera/GX/Mini, Samsung Internet, DuckDuckGo, Vivaldi, Kiwi, Yandex, Via, Tor, UC), stripping `:port` from bare hosts.
  - `FocusAccessibilityService`: caches `blockedDomains` and `safeDomains` reactively in memory, deduplicates overlays per `WEBSITE:<category>:<package>:<host>`, clears stale overlays when leaving a blocked page or switching apps, and supports `autoRedirect` (`GLOBAL_ACTION_BACK`).
- **Security & Anti-Pause**:
  - `CryptoManager` / `SecurityRepository`: salted PBKDF2 hash stored inside an Android Keystore AES-GCM blob; recovery code verified via `verifyRecoveryCode`.
  - `PinVerificationDialog` (`presentation/components/PinVerificationDialog.kt`): enforces `requireAuthToDisableProtection` (Home protection toggle), `requireAuthForCriticalSettings` (turning off adult filter, removing blocked domains, adding safe domains), and credential removal in `SettingsSecurityScreen`.
  - `ProtectionGuard` / `ChallengeDialog`: Anti-Pause typed confirmation after configurable threshold attempts.

---

## 3. Room Database & Migrations

- Database: `FocusGateDatabase` (`VERSION = 3`, `NAME = "focusgate.db"`), exported schemas in `app/schemas/com.focusgate.data.local.db.FocusGateDatabase/` (`1.json`, `2.json`, `3.json`).
- `MIGRATION_1_2`: adds `focus_session.interruptions` and `daily_statistics.breaksTaken`.
- `MIGRATION_2_3`: adds `user_preferences.blockAdultWebsites` (`INTEGER NOT NULL DEFAULT 0`) and `daily_statistics.blockedWebsites` (`INTEGER NOT NULL DEFAULT 0`).
- Covered by `FocusGateDatabaseMigrationTest` (`androidTest`). Any future schema change requires a `Migration`, exported schema JSON, and migration test.

---

## 4. UI Design System (`presentation/`)

- **Palette & Typography** (`presentation/theme/`): Muted mint / sand / slate flat Material 3 design (`Color.kt`, `Type.kt`, `Theme.kt`). Light mode uses white cards (`#FFFFFF`) on soft mint (`#F3F8F6`); Dark mode uses slate cards (`#151E1B`) on `#0C1210`. Theme-aware Light/Dark semantic status tokens ensure `>= 4.5:1` contrast in both modes.
- **Shared Components** (`FocusGateComponents.kt`):
  - `FocusGateCard` & `StatTile`: flat `20.dp`/`18.dp` rounded cards with `1.dp` hairline `outlineVariant` borders (`0.dp` elevation), tonal icon badges.
  - `StatusChip`: theme-aware pill using `background.luminance() < 0.5f` with `BorderStroke` and single-line ellipsis.
  - `NavigationRow` & `SettingsRow`: `48.dp`+ / `52.dp`+ touch targets; `NavigationRow` has a `36.dp` tonal icon badge and trailing chevron.
  - Flat `TopAppBar` and bottom `NavigationBar` (`FocusGateApp.kt`, `SettingsCommon.kt`) separated by subtle `1.dp` hairline dividers.
- **Navigation & Screens**:
  - `HomeScreen`: Hero Protection card, 2×3 Bento stats grid (`Screen time`, `Blocked websites`, `Blocked Reels`, `Blocked Shorts`, `Scroll stops`, `Breaks taken`), Website & adult blocking card, Focus session card, compact Protected apps summary (top 4 + `"Manage all N apps"`), Today's app usage, Breaks & scrolling, and Mindful reminder.
  - `SettingsWebsitesScreen`: Offline porn/adult filter switch, custom blocked website input (single or comma/newline batch) + quick-add chips, and safe website allowlist.
  - `SettingsConfigJson` / `SettingsAppRulesScreen`: JSON export/import includes apps, rules, `blockAdultWebsites`, `blockedWebsites`, and `safeWebsites`.

---

## 5. Toolchain, Verification & Key Docs

- **JDK**: `C:\Program Files\Android\openjdk\jdk-21.0.8` (`$env:JAVA_HOME`), Gradle 8.14.3, AGP 8.13.0, Kotlin 2.1.20.
- **Build & Test Command**:
  ```powershell
  $env:JAVA_HOME = 'C:\Program Files\Android\openjdk\jdk-21.0.8'
  .\gradlew.bat :app:testDebugUnitTest :app:compileDebugAndroidTestKotlin :app:assembleDebug :app:assembleRelease :app:bundleRelease :app:lintRelease
  ```
- **Current Verified Baseline**:
  - **68 JVM unit tests** passing (0 failures, 0 skipped), **0 Kotlin warnings**, **0 lint errors** (`app/build/reports/lint-results-release.xml` has only the 36 dependency/targetSdk notices).
  - **Release signing**: uses `keystore.properties` + `focusgate-release.jks` (gitignored); never commit keys or `local.properties` or `dist/`.
  - **Instrumented tests**: `:app:connectedDebugAndroidTest` (32 tests + v2→v3 migration test) requires a connected Android device/emulator.
- **Authoritative Docs** (keep updated with behavior changes):
  - `AGENTS.md` — repository rules, environment gotchas, adb caveats.
  - `docs/API_CONTRACT.md` — binding layer signatures.
  - `docs/VERIFICATION.md` — honest feature verification matrix.
  - `docs/TESTING.md` — executed test evidence and bug history.

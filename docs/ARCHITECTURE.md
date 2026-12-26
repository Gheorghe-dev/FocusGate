# Architecture

FocusGate uses Clean Architecture inside a single Gradle module (`:app`). Layers are separated by package boundaries and strict dependency rules.

## Dependency Direction

```
presentation  ──►  domain  ◄──  data
       ▲              ▲           ▲
       └─────── service ──────────┘
```

- **`core/`** — shared domain models (`SupportedApp`, `AppConfiguration`, `BlockDecision`, `AntiScrollConfig`, `DailyStatistics`, `FocusSession`), `PermissionChecker`, `FocusGateServiceState`, and injectable `TimeProvider`.
- **`domain/`** — pure business rules (**no `android.*` imports**). All detectors, blocking engines, website normalization/adult filtering, scrolling analyzer, and challenge logic live here and are unit tested on the JVM.
- **`data/`** — Room database (`FocusGateDatabase` v3), DAOs, entities, migrations, DataStore UI preferences, Keystore-backed `CryptoManager`, and `@Singleton` repositories.
- **`service/`** — `FocusAccessibilityService`, `AndroidAccessibilityNode` wrapper, `OverlayManager`, `Notifier`, and WorkManager workers (`UsageSyncWorker`, `ReminderWorker`, `BootReceiver`).
- **`presentation/`** — Jetpack Compose + Material 3 UI, Hilt `@HiltViewModel` ViewModels, shared components, theme tokens, and nested Navigation Compose graph.
- **`di/`** — `AppModule` providing Hilt bindings.

## App Blocking Pipeline

```
AccessibilityEvent
  │
  ▼
FocusAccessibilityService
  │  (throttles CONTENT_CHANGED to 250ms, reads rootInActiveWindow)
  ▼
AndroidAccessibilityNode
  │
  ▼
DetectorRegistry ──► <App>Detector (spec/<App>Spec.kt) ──► Detection
  │
  ▼
BlockingEngine.evaluate(app, detection, config, preferences, activeSession, now)
  │
  ▼
BlockDecision (allow / hide scrim / block card / redirect)
  │
  ├─► OverlayManager (main-thread WindowManager card & scrims)
  ├─► Accessibility node click / GLOBAL_ACTION_BACK / GLOBAL_ACTION_HOME
  └─► UsageRepository.recordBlock(...) + FocusGateServiceState.recordIntervention()
```

Policy (`BlockingEngine`) is strictly separate from application UI knowledge (`spec/<App>Spec.kt`). Detection never relies on screen coordinates.

## Website & Offline Adult Blocking Pipeline

When the foreground package is a known browser (`BrowserUrlDetector.isKnownBrowser`):

1. `BrowserUrlDetector.extractUrl(root)` inspects visible URL bar nodes (supporting full URLs and collapsed bare hosts, stripping `:port`, paths, queries, and fragments).
2. `FocusAccessibilityService` evaluates against **in-memory cached** `blockedDomains` and `safeDomains` sets via `WebsiteBlockingEngine`:
   - `WebsiteUrlNormalizer`: normalizes schemes, `www.`, `:port`, authority userinfo (`@` handled safely *after* stripping `/`, `?`, `#`), subdomains, and batch entries.
   - `AdultWebsiteCatalog`: curated offline domain list, adult TLDs (`.xxx`, `.porn`, `.sex`, `.adult`), and unambiguous host/path tokens with Scunthorpe false-positive protection.
   - **Precedence**: Safe list (allowlist) → Custom blocked domains → Offline adult filter.
3. Deduplication prevents repeated card redraws and duplicate stat writes (including when `showOverlayOnBlock` is disabled or overlay permission is missing).
4. State resets when switching apps, opening FocusGate as the active window, or navigating to an allowed URL.
5. **No URL or host is ever persisted** — only `BlockKind.WEBSITE` and a generic reason (`"Blocked website"` or `"Adult website blocked"`).

## Persistence

- **Room (`focusgate.db`, version 3)**:
  - `user_preferences`, `app_configuration`, `blocking_rule`, `focus_session`, `usage_record`, `scroll_event`, `block_event`, `daily_statistics`, `reminder_message`, `blocked_website`, `safe_website`, `protection_challenge`.
  - Migrations: `MIGRATION_1_2` (`focus_session.interruptions`, `daily_statistics.breaksTaken`) and `MIGRATION_2_3` (`user_preferences.blockAdultWebsites`, `daily_statistics.blockedWebsites`).
  - Exported schemas live in `app/schemas/com.focusgate.data.local.db.FocusGateDatabase/`.
- **DataStore (`UserPreferencesStore`)**: flat UI settings (theme mode, dynamic color, language, haptics, sound, notification toggle, onboarding, links).
- **Encrypted Credential Store (`CredentialStore` + `CryptoManager`)**: salted PBKDF2 hash encrypted with an Android Keystore AES-GCM key.

## Background Work

- `WorkScheduler` schedules periodic `UsageSyncWorker` (reads `UsageStatsManager` only if Usage access is granted) and `ReminderWorker` (synced with `remindersEnabled` and `reminderFrequencyMinutes`).
- `BootReceiver` reschedules workers after `BOOT_COMPLETED` and `MY_PACKAGE_REPLACED`.
- `FocusGateApp` configures WorkManager with `HiltWorkerFactory` (default initializer removed in `AndroidManifest.xml`).

See [`API_CONTRACT.md`](API_CONTRACT.md) for the exact public signatures across layers.

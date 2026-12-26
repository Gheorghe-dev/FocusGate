# FocusGate — internal API contract

This file is the contract between the core layers and the presentation layer.
Read it before writing any screen code. **Do not change any signature listed here** —
other screens and the core depend on them.

Package root: `com.focusgate`. All Kotlin files live under
`app/src/main/java/com/focusgate/`.

---

## 1. Domain models — `com.focusgate.core.model`

### `SupportedApp` (enum)
`INSTAGRAM, YOUTUBE, FACEBOOK, REDDIT, LINKEDIN, TIKTOK, SNAPCHAT, INSTAGRAM_LITE, FACEBOOK_LITE`

| property | type |
|---|---|
| `packageName` | `String` (e.g. `"com.instagram.android"`) |
| `displayName` | `String` |
| `verification` | `VerificationStatus` |
| `primaryDistraction` | `String` |

`SupportedApp.fromPackageName(packageName: String?): SupportedApp?`

### `VerificationStatus` (enum)
`FULLY_VERIFIED, IMPLEMENTED_UNVERIFIED, ANDROID_LIMITED, REQUIRES_APP_SPECIFIC_WORK, NOT_IMPLEMENTED`
— each has `label: String` and `description: String`.

### `ContentSection` (enum)
`REELS, SHORTS, SHORTS_SHELF, FOR_YOU, STORIES, HOME_FEED, EXPLORE_FEED, TRENDING, SUBREDDIT, POST_COMMENTS, MESSAGES, SEARCH, PROFILE, NOTIFICATIONS, SUBSCRIPTIONS, PLAYLISTS, CHANNELS, JOB_SEARCH`
— each has `label: String`.

### `AppConfiguration` (data class)
```kotlin
AppConfiguration(
    packageName: String,
    enabled: Boolean = true,
    hideReelsOnHome: Boolean = true,
    blockReelsPlayer: Boolean = true,
    blockShortsFeed: Boolean = true,
    hideShortsShelf: Boolean = true,
    blockMainFeed: Boolean = false,
    autoOpenDirectMessages: Boolean = false,
    allowReelsInDirectMessages: Boolean = true,
    feedRedirect: FeedRedirect = FeedRedirect.HOME,
    hideExploreFeed: Boolean = false,
    keepSearchFunctional: Boolean = true,
    blockPostComments: Boolean = false,
    blockStories: Boolean = false,
    hideDistractingContent: Boolean = false,
    preventEndlessScrolling: Boolean = false,
    preserveMessaging: Boolean = true,
    preserveJobSearch: Boolean = true,
    preserveNotifications: Boolean = true,
    detectorVersion: Int = 1,
    detectorVerified: Boolean = false,
    updatedAt: Long = 0L,
)
```
`FeedRedirect` = `HOME | PROFILE | MESSAGES` (each has `label`).
`AppConfiguration.defaultFor(app: SupportedApp): AppConfiguration`

### `AntiScrollConfig` (data class)
```kotlin
AntiScrollConfig(
    maxContinuousScrollMinutes: Int = 5,
    maxDailyUsageMinutes: Int = 120,
    breakIntervalMinutes: Int = 30,
    warningThresholdPercent: Int = 80,
    interventionIntensity: InterventionIntensity = InterventionIntensity.BALANCED,
    monitoredPackages: Set<String> = emptySet(),
    cooldownMinutes: Int = 15,
    prolongedScrollWarningMinutes: Int = 3,
    remindersEnabled: Boolean = true,
)
```
`InterventionIntensity` = `GENTLE | BALANCED | STRICT` (each has `label`, `description`).

### `FocusSession` (data class)
`id, startedAt, endedAt, plannedDurationMinutes, blockedPackages: Set<String>, status: FocusSessionStatus, interruptions, note`
`FocusSessionStatus` = `ACTIVE | COMPLETED | CANCELLED | INTERRUPTED`
Methods: `isActive(now: Long): Boolean`, `remainingMillis(now: Long): Long`, `progress(now: Long): Float`.

### `DailyStatistics` (data class)
`dateEpochDay, screenTimeMillis, blockedReels, blockedShorts, blockedWebsites, scrollInterruptions, breaksTaken, distinctApps`

### `AppUsage` (data class)
`packageName, dateEpochDay, foregroundMillis, scrollMillis, blockedCount`

### `BlockKind` (enum)
`REELS, SHORTS, FEED, EXPLORE, STORIES, COMMENTS, SCROLL, WEBSITE, APP, BREAK`

### `ThemeMode` (enum)
`SYSTEM, LIGHT, DARK` (each has `label`).

---

## 2. Repositories — `com.focusgate.data.repository`

All are `@Singleton` and injectable with Hilt.

### `ProtectionRepository`
```kotlin
val preferences: Flow<UserPreferencesEntity>
suspend fun currentPreferences(): UserPreferencesEntity
suspend fun updatePreferences(transform: (UserPreferencesEntity) -> UserPreferencesEntity)
suspend fun updateAntiScroll(transform: (AntiScrollConfig) -> AntiScrollConfig)
fun antiScrollConfig(): Flow<AntiScrollConfig>

val appConfigurations: Flow<List<AppConfiguration>>
fun appConfiguration(packageName: String): Flow<AppConfiguration?>
suspend fun currentAppConfiguration(packageName: String): AppConfiguration
suspend fun currentAppConfigurations(): List<AppConfiguration>
suspend fun currentAntiScrollConfig(): AntiScrollConfig
suspend fun currentRules(packageName: String): List<BlockingRuleEntity>
suspend fun updateAppConfiguration(packageName: String, transform: (AppConfiguration) -> AppConfiguration)
suspend fun ensureDefaults()

val blockingRules: Flow<List<BlockingRuleEntity>>
fun rulesForPackage(packageName: String): Flow<List<BlockingRuleEntity>>
suspend fun allRules(): List<BlockingRuleEntity>
suspend fun replaceAllRules(rules: List<BlockingRuleEntity>)
```

### `UsageRepository`
```kotlin
fun observeUsageForDay(day: Long): Flow<List<AppUsage>>
fun observeTodayUsage(): Flow<List<AppUsage>>
fun observeStatisticsForDay(day: Long): Flow<DailyStatistics>
fun observeTodayStatistics(): Flow<DailyStatistics>
fun observePersistedHistory(): Flow<List<DailyStatisticsEntity>>
suspend fun recordBlock(packageName: String, kind: BlockKind, reason: String)
suspend fun recordBreakTaken()
suspend fun addForegroundTime(packageName: String, millis: Long, day: Long = todayEpochDay())
suspend fun addScrollTime(packageName: String, millis: Long, day: Long = todayEpochDay())
suspend fun recordScrollEvent(packageName: String, timestamp: Long, burstDurationMillis: Long, gestureCount: Int, triggeredIntervention: Boolean)
suspend fun persistStatistics(day: Long = todayEpochDay())
suspend fun prune(keepDays: Int = 90)
companion object { fun todayEpochDay(): Long }
```

### `FocusRepository`
```kotlin
val sessions: Flow<List<FocusSession>>
val activeSession: Flow<FocusSession?>
suspend fun currentActiveSession(): FocusSession?
suspend fun startSession(durationMinutes: Int, blockedPackages: Set<String>, note: String = ""): FocusSession
suspend fun endSession(id: Long, status: FocusSessionStatus = FocusSessionStatus.COMPLETED)
suspend fun recordInterruption(id: Long)
suspend fun deleteSession(id: Long)
```

### `ReminderRepository`
```kotlin
val messages: Flow<List<ReminderMessageEntity>>
fun messagesForPackage(packageName: String): Flow<List<ReminderMessageEntity>>
suspend fun addMessage(text: String, packageName: String? = null, category: String = "CUSTOM")
suspend fun updateMessage(message: ReminderMessageEntity)
suspend fun setEnabled(message: ReminderMessageEntity, enabled: Boolean)
suspend fun deleteMessage(message: ReminderMessageEntity)
suspend fun ensureDefaults()
```

### `WebsiteRepository`
```kotlin
val blocked: Flow<List<BlockedWebsiteEntity>>
val safe: Flow<List<SafeWebsiteEntity>>
suspend fun addBlocked(domain: String)
suspend fun addBlockedBatch(rawInput: String): List<String>
suspend fun removeBlocked(domain: String)
suspend fun addSafe(domain: String)
suspend fun removeSafe(domain: String)
suspend fun isBlocked(url: String, blockAdultWebsites: Boolean = false): Boolean
suspend fun evaluate(url: String, blockAdultWebsites: Boolean = false): WebsiteBlockDecision
```

### `SecurityRepository`
```kotlin
val isEnabled: Flow<Boolean>
suspend fun hasCredential(): Boolean
suspend fun setCredential(secret: String): Result<String>   // Result carries the recovery code
suspend fun verify(secret: String): Boolean
suspend fun verifyRecoveryCode(code: String): Boolean
suspend fun changeCredential(oldSecret: String, newSecret: String): Result<String>
suspend fun clearCredential()
```

### `ChallengeRepository`
```kotlin
val unresolvedAttempts: Flow<Int>
suspend fun unresolvedCount(): Int
suspend fun registerAttempt(type: ChallengeType, threshold: Int, sentence: String, message: String, cooldownMillis: Long): ChallengeOutcome
suspend fun cooldownRemainingMillis(cooldownMillis: Long): Long
suspend fun resolveLatest()
suspend fun reset()
```
`ChallengeType` = `DISABLE_PROTECTION | PAUSE_SERVICE | END_FOCUS_SESSION` (in `com.focusgate.data.local.db.entity`).
`ChallengeOutcome` = `Allowed | ConfirmationRequired(attemptNumber, attemptsUntilConfirmation, sentence, message) | CooldownActive(remainingMillis)` (in `com.focusgate.data.repository`).

---

## 3. Flat preferences — `com.focusgate.data.local.prefs.UserPreferencesStore`

```kotlin
val preferences: Flow<UiPreferences>
suspend fun setThemeMode(mode: ThemeMode)
suspend fun setDynamicColor(enabled: Boolean)
suspend fun setLanguage(language: String)     // "system" | "en" | ...
suspend fun setHaptics(enabled: Boolean)
suspend fun setSound(enabled: Boolean)
suspend fun setNotifications(enabled: Boolean)
suspend fun setOnboardingCompleted(completed: Boolean)
suspend fun setReviewUrl(url: String)
suspend fun setFeedbackUrl(url: String)
suspend fun setSupportEmail(email: String)
```
`UiPreferences` fields: `themeMode, dynamicColor, language, hapticsEnabled, soundEnabled,
notificationsEnabled, onboardingCompleted, reviewUrl, feedbackUrl, supportEmail,
lastReminderAt, lastUsageSyncAt`.

---

## 4. Room entities — `com.focusgate.data.local.db.entity`

* `UserPreferencesEntity` — fields include `protectionEnabled`, `blockShortFormEnabled`,
  `antiPauseEnabled`, `antiPauseThreshold`, `antiPauseSentence`, `antiPauseMessage`,
  `antiPauseCooldownMinutes`, `maxContinuousScrollMinutes`, `maxDailyUsageMinutes`,
  `breakIntervalMinutes`, `warningThresholdPercent`, `interventionIntensity: String`,
  `cooldownMinutes`, `prolongedScrollWarningMinutes`, `monitoredPackages: Set<String>`,
  `remindersEnabled`, `reminderFrequencyMinutes`, `securityEnabled`,
  `requireAuthToDisableProtection`, `requireAuthForCriticalSettings`,
  `showOverlayOnBlock`, `autoRedirect`, `breakRemindersEnabled`, `blockAdultWebsites`.
* `AppConfigurationEntity`
* `BlockingRuleEntity` — `id, packageName, section, blocked, enabled, description, updatedAt`
* `FocusSessionEntity` — `id, startedAt, endedAt, plannedDurationMinutes, blockedPackages, status, interruptions, note`
* `UsageRecordEntity` — `id, packageName, dateEpochDay, foregroundMillis, scrollMillis, updatedAt`
* `ScrollEventEntity` — `id, packageName, timestamp, burstDurationMillis, gestureCount, triggeredIntervention`
* `BlockEventEntity` — `id, packageName, kind, timestamp, reason`
* `DailyStatisticsEntity` — `dateEpochDay, screenTimeMillis, blockedReels, blockedShorts, blockedWebsites, scrollInterruptions, breaksTaken, distinctApps, updatedAt`
* `ReminderMessageEntity` — `id, text, enabled, packageName, custom, category, createdAt, lastShownAt, timesShown`
* `BlockedWebsiteEntity` — `id, domain, addedAt`
* `SafeWebsiteEntity` — `id, domain, addedAt`
* `ProtectionChallengeEntity` — `id, type, timestamp, resolved, attemptNumber, blockedByCooldown`

---

## 5. Permissions and service state

### `com.focusgate.core.permission.PermissionChecker`
```kotlin
fun isAccessibilityServiceEnabled(): Boolean
fun isOverlayPermissionGranted(): Boolean
fun isUsageAccessGranted(): Boolean
fun isNotificationPermissionGranted(): Boolean
fun isIgnoringBatteryOptimisations(): Boolean
fun isBackgroundRestricted(): Boolean
fun accessibilitySettingsIntent(): Intent
fun overlaySettingsIntent(): Intent
fun usageAccessSettingsIntent(): Intent
fun notificationSettingsIntent(): Intent
fun batteryOptimisationIntent(): Intent
fun appDetailsIntent(): Intent
fun requestIgnoreBatteryOptimisationIntent(): Intent?
```

### `com.focusgate.core.state.FocusGateServiceState`
```kotlin
val state: StateFlow<ServiceState>   // connected, foregroundPackage, lastEventAt, protectionEnabled, interventionCount
```

---

## 6. Shared UI components — `com.focusgate.presentation.components`

All are `@Composable`. Use them instead of inventing new row styles.

```kotlin
enum class StatusTone { ACTIVE, WARNING, DANGER, NEUTRAL, INFO }

@Composable fun StatusChip(text: String, tone: StatusTone, modifier: Modifier = Modifier, icon: ImageVector? = null)
@Composable fun SectionHeader(title: String, modifier: Modifier = Modifier, subtitle: String? = null, trailing: (@Composable () -> Unit)? = null)
@Composable fun FocusGateCard(modifier: Modifier = Modifier, content: @Composable () -> Unit)
@Composable fun SettingsRow(title: String, modifier: Modifier = Modifier, description: String? = null, enabled: Boolean = true, onClick: (() -> Unit)? = null, trailing: (@Composable () -> Unit)? = null)
@Composable fun SwitchRow(title: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit, modifier: Modifier = Modifier, description: String? = null, enabled: Boolean = true)
@Composable fun NavigationRow(title: String, modifier: Modifier = Modifier, subtitle: String? = null, icon: ImageVector? = null, enabled: Boolean = true, onClick: () -> Unit)
@Composable fun StatTile(label: String, value: String, modifier: Modifier = Modifier, icon: ImageVector? = null, accent: Color? = null)
@Composable fun VerificationBadge(status: VerificationStatus, modifier: Modifier = Modifier)
@Composable fun PermissionCard(title: String, description: String, granted: Boolean, modifier: Modifier = Modifier, actionLabel: String? = null, onAction: (() -> Unit)? = null)
@Composable fun LoadingState(modifier: Modifier = Modifier, label: String = "Loading...")
@Composable fun EmptyState(title: String, message: String, modifier: Modifier = Modifier, icon: ImageVector = Icons.Filled.Info, actionLabel: String? = null, onAction: (() -> Unit)? = null)
@Composable fun ErrorState(message: String, modifier: Modifier = Modifier, onRetry: (() -> Unit)? = null)
@Composable fun InfoBanner(text: String, modifier: Modifier = Modifier, icon: ImageVector = Icons.Filled.HelpOutline, actionLabel: String? = null, onAction: (() -> Unit)? = null)
@Composable fun LockIcon(modifier: Modifier = Modifier)
@Composable fun PinVerificationDialog(title: String, message: String, error: String?, onConfirm: (String) -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier)
```

---

## 6b. Website blocking domain — `com.focusgate.domain.website`

* `WebsiteUrlNormalizer`: `normalizeDomain(input: String): String`, `extractHost(url: String): String?`, `matchesDomain(host: String, domain: String): Boolean`, `parseBatch(raw: String): List<String>`.
* `AdultWebsiteCatalog`: `domainCount: Int`, `isAdult(url: String, host: String): Boolean`.
* `WebsiteBlockingEngine`: `evaluate(url: String, customBlockedDomains: Set<String>, safeDomains: Set<String>, blockAdultWebsites: Boolean): WebsiteBlockDecision`.
* `WebsiteBlockCategory`: `CUSTOM | ADULT`.
* `WebsiteBlockDecision`: `Allowed | Blocked(category: WebsiteBlockCategory)`.

Modifier helper: `Modifier.fgClickable(onClick: () -> Unit)` in the same package.

---

## 7. Theme — `com.focusgate.presentation.theme`

`FocusGateTheme(themeMode: ThemeMode = ThemeMode.DARK, dynamicColor: Boolean = false, content: @Composable () -> Unit)`
is applied once in `MainActivity`. Screens must **not** wrap themselves in a theme.

Material 3 components only: `Scaffold`, `TopAppBar`, `Card`, `Switch`, `Slider`,
`TextField`, `OutlinedTextField`, `AlertDialog`, `FilterChip`, `AssistChip`, `LinearProgressIndicator`.
Icons come from `androidx.compose.material.icons.filled.*` (material-icons-extended is on the classpath).

---

## 8. House rules for every screen

1. **Real data only.** Never hard-code statistics, counters, application lists or status
   values. Everything comes from a repository flow.
2. **Every switch changes real persisted state** through the matching repository method.
3. Every screen must handle loading, empty and error states.
4. Use `hiltViewModel()` from `androidx.hilt.navigation.compose` inside the screen.
5. Screen-specific ViewModels live in the same package as the screen and are annotated
   `@HiltViewModel` with an `@Inject constructor`.
6. Do not create files outside the directory you were assigned.
7. Keep the code compiling: only use APIs that exist in this document or in the AndroidX
   libraries listed in `gradle/libs.versions.toml`.

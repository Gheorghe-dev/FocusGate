# Configuration

FocusGate runs fully offline and requires no server URL, API key, or cloud credentials.

## Local Build & Signing Configuration

| File / Variable | Purpose | Committed to Git? |
|---|---|---|
| `local.properties` (`sdk.dir`) | Android SDK path for Gradle | **No** (gitignored) |
| `keystore.properties` | Local release signing credentials (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`) | **No** (gitignored) |
| `keystore.properties.example` | Safe template showing the expected keys | Yes |
| `.env.example` | Safe template for environment variables (`ANDROID_HOME`, `FOCUSGATE_*`) | Yes |

### Environment Variables (CI / Shell)

| Variable | Description |
|---|---|
| `ANDROID_HOME` | Path to the Android SDK |
| `FOCUSGATE_STORE_FILE` | Path to the release keystore (default: `focusgate-release.jks`) |
| `FOCUSGATE_STORE_PASSWORD` | Password for the release keystore |
| `FOCUSGATE_KEY_ALIAS` | Alias inside the keystore (default: `focusgate`) |
| `FOCUSGATE_KEY_PASSWORD` | Password for the key alias |

## In-App Storage Split

- **Room (`focusgate.db`, v3)**: transactional blocking state — global preferences (`protectionEnabled`, `blockShortFormEnabled`, `blockAdultWebsites`, Anti-Pause settings, AntiScroll thresholds, security flags), per-app configurations, rules, blocked/safe websites, focus sessions, reminders, usage records, and daily statistics.
- **DataStore (`UserPreferencesStore`)**: UI preferences — theme mode (`SYSTEM`, `LIGHT`, `DARK`), dynamic color, language, haptics, sound, notifications flag, onboarding state, and optional review/feedback/support links.
- **Encrypted Credential Store**: optional PIN/password hash (salted PBKDF2 inside an Android Keystore AES-GCM blob).

## JSON Configuration Export / Import

Under **Settings → Application rules**, users can export and import a JSON document containing:

```json
{
  "apps": [
    {
      "packageName": "com.instagram.android",
      "enabled": true,
      "blockReelsPlayer": true,
      "feedRedirect": "HOME"
    }
  ],
  "rules": [
    { "packageName": "com.instagram.android", "section": "REELS", "blocked": true }
  ],
  "blockAdultWebsites": true,
  "blockedWebsites": ["reddit.com", "tiktok.com"],
  "safeWebsites": ["docs.reddit.com"]
}
```

Missing fields in an imported JSON preserve existing values instead of resetting them to defaults (`presentation/settings/SettingsConfigJson.kt`).

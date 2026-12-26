# Contributing to FocusGate

Thank you for your interest in contributing to FocusGate! Because FocusGate is a privacy-first digital-wellbeing app, every contribution should preserve its core promises: **100% on-device execution, zero `INTERNET` permission, zero browsing history persisted, and honest feature verification status.**

Before making changes, please read [`AGENTS.md`](AGENTS.md) and [`docs/API_CONTRACT.md`](docs/API_CONTRACT.md).

## Development Setup

1. Install **JDK 17+** (JDK 21 recommended) and the **Android SDK** (`compileSdk 36`, `targetSdk 36`, `minSdk 26`).
2. Create `local.properties` in the repository root pointing at your SDK:
   ```properties
   sdk.dir=/path/to/Android/Sdk
   ```
3. See [`docs/DEVELOPMENT_SETUP.md`](docs/DEVELOPMENT_SETUP.md) for full instructions.

## Architecture & House Rules

- **Dependency direction**: `presentation -> domain <- data`, `service -> domain + data`.
- **`domain/` must stay Android-free** — never import `android.*` inside `app/src/main/java/com/focusgate/domain/`. Use abstractions like `AccessibilityNode` and `NodeBounds`.
- **No `INTERNET` permission and no `QUERY_ALL_PACKAGES`** — declare supported apps/browsers explicitly under `<queries>` in `app/src/main/AndroidManifest.xml`.
- **No browsing history persisted** — visited URLs and hosts are evaluated in memory and discarded immediately.
- **No screen-coordinate detection** — match accessibility nodes by resource ID, content description, visible text, and structural cues.
- **Real data only in UI** — every screen reads from repository flows and uses Material 3 components with FocusGate's muted mint/sand/slate tokens.
- **Update docs with code** — keep `docs/API_CONTRACT.md`, `docs/VERIFICATION.md`, and `docs/TESTING.md` accurate in the same PR.

## Room Database Migrations

If you modify any Room `@Entity`:

1. Increment `FocusGateDatabase.VERSION`.
2. Add a `Migration` to `FocusGateDatabase.ALL_MIGRATIONS`.
3. Let KSP export the new schema JSON under `app/schemas/com.focusgate.data.local.db.FocusGateDatabase/`. Never hand-edit schema JSON files.
4. Add or update migration coverage in `app/src/androidTest/java/com/focusgate/data/local/db/FocusGateDatabaseMigrationTest.kt`.

## Promoting an App Detector to `FULLY_VERIFIED`

Never mark a detector `FULLY_VERIFIED` without testing against the live third-party application on a real device/emulator:

1. Dump the live tree with `adb shell uiautomator dump /sdcard/window.xml`.
2. Compare cues with `domain/detector/spec/<App>Spec.kt` and mark verified cues `verified = true`.
3. Update `SupportedApp.kt` to `VerificationStatus.FULLY_VERIFIED`.
4. Confirm the overlay/redirect works live with the accessibility service enabled.
5. Update `docs/VERIFICATION.md`.

## Branching & Commits

- Create a feature or fix branch from `main` (never commit directly to `main`).
- Use [Conventional Commits](https://www.conventionalcommits.org/): `feat:`, `fix:`, `docs:`, `refactor:`, `test:`, `build:`, `chore:`.

## Pull Request Checklist

Before opening a pull request, run:

```bash
./gradlew :app:testDebugUnitTest :app:compileDebugAndroidTestKotlin :app:assembleDebug :app:lintRelease
```

And if you have a device or emulator connected:

```bash
./gradlew :app:connectedDebugAndroidTest
```

Verify that:

- [ ] All unit tests pass (and new behavior has test coverage).
- [ ] `app/build/reports/lint-results-release.xml` has **0 errors**.
- [ ] No new Kotlin compiler warnings were introduced.
- [ ] No `INTERNET` permission was added to the merged manifest.
- [ ] No secrets, keystores, `local.properties`, or `dist/` artifacts are staged.

<div align="center">

<img src="docs/logo.svg" alt="FocusGate Logo" width="96" height="96" />

# FocusGate

**A free, open-source, 100% offline Android digital-wellbeing app.**

Block the *distracting sections* of apps (Reels, Shorts, feeds), custom websites, and adult/porn sites—while keeping DMs, search, notifications, subscriptions, playlists, and job search working.

[![CI](https://github.com/Gheorghe-dev/FocusGate/actions/workflows/ci.yml/badge.svg)](https://github.com/Gheorghe-dev/FocusGate/actions/workflows/ci.yml)
[![Latest Release](https://img.shields.io/github/v/release/Gheorghe-dev/FocusGate)](https://github.com/Gheorghe-dev/FocusGate/releases/latest)
![Android](https://img.shields.io/badge/Android-8.0%2B%20(API%2026--36)-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.1.20-7F52FF?logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)
![Offline](https://img.shields.io/badge/Network-No%20INTERNET%20Permission-0E6B5C)
![License](https://img.shields.io/badge/License-Apache%202.0-blue)

*No accounts · No servers · No ads · No analytics · Zero browsing history stored.*

</div>

---

## Table of Contents

1. [Download & Easy APK Installation](#download--easy-apk-installation)
2. [Screenshots](#screenshots)
3. [Main Features](#main-features)
4. [Supported Platforms & Compatibility](#supported-platforms--compatibility)
5. [System Requirements](#system-requirements)
6. [Development Environment Setup](#development-environment-setup)
7. [Build Instructions](#build-instructions)
8. [Testing](#testing)
9. [Configuration & Environment Variables](#configuration--environment-variables)
10. [Architecture Overview](#architecture-overview)
11. [Technology Stack](#technology-stack)
12. [Permissions Explained](#permissions-explained)
13. [Supported Apps & Honest Verification Status](#supported-apps--honest-verification-status)
14. [Known Limitations](#known-limitations)
15. [Troubleshooting & FAQ](#troubleshooting--faq)
16. [Documentation Index](#documentation-index)
17. [Contributing](#contributing)
18. [License & Acknowledgements](#license--acknowledgements)

---

## Download & Easy APK Installation

You do **not** need Android Studio to install FocusGate:

1. Open the repository's **[GitHub Releases](https://github.com/Gheorghe-dev/FocusGate/releases/latest)** page.
2. Download the latest **[`FocusGate-1.0.0-release.apk`](https://github.com/Gheorghe-dev/FocusGate/releases/download/v1.0.0/FocusGate-1.0.0-release.apk)** (and optional `SHA256SUMS.txt`).
3. Tap the downloaded APK from your browser or file manager.
4. If Android asks, tap **Settings** and enable **Allow from this source** for your browser or file manager.
5. Tap **Install**, then open **FocusGate**.

On first launch, enable **Accessibility service**, **Overlay permission**, and (optionally) **Usage access** directly from the **Home** screen cards.

- Full non-technical install, update, and Android 13+ *"Restricted setting"* guide: [`docs/INSTALLATION.md`](docs/INSTALLATION.md)
- Upgrading safely: install the newer release APK signed with the same key over the existing app — your rules, websites, PIN, and stats are preserved automatically.

### Safe Installation & Android Warnings Explained

FocusGate releases are signed with a **4096-bit RSA key (APK Signature Scheme v2 + v3)**, compiled as non-debuggable (`debuggable=false`), target **Android 16 (API 36)**, include **SHA-256 checksums** (`SHA256SUMS.txt`), and request **no `INTERNET` permission**.

Because the APK is sideloaded from GitHub rather than Google Play, Android shows its standard built-in prompts for any outside app:
- **"Install unknown apps"** — one-time toggle for your browser or file manager (you can turn it back off after installing).
- **Google Play Protect scan prompt** — normal for a new signing key not yet widely distributed on Google Play; verify the SHA-256 checksum and certificate fingerprint in [`docs/INSTALLATION.md`](docs/INSTALLATION.md) before proceeding.
- **Android 13+ "Restricted setting"** — required once before toggling Accessibility ON (**Settings → Apps → FocusGate → ⋮ → Allow restricted settings**).

See [`docs/INSTALLATION.md`](docs/INSTALLATION.md) and [`docs/SECURITY.md`](docs/SECURITY.md) for full verification details and certificate fingerprints.

---

## Screenshots

Captured from the signed release build on an Android emulator (`docs/screenshots/`):

| Home (fresh install) | AntiReels | AntiScroll |
|---|---|---|
| ![Home](docs/screenshots/home.png) | ![AntiReels](docs/screenshots/antireels.png) | ![AntiScroll](docs/screenshots/antiscroll.png) |

| Settings | Service active |
|---|---|
| ![Settings](docs/screenshots/settings.png) | ![Service active](docs/screenshots/service-active.png) |

---

## Main Features

| Feature | Description |
|---|---|
| **AntiReels (App Section Blocking)** | Master switch + collapsible per-app cards for Instagram, YouTube, Facebook, Reddit, and LinkedIn (plus unverified entries for TikTok, Snapchat, Instagram Lite, Facebook Lite). Blocks/hides Reels, Shorts, feeds, Explore, Stories, and comments while preserving useful surfaces. |
| **Custom Website Blocking** | Block any domain you enter inside supported Android browsers (supports single or comma/newline batch input, subdomain matching, `@handle` URL safety, quick-add chips, and safe-list allowlist override). |
| **Offline Porn & Adult Site Blocker** | 100% offline filter covering known adult domains, `.xxx`/`.porn`/`.sex`/`.adult` TLDs, and unambiguous explicit host/path tokens with Scunthorpe false-positive protection. Zero browsing history stored. |
| **AntiScroll** | Continuous-scrolling and daily usage limits, progressive-disclosure timing sliders, graded intervention intensity (`Gentle`, `Balanced`, `Strict`), monitored app selection, and break reminder notifications. |
| **Focus Sessions** | Timed app-locking sessions with live countdown, progress bar, interruption counter, and session history. |
| **Anti-Pause Protection** | After a configurable number of pause attempts, requires typing a confirmation sentence before disabling protection. |
| **PIN / Password Security** | Optional credential stored as a salted PBKDF2 hash inside an Android Keystore AES-GCM encrypted blob, with a one-time recovery code and PIN gates for critical actions. |
| **Real Statistics & Usage** | Screen time, total blocked, blocked Reels, blocked Shorts, blocked websites, scroll stops, breaks taken, and per-app foreground usage from Room v3. |
| **Config Export / Import** | JSON export/import covering app configs, rules, adult-filter toggle, blocked domains, and safe domains. |
| **Safe Diagnostics Export** | Technical report only — never contains URLs, reminder messages, PINs, or personal data. |

---

## Supported Platforms & Compatibility

- **Android**: 8.0 Oreo (**API 26**) through Android 16 (**API 36**) — `minSdk = 26`, `compileSdk = 36`, `targetSdk = 36`.
- **Form factors**: Phones (portrait/landscape), adaptable single-column layout on tablets.
- **Supported Browsers (URL-bar observation)**: Chrome (Stable/Beta/Dev/Canary), Firefox (Stable/Beta/Fenix/Focus), Brave (Stable/Beta/Nightly), Edge, Opera (Standard/Mini/GX), Samsung Internet (Stable/Beta), DuckDuckGo, Vivaldi, Kiwi, Yandex, Via, Tor Browser, and UC Browser.

---

## System Requirements

**For users:**
- Any Android 8.0+ device with ~20 MB free storage (release APK is ~1.8 MB).

**For developers:**
- JDK 17+ (**JDK 21** recommended and used in CI)
- Android SDK 36 & Build-Tools 36.0.0
- Optional: Android emulator or USB-debugging device for instrumented tests

---

## Development Environment Setup

```bash
git clone https://github.com/Gheorghe-dev/FocusGate.git
cd FocusGate

# Point Gradle to your Android SDK (or open the project in Android Studio)
echo "sdk.dir=/path/to/Android/Sdk" > local.properties
```

See [`docs/DEVELOPMENT_SETUP.md`](docs/DEVELOPMENT_SETUP.md) for Windows PowerShell setup and helper scripts.

---

## Build Instructions

```bash
./gradlew :app:assembleDebug              # Debug APK (com.focusgate.debug)
./gradlew :app:assembleRelease            # Signed, R8-minified release APK
./gradlew :app:bundleRelease              # Signed Play Store bundle (.aab)
./gradlew :app:lintRelease                # Static analysis
```

Release signing reads credentials from `keystore.properties` (gitignored), Gradle `-P` flags, or `FOCUSGATE_*` environment variables, and **fails closed** if no production key is configured (use `-PallowDebugSigning=true` only for throwaway local test builds).

See [`docs/ANDROID_BUILD.md`](docs/ANDROID_BUILD.md) and [`docs/RELEASE_PROCESS.md`](docs/RELEASE_PROCESS.md) for full signing, reproducibility, and GitHub Actions release instructions.

---

## Testing

```bash
./gradlew :app:testDebugUnitTest          # 70 JVM unit tests
./gradlew :app:compileDebugAndroidTestKotlin
./gradlew :app:connectedDebugAndroidTest  # 33 instrumented tests (device/emulator required)
./gradlew :app:lintRelease                # 0 errors
```

What is covered: URL normalization (including `@handle` paths and query `@`), offline adult filtering & Scunthorpe guards, website/safe-list precedence, Instagram/YouTube/browser detectors, blocking engine rules, scroll analyzer, Keystore crypto round-trip, Room v1→v3 & v2→v3 migrations, and UiAutomator end-to-end UI tests. See [`docs/TESTING.md`](docs/TESTING.md).

---

## Configuration & Environment Variables

See [`.env.example`](.env.example), [`keystore.properties.example`](keystore.properties.example), and [`docs/CONFIGURATION.md`](docs/CONFIGURATION.md). No cloud API keys or backend URLs exist.

---

## Architecture Overview

Clean Architecture inside a single Gradle module (`:app`) with strict inward dependencies:

`presentation -> domain <- data`, `service -> domain + data`.

- `core/` — domain models, `PermissionChecker`, live service state, injectable clock.
- `domain/` — **pure Kotlin (zero `android.*` imports)**: detectors, specs, `BlockingEngine`, `ScrollAnalyzer`, `ProtectionGuard`, and `domain/website/` (`WebsiteUrlNormalizer`, `AdultWebsiteCatalog`, `WebsiteBlockingEngine`).
- `data/` — Room database (`v3`), DataStore UI prefs, Keystore `CryptoManager`, repositories.
- `service/` — `FocusAccessibilityService`, `OverlayManager`, `Notifier`, WorkManager jobs.
- `presentation/` — Jetpack Compose + Material 3 UI, Hilt ViewModels, Navigation Compose.

See [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) and [`docs/API_CONTRACT.md`](docs/API_CONTRACT.md).

---

## Technology Stack

- **Language & Build**: Kotlin 2.1.20 · Gradle 8.14.3 · AGP 8.13.0 · KSP 2.1.20-2.0.1
- **UI**: Jetpack Compose (BOM 2025.04.01) · Material 3 · Navigation Compose 2.9.0
- **DI & Async**: Hilt 2.56.1 · Coroutines 1.10.2 · WorkManager 2.10.1
- **Storage & Serialization**: Room 2.7.1 · DataStore 1.1.4 · kotlinx-serialization 1.8.1
- **Testing**: JUnit 4 · Robolectric 4.14.1 · UiAutomator 2.3.0 · Room Testing · Hilt Testing

---

## Permissions Explained

FocusGate declares **no `INTERNET` permission** and **no `QUERY_ALL_PACKAGES` permission** (verified on the built release APK via `aapt dump badging`). Key user-authorized permissions:

- **Accessibility service** — detects distracted app sections & browser URL bars locally.
- **`SYSTEM_ALERT_WINDOW`** — draws the blocking overlay card/scrim.
- **`PACKAGE_USAGE_STATS`** — reads foreground app time for real statistics.
- **`POST_NOTIFICATIONS`** — optional break reminder notifications (Android 13+).

See [`docs/PERMISSIONS.md`](docs/PERMISSIONS.md) for the complete permission list including AndroidX-merged normal permissions.

---

## Supported Apps & Honest Verification Status

FocusGate never claims a detector works until tested against the live app on a device (`core/model/SupportedApp.kt`):

| App | Package | Status |
|---|---|---|
| Instagram, YouTube, Facebook, Reddit | see [`docs/VERIFICATION.md`](docs/VERIFICATION.md) | Implemented, unverified |
| LinkedIn, TikTok, Snapchat, Instagram Lite, Facebook Lite | see [`docs/VERIFICATION.md`](docs/VERIFICATION.md) | Needs app-specific work |
| Website & Adult Blocking | Known browsers | Android-limited (browser address-bar scope) |

---

## Known Limitations

- **Browser-only website blocking**: Android forbids ordinary apps from blocking domains system-wide without a VPN; private/incognito or in-app browsers that hide the URL bar cannot be intercepted.
- **No self-uninstall prevention**: Android reserves uninstall blocking for enterprise Device Owner / MDM devices.
- **Battery managers**: Aggressive vendor battery savers can kill the accessibility service (exclude FocusGate in **Settings → Troubleshooting**).
- **Third-party app UI changes**: Detector cues live in `domain/detector/spec/<App>Spec.kt` so updates stay localized.

---

## Troubleshooting & FAQ

- Troubleshooting guide: [`docs/TROUBLESHOOTING.md`](docs/TROUBLESHOOTING.md)
- Frequently asked questions: [`docs/FAQ.md`](docs/FAQ.md)
- Support guide: [`SUPPORT.md`](SUPPORT.md)

---

## Documentation Index

| File | Description |
|---|---|
| [`docs/INSTALLATION.md`](docs/INSTALLATION.md) | End-user APK install & upgrade guide |
| [`docs/ANDROID_BUILD.md`](docs/ANDROID_BUILD.md) | Gradle builds, signing & reproducibility |
| [`docs/RELEASE_PROCESS.md`](docs/RELEASE_PROCESS.md) | Keystore setup, secrets & tag releases |
| [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) | Layers, detection pipeline, Room & workers |
| [`docs/DEVELOPMENT_SETUP.md`](docs/DEVELOPMENT_SETUP.md) | Local dev setup & adding new app detectors |
| [`docs/CONFIGURATION.md`](docs/CONFIGURATION.md) | Env vars, storage split & JSON export/import |
| [`docs/PERMISSIONS.md`](docs/PERMISSIONS.md) | Complete permission audit & rationale |
| [`docs/SECURITY.md`](docs/SECURITY.md) | Security model, Play Protect & checksums |
| [`docs/TESTING.md`](docs/TESTING.md) | Actual executed test evidence & bug history |
| [`docs/VERIFICATION.md`](docs/VERIFICATION.md) | Honest feature-by-feature status matrix |
| [`docs/API_CONTRACT.md`](docs/API_CONTRACT.md) | Binding internal contracts between layers |
| [`docs/TROUBLESHOOTING.md`](docs/TROUBLESHOOTING.md) | Common user & build fixes |
| [`docs/FAQ.md`](docs/FAQ.md) | Frequently asked questions |
| [`AGENTS.md`](AGENTS.md) | Repository engineering memory & rules |

---

## Contributing

Contributions are welcome! Please read [`CONTRIBUTING.md`](CONTRIBUTING.md), [`CODE_OF_CONDUCT.md`](CODE_OF_CONDUCT.md), and [`SECURITY.md`](SECURITY.md) before opening a pull request.

---

## License & Acknowledgements

Licensed under the **Apache License 2.0** — see [`LICENSE`](LICENSE).

Built with [Kotlin](https://kotlinlang.org/), [Jetpack Compose](https://developer.android.com/compose), [Material 3](https://m3.material.io/), [Room](https://developer.android.com/training/data-storage/room), [Hilt](https://dagger.dev/hilt/), and [WorkManager](https://developer.android.com/topic/libraries/architecture/workmanager).

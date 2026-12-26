# Changelog

All notable changes to FocusGate are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [1.0.0] - 2026-12-19

### Added

- **Modular app blocking (AntiReels)** using Android Accessibility Service (`FocusAccessibilityService`) with per-app specs and detectors (`Instagram`, `YouTube`, `Facebook`, `Reddit`, `LinkedIn`, plus unverified stubs for `TikTok`, `Snapchat`, `Instagram Lite`, `Facebook Lite`).
- **Custom website blocking** inside supported Android browsers with domain/URL normalization (schemes, `www.`, `:port`, `/path`, `?query`, `#fragment`, `@handle` safety), subdomain matching, safe-list override precedence, batch domain entry (comma/semicolon/newline), and quick-add chips.
- **Offline porn & adult website blocking** (`AdultWebsiteCatalog` + `WebsiteBlockingEngine`) with curated adult domains, adult TLDs (`.xxx`, `.porn`, `.sex`, `.adult`), unambiguous host/path tokens, and Scunthorpe false-positive guards — 100% offline with zero browsing history stored.
- **Expanded browser detection** covering Chrome/Beta/Dev/Canary, Firefox/Beta/Fenix/Focus, Brave/Beta/Nightly, Edge, Opera/Mini/GX, Samsung Internet/Beta, DuckDuckGo, Vivaldi, Kiwi, Yandex, Via, Tor, and UC Browser.
- **AntiScroll** continuous-scrolling and daily usage limits, graded intervention intensity (`Gentle`, `Balanced`, `Strict`), break interval/warning/cooldown controls, monitored app selection, and break reminder notifications.
- **Focus sessions** with timed app locking, live countdown, progress bar, interruption tracking, and session history.
- **Anti-Pause protection** requiring a typed confirmation sentence after a configurable number of pause attempts, plus cooldown support.
- **Optional PIN/password security** backed by salted PBKDF2 hashing inside an Android Keystore AES-GCM encrypted blob, one-time recovery code, and `PinVerificationDialog` enforcement for disabling protection, critical website changes, turning off auth requirements, and removing credentials.
- **Real on-device statistics & usage tracking** (`Screen time`, `Total blocked`, `Blocked Reels`, `Blocked Shorts`, `Blocked websites`, `Scroll stops`, `Breaks taken`, per-app usage) backed by Room v3.
- **JSON configuration export/import** covering app rules, `blockAdultWebsites`, `blockedWebsites`, and `safeWebsites`.
- **Diagnostics report export** containing technical state only (no URLs, reminder text, or personal data).
- **Modern flat Material 3 UI** with muted mint/sand/slate palette, Light/Dark semantic status contrast pairs, hero status cards, bento stats grid, collapsible AntiReels app cards, progressive-disclosure AntiScroll limits, segmented intensity selector, and rounded settings forms.
- **Room migrations** (`1 → 2` and `2 → 3`) with exported schemas (`1.json`, `2.json`, `3.json`) and instrumented migration tests.
- **Release signing & packaging** (`tools/setup-release-signing.ps1`, `tools/package-release.ps1`, v2/v3 signing, fail-closed signing guard, R8 shrinking + mapping output, `SHA256SUMS.txt`).
- **GitHub repository setup & CI/CD** (`.github/workflows/ci.yml`, `.github/workflows/android-release.yml`, issue/PR templates, community files, and comprehensive `docs/`).

### Privacy & Security

- **Zero `INTERNET` permission** — verified directly against the built release APK via `aapt dump badging`.
- **Zero browsing history persisted** — intercepted URLs are evaluated in memory and immediately discarded.
- **Zero analytics, ads, crash reporting, or remote servers**.
- **Excluded from Android backups** via `res/xml/data_extraction_rules.xml`.
- **Omitted encrypted dependency metadata blocks** from release APK/AAB for cleaner, more reproducible artifacts.

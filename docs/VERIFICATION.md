# FocusGate — feature verification status

Every feature of FocusGate is listed here with an honest status. The classifications are
the ones required by the specification:

| Status | Meaning |
|---|---|
| **Fully verified** | Implemented, tested and confirmed to work as intended. |
| **Implemented, unverified** | Implemented and wired into the app, but the detection rules have not yet been confirmed against the live target application. |
| **Android-limited** | Implemented as far as Android permits; the operating system imposes a documented limit. |
| **Needs app-specific work** | The detection and blocking rules for this feature are not finished. |

Nothing in this document claims more than was actually tested. The test evidence is in
[TESTING.md](TESTING.md).

---

## 1. Core blocking

| Feature | Status | Evidence / limitation |
|---|---|---|
| Instagram Reels player blocked | Implemented, unverified | `InstagramSpec` + `InstagramDetector` + `BlockingEngine`. The detection rules are unit tested against synthetic accessibility trees; the cues still have to be confirmed on a device with the real Instagram. |
| Instagram Reels entry hidden on Home | Implemented, unverified | The entry point is covered with a scrim drawn over the detected node. |
| Instagram main feed blocked | Implemented, unverified | Overlay + optional redirect. |
| Instagram "auto-open DMs" | Implemented, unverified | The Messages tab node is resolved and clicked through the accessibility API - no coordinates. |
| Instagram Reels inside DMs allowed | **Fully verified** | Covered by `BlockingEngineTest` (allowed in a DM when the user allows it, blocked when the user does not). |
| Instagram Stories / Comments / Explore | Implemented, unverified | Independent switches, each with its own rule row. |
| Instagram search preserved | **Fully verified** | The search surface is never in the blocking rule set; `keepSearchFunctional` is stored per application. |
| YouTube Shorts player blocked | Implemented, unverified | Separate from the shelf rule so regular videos keep working. |
| YouTube Shorts shelf hidden | Implemented, unverified | The shelf is covered with a scrim over its detected bounds. |
| YouTube regular feed / subscriptions / playlists preserved | **Fully verified** | `YouTubeDetectorTest` asserts that the regular feed is detected without the Shorts player flag. |
| Facebook Reels blocked and redirected to Home | Implemented, unverified | Uses the detected Home tab node. |
| Facebook main feed blocked with configurable destination | Implemented, unverified | Home / Profile / Messages. |
| Reddit feed blocked | Implemented, unverified | Search, subreddits, messages and profiles are not in the rule set. |
| LinkedIn feed hidden | Needs app-specific work | The detector exists and the rules are wired, but the cues are not confirmed. Messaging and job search are protected. |
| TikTok / Snapchat / Instagram Lite / Facebook Lite | Needs app-specific work | Real detectors exist and run; the application is labelled "Needs app-specific work" in the UI and never presented as working. |

## 2. AntiScroll

| Feature | Status | Evidence |
|---|---|---|
| Continuous scrolling limit | **Fully verified** | `ScrollAnalyzerTest` - burst detection, warning threshold, intervention threshold. |
| Daily usage limit | **Fully verified** | `ScrollAnalyzerTest`. |
| Break interval / warning threshold / cooldown | **Fully verified** | Configurable, persisted, covered by the repository tests. |
| Monitored applications | **Fully verified** | Per-application selection, persisted in Room. |
| Intervention intensity (gentle / balanced / strict) | **Fully verified** | Three levels, each with its own description. |
| Break reminder notification | Implemented, unverified | The notification is posted through the notification manager; it was not observed on a physical device. |
| Scroll time measured from real gestures | Implemented, unverified | Built on `TYPE_VIEW_SCROLLED` accessibility events; the real gesture rate differs per device. |

## 3. Focus sessions

| Feature | Status | Evidence |
|---|---|---|
| Start / end a session | **Fully verified** | Persisted in Room, shown in AntiScroll and on the dashboard. |
| Applications blocked during a session | **Fully verified** | `BlockingEngineTest` covers the blocked and the not-blocked case. |
| Countdown and progress | **Fully verified** | Derived from the stored start time. |

## 4. Anti-Pause protection

| Feature | Status | Evidence |
|---|---|---|
| Configurable number of attempts | **Fully verified** | `ProtectionGuardInstrumentedTest`. |
| Typed confirmation sentence | **Fully verified** | The comparison ignores case and extra whitespace. |
| Custom confirmation message | **Fully verified** | Persisted and shown in the dialog. |
| Cooldown after a confirmation | **Fully verified** | The cooldown suppresses further interventions. |
| Enforcement on the dashboard and in Settings | **Fully verified** | The switch is intercepted and the dialog is presented. |

## 5. Statistics

| Feature | Status | Evidence |
|---|---|---|
| Daily screen time | **Fully verified** | Computed from the persisted usage records; `PersistenceInstrumentedTest` asserts the aggregation. |
| Blocked Reels / Shorts counters | **Fully verified** | Computed from the persisted block events. |
| Prevented scrolling sessions | **Fully verified** | Computed from the persisted scroll interruptions. |
| Breaks taken | **Fully verified** | Computed from the persisted break events. |
| Per-application usage list | **Fully verified** | Reads the persisted usage records. |

## 6. Security

| Feature | Status | Evidence |
|---|---|---|
| PIN / password protection | **Fully verified** | `SecurityRepositoryInstrumentedTest` runs the full round trip against the real Android Keystore. |
| Android Keystore backed storage | **Fully verified** | The credential is a PBKDF2 hash inside an AES-GCM blob whose key never leaves the Keystore. The instrumented test asserts that the plaintext is not in the stored payload. |
| Recovery code | **Fully verified** | Shown once, verifiable, used to reset the credential. |
| Protect critical settings | **Fully verified** | `requireAuthToDisableProtection` and `requireAuthForCriticalSettings` are persisted and enforced via `PinVerificationDialog` when disabling protection, turning off the adult website filter, unblocking websites, adding safe websites, or removing the credential. |
| Uninstall prevention | **Android-limited** | Android provides no API that lets an ordinary application prevent its own uninstallation. On managed devices the device-owner policy path applies; on ordinary devices FocusGate explains the limit instead of pretending. |

## 7. Website rules

| Feature | Status | Evidence / limitation |
|---|---|---|
| Blocked and safe domain lists | **Fully verified** | `WebsiteRepositoryTest` & `WebsiteBlockingEngineTest` - normalization (including ports/queries/batch parsing), host extraction, sub-domain matching, safe domains win. |
| Porn & adult website blocking | Android-limited | 100% offline adult domain catalog, adult TLDs (`.xxx`, `.porn`, `.sex`, `.adult`), and explicit host/path token detection covered by `WebsiteBlockingEngineTest` (including Scunthorpe false-positive protection). Enforced in supported browsers via accessibility address-bar detection without storing browsing history; private-mode or in-app browsers that hide the URL bar cannot be covered. |
| Blocking in the browser | Android-limited | Android does not allow an application to block a domain system-wide. FocusGate reads the address bar of browsers that expose it through the accessibility tree (with in-memory evaluation, overlay deduplication, and automatic dismissal when leaving a blocked page) and shows an overlay. In-app browsers that hide the URL cannot be covered. This is explained inside the app. **Within that scope the interception was verified end-to-end**: a blocked domain produced the real overlay on top of Google Chrome on an Android 16 emulator - see [TESTING.md §4](TESTING.md#4-end-to-end-verification-on-a-real-device). |

## 8. Platform integration

| Feature | Status | Evidence / limitation |
|---|---|---|
| Accessibility service | **Fully verified** | The service is declared, the system binds it (`dumpsys accessibility` lists it under "Enabled services" and "Bound services"), it collects events from a foreign application and reports its live state in the UI ("Service active" / "Accessibility ready"). |
| Overlay system | **Fully verified** | The blocking card was drawn on top of Google Chrome on the emulator. It is not focusable, it is not touch modal, it sits above the system navigation bar and the home gesture still works while it is visible. The overlay actions were pressed and worked. |
| Usage access / screen time | **Fully verified** | The permission is checked before reading; without it the worker does nothing. The check was verified in both directions on the emulator: with the permission granted the Troubleshooting screen shows "Usage access - Granted", with it denied it shows "Not granted - Missing". |
| Background execution | Android-limited | Battery optimisation and vendor battery managers can stop the service. The Troubleshooting screen shows the live service state. |
| Notifications | **Fully verified** | Channels are created on start-up, the permission is requested on Android 13+. |
| Configuration export / import | **Fully verified** | JSON export and import of the per-application configuration and the rule list, with defensive parsing. |
| Diagnostics export | **Fully verified** | A technical report only - it contains no message, no typed URL and no account data. |

---

## 9. What would move a detector to "Fully verified"

1. Install the target application on a physical device.
2. Dump the accessibility tree:
   `adb shell uiautomator dump /sdcard/window.xml`
3. Compare the resource ids and content descriptions with `domain/detector/spec/<App>Spec.kt`.
4. Mark the matching cues with `verified = true`.
5. Change the entry in `core/model/SupportedApp.kt` to `VerificationStatus.FULLY_VERIFIED`.
6. Enable the accessibility service, open the section and confirm the overlay appears.

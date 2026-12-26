# Security Architecture & Transparency

This document explains FocusGate's security model, data handling, and build integrity.

## 1. Zero-Network Design

FocusGate does **not** declare `android.permission.INTERNET` in `app/src/main/AndroidManifest.xml`, and CI/release workflows assert its absence in the built artifacts. The app contains no analytics, crash-reporting, advertising, or remote configuration SDKs.

## 2. Sensitive Data Handling

- **Browsing URLs**: Read transiently from supported browsers' accessibility address-bar nodes, evaluated in memory via `WebsiteBlockingEngine`, and discarded immediately. Never logged or written to SQLite/DataStore.
- **PIN / Passwords**: Never stored in plaintext. `CryptoManager` derives a salted **PBKDF2** hash and stores it inside an **AES-GCM** encrypted blob whose key never leaves the **Android Keystore**.
- **Recovery Codes**: Generated securely when setting/changing a credential and shown once.
- **Backups**: Disabled via `android:allowBackup="false"` and `res/xml/data_extraction_rules.xml`.
- **Diagnostics Export**: Contains only device model, Android API level, permission booleans, service state, and rule flags — never URLs, reminder text, PINs, or account info.

## 3. Critical-Action PIN Enforcement

When a credential is set, `PinVerificationDialog` enforces authentication before:

- Disabling global protection (`requireAuthToDisableProtection`)
- Turning off the adult website filter, removing blocked websites, or adding safe websites (`requireAuthForCriticalSettings`)
- Turning off `requireAuthToDisableProtection` or `requireAuthForCriticalSettings`
- Removing the stored credential (or using the one-time recovery code)

## 4. Accessibility Service Transparency

- Enabled **only** by the user in Android Accessibility settings.
- Configured in `res/xml/accessibility_service_config.xml` to request only the minimal event types (`TYPE_WINDOW_STATE_CHANGED`, `TYPE_WINDOW_CONTENT_CHANGED`, `TYPE_VIEW_SCROLLED`).
- Never performs hidden background automation or sends screen content off-device.

## 5. Build Integrity & Play Protect Compatibility

FocusGate follows legitimate Android distribution practices (and never attempts to evade Android security protections or Play Protect):

- Consistent application ID (`com.focusgate`) and monotonic `versionCode`.
- Stable **APK Signature Scheme v2 + v3** release signing with a 4096-bit RSA key.
- Fail-closed release guard preventing accidental unsigned or debug-signed production releases.
- `dependenciesInfo { includeInApk = false; includeInBundle = false }` for cleaner, more reproducible builds.
- Published `SHA256SUMS.txt` and `mapping.txt` alongside every GitHub Release.

## 6. Vulnerability Reporting

See [`SECURITY.md`](../SECURITY.md) in the repository root for reporting instructions.

# Release Process

This guide describes how to create a signing key, configure GitHub Actions Secrets, and publish signed FocusGate releases.

## 1. One-Time Keystore Creation & Backup

On Windows (PowerShell):

```powershell
pwsh -File tools/setup-release-signing.ps1
```

On macOS / Linux (`keytool` from JDK 17+):

```bash
keytool -genkeypair \
  -keystore focusgate-release.jks \
  -storetype PKCS12 \
  -alias focusgate \
  -keyalg RSA \
  -keysize 4096 \
  -validity 10000 \
  -dname "CN=FocusGate, OU=FocusGate, O=FocusGate, L=NA, ST=NA, C=NA"
```

Then copy `keystore.properties.example` to `keystore.properties` and fill in your passwords.

> **CRITICAL:** Back up `focusgate-release.jks` and its passwords in a secure offline location or password manager. Both files are gitignored. If the keystore is lost, you can never sign an in-place update over existing installs.

## 2. Configure GitHub Actions Secrets

To enable automated signed releases via `.github/workflows/android-release.yml`, add these 4 repository secrets under **Settings → Secrets and variables → Actions**:

| Secret Name | Value |
|---|---|
| `FOCUSGATE_KEYSTORE_BASE64` | Base64-encoded contents of `focusgate-release.jks` |
| `FOCUSGATE_STORE_PASSWORD` | Keystore password |
| `FOCUSGATE_KEY_ALIAS` | Key alias (default: `focusgate`) |
| `FOCUSGATE_KEY_PASSWORD` | Key password |

To base64-encode the keystore without line breaks:

```powershell
# Windows (PowerShell)
[Convert]::ToBase64String([IO.File]::ReadAllBytes("focusgate-release.jks")) | Set-Clipboard
```

```bash
# macOS / Linux
base64 -w 0 focusgate-release.jks   # GNU coreutils
base64 -i focusgate-release.jks | tr -d '\n'  # macOS
```

## 3. Preparing a New Release

1. Update `versionCode` (increment by 1) and `versionName` (SemVer) in `app/build.gradle.kts`.
2. Add a release section to `CHANGELOG.md` matching `## [<versionName>] - YYYY-MM-DD`.
3. Run the full verification suite locally:
   ```powershell
   .\gradlew.bat :app:testDebugUnitTest :app:compileDebugAndroidTestKotlin :app:assembleDebug :app:assembleRelease :app:bundleRelease :app:lintRelease
   ```
   Also run `:app:connectedDebugAndroidTest` on a device or emulator when UI, Room, or Keystore code changed.
4. Commit the version bump and changelog entry (`chore: release v<versionName>`).

## 4. Publishing via GitHub Actions

Push a version tag matching `v*`:

```bash
git tag v1.0.0
git push origin v1.0.0
```

`.github/workflows/android-release.yml` will automatically:

1. Validate all 4 signing secrets (failing clearly if any are missing).
2. Run unit tests, build the signed release APK + AAB, and run `lintRelease` (failing on any lint Error).
3. Verify the APK signature via `apksigner verify --print-certs`.
4. Verify **no `INTERNET` permission** exists via `aapt dump badging`.
5. Generate `SHA256SUMS.txt`.
6. Publish a GitHub Release with `FocusGate-<ver>-release.apk`, `FocusGate-<ver>-release.aab`, `FocusGate-<ver>-mapping.txt`, and `SHA256SUMS.txt`.
7. Remove the decoded keystore file in an `if: always()` cleanup step.

## 5. Local Release Packaging

To collect local artifacts into `dist/` with checksums:

```powershell
pwsh -File tools/package-release.ps1
```

## 6. Post-Release Verification

Verify published artifacts:

```powershell
& "$env:ANDROID_HOME\build-tools\36.0.0\apksigner.bat" verify --print-certs dist\FocusGate-1.0.0-release.apk
& "$env:JAVA_HOME\bin\jarsigner.exe" -verify -verbose:summary dist\FocusGate-1.0.0-release.aab
& "$env:ANDROID_HOME\build-tools\36.0.0\aapt.exe" dump badging dist\FocusGate-1.0.0-release.apk | findstr uses-permission
```

# Development Setup

## Prerequisites

- **JDK 17+** (JDK 21 is recommended and used in CI)
- **Android Studio** (recent stable release) **or** standalone Android SDK command-line tools
- **Android SDK Platform 36** and **Build-Tools 36.0.0**
- Optional: **Android Emulator** (e.g., Pixel 8 AVD) or a physical Android 8.0+ device with USB debugging enabled

## Setup Steps

1. **Clone the repository**
   ```bash
   git clone https://github.com/Gheorghe-dev/FocusGate.git
   cd FocusGate
   ```
2. **Configure Android SDK path**
   Create `local.properties` in the project root (or open the project in Android Studio to generate it):
   ```properties
   sdk.dir=/path/to/Android/Sdk
   ```
   On Windows PowerShell:
   ```powershell
   "sdk.dir=$env:LOCALAPPDATA\Android\Sdk" | Out-File -Encoding ascii local.properties
   ```
3. **Run unit tests to verify your environment**
   ```bash
   ./gradlew :app:testDebugUnitTest
   ```
4. **Build and install the debug APK**
   ```bash
   ./gradlew :app:assembleDebug
   adb install -r app/build/outputs/apk/debug/app-debug.apk
   ```
   The debug build uses package ID `com.focusgate.debug`, so it can sit alongside the release build (`com.focusgate`).

## Adding Support for a New App

1. Add the app entry to `core/model/SupportedApp.kt` (initially `IMPLEMENTED_UNVERIFIED` or `REQUIRES_APP_SPECIFIC_WORK`).
2. Add the package name to `<queries>` in `app/src/main/AndroidManifest.xml` (never use `QUERY_ALL_PACKAGES`).
3. Create `domain/detector/spec/<App>Spec.kt` and `domain/detector/apps/<App>Detector.kt`.
4. Register the detector in `DetectorRegistry`.
5. Add unit tests using `FakeAccessibilityNode` under `app/src/test/`.
6. Update `docs/VERIFICATION.md` and `docs/API_CONTRACT.md`.

## Useful Helper Scripts (`tools/`)

| Script | Purpose |
|---|---|
| `tools/build.ps1` | Convenience local build script (Windows) |
| `tools/setup-release-signing.ps1` | Generates a 4096-bit RSA release keystore & `keystore.properties` |
| `tools/package-release.ps1` | Copies APK, AAB, debug APK, R8 mapping & `SHA256SUMS.txt` into `dist/` |
| `tools/capture-screenshots.ps1` | Captures release screenshots from a connected emulator into `docs/screenshots/` |

# Android Build Guide

FocusGate is a single-module Gradle Android project (`:app`) built with **AGP 8.13.0**, **Gradle 8.14.3**, **Kotlin 2.1.20**, and **Jetpack Compose**.

## Requirements

- **JDK 17+** (**JDK 21** is used locally and in CI)
- **Android SDK 36** (`compileSdk = 36`, `targetSdk = 36`, `minSdk = 26`)
- **Build Tools 36.0.0**

Point Gradle at your Android SDK via `local.properties` in the project root (gitignored) or the `ANDROID_HOME` environment variable:

```properties
sdk.dir=/path/to/Android/Sdk
```

## Common Build Commands

```bash
# Debug APK (applicationId: com.focusgate.debug)
./gradlew :app:assembleDebug

# Signed Release APK (minified with R8 + resource shrinking)
./gradlew :app:assembleRelease

# Signed Release App Bundle (.aab)
./gradlew :app:bundleRelease

# Unit tests (no device required)
./gradlew :app:testDebugUnitTest

# Compile instrumented tests without a device
./gradlew :app:compileDebugAndroidTestKotlin

# Instrumented tests (requires connected device/emulator)
./gradlew :app:connectedDebugAndroidTest

# Lint static analysis
./gradlew :app:lintRelease
```

On Windows PowerShell, use `.\gradlew.bat` and set `$env:JAVA_HOME` if needed:

```powershell
$env:JAVA_HOME = 'C:\Program Files\Android\openjdk\jdk-21.0.8'
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease :app:bundleRelease :app:lintRelease
```

## Build Artifacts

| Output | Path |
|---|---|
| Debug APK | `app/build/outputs/apk/debug/app-debug.apk` |
| Release APK | `app/build/outputs/apk/release/app-release.apk` |
| Release AAB | `app/build/outputs/bundle/release/app-release.aab` |
| R8 mapping file | `app/build/outputs/mapping/release/mapping.txt` |
| Lint report (HTML/XML) | `app/build/reports/lint-results-release.{html,xml}` |
| Unit test report | `app/build/reports/tests/testDebugUnitTest/index.html` |

## Release Signing Credential Lookup

`app/build.gradle.kts` resolves signing credentials in the following order:

1. `keystore.properties` in the repository root (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`)
2. Gradle project properties (`-PFOCUSGATE_STORE_FILE`, `-PFOCUSGATE_STORE_PASSWORD`, `-PFOCUSGATE_KEY_ALIAS`, `-PFOCUSGATE_KEY_PASSWORD`)
3. Environment variables (same names, used by GitHub Actions)

### Fail-Closed Guard

`packageRelease` and `signReleaseBundle` **throw a `GradleException`** if no production keystore and credentials are configured. This guarantees a debug-signed APK can never be shipped accidentally.

For throwaway local testing only, opt in explicitly:

```bash
./gradlew :app:assembleRelease -PallowDebugSigning=true
```

## Signing Scheme & Reproducibility

- Uses **APK Signature Scheme v2 + v3** (v1 JAR signing is omitted because `minSdk = 26`; v3 supports future key rotation).
- `dependenciesInfo { includeInApk = false; includeInBundle = false }` omits encrypted dependency metadata blocks for cleaner, more reproducible open-source builds.
- `app/proguard-rules.pro` keeps `SourceFile,LineNumberTable` and renames source attributes to `SourceFile` so release crash reports remain de-obfuscatable using `mapping.txt`.

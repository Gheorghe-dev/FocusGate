# Installation Guide (Android APK)

This guide explains how to install **FocusGate** on any Android phone or tablet (Android 8.0 Oreo / API 26 or newer) **without Android Studio**.

---

## Quick 5-Step Install

1. Open the repository's **[GitHub Releases](https://github.com/Gheorghe-dev/FocusGate/releases/latest)** page.
2. Under the latest release, download **`FocusGate-1.0.0-release.apk`** (and optionally `SHA256SUMS.txt` to verify the file).
3. Tap the downloaded APK in your browser notifications or your file manager.
4. If Android displays **"For your security, your phone is not allowed to install unknown apps from this source"**:
   - Tap **Settings** in the popup.
   - Toggle **Allow from this source** ON for your browser or file manager.
   - Return and tap **Install**.
5. Open **FocusGate** from your app drawer.

> **Tip:** After installing, you can turn **Allow from this source** back off in Android Settings if you prefer.

---

## Verifying the Download (Optional but Recommended)

Compare the SHA-256 checksum of your downloaded APK against `SHA256SUMS.txt` from the same GitHub Release:

```bash
# Linux / macOS
sha256sum -c SHA256SUMS.txt

# Windows (PowerShell)
Get-FileHash -Algorithm SHA256 FocusGate-1.0.0-release.apk
```

Official release signing certificate fingerprint (4096-bit RSA, APK Signature Scheme v2 + v3):

```text
SHA-256: 503612dbade25dec2effaa78ac8c19250e4c409fb949a530188fc24c4819826f
```

You can also inspect the APK signature yourself using Android build-tools:

```bash
apksigner verify --print-certs FocusGate-1.0.0-release.apk
```

---

## Understanding Android Security Prompts (Sideloading)

When installing **any** Android app outside the Google Play Store (including open-source apps from GitHub Releases), Android shows standard one-time security prompts. These do **not** mean FocusGate is unsafe:

1. **"Install unknown apps"**: Android asks you to authorize your browser or file manager once so it can install APK files. You can turn this toggle back off immediately after installation.
2. **Google Play Protect scan / "Unrecognized app" prompt**: Play Protect flags APKs signed with a developer key it has not yet seen widely in Google Play. If you downloaded the file from the official [GitHub Releases](https://github.com/Gheorghe-dev/FocusGate/releases/latest) page and verified its SHA-256 checksum and signing certificate above, it is safe to proceed (tap **More details → Install anyway** if prompted, or **Scan** if offered).
3. **Android 13+ "Restricted setting" for Accessibility**: Android restricts newly sideloaded apps from enabling Accessibility Services until you explicitly allow it in **Android Settings → Apps → FocusGate → ⋮ → Allow restricted settings**.

FocusGate is properly signed with a stable v2/v3 release certificate, built with `debuggable=false`, targets Android 16 (API 36), and requests **zero `INTERNET` permission** — it cannot send any data off your device. If you ever want zero sideload prompts for other users, distributing through Google Play or F-Droid is the standard path.

---

## First-Launch Setup (Inside FocusGate)

FocusGate cannot block distractions until you grant the Android permissions it needs. Every permission is optional or explicitly user-authorized:

1. **Accessibility service (required for blocking)**
   - Tap **Enable** on the Accessibility card on **Home** (or go to **Settings → General / Troubleshooting**).
   - Select **FocusGate protection** and toggle it **On**.
   - On Android 13+, if the toggle appears greyed out with *"Restricted setting"*, open **Android Settings → Apps → FocusGate → ⋮ (top right) → Allow restricted settings**, then return and enable the accessibility service.
2. **Display over other apps (Overlay permission)**
   - Allows FocusGate to draw the blocking card over Reels, Shorts, feeds, and blocked websites.
3. **Usage access (optional, for screen-time stats)**
   - Allows FocusGate to display accurate daily foreground usage on **Home** and **AntiScroll**.
4. **Notifications (Android 13+, optional)**
   - Allows break reminders and prolonged scrolling warnings.
5. **Battery optimisation (recommended)**
   - Exclude FocusGate from aggressive battery saving in **Settings → Troubleshooting** so Android does not stop the accessibility service.

---

## Updating Without Losing Your Data

When a newer version is released:

1. Download the new `FocusGate-<version>-release.apk` signed with the **same release key**.
2. Open it and tap **Update**.
3. Android automatically preserves your rules, blocked/safe websites, PIN, focus sessions, and statistics.
4. **Important:** On some Android devices, updating can temporarily restart the accessibility service. Open **Home** after updating to confirm the status reads **Service active** / **Accessibility ready**.

> If Android reports *"App not installed as package conflicts with an existing package"*, the installed copy was signed with a different key (for example, a debug build vs. a signed release build). Uninstall the old copy first, then install the release APK. (Uninstalling clears local data, so consider exporting your rules first via **Settings → Application rules → Export configuration**.)

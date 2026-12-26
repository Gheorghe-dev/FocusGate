# Support

Need help installing, configuring, or troubleshooting FocusGate? Start with the guides below before opening an issue.

## Quick Help

- **Installing the APK**: [`docs/INSTALLATION.md`](docs/INSTALLATION.md)
- **Common problems & fixes**: [`docs/TROUBLESHOOTING.md`](docs/TROUBLESHOOTING.md)
- **Frequently asked questions**: [`docs/FAQ.md`](docs/FAQ.md)
- **Permissions explained**: [`docs/PERMISSIONS.md`](docs/PERMISSIONS.md)
- **Honest feature verification status**: [`docs/VERIFICATION.md`](docs/VERIFICATION.md)

## Quick Checks Before Reporting a Bug

1. Open **Settings → Troubleshooting** inside FocusGate and confirm:
   - **Accessibility service** is enabled and connected.
   - **Display over other apps** (Overlay permission) is granted.
   - **Usage access** is granted (if screen-time stats are missing).
   - **Battery optimisation** is set to unrestricted / excluded for FocusGate.
2. Confirm you are running the latest release from the repository's **Releases** page.
3. If a third-party app (Instagram, YouTube, etc.) changed its UI, include the app's version number in your bug report.

## Sharing Safe Diagnostics

FocusGate includes a technical diagnostics export under **Settings → Troubleshooting / Sharing**. It contains only device, Android API level, permission flags, service status, and rule booleans — **never** visited URLs, reminder messages, PINs, or personal data.

## Opening an Issue

- **Bug report**: use the [Bug Report](.github/ISSUE_TEMPLATE/bug_report.yml) template.
- **Feature request**: use the [Feature Request](.github/ISSUE_TEMPLATE/feature_request.yml) template.
- **Security vulnerability**: follow [`SECURITY.md`](SECURITY.md) (do **not** file a public issue).

# Security Policy

## Supported Versions

| Version | Supported |
|---|---|
| `1.0.x` | Yes |
| `< 1.0.0` | No |

## Reporting a Vulnerability

If you discover a security vulnerability in FocusGate, **please do not open a public GitHub issue.**

Instead:

1. Use **GitHub Security Advisories** ("Report a vulnerability" under the repository's **Security** tab), once enabled by the maintainer.
2. If private advisories are not yet enabled, open a minimal issue asking the maintainer for a private reporting channel **without** including exploit details or sensitive data.

Please include:

- A clear description of the issue and its potential impact.
- Steps to reproduce (affected app version, Android API level, device/emulator).
- Any suggested fix or mitigation, if known.

We aim to acknowledge reports within 7 days and keep you updated as a fix is investigated and released.

## Security & Privacy Model

FocusGate is designed to minimize attack surface by design:

- **Zero network access**: the app does **not** request `android.permission.INTERNET`.
- **No third-party SDKs**: no analytics, crash reporting, advertising, or remote configuration libraries.
- **No browsing history**: browser URLs are evaluated in RAM to decide whether to block and discarded immediately.
- **Credential storage**: optional PIN/passwords are stored as salted PBKDF2 hashes encrypted with an Android Keystore AES-GCM key (`data/security/CryptoManager.kt`).
- **Backup exclusion**: the Room database and DataStore preferences are excluded from Android cloud/device backups (`res/xml/data_extraction_rules.xml`).
- **Explicit package visibility**: `<queries>` lists only supported apps/browsers rather than `QUERY_ALL_PACKAGES`.
- **Signed releases**: production APKs/AABs are signed with APK Signature Scheme v2 + v3; the build fails closed if signing credentials are missing.

## Verifying Downloaded Releases

Always verify the SHA-256 checksum of any downloaded APK against `SHA256SUMS.txt` published with the corresponding GitHub Release:

```bash
# Linux / macOS
sha256sum -c SHA256SUMS.txt

# Windows (PowerShell)
Get-FileHash -Algorithm SHA256 FocusGate-1.0.0-release.apk
```

See [`docs/SECURITY.md`](docs/SECURITY.md) for full details on architecture, threat model, and signature verification.

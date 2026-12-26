# Frequently Asked Questions (FAQ)

### Is FocusGate free? Are there ads, accounts, or tracking?

Yes — FocusGate is free and open source under Apache 2.0. There are no accounts, no servers, no ads, no analytics, and **no `INTERNET` permission**.

### How does porn & adult website blocking work without internet access?

FocusGate uses an offline catalog (`AdultWebsiteCatalog`) containing known adult domains, adult TLDs (`.xxx`, `.porn`, `.sex`, `.adult`), and unambiguous explicit host/path tokens with safeguards against false positives (e.g., `essex.ac.uk`, `sussex.ac.uk`, `classic.com`, `therapist.com`). Everything runs locally in memory when a supported browser exposes its address bar.

### Does FocusGate store my browsing history?

No. Visited URLs and hosts are evaluated strictly in RAM to decide whether to show the blocking overlay and then discarded immediately. Only aggregate counters (`BlockKind.WEBSITE`) and generic reasons (`"Blocked website"` / `"Adult website blocked"`) are saved.

### Why does Google Play Protect sometimes warn about sideloaded APKs?

Play Protect occasionally prompts on APKs installed outside Google Play because the signing certificate is new or not yet widely recognized. FocusGate follows legitimate Android security practices: consistent application ID (`com.focusgate`), stable v2/v3 release signing, zero `INTERNET` permission, transparent user-enabled Accessibility Service, and published SHA-256 checksums. You can always verify the APK checksum or inspect the source code and build it yourself.

### Can FocusGate prevent itself from being uninstalled?

No standard Android app can prevent its own uninstallation — Android intentionally restricts that to enterprise **Device Owner / MDM** managed devices. FocusGate documents this honestly under **Settings → Security**.

### Will updating the APK erase my settings?

No — as long as the update is signed with the same release key, Android installs over the existing app and Room migrations (`1 → 2 → 3`) preserve your configuration, websites, focus sessions, and stats.

### I forgot my PIN. What can I do?

Use the one-time **recovery code** that was displayed when you created the PIN under **Settings → Security → Forgotten PIN**. FocusGate never stores your plaintext PIN and cannot recover it for you.

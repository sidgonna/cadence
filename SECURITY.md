# Security policy

## Reporting a vulnerability

Please **do not open a public issue** for security problems.

Report privately through GitHub: **[Report a vulnerability](https://github.com/sidgonna/cadence/security/advisories/new)** (Security tab → Advisories → Report a vulnerability). Include steps to reproduce, the Cadence version and your Android version.

You can expect an acknowledgement within 7 days and a fix or plan within 30 days for confirmed issues. Credit is given in the release notes unless you prefer otherwise.

## Supported versions

Only the latest release on [GitHub Releases](https://github.com/sidgonna/cadence/releases) receives fixes.

## What Cadence protects, in short

- **Voice:** recorded only on tap, held in memory only, zeroed after use, max 3 minutes per take.
- **Passwords:** password/PIN fields are transcribed offline only, never sent to a cloud engine.
- **API keys:** encrypted with Android Keystore (AES-256-GCM); never logged or shown unmasked by default; key dialogs block screenshots.
- **Network:** HTTPS only, system certificate authorities only, no cleartext; direct to Google / Groq / the Vosk model host. No Cadence servers.
- **Offline model:** downloaded over HTTPS, checked against a pinned SHA-256, and extracted with path-traversal and size guards.
- **App surface:** the only exported components are the launcher screen and the keyboard service (which only the system can bind). Backups and device transfer are disabled.
- **No third-party SDKs** for analytics, ads or crash reporting.

Full threat model: [docs/THREAT_MODEL.md](docs/THREAT_MODEL.md).

## Out of scope

- Rooted or compromised devices (they can read app memory and Keystore-backed data).
- What Google or Groq do with audio you choose to send them under your own key.
- The text you dictate after it is typed into another app.

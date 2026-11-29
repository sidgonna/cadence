<p align="center"><img src="docs/brand/cadence-mark-on-dusk.svg" width="96" alt="Cadence logo"></p>

<h1 align="center">Cadence</h1>
<p align="center">A voice keyboard for Android. Tap, speak, and your words appear in any app.</p>

<p align="center"><img src="docs/images/voice-board.png" width="720" alt="Cadence voice board: idle, listening, writing"></p>

## What it does

- **Works in every app.** WhatsApp, Notes, Gmail, Chrome: Cadence is a keyboard, so it types wherever you can.
- **Three engines, your choice.** On phone (offline, private), Groq (very fast), or Gemini (most accurate). Cloud engines use **your own free API key**.
- **Three modes.** Smart (removes "um", adds punctuation), Verbatim (word for word), Translate (speak any language, get your chosen one).
- **Simple board.** One big voice button, undo/redo, delete, enter, and one options chip. That's it.
- **Private by design.** Passwords are always transcribed on the phone. No accounts, no analytics, no ads. [Privacy policy](PRIVACY.md).

## Install

1. Download the latest `cadence-*.apk` from [Releases](https://github.com/sidgonna/cadence/releases) and open it (allow "Install unknown apps" if asked).
2. Open **Cadence**, follow *Getting started*: enable the keyboard, select it, allow the microphone.
3. Pick an engine:
   - **On phone:** tap it and download the offline English model (~40 MB, once).
   - **Groq / Gemini:** paste a free key from [Groq Console](https://console.groq.com/keys) or [Google AI Studio](https://aistudio.google.com/app/apikey).

Android 8.0 or newer. APK ~18 MB (includes the offline speech engine; the model itself downloads on demand).

## Use

| Do | How |
|---|---|
| Dictate | Tap the voice pill, speak, tap again |
| Cancel a take | Tap ✕ while listening |
| Undo / redo | ↶ / ↷ |
| Change mode or engine | Tap the chip at top left |
| Back to your normal keyboard | Tap ⌨ (hold for the keyboard list) |

## Build from source

Requirements: JDK 17, Android SDK 34.

```bash
./gradlew testDebugUnitTest      # unit tests
./gradlew assembleDebug          # debug APK -> app/build/outputs/apk/debug/
```

Signed release: create `keystore.properties` in the repo root (never commit it):

```properties
storeFile=../cadence-release.jks
storePassword=...
keyAlias=cadence
keyPassword=...
```

then `./gradlew assembleRelease`.

## Project docs

- [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) — how the app is built
- [docs/DESIGN.md](docs/DESIGN.md) — design system and motion ([live motion reference](docs/motion-lab.html))
- [docs/THREAT_MODEL.md](docs/THREAT_MODEL.md) and [SECURITY.md](SECURITY.md) — security
- [docs/AUDIT.md](docs/AUDIT.md) — latest audit and what was fixed
- [AGENTS.md](AGENTS.md) — rules for AI coding agents working on this repo

## License

[MIT](LICENSE). Offline speech by [Vosk](https://alphacephei.com/vosk/) (Apache-2.0).

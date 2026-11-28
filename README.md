# Cadence

**Cadence** (`com.gemini.voicetype`) is a dedicated Android voice-typing keyboard (Input Method Editor). Tap any text field in any app — WhatsApp, Notes, Slack, Chrome, Messages — tap the mic, speak, and Cadence commits clean text straight into the editor.

Not a chatbot. Not a full QWERTY keyboard. Just a compact, floating voice capsule with an amplitude-driven visualizer, light and dark theme parity, and one-tap return to your regular keyboard.

---

## Screenshots

| Settings (Dark) | Settings (Light) | Keyboard Capsule (Dark) | Keyboard Capsule (Light) | On-Device Security |
| :---: | :---: | :---: | :---: | :---: |
| <img src="audit_screenshots/flows/emu_01_settings_dark.png" width="170" alt="Cadence Settings Dark" /> | <img src="audit_screenshots/flows/now_07_settings_light.png" width="170" alt="Cadence Settings Light" /> | <img src="audit_screenshots/flows/now_16_ime_dark_crop.png" width="170" alt="Cadence Keyboard Dark" /> | <img src="audit_screenshots/flows/now_17_ime_dictation_light.png" width="170" alt="Cadence Keyboard Light" /> | <img src="audit_screenshots/flows/now_06_security_dark.png" width="170" alt="Cadence Security Dialog" /> |

---

## Speech Engines (Bring Your Own Key — or Go Offline)

Cadence bundles **no API keys** and routes audio directly from your device to the provider you choose (or keeps everything on-device):

| Engine | Models & Endpoint | Best For |
| --- | --- | --- |
| **Google Gemini** | `gemini-3.5-transcribe` via the official [Interactions API](https://ai.google.dev/gemini-api/docs/transcribe) (`/v1beta/interactions`, `store: false`), with automatic `gemini-3.5-flash` fallback and Translate mode | High-accuracy dictation with native Smart/Verbatim modes and cross-lingual translation |
| **Groq Cloud** | `whisper-large-v3-turbo` (`/openai/v1/audio/transcriptions`) + `llama-3.1-8b-instant` formatting (`/openai/v1/chat/completions`) | Ultra-low-latency cloud dictation |
| **On-Device Offline** | Local Kaldi ASR via [Vosk](https://alphacephei.com/vosk/) (`vosk-android`) with on-demand English model download (`vosk-model-small-en-us-0.15`, ~40 MB) | Zero-network, fully local voice typing |

---

## Three Dictation Modes

- **Smart** — Removes filler words (*"um"*, *"uh"*), handles self-corrections, fixes punctuation/casing, and formats spoken lists cleanly.
- **Verbatim** — Exact word-for-word transcript as spoken.
- **Translate** — Speak naturally in any language and output directly in your chosen target language.

---

## Privacy & Security

- **Bring Your Own API Key (BYOK):** Paste your own [Google AI Studio](https://aistudio.google.com/app/apikey) or [Groq Console](https://console.groq.com/keys) key in Settings — no keys are hardcoded in the repository or build config.
- **Hardware-Backed Key Storage:** API keys are stored in `EncryptedSharedPreferences` backed by Android Keystore (`MasterKey.KeyScheme.AES256_GCM`). If Keystore initialization fails, Cadence fails closed and refuses to persist keys in plaintext.
- **RAM Scrubbing:** Raw 16 kHz PCM/WAV audio buffers are overwritten with zeros (`Arrays.fill(..., 0)`) immediately after dispatch.
- **Direct TLS Only:** `allowBackup="false"`, `usesCleartextTraffic="false"`, system trust anchors only, and direct HTTPS calls to `generativelanguage.googleapis.com` and `api.groq.com`. No analytics, ads, crash SDKs, or proxy servers.
- **Stateless Gemini Calls:** Interactions API requests set `"store": false` so dictation turns are not stored server-side for replay.

---

## Footprint & Build Status

- **APK Size:** The release APK is ~**18.6 MB** (or ~11 MB arm64-only R8) because it includes Vosk's native `.so` libraries for offline recognition. The offline English Vosk model (~40 MB download / ~68 MB unpacked) is downloaded on demand from Settings and is not bundled in the APK.
- **Signing:** Release builds currently use the Android debug keystore (for local builds and sideloading; not configured for Play Store upload).

---

## Getting Started

### Prerequisites

- Android 8.0+ (API 26+)
- JDK 17
- Android SDK (API 34) configured in `local.properties` (`sdk.dir=...`)
- Optional: a [Google AI Studio API key](https://aistudio.google.com/app/apikey) and/or [Groq API key](https://console.groq.com/keys) (not needed if using On-Device Offline mode)

### Build & Test

```bash
# macOS / Linux
./gradlew assembleDebug
./gradlew testDebugUnitTest

# Windows (PowerShell)
.\gradlew.bat assembleDebug
.\gradlew.bat testDebugUnitTest
```

Install the debug build to a connected device or emulator:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

### Setup on Android

1. Open **Cadence** from your launcher.
2. Complete **Getting started**: enable **Cadence Voice Keyboard**, select it as an input method, and grant **Microphone Access**.
3. Choose a speech engine (**Google Gemini**, **Groq Cloud**, or **On-Device Speech**):
   - For Gemini or Groq, tap the gear icon and paste your own API key.
   - For On-Device Speech, tap the gear icon to download the offline English model.
4. Pick a mode (**Smart**, **Verbatim**, or **Translate**) and try the built-in **Dictation test** pad.

### Using the Keyboard

1. Focus any text field in any app and switch to **Cadence Voice Keyboard**.
2. Tap the center **Mic** button and speak.
3. Tap **Stop** to transcribe and insert text directly into the field.
4. Use the bottom-left keyboard button to return to your previous keyboard (or long-press to open the system keyboard picker).

---

## Architecture & Docs

- [ARCHITECTURE.md](ARCHITECTURE.md) — IME layers, data flow, and window constraints
- [DESIGN.md](DESIGN.md) — Design tokens, Material 3 roles, and component specs
- [THREAT_MODEL.md](THREAT_MODEL.md) — Assets, trust boundaries, and security controls
- [docs/TESTING.md](docs/TESTING.md) — Test commands and on-device QA checklist

---

## Credits & License

Built with **Google Antigravity** and AI coding agents.

Released under the [MIT License](LICENSE).

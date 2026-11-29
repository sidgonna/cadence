# Cadence privacy policy

Effective: 29 November 2026

Cadence is a voice keyboard for Android. This policy explains what happens to your voice, your text and your keys. Short version: **Cadence has no servers, no accounts, no analytics and no ads. Your voice goes only where you choose, and passwords never leave your phone.**

## What Cadence handles

| Data | When | Where it goes | How long |
|---|---|---|---|
| Your voice (microphone audio) | Only after you tap the voice button, until you tap stop or cancel (max 3 minutes) | Stays in the phone's memory. Sent to the engine you picked (see below) | Wiped from memory right after it is turned into text. Never saved to storage |
| Transcribed text | After each recording | Typed into the app you are using, like any keyboard | Cadence keeps the last few dictated chunks in memory for Undo/Redo, cleared when you leave the text field. Never saved |
| API keys (Gemini, Groq) | When you paste them in Settings | Encrypted on your phone with Android Keystore (AES-256-GCM) | Until you delete them or uninstall |
| Settings (mode, engine, theme) | When you change them | Your phone only | Until you uninstall |

Cadence does **not** collect contacts, location, identifiers, usage statistics or crash reports, and does not send anything to the developer.

## Speech engines (your choice)

- **On phone (offline).** Speech is turned into text entirely on your phone using the open-source Vosk model. Nothing is sent anywhere. The model (~40 MB) is downloaded once, when you ask for it, from `alphacephei.com` (the Vosk project); that server sees a normal download request from your IP address.
- **Gemini (Google).** Each recording is sent directly from your phone to Google's Gemini API over HTTPS, using **your own API key**. Cadence asks Google not to store the request (`store: false`). Google's handling is set by the [Gemini API terms](https://ai.google.dev/gemini-api/terms) and [Google's privacy policy](https://policies.google.com/privacy). Note: on Google's *free* (unpaid) tier, Google's terms allow it to use submitted content to improve its products.
- **Groq.** Each recording is sent directly from your phone to Groq over HTTPS, using **your own API key**. In Smart and Translate modes, the text Groq produced is also sent back to Groq once to tidy punctuation or translate. Groq's handling is set by [Groq's privacy policy](https://groq.com/privacy-policy/).

There is no Cadence server in between. If you do not add any API key, Cadence only works offline.

## Password and PIN fields

When the text field is a password or PIN field, Cadence uses **only** the offline engine, whatever engine you picked. If the offline model is not installed, Cadence asks you to type instead. Password audio and text are never sent to Google or Groq.

## Permissions

- **Microphone** (`RECORD_AUDIO`): to hear you, only while you are recording. Cadence never listens in the background.
- **Internet** (`INTERNET`): to reach the engine you picked and to download the offline model.
- **Vibrate** (`VIBRATE`): key-press feedback.

## Backups

Cadence opts out of Android cloud backup and device-to-device transfer, so your keys and settings are not copied off the phone.

## Your control

- Switch to the offline engine at any time (keyboard options chip, or Settings).
- Delete your API keys in Settings. Delete the offline model in Settings.
- Uninstalling Cadence, or clearing its storage, removes everything it stored.

## Children

Cadence is not directed at children under 13 and does not knowingly collect any personal information.

## Changes and contact

Changes to this policy are made in this file; the full history is on GitHub. Questions: open an issue at <https://github.com/sidgonna/cadence/issues>. For security problems, see [SECURITY.md](SECURITY.md).

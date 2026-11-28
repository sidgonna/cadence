# Product

<!-- impeccable:product-schema 1 -->

## Platform

android

## Users

People who want to dictate into any Android app (chat, notes, email, search) without switching to a chatbot or a full QWERTY keyboard. Primary scene: one-handed, phone in hand, host app focused.

## Product Purpose

Cadence is a **voice Input Method Editor**. Speak; text is committed into the focused field via `InputConnection`. Success = fast, accurate dictation with a quiet keyboard chrome and private key/audio handling.

## Positioning

Not a chatbot. Not Gboard. A dedicated acoustic IME with three engines (Gemini cloud, Groq cloud, on-device Vosk) and three modes (Smart, Verbatim, Translate).

## Operating Context

- Companion settings Activity (`MainActivity`) for IME enable, engine keys, mode, theme, dictation test.
- System IME picker / input-method settings for enable + select.
- Host apps (Notes, WhatsApp, Chrome) are the real canvas. QA without a focused host field is incomplete.
- Last devices: Vivo V2207 (prior audit), I2302 (this session).

## Capabilities and Constraints

- Package stays `com.gemini.voicetype`. Display name Cadence / Cadence Voice Keyboard.
- Engines: Gemini 3.5 Transcribe (official Interactions API `/v1beta/interactions` + Flash fallback), Groq Whisper, on-device Vosk. Password fields use the selected engine (BYOK); Local only if Local is selected or no key is set.
- No `material-icons-extended`. No IME `DropdownMenu`/`Popup`. No IME blur/dim of host.
- Keys in Keystore ESP; fail closed; never log transcripts.
- Release signing is debug — not Play-ready. Privacy policy / Data safety are legal HITL.
- Inferred (not separately interviewed this round): PRODUCT.md written from repo + the Cadence brief.

## Brand Commitments

- Name: Cadence.
- Identity: neutrals + one listening accent (teal `#006A6A` / `#4ECBC4`). Not Google 4-color. No cyan, violet, or rainbow AI gradients.
- Engines identified by icon + label, not extra brand hues.
- Voice: restraint, no telemetry chrome, sentence-case settings.
- Logo: mic + arcs in the teal accent on near-black.

## Evidence on Hand

- Code under `app/src/main/java/com/gemini/voicetype/`
- `DESIGN.md`, `ARCHITECTURE.md`, `THREAT_MODEL.md`, `docs/USER_FLOWS.md`
- Device captures: `audit_screenshots/` (do not fabricate)

## Product Principles

1. Dictation is the product; settings exist to get out of the way.
2. Honesty over marketing (APK size, Play, security claims).
3. One IME window; host app stays visible.
4. 48dp targets; light and dark are first-class.
5. Minimum surface: progressive disclosure, not nested cards.

## Accessibility & Inclusion

Android 48dp minimum targets, TalkBack labels, light/dark contrast. Password dictation uses the selected engine (BYOK).

# AGENTS.md — Cadence

Voice IME (`com.gemini.voicetype`). Speak into any app. Not a chatbot. Not QWERTY.

Display names: **Cadence** / **Cadence Voice Keyboard**. Package stays `com.gemini.voicetype`.

Hermes Desktop project slug: `android-voice-type`. Folder rules live here. Do the work in the project session. Do not invent extra profiles or bot teams.

---

## Every prompt — 3-pillar filter (before any edit)

1. **Simplicity** — no clutter, nested cards, status spam, or debug telemetry. Extra UI goes in modal sheets / in-tree overlays.
2. **Speed** — IME launch, 120fps draw, transcription latency, APK. Never `material-icons-extended`. Zero alloc in `Canvas` / `onDraw`.
3. **Quality** — Neutrals + one listening accent (teal `#006A6A` / `#4ECBC4`). Light and dark parity. Keystore AES-256-GCM. Wipe audio buffers after dispatch.

---

## Anti-regression (do not undo)

| Ban | Why | Do this |
|---|---|---|
| `material-icons-extended` | DEX exploded (~165 MB APK) | Custom vectors in `res/drawable/` only |
| Compose `DropdownMenu` / `Popup` in IME | `APPLICATION_PANEL` → hide/relaunch loop | In-tree `AnimatedVisibility` + `.matchParentSize()` |
| IME `FLAG_BLUR_BEHIND` / `dimAmount > 0` | Host app becomes a black box | Transparent IME window; glass on the capsule only |
| Plaintext keys on the main screen or in logs | Leak + clutter | Modal sheets, Keystore, masked fields |
| Allocations in draw scope | Jank while recording | Pre-allocate `Path`/`Brush`; `.rewind()` |
| Emoji as icons | OEM rendering | Vector glyphs only |
| Google 4-color mimicry | Not Cadence | Neutrals + teal accent only — no cyan, violet, amber, emerald engine rainbow |
| Washed-out light mode | Unreadable | Selected pill Slate 900 `#0F172A` + white text |

Do not change `onComputeInsets` without the phone (WhatsApp/Notes coverage). Keep `Arrays.fill(..., 0)` wipes.

---

## How work is done (SoT)

Public Google/Android/Material/Play only. Cadence locks override generic Material (cyan/violet, no icon-extended, no IME Popup).

| Doc | Owns |
|---|---|
| `ARCHITECTURE.md` | Layers, IME vs settings, data flow, what not to add |
| `THREAT_MODEL.md` | Assets, threats, Play blockers |
| `DESIGN.md` | Lintable tokens (Google DESIGN.md). Runtime: `ui/theme/Color.kt` |
| `docs/TESTING.md` | Pyramid, commands, adb gate |
| `.agents/rules/01`–`06` | Filter, anti-slop, speed, IME window, security, premium UI |
| `.agents/rules/staff-designer-system.md` | Pointer only — no second palette |

## Hermes how-to-work

- **Context:** this file loads when the session cwd is this folder. Deep rules: `.agents/rules/`.
- **IME / window work:** read `.agents/rules/04_ime_window_architecture.md` first. Skills: `edge-to-edge`, `android-intent-security`.
- **Compose UI (settings, not IME popups):** `styles`, `adaptive`.
- **Tests / Gradle:** `testing-setup` + `docs/TESTING.md`. Verify with the ritual below.
- **QA:** keyboard on a phone. `adb` + host app + screencap. Keepers in `audit_screenshots/`. No PNGs in repo root. Chrome DevTools is not Design QA here.
- **Icons:** custom `res/drawable/` XML. Missing glyphs: individual Apache-2.0 Material Symbols SVGs, never `material-icons-extended`.
- **Type:** platform Roboto via `MaterialTheme.typography`. Do not bundle Google Sans or a variable font while Vosk is in the APK.
- **Gemini STT:** `gemini-3.5-transcribe` is real. Official path is **Interactions API** (`/v1beta/interactions`), with inline WAV audio and `transcription_config.mode` (`smart` / `verbatim`). `generateContent` is used for Flash fallback and Translate mode (`gemini-3.5-flash`). Confirm against https://ai.google.dev/gemini-api/docs/transcribe before changing clients.
- **APK size:** release is ~18.6 MB because of Vosk `.so`. Cloud-only could be small; **do not claim &lt;5 MB while Vosk is bundled.**
- **Signing:** release currently uses the **debug** keystore. Do not pretend it is Play-ready.
- **Git:** none yet. Do not invent history.
- **Device:** last audit Vivo V2207. If `adb devices` is empty, do not declare IME UI done.
- **HITL:** spend, legal (privacy policy / Play listing), production ship, design taste (new brand color, new typeface).

---

## Tokens

- Dark: base `#0E0E10`, cards `#1C1B1F`, tracks `#222126`, borders `#2F2E33`
- Light: `#FFFBFE` / `#FFFFFF` / `#F3EDF7` / `#E7E0EC`
- Accent: `#006A6A` (light) / `#4ECBC4` (dark). Error `#B3261E`. No `#00E5FF` / `#7C4DFF`.
- Touch ≥ 48dp. Spring: `StiffnessMediumLow`, `DampingRatioNoBouncy`
- Radii: 28dp capsule, 24dp dialogs, 20dp cards, `CircleShape` pills

---

## Verify before done

### 1) Compile (required every change)

```bat
cmd.exe /c "set JAVA_HOME=C:\Program Files\Eclipse Adoptium\jdk-17.0.16.8-hotspot&& .\gradlew.bat compileDebugKotlin"
```

Must print `BUILD SUCCESSFUL`.

### 2) Unit tests (when logic/tests touched)

```bat
cmd.exe /c "set JAVA_HOME=C:\Program Files\Eclipse Adoptium\jdk-17.0.16.8-hotspot&& .\gradlew.bat testDebugUnitTest"
```

### 3) Product gates (always)

- Touch targets ≥ **48dp**
- **Light and dark** parity
- **No plaintext API keys** on main screen or in logs
- No `material-icons-extended`; zero-alloc draw; IME window locks

### 4) adb gate (before any “IME UI done” claim)

```bat
adb devices
```

If empty, stop. Last audit device: **Vivo V2207**. Keepers only in `audit_screenshots/`.

### 5) Footprint (when deps, native, or R8 change)

```bat
cmd.exe /c "set JAVA_HOME=C:\Program Files\Eclipse Adoptium\jdk-17.0.16.8-hotspot&& .\gradlew.bat :app:assembleRelease"
```

Honest size: arm64-only R8 APK ~11 MB; Local Vosk model is on-demand (`vosk-model-small-en-us-0.15`, zip ~40 MB / unpacked ~68 MB). Do not bundle the model in the APK.

### 6) Play honesty

- Debug keystore on release → not Play-upload ready
- `targetSdk` 34; Play new apps/updates need API 36 by 2026-08-31 — track, don’t invent compliance

---

## Rule files

- `.agents/rules/01_input_evaluation_protocol.md`
- `.agents/rules/02_simplicity_and_anti_slop.md`
- `.agents/rules/03_speed_and_performance.md`
- `.agents/rules/04_ime_window_architecture.md`
- `.agents/rules/05_zero_vulnerability_security.md`
- `.agents/rules/06_premium_anti_slop.md`
- `.agents/rules/staff-designer-system.md`

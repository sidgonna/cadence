# Rule 01: Active Input Evaluation Protocol

Mandatory for every user input. Before writing code, creating files, or changing implementation, pass the request through the three-pillar filter.

Sources of truth: `AGENTS.md`, `ARCHITECTURE.md`, `THREAT_MODEL.md`, `DESIGN.md`, `ui/theme/Color.kt`. This rule does not invent a second palette.

---

## The 3-Pillar Input Filter

### 1. Pillar I: Simplicity (cognitive and visual economy)

Ask: Does this add permanent clutter, extra buttons, redundant labels, nested boxes, or idle telemetry on the IME or companion home?

Action:
- Implement with minimum surface area. Prefer progressive disclosure (in-capsule overlays, modal sheets, companion Settings) over permanent main-view controls.
- Never add explanatory status text where visual state already communicates context (no permanent "Transcribed via...", "Model online", "Tap to speak" on the keyboard deck).
- Avoid nested box-in-box layouts (`Card { Card { ... } }`). Use one Material 3 tonal surface step and a subtle border only when separation is required.
- IME enable/select stays system UX: `Settings.ACTION_INPUT_METHOD_SETTINGS` and `InputMethodManager.showInputMethodPicker()`.
- Extra UI belongs in modal sheets or in-tree overlays, not stacked permanent cards.

### 2. Pillar II: Speed (latency and resource economy)

Ask: Does this inflate APK, slow transcription, block IME show, or drop frames?

Action:
- **APK size (honest):** Never import `material-icons-extended`. Custom vectors in `res/drawable/` only. Release with Vosk is ~18.6 MB; do not claim release APK < 5 MB while Vosk native libs are bundled. A cloud-only (no Vosk `.so`) build may target a small footprint — that is a different product shape.
- **Frame rate:** Never allocate `Path()`, `Brush`, `Paint()`, or fresh collections inside Compose `Canvas` / draw scopes. Pre-allocate and reuse via `.rewind()` / remembered brushes.
- **Transcription latency:** Prefer direct audio dispatch and minimal model thinking overhead on Flash paths. Treat known client/API mismatches as bugs, not marketing.
- **IME launch:** Do not block the main thread on model load or network. Background IO for preload.

### 3. Pillar III: Quality (craft and credential safety)

Ask: Does this match Cadence craft and secure key handling?

Action:
- **Design system:** Cadence Electric Cyan `#00E5FF` and Radiant Violet `#7C4DFF`. Never mimic Google's four-color brand palette as the product identity. Engine cues only: Groq amber, on-device emerald.
- **Typography and touch:** Platform Roboto via `MaterialTheme.typography`. All interactive targets MUST be at least 48dp x 48dp. Spring press: `Spring.StiffnessMediumLow`, `DampingRatioNoBouncy`.
- **Light and dark parity:** Every surface checked in both themes. Light selected pills: Slate 900 `#0F172A` with `#FFFFFF` text.
- **Security:** Credentials in Android Keystore via `EncryptedSharedPreferences` (AES-256-GCM / MasterKey). Fail closed on Keystore failure — never plaintext fallback for API keys. Wipe audio buffers after dispatch (`Arrays.fill(..., 0)`). No plaintext keys on the main companion screen or in logs.

---

## Decision matrix before changes

```
User input
    |
    v
[1 Simplicity] --> clutter / permanent chrome? --> cut surface or move to sheet/overlay
    | pass
    v
[2 Speed] ------> APK / FPS / IME block / latency? --> reject bloat; zero-alloc draw; honest size
    | pass
    v
[3 Quality] ----> tokens, 48dp, L/D parity, Keystore? --> enforce Color.kt + security rules
    | pass
    v
Execute and verify: compileDebugKotlin; 48dp; no plaintext keys; light and dark
```

---

## Contradictions agents must not reintroduce

| Wrong | Right |
|---|---|
| "Keep release APK < 5 MB" while Vosk is bundled | ~18.6 MB with Vosk; never re-add icon-extended |
| Spec "62dp circular mic orb" as law | Match `VoiceKeyboardScreen.kt` + `DESIGN.md` together |
| IME `DropdownMenu` / `Popup` | In-tree `AnimatedVisibility` + `matchParentSize` |
| IME window blur/dim of host | Transparent IME; glass on capsule only |

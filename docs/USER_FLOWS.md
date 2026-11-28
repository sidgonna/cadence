# Cadence — User flows (from shipped code)

Package `com.gemini.voicetype`. Companion: `MainActivity` / `SettingsScreen`. IME: `GeminiInputMethodService` + `VoiceKeyboardScreen`.

Do not screenshot unmasked API keys. If a key field is revealed, close it.

## F0 — Cold launch
1. `am start -n com.gemini.voicetype/.ui.settings.MainActivity`
2. Capture: settings home (current theme).

## F1 — Theme
1. Tap content-desc `Toggle Light/Dark Theme`
2. Capture light home (wait for toast to die ~2s)
3. Toggle again → capture dark home

## F2 — Security sheet
1. Tap `Security Architecture`
2. Capture dialog (nested cards, copy)
3. Tap `Understood` / back

## F3 — Getting started
1. If collapsed “System ready”, tap `Expand`
2. Capture three steps: enable IME, select IME, mic permission
3. Collapse

## F4 — Speech engines
1. Capture engine list (Gemini / Groq / On-Device)
2. Tap `Configure Google Gemini` — capture **masked** key sheet only
3. Back / dismiss
4. Tap `Configure Groq Cloud` — masked
5. Dismiss
6. Tap `Configure On-Device Speech` — capture download/delete states
7. Dismiss

## F5 — Voice mode
1. Tap Smart → capture
2. Tap Verbatim → capture
3. Tap Translate → capture (language field if shown)

## F6 — Dictation test + IME
1. Scroll to Dictation test
2. Tap the outlined field
3. Ensure IME is `com.gemini.voicetype/.service.GeminiInputMethodService`
4. Capture capsule idle over host field
5. Tap Mode pill → capture in-tree overlay (not system popup)
6. Close; tap Engine pill → capture overlay
7. Close; tap Settings gear on capsule → capture return to companion
8. Re-focus field; do **not** hold mic for a long recording in this pass (privacy). Optional 1s listen only if amplitude UI needed.

## F7 — Host app (required for IME sign-off)
1. Open Notes / Messages / Chrome omnibox
2. Focus a **non-password** EditText
3. Capture capsule vs host (no black scrim)
4. Password field: engine picker still works; dictation uses selected engine (cloud if a key exists)

## Capture dest
`audit_screenshots/flows/` — never repo-root PNGs.

# Rule 02: Simplicity and Anti-Slop

Simplicity is the highest product priority (AGENTS.md 3-pillar filter). Restraint beats decoration. Rules must match shipped Compose and Google-public Material/Android guidance — not aspirational layout fiction.

Token SoT: `ui/theme/Color.kt` and `DESIGN.md`. Do not hardcode parallel hex tables in this file.

---

## Anti-slop prohibitions (hard)

1. **No mechanical sine waves or bouncing-dot loaders**
   - Idle/listening visualization is a continuous multi-layer fluid aurora (`NeuralExpressiveVisualizer`), not tutorial sine bars or jumping dots.

2. **No nested box-in-box clutter**
   - Do not wrap the visualizer or controls in multiple bordered shaded cards.
   - Companion: one rounded container per section, list rows inside — not cards inside cards.
   - Keyboard: single floating capsule; aurora draws on the stage, not inside an inner framed band.

3. **No status text spam**
   - Keyboard deck: no permanent model/engine telemetry strings. No "Transcribed via..." after success.
   - Transient only: thinking (`Transcribing...`) and errors. Clear when idle.
   - Companion section labels: sentence case (`Getting started`, `Speech engines`, `Voice mode`, `Dictation test`).

4. **No emoji as UI icons**
   - Vectors only (`ic_*.xml`), typically 16–20dp glyph inside a 48dp target, tinted from tokens.

5. **No dialog essay clutter**
   - Provider sheets: masked key field, Paste, visibility toggle, one console link, short Keystore line.
   - Security detail copy lives in the security dialog, not as permanent home chrome.

6. **No IME popup windows for selectors**
   - Mode/engine use in-capsule overlays (`AnimatedVisibility` + `matchParentSize`), not `DropdownMenu`/`Popup`.

---

## Layout structure (as implemented)

### Companion (`MainActivity.kt` / `SettingsScreen`)

1. **Header:** `Cadence` title (~30sp bold) + theme toggle and security `IconButton`s at 48dp.
2. **Getting started:** Single rounded section. Collapses to one "System ready" row when IME enabled, selected, and mic granted.
3. **Speech engines:** Single list card with three engine rows (Gemini / Groq / On-Device) — not a three-segment pill track.
4. **Voice mode:** One track of segmented pills (Smart / Verbatim / Translate) + one-line description.
5. **Dictation test:** One outlined field in a single container.
6. **Config:** Gemini / Groq / On-Device only as modal dialogs; keys never permanent on the home list.

### Keyboard capsule (`VoiceKeyboardScreen.kt`)

1. **Top bar:** Mode pill, engine pill, settings control. Visual may be compact; hit targets must still meet 48dp.
2. **Acoustic stage:** `NeuralExpressiveVisualizer` full width; status text only for THINKING/ERROR.
3. **Action deck:** Switch keyboard, space, hero mic, repeating backspace, enter — primary actions at >= 48dp targets.
4. **Overlays:** Full-capsule mode/engine sheets; rows meet 48dp targets.

Radii (AGENTS / DESIGN): 28dp capsule, 24dp dialogs, 20dp section cards, `CircleShape` pills.

---

## Material density

- Default targets stay >= 48x48dp. Icon may be 24dp; target stays 48dp.
- Do not ship "dense by default" controls under 48dp on the keyboard to save vertical space.
- Prefer tonal surface steps over heavy drop shadows.

---

## What this rule does not freeze

- Marketing adjectives ("volumetric Gaussian bloom") as acceptance criteria — visual quality is "continuous fluid aurora, no dots/sine tutorial".
- Pixel-perfect mic diameter that disagrees with Compose — update code and `DESIGN.md` together.

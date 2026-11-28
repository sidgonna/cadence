# Cadence — Design Optimization Directions (Step 1 Proposal)

**Branch:** `design-optimization`  
**Status:** Ready for Subbu's pick (`MyAction = Decide`) before Step 2 implementation  
**References synthesized:** Top 5 + 41 verified voice-interface references (*AudioPen, Wispr Flow, Superwhisper, Material 3 Expressive, teenage engineering TP-7, Aqua Voice, CAPTURE, Recorder+*)

---

## 1. Diagnosis: Why the Current UI Misses the Envisioned Look

![Current Baseline](design_directions/00_current_baseline.png)

Cadence's current UI (`audit_screenshots/flows/`) has clean Material 3 hygiene, zero telemetry spam, and 120fps performance—but visually reads as a **3-row utility drawer (`~206dp`)** rather than a focused, modern acoustic instrument:

1. **Static 3-row stack instead of a morphing bar:** Mode/engine dropdowns sit on Row 1, a continuous horizontal "aurora beam" floats in 48dp of empty space on Row 2, and 5 buttons sit on Row 3. Nothing swaps or morphs in place.
2. **Indecisive mic & light-mode chrome:** The center mic sits inside an awkward double-ring oval, and light-mode pills inherit a lavender-tinted grey (`#F3EDF7`) instead of crisp neutral paper/stone.
3. **Diluted teal accent & buried test pad in Settings:** Passive settings gears, setup icons, and header lock all wear teal simultaneously, while the 3-row *Getting started* card stays expanded even after setup is complete—pushing *Dictation test* below the fold.

---

## 2. Shared Guardrails Across All 3 Directions (`DESIGN.md` Lock)

Every direction below strictly enforces Cadence's repo-local design and IME architecture laws:

- **Neutrals + one listening teal (`#006A6A` light / `#4ECBC4` dark):** Zero cyan/violet/amber/rainbow AI gradients, zero Google 4-color mimicry. Passive chrome stays monochrome neutral; **teal appears only when voice is detected or an active state requires emphasis**. Error copy uses `#B3261E` only.
- **One locked keyboard bar height (`CLS = 0`):** Each direction maintains a single constant vertical height across `Idle → Listening → Processing → Inserted` so the host app (`WhatsApp`, `Notes`, `Chrome`) never jumps.
- **State shown by shape & motion, not colour alone:**
  - **Two-state listening bars:** Neutral grey bars indicate mic open / room silence; bars light in Cadence teal **only when vocal amplitude crosses speech threshold** (*Wispr Flow* handshake).
  - **Distinct state geometry:** Resting mic capsule → live vertical bars + squircle Stop → compressed 3-element cadence wave (`Transcribing…`) → `✓ Inserted` + 1-tap `Undo` (`2.5–3s`) before settling back to Idle.
  - **Reduced-motion resilience:** Respects `ANIMATOR_DURATION_SCALE == 0f` by rendering crisp static state indicators without frame loops.
- **Android IME & APK discipline:** `>= 48×48dp` touch bounds on every interactive control, platform `Roboto` with `fontFeatureSettings = "tnum"` (`tabular-nums`) on timers, monochrome `res/drawable/ic_*.xml` vectors only (no `material-icons-extended`), in-tree `AnimatedVisibility` overlays only (no `DropdownMenu`/`Popup`), transparent IME window (no `FLAG_BLUR_BEHIND`), and zero allocations inside `Canvas`.

---

## 3. Executive Comparison Matrix

![Comparison Overview](design_directions/04_comparison_overview.png)

| Dimension | Incumbent ("Before") | **Direction A: Flow Bar** *(Recommended)* | **Direction B: TP-7 Field Deck** | **Direction C: Expressive Stage** |
| :--- | :--- | :--- | :--- | :--- |
| **Locked IME Height** | `~206dp` (3 rows) | **`128dp`** (`-38%` height) | **`144dp`** (`-30%` height) | **`156dp`** (`-24%` height) |
| **Primary References** | Gemini Live aurora | **Wispr Flow + AudioPen + Superwhisper** | **teenage engineering TP-7 + CAPTURE + Recorder+** | **M3 Expressive + Aqua Voice + Gboard Toolbar** |
| **Core Aesthetic** | Dark drawer + glowing line | Ultra-clean morphing pill deck | Tactile machined hardware + recessed VU bay | Pixel-native shape-morph + live streaming strip |
| **Listening State** | 3-ribbon aurora + oval stop | Central pill expands: `[✕]` + **7-bar Flow** (grey/teal) + teal squircle `[■]` | Inset LCD bay shows **19-bar VU** + `00:04.8` mono timer; keycap morphs to `[■ STOP]` | Hero stadium springs into **18dp teal squircle**; top strip streams partial words + 5 bars |
| **Processing State** | Revolving plasma halo | Bars spring-compress into **3 cadence pills** + `Transcribing…` | Inset LCD runs **5-block mechanical chase** (`TRANSCRIBING`) | Hero morphs to **3 distinct shapes** (`● ◆ ▬`) + `Polishing…` |
| **Inserted State** | Instant cut to idle | `✓ Inserted` + inline `[↶ Undo]` pill (`2.5s`) | `✓ COMMITTED · +NW` + `[↶ UNDO]` in LCD bay | `✓ Inserted N words` + tonal `[↶ Undo]` chip |
| **Settings Upgrade** | 3-row setup + stacked gears | 1-line `System ready` strip, monochrome gears, Test Pad above fold | 1-line `SYSTEM READY`, **3-column Engine Matrix**, Field Test Bay above fold | Collapsible tonal banner, `Private & encrypted` bottom sheet, Sandbox above fold |

---

## 4. The 3 Named Directions

### Direction A — "Flow Bar" *(Recommended)*
** North Star:** *Wispr Flow (#1–#3) + AudioPen (#22) + Superwhisper (#7)*

![Direction A — Flow Bar](design_directions/01_direction_a_flow_bar.png)

- **Why this works best:** Cuts vertical keyboard height by **38% (`206dp → 128dp`)**, giving WhatsApp, Notes, and Chrome maximum breathing room while delivering the exact AudioPen + Wispr Flow interaction model.
- **Keyboard Bar Choreography (`128dp` constant height):**
  1. **Idle:** Slim top micro-rail (`Smart ▾` · `⚡ Groq ▾` on left, `⚙` on right; `48dp` hit bounds via vertical hit-slop). Main deck holds `[⌨]`, `[␣]`, a wide central **`[ 🎤 Speak ]` Flow Pill** with a subtle `1dp` teal-tinted border hint, `[⌫]`, and `[↵]`.
  2. **Listening:** With an M3 spatial spring (`StiffnessMediumLow`), `[␣]` and `[⌫]` tuck cleanly while the central Flow Pill expands between `[✕ Cancel]` and a solid teal **`[■]` Stop squircle (`52×48dp`)**. Inside the pill, **7 vertical rounded bars** stay neutral grey (`#6E6B75`) during silence and snap to Cadence teal (`#4ECBC4` / `#006A6A`) on vocal energy, paired with a `tabular-nums` `0:04` timer.
  3. **Processing:** The 7 vertical bars spring-compress into **3 staggered horizontal cadence pills** beside `Transcribing…`—zero spinning rings.
  4. **Inserted:** Text commits into the host field; the Flow Pill briefly surfaces `[↶ Undo]` (`2.5s`) alongside `[↵]` highlighted in primary teal for instant send, then settles back to Idle.
- **Settings Screen:** Collapses completed setup into a single `48dp` `✓ System ready · Active IME` banner, removes passive teal icon clutter (gears and unselected engines stay neutral), replaces cryptic `Keystore AES-256` with an interactive `🔒 Private` sheet trigger, and brings **Dictation test** cleanly above the fold.

---

### Direction B — "TP-7 Field Deck"
**North Star:** *teenage engineering TP-7 (#35) + CAPTURE (#38) + Recorder+ (#39)*

![Direction B — TP-7 Field Deck](design_directions/02_direction_b_tp7_field_deck.png)

- **Why pick this:** Unmistakable industrial-hardware craft. Instead of soft pills, Cadence feels like a precision pocket field recorder docked at the bottom of the phone—mattedark `#17171B` or anodized aluminum `#EAEFEF` chassis, `1dp` bevelled `12dp`-radius keycaps, and a recessed high-contrast readout bay.
- **Keyboard Bar Choreography (`144dp` constant height):**
  1. **Idle:** Recessed top **Readout Bay** (`#0D0D10` dark / `#DCE5E5` light) displays `SMART ▾ · GROQ ▾`, a dormant 15–19 tick meter baseline, and `⚙`. Keybed holds 5 sculpted hardware keycaps: `[⌨]`, `[␣]`, wide center **`[ ● DICTATE ]`** keycap with a single `6dp` teal status legend, `[⌫]`, `[↵]`.
  2. **Listening:** Readout Bay illuminates a **19-segment precision VU meter** (grey floor ticks, crisp teal voice peaks) + `● 00:04.8` monospace timecode. `[␣]` becomes `[✕]` cancel and the center keycap depresses (`scale 0.98`) into a solid teal **`[ ■ STOP ]`** switch.
  3. **Processing:** Readout Bay runs a deterministic **5-block mechanical chase** (`TRANSCRIBING`) with zero jank or gradient blur.
  4. **Inserted:** Readout Bay confirms `✓ COMMITTED · +NW` with a crisp `[↶ UNDO]` action button while keycaps re-arm immediately for the next sentence.
- **Settings Screen:** Replaces the tall 3-row engine stack with a compact **3-Column Engine Matrix** (`Gemini` | `Groq` | `Local` side-by-side tiles), a 1-line `SYSTEM READY · 3/3 CHECKS` strip, and a recessed **Field Test Bay** with live word counter above the fold.

---

### Direction C — "Expressive Stage"
**North Star:** *Material 3 Expressive (#36–#37) + Aqua Voice (#8) + Gboard Voice Toolbar (#14) + ChatGPT Shape States (#28)*

![Direction C — Expressive Stage](design_directions/03_direction_c_expressive_stage.png)

- **Why pick this:** Feels 100% native to Android 15/16 Pixel Material 3 Expressive while adding **live streaming partial transcript preview** right inside the keyboard top strip.
- **Keyboard Bar Choreography (`156dp` constant height):**
  1. **Idle:** Tonal top **Context Strip** (`44dp`) holds `[Smart ▾]` + `[✦ Gemini ▾]` chips, a calm `"Tap mic to speak"` prompt, and `[⚙]`. Bottom dock eliminates the old double-ring oval in favor of a clean **`76×54dp` Stadium Mic** flanked by circular `48dp` keys.
  2. **Listening:** Hero Stadium **shape-morphs** via spatial spring into a **`64×54dp` Teal Squircle (`18dp` radius)** Stop button. Top Context Strip swaps its chips for **5 chunky amplitude bars** + **live partial words** (`"Faster voice transcription and…"`, streaming on Vosk/realtime or showing active vocal cadence on batch engines) + `[✕]` cancel.
  3. **Processing:** Hero button morphs into a tonal container displaying **3 distinct geometric shapes** (`Circle · Diamond · Pill`) while the top strip displays `"Polishing punctuation…"`.
  4. **Inserted:** Top strip confirms `✓ Inserted N words` with a tonal `[↶ Undo]` pill for `3s` before cross-fading back to the idle chips.
- **Settings Screen:** Warm M3 tonal containers (zero nested borders), interactive `🔒 Private & encrypted` pill opening an M3 `ModalBottomSheet` (implementing the `DESIGN_AUDIT.md` P1 recommendation), collapsible `Ready to dictate` banner, and an expressive Dictation Sandbox above the fold.

---

## 5. Decision Needed for Step 2 (`MyAction = Decide`)

Reply in Notion (`## Output` or task note) with your choice:

- **`Direction A (Flow Bar)`** — *Recommended* for the sleekest `128dp` Wispr Flow + AudioPen morphing capsule.
- **`Direction B (TP-7 Field Deck)`** — for the tactile hardware keycap + recessed VU meter + 3-tile Engine Matrix look.
- **`Direction C (Expressive Stage)`** — for Pixel-native M3 shape-morphing + live partial-transcript strip.
- **Hybrid note welcome** *(e.g., "Build Direction A's 128dp Flow Bar + Direction B's 3-column Settings Engine Matrix")*.

Once picked, Step 2 will implement the chosen design in Jetpack Compose on branch `design-optimization`, update `DESIGN.md` + `Color.kt` in lockstep, run all unit/build gates, and attach live before/after Android screenshots.

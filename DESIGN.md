---
version: alpha
name: Cadence
description: Voice-first Android IME — neutrals plus one listening teal accent, Material 3 tonal surfaces, light/dark parity, no Google four-color mimicry.
colors:
  primary: "#006A6A"
  secondary: "#4ECBC4"
  tertiary: "#4ECBC4"
  accent: "#006A6A"
  accent-bright: "#4ECBC4"
  accent-crimson: "#B3261E"
  on-primary: "#FFFFFF"
  on-secondary: "#FFFFFF"
  on-tertiary: "#0E0E10"
  on-selected-light: "#FFFFFF"
  selected-pill-light: "#1C1B1F"
  dark-base: "#0E0E10"
  dark-card: "#1C1B1F"
  dark-track: "#222126"
  dark-border: "#2F2E33"
  dark-text-primary: "#E6E1E5"
  dark-text-secondary: "#CAC4D0"
  dark-text-muted: "#938F99"
  light-base: "#F7FAFA"
  light-card: "#FFFFFF"
  light-track: "#F2F6F6"
  light-border: "#D9E3E3"
  light-text-primary: "#1C1B1F"
  light-text-secondary: "#3F4A4A"
  light-text-muted: "#6B7575"
  neutral: "#F7FAFA"
  error: "#B3261E"
typography:
  display-sm:
    fontFamily: Roboto
    fontSize: 1.875rem
    fontWeight: 700
    lineHeight: 1.2
    letterSpacing: "-0.01em"
  title-lg:
    fontFamily: Roboto
    fontSize: 1.125rem
    fontWeight: 700
    lineHeight: 1.3
  title-md:
    fontFamily: Roboto
    fontSize: 0.875rem
    fontWeight: 700
    lineHeight: 1.3
  title-sm:
    fontFamily: Roboto
    fontSize: 0.8125rem
    fontWeight: 600
    lineHeight: 1.3
  body-md:
    fontFamily: Roboto
    fontSize: 0.875rem
    fontWeight: 400
    lineHeight: 1.45
  body-sm:
    fontFamily: Roboto
    fontSize: 0.8125rem
    fontWeight: 400
    lineHeight: 1.4
  label-lg:
    fontFamily: Roboto
    fontSize: 0.78125rem
    fontWeight: 600
    lineHeight: 1.2
  label-md:
    fontFamily: Roboto
    fontSize: 0.75rem
    fontWeight: 600
    lineHeight: 1.2
  label-sm:
    fontFamily: Roboto
    fontSize: 0.6875rem
    fontWeight: 500
    lineHeight: 1.2
rounded:
  xs: 12px
  sm: 14px
  md: 20px
  lg: 24px
  xl: 28px
  full: 9999px
spacing:
  xxs: 2px
  xs: 4px
  sm: 8px
  md: 12px
  lg: 16px
  xl: 20px
  xxl: 24px
  touch: 48px
components:
  ime-capsule:
    backgroundColor: "{colors.dark-card}"
    textColor: "{colors.dark-text-primary}"
    rounded: "{rounded.xl}"
    padding: 10px
  ime-capsule-light:
    backgroundColor: "{colors.light-card}"
    textColor: "{colors.light-text-primary}"
    rounded: "{rounded.xl}"
    padding: 10px
  satellite-chip:
    backgroundColor: "{colors.dark-track}"
    textColor: "{colors.dark-text-secondary}"
    rounded: "{rounded.full}"
    size: 48px
  satellite-chip-light:
    backgroundColor: "{colors.light-track}"
    textColor: "{colors.light-text-secondary}"
    rounded: "{rounded.full}"
    size: 48px
  space-pill:
    backgroundColor: "{colors.dark-track}"
    textColor: "{colors.dark-text-secondary}"
    rounded: 16px
    height: 48px
    width: 54px
  hero-mic:
    backgroundColor: "{colors.dark-base}"
    textColor: "{colors.on-secondary}"
    rounded: "{rounded.full}"
    height: 52px
    width: 64px
  selected-pill-light:
    backgroundColor: "{colors.selected-pill-light}"
    textColor: "{colors.on-selected-light}"
    rounded: "{rounded.full}"
    padding: 12px
  selected-pill-dark:
    backgroundColor: "{colors.dark-track}"
    textColor: "{colors.primary}"
    rounded: "{rounded.full}"
    padding: 12px
  settings-card:
    backgroundColor: "{colors.light-card}"
    textColor: "{colors.light-text-primary}"
    rounded: "{rounded.md}"
    padding: 16px
  settings-card-dark:
    backgroundColor: "{colors.dark-card}"
    textColor: "{colors.dark-text-primary}"
    rounded: "{rounded.md}"
    padding: 16px
  dialog-surface:
    backgroundColor: "{colors.dark-card}"
    textColor: "{colors.dark-text-primary}"
    rounded: "{rounded.xl}"
    padding: 24px
  button-primary:
    backgroundColor: "{colors.primary}"
    textColor: "{colors.on-primary}"
    rounded: "{rounded.full}"
    padding: 12px
  button-primary-pressed:
    backgroundColor: "{colors.secondary}"
    textColor: "{colors.on-secondary}"
    rounded: "{rounded.full}"
    padding: 12px
  status-error:
    backgroundColor: "{colors.dark-base}"
    textColor: "{colors.accent-crimson}"
    rounded: "{rounded.sm}"
  page-surface-light:
    backgroundColor: "{colors.neutral}"
    textColor: "{colors.light-text-primary}"
    rounded: "{rounded.md}"
---

## Overview

Cadence is a professional Android voice typing IME (`com.gemini.voicetype`), not a chatbot. The product identity is an immersive liquid microphone on a floating glass action deck: speak into any host app with fast transcription and zero permanent telemetry chrome.

Brand lock is **neutrals plus one listening teal** (`#006A6A` / `#4ECBC4`). Do not mimic Google’s four-color product mark. Do not use Electric Cyan, Radiant Violet, or rainbow AI gradients. Light and dark themes must feel equally intentional; light selected states use near-black fill with white text.

Visual language follows Material 3 roles mapped onto Cadence tokens. Motion uses springs (`StiffnessMediumLow`, `DampingRatioNoBouncy`). Icons are monochrome vector drawables only — never emoji and never `material-icons-extended`.

Runtime SoT: `app/src/main/java/com/gemini/voicetype/ui/theme/Color.kt`. This file and Color.kt must be patched together.

## Colors

- **Primary (`#006A6A` teal):** light-theme accent, selected chrome, logo fill.
- **On-primary (`#FFFFFF`):** text/icons on solid teal fills.
- **Secondary (`#4ECBC4`):** dark-theme accent (AA on `#0E0E10`), aurora/mic energy.
- **On-secondary (`#FFFFFF`):** glyphs on bright-teal fills.
- **Error (`#B3261E`):** error copy only — never amber/orange halos.
- **Dark surfaces:** base `#0E0E10`, card/deck `#1C1B1F`, chip tracks `#222126`, borders `#2F2E33`. Text `#E6E1E5` / `#CAC4D0` / `#938F99`.
- **Light surfaces:** base `#FFFBFE`, cards `#FFFFFF`, tracks `#F3EDF7`, borders `#E7E0EC`. Text `#1C1B1F` / `#49454F` / `#79747E`.
- **Selected pill (light):** background `#1C1B1F`, text `#FFFFFF`.
- **Selected pill (dark):** track `#2B2A30` with `#4ECBC4` text/icon.

Banned identity colors: Electric Cyan `#00E5FF`, Radiant Violet `#7C4DFF`, Cosmic Blue `#2B66FF`, Azure `#5B8EFF`, Google four-color, rainbow AI gradients, Groq amber / emerald as extra brand hues, pure `#000000` as the dark base.

## Typography

Use **platform Roboto** (Material 3 default on Android). Do not bundle Google Sans. Do not ship a variable font in v1 — APK already carries Vosk native libs (~18 MB release).

- Settings hero title → `display-sm` (30sp bold).
- Dialog titles → `title-lg` (18sp bold).
- Overlay headers → `title-md` (14sp bold).
- List rows → `title-sm` / `body-md`.
- Mode/engine pills → `label-lg`.
- Transient status → `label-md` only while THINKING or ERROR.

Fallback for non-Latin scripts: system Noto. Prefer `MaterialTheme.typography` in `Theme.kt` over raw `fontSize` literals.

## Layout

- Touch targets ≥ **48dp** square for every interactive control.
- Capsule radii: **28dp** floating keyboard deck; **28dp** dialogs; **20dp** settings section cards; **CircleShape** for satellite chips; space bar **16dp** radius pill (54×48).
- Hero mic geometry target: **64×52** fully rounded. Do not treat diameter fiction in old rules as law; change code and this file together.
- Prefer single tonal surface per region — no card-inside-card. Extra UI goes to modal sheets or in-tree `AnimatedVisibility` overlays (`.matchParentSize()`), never IME `Popup`/`DropdownMenu`.

## Elevation

IME window stays transparent to the host app. Elevation is **tonal + 1dp border**, not heavy drop shadows or `FLAG_BLUR_BEHIND` / `dimAmount > 0` on the IME. Settings dialogs may use system dialog scrim only.

## Shapes

Shape scale: `xs` 12 / `sm` 14 (list rows) / `md` 20 (cards) / `lg` 24 / `xl` 28 (IME capsule + dialogs) / `full` pills and chips. Keep radii consistent across light and dark.

## Components

- **`ime-capsule` / `ime-capsule-light`:** single floating deck. One border, one fill.
- **`satellite-chip`:** switch keyboard, backspace, enter — 48dp circular.
- **`space-pill`:** 54×48 rounded track.
- **`hero-mic`:** amplitude-driven membrane; Stop is a white square on teal fill.
- **`selected-pill-light` / `selected-pill-dark`:** mode/engine selection.
- **`settings-card`:** one rounded container per section; internal rows are flat.
- **Engines:** differ by glyph (sparkle / bolt / memory), not hue. Selected = primary. Error = `#B3261E` copy only.
- Icons: custom or Apache-2.0 Material Symbols SVGs converted to `res/drawable/ic_*.xml`. Compose `material-icons-extended` is banned.

## Do's and Don'ts

- **Do** treat `Color.kt` + this DESIGN.md as the only token sources.
- **Do** keep light selected pills at Slate 900 + white text.
- **Do** use spring `StiffnessMediumLow` + `DampingRatioNoBouncy`.
- **Do** show status text only for transient THINKING/ERROR.
- **Do** ship monochrome tintable vectors in `res/drawable/`.
- **Don't** nest cards inside cards.
- **Don't** use emoji as icons.
- **Don't** add Cosmic Blue / Azure as a third brand primary.
- **Don't** import `androidx.compose.material:material-icons-extended`.
- **Don't** use Compose `DropdownMenu`/`Popup` inside the IME window.
- **Don't** allocate `Path`/`Brush` inside draw loops.
- **Don't** claim Google Sans or unlicensed display fonts.
- **Don't** claim APK &lt;5 MB while Vosk is bundled.

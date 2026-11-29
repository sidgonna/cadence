# Cadence icons

One small, custom icon family for the keyboard and Settings. Same process as the logo (`LOGO.md`): understand the product, set rules, draw, check at real sizes.

Preview: `docs/brand/icons/preview.html` (before vs after, 16 to 32 px, light and dark).
Source of truth: `docs/brand/icons/build_icons.py` → writes `app/src/main/res/drawable/ic_*.xml`.

## 1. What the icons have to do

- **Glanceable while talking.** People look at the board for a split second, often mid-sentence. Each icon is one idea with one strong silhouette.
- **Sit on a calm, round board.** The board is neutral circles and pills; colour only shows up while listening. Icons should be quiet line art that never competes with the gradient.
- **Match the logo.** The mark is an open ring with round caps closing into a cursor. Icons use the same round caps, the same stroke weight feel, and full-round ends.
- **Small and offline.** Vector only, no font or icon library (APK stays ~11 MB).

## 2. Rules (the grid)

Based on Material 3's icon guidance (24 dp grid, 2 dp padding, consistent stroke and corners) and Material Symbols' rounded style, adjusted to the logo.

| Rule | Value |
|---|---|
| Canvas | 24 × 24, content inside 20 × 20 (2 px padding) |
| Stroke | 2 px, round caps, round joins |
| Corners | 2 px radius on rectangles |
| Style | Outline. Filled only where a solid shape is the meaning (Stop) |
| Keyline shapes | Circle ⌀18, square 16, portrait 14 × 19, landscape 20 × 12 |
| Dots | Zero-length strokes (round cap = perfect 2 px dot) |
| Colour | White in the file; tinted at runtime (`Icon(tint = …)`), so one file serves light and dark |

## 3. The set (24)

Board: Speak, Stop, Cancel, Undo, Redo, Delete, Enter, Switch keyboard, Open options.
Options and Settings: Selected, Done, Private field, Theme (half-filled circle: System / Light / Dark), Settings (sliders, not a gear: simpler at 20 px), Smart / Gemini (soft 4-point spark), Groq (bolt), On phone (phone outline, replaces the old chip icon), Translate, Download model, Remove, Open link, Show key, Hide key, Keyboard.

Decisions worth knowing:
- **Mic** is a capsule with an open arc, echoing the logo's open C.
- **Undo / Redo** use a long, round return arrow so they read as "step back / forward", not "reply".
- **Switch keyboard** is a keyboard with a down chevron (go back to your other keyboard).
- **On phone** shows a phone, not a chip: users think "it stays on my phone", not "it runs on the processor".

## 4. Adding or changing an icon

1. Sketch on the grid above. Reuse keyline shapes and existing parts (the same rounded rect, the same chevron).
2. Add it to `ICONS` in `build_icons.py` (stroke parts `S`, solid parts `F`).
3. Run `python3 docs/brand/icons/build_icons.py` from the repo root.
4. Open `preview.html`: check 16 and 24 px, light and dark, next to its neighbours on the board row.
5. Use it via `R.drawable.ic_…` or `CadenceIcons`; give the control a TalkBack label (the icon itself stays `contentDescription = null`).

## Sources

- Material 3, Designing icons: https://m3.material.io/styles/icons/designing-icons
- Material Symbols (rounded, weight/grade/optical size): https://fonts.google.com/icons
- Cadence logo process: `docs/brand/LOGO.md`

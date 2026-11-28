# Rule 06: Premium anti-slop (Operate / Material 3)

Cadence is an **Operate** surface (IME + settings), not a landing page. Familiarity over decoration. Public Material 3 + Android IME guidance. Cadence cyan/violet override Google four-color.

Skills to load for UI work: `impeccable` (Operate), `make-interfaces-feel-better`, `design-md`. Do **not** adopt experimental Compose Styles API (needs compileSdk 37 / alpha BOM).

Open UI set: **Material 3** (Compose Material3 already in the app) + **custom `res/drawable/` vectors** (Apache-2.0 Material Symbols one-by-one if a glyph is missing). Never `material-icons-extended`. Never a second icon font.

---

## Hard bans (in addition to rule 02)

- No pulsing/glowing status **dots** (6dp amber/emerald orbs, error halo circles).
- No orange/amber **error copy**. Error uses `textPrimary` or `accentCrimson` at body size — never Groq amber.
- No marketing taglines on the companion home.
- No nested `SecurityDetailCard` stacks. One dialog, short sentences.
- No raw `fontSize` when `MaterialTheme.typography` already has the role.
- Icons: one optical family, `currentColor` / white fill XML, 48dp hit target with 20dp glyph.
- IME docked full-width (not a floating pill in empty chrome). Host field lifts via insets.

---

## Consistency

| Piece | Source |
|---|---|
| Color / type / shape | `DESIGN.md` + `Color.kt` + `Type.kt` |
| Components | Material 3 `IconButton`, `AlertDialog`, lists — themed with Cadence tokens |
| Icons | `res/drawable/ic_*.xml` only |
| Motion | `StiffnessMediumLow`, `DampingRatioNoBouncy`, 150–250ms |

---

## Verify

Light and dark. 48dp targets. CompileDebugKotlin. IME on a **bottom composer** (Messages), not only Keep search.

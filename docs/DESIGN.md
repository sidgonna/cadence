# Cadence design system ("Dusk")

Runtime source of truth: `app/src/main/java/com/gemini/voicetype/ui/theme/Color.kt` and `Theme.kt`.
Motion code: `ui/keyboard/DuskMotion.kt`. Board layout: `ui/keyboard/VoiceKeyboardScreen.kt`.

## 1. Principles

Built on Google's [Gemini AI visual design](https://design.google/library/gemini-ai-visual-design) guidance and Material 3, used as a guide, not copied.

1. **Gradient = energy.** The AI gradient appears only while Cadence works: listening, writing, confirming. At rest the board is quiet neutrals.
2. **Direction.** Moving gradients have a sharp, bright leading edge and a soft tail (the "writing" comet, the logo ring).
3. **Voice ripples.** While listening, a radial light inside the voice pill swells with your voice, and a soft glow rises from the bottom edge (Gemini Live style).
4. **Start and end.** Every motion has a clear start and end. Nothing animates while idle (no battery cost at rest).
5. **Round and soft.** Circles and full-round pills. Few elements. Forgiving: undo is always one tap away.
6. **Accessible first.** 48dp targets, TalkBack labels and states, live status text, Reduce-motion respected, colour never the only signal.

## 2. Color

| Token | Value | Use |
|---|---|---|
| Dusk gradient | `#3B45C4` → `#7C5CFA` → `#C9B6FF` → `#EDE6FF` | Voice pill (listening / writing / commit), edge glow, logo |
| Accent on light | `#4A3FD1` | Icons, selected text, focus (7.6:1 on white) |
| Accent on dark | `#B9A6FF` | Same on dark (9.4:1 on `#121218`) |
| Error | `#B3261E` / dark `#F2B8B5` | Status text and pill outline only |
| Dark board / keys | `#121218` / `#25252F` | Keyboard surface / round keys |
| Light board / keys | `#FBFAFE` / `#EAE8F2` | Same, light |

Distinct from Google's four brand colours on purpose. Light and dark are equal first-class themes; the keyboard follows the Settings theme choice (System / Light / Dark).

## 3. Voice board

```
Rail  (48dp):  [ Smart · Groq ▾ ]      Listening 0:04      [ ⌨ ]
Main  (64dp):  [ ↶ ] [ ↷ ]  (      voice pill      )  [ ⌫ ] [ ↵ ]
```

- **Voice pill** (flex width, 64dp, full round). Tap to start, tap to stop. Idle: neutral fill with a thin gradient rim. Listening: flowing gradient + voice ripple, white Stop disc. Writing: neutral fill with a sharp-edged comet sweeping left to right. Done: short gradient bloom.
- **Undo / redo** of dictated chunks. While listening they become one **Cancel** (discard the take).
- **Delete**: tap = one character, hold = repeat, then whole words.
- **Enter**: performs the field's action (Send, Search, Next) when it has one.
- **Options chip**: one chip opens an in-tree panel with Mode (Smart / Verbatim / Translate), Engine (On phone / Groq / Gemini) and Settings. In password fields it reads "Private · on phone" and the engine is locked.
- **Keyboard key** (rail, right): tap = back to your previous keyboard, hold = keyboard picker.
- No space key: Cadence adds a leading space only when needed, so dictated chunks join cleanly.

Height ~132dp plus navigation bar (old board ~206dp).

## 4. Motion

| Moment | Motion | Timing |
|---|---|---|
| Press any key | Scale 0.90, spring (medium bouncy) | ~150 ms |
| Start listening | Pill fills with gradient; undo/redo morph to Cancel | 160 ms fade + scale |
| Listening | Gradient drifts (speed rises with voice), ripple scales 0.55→1.45 with level, edge glow breathes | Continuous, voice-driven |
| Writing | Comet sweep, sharp leading edge | ~1.2 s per sweep |
| Text lands | Gradient bloom 1→0 | 420 ms, fast-out-slow-in |
| Reduce motion on | Static gradient, no sweep, no drift | — |

Rules: zero allocations in draw (brushes built in `drawWithCache`, moved with translate/scale), phase read only in the draw phase (no recomposition per frame), no Compose `Popup`/`DropdownMenu` in the IME window.

## 5. Type and icons

- Platform Roboto via `MaterialTheme.typography`. Tabular numbers for the timer.
- Icons: custom vectors in `res/drawable/` (Material Symbols paths, Apache-2.0). Never `material-icons-extended` (it blew the APK up before).

## 6. Logo

See [`docs/brand/LOGO.md`](brand/LOGO.md).

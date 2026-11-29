# Cadence design system ("Dusk")

Runtime source of truth: `app/src/main/java/app/cadence/voice/ui/theme/Color.kt` and `Theme.kt`.
Motion code: `ui/keyboard/DuskMotion.kt`. Board layout: `ui/keyboard/VoiceKeyboardScreen.kt`.

## 1. Principles

Built on Google's [Gemini AI visual design](https://design.google/library/gemini-ai-visual-design) guidance and Material 3, used as a guide, not copied.

1. **Gradient = energy.** The AI gradient appears only while Cadence works: listening, writing, confirming. At rest the board is quiet neutrals.
2. **Direction.** Moving gradients have a sharp, bright leading edge and a soft tail (the "writing" comet, the logo ring).
3. **Voice drives the motion.** Nothing moves on a timer while listening. The pill breathes with your loudness, the gradient flows only while sound comes in, a wave inside the pill follows 9 live pitch bands, and a soft glow rises from the bottom edge (Gemini Live style). Silence means stillness.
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

Distinct from Google's four brand colours on purpose. Light and dark are equal first-class themes; the keyboard follows the Settings theme choice (System / Light / Dark), picked from the half-circle icon in the Settings header.

Settings sheets (security, engine setup) blur the page behind them (Compose `Modifier.blur`, Android 12+; plain dim below) and share one layout: icon + title, short labels, one note line, start-aligned link. This applies to the Settings activity only; the IME window never blurs or dims.

## 3. Voice board

```
Rail  (48dp):  [ Smart · Groq ▾ ]      Listening 0:04      [ ⌨ ]
Main  (64dp):  [ ↶ ] [ ↷ ]  (      voice pill      )  [ ⌫ ] [ ↵ ]
```

- **Voice pill** (flex width, 64dp, full round). Tap to start, tap to stop. Idle: neutral fill with a thin gradient rim. Listening: voice-driven gradient and spectrum wave, white Stop disc. Writing: a sharp-edged comet that pulses with your own take. Done: the pill collapses into a text cursor and springs back.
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
| Listening | Pill size springs with loudness (90–100% width, 84–100% height); gradient travels only with sound; wave from 9 pitch bands (90 Hz–5 kHz, lows in the centre); edge glow height = loudness | Voice-driven only; 50 ms attack, 250 ms release; spring stiffness 190, damping 0.62 |
| Writing | Comet with a sharp leading edge; brightness replays the take's loudness envelope | 1.1 s per pass |
| Text lands | Pill collapses to a 6 dp cursor, then springs back to rest; mic glyph returns last | ~0.9 s |
| Idle | Nothing moves; the frame loop stops | — |
| Reduce motion on | Static gradient while listening, no wave, no springs | — |

Rules: zero allocations in draw (brushes and the wave `Path` built in `drawWithCache`; the path is rewound each frame), motion values read only in draw / `graphicsLayer` lambdas (no recomposition per frame), no Compose `Popup`/`DropdownMenu` in the IME window.

Voice features come from `audio/VoiceSpectrum.kt`: a 512-point FFT on the audio thread (32 ms blocks, buffers allocated once). Only loudness and band numbers reach the UI, never audio. Interactive reference: `docs/motion-lab.html`.

## 5. Type and icons

- Platform Roboto via `MaterialTheme.typography`. Tabular numbers for the timer.
- Icons: the Cadence icon set (`docs/brand/ICONS.md`): 24 px grid, 2 px round stroke, generated by `docs/brand/icons/build_icons.py` into `res/drawable/`. Never `material-icons-extended` (it blew the APK up before).

## 6. Logo

See [`docs/brand/LOGO.md`](brand/LOGO.md).

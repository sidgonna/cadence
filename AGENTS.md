# AGENTS.md — rules for AI agents working on Cadence

Cadence is an Android **voice keyboard (IME)**: speak, text is committed into the focused field via `InputConnection`. Not a chatbot, not QWERTY. Package/namespace `app.cadence.voice` (chosen 29 Nov 2026; never change it after a public release, it breaks updates).

Read first: `docs/ARCHITECTURE.md`, `docs/DESIGN.md`, `docs/THREAT_MODEL.md`.

## Every change: Simple, Fast, Safe

1. **Simple** — fewest controls that do the job. No nested cards, no status spam, no debug chrome. Extra UI goes in in-tree overlays.
2. **Fast** — IME opens instantly, draws smoothly, APK stays ~11 MB (release build 29 Nov 2026: 10.6 MiB); never let it grow without a reason. Never add `material-icons-extended`.
3. **Safe** — voice and keys are sensitive. See the security rules below.

## Hard rules (do not undo)

| Rule | Why |
|---|---|
| No Compose `Popup` / `DropdownMenu` inside the IME | Opens a second window: keyboard hides and relaunches in a loop. Use in-tree `AnimatedVisibility` + `matchParentSize()` |
| IME window stays transparent: no `FLAG_BLUR_BEHIND`, no `FLAG_DIM_BEHIND`, `dimAmount = 0` | Otherwise the host app turns into a black box |
| Don't change `onComputeInsets` without testing WhatsApp + Notes on a phone | Breaks host layout |
| Zero allocations in draw code. Build `Brush`/`Path` in `drawWithCache` or `remember`; move with translate/scale | Jank while recording |
| Read animation phases in the draw phase only (lambdas), never as composition state per frame | Avoids recomposing every frame |
| No motion while idle; respect Reduce motion (`ANIMATOR_DURATION_SCALE == 0`) | Battery, accessibility |
| Every control ≥ 48dp, has a TalkBack label and role | Accessibility |
| Icons: only the Cadence set in `res/drawable/`, added through `docs/brand/icons/build_icons.py` (spec in `docs/brand/ICONS.md`); no emoji or icon libraries | One look, APK size, OEM rendering |
| No analytics, ads, crash SDKs, or Cadence backend | Privacy promise in `PRIVACY.md` |
| Don't claim the APK is < 5 MB while Vosk native libs ship | Honesty |

## Security rules

- API keys: only in `EncryptedSharedPreferences` (Keystore AES-256-GCM). Fail closed: never fall back to plaintext. Never log keys, transcripts, or URLs with keys. Masked by default; `FLAG_SECURE` where keys show.
- Audio: one owned buffer in `AudioRecorderManager`, zeroed on stop/cancel; caller zeros the WAV after dispatch (`Arrays.fill(…, 0)` in `finally`). Max 3 minutes per take.
- **Password/PIN fields never go to a cloud engine.** Routing lives in `domain/TranscriptionRouter.kt` (keep its tests green).
- Network: HTTPS only, system CAs, keys in headers (never query strings). Allowed hosts: `generativelanguage.googleapis.com`, `api.groq.com`, `alphacephei.com` (model download only).
- Offline model: SHA-256 checked, extracted only via `engine/SafeUnzip.kt`.
- Release logs: R8 strips `Log.v/d/i/w`. Use `Log.e` only for real failures, with no user content.
- Exported components: only the launcher activity and the IME service (guarded by `BIND_INPUT_METHOD`).
- Never commit `keystore.properties`, `*.jks`, `*.keystore`, `local.properties`.

## Design rules (short)

"Dusk" system, see `docs/DESIGN.md`: calm neutrals at rest; the indigo→violet→lilac gradient appears only while listening / writing / confirming; directional gradients have a sharp leading edge and a soft tail; round shapes; light and dark both first-class. Material 3 is a guide, not a template.

## Verify before saying "done"

```bash
./gradlew compileDebugKotlin        # every change
./gradlew testDebugUnitTest         # logic changes
./gradlew :app:assembleRelease      # deps / native / R8 changes: record APK size
```

On Windows: set `JAVA_HOME` to a JDK 17 first and use `gradlew.bat`.

IME UI is not done until checked on a real phone (`adb devices` non-empty) in a host app (WhatsApp/Notes), light and dark, with TalkBack once.

## Human gates

Ask the owner before: publishing (push to `main`, GitHub Releases, Play), deleting user-facing features, spending money, changing brand colours or the package id.

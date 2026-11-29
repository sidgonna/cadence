# Testing

| Layer | What | Command |
|---|---|---|
| Unit (JVM) | Router (password rule), spacing, undo history, formatter guard, safe unzip, Vosk helpers, format gate, Gemini payloads | `./gradlew testDebugUnitTest` |
| Compile | Every change | `./gradlew compileDebugKotlin` |
| Release build | Deps / native / R8 changes; record APK size | `./gradlew :app:assembleRelease` |
| Phone QA | IME UI changes | Checklist below |

## Phone QA checklist (before calling IME UI done)

1. `adb devices` shows a phone. Install: `adb install -r app/build/outputs/apk/debug/app-debug.apk`.
2. In WhatsApp or Notes: board floats over the app, no black scrim, app content not covered oddly.
3. Idle → tap pill → speak → tap: gradient flows and reacts to voice, Writing comet, text lands with one space.
4. Undo removes the last dictated chunk; Redo puts it back; typing by hand then Undo does nothing harmful.
5. Cancel (✕) while listening discards the take.
6. Password field (e.g. a login form): chip shows "Private · on phone"; with no offline model, dictation is refused with a message.
7. Options chip: mode and engine change; Settings opens.
8. Light and dark (Settings theme toggle and System).
9. TalkBack on: every key is announced and activatable, status changes are read out.
10. Developer options → Animator duration scale off: no motion, everything still works.

Screenshots for docs go in `docs/images/`. Never commit screenshots of unmasked API keys.

# Cadence audit — 29 Nov 2026

Scope: security, privacy, functionality, accessibility, resources, design, repo. Audited commit `11ab7e8` (`main`). Fixes are on branch `claude/audit-redesign`.
Line links point at the audited code on `main`.

Legend: **Fixed** = done on this branch. **Open** = needs a decision or your laptop/phone.

## Security

| # | Sev | Gap | Where (main) | Status |
|---|---|---|---|---|
| S1 | High | **Zip Slip** when extracting the offline model: an entry like `../../shared_prefs/x.xml` could write outside the model folder. No size cap (zip bomb). | [`OnDeviceSttManager.kt#L245`](https://github.com/sidgonna/cadence/blob/main/app/src/main/java/com/gemini/voicetype/engine/OnDeviceSttManager.kt#L245) | Fixed: `engine/SafeUnzip.kt` (canonical-path check, `..` rejected, 200 MB / 2,000-file caps) + `SafeUnzipTest` |
| S2 | High | Downloaded model is **not integrity-checked** before the native (C++) Vosk loader parses it. | [`OnDeviceSttManager.kt#L28`](https://github.com/sidgonna/cadence/blob/main/app/src/main/java/com/gemini/voicetype/engine/OnDeviceSttManager.kt#L28) | Fixed in code (SHA-256 check, temp folder + atomic swap). **Open:** the pinned hash value `MODEL_SHA256` must be filled from a verified download (release task) |
| S3 | Med | Android 12+ still does **device-to-device transfer** with `allowBackup="false"`; no `dataExtractionRules`. | [`AndroidManifest.xml#L9`](https://github.com/sidgonna/cadence/blob/main/app/src/main/AndroidManifest.xml#L9) | Fixed: `res/xml/data_extraction_rules.xml` excludes everything |
| S4 | Med | Release keeps `Log.i` / `Log.w` (models, byte sizes, timings, keyboard package names in logcat). | [`proguard-rules.pro#L31`](https://github.com/sidgonna/cadence/blob/main/app/proguard-rules.pro#L31) | Fixed: R8 strips `v/d/i/w` |
| S5 | Med | Connection pre-warm sent the **Gemini API key on every keyboard open**, and spawned a new coroutine scope each time. | [`GeminiApiClient.kt#L241`](https://github.com/sidgonna/cadence/blob/main/app/src/main/java/com/gemini/voicetype/api/GeminiApiClient.kt#L241) | Fixed: key-less warm-up, at most once a minute, one scope |
| S6 | Med | Groq "formatter" LLM could **follow instructions spoken in the dictation** or answer questions instead of formatting. | [`GroqApiClient.kt#L159`](https://github.com/sidgonna/cadence/blob/main/app/src/main/java/com/gemini/voicetype/api/GroqApiClient.kt#L159) | Fixed: speech-is-data instruction + `api/FormatterGuard.kt` falls back to the raw transcript + test |
| S7 | Med | Release is signed with the **debug key** (anyone can sign an "update"). | [`build.gradle.kts#L34`](https://github.com/sidgonna/cadence/blob/main/app/build.gradle.kts#L34) | Fixed in build: reads a local, git-ignored `keystore.properties`. **Open:** create the real key on your laptop (release task) |
| S8 | Low | Legacy plaintext prefs were cleared with `apply()` but the file stayed. | [`PreferencesManager.kt#L129`](https://github.com/sidgonna/cadence/blob/main/app/src/main/java/com/gemini/voicetype/data/PreferencesManager.kt#L129) | Fixed: `commit()` + `deleteSharedPreferences` |
| S9 | Low | `security-crypto 1.1.0-alpha06` is deprecated by AndroidX. Works, but no future fixes. | [`build.gradle.kts#L78`](https://github.com/sidgonna/cadence/blob/main/app/build.gradle.kts#L78) | **Open (later):** move to Keystore + Tink directly. Not urgent |

## Privacy

| # | Sev | Gap | Where (main) | Status |
|---|---|---|---|---|
| P1 | High | **Password fields sent audio to Gemini/Groq** whenever a key was set. | [`GeminiInputMethodService.kt#L338`](https://github.com/sidgonna/cadence/blob/main/app/src/main/java/com/gemini/voicetype/service/GeminiInputMethodService.kt#L338) | Fixed: `domain/TranscriptionRouter.kt` — password/PIN = offline only, or "please type" + tests |
| P2 | High | **No privacy policy**, no in-app disclosure before audio goes to a cloud engine (Play requires both). | — | Fixed: `PRIVACY.md`, disclosure line in Gemini/Groq key dialogs, "Privacy policy" link in Settings |
| P3 | Med | Recorder's `ByteArrayOutputStream` kept **hidden copies of voice** in memory (grow + `reset()` never wipes). | [`AudioRecorderManager.kt#L33`](https://github.com/sidgonna/cadence/blob/main/app/src/main/java/com/gemini/voicetype/audio/AudioRecorderManager.kt#L33) | Fixed: one owned buffer, zeroed on stop/cancel/grow |
| P4 | Med | README claimed traffic only to 2 hosts; the model download host (`alphacephei.com`) was not disclosed. | old `README.md` | Fixed: README + PRIVACY list all 3 hosts |
| P5 | Low | No `SECURITY.md` (how to report a vulnerability privately). | — | Fixed: `SECURITY.md` (GitHub private advisories) |
| P6 | Info | Gemini base64 request string can't be zeroed (Java strings are immutable); lives until GC. | `GeminiApiClient.kt` | Accepted, documented in threat model |

## Functionality and resources

| # | Sev | Gap | Where (main) | Status |
|---|---|---|---|---|
| F1 | High | **No recording limit**: RAM grows without bound; long takes exceed the cloud inline-audio limit and fail. | [`AudioRecorderManager.kt#L33`](https://github.com/sidgonna/cadence/blob/main/app/src/main/java/com/gemini/voicetype/audio/AudioRecorderManager.kt#L33) | Fixed: 3-minute cap (~5.8 MB), auto-stops and transcribes |
| F2 | High | Groq formatter `max_tokens = 512` **silently cut long dictation**. | [`GroqApiClient.kt#L180`](https://github.com/sidgonna/cadence/blob/main/app/src/main/java/com/gemini/voicetype/api/GroqApiClient.kt#L180) | Fixed: budget scales with length (up to 4,096) |
| F3 | Med | Stop/cancel released `AudioRecord` while the reader thread could still be inside `read()` (native crash risk). | [`AudioRecorderManager.kt#L168`](https://github.com/sidgonna/cadence/blob/main/app/src/main/java/com/gemini/voicetype/audio/AudioRecorderManager.kt#L168) | Fixed: stop → join reader → release |
| F4 | Med | Offline model (~70 MB native RAM) **preloaded on every keyboard start**, even with a cloud engine, and never freed. | [`GeminiInputMethodService.kt#L115`](https://github.com/sidgonna/cadence/blob/main/app/src/main/java/com/gemini/voicetype/service/GeminiInputMethodService.kt#L115) | Fixed: loads only when it may be used; freed after 2 min hidden; `Model.close()` on delete |
| F5 | Med | Interrupted download could leave a **half model that counts as installed** (`conf OR am`). Response/stream leaks on errors. | [`OnDeviceSttManager.kt#L58`](https://github.com/sidgonna/cadence/blob/main/app/src/main/java/com/gemini/voicetype/engine/OnDeviceSttManager.kt#L58), [`#L162`](https://github.com/sidgonna/cadence/blob/main/app/src/main/java/com/gemini/voicetype/engine/OnDeviceSttManager.kt#L162) | Fixed: staging folder + ready marker, `use {}` everywhere |
| F6 | Med | Keyboard **ignored the theme setting** (always followed system). | [`GeminiInputMethodService.kt#L214`](https://github.com/sidgonna/cadence/blob/main/app/src/main/java/com/gemini/voicetype/service/GeminiInputMethodService.kt#L214) | Fixed; default theme is now System |
| F7 | Med | Always appended a **trailing space** ("Hi ." and dangling spaces before Send). | [`GeminiInputMethodService.kt#L640`](https://github.com/sidgonna/cadence/blob/main/app/src/main/java/com/gemini/voicetype/service/GeminiInputMethodService.kt#L640) | Fixed: `domain/SmartSpacing.kt` adds a leading space only when needed + tests |
| F8 | Med | No undo/redo for dictation. | — | Added: `domain/DictationHistory.kt` (RAM only, safe: checks text before deleting) + tests |
| F9 | Low | Three separate OkHttp clients (3 pools, 3 thread pools). | [`GeminiApiClient.kt#L223`](https://github.com/sidgonna/cadence/blob/main/app/src/main/java/com/gemini/voicetype/api/GeminiApiClient.kt#L223), [`GroqApiClient.kt#L33`](https://github.com/sidgonna/cadence/blob/main/app/src/main/java/com/gemini/voicetype/api/GroqApiClient.kt#L33) | Fixed: `api/CadenceHttp.kt` shared core |
| F10 | Low | Haptics setting stored but ignored by the keyboard. | [`PreferencesManager.kt#L174`](https://github.com/sidgonna/cadence/blob/main/app/src/main/java/com/gemini/voicetype/data/PreferencesManager.kt#L174) | Fixed |
| F11 | Info | `targetSdk 34`: Google Play needs 35+ for new apps. GitHub-only release is fine. | [`build.gradle.kts#L13`](https://github.com/sidgonna/cadence/blob/main/app/build.gradle.kts#L13) | **Open:** only if you go to Play Store |
| F12 | Info | Package id `com.gemini.voicetype` uses Google's product name; Play may reject it as implying affiliation. Changing it later breaks updates. | [`build.gradle.kts#L11`](https://github.com/sidgonna/cadence/blob/main/app/build.gradle.kts#L11) | Fixed: renamed to `app.cadence.voice` (owner decision, 29 Nov 2026) |

## Accessibility

| # | Gap | Where (main) | Status |
|---|---|---|---|
| A1 | Delete and Space keys used raw gestures: **TalkBack could not activate them**. | [`VoiceKeyboardScreen.kt#L687`](https://github.com/sidgonna/cadence/blob/main/app/src/main/java/com/gemini/voicetype/ui/keyboard/VoiceKeyboardScreen.kt#L687), [`#L366`](https://github.com/sidgonna/cadence/blob/main/app/src/main/java/com/gemini/voicetype/ui/keyboard/VoiceKeyboardScreen.kt#L366) | Fixed: button roles + click/long-click actions |
| A2 | Status/errors not announced; mic had no state description. | `VoiceKeyboardScreen.kt` | Fixed: live region status, state descriptions ("Listening", "Writing") |
| A3 | No Reduce-motion support. | `NeuralExpressiveVisualizer.kt` (removed) | Fixed: static gradient when animations are off |
| A4 | Emoji in status strings ("⚙"). | `GeminiInputMethodService.kt` | Fixed: plain words |

## Design

| # | Gap | Status |
|---|---|---|
| D1 | Board was 3 rows (~206dp), 8 controls, two dropdown pills; not the Gemini-Live simplicity you want. | Redesigned: 2 rows (~132dp), one options chip, undo/redo, cancel while listening. See `docs/DESIGN.md` |
| D2 | Motion: a thin line wave; no gradient energy, no direction, no voice ripple. | New "Dusk" motion: flowing gradient, radial voice ripple, sharp-edged writing comet, edge glow, commit bloom. `ui/keyboard/DuskMotion.kt` |
| D3 | Logo: abstract C + capsule, teal; no themed-icon (monochrome) layer. | New mark + monochrome layer. `docs/brand/LOGO.md` |
| D4 | Settings screen keeps the older look (works, not redesigned). | **Open:** follow-up task (Antigravity) to restyle Settings in Dusk |

## Repo (KISS)

Removed: `DESIGN_AUDIT.md`, `GEMINI.md`, `IDEA.md`, `PRODUCT.md`, `docs/USER_FLOWS.md`, `.agents/rules/*` (folded into `AGENTS.md`), `audit_screenshots/` (7.5 MB of old-UI screenshots + capture scripts). Moved `ARCHITECTURE.md`, `DESIGN.md`, `THREAT_MODEL.md` into `docs/`. Root now: `README`, `PRIVACY`, `SECURITY`, `LICENSE`, `AGENTS`.

## Verification

- 20 new JVM unit tests (router, spacing, history, formatter guard, safe unzip): pass (run 29 Nov, cloud).
- Full Android build, existing tests, APK size and on-phone QA: **Open**, run on your laptop (see PR checklist).

# Cadence Voice Keyboard — Architecture

**Product:** Cadence / Cadence Voice Keyboard  
**Package:** `app.cadence.voice`  
**Role:** System **voice Input Method (IME)** — speak into any app. Not a chatbot. Not QWERTY.  
**Surfaces:** `InputMethodService` keyboard + companion settings `Activity`.

Maps Google’s recommended Android app architecture onto an IME. Cadence window locks override generic Material.

---

## 1. System context (IMF)

Android’s Input Method Framework has three parties ([InputMethodManager](https://developer.android.com/reference/android/view/inputmethod/InputMethodManager)):

| Party | Cadence component | Notes |
| --- | --- | --- |
| Input method manager | System `InputMethodManager` | Binds one IME at a time; arbitrates focus |
| Input method (IME) | `GeminiInputMethodService` | `Service` + `BIND_INPUT_METHOD`; single IME window |
| Client apps | Any focused editor | Talk only via `InputConnection` |

**Cadence entry points (manifest):**

- `MainActivity` — launcher + `android:settingsActivity` from `res/xml/method.xml`
- `GeminiInputMethodService` — `android.view.InputMethod`, subtype `imeSubtypeMode="voice"`

---

## 2. Layered architecture (Google → Cadence)

Google recommends at least **UI** + **Data**, optional **Domain**, UDF, coroutines/flows ([Guide to app architecture](https://developer.android.com/topic/architecture)). For this size: **packages inside one `:app` module**.

```
UI layer
  IME: VoiceKeyboardScreen + visualizer
  Companion: MainActivity / SettingsScreen
  Theme: CadenceTheme (Color.kt + DESIGN.md)

Domain (pure Kotlin, unit-tested)
  TranscriptionRouter: engine choice + password rule
  DictationHistory: undo / redo
  SmartSpacing: joins chunks to existing text

Data layer
  PreferencesManager (encrypted prefs)
  GeminiApiClient / GroqApiClient
  OnDeviceSttManager (Vosk)
  AudioRecorderManager (PCM/WAV)
```

| Layer | Owns | Must not own |
| --- | --- | --- |
| **UI — IME** | Capsule chrome, overlays, haptics, visualizer, `InputConnection` helpers | HTTP, Vosk load, preference crypto |
| **UI — Settings** | Keys, mode/model, theme, mic permission, Vosk download | Live `commitText` into other apps |
| **Domain** | Engine selection, fallback, mode mapping | Window flags, Compose layout |
| **Data** | Encrypted prefs, network STT, model files, PCM→WAV | IME insets / glass drawing |

**IME vs companion:** same data layer, two UI hosts. Prefs are SSOT. IME reads on `onStartInputView`; settings writes apply immediately.

Keep **single `:app` module** unless a second binary or Play Feature Delivery is proven ([modularization](https://developer.android.com/topic/modularization)).

---

## 3. Runtime package map

```
app/
  src/main/java/app/cadence/voice/
    service/     GeminiInputMethodService
    domain/      TranscriptionRouter, DictationHistory, SmartSpacing
    ui/keyboard/ VoiceKeyboardScreen, DuskMotion, KeyboardModels
    ui/settings/ MainActivity
    ui/theme/    Color, Theme, Type
    audio/       AudioRecorderManager (owned PCM buffer), VoiceSpectrum (live loudness + pitch bands for the motion)
    api/         CadenceHttp (shared OkHttp), GeminiApiClient, GroqApiClient, FormatterGuard
    engine/      OnDeviceSttManager, SafeUnzip, OnDeviceFormatGate, VoskTranscript
    data/        PreferencesManager, TranscriptionMode
  res/xml/method.xml
  res/drawable/  custom vectors only
```

Recommended evolution (still one module): repositories + `TranscribeUseCase`. Do not add Gradle modules for “clean arch.”

---

## 4. End-to-end data flow

```
User taps mic (IME UI)
  → AudioRecorderManager.startRecording()
  → AudioRecord 16 kHz mono PCM16 → amplitude → visualizer
User taps stop
  → stopRecording() → RIFF/WAV bytes
  → TranscriptionRouter.route(selected engine, password field?, keys, offline model?)
       password field → On-device only (or blocked)
       else selected engine, falling back by available keys / offline model
  → success text
  → SmartSpacing.join(textBeforeCursor, text) → InputConnection.commitText
  → DictationHistory.push (RAM only; not for password fields)
  → wipe audio buffer (Arrays.fill 0)
```

All text to the host editor goes through **`InputConnection` only**. Never inject text via accessibility or overlays.

| Path | Endpoint & payload |
| --- | --- |
| Primary (`gemini-3.5-transcribe`) | `POST …/v1beta/interactions` with inline `audio/wav`, `store: false`, and `transcription_config.mode` (`smart` / `verbatim`) |
| Translate & Flash fallback (`gemini-3.5-flash` / `gemini-2.5-flash`) | `POST …/v1beta/models/{model}:generateContent` with minimal thinking config |

Confirm against https://ai.google.dev/gemini-api/docs/transcribe before changing the client. UI/IME layers stay unchanged when the client is swapped.

---

## 5. IME window rules (hard)

Also listed in `AGENTS.md`.

| Rule | Do | Don’t |
| --- | --- | --- |
| Overlays | In-tree `AnimatedVisibility` + `Modifier.matchParentSize()` | Compose `DropdownMenu` / `Popup` in IME |
| Window chrome | Transparent IME window; glass **only** on capsule | `FLAG_BLUR_BEHIND`, `FLAG_DIM_BEHIND`, `dimAmount > 0` |
| Insets | Keep current `onComputeInsets` | Change insets without phone QA (WhatsApp/Notes) |
| Icons | Custom vectors in `res/drawable/` | `material-icons-extended` |
| Draw loop | Zero alloc in `Canvas` / draw path | Allocating paints/paths per frame |
| Recording | Cancel mic + jobs on `onFinishInputView` / `onDestroy` | Leave AudioRecord running when keyboard hides |

---

## 6. Build / binary

| Concern | Cadence policy |
| --- | --- |
| Modules | Single `:app` |
| ABIs | `arm64-v8a` only |
| R8 | Release minify + shrink on |
| Size | ~**11 MB** release APK with Vosk (10.6 MiB, 29 Nov 2026) — **do not claim &lt;5 MB while Vosk is present** |
| Signing | Local `keystore.properties` (git-ignored); falls back to debug key when absent |
| min/target | minSdk 26, compile/target 34 (track Play target API 36 gate) |
| Network | HTTPS only, one shared OkHttp pool; `INTERNET` + `RECORD_AUDIO` + `VIBRATE` |
| Backup | `allowBackup=false` + `dataExtractionRules` (no D2D transfer) |

---

## 7. What NOT to add

| Anti-pattern | Why |
| --- | --- |
| Extra processes / “IME microservice” | IMF already isolates the IME |
| Feature Gradle modules “because clean arch” | Wrong size |
| Analytics / ads / crash SDKs | APK + privacy on an IME |
| Chatbot / agent UI in the keyboard | Product is dictation → `commitText` |
| Full QWERTY as core | Out of scope |
| `material-icons-extended` | DEX/APK explosion |
| Background always-on mic | Policy risk |
| Accessibility-based text injection | Bypasses IMF |

---

## 8. Dependency direction

```
ui/keyboard  →  (callbacks)  service  →  domain/data
ui/settings  →  data/engine
api/engine/audio/data  ↛  ui
```

Constructor injection later (manual). Do not install Hilt unless DI already exists.

---

## 9. Sources

- https://developer.android.com/topic/architecture
- https://developer.android.com/topic/architecture/recommendations
- https://developer.android.com/develop/ui/views/touch-and-input/creating-input-method
- https://developer.android.com/reference/android/inputmethodservice/InputMethodService
- https://developer.android.com/topic/modularization
- https://developer.android.com/google/play/requirements/64-bit

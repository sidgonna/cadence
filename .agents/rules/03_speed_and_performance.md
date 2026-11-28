# Rule 03: Speed, Performance & Binary Footprint Mandates

Speed is a foundational promise of Cadence: instantaneous launch, 120fps fluid rendering, and ultra-low transcription latency.

---

## 1. Binary Footprint Economy

- **Honest size:** release with Vosk native libs is ~**18.6 MB**. A under-5 MB ceiling applies only to a cloud-only (no Vosk `.so`) variant. Do not restate that ceiling while Vosk is bundled.
- **Hard ban on bloat libraries:**
  - NEVER import `androidx.compose.material:material-icons-extended`.
  - All icons must be custom vector XML drawables in `res/drawable/` (typically < 2 KB each). Missing glyphs: import individual Apache-2.0 Material Symbols SVGs, not a font/icon pack.
- **R8 (release only):**
  - `isMinifyEnabled = true` and `isShrinkResources = true` must remain enabled for **release**.
  - Use `proguard-android-optimize.txt` + `proguard-rules.pro`.
  - Keep rules must preserve Vosk JNI and security-crypto; prefer tighter keeps over blanket OkHttp keeps when next touching R8.
- **ABI filtering:**
  - `ndk { abiFilters.addAll(listOf("arm64-v8a", "armeabi-v7a")) }`.
  - Do not bundle x86/x86_64 in release.
  - **Play 64-bit:** `arm64-v8a` must ship whenever native code ships.

### Size verification (when changing deps or native assets)

```bat
cmd.exe /c "set JAVA_HOME=C:\Program Files\Eclipse Adoptium\jdk-17.0.16.8-hotspot&& .\gradlew.bat :app:assembleRelease"
```

Record APK byte size from `app/build/outputs/apk/release/`.

---

## 2. 120 FPS Rendering & Zero-Allocation Draw Loops

- **Golden rule:** Zero object allocations inside `Canvas { ... }` or `onDraw` blocks.
- NEVER call `Path()`, `Paint()`, or `Brush.*` inside a Compose draw scope or `Canvas` lambda.
- Pre-allocate `Path` objects in `remember { ... }` or class fields and reuse via `.rewind()` or `.reset()`.
- Cache gradient brushes outside the frame loop.
- Spring physics: `spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioNoBouncy)`.
- Emulator FPS is not evidence. Device feel on the attached phone (last audit: Vivo V2207).

---

## 3. Low-Latency Transcription Pipeline

- **Gemini 3.5 Transcribe:**
  - Model ID `gemini-3.5-transcribe` is real. Official unary path is the **Interactions API** (`/v1beta/interactions`), not `generateContent`.
  - Cadence currently posts `generateContent`; 404 + Flash failover is a **known bug**. Re-verify against ai.google.dev transcribe docs before changing the client.
  - Direct 16 kHz PCM WAV byte dispatch. No extra STT proxy.
- **Gemini 3.5 Flash:**
  - Always configure `thinkingConfig: { thinkingBudget: 0 }` or `thinkingLevel: "MINIMAL"`.
- **Groq Whisper Large v3 Turbo:**
  - Multipart HTTP on `Dispatchers.IO`.
- Never block the main thread with audio buffer serialization, Keystore crypto, or network.
- Payload/mode/prompt construction must stay pure-JVM testable (`testDebugUnitTest`) without hitting the network.

---

## 4. Baseline Profiles & Macrobenchmark (later)

Do not block IME work on a benchmark module. When added: `profileable` app; generate on a non-obfuscated variant; ship into minified release; measure on physical hardware.

---

## 5. Performance-adjacent security

- No analytics/telemetry SDKs.
- Wipe PCM buffers after dispatch (`Arrays.fill`) — security first, also avoids retaining large byte[] longer than needed.

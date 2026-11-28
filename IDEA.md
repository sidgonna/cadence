### Project Brief: Cadence (Gemini Voice Type)

**What It Is:**  
A dedicated Android voice-typing keyboard (Input Method Editor). It is **not** a chatbot or conversational assistant—it is a fast, floating keyboard capsule whose sole job is transcribing your voice directly into whatever app you are currently using (WhatsApp, Slack, Notes, browser, etc.).

---

### How It Works
1. Tap any text field on your phone.
2. Switch to the keyboard and tap the glowing center **Mic**.
3. Speak naturally, tap **Stop**, and your text is instantly inserted into the text field.
4. Tap the `[ ⌨ ]` key to instantly switch back to Gboard when you want to type manually.

---

### Key Capabilities
- **3 Speech Engines (Bring Your Own Key or Go Offline):**
  - **Google Gemini**: Uses your Google AI Studio API key for high-accuracy dictation.
  - **Groq Whisper Turbo**: Ultra-low latency (~150ms) cloud transcription + Llama 8B formatting.
  - **On-Device (Offline)**: Runs a local Kaldi model directly on your phone with zero internet required.
- **3 Dictation Modes:**
  - **Smart**: Strips filler words (*"um", "uh"*), auto-fixes punctuation/casing, and formats lists as bullet points.
  - **Verbatim**: Exact word-for-word transcript without alterations.
  - **Translate**: Speak in any language, output directly in your target language.
- **Privacy & Security First:**
  - All API keys are encrypted in hardware via Android Keystore (AES-256-GCM).
  - Audio RAM buffers are overwritten with zeros immediately after sending.
  - Zero third-party telemetry, ads, or tracking proxies.

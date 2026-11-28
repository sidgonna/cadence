# GEMINI.md — Cadence (Antigravity + Hermes)

3-pillar triage on every prompt: Simplicity, Speed, Quality. Then code.

## Bans
- No `material-icons-extended`.
- No `DropdownMenu` / `Popup` in the IME — in-tree overlays only.
- No IME blur/dim (`dimAmount = 0f`).
- No plaintext API keys on screen or in logs.
- No emoji icons.
- Do not claim release APK &lt; 5 MB while Vosk native libs are in the binary.

## Gemini models
- `gemini-3.5-transcribe` is real. Use **Interactions API** for it.
- `generateContent` + that model ID can 404; Flash failover is a workaround, not the design.
- Flash paths: `thinkingBudget = 0` / `thinkingLevel = MINIMAL`.

## Verify
`JAVA_HOME` = Eclipse Adoptium JDK 17, then `.\gradlew.bat compileDebugKotlin`.

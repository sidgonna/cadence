# Cadence testing strategy

Product: **Cadence Voice IME** (`com.gemini.voicetype`). One-engineer pyramid. **No Hilt** unless the app already has DI. Prefer **fakes over mocks**.

## Baseline

| Layer | Status |
|---|---|
| Local unit | `GeminiPayloadTest.kt` (JUnit4) |
| `androidTest` | Missing (runner/Espresso deps only) |
| Compose UI test | `ui-test-manifest` present; `ui-test-junit4` absent until first UI test |
| Robolectric / UIAutomator / Baseline Profiles | Absent |
| Manual QA | `adb` + host app + screencap → `audit_screenshots/` |

## Now

1. Every change: `compileDebugKotlin` (see `AGENTS.md`).
2. Logic changes: `testDebugUnitTest`.
3. IME UI-done: `adb devices` must be non-empty (last audit: Vivo V2207). Keepers only in `audit_screenshots/`. Never PNG in repo root.
4. Dep/native/R8 change: `:app:assembleRelease` and record honest size (~18.6 MB with Vosk).

## Next

- Compose `ui-test-junit4` for **settings** only, with fake state.
- Interfaces + fakes for API/prefs (no Hilt).
- Optional `scripts/verify.bat` chaining compile + unitTest.

## Later (Play)

- UIAutomator E2E (~5 journeys) on a device.
- Macrobenchmark + Baseline Profiles on physical hardware.
- Real upload signing; target API 36 before Play’s gate.

## Commands

```bat
set JAVA_HOME=C:\Program Files\Eclipse Adoptium\jdk-17.0.16.8-hotspot
.\gradlew.bat compileDebugKotlin
.\gradlew.bat testDebugUnitTest
.\gradlew.bat :app:assembleRelease
```

Device required:

```bat
.\gradlew.bat connectedDebugAndroidTest
```

## Sources

- https://developer.android.com/training/testing/fundamentals
- https://developer.android.com/develop/ui/compose/testing
- https://developer.android.com/training/testing/ui-automator
- https://developer.android.com/topic/performance/reduce-apk-size

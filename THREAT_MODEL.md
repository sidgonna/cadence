# Cadence Voice IME — Threat Model

**Product:** Cadence Voice IME (`com.gemini.voicetype`)  
**Scope:** On-device IME + mic capture + optional cloud STT (Gemini / Groq) + user-supplied API keys  
**Authority:** Google-public Android + Play docs only  
**Status:** Engineering SoT. Release currently uses **debug signing** (not Play-ready).

Operational locks: `.agents/rules/05_zero_vulnerability_security.md`.

---

## 1. Assets

| Asset | Sensitivity | Where it lives |
|---|---|---|
| Microphone PCM / WAV | High | RAM (`AudioRecorderManager`, IME job); briefly on wire |
| User API keys (Gemini, Groq) | High | `EncryptedSharedPreferences` + Keystore `MasterKey` |
| Transcribed text | High | RAM; `InputConnection.commitText`; must not be Logcat |
| Host-field context | High if password/PII | `EditorInfo` / `InputConnection` |
| Model / mode prefs | Low–Medium | Encrypted prefs |
| On-device Vosk model | Low | App-private storage |

---

## 2. Trust boundaries

| Boundary | Inside | Outside |
|---|---|---|
| App sandbox UID | Cadence process, private files, Keystore-backed prefs | Other apps, adb, backups |
| IME system binding | System IME framework via `BIND_INPUT_METHOD` | Only system may bind IME service |
| Host app editor | Cadence commits text via `InputConnection` | Host app process |
| Device ↔ cloud | OkHttp TLS to provider hosts | Network path, provider servers |

**Trusted endpoints (direct TLS only):** `generativelanguage.googleapis.com`, `api.groq.com`  
**Forbidden:** analytics SDKs, crash proxies, Cadence backends, cleartext HTTP

---

## 3. Attackers

| Actor | Goals |
|---|---|
| On-device malware | Keys, audio, IPC to exported components |
| Backup / adb backup | Extract prefs if backupable |
| Logcat observer | Keys, transcripts, URLs with `key=` |
| Network MITM (user CAs) | Audio + API keys |
| Host app | Sees committed text |
| Cloud provider / stolen user key | Voice payloads user sent |
| Physical / RAM dump | Residual PCM if not zeroed |

---

## 4. Threats → controls

| ID | Threat | Control | Residual gap |
|---|---|---|---|
| T1 | API keys on disk plaintext | ESP + `MasterKey.AES256_GCM` | Fail **closed** on Keystore failure — never plaintext fallback for secrets |
| T2 | Keys via backup | `allowBackup=false` | Add `dataExtractionRules` if backup is ever re-enabled |
| T3 | Keys in UI / Logcat | Masked dialogs; no `key=` in logs | Prefer header auth over query `?key=` |
| T4 | Residual voice in heap | `Arrays.fill` after dispatch | Scrub recorder intermediates on stop/cancel |
| T5 | Cleartext / proxy | `usesCleartextTraffic=false`; NSC system CAs only | Optional cert pinning later |
| T6 | Exported component abuse | IME `BIND_INPUT_METHOD`; only launcher Activity exported | Keep no extra exported components |
| T7 | Transcript in Logcat | Forbidden in release | Strip client success logs |
| T8 | Dictation into password fields | BYOK: selected engine (Groq/Gemini) when a key exists; Local if they picked Local or have no key. No extra commit space. User is liable for their provider. | Spoken secrets still reach the chosen cloud if they pick Groq/Gemini |
| T9 | Mic without consent | Runtime `RECORD_AUDIO` | Play-grade prominent disclosure before cloud send (shipping) |
| T10 | Play impersonation | minify/shrink | **Debug signing on release is a Play blocker** |
| T11 | Spyware perception | No telemetry | Accurate Data safety + privacy policy when listing |

---

## 5. Component posture

| Component | exported | permission |
|---|---|---|
| `MainActivity` | true | none (MAIN/LAUNCHER) |
| `GeminiInputMethodService` | true | `BIND_INPUT_METHOD` |
| Receivers / providers | none | — |

PendingIntent: none. WebView: none.

---

## 6. Play blockers (do not rubber-stamp)

- Release signed with debug keystore — not Play-upload ready.
- Privacy policy + Data safety form required before listing (legal HITL).
- Prominent disclosure before first cloud audio send (shipping).
- `targetSdk` 34 vs Play API 36 gate (track; do not invent compliance).

---

## 7. Residual accepted risk

- Cloud providers process audio under their terms once user key + audio leave the device.
- Host apps always see committed text.
- Rooted / debuggable builds defeat Keystore and memory scrubbing.
- On-device path reduces cloud risk; still needs mic permission.

---

## 8. Sources

- https://developer.android.com/privacy-and-security/keystore
- https://developer.android.com/training/articles/security-config
- https://developer.android.com/privacy-and-security/risks/access-control-to-exported-components
- https://developer.android.com/guide/topics/text/creating-input-method
- https://support.google.com/googleplay/android-developer/answer/10144311
- https://support.google.com/googleplay/android-developer/answer/9888076

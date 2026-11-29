# Cadence Voice IME — Threat Model

**Product:** Cadence Voice IME (`com.gemini.voicetype`)  
**Scope:** On-device IME + mic capture + optional cloud STT (Gemini / Groq) + user-supplied API keys  
**Authority:** Google-public Android + Play docs only  
**Status:** Engineering source of truth. Updated 29 Nov 2026 after the audit.

Operational rules: `AGENTS.md` (Security rules). Reporting: `SECURITY.md`. Last audit: `docs/AUDIT.md`.

---

## 1. Assets

| Asset | Sensitivity | Where it lives |
|---|---|---|
| Microphone PCM / WAV | High | RAM (`AudioRecorderManager`, IME job); briefly on wire |
| User API keys (Gemini, Groq) | High | `EncryptedSharedPreferences` + Keystore `MasterKey` |
| Transcribed text | High | RAM; `InputConnection.commitText`; must not be Logcat |
| Host-field context | High if password/PII | `EditorInfo` / `InputConnection` |
| Model / mode prefs | Low–Medium | Encrypted prefs |
| On-device Vosk model | Medium (parsed by native code) | App-private storage; SHA-256 checked, safe-extracted |

---

## 2. Trust boundaries

| Boundary | Inside | Outside |
|---|---|---|
| App sandbox UID | Cadence process, private files, Keystore-backed prefs | Other apps, adb, backups |
| IME system binding | System IME framework via `BIND_INPUT_METHOD` | Only system may bind IME service |
| Host app editor | Cadence commits text via `InputConnection` | Host app process |
| Device ↔ cloud | OkHttp TLS to provider hosts | Network path, provider servers |

**Trusted endpoints (direct TLS only):** `generativelanguage.googleapis.com`, `api.groq.com`, `alphacephei.com` (one-time model download)  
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
| T2 | Keys via backup / device transfer | `allowBackup=false` + `dataExtractionRules` excluding all domains | — |
| T3 | Keys in UI / Logcat / network | Masked dialogs, `FLAG_SECURE`; keys only in headers; R8 strips v/d/i/w logs; warm-up call carries no key | — |
| T4 | Residual voice in heap | One owned PCM buffer zeroed on stop/cancel/grow; WAV zeroed after dispatch; 3-min cap | Base64 request string (immutable) lives until GC |
| T5 | Cleartext / proxy | `usesCleartextTraffic=false`; NSC system CAs only | Optional cert pinning later |
| T6 | Exported component abuse | IME `BIND_INPUT_METHOD`; only launcher Activity exported | Keep no extra exported components |
| T7 | Transcript in Logcat | Forbidden in release | Strip client success logs |
| T8 | Dictation into password fields | `TranscriptionRouter`: password/PIN fields are offline-only; blocked with a message if the offline model is missing. No undo history kept | — |
| T9 | Mic without consent | Runtime `RECORD_AUDIO`; records only on tap; disclosure in key dialogs; `PRIVACY.md` | Play listing still needs the Data safety form |
| T10 | Forged updates | Release signing from local `keystore.properties` | Key must be created and backed up (KeePassXC) by the owner |
| T11 | Spyware perception | No telemetry; `PRIVACY.md` | — |
| T12 | Malicious model archive (Zip Slip, zip bomb, tampered model) | `SafeUnzip` (canonical path, `..` rejected, size/entry caps), pinned SHA-256, staging folder + atomic swap | Pinned hash must be updated if the model URL changes |
| T13 | Prompt injection via dictated speech into the Groq formatter | System prompt treats speech as data; `FormatterGuard` falls back to raw transcript on suspicious output | Model may still subtly rephrase |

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

- Data safety form (Play Console) not done.
- `targetSdk` 34; Play needs 35+ for new apps.
- Package id contains "gemini" (possible Play policy issue).
- GitHub Releases distribution has none of these blockers.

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

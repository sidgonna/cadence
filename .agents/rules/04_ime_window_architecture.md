# Rule 04: Floating IME Window Architecture & WindowManager Guardrails

The Android Input Method Editor (IME) lifecycle operates under strict OS constraints. Violating these constraints causes window crashes, focus drop, and visual artifacts.

---

## 🚫 1. The DropdownMenu Crash Prohibition

- **The Problem**:
  - Material 3 `DropdownMenu` or `Popup` spawns an Android WindowManager window of type `TYPE_APPLICATION_PANEL`.
  - In an IME context (`InputMethodService`), the OS detects a secondary window requesting focus, triggering `onRequestHide at ORIGIN_IME`.
  - Result: The IME loses focus, the soft keyboard dismisses immediately, and the host app tries to relaunch it, resulting in a continuous crash/relaunch loop.
- **The Mandatory Solution**:
  - **NEVER use `DropdownMenu`, `Popup`, or secondary window overlays inside `VoiceKeyboardScreen`.**
  - All dropdown selectors (Mode selection, Engine selection) MUST be implemented as **in-tree `AnimatedVisibility` overlay cards** directly inside the Compose view hierarchy (`.matchParentSize()`).
  - These overlays stay within the single IME window, animate with spring physics (`Spring.StiffnessMediumLow`), and never trigger WindowManager events.

---

## 🪟 2. Window Transparency & Scrim Guardrails

- **The Problem**:
  - Setting `FLAG_BLUR_BEHIND` or non-zero `dimAmount` on an `InputMethodService` window causes the Android OS window manager to apply a dark/blurred scrim over the ENTIRE host application.
  - Result: The entire app behind the keyboard becomes an opaque, muddy black/grey box.
- **The Mandatory Solution**:
  - In `onConfigureWindow` and `onCreateInputView`:
    ```kotlin
    win.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
    win.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
    win.setDimAmount(0f)
    win.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
    win.decorView.setBackgroundColor(Color.TRANSPARENT)
    (win.findViewById<View>(android.R.id.inputArea))?.setBackgroundColor(Color.TRANSPARENT)
    ```
  - The IME window container must remain **completely transparent**.
  - Visual depth and frosted glass effects belong ONLY to the floating capsule card itself (`RoundedCornerShape(28.dp)`), allowing the host application content to float crisply behind it.

---

## 📐 3. Window Insets & Touch Bounds

- **Window Layout**:
  - Use `WindowManager.LayoutParams.MATCH_PARENT` width and `WRAP_CONTENT` height anchored to `Gravity.BOTTOM`.
  - Set `win.isNavigationBarContrastEnforced = false` on Android Q+ to prevent the OS from drawing an ugly grey bar behind the floating capsule.
- **Touch Target Ergonomics**:
  - All interactive controls on the floating deck (Switch Keyboard, Space Bar, Mic Beacon, Backspace, Enter, Settings) must meet or exceed **48dp × 48dp** touch target bounds.

---

## 4. InputConnection, lifecycle, architecture

- Host text only via `InputConnection` (`commitText`, `deleteSurroundingText`, `performEditorAction`). Never accessibility injection.
- Cancel microphone + recording jobs on `onFinishInputView` and `onDestroy`.
- Package map and layer ownership: `ARCHITECTURE.md`. Do not add processes, analytics SDKs, or extra Gradle modules for this app.

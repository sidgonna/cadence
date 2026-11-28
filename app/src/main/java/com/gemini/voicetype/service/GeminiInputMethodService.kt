package com.gemini.voicetype.service

import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.ColorDrawable
import android.inputmethodservice.InputMethodService
import android.os.Build
import android.text.InputType
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.gemini.voicetype.api.GeminiApiClient
import com.gemini.voicetype.api.GroqApiClient
import com.gemini.voicetype.audio.AudioRecorderManager
import com.gemini.voicetype.data.PreferencesManager
import com.gemini.voicetype.data.TranscriptionMode
import com.gemini.voicetype.engine.OnDeviceFormatGate
import com.gemini.voicetype.engine.OnDeviceFormatMode
import com.gemini.voicetype.engine.OnDeviceSttManager
import com.gemini.voicetype.ui.keyboard.VisualizerState
import com.gemini.voicetype.ui.keyboard.VoiceKeyboardScreen
import com.gemini.voicetype.ui.settings.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class GeminiInputMethodService : InputMethodService(),
    LifecycleOwner,
    ViewModelStoreOwner,
    SavedStateRegistryOwner {

    // Lifecycle plumbing for ComposeView inside Service
    private val lifecycleRegistry = LifecycleRegistry(this)
    private val store = ViewModelStore()
    private val savedStateRegistryController = SavedStateRegistryController.create(this)

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val viewModelStore: ViewModelStore get() = store
    override val savedStateRegistry: SavedStateRegistry
        get() = savedStateRegistryController.savedStateRegistry

    private lateinit var prefs: PreferencesManager
    private val geminiClient = GeminiApiClient()
    private val groqClient = GroqApiClient()
    private val onDeviceSttManager by lazy { OnDeviceSttManager(this) }
    private val serviceJob = SupervisorJob()
    private val serviceScope = CoroutineScope(Dispatchers.Main + serviceJob)
    private var transcriptionJob: Job? = null

    // UI Reactive State
    private var visualizerState by mutableStateOf(VisualizerState.IDLE)
    private var micAmplitude by mutableFloatStateOf(0f)
    private var statusMessage by mutableStateOf("")
    private var activeMode by mutableStateOf(TranscriptionMode.SMART)
    private var activeModelName by mutableStateOf(PreferencesManager.DEFAULT_MODEL)
    private var currentThemeMode by mutableStateOf(PreferencesManager.THEME_SYSTEM)
    private var isPasswordField by mutableStateOf(false)
    private var currentInputView: View? = null

    private val audioRecorder by lazy {
        AudioRecorderManager(
            context = this,
            onAmplitudeChanged = { amp ->
                serviceScope.launch {
                    micAmplitude = amp
                }
            },
            onError = { err ->
                serviceScope.launch {
                    visualizerState = VisualizerState.ERROR
                    statusMessage = err
                }
            }
        )
    }

    override fun onCreate() {
        setTheme(com.gemini.voicetype.R.style.Theme_GeminiVoiceType_IME)
        super.onCreate()
        savedStateRegistryController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        prefs = PreferencesManager(this)
        activeMode = prefs.mode
        activeModelName = prefs.modelName
        currentThemeMode = prefs.themeMode

        if (onDeviceSttManager.isModelInstalled()) {
            serviceScope.launch(Dispatchers.IO) {
                onDeviceSttManager.preloadModel()
            }
        }
    }

    override fun onConfigureWindow(win: Window, isInputViewShown: Boolean, isCandidateViewShown: Boolean) {
        super.onConfigureWindow(win, isInputViewShown, isCandidateViewShown)
        applyTransparentImeWindow(win)
        win.decorView.let { decor ->
            decor.setViewTreeLifecycleOwner(this)
            decor.setViewTreeViewModelStoreOwner(this)
            decor.setViewTreeSavedStateRegistryOwner(this)
        }
    }

    override fun onEvaluateFullscreenMode(): Boolean = false

    override fun onEvaluateInputViewShown(): Boolean {
        super.onEvaluateInputViewShown()
        return true
    }

    override fun onComputeInsets(outInsets: Insets) {
        super.onComputeInsets(outInsets)
        val gapPx = (2f * resources.displayMetrics.density).toInt()
        outInsets.contentTopInsets = gapPx
        outInsets.visibleTopInsets = gapPx
        outInsets.touchableInsets = Insets.TOUCHABLE_INSETS_VISIBLE
    }

    private fun applyTransparentImeWindow(win: Window) {
        try {
            win.setFormat(android.graphics.PixelFormat.TRANSLUCENT)
            val lp = win.attributes
            lp.format = android.graphics.PixelFormat.TRANSLUCENT
            lp.dimAmount = 0f
            win.attributes = lp
            win.setBackgroundDrawable(ColorDrawable(android.graphics.Color.TRANSPARENT))
            win.setGravity(android.view.Gravity.BOTTOM)
            win.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT)
            WindowCompat.setDecorFitsSystemWindows(win, false)
            win.statusBarColor = android.graphics.Color.TRANSPARENT
            win.navigationBarColor = android.graphics.Color.TRANSPARENT
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                win.isNavigationBarContrastEnforced = false
            }
            win.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
            win.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
            win.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            win.setDimAmount(0f)
            clearViewTreeBackground(win.decorView)
        } catch (_: Throwable) {
        }
    }

    private fun clearViewTreeBackground(view: View?) {
        if (view == null) return
        view.background = null
        view.setBackgroundColor(android.graphics.Color.TRANSPARENT)
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                clearViewTreeBackground(view.getChildAt(i))
            }
        }
    }

    override fun onCreateInputView(): View {
        if (!lifecycleRegistry.currentState.isAtLeast(Lifecycle.State.CREATED)) {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        }
        if (!lifecycleRegistry.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        }
        if (!lifecycleRegistry.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        }

        window?.window?.let { applyTransparentImeWindow(it) }
        window?.window?.decorView?.let { decor ->
            decor.setViewTreeLifecycleOwner(this)
            decor.setViewTreeViewModelStoreOwner(this)
            decor.setViewTreeSavedStateRegistryOwner(this)
        }

        val composeView = ComposeView(this).apply {
            setBackgroundColor(android.graphics.Color.TRANSPARENT)
            layoutParams = android.view.ViewGroup.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                android.view.ViewGroup.LayoutParams.WRAP_CONTENT
            )
            setViewCompositionStrategy(
                ViewCompositionStrategy.DisposeOnLifecycleDestroyed(lifecycle)
            )
            setViewTreeLifecycleOwner(this@GeminiInputMethodService)
            setViewTreeViewModelStoreOwner(this@GeminiInputMethodService)
            setViewTreeSavedStateRegistryOwner(this@GeminiInputMethodService)

            setContent {
                com.gemini.voicetype.ui.theme.CadenceTheme(
                    isDark = androidx.compose.foundation.isSystemInDarkTheme()
                ) {
                    val modelBadge = when {
                        activeModelName.contains("on-device", true) || activeModelName.contains("local", true) -> "Local"
                        activeModelName.contains("whisper", true) || activeModelName.contains("groq", true) -> "Groq Turbo"
                        activeModelName.contains("transcribe", true) -> "3.5 Transcribe"
                        activeModelName.contains("flash", true) -> "3.5 Flash"
                        else -> "Gemini"
                    }

                    VoiceKeyboardScreen(
                        currentMode = activeMode,
                        currentModelName = activeModelName,
                        activeModelBadge = modelBadge,
                        targetLanguage = prefs.targetLanguage,
                        visualizerState = visualizerState,
                        amplitude = micAmplitude,
                        statusText = statusMessage,
                        isSecureField = isPasswordField,
                        onModeSelected = { newMode ->
                            activeMode = newMode
                            prefs.mode = newMode
                            statusMessage = "${newMode.title} mode selected"
                        },
                        onModelSelected = { newModel ->
                            activeModelName = newModel
                            prefs.modelName = newModel
                            val badge = when {
                                newModel.contains("on-device", true) || newModel.contains("local", true) -> "Local Offline"
                                newModel.contains("whisper", true) || newModel.contains("groq", true) -> "Groq Turbo"
                                newModel.contains("transcribe", true) -> "3.5 Transcribe"
                                newModel.contains("flash", true) -> "3.5 Flash"
                                else -> newModel
                            }
                            statusMessage = "Switched to $badge"
                        },
                        onMicToggle = {
                            toggleRecording()
                        },
                        onSwitchKeyboard = {
                            switchToPreviousKeyboard()
                        },
                        onShowKeyboardPicker = {
                            showKeyboardPicker()
                        },
                        onBackspace = {
                            handleBackspace()
                        },
                        onDeleteWord = {
                            handleDeleteWord()
                        },
                        onSpace = {
                            currentInputConnection?.commitText(" ", 1)
                        },
                        onEnter = {
                            handleEnterOrAction()
                        },
                        onInsertText = { text ->
                            currentInputConnection?.commitText(text, 1)
                        },
                        onOpenSettings = {
                            openSettingsActivity()
                        }
                    )
                }
            }
        }
        currentInputView = composeView
        return composeView
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        window?.window?.let { applyTransparentImeWindow(it) }
        window?.window?.decorView?.let { decor ->
            decor.setViewTreeLifecycleOwner(this)
            decor.setViewTreeViewModelStoreOwner(this)
            decor.setViewTreeSavedStateRegistryOwner(this)
        }

        if (lifecycleRegistry.currentState == Lifecycle.State.CREATED) {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        }

        activeMode = prefs.mode
        activeModelName = prefs.modelName
        currentThemeMode = prefs.themeMode
        isPasswordField = editorIsPassword(info)

        if (prefs.isConfigured) {
            geminiClient.prewarmConnection(prefs.apiKey)
        }

        if (visualizerState != VisualizerState.LISTENING) {
            visualizerState = VisualizerState.IDLE
            statusMessage = ""
        }
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        super.onFinishInputView(finishingInput)
        if (audioRecorder.isRecording) {
            audioRecorder.cancelRecording()
        }
        transcriptionJob?.cancel()
        visualizerState = VisualizerState.IDLE

        if (lifecycleRegistry.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        }
    }

    private fun toggleRecording() {
        if (!hasRecordAudioPermission()) {
            visualizerState = VisualizerState.ERROR
            statusMessage = "Microphone permission required. Tap ⚙"
            return
        }

        val isOnDevice = activeModelName.contains("on-device", true) || activeModelName.contains("local", true)
        val isGroqModel = activeModelName.contains("whisper", true) || activeModelName.contains("groq", true)
        val hasCloudKey = prefs.isGroqConfigured || prefs.isConfigured
        val useLocal = isOnDevice || !hasCloudKey

        if (useLocal && !onDeviceSttManager.isModelInstalled()) {
            visualizerState = VisualizerState.ERROR
            statusMessage = if (isOnDevice) {
                "Download local model in Settings"
            } else {
                "Set an API key or download Local in Settings"
            }
            return
        } else if (!useLocal && isGroqModel && !prefs.isGroqConfigured && !prefs.isConfigured) {
            visualizerState = VisualizerState.ERROR
            statusMessage = "Set Groq or Gemini API key in ⚙ Settings"
            return
        } else if (!useLocal && !isOnDevice && !isGroqModel && !prefs.isConfigured) {
            visualizerState = VisualizerState.ERROR
            statusMessage = "Set Gemini API key in Settings"
            return
        }

        val localOnly = useLocal

        if (audioRecorder.isRecording) {
            // Stop and transcribe
            val wavData = audioRecorder.stopRecording()
            if (wavData == null || wavData.isEmpty()) {
                visualizerState = VisualizerState.IDLE
                statusMessage = "No speech detected"
                return
            }

            visualizerState = VisualizerState.THINKING
            statusMessage = when {
                localOnly -> "Transcribing on this phone..."
                isGroqModel && prefs.isGroqConfigured -> "Transcribing with Groq..."
                else -> "Transcribing with Gemini..."
            }

            transcriptionJob?.cancel()
            transcriptionJob = serviceScope.launch {
                try {
                    // 1. On-Device Local Offline Transcription
                    if (localOnly) {
                        if (onDeviceSttManager.isModelInstalled()) {
                            val localResult = onDeviceSttManager.transcribeAudio(
                                wavData,
                                formatMode = if (isPasswordField) {
                                    OnDeviceFormatMode.PASSWORD
                                } else {
                                    OnDeviceFormatMode.PROSE
                                }
                            )
                            when (localResult) {
                                is OnDeviceSttManager.Result.Success -> {
                                    visualizerState = VisualizerState.COMMITTING
                                    commitTranscript(localResult.text)
                                    delay(220)
                                    visualizerState = VisualizerState.IDLE
                                    statusMessage = ""
                                    return@launch
                                }
                                is OnDeviceSttManager.Result.Error -> {
                                    android.util.Log.w("GeminiIME", "On-device transcription error: ${localResult.message}")
                                    visualizerState = VisualizerState.ERROR
                                    statusMessage = localResult.message
                                    return@launch
                                }
                            }
                        } else {
                            visualizerState = VisualizerState.ERROR
                            statusMessage = "Local model not downloaded"
                            return@launch
                        }
                    }

                    // 2. Groq Cloud
                    if (isGroqModel && prefs.isGroqConfigured) {
                        val groqResult = groqClient.transcribeAudio(
                            wavBytes = wavData,
                            apiKey = prefs.groqApiKey,
                            modelName = PreferencesManager.MODEL_GROQ_WHISPER_TURBO,
                            mode = if (isPasswordField) TranscriptionMode.VERBATIM else activeMode,
                            targetLanguage = prefs.targetLanguage
                        )

                        when (groqResult) {
                            is GroqApiClient.Result.Success -> {
                                if (groqResult.text.isNotBlank()) {
                                    visualizerState = VisualizerState.COMMITTING
                                    commitTranscript(groqResult.text)
                                    delay(220)
                                    visualizerState = VisualizerState.IDLE
                                    statusMessage = ""
                                } else {
                                    visualizerState = VisualizerState.IDLE
                                    statusMessage = "No speech detected"
                                }
                                return@launch
                            }
                            is GroqApiClient.Result.Error -> {
                                android.util.Log.w("GeminiIME", "Groq error: ${groqResult.message}. AutoFallback=${prefs.autoFallback}")
                                if (!prefs.autoFallback || !prefs.isConfigured) {
                                    visualizerState = VisualizerState.ERROR
                                    statusMessage = groqResult.message
                                    return@launch
                                }
                                statusMessage = "Groq busy, auto-switching to Gemini Flash..."
                            }
                        }
                    }

                    // 3. Gemini STT execution (primary or fallback)
                    val targetModel = if (isGroqModel || isOnDevice) GeminiApiClient.MODEL_FLASH_3_5 else activeModelName
                    val result = geminiClient.transcribeAudio(
                        wavBytes = wavData,
                        apiKey = prefs.apiKey,
                        modelName = targetModel,
                        mode = if (isPasswordField) TranscriptionMode.VERBATIM else activeMode,
                        targetLanguage = prefs.targetLanguage,
                        allowFallback = prefs.autoFallback
                    )

                    when (result) {
                        is GeminiApiClient.Result.Success -> {
                            if (result.text.isNotBlank()) {
                                // Committing state emanation burst
                                visualizerState = VisualizerState.COMMITTING
                                commitTranscript(result.text)
                                delay(220)
                                visualizerState = VisualizerState.IDLE
                                statusMessage = ""
                            } else {
                                visualizerState = VisualizerState.IDLE
                                statusMessage = "No speech detected"
                            }
                        }
                        is GeminiApiClient.Result.Error -> {
                            visualizerState = VisualizerState.ERROR
                            statusMessage = result.message
                        }
                    }
                } finally {
                    java.util.Arrays.fill(wavData, 0.toByte())
                }
            }
        } else {
            // Start recording
            audioRecorder.startRecording()
            visualizerState = VisualizerState.LISTENING
            statusMessage = "Listening..."
        }
    }

    private fun switchToPreviousKeyboard() {
        if (audioRecorder.isRecording) {
            audioRecorder.cancelRecording()
        }
        visualizerState = VisualizerState.IDLE
        statusMessage = ""

        val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
        val token = window?.window?.decorView?.windowToken
            ?: window?.window?.attributes?.token
        val skip = setOf(
            packageName,
            "com.google.android.gms",
            "com.google.android.tts"
        )
        val preferred = listOf(
            "com.google.android.inputmethod.latin",
            "com.touchtype.swiftkey"
        )
        val enabled = imm.enabledInputMethodList
        val target = preferred.firstNotNullOfOrNull { pkg ->
            enabled.firstOrNull { it.packageName == pkg }
        } ?: enabled.firstOrNull { it.packageName !in skip }

        android.util.Log.i("GeminiIME", "switchIme token=${token != null} target=${target?.packageName}")

        if (token != null && target != null) {
            try {
                @Suppress("DEPRECATION")
                imm.setInputMethod(token, target.id)
                return
            } catch (_: Exception) {
            }
        }

        val moved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            switchToNextInputMethod(false)
        } else {
            false
        }
        if (!moved) {
            showKeyboardPicker()
        }
    }

    private fun showKeyboardPicker() {
        val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
        imm.showInputMethodPicker()
    }

    private fun handleBackspace() {
        val ic = currentInputConnection ?: return
        val selectedText = ic.getSelectedText(0)
        if (selectedText.isNullOrEmpty()) {
            ic.deleteSurroundingText(1, 0)
        } else {
            ic.commitText("", 1)
        }
    }

    private fun handleDeleteWord() {
        val ic = currentInputConnection ?: return
        val selectedText = ic.getSelectedText(0)
        if (!selectedText.isNullOrEmpty()) {
            ic.commitText("", 1)
            return
        }

        val textBefore = ic.getTextBeforeCursor(64, 0)?.toString() ?: ""
        if (textBefore.isEmpty()) {
            ic.deleteSurroundingText(1, 0)
            return
        }

        var count = 0
        var i = textBefore.length - 1
        // Skip trailing spaces
        while (i >= 0 && textBefore[i].isWhitespace()) {
            count++
            i--
        }
        // Delete characters until next whitespace
        while (i >= 0 && !textBefore[i].isWhitespace()) {
            count++
            i--
        }

        if (count > 0) {
            ic.deleteSurroundingText(count, 0)
        } else {
            ic.deleteSurroundingText(1, 0)
        }
    }

    private fun handleEnterOrAction() {
        val ic = currentInputConnection ?: return
        val editorInfo = currentInputEditorInfo
        val imeAction = editorInfo?.imeOptions?.and(EditorInfo.IME_MASK_ACTION)

        if (imeAction != null && imeAction != EditorInfo.IME_ACTION_NONE && imeAction != EditorInfo.IME_ACTION_UNSPECIFIED) {
            ic.performEditorAction(imeAction)
        } else {
            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER))
            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER))
        }
    }

    private fun openSettingsActivity() {
        val targetPackage = currentInputEditorInfo?.packageName
        if (targetPackage == applicationContext.packageName) {
            // Already inside Gemini Voice Settings: dismiss keyboard cleanly with zero activity re-creation!
            requestHideSelf(0)
        } else {
            val intent = Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            startActivity(intent)
        }
    }

    private fun hasRecordAudioPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            this,
            android.Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun editorIsPassword(info: EditorInfo?): Boolean {
        if (info == null) return false
        val klass = info.inputType and InputType.TYPE_MASK_CLASS
        val variation = info.inputType and InputType.TYPE_MASK_VARIATION
        return when (klass) {
            InputType.TYPE_CLASS_TEXT -> variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
            InputType.TYPE_CLASS_NUMBER -> variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD
            else -> false
        }
    }

    private fun commitTranscript(text: String) {
        val shaped = if (isPasswordField) {
            OnDeviceFormatGate.format(text, OnDeviceFormatMode.PASSWORD)
        } else {
            text
        }
        if (shaped.isBlank()) return
        val payload = if (isPasswordField) shaped else "$shaped "
        currentInputConnection?.commitText(payload, 1)
    }

    override fun onDestroy() {
        audioRecorder.cancelRecording()
        transcriptionJob?.cancel()
        serviceJob.cancel()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        store.clear()
        super.onDestroy()
    }
}

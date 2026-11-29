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
import com.gemini.voicetype.domain.DictationHistory
import com.gemini.voicetype.domain.SmartSpacing
import com.gemini.voicetype.domain.TranscriptionRouter
import com.gemini.voicetype.ui.keyboard.VisualizerState
import com.gemini.voicetype.ui.keyboard.VoiceKeyboardScreen
import com.gemini.voicetype.ui.keyboard.KeyboardUiState
import com.gemini.voicetype.ui.keyboard.KeyboardActions
import com.gemini.voicetype.ui.keyboard.Engine
import com.gemini.voicetype.ui.keyboard.engineOf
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
    private var releaseModelJob: Job? = null

    // UI Reactive State
    private var visualizerState by mutableStateOf(VisualizerState.IDLE)
    private var micAmplitude by mutableFloatStateOf(0f)
    private var statusMessage by mutableStateOf("")
    private var activeMode by mutableStateOf(TranscriptionMode.SMART)
    private var activeModelName by mutableStateOf(PreferencesManager.DEFAULT_MODEL)
    private var currentThemeMode by mutableStateOf(PreferencesManager.THEME_SYSTEM)
    private var hapticsEnabled by mutableStateOf(true)
    private var isPasswordField by mutableStateOf(false)
    private var listeningStartedAt by mutableStateOf(0L)
    private var currentInputView: View? = null

    // Undo / redo of dictated text. RAM only, cleared when the field changes. Never kept for password fields.
    private val history = DictationHistory()
    private var canUndo by mutableStateOf(false)
    private var canRedo by mutableStateOf(false)

    private val audioRecorder by lazy {
        AudioRecorderManager(
            context = this,
            onAmplitudeChanged = { amp ->
                // Compose snapshot state is safe to write from the audio thread.
                micAmplitude = amp
            },
            onError = { err ->
                serviceScope.launch {
                    audioRecorder.cancelRecording()
                    visualizerState = VisualizerState.ERROR
                    statusMessage = err
                }
            },
            onMaxDuration = {
                serviceScope.launch {
                    if (audioRecorder.isRecording) {
                        statusMessage = "3 minute limit reached"
                        toggleRecording()
                    }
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
        loadPrefs()
    }

    private fun loadPrefs() {
        activeMode = prefs.mode
        activeModelName = prefs.modelName
        currentThemeMode = prefs.themeMode
        hapticsEnabled = prefs.hapticFeedback
    }

    private fun isLocalEngine(model: String = activeModelName) =
        model.contains("on-device", true) || model.contains("local", true)

    private fun isGroqEngine(model: String = activeModelName) =
        model.contains("whisper", true) || model.contains("groq", true)

    /** Loads the ~70 MB offline model only when this take could use it. */
    private fun maybePreloadLocalModel() {
        releaseModelJob?.cancel()
        val mightUseLocal = isLocalEngine() || isPasswordField || (!prefs.isConfigured && !prefs.isGroqConfigured)
        if (mightUseLocal && onDeviceSttManager.isModelInstalled()) {
            serviceScope.launch(Dispatchers.IO) { onDeviceSttManager.preloadModel() }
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
                val systemDark = androidx.compose.foundation.isSystemInDarkTheme()
                val isDark = when (currentThemeMode) {
                    PreferencesManager.THEME_DARK -> true
                    PreferencesManager.THEME_LIGHT -> false
                    else -> systemDark
                }
                com.gemini.voicetype.ui.theme.CadenceTheme(isDark = isDark) {
                    VoiceKeyboardScreen(
                        state = KeyboardUiState(
                            mode = activeMode,
                            engine = engineOf(activeModelName),
                            targetLanguage = prefs.targetLanguage,
                            visualizerState = visualizerState,
                            amplitude = micAmplitude,
                            statusText = statusMessage,
                            isSecureField = isPasswordField,
                            listeningStartedAt = listeningStartedAt,
                            canUndo = canUndo,
                            canRedo = canRedo,
                            hapticsEnabled = hapticsEnabled
                        ),
                        actions = KeyboardActions(
                            onModeSelected = { newMode ->
                                activeMode = newMode
                                prefs.mode = newMode
                            },
                            onEngineSelected = { engine ->
                                val model = when (engine) {
                                    Engine.LOCAL -> PreferencesManager.MODEL_ON_DEVICE
                                    Engine.GROQ -> PreferencesManager.MODEL_GROQ_WHISPER_TURBO
                                    Engine.GEMINI -> prefs.preferredGeminiModel
                                }
                                activeModelName = model
                                prefs.modelName = model
                                maybePreloadLocalModel()
                            },
                            onMicToggle = { toggleRecording() },
                            onCancel = { cancelListening() },
                            onUndo = { undoLast() },
                            onRedo = { redoLast() },
                            onSwitchKeyboard = { switchToPreviousKeyboard() },
                            onShowKeyboardPicker = { showKeyboardPicker() },
                            onBackspace = { handleBackspace() },
                            onDeleteWord = { handleDeleteWord() },
                            onEnter = { handleEnterOrAction() },
                            onOpenSettings = { openSettingsActivity() }
                        )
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

        loadPrefs()
        isPasswordField = editorIsPassword(info)
        if (!restarting || isPasswordField) {
            history.clear()
            syncHistoryState()
        }
        maybePreloadLocalModel()

        if (!isPasswordField && !isLocalEngine() && prefs.isConfigured) {
            geminiClient.prewarmConnection()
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
        listeningStartedAt = 0L

        // Free the offline model's native memory if the keyboard stays hidden for 2 minutes.
        releaseModelJob?.cancel()
        releaseModelJob = serviceScope.launch {
            delay(120_000L)
            if (!audioRecorder.isRecording && transcriptionJob?.isActive != true) {
                launch(Dispatchers.IO) { onDeviceSttManager.releaseFromMemory() }
            }
        }

        if (lifecycleRegistry.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        }
    }

    private fun toggleRecording() {
        if (!hasRecordAudioPermission()) {
            visualizerState = VisualizerState.ERROR
            statusMessage = "Allow microphone access in Cadence settings"
            return
        }

        val route = TranscriptionRouter.route(
            selectedModel = activeModelName,
            isPasswordField = isPasswordField,
            hasGeminiKey = prefs.isConfigured,
            hasGroqKey = prefs.isGroqConfigured,
            localInstalled = onDeviceSttManager.isModelInstalled()
        )
        if (route is TranscriptionRouter.Route.Blocked) {
            if (audioRecorder.isRecording) audioRecorder.cancelRecording()
            listeningStartedAt = 0L
            visualizerState = VisualizerState.ERROR
            statusMessage = route.reason
            return
        }

        if (!audioRecorder.isRecording) {
            audioRecorder.startRecording()
            if (audioRecorder.isRecording) {
                visualizerState = VisualizerState.LISTENING
                listeningStartedAt = System.currentTimeMillis()
                statusMessage = if (route == TranscriptionRouter.Route.Local) "Listening on this phone" else "Listening"
            }
            return
        }

        // Stop and transcribe
        listeningStartedAt = 0L
        val wavData = audioRecorder.stopRecording()
        if (wavData == null || wavData.isEmpty()) {
            visualizerState = VisualizerState.IDLE
            statusMessage = "No speech heard"
            return
        }

        visualizerState = VisualizerState.THINKING
        statusMessage = "Writing"
        val mode = if (isPasswordField) TranscriptionMode.VERBATIM else activeMode
        val passwordField = isPasswordField

        transcriptionJob?.cancel()
        transcriptionJob = serviceScope.launch {
            try {
                val outcome: Pair<String?, String?> = when (route) {
                    TranscriptionRouter.Route.Local -> {
                        when (val r = onDeviceSttManager.transcribeAudio(
                            wavData,
                            formatMode = if (passwordField) OnDeviceFormatMode.PASSWORD else OnDeviceFormatMode.PROSE
                        )) {
                            is OnDeviceSttManager.Result.Success -> r.text to null
                            is OnDeviceSttManager.Result.Error -> null to r.message
                        }
                    }
                    TranscriptionRouter.Route.Groq -> {
                        when (val r = groqClient.transcribeAudio(
                            wavBytes = wavData,
                            apiKey = prefs.groqApiKey,
                            modelName = PreferencesManager.MODEL_GROQ_WHISPER_TURBO,
                            mode = mode,
                            targetLanguage = prefs.targetLanguage
                        )) {
                            is GroqApiClient.Result.Success -> r.text to null
                            is GroqApiClient.Result.Error -> {
                                if (prefs.autoFallback && prefs.isConfigured) {
                                    statusMessage = "Groq busy, using Gemini"
                                    geminiOutcome(wavData, GeminiApiClient.MODEL_FLASH_3_5, mode)
                                } else {
                                    null to r.message
                                }
                            }
                        }
                    }
                    is TranscriptionRouter.Route.Gemini -> geminiOutcome(wavData, route.model, mode)
                    is TranscriptionRouter.Route.Blocked -> null to route.reason
                }

                val text = outcome.first
                if (!text.isNullOrBlank()) {
                    visualizerState = VisualizerState.COMMITTING
                    commitTranscript(text)
                    statusMessage = ""
                    delay(260)
                    visualizerState = VisualizerState.IDLE
                } else if (outcome.second != null) {
                    visualizerState = VisualizerState.ERROR
                    statusMessage = outcome.second ?: "Something went wrong"
                } else {
                    visualizerState = VisualizerState.IDLE
                    statusMessage = "No speech heard"
                }
            } finally {
                java.util.Arrays.fill(wavData, 0.toByte())
            }
        }
    }

    private suspend fun geminiOutcome(wav: ByteArray, model: String, mode: TranscriptionMode): Pair<String?, String?> {
        return when (val r = geminiClient.transcribeAudio(
            wavBytes = wav,
            apiKey = prefs.apiKey,
            modelName = model,
            mode = mode,
            targetLanguage = prefs.targetLanguage,
            allowFallback = prefs.autoFallback
        )) {
            is GeminiApiClient.Result.Success -> r.text to null
            is GeminiApiClient.Result.Error -> null to r.message
        }
    }

    private fun cancelListening() {
        if (audioRecorder.isRecording) audioRecorder.cancelRecording()
        transcriptionJob?.cancel()
        listeningStartedAt = 0L
        visualizerState = VisualizerState.IDLE
        statusMessage = ""
    }

    private fun syncHistoryState() {
        canUndo = history.canUndo
        canRedo = history.canRedo
    }

    private fun undoLast() {
        val ic = currentInputConnection ?: return
        val entry = history.peekUndo() ?: return
        val before = ic.getTextBeforeCursor(entry.length, 0)?.toString()
        if (before == entry) {
            ic.deleteSurroundingText(entry.length, 0)
            history.undo()
        } else {
            // The text was edited or the cursor moved: undo can no longer be exact, so stop offering it.
            history.clear()
            statusMessage = "Text changed, nothing to undo"
        }
        syncHistoryState()
    }

    private fun redoLast() {
        val ic = currentInputConnection ?: return
        val entry = history.redo() ?: return
        ic.commitText(entry, 1)
        syncHistoryState()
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
        val ic = currentInputConnection ?: return
        if (isPasswordField) {
            val shaped = OnDeviceFormatGate.format(text, OnDeviceFormatMode.PASSWORD)
            if (shaped.isNotBlank()) ic.commitText(shaped, 1)
            return
        }
        val before = ic.getTextBeforeCursor(1, 0)?.toString().orEmpty()
        val payload = SmartSpacing.join(before, text.trim())
        if (payload.isBlank()) return
        ic.commitText(payload, 1)
        history.push(payload)
        syncHistoryState()
    }

    override fun onDestroy() {
        audioRecorder.cancelRecording()
        releaseModelJob?.cancel()
        onDeviceSttManager.releaseFromMemory()
        transcriptionJob?.cancel()
        serviceJob.cancel()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        store.clear()
        super.onDestroy()
    }
}

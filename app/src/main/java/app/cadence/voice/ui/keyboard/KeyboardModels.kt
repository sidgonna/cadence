package app.cadence.voice.ui.keyboard

import androidx.compose.runtime.Immutable
import app.cadence.voice.audio.VoiceSignal
import app.cadence.voice.data.TranscriptionMode

enum class VisualizerState { IDLE, LISTENING, THINKING, COMMITTING, ERROR }

enum class Engine(val label: String) {
    LOCAL("On phone"),
    GROQ("Groq"),
    GEMINI("Gemini")
}

fun engineOf(modelName: String): Engine = when {
    modelName.contains("on-device", true) || modelName.contains("local", true) -> Engine.LOCAL
    modelName.contains("whisper", true) || modelName.contains("groq", true) -> Engine.GROQ
    else -> Engine.GEMINI
}

@Immutable
data class KeyboardUiState(
    val mode: TranscriptionMode,
    val engine: Engine,
    val targetLanguage: String,
    val visualizerState: VisualizerState,
    /** Live voice features. A stable reference; the motion reads it every frame in the draw phase. */
    val voice: VoiceSignal,
    val statusText: String,
    val isSecureField: Boolean,
    /** Wall-clock start of the current take, 0 when not listening. */
    val listeningStartedAt: Long,
    val canUndo: Boolean,
    val canRedo: Boolean,
    val hapticsEnabled: Boolean
)

@Immutable
data class KeyboardActions(
    val onModeSelected: (TranscriptionMode) -> Unit,
    val onEngineSelected: (Engine) -> Unit,
    val onMicToggle: () -> Unit,
    val onCancel: () -> Unit,
    val onUndo: () -> Unit,
    val onRedo: () -> Unit,
    val onSwitchKeyboard: () -> Unit,
    val onShowKeyboardPicker: () -> Unit,
    val onBackspace: () -> Unit,
    val onDeleteWord: () -> Unit,
    val onEnter: () -> Unit,
    val onOpenSettings: () -> Unit
)

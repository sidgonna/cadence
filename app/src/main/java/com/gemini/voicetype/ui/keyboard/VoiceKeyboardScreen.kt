@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.gemini.voicetype.ui.keyboard

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gemini.voicetype.R
import com.gemini.voicetype.data.TranscriptionMode
import com.gemini.voicetype.ui.theme.CadenceIcons
import com.gemini.voicetype.ui.theme.DuskIndigo
import com.gemini.voicetype.ui.theme.LocalCadenceColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Cadence voice board.
 *
 * Two rows, like Gemini Live: only what you need while dictating.
 *   Rail:  [Smart · Groq ▾]        status / timer        [keyboard]
 *   Main:  [undo] [redo] [ ~~~ voice pill ~~~ ] [delete] [enter]
 * While listening, undo/redo become one Cancel button.
 * Mode, engine and Settings live behind the one chip (in-tree overlay, no Popup).
 */
@Composable
fun VoiceKeyboardScreen(
    state: KeyboardUiState,
    actions: KeyboardActions,
    modifier: Modifier = Modifier
) {
    val colors = LocalCadenceColors.current
    val view = LocalView.current
    val haptic: (Int) -> Unit = { constant -> if (state.hapticsEnabled) view.performHapticFeedback(constant) }

    val reduceMotion = rememberReduceMotion()
    val level = rememberSmoothedLevel(state.amplitude)
    val phase = rememberDuskPhase(state.visualizerState, { level.value }, reduceMotion)
    val bloom = rememberCommitBloom(state.visualizerState)
    val currentState by rememberUpdatedState(state.visualizerState)

    var showOptions by remember { mutableStateOf(false) }
    val listening = state.visualizerState == VisualizerState.LISTENING

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .background(colors.surfaceContainerLowest)
            .duskEdgeGlow({ currentState }, { level.value }, { bloom.value }, colors.gradient)
            .navigationBarsPadding()
            .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 10.dp)
    ) {
        Column(Modifier.fillMaxWidth()) {
            // ---------------- Rail ----------------
            Row(
                modifier = Modifier.fillMaxWidth().height(48.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OptionsChip(state = state, expanded = showOptions) {
                    haptic(HapticFeedbackConstants.KEYBOARD_TAP)
                    showOptions = !showOptions
                }
                StatusText(state = state, modifier = Modifier.weight(1f).padding(horizontal = 8.dp))
                RoundKey(
                    icon = R.drawable.ic_keyboard_switch,
                    label = "Switch keyboard",
                    longLabel = "Choose keyboard",
                    onClick = { haptic(HapticFeedbackConstants.KEYBOARD_TAP); actions.onSwitchKeyboard() },
                    onLongClick = { haptic(HapticFeedbackConstants.LONG_PRESS); actions.onShowKeyboardPicker() }
                )
            }

            Spacer(Modifier.height(8.dp))

            // ---------------- Main row ----------------
            Row(
                modifier = Modifier.fillMaxWidth().height(64.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AnimatedContent(
                    targetState = listening,
                    transitionSpec = {
                        (fadeIn(tween(160)) + scaleIn(initialScale = 0.9f)) togetherWith fadeOut(tween(120))
                    },
                    label = "LeftCluster"
                ) { isListening ->
                    if (isListening) {
                        Row(Modifier.width(104.dp), horizontalArrangement = Arrangement.Start) {
                            RoundKey(
                                icon = R.drawable.ic_close,
                                label = "Cancel, discard what was said",
                                onClick = { haptic(HapticFeedbackConstants.KEYBOARD_TAP); actions.onCancel() }
                            )
                        }
                    } else {
                        Row(Modifier.width(104.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            RoundKey(
                                icon = R.drawable.ic_undo,
                                label = "Undo last dictation",
                                enabled = state.canUndo,
                                onClick = { haptic(HapticFeedbackConstants.KEYBOARD_TAP); actions.onUndo() }
                            )
                            RoundKey(
                                icon = R.drawable.ic_redo,
                                label = "Redo",
                                enabled = state.canRedo,
                                onClick = { haptic(HapticFeedbackConstants.KEYBOARD_TAP); actions.onRedo() }
                            )
                        }
                    }
                }

                VoicePill(
                    state = state,
                    phase = { phase.floatValue },
                    level = { level.value },
                    bloom = { bloom.value },
                    reduceMotion = reduceMotion,
                    onClick = {
                        haptic(HapticFeedbackConstants.CONFIRM)
                        actions.onMicToggle()
                    }
                )

                RepeatingBackspaceKey(
                    onDeleteChar = actions.onBackspace,
                    onDeleteWord = actions.onDeleteWord,
                    haptic = { haptic(HapticFeedbackConstants.KEYBOARD_TAP) }
                )
                RoundKey(
                    icon = R.drawable.ic_keyboard_return,
                    label = "Enter",
                    onClick = { haptic(HapticFeedbackConstants.KEYBOARD_TAP); actions.onEnter() }
                )
            }
        }

        // ---------------- Options (in-tree overlay) ----------------
        AnimatedVisibility(
            visible = showOptions,
            modifier = Modifier.matchParentSize(),
            enter = fadeIn(tween(140)) + scaleIn(initialScale = 0.98f),
            exit = fadeOut(tween(100)) + scaleOut(targetScale = 0.98f)
        ) {
            OptionsPanel(
                state = state,
                onMode = { haptic(HapticFeedbackConstants.CONFIRM); actions.onModeSelected(it) },
                onEngine = { haptic(HapticFeedbackConstants.CONFIRM); actions.onEngineSelected(it) },
                onSettings = { showOptions = false; actions.onOpenSettings() },
                onClose = { showOptions = false }
            )
        }
    }
}

// =============================================================================
// Rail pieces
// =============================================================================

@Composable
private fun OptionsChip(state: KeyboardUiState, expanded: Boolean, onClick: () -> Unit) {
    val colors = LocalCadenceColors.current
    val modeLabel = when (state.mode) {
        TranscriptionMode.SMART -> "Smart"
        TranscriptionMode.VERBATIM -> "Verbatim"
        TranscriptionMode.TRANSLATE -> "To ${state.targetLanguage}"
    }
    val label = if (state.isSecureField) "Private · on phone" else "$modeLabel · ${state.engine.label}"
    Row(
        modifier = Modifier
            .height(40.dp)
            .clip(CircleShape)
            .background(if (expanded) colors.surfaceContainerHighest else colors.surfaceContainerHigh)
            .semantics(mergeDescendants = true) {
                role = Role.Button
                contentDescription = "Options. $label"
                stateDescription = if (expanded) "Open" else "Closed"
            }
            .combinedClickable(onClick = onClick)
            .padding(start = 14.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (state.isSecureField) {
            Icon(painterResource(CadenceIcons.Lock), null, tint = colors.accent, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.width(2.dp))
        Icon(
            painterResource(R.drawable.ic_arrow_drop_down),
            null,
            tint = colors.textSecondary,
            modifier = Modifier.size(18.dp).graphicsLayer { rotationZ = if (expanded) 180f else 0f }
        )
    }
}

@Composable
private fun StatusText(state: KeyboardUiState, modifier: Modifier) {
    val colors = LocalCadenceColors.current
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(state.listeningStartedAt) {
        while (state.listeningStartedAt > 0L && isActive) {
            now = System.currentTimeMillis()
            delay(250)
        }
    }
    val text = when (state.visualizerState) {
        VisualizerState.LISTENING -> {
            val secs = ((now - state.listeningStartedAt).coerceAtLeast(0L) / 1000L).toInt()
            "${state.statusText.ifBlank { "Listening" }}  ${secs / 60}:${(secs % 60).toString().padStart(2, '0')}"
        }
        VisualizerState.THINKING -> state.statusText.ifBlank { "Writing" }
        VisualizerState.ERROR -> state.statusText.ifBlank { "Something went wrong" }
        else -> state.statusText
    }
    Text(
        text = text,
        modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite },
        color = if (state.visualizerState == VisualizerState.ERROR) colors.error else colors.textSecondary,
        fontSize = 12.5.sp,
        fontWeight = FontWeight.Medium,
        style = TextStyle(fontFeatureSettings = "tnum"),
        textAlign = TextAlign.Center,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        lineHeight = 15.sp
    )
}

// =============================================================================
// Main row pieces
// =============================================================================

@Composable
private fun RowScope.VoicePill(
    state: KeyboardUiState,
    phase: () -> Float,
    level: () -> Float,
    bloom: () -> Float,
    reduceMotion: Boolean,
    onClick: () -> Unit
) {
    val colors = LocalCadenceColors.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "PillPress"
    )
    val vs = state.visualizerState
    val currentVs by rememberUpdatedState(vs)
    val description = when (vs) {
        VisualizerState.LISTENING -> "Stop and write"
        VisualizerState.THINKING -> "Writing"
        else -> "Start speaking"
    }

    Box(
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(CircleShape)
            .duskPill(
                state = { currentVs },
                phase = phase,
                level = level,
                bloom = bloom,
                gradient = colors.gradient,
                restFill = colors.surfaceContainerHigh,
                errorColor = colors.error,
                reduceMotion = reduceMotion
            )
            .semantics(mergeDescendants = true) {
                role = Role.Button
                contentDescription = description
                stateDescription = when (vs) {
                    VisualizerState.LISTENING -> "Listening"
                    VisualizerState.THINKING -> "Writing your text"
                    else -> "Ready"
                }
            }
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                enabled = vs != VisualizerState.THINKING,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        AnimatedContent(
            targetState = vs == VisualizerState.LISTENING,
            transitionSpec = { scaleIn(initialScale = 0.6f) + fadeIn() togetherWith scaleOut(targetScale = 0.6f) + fadeOut() },
            label = "PillIcon"
        ) { isListening ->
            if (isListening) {
                // Solid disc keeps the Stop glyph readable on any part of the moving gradient.
                Box(
                    Modifier.size(36.dp).clip(CircleShape).background(Color.White),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(painterResource(R.drawable.ic_stop), null, tint = DuskIndigo, modifier = Modifier.size(18.dp))
                }
            } else {
                Icon(
                    painterResource(R.drawable.ic_mic),
                    null,
                    tint = colors.textPrimary,
                    modifier = Modifier
                        .size(24.dp)
                        .alpha(if (vs == VisualizerState.THINKING) 0.45f else 1f)
                )
            }
        }
    }
}

@Composable
private fun RoundKey(
    icon: Int,
    label: String,
    enabled: Boolean = true,
    longLabel: String? = null,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    val colors = LocalCadenceColors.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.9f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "KeyPress"
    )
    Box(
        modifier = Modifier
            .size(48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(if (pressed) colors.surfaceContainerHighest else colors.surfaceContainerHigh)
            .alpha(if (enabled) 1f else 0.38f)
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClickLabel = label,
                onLongClickLabel = longLabel,
                onLongClick = onLongClick,
                onClick = onClick
            )
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = colors.textPrimary, modifier = Modifier.size(22.dp))
    }
}

/** Hold to repeat: characters first, then whole words. TalkBack gets normal click actions. */
@Composable
private fun RepeatingBackspaceKey(
    onDeleteChar: () -> Unit,
    onDeleteWord: () -> Unit,
    haptic: () -> Unit
) {
    val colors = LocalCadenceColors.current
    val scope = rememberCoroutineScope()
    val deleteChar by rememberUpdatedState(onDeleteChar)
    val deleteWord by rememberUpdatedState(onDeleteWord)
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.9f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "DeletePress"
    )
    Box(
        modifier = Modifier
            .size(48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(if (pressed) colors.surfaceContainerHighest else colors.surfaceContainerHigh)
            .semantics {
                role = Role.Button
                contentDescription = "Delete"
                onClick(label = "Delete one character") { deleteChar(); true }
                onLongClick(label = "Delete one word") { deleteWord(); true }
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    haptic()
                    deleteChar()
                    val repeat = scope.launch {
                        delay(400)
                        var count = 0
                        while (isActive) {
                            count++
                            haptic()
                            if (count > 10) {
                                deleteWord(); delay(90)
                            } else {
                                deleteChar(); delay(65)
                            }
                        }
                    }
                    waitForUpOrCancellation()
                    pressed = false
                    repeat.cancel()
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(painterResource(R.drawable.ic_backspace), null, tint = colors.textPrimary, modifier = Modifier.size(22.dp))
    }
}

// =============================================================================
// Options panel: mode + engine + settings. Two rows, nothing else.
// =============================================================================

@Composable
private fun OptionsPanel(
    state: KeyboardUiState,
    onMode: (TranscriptionMode) -> Unit,
    onEngine: (Engine) -> Unit,
    onSettings: () -> Unit,
    onClose: () -> Unit
) {
    val colors = LocalCadenceColors.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.surfaceContainerLowest)
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Segmented(
                options = listOf(TranscriptionMode.SMART, TranscriptionMode.VERBATIM, TranscriptionMode.TRANSLATE),
                selected = state.mode,
                label = { it.title },
                groupLabel = "Mode",
                onSelect = onMode,
                modifier = Modifier.weight(1f)
            )
            RoundKey(icon = R.drawable.ic_check, label = "Done", onClick = onClose)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Segmented(
                options = Engine.values().toList(),
                selected = state.engine,
                label = { it.label },
                groupLabel = "Engine",
                onSelect = onEngine,
                enabled = !state.isSecureField,
                modifier = Modifier.weight(1f)
            )
            RoundKey(icon = CadenceIcons.Settings, label = "Open Cadence settings", onClick = onSettings)
        }
    }
}

@Composable
private fun <T> Segmented(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    groupLabel: String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val colors = LocalCadenceColors.current
    Row(
        modifier = modifier
            .height(48.dp)
            .clip(CircleShape)
            .background(colors.surfaceContainerHigh)
            .padding(4.dp)
            .alpha(if (enabled) 1f else 0.5f),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        options.forEach { option ->
            val isSelected = option == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(if (isSelected) colors.selectedPillBackground else Color.Transparent)
                    .semantics {
                        this.selected = isSelected
                        role = Role.RadioButton
                        contentDescription = "$groupLabel: ${label(option)}"
                    }
                    .combinedClickable(enabled = enabled) { onSelect(option) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label(option),
                    fontSize = 13.sp,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (isSelected) colors.selectedPillText else colors.unselectedPillText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

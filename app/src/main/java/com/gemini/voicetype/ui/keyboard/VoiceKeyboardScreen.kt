package com.gemini.voicetype.ui.keyboard

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gemini.voicetype.R
import com.gemini.voicetype.data.PreferencesManager
import com.gemini.voicetype.data.TranscriptionMode
import com.gemini.voicetype.ui.theme.CadenceIcons
import com.gemini.voicetype.ui.theme.LocalCadenceColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Cadence floating IME capsule.
 * In-tree overlays only (no DropdownMenu/Popup). Custom vectors. 48dp targets.
 */
enum class KeyboardOverlay {
    NONE,
    MODE,
    ENGINE
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun VoiceKeyboardScreen(
    currentMode: TranscriptionMode,
    currentModelName: String,
    @Suppress("UNUSED_PARAMETER") activeModelBadge: String,
    targetLanguage: String,
    visualizerState: VisualizerState,
    amplitude: Float,
    statusText: String,
    isSecureField: Boolean = false,
    onModeSelected: (TranscriptionMode) -> Unit,
    onModelSelected: (String) -> Unit,
    onMicToggle: () -> Unit,
    onSwitchKeyboard: () -> Unit,
    onShowKeyboardPicker: () -> Unit,
    onBackspace: () -> Unit,
    onDeleteWord: () -> Unit = onBackspace,
    onSpace: () -> Unit,
    onEnter: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onInsertText: (String) -> Unit = {},
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val colors = LocalCadenceColors.current

    fun performHaptic(constant: Int = HapticFeedbackConstants.KEYBOARD_TAP) {
        view.performHapticFeedback(constant)
    }

    var activeOverlay by remember { mutableStateOf(KeyboardOverlay.NONE) }

    // Completely transparent outer container so the capsule floats cleanly
    Box(
        modifier = modifier
            .fillMaxWidth()
            .wrapContentHeight()
            .background(Color.Transparent)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                .background(colors.surfaceContainerLowest)
                .navigationBarsPadding()
                .padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 6.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // =====================================================================
                // 1. TOP BAR: Compact Mode Pill, Engine Pill, Settings (~40dp)
                // =====================================================================
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // A. Mode Pill
                    Row(
                        modifier = Modifier
                            .height(48.dp)
                            .clip(CircleShape)
                            .background(if (activeOverlay == KeyboardOverlay.MODE) colors.surfaceContainerHighest else colors.surfaceContainerHigh)
                            .semantics { contentDescription = "Select mode" }
                            .clickable {
                                performHaptic()
                                activeOverlay = if (activeOverlay == KeyboardOverlay.MODE) KeyboardOverlay.NONE else KeyboardOverlay.MODE
                            }
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = when (currentMode) {
                                TranscriptionMode.SMART -> "Smart"
                                TranscriptionMode.VERBATIM -> "Verbatim"
                                TranscriptionMode.TRANSLATE -> "Translate • ${targetLanguage.take(2).uppercase()}"
                            },
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textPrimary
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_drop_down),
                            contentDescription = null,
                            tint = colors.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    // B. Engine Pill
                    val isEngineLocal = currentModelName.contains("on-device", true) || currentModelName.contains("local", true)
                    val isEngineGroq = currentModelName.contains("whisper", true) || currentModelName.contains("groq", true)
                    val isEngineTranscribe = currentModelName.contains("transcribe", true)

                    Row(
                        modifier = Modifier
                            .height(48.dp)
                            .clip(CircleShape)
                            .background(if (activeOverlay == KeyboardOverlay.ENGINE) colors.surfaceContainerHighest else colors.surfaceContainerHigh)
                            .semantics {
                                contentDescription = if (isSecureField) {
                                    "Select engine, password field"
                                } else {
                                    "Select engine"
                                }
                            }
                            .clickable {
                                performHaptic()
                                activeOverlay = if (activeOverlay == KeyboardOverlay.ENGINE) KeyboardOverlay.NONE else KeyboardOverlay.ENGINE
                            }
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = painterResource(
                                when {
                                    isEngineLocal -> CadenceIcons.Local
                                    isEngineGroq -> CadenceIcons.Groq
                                    else -> CadenceIcons.Gemini
                                }
                            ),
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(CadenceIcons.Glyph)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = when {
                                isEngineLocal -> "Local"
                                isEngineGroq -> "Groq Turbo"
                                isEngineTranscribe -> "3.5 Transcribe"
                                else -> "3.5 Flash"
                            },
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textPrimary
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_drop_down),
                            contentDescription = null,
                            tint = colors.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    // C. Settings Action
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(colors.surfaceContainerHigh)
                            .semantics(mergeDescendants = true) { contentDescription = "Settings" }
                            .clickable {
                                performHaptic()
                                onOpenSettings()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(CadenceIcons.Settings),
                            contentDescription = null,
                            tint = colors.textSecondary,
                            modifier = Modifier.size(CadenceIcons.Glyph)
                        )
                    }
                }

            Spacer(modifier = Modifier.height(6.dp))

            Box(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.fillMaxWidth()) {
            // =====================================================================
            // 2. UNIFIED ACOUSTIC STAGE: Seamless Gemini Live Aurora (No Box Bands)
            // =====================================================================
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                contentAlignment = Alignment.Center
            ) {
                // Atmospheric Aurora Visualizer (rendered directly onto capsule stage)
                NeuralExpressiveVisualizer(
                    state = visualizerState,
                    amplitude = amplitude,
                    accent = colors.accent,
                    modifier = Modifier.fillMaxWidth()
                )

                if (visualizerState == VisualizerState.ERROR) {
                    Text(
                        text = statusText.ifBlank { "Microphone unavailable" },
                        color = colors.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 2.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // =====================================================================
            // 3. ACTION DECK: 48dp+ Controls Anchored by Hero Mic Beacon
            // =====================================================================
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // A. Switch Keyboard Button (48dp target)
                val switchInteraction = remember { MutableInteractionSource() }
                val isSwitchPressed by switchInteraction.collectIsPressedAsState()
                val switchScale by animateFloatAsState(
                    targetValue = if (isSwitchPressed) 0.90f else 1.0f,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioNoBouncy),
                    label = "SwitchScale"
                )

                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .scale(switchScale)
                        .clip(CircleShape)
                        .background(if (isSwitchPressed) colors.surfaceContainerHighest else colors.surfaceContainerHigh)
                        .combinedClickable(
                            interactionSource = switchInteraction,
                            indication = null,
                            onClick = {
                                performHaptic()
                                onSwitchKeyboard()
                            },
                            onLongClick = {
                                performHaptic(HapticFeedbackConstants.LONG_PRESS)
                                onShowKeyboardPicker()
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_keyboard_switch),
                        contentDescription = "Switch Keyboard",
                        tint = colors.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // B. Space Bar Pill (54dp width, 48dp height)
                var isSpacePressed by remember { mutableStateOf(false) }
                val spaceScale by animateFloatAsState(
                    targetValue = if (isSpacePressed) 0.96f else 1.0f,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioNoBouncy),
                    label = "SpaceScale"
                )

                Box(
                    modifier = Modifier
                        .width(54.dp)
                        .height(48.dp)
                        .scale(spaceScale)
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (isSpacePressed) colors.surfaceContainerHighest else colors.surfaceContainerHigh)
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onPress = {
                                    isSpacePressed = true
                                    tryAwaitRelease()
                                    isSpacePressed = false
                                },
                                onTap = {
                                    performHaptic()
                                    onSpace()
                                }
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_space_bar),
                        contentDescription = "Space",
                        tint = colors.textSecondary,
                        modifier = Modifier.size(22.dp)
                    )
                }

                // C. Immersive Hero Mic Capsule with Living Liquid Motion
                val isRecording = visualizerState == VisualizerState.LISTENING
                val liveAmp by animateFloatAsState(
                    targetValue = if (isRecording) amplitude.coerceIn(0f, 1f) else 0f,
                    animationSpec = tween(
                        durationMillis = if (isRecording) 40 else 160,
                        easing = LinearEasing
                    ),
                    label = "MicAmp"
                )
                val micInteractionSource = remember { MutableInteractionSource() }
                val isMicPressed by micInteractionSource.collectIsPressedAsState()
                val micScale by animateFloatAsState(
                    targetValue = if (isMicPressed) 0.96f else 1.0f,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioNoBouncy),
                    label = "MicScale"
                )

                val micArcStroke = remember { Stroke(width = 3.2f, cap = StrokeCap.Round) }
                Box(
                    modifier = Modifier
                        .width(64.dp)
                        .height(52.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(64.dp)
                            .height(52.dp)
                            .graphicsLayer {
                                scaleX = micScale * (1f + liveAmp * 0.08f)
                                scaleY = micScale * (1f + liveAmp * 0.16f)
                            }
                            .clip(RoundedCornerShape(26.dp))
                            .background(if (isRecording) colors.accent else colors.surfaceContainerHigh)
                            .border(
                                width = 1.dp,
                                color = if (isRecording) colors.accent else colors.cardBorder,
                                shape = RoundedCornerShape(26.dp)
                            )
                            .clickable(
                                interactionSource = micInteractionSource,
                                indication = null
                            ) {
                                performHaptic(HapticFeedbackConstants.CONFIRM)
                                onMicToggle()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        if (isRecording && liveAmp > 0.04f) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val cx = size.width * 0.5f
                                val cy = size.height * 0.5f
                                val rr = size.minDimension * (0.34f + liveAmp * 0.12f)
                                val left = cx - rr
                                val top = cy - rr
                                val dim = rr * 2f
                                drawArc(
                                    color = Color.White.copy(alpha = 0.45f + liveAmp * 0.40f),
                                    startAngle = 200f,
                                    sweepAngle = 52f,
                                    useCenter = false,
                                    topLeft = Offset(left, top),
                                    size = androidx.compose.ui.geometry.Size(dim, dim),
                                    style = micArcStroke
                                )
                                drawArc(
                                    color = Color.White.copy(alpha = 0.45f + liveAmp * 0.40f),
                                    startAngle = 328f,
                                    sweepAngle = 52f,
                                    useCenter = false,
                                    topLeft = Offset(left, top),
                                    size = androidx.compose.ui.geometry.Size(dim, dim),
                                    style = micArcStroke
                                )
                            }
                        }

                        Icon(
                            painter = painterResource(if (isRecording) R.drawable.ic_stop else R.drawable.ic_mic),
                            contentDescription = if (isRecording) "Stop" else "Speak",
                            tint = if (isRecording) Color.White else colors.textPrimary,
                            modifier = Modifier.size(if (isRecording) 18.dp else 22.dp)
                        )
                    }
                }

                // D. Repeating Backspace Capsule (48dp target)
                RepeatingBackspaceButton(
                    onDeleteChar = onBackspace,
                    onDeleteWord = onDeleteWord,
                    modifier = Modifier.size(48.dp)
                )

                // E. Enter / Action Key (48dp target with spring press feedback)
                val enterInteractionSource = remember { MutableInteractionSource() }
                val isEnterPressed by enterInteractionSource.collectIsPressedAsState()
                val enterScale by animateFloatAsState(
                    targetValue = if (isEnterPressed) 0.96f else 1.0f,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioNoBouncy),
                    label = "EnterScale"
                )

                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .scale(enterScale)
                        .clip(CircleShape)
                        .background(if (isEnterPressed) colors.surfaceContainerHighest else colors.surfaceContainerHigh)
                        .clickable(
                            interactionSource = enterInteractionSource,
                            indication = null
                        ) {
                            performHaptic()
                            onEnter()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_keyboard_return),
                        contentDescription = "Enter",
                        tint = colors.textPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            }

            androidx.compose.animation.AnimatedVisibility(
                visible = activeOverlay != KeyboardOverlay.NONE,
                modifier = Modifier.matchParentSize(),
                enter = fadeIn(animationSpec = tween(140, easing = FastOutSlowInEasing)),
                exit = fadeOut(animationSpec = tween(100))
            ) {
                KeyboardInDeckPicker(
                    overlay = activeOverlay,
                    currentMode = currentMode,
                    currentModelName = currentModelName,
                    onModeSelected = { mode ->
                        performHaptic(HapticFeedbackConstants.CONFIRM)
                        activeOverlay = KeyboardOverlay.NONE
                        onModeSelected(mode)
                    },
                    onModelSelected = { model ->
                        performHaptic(HapticFeedbackConstants.CONFIRM)
                        activeOverlay = KeyboardOverlay.NONE
                        onModelSelected(model)
                    }
                )
            }
            }
        }
    }
}
}


@Composable
private fun KeyboardInDeckPicker(
    overlay: KeyboardOverlay,
    currentMode: TranscriptionMode,
    currentModelName: String,
    onModeSelected: (TranscriptionMode) -> Unit,
    onModelSelected: (String) -> Unit
) {
    val colors = LocalCadenceColors.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.surfaceContainerLowest)
            .padding(4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        when (overlay) {
            KeyboardOverlay.MODE -> {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    OverlayGridCell(
                        title = "Smart",
                        isSelected = currentMode == TranscriptionMode.SMART,
                        iconRes = CadenceIcons.Gemini,
                        accentColor = colors.accent,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        onClick = { onModeSelected(TranscriptionMode.SMART) }
                    )
                    OverlayGridCell(
                        title = "Verbatim",
                        isSelected = currentMode == TranscriptionMode.VERBATIM,
                        iconRes = CadenceIcons.Mic,
                        accentColor = colors.accent,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        onClick = { onModeSelected(TranscriptionMode.VERBATIM) }
                    )
                    OverlayGridCell(
                        title = "Translate",
                        isSelected = currentMode == TranscriptionMode.TRANSLATE,
                        iconRes = CadenceIcons.Translate,
                        accentColor = colors.accent,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        onClick = { onModeSelected(TranscriptionMode.TRANSLATE) }
                    )
                }
            }
            KeyboardOverlay.ENGINE -> {
                Row(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    OverlayGridCell(
                        title = "Local",
                        isSelected = currentModelName == PreferencesManager.MODEL_ON_DEVICE,
                        iconRes = CadenceIcons.Local,
                        accentColor = colors.accent,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        onClick = { onModelSelected(PreferencesManager.MODEL_ON_DEVICE) }
                    )
                    OverlayGridCell(
                        title = "Groq",
                        isSelected = currentModelName == PreferencesManager.MODEL_GROQ_WHISPER_TURBO,
                        iconRes = CadenceIcons.Groq,
                        accentColor = colors.accent,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        onClick = { onModelSelected(PreferencesManager.MODEL_GROQ_WHISPER_TURBO) }
                    )
                }
                Row(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    OverlayGridCell(
                        title = "Transcribe",
                        isSelected = currentModelName == PreferencesManager.MODEL_TRANSCRIBE_3_5,
                        iconRes = CadenceIcons.Gemini,
                        accentColor = colors.accent,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        onClick = { onModelSelected(PreferencesManager.MODEL_TRANSCRIBE_3_5) }
                    )
                    OverlayGridCell(
                        title = "Flash",
                        isSelected = currentModelName == PreferencesManager.MODEL_FLASH_3_5,
                        iconRes = CadenceIcons.Gemini,
                        accentColor = colors.accent,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        onClick = { onModelSelected(PreferencesManager.MODEL_FLASH_3_5) }
                    )
                }
            }
            KeyboardOverlay.NONE -> Unit
        }
    }
}

@Composable
private fun OverlayGridCell(
    title: String,
    isSelected: Boolean,
    iconRes: Int,
    accentColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = LocalCadenceColors.current
    val selectedBg = if (colors.isDark) colors.surfaceContainerHigh else colors.selectedPillBackground
    val contentOnSelected = isSelected && !colors.isDark
    Column(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (isSelected) selectedBg else colors.surfaceContainerHigh)
            .semantics { contentDescription = title }
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = if (contentOnSelected) Color.White else accentColor,
            modifier = Modifier.size(CadenceIcons.Glyph)
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = title,
            fontSize = 12.sp,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (contentOnSelected) Color.White else colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * High-performance repeating backspace key with spring feedback and haptic response
 */
@Composable
private fun RepeatingBackspaceButton(
    onDeleteChar: () -> Unit,
    onDeleteWord: () -> Unit,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val colors = LocalCadenceColors.current
    val coroutineScope = rememberCoroutineScope()
    val currentOnDeleteChar by rememberUpdatedState(onDeleteChar)
    val currentOnDeleteWord by rememberUpdatedState(onDeleteWord)
    var isDeletePressed by remember { mutableStateOf(false) }
    val deleteScale by animateFloatAsState(
        targetValue = if (isDeletePressed) 0.90f else 1.0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioNoBouncy),
        label = "DeleteScale"
    )

    Box(
        modifier = modifier
            .scale(deleteScale)
            .clip(CircleShape)
            .background(if (isDeletePressed) colors.surfaceContainerHighest else colors.surfaceContainerHigh)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    isDeletePressed = true
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    currentOnDeleteChar()

                    val repeatJob = coroutineScope.launch {
                        delay(400) // Initial hold delay
                        var count = 0
                        while (isActive) {
                            count++
                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            if (count > 10) {
                                currentOnDeleteWord()
                                delay(90)
                            } else {
                                currentOnDeleteChar()
                                delay(65)
                            }
                        }
                    }

                    waitForUpOrCancellation()
                    isDeletePressed = false
                    repeatJob.cancel()
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_backspace),
            contentDescription = "Delete",
            tint = colors.textSecondary,
            modifier = Modifier.size(20.dp)
        )
    }
}

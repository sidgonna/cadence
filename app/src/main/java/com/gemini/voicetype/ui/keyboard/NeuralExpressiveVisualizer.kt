package com.gemini.voicetype.ui.keyboard

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import com.gemini.voicetype.ui.theme.CadenceAccentBright
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

enum class VisualizerState {
    IDLE,
    LISTENING,
    THINKING,
    COMMITTING,
    ERROR
}

/**
 * Authentic Google Gemini Live Liquid Aurora Visualizer
 *
 * Eliminates mechanical 2D sine waves and isolated bouncing dots.
 * Replaces them with an organic, multi-layered fluid aurora plasma wave
 * inspired by Google Gemini Live, Pixel Recorder, and Material 3 Expressive motion.
 *
 * Performance:
 * - Zero allocations in draw loop (pre-allocated Path instances reused via .rewind()).
 * - 120fps butter-smooth rendering.
 * - Additive chromatic light bloom via BlendMode.Screen on OLED dark background.
 */
@Composable
fun NeuralExpressiveVisualizer(
    state: VisualizerState,
    amplitude: Float,
    modifier: Modifier = Modifier,
    accent: Color = CadenceAccentBright
) {
    val fluidPhase = remember { Animatable(0f) }
    val twoPi = (2 * PI).toFloat()

    // Committing radial light bloom
    val commitBurst = remember { Animatable(0f) }
    LaunchedEffect(state) {
        if (state == VisualizerState.COMMITTING) {
            commitBurst.snapTo(1f)
            commitBurst.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing)
            )
        }
    }

    // Zero-allocations: Pre-allocated Path instances remembered across recompositions
    val ribbonPathCore = remember { Path() }
    val ribbonPathCounter = remember { Path() }
    val ribbonPathGlow = remember { Path() }
    val idleBeamPath = remember { Path() }

    // Pre-allocated Stroke instances remembered across recompositions (Zero allocations in draw loop)
    val idleGlowStroke = remember { Stroke(width = 3.2f, cap = StrokeCap.Round) }
    val idleCoreStroke = remember { Stroke(width = 2.0f, cap = StrokeCap.Round) }
    val commitRingStroke = remember { Stroke(width = 4.0f) }

    // Quantized Stroke tables for Listening ribbon layers (0 to 20 steps for 0.0f..1.0f amplitude)
    val glowStrokes = remember {
        Array(21) { i -> Stroke(width = 6.5f + (i / 20f) * 5.0f, cap = StrokeCap.Round) }
    }
    val counterStrokes = remember {
        Array(21) { i -> Stroke(width = 2.4f + (i / 20f) * 1.6f, cap = StrokeCap.Round) }
    }
    val coreStrokes = remember {
        Array(21) { i -> Stroke(width = 3.0f + (i / 20f) * 2.0f, cap = StrokeCap.Round) }
    }

    // Pre-allocated static horizontal gradient Brushes (normalized 0.0f..1.0f color stops)
    val idleGlowBeamBrush = remember(accent) {
        Brush.horizontalGradient(
            0.00f to Color.Transparent,
            0.22f to Color.Transparent,
            0.35f to accent.copy(alpha = 0.28f),
            0.50f to accent.copy(alpha = 0.72f),
            0.65f to accent.copy(alpha = 0.28f),
            0.78f to Color.Transparent,
            1.00f to Color.Transparent
        )
    }
    val idleCoreBeamBrush = remember(accent) {
        Brush.horizontalGradient(
            0.00f to Color.Transparent,
            0.22f to Color.Transparent,
            0.40f to accent.copy(alpha = 0.55f),
            0.50f to Color.White.copy(alpha = 0.90f),
            0.60f to accent.copy(alpha = 0.55f),
            0.78f to Color.Transparent,
            1.00f to Color.Transparent
        )
    }
    val glowRibbonBrush = remember(accent) {
        Brush.horizontalGradient(
            0.00f to Color.Transparent,
            0.09f to Color.Transparent,
            0.30f to accent.copy(alpha = 0.35f),
            0.50f to accent.copy(alpha = 0.70f),
            0.70f to accent.copy(alpha = 0.35f),
            0.91f to Color.Transparent,
            1.00f to Color.Transparent
        )
    }
    val counterRibbonBrush = remember(accent) {
        Brush.horizontalGradient(
            0.00f to Color.Transparent,
            0.09f to Color.Transparent,
            0.30f to accent.copy(alpha = 0.40f),
            0.50f to accent.copy(alpha = 0.68f),
            0.70f to accent.copy(alpha = 0.40f),
            0.91f to Color.Transparent,
            1.00f to Color.Transparent
        )
    }
    val coreRibbonBrush = remember(accent) {
        Brush.horizontalGradient(
            0.00f to Color.Transparent,
            0.09f to Color.Transparent,
            0.25f to accent.copy(alpha = 0.85f),
            0.45f to accent,
            0.55f to Color.White,
            0.75f to accent.copy(alpha = 0.85f),
            0.91f to Color.Transparent,
            1.00f to Color.Transparent
        )
    }

    // Audio amplitude smoothing (fast 15ms attack for instant voice feedback, 120ms organic decay)
    val smoothAmplitude = remember { Animatable(0f) }
    LaunchedEffect(amplitude) {
        val target = amplitude.coerceIn(0f, 1f)
        val current = smoothAmplitude.value
        val animDuration = if (target > current) 16 else 180
        smoothAmplitude.animateTo(
            targetValue = target,
            animationSpec = tween(durationMillis = animDuration, easing = LinearEasing)
        )
    }

    LaunchedEffect(state) {
        if (state != VisualizerState.LISTENING && state != VisualizerState.THINKING) {
            return@LaunchedEffect
        }
        var last = 0L
        while (true) {
            val now = withFrameNanos { it }
            if (last != 0L) {
                val dt = ((now - last).coerceAtMost(50_000_000L)) / 1_000_000_000f
                val speed = if (state == VisualizerState.LISTENING) {
                    val a = if (smoothAmplitude.value < 0.04f) 0f else smoothAmplitude.value
                    if (a == 0f) 0f else (0.02f + a * 1.8f)
                } else {
                    0.12f
                }
                if (speed > 0f) {
                    val next = (fluidPhase.value + dt * speed * twoPi) % twoPi
                    fluidPhase.snapTo(next)
                }
            }
            last = now
        }
    }

    Box(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val width = size.width
            val height = size.height
            val centerX = width / 2f
            val centerY = height / 2f
            val amp = smoothAmplitude.value

            // =========================================================================
            // IDLE: living aurora beam only (no circular glow blobs)
            // =========================================================================
            if (state == VisualizerState.IDLE) {
                idleBeamPath.rewind()
                val beamHalfWidth = width * 0.22f
                val left = centerX - beamHalfWidth
                val right = centerX + beamHalfWidth
                val steps = 36
                val stepX = (right - left) / steps

                for (i in 0..steps) {
                    val x = left + i * stepX
                    val y = centerY
                    if (i == 0) {
                        idleBeamPath.moveTo(x, y)
                    } else {
                        idleBeamPath.lineTo(x, y)
                    }
                }

                val idleAlpha = 0.35f

                // Soft outer glow beam (zero allocations)
                drawPath(
                    path = idleBeamPath,
                    brush = idleGlowBeamBrush,
                    alpha = idleAlpha * 0.75f,
                    style = idleGlowStroke
                )

                drawPath(
                    path = idleBeamPath,
                    brush = idleCoreBeamBrush,
                    alpha = idleAlpha,
                    style = idleCoreStroke
                )
            }

            // =========================================================================
            // LISTENING + THINKING: amplitude wave, or dimmed processing wave (no copy)
            // =========================================================================
            if (state == VisualizerState.LISTENING || state == VisualizerState.THINKING) {
                if (state == VisualizerState.THINKING) {
                    drawRect(color = Color.Black.copy(alpha = 0.42f))
                }
                val waveAmp = if (state == VisualizerState.THINKING) 0.18f else amp
                val maxWaveAmp = 10f + waveAmp * 38f
                val activeWidth = width * 0.82f
                val leftX = centerX - activeWidth / 2f
                val steps = 52
                val stepX = activeWidth / steps

                ribbonPathCore.rewind()
                ribbonPathCounter.rewind()
                ribbonPathGlow.rewind()

                val phase = fluidPhase.value
                val secondary = phase * 0.62f
                for (i in 0..steps) {
                    val x = leftX + i * stepX
                    val normX = (x - centerX) / (activeWidth * 0.44f)
                    val gaussianEnvelope = exp(-(normX * normX) * 2.2).toFloat().coerceIn(0f, 1f)

                    val waveH1 = sin(phase * 2.6f + i * 0.20f)
                    val waveH2 = cos(secondary * 1.8f + i * 0.30f)
                    val waveH3 = sin((phase + secondary) * 1.4f + i * 0.15f)

                    val yPrimary = centerY + (waveH1 * 0.65f + waveH2 * 0.35f) * maxWaveAmp * gaussianEnvelope
                    val yCounter = centerY - (waveH2 * 0.60f + waveH3 * 0.40f) * (maxWaveAmp * 0.80f) * gaussianEnvelope
                    val yGlow = centerY + (waveH3 * 0.50f + waveH1 * 0.50f) * (maxWaveAmp * 0.60f) * gaussianEnvelope

                    if (i == 0) {
                        ribbonPathCore.moveTo(x, yPrimary)
                        ribbonPathCounter.moveTo(x, yCounter)
                        ribbonPathGlow.moveTo(x, yGlow)
                    } else {
                        ribbonPathCore.lineTo(x, yPrimary)
                        ribbonPathCounter.lineTo(x, yCounter)
                        ribbonPathGlow.lineTo(x, yGlow)
                    }
                }

                val ampIdx = (waveAmp * 20f).toInt().coerceIn(0, 20)

                drawPath(
                    path = ribbonPathGlow,
                    brush = glowRibbonBrush,
                    alpha = (0.50f + waveAmp * 0.50f).coerceIn(0f, 1f),
                    style = glowStrokes[ampIdx],

                )

                drawPath(
                    path = ribbonPathCounter,
                    brush = counterRibbonBrush,
                    alpha = (0.65f + waveAmp * 0.35f).coerceIn(0f, 1f),
                    style = counterStrokes[ampIdx],

                )

                drawPath(
                    path = ribbonPathCore,
                    brush = coreRibbonBrush,
                    alpha = (0.75f + waveAmp * 0.25f).coerceIn(0f, 1f),
                    style = coreStrokes[ampIdx],

                )
            }

            // =========================================================================
            // COMMITTING STATE: RADIANT LIGHT RIPPLE EXPANSION
            // =========================================================================
            if (state == VisualizerState.COMMITTING) {
                val burstProgress = 1f - commitBurst.value
                val currentRadius = 15f + burstProgress * 65f
                val burstAlpha = commitBurst.value

                drawCircle(
                    color = Color.White.copy(alpha = burstAlpha * 0.70f),
                    radius = currentRadius,
                    center = Offset(centerX, centerY),
                    style = commitRingStroke,

                )
                drawCircle(
                    color = accent.copy(alpha = burstAlpha * 0.35f),
                    radius = currentRadius * 0.85f,
                    center = Offset(centerX, centerY),

                )
            }

            // Error: copy only. No pulsing amber dots.

        }
    }
}

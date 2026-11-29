package com.gemini.voicetype.ui.keyboard

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/*
 * Cadence motion, built on the Gemini AI visual design guidance:
 * - Gradients are energy, shown only while Cadence is working (listening, writing, confirming).
 * - Directional gradients have a sharp leading edge and a diffuse tail (the "writing" comet).
 * - Voice is a rippling radial gradient that swells with your voice.
 * - Every motion has a defined start and end; nothing loops while idle (no battery cost at rest).
 * - Circles and full-round shapes; soft, warm, forgiving.
 *
 * Performance: brushes and paths are built in drawWithCache (only on size/color change).
 * Per frame we only move them with translate/scale, so the draw loop allocates nothing.
 * Phase values are read in the draw phase only, so frames never trigger recomposition.
 */

/** True when the user turned animations off (Developer options / Accessibility "Remove animations"). */
@Composable
fun rememberReduceMotion(): Boolean {
    val context = LocalContext.current
    return remember {
        try {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        } catch (_: Exception) {
            false
        }
    }
}

/** Loops a 0..1 phase while [state] needs motion. Stops (no frames) when idle. */
@Composable
fun rememberDuskPhase(state: VisualizerState, amplitude: () -> Float, reduceMotion: Boolean): MutableFloatState {
    val phase = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(state, reduceMotion) {
        if (reduceMotion) return@LaunchedEffect
        if (state != VisualizerState.LISTENING && state != VisualizerState.THINKING) return@LaunchedEffect
        var last = 0L
        while (true) {
            val now = withFrameNanos { it }
            if (last != 0L) {
                val dt = ((now - last).coerceAtMost(50_000_000L)) / 1_000_000_000f
                val speed = if (state == VisualizerState.LISTENING) {
                    0.22f + amplitude().coerceIn(0f, 1f) * 0.9f // calm drift, quickens with voice
                } else {
                    0.85f // writing comet: ~1.2 s per sweep
                }
                phase.floatValue = (phase.floatValue + dt * speed) % 1f
            }
            last = now
        }
    }
    return phase
}

/** Smooths raw mic level: quick attack, soft release. Read in draw only. */
@Composable
fun rememberSmoothedLevel(amplitude: Float): Animatable<Float, *> {
    val level = remember { Animatable(0f) }
    LaunchedEffect(amplitude) {
        val target = amplitude.coerceIn(0f, 1f)
        level.animateTo(
            target,
            tween(durationMillis = if (target > level.value) 60 else 260, easing = LinearEasing)
        )
    }
    return level
}

/** One-shot 1 -> 0 bloom when text lands in the field. */
@Composable
fun rememberCommitBloom(state: VisualizerState): Animatable<Float, *> {
    val bloom = remember { Animatable(0f) }
    LaunchedEffect(state) {
        if (state == VisualizerState.COMMITTING) {
            bloom.snapTo(1f)
            bloom.animateTo(0f, tween(durationMillis = 420, easing = FastOutSlowInEasing))
        }
    }
    return bloom
}

/**
 * Paints the hero voice pill: quiet rim at rest, flowing gradient + voice ripple while listening,
 * a sharp-edged comet while writing, a bloom on commit.
 */
fun Modifier.duskPill(
    state: () -> VisualizerState,
    phase: () -> Float,
    level: () -> Float,
    bloom: () -> Float,
    gradient: List<Color>,
    restFill: Color,
    errorColor: Color,
    reduceMotion: Boolean
): Modifier = drawWithCache {
    val w = size.width
    val h = size.height
    val radius = CornerRadius(h / 2f, h / 2f)
    val clip = Path().apply { addRoundRect(RoundRect(0f, 0f, w, h, radius)) }

    // Mirror-tiled so translating it by any amount flows forever without a seam.
    val flowBrush = Brush.linearGradient(
        colors = gradient,
        start = Offset.Zero,
        end = Offset(w, 0f),
        tileMode = TileMode.Mirror
    )
    // Sharp, almost opaque leading edge (right) that diffuses into the tail (left).
    val cometWidth = w * 0.65f
    val cometBrush = Brush.horizontalGradient(
        0.00f to Color.Transparent,
        0.55f to gradient[1].copy(alpha = 0.22f),
        0.90f to gradient[2].copy(alpha = 0.80f),
        0.985f to gradient[3],
        1.00f to Color.Transparent,
        startX = 0f,
        endX = cometWidth
    )
    val rippleBrush = Brush.radialGradient(
        colors = listOf(Color.White.copy(alpha = 0.55f), gradient[2].copy(alpha = 0.25f), Color.Transparent),
        center = Offset(w / 2f, h / 2f),
        radius = h * 1.1f
    )
    val rimBrush = Brush.sweepGradient(gradient + gradient.first(), center = Offset(w / 2f, h / 2f))
    val rimStroke = Stroke(width = 1.5.dp.toPx())
    val errorStroke = Stroke(width = 1.dp.toPx())
    val rimInset = rimStroke.width / 2f
    val rimSize = Size(w - rimStroke.width, h - rimStroke.width)
    val rimRadius = CornerRadius((h - rimStroke.width) / 2f, (h - rimStroke.width) / 2f)

    onDrawBehind {
        val s = state()
        val lv = level()
        when (s) {
            VisualizerState.IDLE -> {
                drawRoundRect(color = restFill, cornerRadius = radius)
                drawRoundRect(
                    brush = rimBrush,
                    topLeft = Offset(rimInset, rimInset),
                    size = rimSize,
                    cornerRadius = rimRadius,
                    style = rimStroke,
                    alpha = 0.9f
                )
            }
            VisualizerState.LISTENING -> {
                clipPath(clip) {
                    val shift = if (reduceMotion) 0f else phase() * w * 2f
                    translate(left = -shift) {
                        drawRect(brush = flowBrush, topLeft = Offset(shift, 0f), size = size)
                    }
                    // Quiet room dims the gradient a little; voice brings it to full strength.
                    drawRect(color = Color.Black, alpha = 0.28f * (1f - lv))
                    scale(scale = 0.55f + lv * 0.9f, pivot = Offset(w / 2f, h / 2f)) {
                        drawCircle(brush = rippleBrush, radius = h * 1.1f, center = Offset(w / 2f, h / 2f), alpha = 0.35f + lv * 0.65f)
                    }
                }
            }
            VisualizerState.THINKING -> {
                drawRoundRect(color = restFill, cornerRadius = radius)
                clipPath(clip) {
                    if (reduceMotion) {
                        drawRect(brush = flowBrush, alpha = 0.45f)
                    } else {
                        val x = -cometWidth + phase() * (w + cometWidth)
                        translate(left = x) {
                            drawRect(brush = cometBrush, size = Size(cometWidth, h))
                        }
                    }
                }
            }
            VisualizerState.COMMITTING -> {
                drawRoundRect(color = restFill, cornerRadius = radius)
                clipPath(clip) { drawRect(brush = flowBrush, alpha = bloom()) }
            }
            VisualizerState.ERROR -> {
                drawRoundRect(color = restFill, cornerRadius = radius)
                drawRoundRect(
                    color = errorColor,
                    topLeft = Offset(rimInset, rimInset),
                    size = rimSize,
                    cornerRadius = rimRadius,
                    style = errorStroke
                )
            }
        }
    }
}

/**
 * Soft gradient light rising from the bottom edge of the board, like Gemini Live.
 * It breathes with your voice while listening and fades out when idle.
 */
fun Modifier.duskEdgeGlow(
    state: () -> VisualizerState,
    level: () -> Float,
    bloom: () -> Float,
    gradient: List<Color>
): Modifier = drawWithCache {
    val glowBrush = Brush.verticalGradient(
        0.0f to Color.Transparent,
        0.55f to gradient[1].copy(alpha = 0.10f),
        0.85f to gradient[1].copy(alpha = 0.28f),
        1.0f to gradient[0].copy(alpha = 0.45f),
        startY = size.height * 0.15f,
        endY = size.height
    )
    onDrawBehind {
        val strength = when (state()) {
            VisualizerState.LISTENING -> 0.35f + level() * 0.65f
            VisualizerState.THINKING -> 0.35f
            VisualizerState.COMMITTING -> 0.35f + bloom() * 0.5f
            else -> 0f
        }
        if (strength > 0.01f) {
            scale(scaleX = 1f, scaleY = 0.55f + strength * 0.45f, pivot = Offset(size.width / 2f, size.height)) {
                drawRect(brush = glowBrush, alpha = strength)
            }
        }
    }
}


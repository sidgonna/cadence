package app.cadence.voice.ui.keyboard

import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableIntStateOf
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
import app.cadence.voice.audio.VoiceSignal
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sqrt

/*
 * Cadence motion: every movement comes from the user's voice.
 *
 * - Listening: the pill breathes with loudness (spring physics), the gradient flows only while
 *   sound comes in, and a wave inside the pill follows 9 live pitch bands (lows in the middle).
 *   Silence = stillness.
 * - Writing: a sharp-edged comet crosses the pill, pulsing with the take's own loudness, replayed fast.
 * - Commit: the pill collapses into a text cursor as the words land, then springs back (the logo's story).
 * - Idle: no frames at all.
 *
 * Rules (AGENTS.md): the frame loop writes plain fields and bumps one counter that is read only in
 * draw / graphicsLayer lambdas, so frames never recompose. Brushes and the wave Path are built once in
 * drawWithCache; per frame the Path is rewound and refilled, so drawing allocates nothing.
 * Based on Gemini AI visual design (gradients = energy, sharp leading edge, defined start and end)
 * and Material 3 spring motion.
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

/** Animated values for the board. Written by the frame loop, read only in the draw phase. */
@Stable
class VoiceMotion {
    /** Bumped once per frame. Read it in a draw lambda to redraw on every frame. */
    val frame = mutableIntStateOf(0)

    var level = 0f; internal set
    val bands = FloatArray(VoiceSignal.BANDS)
    /** Gradient travel; advances only with sound. */
    var flow = 0f; internal set
    /** Pill size as a fraction of its slot. */
    var width = 1f; internal set
    var height = 1f; internal set
    /** 0..1 position of the writing comet and its brightness from the replayed take. */
    var comet = 0f; internal set
    var cometEnergy = 0f; internal set
    /** Bottom-edge light, 0..1. */
    var glow = 0f; internal set
    /** Seconds since the words landed, or [COMMIT_DONE] when no commit is playing. */
    var commitT = COMMIT_DONE; internal set

    internal var widthV = 0f
    internal var heightV = 0f
    internal val take = FloatArray(TAKE_CAP)
    internal var takeLen = 0
    internal var takeClock = 0f

    val committing: Boolean get() = commitT < COMMIT_SECONDS
    /** Fill strength of the collapsed cursor, fading as the pill springs back. */
    val commitFill: Float get() = if (committing) (1f - commitT / COMMIT_SECONDS).coerceIn(0f, 1f) else 0f
    /** The mic glyph hides while the pill is a cursor. */
    val iconAlpha: Float get() = if (committing) ((commitT - 0.42f) / 0.25f).coerceIn(0f, 1f) else 1f

    companion object {
        const val COMMIT_SECONDS = 0.9f
        const val COMMIT_DONE = 99f
        internal const val TAKE_RATE = 30f // envelope samples per second
        internal const val TAKE_CAP = 180 * 30 // 3-minute take cap
        internal const val COMET_PASS = 1.1f
    }
}

@Composable
fun rememberVoiceMotion(state: VisualizerState, voice: VoiceSignal, reduceMotion: Boolean): VoiceMotion {
    val m = remember { VoiceMotion() }
    LaunchedEffect(state, reduceMotion) {
        when (state) {
            VisualizerState.LISTENING -> { m.takeLen = 0; m.takeClock = 0f; m.commitT = VoiceMotion.COMMIT_DONE }
            VisualizerState.THINKING -> m.comet = 0f
            VisualizerState.COMMITTING -> m.commitT = 0f
            else -> Unit
        }
        if (reduceMotion) {
            m.width = 1f; m.height = 1f; m.glow = 0f; m.level = 0f; m.commitT = VoiceMotion.COMMIT_DONE
            m.bands.fill(0f)
            m.frame.intValue++
            return@LaunchedEffect
        }
        var last = 0L
        while (true) {
            val now = withFrameNanos { it }
            if (last != 0L) {
                val dt = ((now - last).coerceAtMost(50_000_000L)) / 1_000_000_000f
                step(m, state, voice, dt)
                m.frame.intValue++
                if ((state == VisualizerState.IDLE || state == VisualizerState.ERROR) && settled(m)) break
            }
            last = now
        }
    }
    return m
}

private fun step(m: VoiceMotion, state: VisualizerState, voice: VoiceSignal, dt: Float) {
    val listening = state == VisualizerState.LISTENING
    // Quick attack, soft release.
    val attack = 1f - exp(-dt / 0.05f)
    val release = 1f - exp(-dt / 0.25f)
    val targetLevel = if (listening) voice.level else 0f
    m.level += (targetLevel - m.level) * if (targetLevel > m.level) attack else release
    for (i in 0 until VoiceSignal.BANDS) {
        val t = if (listening) voice.bands[i] else 0f
        m.bands[i] += (t - m.bands[i]) * if (t > m.bands[i]) attack else release
    }

    if (listening) {
        m.flow = (m.flow + m.level * dt * 1.15f) % 1f
        m.takeClock += dt
        while (m.takeClock >= 1f / VoiceMotion.TAKE_RATE && m.takeLen < VoiceMotion.TAKE_CAP) {
            m.take[m.takeLen++] = m.level
            m.takeClock -= 1f / VoiceMotion.TAKE_RATE
        }
    }

    if (state == VisualizerState.THINKING) {
        m.comet = (m.comet + dt / VoiceMotion.COMET_PASS) % 1f
        m.cometEnergy = if (m.takeLen > 0) m.take[(m.comet * m.takeLen).toInt().coerceIn(0, m.takeLen - 1)] else 0.5f
    }

    if (m.committing) m.commitT += dt

    // Shape targets.
    var tw = 1f
    var th = 1f
    when {
        m.committing -> if (m.commitT < 0.32f) { tw = 0f; th = 0.62f }
        listening -> { tw = 0.9f + 0.1f * m.level; th = 0.84f + 0.16f * m.level }
    }
    m.width = spring(m.width, tw, dt, isWidth = true, m)
    m.height = spring(m.height, th, dt, isWidth = false, m)

    val targetGlow = when {
        listening -> m.level
        state == VisualizerState.THINKING -> 0.25f + 0.35f * m.cometEnergy
        m.committing -> 0.5f * m.commitFill
        else -> 0f
    }
    m.glow += (targetGlow - m.glow) * (1f - exp(-dt / 0.12f))
}

private const val STIFFNESS = 190f
private val DAMPING = 2f * sqrt(STIFFNESS) * 0.62f // a little overshoot, then settles

private fun spring(x: Float, target: Float, dt: Float, isWidth: Boolean, m: VoiceMotion): Float {
    var v = if (isWidth) m.widthV else m.heightV
    v += ((target - x) * STIFFNESS - v * DAMPING) * dt
    if (isWidth) m.widthV = v else m.heightV = v
    return x + v * dt
}

private fun settled(m: VoiceMotion): Boolean =
    !m.committing && abs(m.width - 1f) < 0.002f && abs(m.height - 1f) < 0.002f &&
        abs(m.widthV) < 0.01f && abs(m.heightV) < 0.01f && m.glow < 0.005f && m.level < 0.005f

/**
 * Paints the voice pill from [motion]: quiet rim at rest, voice-shaped gradient and spectrum wave while
 * listening, a replayed comet while writing, a cursor collapse when text lands.
 */
fun Modifier.duskPill(
    state: () -> VisualizerState,
    motion: VoiceMotion,
    gradient: List<Color>,
    restFill: Color,
    errorColor: Color,
    reduceMotion: Boolean
): Modifier = drawWithCache {
    val w = size.width
    val h = size.height
    val clip = Path().apply { addRoundRect(RoundRect(0f, 0f, w, h, CornerRadius(h / 2f, h / 2f))) }
    val wave = Path()
    val minWidth = 6.dp.toPx()
    val flowBrush = Brush.linearGradient(gradient, start = Offset.Zero, end = Offset(w, 0f), tileMode = TileMode.Mirror)
    val waveBrush = Brush.verticalGradient(
        listOf(gradient[2].copy(alpha = 0.95f), gradient[0].copy(alpha = 0.9f)),
        startY = 0f,
        endY = h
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
    val rimBrush = Brush.sweepGradient(gradient + gradient.first(), center = Offset(w / 2f, h / 2f))
    val rimStroke = Stroke(width = 1.5.dp.toPx())
    val errorStroke = Stroke(width = 1.dp.toPx())
    val pivot = Offset(w / 2f, h / 2f)
    val points = 40

    onDrawBehind {
        motion.frame.intValue // redraw every motion frame (draw-phase read only)
        val s = state()
        val lv = motion.level
        val cw = maxOf(minWidth, w * motion.width)
        val ch = h * motion.height
        val left = (w - cw) / 2f
        val top = (h - ch) / 2f
        val r = CornerRadius(ch / 2f, ch / 2f)

        drawRoundRect(color = restFill, topLeft = Offset(left, top), size = Size(cw, ch), cornerRadius = r)

        when {
            motion.committing -> {
                drawRoundRect(
                    color = gradient[1],
                    topLeft = Offset(left, top),
                    size = Size(cw, ch),
                    cornerRadius = r,
                    alpha = motion.commitFill
                )
            }
            s == VisualizerState.LISTENING -> scale(cw / w, ch / h, pivot) {
                clipPath(clip) {
                    if (reduceMotion) {
                        drawRect(brush = flowBrush, alpha = 0.85f)
                    } else {
                        val shift = motion.flow * w * 2f
                        translate(left = -shift) {
                            drawRect(brush = flowBrush, topLeft = Offset(shift, 0f), size = Size(w, h))
                        }
                        // A quiet room dims the gradient; voice brings it to full strength.
                        drawRect(color = Color.Black, alpha = 0.3f * (1f - minOf(1f, lv * 1.5f)))
                        // Spectrum wave: low bands in the middle, highs at the ends.
                        wave.rewind()
                        wave.moveTo(0f, h)
                        for (i in 0..points) {
                            val u = i.toFloat() / points
                            val fi = abs(u - 0.5f) * 2f * (VoiceSignal.BANDS - 1)
                            val i0 = fi.toInt().coerceAtMost(VoiceSignal.BANDS - 1)
                            val i1 = minOf(VoiceSignal.BANDS - 1, i0 + 1)
                            val fr = fi - i0
                            val a = motion.bands[i0] * (1f - fr) + motion.bands[i1] * fr
                            wave.lineTo(u * w, h - h * (0.1f + 0.88f * a.coerceIn(0f, 1f).pow(0.8f)))
                        }
                        wave.lineTo(w, h)
                        wave.close()
                        drawPath(wave, brush = waveBrush)
                    }
                }
            }
            s == VisualizerState.THINKING -> clipPath(clip) {
                if (reduceMotion) {
                    drawRect(brush = flowBrush, alpha = 0.45f)
                } else {
                    val x = -cometWidth + motion.comet * (w + cometWidth)
                    translate(left = x) {
                        drawRect(brush = cometBrush, size = Size(cometWidth, h), alpha = 0.55f + 0.45f * motion.cometEnergy)
                    }
                }
            }
            s == VisualizerState.ERROR -> {
                val inset = errorStroke.width / 2f
                drawRoundRect(
                    color = errorColor,
                    topLeft = Offset(left + inset, top + inset),
                    size = Size(cw - errorStroke.width, ch - errorStroke.width),
                    cornerRadius = CornerRadius((ch - errorStroke.width) / 2f, (ch - errorStroke.width) / 2f),
                    style = errorStroke
                )
            }
            s == VisualizerState.IDLE -> {
                val inset = rimStroke.width / 2f
                drawRoundRect(
                    brush = rimBrush,
                    topLeft = Offset(left + inset, top + inset),
                    size = Size(cw - rimStroke.width, ch - rimStroke.width),
                    cornerRadius = CornerRadius((ch - rimStroke.width) / 2f, (ch - rimStroke.width) / 2f),
                    style = rimStroke,
                    alpha = 0.9f
                )
            }
        }
    }
}

/**
 * Soft gradient light rising from the bottom edge of the board, like Gemini Live.
 * Its height and strength follow the voice; dark when idle.
 */
fun Modifier.duskEdgeGlow(motion: VoiceMotion, gradient: List<Color>): Modifier = drawWithCache {
    val glowBrush = Brush.verticalGradient(
        0.0f to Color.Transparent,
        0.55f to gradient[1].copy(alpha = 0.10f),
        0.85f to gradient[1].copy(alpha = 0.28f),
        1.0f to gradient[0].copy(alpha = 0.45f),
        startY = size.height * 0.15f,
        endY = size.height
    )
    onDrawBehind {
        motion.frame.intValue
        val strength = motion.glow
        if (strength > 0.01f) {
            scale(scaleX = 1f, scaleY = 0.45f + strength * 0.55f, pivot = Offset(size.width / 2f, size.height)) {
                drawRect(brush = glowBrush, alpha = 0.3f + 0.7f * strength)
            }
        }
    }
}

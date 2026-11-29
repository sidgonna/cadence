package app.cadence.voice.audio

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.sqrt

/**
 * Live voice features the keyboard animates from: loudness, 9 pitch bands and the pitch centre.
 *
 * Written by the audio thread ([VoiceSpectrum.analyze]) and read by the UI frame loop.
 * It holds no audio, only these numbers, and is reset to zero when capture stops.
 */
class VoiceSignal {
    @Volatile var level: Float = 0f
    @Volatile var centroid: Float = 0.5f
    /** 0..1 per band, low (90 Hz) to high (5 kHz). Readers may see a mix of two updates; that is harmless. */
    val bands = FloatArray(BANDS)

    fun reset() {
        level = 0f
        centroid = 0.5f
        bands.fill(0f)
    }

    companion object {
        const val BANDS = 9
    }
}

/**
 * Turns one block of 16-bit PCM into [VoiceSignal] values with a small FFT.
 * All buffers are allocated once, so the audio thread allocates nothing per block.
 */
class VoiceSpectrum(private val sampleRate: Int = AudioRecorderManager.SAMPLE_RATE) {
    companion object {
        const val N = 512 // 32 ms at 16 kHz
        private const val LOG_N = 9
        private const val LOW_HZ = 90.0
        private const val HIGH_HZ = 5000.0
    }

    private val re = FloatArray(N)
    private val im = FloatArray(N)
    private val window = FloatArray(N) { (0.5 - 0.5 * cos(2.0 * PI * it / (N - 1))).toFloat() }
    private val bitReverse = IntArray(N) { i ->
        var r = 0
        var x = i
        repeat(LOG_N) { r = (r shl 1) or (x and 1); x = x shr 1 }
        r
    }
    private val cosTable = FloatArray(N / 2) { cos(2.0 * PI * it / N).toFloat() }
    private val sinTable = FloatArray(N / 2) { (-kotlin.math.sin(2.0 * PI * it / N)).toFloat() }
    private val bandStart = IntArray(VoiceSignal.BANDS)
    private val bandEnd = IntArray(VoiceSignal.BANDS)

    init {
        val binHz = sampleRate.toDouble() / N
        val lo = ln(LOW_HZ)
        val hi = ln(HIGH_HZ)
        for (b in 0 until VoiceSignal.BANDS) {
            val f0 = exp(lo + (hi - lo) * b / VoiceSignal.BANDS)
            val f1 = exp(lo + (hi - lo) * (b + 1) / VoiceSignal.BANDS)
            bandStart[b] = (f0 / binHz).toInt().coerceIn(1, N / 2 - 1)
            bandEnd[b] = maxOf(bandStart[b] + 1, (f1 / binHz).toInt()).coerceAtMost(N / 2)
        }
    }

    /** Analyses the last [N] samples of [samples] (zero-padded when fewer) into [out]. */
    fun analyze(samples: ShortArray, count: Int, out: VoiceSignal) {
        val n = minOf(count, N)
        val offset = count - n
        var sum = 0.0
        for (i in 0 until N) {
            val s = if (i < n) samples[offset + i] / 32768f else 0f
            sum += s * s
            val j = bitReverse[i]
            re[j] = s * window[i]
            im[j] = 0f
        }
        val rms = sqrt(sum / maxOf(1, n))
        val level = ((20.0 * log10(rms + 1e-9) + 58.0) / 40.0).coerceIn(0.0, 1.0).toFloat()

        fft()

        // Bands are gated by loudness so room noise does not draw a wave.
        val gate = minOf(1f, level * 2.2f)
        var weighted = 0f
        var total = 0f
        for (b in 0 until VoiceSignal.BANDS) {
            var peak = 0f
            for (k in bandStart[b] until bandEnd[b]) {
                val m = re[k] * re[k] + im[k] * im[k]
                if (m > peak) peak = m
            }
            // Magnitude in dB relative to a full-scale sine through the Hann window (~N/4).
            val db = 10.0 * log10(peak + 1e-12) - 20.0 * log10(N / 4.0)
            val v = ((db + 80.0) / 55.0).coerceIn(0.0, 1.0).toFloat()
            out.bands[b] = v * gate
            weighted += v * b
            total += v
        }
        out.centroid = if (total > 0f) weighted / total / (VoiceSignal.BANDS - 1) else 0.5f
        out.level = level
    }

    private fun fft() {
        var size = 2
        while (size <= N) {
            val half = size / 2
            val step = N / size
            var start = 0
            while (start < N) {
                for (k in 0 until half) {
                    val c = cosTable[k * step]
                    val s = sinTable[k * step]
                    val a = start + k
                    val b = a + half
                    val tr = re[b] * c - im[b] * s
                    val ti = re[b] * s + im[b] * c
                    re[b] = re[a] - tr
                    im[b] = im[a] - ti
                    re[a] += tr
                    im[a] += ti
                }
                start += size
            }
            size *= 2
        }
    }
}

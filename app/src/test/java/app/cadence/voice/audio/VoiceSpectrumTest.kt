package app.cadence.voice.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class VoiceSpectrumTest {
    private fun tone(hz: Double, amp: Double, n: Int = VoiceSpectrum.N) =
        ShortArray(n) { (amp * 32767 * sin(2 * PI * hz * it / 16000.0)).toInt().toShort() }

    @Test
    fun silenceIsStill() {
        val out = VoiceSignal()
        VoiceSpectrum().analyze(ShortArray(VoiceSpectrum.N), VoiceSpectrum.N, out)
        assertEquals(0f, out.level, 0f)
        assertTrue(out.bands.all { it == 0f })
    }

    @Test
    fun loudToneIsLoud() {
        val out = VoiceSignal()
        VoiceSpectrum().analyze(tone(300.0, 0.5), VoiceSpectrum.N, out)
        assertTrue("level ${out.level}", out.level > 0.9f)
    }

    @Test
    fun lowToneLightsLowBandHighToneLightsHighBand() {
        val spectrum = VoiceSpectrum()
        val low = VoiceSignal()
        spectrum.analyze(tone(150.0, 0.3), VoiceSpectrum.N, low)
        val high = VoiceSignal()
        spectrum.analyze(tone(3500.0, 0.3), VoiceSpectrum.N, high)

        val lowPeak = low.bands.indices.maxByOrNull { low.bands[it] }!!
        val highPeak = high.bands.indices.maxByOrNull { high.bands[it] }!!
        assertTrue("low peak band $lowPeak", lowPeak <= 1)
        assertTrue("high peak band $highPeak", highPeak >= 7)
        assertTrue(low.centroid < high.centroid)
    }

    @Test
    fun resetClearsEverything() {
        val out = VoiceSignal()
        VoiceSpectrum().analyze(tone(440.0, 0.5), VoiceSpectrum.N, out)
        out.reset()
        assertEquals(0f, out.level, 0f)
        assertTrue(out.bands.all { it == 0f })
    }
}

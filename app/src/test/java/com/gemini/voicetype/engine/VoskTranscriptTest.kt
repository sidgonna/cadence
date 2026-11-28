package com.gemini.voicetype.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VoskTranscriptTest {

    @Test
    fun pcmFromWavStripsRiffHeader() {
        val header = ByteArray(44) { i ->
            when (i) {
                0 -> 'R'.code.toByte()
                1 -> 'I'.code.toByte()
                2 -> 'F'.code.toByte()
                3 -> 'F'.code.toByte()
                else -> 0
            }
        }
        val pcm = byteArrayOf(1, 2, 3, 4)
        val wav = header + pcm
        assertTrue(VoskTranscript.pcmFromWavOrPcm(wav).contentEquals(pcm))
    }

    @Test
    fun pcmFromRawPassesThrough() {
        val pcm = byteArrayOf(9, 8, 7, 6)
        assertTrue(VoskTranscript.pcmFromWavOrPcm(pcm).contentEquals(pcm))
    }

    @Test
    fun chunksAreEvenAndCoverTheBuffer() {
        val remaining = 9001
        var offset = 0
        var last = 0
        while (offset < remaining) {
            last = VoskTranscript.nextChunkSize(remaining - offset)
            if (last <= 0) break
            assertEquals(0, last % 2)
            offset += last
        }
        assertEquals(9000, offset)
    }

    @Test
    fun mergeAndJsonExtract() {
        val a = VoskTranscript.textFromJson("""{"text":"one two"}""")
        val b = VoskTranscript.textFromJson("""{"text" : "three"}""")
        val blank = VoskTranscript.textFromJson("""{"partial":"x"}""")
        assertEquals("one two three", VoskTranscript.mergeUtterances(listOf(a, blank, b)))
    }
}

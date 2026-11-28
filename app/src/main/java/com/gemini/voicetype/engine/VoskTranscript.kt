package com.gemini.voicetype.engine

/**
 * Vosk decode helpers without the native Model.
 * Official demos feed PCM in ~4 KiB frames; a single acceptWaveForm of the
 * whole take lets Kaldi VAD end the utterance and drop the rest — garbled
 * homophones vs Groq on the same WAV.
 */
object VoskTranscript {
    const val CHUNK_BYTES = 4096

    fun pcmFromWavOrPcm(bytes: ByteArray): ByteArray {
        if (bytes.size > 44 &&
            bytes[0] == 'R'.code.toByte() &&
            bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() &&
            bytes[3] == 'F'.code.toByte()
        ) {
            return bytes.copyOfRange(44, bytes.size)
        }
        return bytes
    }

    fun nextChunkSize(remaining: Int, chunk: Int = CHUNK_BYTES): Int {
        if (remaining <= 0) return 0
        val n = minOf(chunk, remaining)
        return if (n % 2 == 0) n else (n - 1).coerceAtLeast(0)
    }

    fun textFromJson(json: String): String {
        val key = "\"text\""
        val idx = json.indexOf(key)
        if (idx < 0) return ""
        val colon = json.indexOf(':', idx + key.length)
        if (colon < 0) return ""
        val startQuote = json.indexOf('"', colon + 1)
        if (startQuote < 0) return ""
        val endQuote = json.indexOf('"', startQuote + 1)
        if (endQuote < 0) return ""
        return json.substring(startQuote + 1, endQuote).trim()
    }

    fun mergeUtterances(parts: List<String>): String {
        return parts.asSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .joinToString(" ")
    }
}

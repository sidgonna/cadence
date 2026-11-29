package com.gemini.voicetype.api

import com.gemini.voicetype.data.TranscriptionMode

/**
 * Sanity check on LLM "formatting" output. A formatter that answers the dictated
 * question, follows an instruction inside the speech, or truncates the text is
 * rejected and the raw transcript is used instead.
 */
object FormatterGuard {
    fun accept(raw: String, formatted: String, mode: TranscriptionMode): Boolean {
        val r = raw.trim()
        val f = formatted.trim()
        if (f.isEmpty()) return false
        if (r.isEmpty()) return false
        if (mode == TranscriptionMode.TRANSLATE) {
            // Translations change length; only block runaway output.
            return f.length <= r.length * 4 + 200
        }
        val ratio = f.length.toDouble() / r.length.toDouble()
        if (r.length >= 40 && (ratio < 0.5 || ratio > 1.6)) return false
        if (r.length < 40 && f.length > r.length + 60) return false
        return true
    }
}

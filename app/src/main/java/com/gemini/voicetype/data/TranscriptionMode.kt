package com.gemini.voicetype.data

enum class TranscriptionMode(
    val title: String,
    val description: String
) {
    SMART("Smart", "Cleans filler words, smart formatting & punctuation"),
    VERBATIM("Verbatim", "Exact word-for-word transcript without changes"),
    TRANSLATE("Translate", "Direct speech translation into target language");

    fun getPrompt(targetLanguage: String = "English"): String {
        return when (this) {
            SMART -> "Transcribe spoken audio into clean, natural text. Remove filler words (um, uh). Punctuate and format cleanly. Output ONLY the transcribed text."
            VERBATIM -> "Transcribe spoken audio strictly word-for-word exactly as uttered. Retain repetitions. Output ONLY the transcribed text."
            TRANSLATE -> "Translate spoken audio directly into $targetLanguage. Output ONLY the translated text."
        }
    }
}

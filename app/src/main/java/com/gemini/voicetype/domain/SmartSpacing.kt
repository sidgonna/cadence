package com.gemini.voicetype.domain

/**
 * Joins a new dictated chunk to the text before the cursor.
 * Adds one leading space only when needed, and never a trailing space
 * (the old trailing space left "word ." and dangling spaces at the end of messages).
 */
object SmartSpacing {
    private val noSpaceBefore = setOf('.', ',', '!', '?', ';', ':', ')', ']', '}', '%', '\'', '’')
    private val noSpaceAfter = setOf('(', '[', '{', '/', '@', '#', '"', '“', '‘')

    fun join(textBeforeCursor: String, chunk: String): String {
        if (chunk.isEmpty()) return chunk
        val prev = textBeforeCursor.lastOrNull() ?: return chunk
        if (prev.isWhitespace() || prev in noSpaceAfter) return chunk
        if (chunk.first() in noSpaceBefore || chunk.first().isWhitespace()) return chunk
        return " $chunk"
    }
}

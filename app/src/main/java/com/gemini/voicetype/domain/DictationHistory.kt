package com.gemini.voicetype.domain

/**
 * Undo / redo stack for dictated chunks. Bounded, in RAM only, never persisted.
 * The service verifies the text before the cursor still matches before undoing,
 * so undo never deletes something the user typed by hand.
 */
class DictationHistory(private val limit: Int = 20) {
    private val undoStack = ArrayDeque<String>()
    private val redoStack = ArrayDeque<String>()

    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()

    /** A new dictation invalidates redo, like every editor. */
    fun push(text: String) {
        if (text.isEmpty()) return
        undoStack.addLast(text)
        while (undoStack.size > limit) undoStack.removeFirst()
        redoStack.clear()
    }

    fun peekUndo(): String? = undoStack.lastOrNull()

    fun undo(): String? {
        val entry = undoStack.removeLastOrNull() ?: return null
        redoStack.addLast(entry)
        return entry
    }

    fun redo(): String? {
        val entry = redoStack.removeLastOrNull() ?: return null
        undoStack.addLast(entry)
        return entry
    }

    fun clear() {
        undoStack.clear()
        redoStack.clear()
    }
}

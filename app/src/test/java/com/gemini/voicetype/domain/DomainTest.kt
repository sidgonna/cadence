package com.gemini.voicetype.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DictationHistoryTest {
    @Test fun undoRedoRoundTrip() {
        val h = DictationHistory()
        h.push("Hello")
        h.push(" world")
        assertEquals(" world", h.undo())
        assertTrue(h.canRedo)
        assertEquals(" world", h.redo())
        assertFalse(h.canRedo)
    }

    @Test fun newDictationClearsRedo() {
        val h = DictationHistory()
        h.push("a"); h.undo()
        h.push("b")
        assertFalse(h.canRedo)
        assertNull(h.redo())
    }

    @Test fun boundedToLimit() {
        val h = DictationHistory(limit = 3)
        repeat(10) { h.push("x$it") }
        var count = 0
        while (h.undo() != null) count++
        assertEquals(3, count)
    }
}

class SmartSpacingTest {
    @Test fun addsLeadingSpaceAfterWord() = assertEquals(" there", SmartSpacing.join("Hi", "there"))
    @Test fun noSpaceAtStart() = assertEquals("Hi", SmartSpacing.join("", "Hi"))
    @Test fun noSpaceAfterSpaceOrNewline() {
        assertEquals("ok", SmartSpacing.join("a ", "ok"))
        assertEquals("ok", SmartSpacing.join("a\n", "ok"))
    }
    @Test fun noSpaceBeforePunctuation() = assertEquals(", right", SmartSpacing.join("yes", ", right"))
    @Test fun noSpaceAfterOpenBracket() = assertEquals("note", SmartSpacing.join("(", "note"))
}

class TranscriptionRouterTest {
    private fun route(model: String, pwd: Boolean = false, gem: Boolean = true, groq: Boolean = true, local: Boolean = true) =
        TranscriptionRouter.route(model, pwd, gem, groq, local)

    @Test fun passwordFieldsNeverGoToCloud() {
        assertEquals(TranscriptionRouter.Route.Local, route("whisper-large-v3-turbo", pwd = true))
        assertEquals(TranscriptionRouter.Route.Local, route("gemini-3.5-transcribe", pwd = true))
        assertTrue(route("gemini-3.5-transcribe", pwd = true, local = false) is TranscriptionRouter.Route.Blocked)
    }

    @Test fun selectedEngineWins() {
        assertEquals(TranscriptionRouter.Route.Groq, route("whisper-large-v3-turbo"))
        assertEquals(TranscriptionRouter.Route.Gemini("gemini-3.5-transcribe"), route("gemini-3.5-transcribe"))
        assertEquals(TranscriptionRouter.Route.Local, route("on-device-offline"))
    }

    @Test fun fallsBackWhenKeyMissing() {
        assertEquals(TranscriptionRouter.Route.Gemini(TranscriptionRouter.GEMINI_FLASH), route("whisper-large-v3-turbo", groq = false))
        assertEquals(TranscriptionRouter.Route.Groq, route("gemini-3.5-flash", gem = false))
        assertEquals(TranscriptionRouter.Route.Local, route("gemini-3.5-flash", gem = false, groq = false))
        assertTrue(route("gemini-3.5-flash", gem = false, groq = false, local = false) is TranscriptionRouter.Route.Blocked)
    }

    @Test fun localSelectedWithoutModelIsBlocked() {
        assertTrue(route("on-device-offline", local = false) is TranscriptionRouter.Route.Blocked)
    }
}

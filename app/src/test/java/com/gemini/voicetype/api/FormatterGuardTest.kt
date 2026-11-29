package com.gemini.voicetype.api

import com.gemini.voicetype.data.TranscriptionMode
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FormatterGuardTest {
    private val raw = "so um I think we should meet on monday and then uh review the design together"

    @Test fun acceptsCleanFormatting() =
        assertTrue(FormatterGuard.accept(raw, "I think we should meet on Monday and then review the design together.", TranscriptionMode.SMART))

    @Test fun rejectsAnAnswerInsteadOfFormatting() =
        assertFalse(
            FormatterGuard.accept(
                "what is the capital of france",
                "The capital of France is Paris. It is known for the Eiffel Tower, the Louvre and much more history.",
                TranscriptionMode.SMART
            )
        )

    @Test fun rejectsTruncation() =
        assertFalse(FormatterGuard.accept(raw, "I think", TranscriptionMode.SMART))

    @Test fun translationMayChangeLength() =
        assertTrue(FormatterGuard.accept("good morning", "Buenos días a todos", TranscriptionMode.TRANSLATE))
}

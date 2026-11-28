package com.gemini.voicetype

import com.gemini.voicetype.api.GeminiApiClient
import com.gemini.voicetype.data.TranscriptionMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GeminiPayloadTest {

    @Test
    fun testModePrompts() {
        val smartPrompt = TranscriptionMode.SMART.getPrompt()
        assertTrue(smartPrompt.contains("stutters") || smartPrompt.contains("filler"))

        val verbatimPrompt = TranscriptionMode.VERBATIM.getPrompt()
        assertTrue(verbatimPrompt.contains("word-for-word"))

        val translatePrompt = TranscriptionMode.TRANSLATE.getPrompt("French")
        assertTrue(translatePrompt.contains("French"))
    }

    @Test
    fun testDefaultValues() {
        assertEquals("Smart", TranscriptionMode.SMART.title)
        assertEquals("Verbatim", TranscriptionMode.VERBATIM.title)
        assertEquals("Translate", TranscriptionMode.TRANSLATE.title)
    }

    @Test
    fun testInteractionsPayloadSmartAndVerbatim() {
        val smart = GeminiApiClient.buildInteractionsTranscribePayload(
            model = GeminiApiClient.MODEL_TRANSCRIBE_3_5,
            audioBase64 = "UklGRg==",
            mode = TranscriptionMode.SMART
        )
        assertEquals("gemini-3.5-transcribe", smart.getString("model"))
        assertFalse(smart.getBoolean("store"))

        val input = smart.getJSONArray("input")
        assertEquals(1, input.length())
        val audio = input.getJSONObject(0)
        assertEquals("audio", audio.getString("type"))
        assertEquals("UklGRg==", audio.getString("data"))
        assertEquals("audio/wav", audio.getString("mime_type"))

        val smartMode = smart
            .getJSONObject("generation_config")
            .getJSONObject("transcription_config")
            .getString("mode")
        assertEquals("smart", smartMode)

        val verbatim = GeminiApiClient.buildInteractionsTranscribePayload(
            model = GeminiApiClient.MODEL_TRANSCRIBE_3_5,
            audioBase64 = "UklGRg==",
            mode = TranscriptionMode.VERBATIM
        )
        val verbatimMode = verbatim
            .getJSONObject("generation_config")
            .getJSONObject("transcription_config")
            .getString("mode")
        assertEquals("verbatim", verbatimMode)
    }

    @Test
    fun testParseInteractionsStepsAndLegacyFallback() {
        val stepsJson = """
            {
              "id": "interactions/abc123",
              "status": "completed",
              "steps": [
                {
                  "id": "step_001",
                  "type": "model_output",
                  "content": [
                    {
                      "type": "text",
                      "text": "Hello world."
                    }
                  ]
                }
              ]
            }
        """.trimIndent()
        assertEquals("Hello world.", GeminiApiClient.parseInteractionsText(stepsJson))

        val legacyJson = """
            {
              "id": "int_123",
              "outputs": [
                {"type": "text", "text": "Legacy response"}
              ]
            }
        """.trimIndent()
        assertEquals("Legacy response", GeminiApiClient.parseInteractionsText(legacyJson))
    }

    @Test
    fun testGenerateContentThinkingConfigByGeneration() {
        val flash35 = GeminiApiClient.buildGenerateContentPayload(
            model = GeminiApiClient.MODEL_FLASH_3_5,
            prompt = "Translate",
            audioBase64 = "UklGRg=="
        )
        val tc35 = flash35.getJSONObject("generationConfig").getJSONObject("thinkingConfig")
        assertEquals("MINIMAL", tc35.getString("thinkingLevel"))

        val flash25 = GeminiApiClient.buildGenerateContentPayload(
            model = GeminiApiClient.MODEL_FLASH_2_5,
            prompt = "Transcribe",
            audioBase64 = "UklGRg=="
        )
        val tc25 = flash25.getJSONObject("generationConfig").getJSONObject("thinkingConfig")
        assertEquals(0, tc25.getInt("thinkingBudget"))
    }
}

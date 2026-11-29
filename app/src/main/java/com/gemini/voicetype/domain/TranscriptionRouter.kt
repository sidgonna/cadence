package com.gemini.voicetype.domain

/**
 * Decides where a take goes. One pure function, unit-tested in TranscriptionRouterTest.
 *
 * Privacy rule: password / PIN fields never leave the phone. They use the offline
 * model or are blocked with a clear message. (Earlier builds sent them to the cloud.)
 */
object TranscriptionRouter {
    const val MODEL_ON_DEVICE = "on-device-offline"
    const val GEMINI_FLASH = "gemini-3.5-flash"

    sealed class Route {
        object Local : Route()
        object Groq : Route()
        data class Gemini(val model: String) : Route()
        data class Blocked(val reason: String) : Route()
    }

    fun route(
        selectedModel: String,
        isPasswordField: Boolean,
        hasGeminiKey: Boolean,
        hasGroqKey: Boolean,
        localInstalled: Boolean
    ): Route {
        val wantsLocal = selectedModel.contains("on-device", true) || selectedModel.contains("local", true)
        val wantsGroq = selectedModel.contains("whisper", true) || selectedModel.contains("groq", true)

        if (isPasswordField) {
            return if (localInstalled) Route.Local
            else Route.Blocked("Passwords stay on this phone. Get the offline model in Settings, or type it.")
        }
        if (wantsLocal) {
            return if (localInstalled) Route.Local
            else Route.Blocked("Download the offline model in Settings")
        }
        if (wantsGroq) {
            return when {
                hasGroqKey -> Route.Groq
                hasGeminiKey -> Route.Gemini(GEMINI_FLASH)
                localInstalled -> Route.Local
                else -> Route.Blocked("Add a Groq key in Settings")
            }
        }
        // Gemini selected
        return when {
            hasGeminiKey -> Route.Gemini(selectedModel)
            hasGroqKey -> Route.Groq
            localInstalled -> Route.Local
            else -> Route.Blocked("Add a Gemini key in Settings")
        }
    }
}

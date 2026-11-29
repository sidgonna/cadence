package com.gemini.voicetype.data

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/**
 * Zero-Vulnerability Security Preferences Manager.
 * Stores all sensitive credentials (Gemini API Key, Groq API Key) and settings
 * in Android Keystore-backed AES-256-GCM EncryptedSharedPreferences.
 *
 * Automatically detects and securely migrates any legacy plaintext preferences.
 */
class PreferencesManager(context: Context) {

    companion object {
        private const val TAG = "PreferencesManager"
        private const val ENCRYPTED_PREFS_NAME = "gemini_voice_secure_prefs"
        private const val LEGACY_PREFS_NAME = "gemini_voice_prefs"

        private const val KEY_API_KEY = "api_key"
        private const val KEY_GROQ_API_KEY = "groq_api_key"
        private const val KEY_MODEL_NAME = "model_name"
        private const val KEY_MODE = "transcription_mode"
        private const val KEY_TARGET_LANG = "target_language"
        private const val KEY_HAPTIC = "haptic_feedback"
        private const val KEY_AUTO_FALLBACK = "auto_fallback"
        private const val KEY_GEMINI_MODEL = "gemini_model"

        // Gemini models
        const val MODEL_TRANSCRIBE_3_5 = "gemini-3.5-transcribe"
        const val MODEL_FLASH_3_5 = "gemini-3.5-flash"
        const val MODEL_FLASH_2_5 = "gemini-2.5-flash"
        // Default primary model (Google SOTA acoustic dictation)
        const val DEFAULT_MODEL = MODEL_TRANSCRIBE_3_5
        // Reliable fallback model
        const val FALLBACK_MODEL = MODEL_FLASH_3_5
        // Groq Whisper models
        const val MODEL_GROQ_WHISPER_TURBO = "whisper-large-v3-turbo"
        const val MODEL_GROQ_WHISPER_LARGE = "whisper-large-v3"
        // On-Device Local Offline model
        const val MODEL_ON_DEVICE = "on-device-offline"

        // Theme modes
        const val THEME_SYSTEM = 0
        const val THEME_DARK = 1
        const val THEME_LIGHT = 2
        private const val KEY_THEME_MODE = "theme_mode"
    }

    private val secretsStorageReady: Boolean
    private val prefs: SharedPreferences

    init {
        val created = createEncryptedSharedPreferences(context)
        secretsStorageReady = created.first
        prefs = created.second
        migrateLegacyPreferences(context)
    }

    private fun createEncryptedSharedPreferences(context: Context): Pair<Boolean, SharedPreferences> {
        return try {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()

            Pair(
                true,
                EncryptedSharedPreferences.create(
                    context,
                    ENCRYPTED_PREFS_NAME,
                    masterKey,
                    EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                    EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
                )
            )
        } catch (e: Throwable) {
            Log.e(TAG, "Keystore EncryptedSharedPreferences failed. API keys will not be stored.")
            Pair(
                false,
                context.getSharedPreferences("gemini_voice_prefs_nonsecret", Context.MODE_PRIVATE)
            )
        }
    }

    private fun migrateLegacyPreferences(context: Context) {
        try {
            val legacyPrefs = context.getSharedPreferences(LEGACY_PREFS_NAME, Context.MODE_PRIVATE)
            if (legacyPrefs.all.isNotEmpty()) {
                val editor = prefs.edit()

                legacyPrefs.getString(KEY_API_KEY, null)?.let {
                    if (secretsStorageReady && it.isNotBlank() && prefs.getString(KEY_API_KEY, "").isNullOrBlank()) {
                        editor.putString(KEY_API_KEY, it)
                    }
                }
                legacyPrefs.getString(KEY_GROQ_API_KEY, null)?.let {
                    if (secretsStorageReady && it.isNotBlank() && prefs.getString(KEY_GROQ_API_KEY, "").isNullOrBlank()) {
                        editor.putString(KEY_GROQ_API_KEY, it)
                    }
                }
                legacyPrefs.getString(KEY_MODEL_NAME, null)?.let {
                    if (prefs.getString(KEY_MODEL_NAME, null) == null) {
                        editor.putString(KEY_MODEL_NAME, it)
                    }
                }
                legacyPrefs.getString(KEY_MODE, null)?.let {
                    if (prefs.getString(KEY_MODE, null) == null) {
                        editor.putString(KEY_MODE, it)
                    }
                }
                legacyPrefs.getString(KEY_TARGET_LANG, null)?.let {
                    if (prefs.getString(KEY_TARGET_LANG, null) == null) {
                        editor.putString(KEY_TARGET_LANG, it)
                    }
                }
                if (legacyPrefs.contains(KEY_HAPTIC) && !prefs.contains(KEY_HAPTIC)) {
                    editor.putBoolean(KEY_HAPTIC, legacyPrefs.getBoolean(KEY_HAPTIC, true))
                }
                if (legacyPrefs.contains(KEY_AUTO_FALLBACK) && !prefs.contains(KEY_AUTO_FALLBACK)) {
                    editor.putBoolean(KEY_AUTO_FALLBACK, legacyPrefs.getBoolean(KEY_AUTO_FALLBACK, true))
                }

                editor.apply()

                // Overwrite legacy plaintext keys and clear to prevent leakage
                legacyPrefs.edit().clear().commit()
                context.deleteSharedPreferences(LEGACY_PREFS_NAME)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to complete legacy preference migration", e)
        }
    }

    var apiKey: String
        get() = if (!secretsStorageReady) "" else prefs.getString(KEY_API_KEY, "") ?: ""
        set(value) {
            if (!secretsStorageReady) return
            prefs.edit().putString(KEY_API_KEY, value.trim()).apply()
        }

    var groqApiKey: String
        get() = if (!secretsStorageReady) "" else prefs.getString(KEY_GROQ_API_KEY, "") ?: ""
        set(value) {
            if (!secretsStorageReady) return
            prefs.edit().putString(KEY_GROQ_API_KEY, value.trim()).apply()
        }

    var modelName: String
        get() = prefs.getString(KEY_MODEL_NAME, DEFAULT_MODEL) ?: DEFAULT_MODEL
        set(value) {
            val clean = value.trim()
            val editor = prefs.edit().putString(KEY_MODEL_NAME, clean)
            if (clean.startsWith("gemini")) editor.putString(KEY_GEMINI_MODEL, clean)
            editor.apply()
        }

    /** Last Gemini model the user picked (Transcribe or Flash), used when switching back to Gemini. */
    var preferredGeminiModel: String
        get() = prefs.getString(KEY_GEMINI_MODEL, null)
            ?: modelName.takeIf { it.startsWith("gemini") }
            ?: DEFAULT_MODEL
        set(value) = prefs.edit().putString(KEY_GEMINI_MODEL, value.trim()).apply()

    var autoFallback: Boolean
        get() = prefs.getBoolean(KEY_AUTO_FALLBACK, true)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_FALLBACK, value).apply()

    var mode: TranscriptionMode
        get() {
            val name = prefs.getString(KEY_MODE, TranscriptionMode.SMART.name)
            return try {
                TranscriptionMode.valueOf(name ?: TranscriptionMode.SMART.name)
            } catch (e: Exception) {
                TranscriptionMode.SMART
            }
        }
        set(value) = prefs.edit().putString(KEY_MODE, value.name).apply()

    var targetLanguage: String
        get() = prefs.getString(KEY_TARGET_LANG, "English") ?: "English"
        set(value) = prefs.edit().putString(KEY_TARGET_LANG, value.trim()).apply()

    var hapticFeedback: Boolean
        get() = prefs.getBoolean(KEY_HAPTIC, true)
        set(value) = prefs.edit().putBoolean(KEY_HAPTIC, value).apply()

    var themeMode: Int
        get() = prefs.getInt(KEY_THEME_MODE, THEME_SYSTEM)
        set(value) = prefs.edit().putInt(KEY_THEME_MODE, value).apply()

    val isConfigured: Boolean
        get() = apiKey.isNotBlank()

    val isGroqConfigured: Boolean
        get() = groqApiKey.isNotBlank()
}

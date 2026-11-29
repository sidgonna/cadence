package com.gemini.voicetype.api

import android.util.Base64
import android.util.Log
import com.gemini.voicetype.data.TranscriptionMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.random.Random

/**
 * Gemini Speech-to-Text API Client.
 *
 * Implements:
 * 1. Direct Inline Base64 WAV payloads (zero Files API upload round-trip latency).
 * 2. Official dual routing:
 *    - gemini-3.5-transcribe: Calls the Interactions API (/v1beta/interactions) with
 *      native transcription_config (smart / verbatim) and store = false.
 *    - gemini-3.5-flash (Translate mode & Flash selection/fallback): Calls generateContent
 *      with minimal thinking budget for fast cross-lingual translation and failover.
 * 3. HTTP/2 multiplexing + connection pooling + socket pre-warming on keyboard focus.
 * 4. Retry on 429/503 with jittered backoff and optional Flash cascade failover.
 */
class GeminiApiClient {
    companion object {
        private const val TAG = "GeminiApiClient"
        private const val MODELS_BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models"
        internal const val INTERACTIONS_URL = "https://generativelanguage.googleapis.com/v1beta/interactions"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        // Model Constants
        const val MODEL_TRANSCRIBE_3_5 = "gemini-3.5-transcribe"
        const val MODEL_FLASH_3_5 = "gemini-3.5-flash"
        const val MODEL_FLASH_2_5 = "gemini-2.5-flash"

        internal fun isTranscribeModel(model: String): Boolean {
            return model.contains("transcribe", ignoreCase = true)
        }

        internal fun buildInteractionsTranscribePayload(
            model: String,
            audioBase64: String,
            mode: TranscriptionMode
        ): JSONObject {
            val transcriptionMode = when (mode) {
                TranscriptionMode.VERBATIM -> "verbatim"
                TranscriptionMode.SMART,
                TranscriptionMode.TRANSLATE -> "smart"
            }

            return JSONObject().apply {
                put("model", model)
                put("store", false)
                put("input", JSONArray().apply {
                    put(JSONObject().apply {
                        put("type", "audio")
                        put("data", audioBase64)
                        put("mime_type", "audio/wav")
                    })
                })
                put("generation_config", JSONObject().apply {
                    put("transcription_config", JSONObject().apply {
                        put("mode", transcriptionMode)
                    })
                })
            }
        }

        internal fun buildGenerateContentPayload(
            model: String,
            prompt: String,
            audioBase64: String
        ): JSONObject {
            return JSONObject().apply {
                val contentsArray = JSONArray()
                val contentObj = JSONObject()
                val partsArray = JSONArray()

                if (prompt.isNotBlank()) {
                    partsArray.put(JSONObject().apply {
                        put("text", prompt)
                    })
                }

                partsArray.put(JSONObject().apply {
                    put("inlineData", JSONObject().apply {
                        put("mimeType", "audio/wav")
                        put("data", audioBase64)
                    })
                })

                contentObj.put("parts", partsArray)
                contentsArray.put(contentObj)
                put("contents", contentsArray)

                val sysInstruction = JSONObject().apply {
                    val parts = JSONArray().apply {
                        put(JSONObject().apply {
                            put(
                                "text",
                                "You are Cadence, an ultra-fast real-time speech transcription engine. " +
                                    "Output ONLY the clean transcribed text immediately. " +
                                    "Do NOT explain, converse, format in markdown blocks, or prepend thoughts."
                            )
                        })
                    }
                    put("parts", parts)
                }
                put("systemInstruction", sysInstruction)

                val genConfig = JSONObject().apply {
                    put("temperature", 0.0)
                    put("maxOutputTokens", 300)

                    // Gemini 3.x/4.x models accept thinkingLevel = "MINIMAL";
                    // Gemini 2.5 models accept integer thinkingBudget = 0.
                    val thinkingConfig = JSONObject()
                    if (model.contains("gemini-3", ignoreCase = true) ||
                        model.contains("gemini-4", ignoreCase = true)
                    ) {
                        thinkingConfig.put("thinkingLevel", "MINIMAL")
                    } else {
                        thinkingConfig.put("thinkingBudget", 0)
                    }
                    put("thinkingConfig", thinkingConfig)
                }
                put("generationConfig", genConfig)
            }
        }

        internal fun parseInteractionsText(jsonStr: String): String {
            return try {
                val root = JSONObject(jsonStr)
                val sb = StringBuilder()

                // Current Interactions API schema: steps[].type == "model_output" -> content[].text
                val steps = root.optJSONArray("steps")
                if (steps != null) {
                    for (i in 0 until steps.length()) {
                        val step = steps.optJSONObject(i) ?: continue
                        val stepType = step.optString("type", "")
                        if (stepType.isNotEmpty() && stepType != "model_output") continue

                        val content = step.optJSONArray("content") ?: continue
                        for (j in 0 until content.length()) {
                            val item = content.optJSONObject(j) ?: continue
                            val itemType = item.optString("type", "")
                            if (itemType.isEmpty() || itemType == "text") {
                                sb.append(item.optString("text", ""))
                            }
                        }
                    }
                }

                // Fallback for legacy outputs[] schema if ever returned
                if (sb.isEmpty()) {
                    val outputs = root.optJSONArray("outputs")
                    if (outputs != null) {
                        for (i in 0 until outputs.length()) {
                            val item = outputs.optJSONObject(i) ?: continue
                            val itemType = item.optString("type", "")
                            if (itemType.isEmpty() || itemType == "text") {
                                sb.append(item.optString("text", ""))
                            }
                        }
                    }
                }

                cleanTranscriptText(sb.toString())
            } catch (_: Exception) {
                ""
            }
        }

        internal fun parseGenerateContentText(jsonStr: String): String {
            return try {
                val root = JSONObject(jsonStr)
                val candidates = root.optJSONArray("candidates") ?: return ""
                if (candidates.length() == 0) return ""

                val firstCandidate = candidates.getJSONObject(0)
                val content = firstCandidate.optJSONObject("content") ?: return ""
                val parts = content.optJSONArray("parts") ?: return ""
                if (parts.length() == 0) return ""

                val sb = StringBuilder()
                for (i in 0 until parts.length()) {
                    val part = parts.getJSONObject(i)
                    if (part.optBoolean("thought", false)) continue
                    sb.append(part.optString("text", ""))
                }
                cleanTranscriptText(sb.toString())
            } catch (_: Exception) {
                ""
            }
        }

        private fun cleanTranscriptText(raw: String): String {
            var text = raw.trim()
            if (text.startsWith("```") && text.endsWith("```")) {
                val lines = text.lines()
                if (lines.size >= 2) {
                    text = lines.subList(1, lines.size - 1).joinToString("\n").trim()
                }
            }
            return text
        }
    }

    // High-performance OkHttpClient configured for low-latency mobile voice typing
    // Shares CadenceHttp's single connection pool. Read timeout covers long takes (up to 3 min of audio).
    private val httpClient: OkHttpClient = CadenceHttp.base.newBuilder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val prewarmScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile private var lastPrewarmMs = 0L

    sealed class Result {
        data class Success(val text: String, val modelUsed: String) : Result()
        data class Error(val message: String, val code: Int? = null) : Result()
    }

    /**
     * Pre-warms the HTTP/2 TLS socket asynchronously when keyboard becomes visible.
     * Eliminates ~150ms DNS & TLS handshake overhead before the user starts speaking.
     */
    fun prewarmConnection() {
        val now = System.currentTimeMillis()
        if (now - lastPrewarmMs < 60_000L) return
        lastPrewarmMs = now
        prewarmScope.launch {
            try {
                // No API key on the warm-up call: it only opens the TLS socket.
                val req = Request.Builder()
                    .url(MODELS_BASE_URL)
                    .head()
                    .build()
                httpClient.newCall(req).execute().close()
            } catch (_: Exception) {
                // Best effort only.
            }
        }
    }

    suspend fun transcribeAudio(
        wavBytes: ByteArray,
        apiKey: String,
        modelName: String,
        mode: TranscriptionMode,
        targetLanguage: String = "English",
        allowFallback: Boolean = true
    ): Result = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            return@withContext Result.Error("API key not configured. Open Settings to add your key.")
        }
        if (wavBytes.isEmpty()) {
            return@withContext Result.Error("Audio buffer is empty.")
        }

        val cleanModel = modelName.trim().removePrefix("models/")
        val audioBase64 = Base64.encodeToString(wavBytes, Base64.NO_WRAP)

        // Specialized Dual-Routing:
        // Translate Mode uses gemini-3.5-flash for cross-lingual reasoning.
        // Smart & Verbatim Modes default to gemini-3.5-transcribe via Interactions API
        // unless the user explicitly selected a Flash model.
        val primaryTargetModel = when (mode) {
            TranscriptionMode.TRANSLATE -> MODEL_FLASH_3_5
            TranscriptionMode.SMART,
            TranscriptionMode.VERBATIM -> {
                if (cleanModel.contains("flash", true)) cleanModel else MODEL_TRANSCRIBE_3_5
            }
        }

        val prompt = mode.getPrompt(targetLanguage)

        Log.i(TAG, "Dispatching audio (${wavBytes.size} bytes) to $primaryTargetModel [Mode: ${mode.name}]...")
        val startTime = System.currentTimeMillis()

        var primaryResult = executeModelRequest(
            model = primaryTargetModel,
            prompt = prompt,
            audioBase64 = audioBase64,
            apiKey = apiKey,
            mode = mode
        )

        // If rate limit (429) or server demand (503), retry once with jittered backoff
        if (primaryResult is ExecuteResult.ServerError && (primaryResult.code == 503 || primaryResult.code == 429)) {
            val backoffMs = 200L + Random.nextLong(150)
            Log.w(TAG, "$primaryTargetModel returned ${primaryResult.code}. Retrying in ${backoffMs}ms...")
            delay(backoffMs)

            primaryResult = executeModelRequest(
                model = primaryTargetModel,
                prompt = prompt,
                audioBase64 = audioBase64,
                apiKey = apiKey,
                mode = mode
            )
        }

        val duration = System.currentTimeMillis() - startTime

        when (primaryResult) {
            is ExecuteResult.Success -> {
                if (primaryResult.text.isNotBlank()) {
                    Log.i(TAG, "Success with $primaryTargetModel in ${duration}ms")
                    return@withContext Result.Success(primaryResult.text, primaryTargetModel)
                } else if (allowFallback) {
                    val fallbackModel = if (isTranscribeModel(primaryTargetModel)) MODEL_FLASH_3_5 else MODEL_FLASH_2_5
                    Log.w(TAG, "$primaryTargetModel returned empty transcript. Trying fallback: $fallbackModel...")
                    val fallbackResult = executeModelRequest(
                        model = fallbackModel,
                        prompt = prompt,
                        audioBase64 = audioBase64,
                        apiKey = apiKey,
                        mode = mode
                    )
                    if (fallbackResult is ExecuteResult.Success && fallbackResult.text.isNotBlank()) {
                        return@withContext Result.Success(fallbackResult.text, "$fallbackModel (Fallback)")
                    }
                }
                return@withContext Result.Success(primaryResult.text, primaryTargetModel)
            }
            is ExecuteResult.ServerError -> {
                if (allowFallback) {
                    val fallbackModel = if (isTranscribeModel(primaryTargetModel)) MODEL_FLASH_3_5 else MODEL_FLASH_2_5
                    Log.w(TAG, "Cascade failover: $primaryTargetModel -> $fallbackModel due to HTTP ${primaryResult.code}")

                    val fallbackResult = executeModelRequest(
                        model = fallbackModel,
                        prompt = prompt,
                        audioBase64 = audioBase64,
                        apiKey = apiKey,
                        mode = mode
                    )

                    when (fallbackResult) {
                        is ExecuteResult.Success -> {
                            if (fallbackResult.text.isNotBlank()) {
                                Log.i(TAG, "Failover to $fallbackModel succeeded in ${System.currentTimeMillis() - startTime}ms")
                                return@withContext Result.Success(fallbackResult.text, "$fallbackModel (Fallback)")
                            }
                        }
                        is ExecuteResult.ServerError -> {
                            return@withContext Result.Error(fallbackResult.message, fallbackResult.code)
                        }
                        is ExecuteResult.NetworkError -> {
                            return@withContext Result.Error(fallbackResult.message)
                        }
                    }
                }
                return@withContext Result.Error(primaryResult.message, primaryResult.code)
            }
            is ExecuteResult.NetworkError -> {
                return@withContext Result.Error(primaryResult.message)
            }
        }
    }

    private sealed class ExecuteResult {
        data class Success(val text: String) : ExecuteResult()
        data class ServerError(val message: String, val code: Int) : ExecuteResult()
        data class NetworkError(val message: String) : ExecuteResult()
    }

    private fun executeModelRequest(
        model: String,
        prompt: String,
        audioBase64: String,
        apiKey: String,
        mode: TranscriptionMode
    ): ExecuteResult {
        return if (isTranscribeModel(model)) {
            executeInteractionsTranscribe(
                model = model,
                audioBase64 = audioBase64,
                apiKey = apiKey,
                mode = mode
            )
        } else {
            executeGenerateContent(
                model = model,
                prompt = prompt,
                audioBase64 = audioBase64,
                apiKey = apiKey
            )
        }
    }

    /**
     * Calls the official Gemini Interactions API (/v1beta/interactions) for gemini-3.5-transcribe
     * with inline base64 WAV audio and native transcription_config.mode (smart | verbatim).
     */
    private fun executeInteractionsTranscribe(
        model: String,
        audioBase64: String,
        apiKey: String,
        mode: TranscriptionMode
    ): ExecuteResult {
        val payload = buildInteractionsTranscribePayload(
            model = model,
            audioBase64 = audioBase64,
            mode = mode
        )

        val request = Request.Builder()
            .url(INTERACTIONS_URL)
            .addHeader("x-goog-api-key", apiKey.trim())
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        return try {
            httpClient.newCall(request).execute().use { response ->
                val responseBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val errorMsg = parseErrorMessage(responseBody, response.code)
                    Log.e(TAG, "Interactions API ($model) returned HTTP ${response.code}: $errorMsg")
                    return ExecuteResult.ServerError(errorMsg, response.code)
                }

                val parsedText = parseInteractionsText(responseBody)
                ExecuteResult.Success(parsedText)
            }
        } catch (e: IOException) {
            Log.e(TAG, "Network IO error with $model", e)
            ExecuteResult.NetworkError("Network connection error")
        } catch (e: Exception) {
            Log.e(TAG, "Unexpected error with $model", e)
            ExecuteResult.NetworkError(e.localizedMessage ?: "Unknown transcription failure")
        }
    }

    private fun executeGenerateContent(
        model: String,
        prompt: String,
        audioBase64: String,
        apiKey: String
    ): ExecuteResult {
        val payload = buildGenerateContentPayload(
            model = model,
            prompt = prompt,
            audioBase64 = audioBase64
        )

        val url = "$MODELS_BASE_URL/$model:generateContent"
        val request = Request.Builder()
            .url(url)
            .addHeader("x-goog-api-key", apiKey.trim())
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        return try {
            httpClient.newCall(request).execute().use { response ->
                val responseBody = response.body?.string().orEmpty()

                if (!response.isSuccessful) {
                    val errorMsg = parseErrorMessage(responseBody, response.code)
                    Log.e(TAG, "Model $model returned HTTP ${response.code}: $errorMsg")
                    return ExecuteResult.ServerError(errorMsg, response.code)
                }

                val parsedText = parseGenerateContentText(responseBody)
                ExecuteResult.Success(parsedText)
            }
        } catch (e: IOException) {
            Log.e(TAG, "Network IO error with $model", e)
            ExecuteResult.NetworkError("Network connection error")
        } catch (e: Exception) {
            Log.e(TAG, "Unexpected error with $model", e)
            ExecuteResult.NetworkError(e.localizedMessage ?: "Unknown transcription failure")
        }
    }

    private fun parseErrorMessage(responseBody: String, code: Int): String {
        return try {
            val json = JSONObject(responseBody)
            val error = json.optJSONObject("error")
            val message = error?.optString("message") ?: ""
            if (message.isNotBlank()) {
                when {
                    code == 400 && message.contains("API_KEY_INVALID", true) -> "Invalid API key"
                    code == 404 -> "Model not found in your region"
                    code == 429 -> "Rate limit reached. Auto-retrying..."
                    code == 503 -> "Server demand spike on this model"
                    else -> message
                }
            } else {
                "HTTP $code server error"
            }
        } catch (_: Exception) {
            "HTTP $code server error"
        }
    }
}

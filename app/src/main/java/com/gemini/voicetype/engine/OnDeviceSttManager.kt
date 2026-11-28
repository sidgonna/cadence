package com.gemini.voicetype.engine

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.vosk.Model
import org.vosk.Recognizer
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream

/**
 * On-Device Speech-to-Text Manager using the Vosk Kaldi offline speech engine.
 * Supports on-device model downloading, extraction, caching, and instant offline transcription.
 */
class OnDeviceSttManager(private val context: Context) {

    companion object {
        private const val TAG = "OnDeviceSttManager"
        private const val MODEL_DIR_NAME = "vosk-model-small-en-us"
        // Official official CDN URL for the small English model (~40MB)
        const val MODEL_DOWNLOAD_URL = "https://alphacephei.com/vosk/models/vosk-model-small-en-us-0.15.zip"

        @Volatile
        private var sharedModel: Model? = null
    }

    private val modelDir: File by lazy {
        File(context.filesDir, MODEL_DIR_NAME)
    }

    sealed class ModelState {
        object NotInstalled : ModelState()
        data class Downloading(val progressPercent: Int, val downloadedMb: Float, val totalMb: Float) : ModelState()
        object Extracting : ModelState()
        object Ready : ModelState()
        data class Error(val message: String) : ModelState()
    }

    sealed class Result {
        data class Success(val text: String, val modelUsed: String = "📱 On-Device Local") : Result()
        data class Error(val message: String) : Result()
    }

    /**
     * Checks whether the on-device model files exist and are ready.
     */
    fun isModelInstalled(): Boolean {
        if (!modelDir.exists() || !modelDir.isDirectory) return false
        val confFile = File(modelDir, "conf/model.conf")
        val amFile = File(modelDir, "am/final.mdl")
        return confFile.exists() || amFile.exists()
    }

    /**
     * Pre-loads the Vosk Model into memory in the background.
     */
    suspend fun preloadModel(): Boolean = withContext(Dispatchers.IO) {
        if (!isModelInstalled()) return@withContext false
        if (sharedModel != null) return@withContext true

        try {
            Log.i(TAG, "Loading Vosk on-device model from ${modelDir.absolutePath}...")
            sharedModel = Model(modelDir.absolutePath)
            Log.i(TAG, "Vosk on-device model loaded successfully.")
            true
        } catch (e: Throwable) {
            Log.e(TAG, "Error loading Vosk model", e)
            false
        }
    }

    /**
     * Transcribes 16kHz audio on-device completely offline.
     * Password / OTP uses [OnDeviceFormatMode.PASSWORD] (spoken case, digits, symbols).
     */
    suspend fun transcribeAudio(
        wavOrPcmBytes: ByteArray,
        formatMode: OnDeviceFormatMode = OnDeviceFormatMode.PROSE
    ): Result = withContext(Dispatchers.IO) {
        if (!isModelInstalled()) {
            return@withContext Result.Error("Offline model not installed. Open Settings to download.")
        }

        if (wavOrPcmBytes.isEmpty()) {
            return@withContext Result.Error("Audio buffer is empty.")
        }

        val model = sharedModel ?: run {
            try {
                Model(modelDir.absolutePath).also { sharedModel = it }
            } catch (e: Throwable) {
                Log.e(TAG, "Failed to initialize Vosk model", e)
                return@withContext Result.Error("Failed to initialize offline model: ${e.message}")
            }
        }

        val pcmData = VoskTranscript.pcmFromWavOrPcm(wavOrPcmBytes)

        try {
            val startTime = System.currentTimeMillis()
            val recognizer = Recognizer(model, 16000.0f)
            val parts = ArrayList<String>()
            var offset = 0
            while (offset < pcmData.size) {
                val n = VoskTranscript.nextChunkSize(pcmData.size - offset)
                if (n <= 0) break
                val slice = pcmData.copyOfRange(offset, offset + n)
                if (recognizer.acceptWaveForm(slice, n)) {
                    val uttered = VoskTranscript.textFromJson(recognizer.result)
                    if (uttered.isNotEmpty()) parts.add(uttered)
                }
                java.util.Arrays.fill(slice, 0.toByte())
                offset += n
            }
            val tail = VoskTranscript.textFromJson(recognizer.finalResult)
            if (tail.isNotEmpty()) parts.add(tail)
            recognizer.close()

            val elapsed = System.currentTimeMillis() - startTime
            val rawText = VoskTranscript.mergeUtterances(parts)

            Log.i(TAG, "On-device transcription completed in ${elapsed}ms")

            if (rawText.isBlank()) {
                Result.Error("No speech detected")
            } else {
                val text = OnDeviceFormatGate.format(rawText, formatMode)
                Result.Success(text, "On-Device Local")
            }
        } catch (e: Throwable) {
            Log.e(TAG, "On-device speech recognition error", e)
            Result.Error("On-device recognition error: ${e.localizedMessage ?: "Unknown"}")
        } finally {
            java.util.Arrays.fill(pcmData, 0.toByte())
        }
    }

    /**
     * Downloads the lightweight model zip (~40MB) and extracts it to internal storage.
     */
    suspend fun downloadAndInstallModel(
        onProgress: (ModelState) -> Unit
    ): Boolean = withContext(Dispatchers.IO) {
        val client = OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .build()

        val tempZipFile = File(context.cacheDir, "vosk_model_temp.zip")
        if (tempZipFile.exists()) tempZipFile.delete()

        try {
            Log.i(TAG, "Starting model download from $MODEL_DOWNLOAD_URL...")
            val request = Request.Builder().url(MODEL_DOWNLOAD_URL).build()
            val response = client.newCall(request).execute()

            if (!response.isSuccessful) {
                onProgress(ModelState.Error("Download failed: HTTP ${response.code}"))
                return@withContext false
            }

            val body = response.body ?: run {
                onProgress(ModelState.Error("Empty response from server"))
                return@withContext false
            }

            val totalBytes = body.contentLength()
            val inputStream = body.byteStream()
            val outputStream = FileOutputStream(tempZipFile)

            val buffer = ByteArray(8192)
            var bytesRead: Int
            var totalRead = 0L
            var lastUpdate = System.currentTimeMillis()

            while (inputStream.read(buffer).also { bytesRead = it } != -1) {
                outputStream.write(buffer, 0, bytesRead)
                totalRead += bytesRead

                val now = System.currentTimeMillis()
                if (now - lastUpdate > 150) {
                    val percent = if (totalBytes > 0) ((totalRead * 100) / totalBytes).toInt() else -1
                    val downloadedMb = totalRead / (1024f * 1024f)
                    val totalMb = totalBytes / (1024f * 1024f)
                    onProgress(ModelState.Downloading(percent, downloadedMb, totalMb))
                    lastUpdate = now
                }
            }

            outputStream.flush()
            outputStream.close()
            inputStream.close()

            // Extraction phase
            onProgress(ModelState.Extracting)
            Log.i(TAG, "Extracting model zip to ${modelDir.absolutePath}...")

            if (modelDir.exists()) {
                modelDir.deleteRecursively()
            }
            modelDir.mkdirs()

            unzipStrippingRoot(tempZipFile, modelDir)
            tempZipFile.delete()

            // Verify installation
            if (isModelInstalled()) {
                // Pre-warm the model
                preloadModel()
                onProgress(ModelState.Ready)
                Log.i(TAG, "Model installation complete and verified.")
                true
            } else {
                onProgress(ModelState.Error("Extraction finished but model files were not found."))
                false
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to download and extract model", e)
            tempZipFile.delete()
            onProgress(ModelState.Error("Error: ${e.localizedMessage ?: "Download failed"}"))
            false
        }
    }

    /**
     * Unzips an archive into destDir, stripping any single top-level directory.
     */
    private fun unzipStrippingRoot(zipFile: File, destDir: File) {
        ZipInputStream(BufferedInputStream(zipFile.inputStream())).use { zis ->
            var entry: ZipEntry? = zis.nextEntry
            while (entry != null) {
                val rawName = entry.name
                // Skip Mac/zip artifacts
                if (!rawName.startsWith("__MACOSX") && !rawName.contains("/.")) {
                    // Strip the first directory component (e.g. "vosk-model-small-en-us-0.15/")
                    val relativePath = rawName.substringAfter('/')
                    if (relativePath.isNotEmpty()) {
                        val outFile = File(destDir, relativePath)
                        if (entry.isDirectory) {
                            outFile.mkdirs()
                        } else {
                            outFile.parentFile?.mkdirs()
                            FileOutputStream(outFile).use { fos ->
                                zis.copyTo(fos)
                            }
                        }
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
    }

    /**
     * Deletes the local on-device model to reclaim storage.
     */
    fun deleteModel(): Boolean {
        sharedModel = null
        File(context.cacheDir, "vosk_model_temp.zip").delete()
        return if (modelDir.exists()) {
            modelDir.deleteRecursively()
        } else {
            true
        }
    }
}

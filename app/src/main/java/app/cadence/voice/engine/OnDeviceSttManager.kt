package app.cadence.voice.engine

import android.content.Context
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import app.cadence.voice.api.CadenceHttp
import okhttp3.Request
import org.vosk.Model
import org.vosk.Recognizer
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

/**
 * On-Device Speech-to-Text Manager using the Vosk Kaldi offline speech engine.
 * Supports on-device model downloading, extraction, caching, and instant offline transcription.
 */
class OnDeviceSttManager(private val context: Context) {

    companion object {
        private const val TAG = "OnDeviceSttManager"
        private const val MODEL_DIR_NAME = "vosk-model-small-en-us"
        // Official Vosk host for the small English model (~40 MB zip, ~68 MB unpacked)
        const val MODEL_DOWNLOAD_URL = "https://alphacephei.com/vosk/models/vosk-model-small-en-us-0.15.zip"
        // SHA-256 of vosk-model-small-en-us-0.15.zip; any other file is rejected before extraction.
        const val MODEL_SHA256 = "30f26242c4eb449f948e42cb302dd7a686cb29a3423a8367f99ff41780942498"
        private const val READY_MARKER = ".cadence-ready"
        private const val MAX_DOWNLOAD_BYTES = 120L * 1024 * 1024

        @Volatile
        private var sharedModel: Model? = null
        private val modelLock = Any()

        // The download lives at app level, not in a dialog, so closing the sheet
        // (or leaving Settings) never kills it. The UI just observes [downloadState].
        private val downloadScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        @Volatile
        private var downloadJob: Job? = null
        private val _downloadState = MutableStateFlow<ModelState?>(null)
        // Bumped on every start/cancel. A download only publishes state while its own
        // generation is current, so a late progress tick from a cancelled job (still
        // blocked in read()) can't overwrite the state the cancel just set.
        private val stateLock = Any()
        private var downloadGeneration = 0
        private const val MAX_ATTEMPTS = 3
    }

    /** Latest download/install state, or null when no download has run in this process. */
    val downloadState: StateFlow<ModelState?> get() = _downloadState.asStateFlow()

    val isDownloading: Boolean get() = downloadJob?.isActive == true

    /** Starts the model download in the background. No-op while one is already running. */
    fun startDownload() {
        synchronized(modelLock) {
            if (downloadJob?.isActive == true) return
            val generation = synchronized(stateLock) {
                downloadGeneration++
                _downloadState.value = ModelState.Downloading(0, 0f, 0f)
                downloadGeneration
            }
            downloadJob = downloadScope.launch {
                downloadAndInstallModel { state ->
                    synchronized(stateLock) {
                        if (generation == downloadGeneration) _downloadState.value = state
                    }
                }
            }
        }
    }

    /** Stops a running download and removes partial files. */
    fun cancelDownload() {
        val job = downloadJob
        downloadJob = null
        synchronized(stateLock) {
            downloadGeneration++
            _downloadState.value = if (isModelInstalled()) ModelState.Ready else ModelState.NotInstalled
        }
        job?.cancel()
        // The cancelled job deletes its own partial files when it unwinds; clean up here too
        // in case it never started writing.
        File(context.cacheDir, "vosk_model_temp.zip").delete()
        File(context.filesDir, "$MODEL_DIR_NAME.staging").deleteRecursively()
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
        data class Success(val text: String, val modelUsed: String = "On-Device Local") : Result()
        data class Error(val message: String) : Result()
    }

    /**
     * Checks whether the on-device model files exist and are ready.
     */
    fun isModelInstalled(): Boolean {
        if (!modelDir.isDirectory) return false
        // Marker is written only after a complete, verified extraction.
        // Older installs (before the marker existed) are accepted when both core files exist.
        return File(modelDir, READY_MARKER).exists() || looksLikeModel(modelDir)
    }

    /**
     * Pre-loads the Vosk Model into memory in the background.
     */
    suspend fun preloadModel(): Boolean = withContext(Dispatchers.IO) {
        if (!isModelInstalled()) return@withContext false
        if (sharedModel != null) return@withContext true

        try {
            synchronized(modelLock) {
                if (sharedModel == null) sharedModel = Model(modelDir.absolutePath)
            }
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

        val pcmData = VoskTranscript.pcmFromWavOrPcm(wavOrPcmBytes)

        try {
            val startTime = System.currentTimeMillis()
            val parts = ArrayList<String>()
            // The lock keeps releaseFromMemory()/deleteModel() from freeing native memory mid-decode.
            synchronized(modelLock) {
                val model = sharedModel ?: Model(modelDir.absolutePath).also { sharedModel = it }
                val recognizer = Recognizer(model, 16000.0f)
                try {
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
                } finally {
                    recognizer.close()
                }
            }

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
            Result.Error("Offline recognition failed. Try again.")
        } finally {
            java.util.Arrays.fill(pcmData, 0.toByte())
        }
    }

    /**
     * Downloads the model zip (~40 MB), checks its SHA-256, and extracts it safely.
     * Extraction goes to a temp folder first and is swapped in only when complete,
     * so an interrupted download never leaves a half-installed model.
     */
    suspend fun downloadAndInstallModel(
        onProgress: (ModelState) -> Unit
    ): Boolean = withContext(Dispatchers.IO) {
        val client = CadenceHttp.base.newBuilder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .build()

        val tempZipFile = File(context.cacheDir, "vosk_model_temp.zip")
        val stagingDir = File(context.filesDir, "$MODEL_DIR_NAME.staging")
        tempZipFile.delete()
        stagingDir.deleteRecursively()

        try {
            // A network switch (Wi-Fi to mobile) can drop the connection mid-download.
            // Retry from the start a couple of times before giving up.
            var attempt = 0
            while (true) {
                attempt++
                try {
                    val request = Request.Builder().url(MODEL_DOWNLOAD_URL).build()
                    client.newCall(request).execute().use { response ->
                        if (!response.isSuccessful) {
                            onProgress(ModelState.Error("Download failed: HTTP ${response.code}"))
                            return@withContext false
                        }
                        val body = response.body ?: run {
                            onProgress(ModelState.Error("Empty response from server"))
                            return@withContext false
                        }
                        val totalBytes = body.contentLength()
                        if (totalBytes > MAX_DOWNLOAD_BYTES) {
                            onProgress(ModelState.Error("Unexpected model size"))
                            return@withContext false
                        }
                        body.byteStream().use { input ->
                            FileOutputStream(tempZipFile).use { output ->
                                val buffer = ByteArray(16 * 1024)
                                var totalRead = 0L
                                var lastUpdate = 0L
                                while (true) {
                                    coroutineContext.ensureActive()
                                    val n = input.read(buffer)
                                    if (n < 0) break
                                    totalRead += n
                                    if (totalRead > MAX_DOWNLOAD_BYTES) throw java.io.IOException("Download too large")
                                    output.write(buffer, 0, n)
                                    val now = System.currentTimeMillis()
                                    if (now - lastUpdate > 150) {
                                        val percent = if (totalBytes > 0) ((totalRead * 100) / totalBytes).toInt() else -1
                                        onProgress(
                                            ModelState.Downloading(
                                                percent,
                                                totalRead / (1024f * 1024f),
                                                totalBytes / (1024f * 1024f)
                                            )
                                        )
                                        lastUpdate = now
                                    }
                                }
                            }
                        }
                    }
                    break
                } catch (e: java.io.IOException) {
                    if (attempt >= MAX_ATTEMPTS || e.message == "Download too large") throw e
                    tempZipFile.delete()
                    delay(2000L * attempt)
                }
            }

            // Integrity: the native Vosk loader parses these files, so only a known archive is accepted.
            if (MODEL_SHA256.isNotEmpty()) {
                val actual = SafeUnzip.sha256Hex(tempZipFile)
                if (!actual.equals(MODEL_SHA256, ignoreCase = true)) {
                    tempZipFile.delete()
                    onProgress(ModelState.Error("Model file failed its integrity check. Try again later."))
                    return@withContext false
                }
            }

            coroutineContext.ensureActive()
            onProgress(ModelState.Extracting)
            stagingDir.mkdirs()
            tempZipFile.inputStream().use { SafeUnzip.extractStrippingRoot(it, stagingDir) }
            tempZipFile.delete()

            if (!looksLikeModel(stagingDir)) {
                stagingDir.deleteRecursively()
                onProgress(ModelState.Error("Extraction finished but model files were not found."))
                return@withContext false
            }
            File(stagingDir, READY_MARKER).writeText(MODEL_DOWNLOAD_URL)

            closeSharedModel()
            modelDir.deleteRecursively()
            if (!stagingDir.renameTo(modelDir)) {
                stagingDir.deleteRecursively()
                onProgress(ModelState.Error("Could not finish installing the model."))
                return@withContext false
            }

            // Prove the engine can actually open the model before saying "Installed".
            if (!preloadModel()) {
                onProgress(ModelState.Error("The model downloaded but could not start on this phone."))
                return@withContext false
            }
            onProgress(ModelState.Ready)
            true
        } catch (e: CancellationException) {
            tempZipFile.delete()
            stagingDir.deleteRecursively()
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Model install failed: ${e.javaClass.simpleName}: ${e.message}")
            tempZipFile.delete()
            stagingDir.deleteRecursively()
            onProgress(ModelState.Error(friendlyError(e)))
            false
        }
    }

    private fun friendlyError(e: Exception): String = when (e) {
        is java.net.UnknownHostException -> "No internet connection. Connect and try again."
        is java.net.SocketTimeoutException -> "The connection timed out. Try again."
        is javax.net.ssl.SSLException -> "Secure connection to the model server failed. Try another network."
        is java.io.IOException -> if (e.message?.contains("ENOSPC") == true || e.message?.contains("No space") == true) {
            "Not enough storage. Free about 150 MB and try again."
        } else {
            "Download failed. Check your connection and try again."
        }
        else -> "Download failed. Check your connection and try again."
    }

    private fun looksLikeModel(dir: File): Boolean =
        File(dir, "conf/model.conf").exists() && File(dir, "am/final.mdl").exists()

    private fun closeSharedModel() {
        synchronized(modelLock) {
            val model = sharedModel
            sharedModel = null
            try {
                model?.close()
            } catch (_: Throwable) {
            }
        }
    }

    /** Frees the ~70 MB native model from RAM. Called when the keyboard is idle in the background. */
    fun releaseFromMemory() = closeSharedModel()

    /**
     * Deletes the local on-device model to reclaim storage.
     */
    fun deleteModel(): Boolean {
        val job = downloadJob
        downloadJob = null
        synchronized(stateLock) {
            downloadGeneration++
            _downloadState.value = ModelState.NotInstalled
        }
        job?.cancel()
        closeSharedModel()
        File(context.cacheDir, "vosk_model_temp.zip").delete()
        File(context.filesDir, "$MODEL_DIR_NAME.staging").deleteRecursively()
        return if (modelDir.exists()) {
            modelDir.deleteRecursively()
        } else {
            true
        }
    }
}

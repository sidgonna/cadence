package app.cadence.voice.audio

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Arrays
import kotlin.math.sqrt

/**
 * Captures 16 kHz mono PCM16 into one pre-sized buffer that Cadence owns,
 * so every byte of voice can be zeroed after use (a ByteArrayOutputStream keeps
 * hidden copies when it grows and its reset() does not wipe them).
 *
 * Takes are capped at [MAX_SECONDS]: this bounds RAM (~5.8 MB) and keeps the
 * inline request under the cloud APIs' size limits. At the cap, [onMaxDuration] fires.
 */
class AudioRecorderManager(
    private val context: android.content.Context,
    /** Live loudness and pitch bands for the motion. Numbers only, no audio. */
    private val signal: VoiceSignal,
    private val onError: (String) -> Unit,
    private val onMaxDuration: () -> Unit = {}
) {
    companion object {
        private const val TAG = "AudioRecorderManager"
        const val SAMPLE_RATE = 16000
        const val MAX_SECONDS = 180
        private const val BYTES_PER_SECOND = SAMPLE_RATE * 2
        private const val MAX_BYTES = MAX_SECONDS * BYTES_PER_SECOND
        private const val CHANNEL_CONFIG = AudioFormat.CHANNEL_IN_MONO
        private const val AUDIO_FORMAT = AudioFormat.ENCODING_PCM_16BIT
        private const val MIN_TAKE_MS = 400L
        private const val SPEECH_RMS_FLOOR = 280.0
    }

    private var audioRecord: AudioRecord? = null
    private var recordingJob: Job? = null
    private val recordingScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Any()
    private val spectrum = VoiceSpectrum()

    // Grows in 1 MB steps up to MAX_BYTES. Old arrays are zeroed before being dropped.
    private var pcm = ByteArray(0)
    private var pcmLength = 0
    private var recordingStartTime = 0L
    @Volatile private var peakRms = 0.0

    @Volatile
    var isRecording: Boolean = false
        private set

    val elapsedMs: Long
        get() = if (isRecording) System.currentTimeMillis() - recordingStartTime else 0L

    @SuppressLint("MissingPermission")
    fun startRecording() {
        if (isRecording) return

        val minBufferSize = AudioRecord.getMinBufferSize(SAMPLE_RATE, CHANNEL_CONFIG, AUDIO_FORMAT)
        if (minBufferSize <= 0) {
            onError("Microphone error. Try again.")
            return
        }
        val bufferSize = maxOf(minBufferSize * 4, SAMPLE_RATE * 2)

        val audioManager = context.getSystemService(android.content.Context.AUDIO_SERVICE) as android.media.AudioManager
        val inCall = audioManager.mode == android.media.AudioManager.MODE_IN_CALL ||
            audioManager.mode == android.media.AudioManager.MODE_IN_COMMUNICATION
        val audioSources = if (inCall) {
            intArrayOf(
                MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                MediaRecorder.AudioSource.MIC
            )
        } else {
            intArrayOf(
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                MediaRecorder.AudioSource.MIC,
                MediaRecorder.AudioSource.DEFAULT
            )
        }

        var record: AudioRecord? = null
        for (source in audioSources) {
            try {
                val candidate = AudioRecord(source, SAMPLE_RATE, CHANNEL_CONFIG, AUDIO_FORMAT, bufferSize)
                if (candidate.state == AudioRecord.STATE_INITIALIZED) {
                    record = candidate
                    break
                }
                candidate.release()
            } catch (e: Exception) {
                Log.w(TAG, "AudioRecord source $source unavailable")
            }
        }
        if (record == null) {
            onError("Microphone is busy or unavailable")
            return
        }

        synchronized(lock) { wipeBuffer() }
        peakRms = 0.0

        try {
            record.startRecording()
            if (record.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
                record.release()
                onError("Microphone could not start")
                return
            }
        } catch (e: Exception) {
            record.release()
            onError("Microphone could not start")
            return
        }

        audioRecord = record
        recordingStartTime = System.currentTimeMillis()
        isRecording = true

        recordingJob = recordingScope.launch {
            val buffer = ShortArray(VoiceSpectrum.N)
            var consecutiveErrors = 0
            try {
                while (isActive && isRecording) {
                    val readCount = record.read(buffer, 0, buffer.size)
                    if (readCount > 0) {
                        consecutiveErrors = 0
                        var sum = 0.0
                        for (i in 0 until readCount) sum += buffer[i] * buffer[i]
                        val rms = sqrt(sum / readCount)
                        if (rms > peakRms) peakRms = rms
                        spectrum.analyze(buffer, readCount, signal)

                        val full = synchronized(lock) { append(buffer, readCount) }
                        if (full) {
                            onMaxDuration()
                            break
                        }
                    } else if (readCount < 0) {
                        consecutiveErrors++
                        if (consecutiveErrors > 15) {
                            onError("Microphone input stopped")
                            break
                        }
                    }
                }
            } finally {
                Arrays.fill(buffer, 0)
            }
        }
    }

    /** Stops and returns a WAV take, or null if it was too short or silent. Caller must zero the result. */
    fun stopRecording(): ByteArray? {
        if (!isRecording) return null
        val durationMs = System.currentTimeMillis() - recordingStartTime
        haltCapture()

        return synchronized(lock) {
            val tooQuiet = pcmLength == 0 || durationMs < MIN_TAKE_MS || peakRms < SPEECH_RMS_FLOOR
            val wav = if (tooQuiet) null else wrapPcmInWav(pcm, pcmLength, SAMPLE_RATE, 1, 16)
            wipeBuffer()
            wav
        }
    }

    fun cancelRecording() {
        haltCapture()
        synchronized(lock) { wipeBuffer() }
    }

    /** Stops the mic, waits for the reader to finish, then releases the native recorder (no read/release race). */
    private fun haltCapture() {
        isRecording = false
        val record = audioRecord
        audioRecord = null
        try {
            record?.stop() // unblocks a pending read()
        } catch (_: Exception) {
        }
        val job = recordingJob
        recordingJob = null
        if (job != null) {
            runBlocking { withTimeoutOrNull(500) { job.cancelAndJoin() } }
        }
        try {
            record?.release()
        } catch (_: Exception) {
        }
        signal.reset()
    }

    /** Returns true when the take reached MAX_BYTES. Must hold [lock]. */
    private fun append(samples: ShortArray, count: Int): Boolean {
        val needed = pcmLength + count * 2
        if (needed > pcm.size) {
            val grown = minOf(MAX_BYTES, maxOf(needed, pcm.size + 1024 * 1024))
            val next = ByteArray(grown)
            System.arraycopy(pcm, 0, next, 0, pcmLength)
            Arrays.fill(pcm, 0)
            pcm = next
        }
        val writable = minOf(count, (pcm.size - pcmLength) / 2)
        for (i in 0 until writable) {
            val s = samples[i].toInt()
            pcm[pcmLength++] = (s and 0xFF).toByte()
            pcm[pcmLength++] = ((s shr 8) and 0xFF).toByte()
        }
        return pcmLength >= MAX_BYTES
    }

    /** Must hold [lock]. */
    private fun wipeBuffer() {
        Arrays.fill(pcm, 0)
        pcmLength = 0
    }

    private fun wrapPcmInWav(
        pcmData: ByteArray,
        length: Int,
        sampleRate: Int,
        channels: Short,
        bitsPerSample: Short
    ): ByteArray {
        val byteRate = sampleRate * channels * bitsPerSample / 8
        val blockAlign = (channels * bitsPerSample / 8).toShort()
        val header = java.nio.ByteBuffer.allocate(44).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        header.put("RIFF".toByteArray(Charsets.US_ASCII))
        header.putInt(length + 36)
        header.put("WAVE".toByteArray(Charsets.US_ASCII))
        header.put("fmt ".toByteArray(Charsets.US_ASCII))
        header.putInt(16)
        header.putShort(1.toShort())
        header.putShort(channels)
        header.putInt(sampleRate)
        header.putInt(byteRate)
        header.putShort(blockAlign)
        header.putShort(bitsPerSample)
        header.put("data".toByteArray(Charsets.US_ASCII))
        header.putInt(length)

        val wav = ByteArray(44 + length)
        System.arraycopy(header.array(), 0, wav, 0, 44)
        System.arraycopy(pcmData, 0, wav, 44, length)
        return wav
    }
}

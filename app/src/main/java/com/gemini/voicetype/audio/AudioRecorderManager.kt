package com.gemini.voicetype.audio

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Arrays
import kotlin.math.sqrt

class AudioRecorderManager(
    private val context: android.content.Context,
    private val onAmplitudeChanged: (Float) -> Unit,
    private val onError: (String) -> Unit
) {
    companion object {
        private const val TAG = "AudioRecorderManager"
        const val SAMPLE_RATE = 16000
        private const val CHANNEL_CONFIG = AudioFormat.CHANNEL_IN_MONO
        private const val AUDIO_FORMAT = AudioFormat.ENCODING_PCM_16BIT
    }

    private var audioRecord: AudioRecord? = null
    private var recordingJob: Job? = null
    private val audioDataStream = ByteArrayOutputStream()
    private val pcmScratch = ByteBuffer.allocate(2048).order(ByteOrder.LITTLE_ENDIAN)
    private val recordingScope = CoroutineScope(Dispatchers.IO)
    private var recordingStartTime: Long = 0L
    private var peakRms: Double = 0.0

    @Volatile
    var isRecording: Boolean = false
        private set

    @SuppressLint("MissingPermission")
    fun startRecording() {
        if (isRecording) return

        val minBufferSize = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            CHANNEL_CONFIG,
            AUDIO_FORMAT
        )

        if (minBufferSize <= 0) {
            onError("Microphone error: Invalid audio buffer size")
            return
        }

        // Ample buffer headroom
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

        var initializedRecord: AudioRecord? = null
        for (source in audioSources) {
            try {
                val record = AudioRecord(source, SAMPLE_RATE, CHANNEL_CONFIG, AUDIO_FORMAT, bufferSize)
                if (record.state == AudioRecord.STATE_INITIALIZED) {
                    initializedRecord = record
                    Log.i(TAG, "AudioRecord successfully initialized with source: $source")
                    break
                } else {
                    record.release()
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed initializing AudioRecord with source $source: ${e.message}")
            }
        }

        if (initializedRecord == null) {
            onError("Unable to initialize microphone hardware")
            return
        }

        audioRecord = initializedRecord

        synchronized(audioDataStream) {
            audioDataStream.reset()
        }
        recordingStartTime = System.currentTimeMillis()
        peakRms = 0.0

        try {
            audioRecord?.startRecording()
            if (audioRecord?.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
                onError("Microphone recording could not be started")
                audioRecord?.release()
                audioRecord = null
                return
            }
            isRecording = true
            Log.i(TAG, "Microphone recording started actively.")
        } catch (e: Exception) {
            Log.e(TAG, "Exception starting audioRecord", e)
            onError("Microphone failed to start: ${e.localizedMessage}")
            audioRecord?.release()
            audioRecord = null
            return
        }

        recordingJob = recordingScope.launch {
            val buffer = ShortArray(1024)
            var consecutiveErrors = 0
            while (isActive && isRecording) {
                val currentRecord = audioRecord ?: break
                val readCount = currentRecord.read(buffer, 0, buffer.size)

                if (readCount > 0) {
                    consecutiveErrors = 0
                    // Calculate RMS amplitude for neural visualizer
                    var sum = 0.0
                    for (i in 0 until readCount) {
                        sum += buffer[i] * buffer[i]
                    }
                    val rms = sqrt(sum / readCount)
                    if (rms > peakRms) peakRms = rms
                    val normalized = (rms / 6500.0).toFloat().coerceIn(0f, 1f)
                    onAmplitudeChanged(normalized)

                    // Write PCM samples to output stream
                    pcmScratch.clear()
                    for (i in 0 until readCount) {
                        pcmScratch.putShort(buffer[i])
                    }
                    synchronized(audioDataStream) {
                        audioDataStream.write(pcmScratch.array(), 0, readCount * 2)
                    }
                    Arrays.fill(buffer, 0, readCount, 0)
                } else if (readCount < 0) {
                    consecutiveErrors++
                    Log.w(TAG, "AudioRecord.read returned error code: $readCount (count: $consecutiveErrors)")
                    if (consecutiveErrors > 15) {
                        onError("Microphone input disconnected or blocked")
                        break
                    }
                }
            }
        }
    }

    fun stopRecording(): ByteArray? {
        if (!isRecording) return null
        isRecording = false
        recordingJob?.cancel()
        recordingJob = null

        val durationMs = System.currentTimeMillis() - recordingStartTime

        try {
            audioRecord?.stop()
            audioRecord?.release()
        } catch (e: Exception) {
            Log.w(TAG, "Error stopping audioRecord: ${e.message}")
        } finally {
            audioRecord = null
            onAmplitudeChanged(0.0f)
        }

        val rawPcm = synchronized(audioDataStream) {
            audioDataStream.toByteArray()
        }
        synchronized(audioDataStream) {
            audioDataStream.reset()
        }

        if (rawPcm.isEmpty() || durationMs < 400 || peakRms < 280.0) {
            Arrays.fill(rawPcm, 0)
            return null
        }

        val wav = wrapPcmInWav(rawPcm, SAMPLE_RATE, 1, 16)
        Arrays.fill(rawPcm, 0)
        return wav
    }

    fun cancelRecording() {
        isRecording = false
        recordingJob?.cancel()
        recordingJob = null
        try {
            audioRecord?.stop()
            audioRecord?.release()
        } catch (e: Exception) {
            // Ignore
        } finally {
            audioRecord = null
            synchronized(audioDataStream) {
                val leftover = audioDataStream.toByteArray()
                Arrays.fill(leftover, 0)
                audioDataStream.reset()
            }
            onAmplitudeChanged(0.0f)
        }
    }

    /**
     * Prepend standard 44-byte RIFF/WAVE header
     */
    private fun wrapPcmInWav(
        pcmData: ByteArray,
        sampleRate: Int,
        channels: Short,
        bitsPerSample: Short
    ): ByteArray {
        val totalAudioLen = pcmData.size
        val totalDataLen = totalAudioLen + 36
        val byteRate = sampleRate * channels * bitsPerSample / 8
        val blockAlign = (channels * bitsPerSample / 8).toShort()

        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        // RIFF chunk
        header.put("RIFF".toByteArray(Charsets.US_ASCII))
        header.putInt(totalDataLen)
        header.put("WAVE".toByteArray(Charsets.US_ASCII))
        // fmt chunk
        header.put("fmt ".toByteArray(Charsets.US_ASCII))
        header.putInt(16) // Subchunk1Size for PCM
        header.putShort(1.toShort()) // AudioFormat 1 = PCM
        header.putShort(channels)
        header.putInt(sampleRate)
        header.putInt(byteRate)
        header.putShort(blockAlign)
        header.putShort(bitsPerSample)
        // data chunk
        header.put("data".toByteArray(Charsets.US_ASCII))
        header.putInt(totalAudioLen)

        val wavOutput = ByteArray(44 + totalAudioLen)
        System.arraycopy(header.array(), 0, wavOutput, 0, 44)
        System.arraycopy(pcmData, 0, wavOutput, 44, totalAudioLen)
        return wavOutput
    }
}

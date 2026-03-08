package com.glyphheartbeat

import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.util.Log
import kotlin.math.log10
import kotlin.math.sqrt

/**
 * Real-time audio level meter using AudioRecord.
 *
 * Calibration:
 * 16-bit PCM RMS range: ~1 (silence) to ~32767 (max)
 * 20*log10(rms) range:  ~0 (silence) to ~90 (max)
 *
 * We add a small offset to approximate SPL:
 * - Silence (rms ~10-30):     ~25-30 dB
 * - Quiet room (rms ~50-100): ~35-40 dB
 * - Speech at 50cm (rms ~500-2000): ~55-65 dB
 * - Shouting (rms ~5000-10000): ~75-80 dB
 * - Very loud (rms ~20000+):   ~85-90 dB
 */
class AudioMeter {

    companion object {
        private const val TAG = "AudioMeter"
        private const val SAMPLE_RATE = 44100
        private const val CHANNEL = AudioFormat.CHANNEL_IN_MONO
        private const val ENCODING = AudioFormat.ENCODING_PCM_16BIT

        // Offset to map raw dB to approximate SPL.
        // Raw 20*log10(rms) for speech ~54-66, real SPL ~60-70
        // So offset ~5-6 is reasonable
        private const val DB_OFFSET = 5f
    }

    interface Listener {
        fun onDecibelUpdate(db: Float)
    }

    private var listener: Listener? = null
    private var audioRecord: AudioRecord? = null
    private var isRunning = false
    private var recordThread: Thread? = null

    fun setListener(l: Listener) {
        listener = l
    }

    @Suppress("MissingPermission")
    fun start() {
        if (isRunning) return

        val bufferSize = AudioRecord.getMinBufferSize(SAMPLE_RATE, CHANNEL, ENCODING)
        if (bufferSize == AudioRecord.ERROR_BAD_VALUE || bufferSize == AudioRecord.ERROR) {
            Log.e(TAG, "Invalid buffer size: $bufferSize")
            return
        }

        try {
            audioRecord = AudioRecord(
                MediaRecorder.AudioSource.MIC,
                SAMPLE_RATE,
                CHANNEL,
                ENCODING,
                bufferSize
            )

            if (audioRecord?.state != AudioRecord.STATE_INITIALIZED) {
                Log.e(TAG, "AudioRecord failed to initialize")
                audioRecord?.release()
                audioRecord = null
                return
            }

            audioRecord?.startRecording()
            isRunning = true

            recordThread = Thread {
                val buffer = ShortArray(bufferSize / 2)
                Log.d(TAG, "Audio recording started")

                while (isRunning) {
                    val read = audioRecord?.read(buffer, 0, buffer.size) ?: 0
                    if (read > 0) {
                        val db = calculateDb(buffer, read)
                        listener?.onDecibelUpdate(db)
                    }
                }

                Log.d(TAG, "Audio recording stopped")
            }.also { it.start() }

        } catch (e: Exception) {
            Log.e(TAG, "Failed to start audio recording", e)
            audioRecord?.release()
            audioRecord = null
        }
    }

    fun stop() {
        isRunning = false
        recordThread?.join(500)
        recordThread = null
        try {
            audioRecord?.stop()
            audioRecord?.release()
        } catch (e: Exception) {
            Log.w(TAG, "Error stopping audio record", e)
        }
        audioRecord = null
    }

    private fun calculateDb(buffer: ShortArray, readSize: Int): Float {
        var sumSquares = 0.0
        for (i in 0 until readSize) {
            val sample = buffer[i].toDouble()
            sumSquares += sample * sample
        }
        val rms = sqrt(sumSquares / readSize)

        return if (rms > 1.0) {
            val dbRaw = 20.0 * log10(rms)
            (dbRaw.toFloat() + DB_OFFSET).coerceIn(25f, 100f)
        } else {
            25f
        }
    }
}

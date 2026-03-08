package com.glyphheartbeat

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.core.content.ContextCompat

/**
 * Glyph Decibel Toy — real-time sound level meter on the Glyph Matrix.
 *
 * Shows a circular gauge with dB level, concentric rings, and peak marker.
 * Long press toggles between gauge view and circular waveform view.
 */
class DecibelToyService : GlyphMatrixService(), AudioMeter.Listener {

    companion object {
        private const val TAG = "DecibelToy"
        private const val FRAME_INTERVAL_MS = 33L  // ~30fps
        private const val NOTIFICATION_ID = 1002
        private const val CHANNEL_ID = "decibel_channel"
    }

    private var audioMeter: AudioMeter? = null
    private var renderer: DecibelRenderer? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private var isActive = false

    // --- Glyph lifecycle ---

    override fun onGlyphConnected() {
        Log.d(TAG, "Glyph connected — starting decibel meter")
        renderer = DecibelRenderer(matrixSize)

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
            == PackageManager.PERMISSION_GRANTED
        ) {
            promoteToForeground()
            startMeter()
        } else {
            Log.w(TAG, "Microphone permission not granted")
            // Show idle state
            startRenderLoop()
        }
    }

    override fun onGlyphDisconnected() {
        stopMeter()
        try {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } catch (e: Exception) {
            Log.w(TAG, "stopForeground failed", e)
        }
    }

    override fun onChange() {
        // Long press: toggle between gauge and wave view
        val currentState = renderer?.let {
            // Toggle
            true
        } ?: false

        if (currentState) {
            val isWave = !isWaveView
            isWaveView = isWave
            renderer?.setShowWaveView(isWave)
            Log.d(TAG, "Toggled view — wave: $isWave")
        }
    }

    private var isWaveView = false

    override fun onActionDown() {}

    // --- Foreground service for microphone on Android 14+ ---

    private fun promoteToForeground() {
        try {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Decibel Meter",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Active while measuring sound levels"
                setShowBadge(false)
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(channel)

            val notification = Notification.Builder(this, CHANNEL_ID)
                .setContentTitle("Glyph Decibel")
                .setContentText("Measuring sound level...")
                .setSmallIcon(android.R.drawable.ic_btn_speak_now)
                .setOngoing(true)
                .build()

            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
            Log.d(TAG, "Promoted to foreground service with microphone type")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to promote to foreground", e)
            try {
                val notification = Notification.Builder(this, CHANNEL_ID)
                    .setContentTitle("Glyph Decibel")
                    .setContentText("Measuring sound level...")
                    .setSmallIcon(android.R.drawable.ic_btn_speak_now)
                    .build()
                startForeground(NOTIFICATION_ID, notification)
            } catch (e2: Exception) {
                Log.e(TAG, "Foreground fallback also failed", e2)
            }
        }
    }

    // --- AudioMeter.Listener ---

    override fun onDecibelUpdate(db: Float) {
        mainHandler.post {
            renderer?.update(db)
        }
    }

    // --- Meter management ---

    private fun startMeter() {
        try {
            audioMeter = AudioMeter().also {
                it.setListener(this)
                it.start()
            }
            Log.d(TAG, "Audio meter started")
        } catch (e: Exception) {
            Log.e(TAG, "Audio meter failed to start", e)
        }
        startRenderLoop()
    }

    private fun stopMeter() {
        isActive = false
        mainHandler.removeCallbacksAndMessages(null)
        audioMeter?.stop()
        audioMeter = null
        renderer = null
    }

    private fun startRenderLoop() {
        isActive = true
        mainHandler.post(object : Runnable {
            override fun run() {
                if (!isActive) return

                val frame = renderer?.render() ?: IntArray(matrixSize * matrixSize)
                pushFrame(frame)
                mainHandler.postDelayed(this, FRAME_INTERVAL_MS)
            }
        })
    }
}

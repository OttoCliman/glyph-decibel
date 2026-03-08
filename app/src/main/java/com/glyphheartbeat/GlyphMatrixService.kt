package com.glyphheartbeat

import android.app.Service
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Message
import android.os.Messenger
import android.util.Log
import com.nothing.ketchum.GlyphMatrixManager
import com.nothing.ketchum.Glyph
import com.nothing.ketchum.GlyphToy

/**
 * Base Kotlin wrapper for Glyph Toy services.
 * Handles SDK lifecycle, connection, and event routing.
 * Subclass and override the callback methods.
 */
abstract class GlyphMatrixService : Service() {

    companion object {
        private const val TAG = "GlyphMatrixService"
        const val MATRIX_SIZE_PHONE3 = 25
    }

    protected var glyphManager: GlyphMatrixManager? = null
    private var managerCallback: GlyphMatrixManager.Callback? = null

    // Hardcoded for Phone (3). For multi-device support, detect at runtime.
    protected val matrixSize: Int = MATRIX_SIZE_PHONE3

    // --- Event callbacks for subclasses ---

    /** Called when the Glyph Matrix service is connected and ready. */
    abstract fun onGlyphConnected()

    /** Called on short press (action_down). */
    open fun onActionDown() {}

    /** Called on touch release (action_up). */
    open fun onActionUp() {}

    /** Called on long press (change event). */
    open fun onChange() {}

    /** Called when service is disconnected. */
    open fun onGlyphDisconnected() {}

    // --- Event handler via Messenger ---

    private val serviceHandler = object : Handler(Looper.getMainLooper()) {
        override fun handleMessage(msg: Message) {
            when (msg.what) {
                GlyphToy.MSG_GLYPH_TOY -> {
                    val bundle: Bundle = msg.data ?: return
                    val event = bundle.getString(GlyphToy.MSG_GLYPH_TOY_DATA) ?: return
                    Log.d(TAG, "Glyph event: $event")
                    when (event) {
                        GlyphToy.EVENT_CHANGE -> onChange()
                        GlyphToy.EVENT_ACTION_DOWN -> onActionDown()
                        GlyphToy.EVENT_ACTION_UP -> onActionUp()
                    }
                }
            }
        }
    }

    private val serviceMessenger = Messenger(serviceHandler)

    // --- Service lifecycle ---

    override fun onBind(intent: Intent?): IBinder {
        Log.d(TAG, "onBind — initializing Glyph Matrix")
        initGlyphMatrix()
        return serviceMessenger.binder
    }

    override fun onUnbind(intent: Intent?): Boolean {
        Log.d(TAG, "onUnbind — shutting down Glyph Matrix")
        destroyGlyphMatrix()
        return false
    }

    private fun initGlyphMatrix() {
        managerCallback = object : GlyphMatrixManager.Callback {
            override fun onServiceConnected(componentName: ComponentName?) {
                Log.d(TAG, "Glyph service connected: $componentName")
                glyphManager?.register(Glyph.DEVICE_23112)
                onGlyphConnected()
            }

            override fun onServiceDisconnected(componentName: ComponentName?) {
                Log.d(TAG, "Glyph service disconnected: $componentName")
                onGlyphDisconnected()
            }
        }

        glyphManager = GlyphMatrixManager.getInstance(applicationContext)
        glyphManager?.init(managerCallback)
    }

    private fun destroyGlyphMatrix() {
        glyphManager?.unInit()
        glyphManager = null
        managerCallback = null
    }

    /** Convenience: push a raw 25x25 (or 13x13) frame to the matrix. */
    protected fun pushFrame(pixels: IntArray) {
        glyphManager?.setMatrixFrame(pixels)
    }
}

package com.glyphheartbeat

import android.Manifest
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

/**
 * Introduction / setup activity for Glyph Decibel.
 */
class IntroActivity : AppCompatActivity() {

    companion object {
        private const val MIC_PERMISSION_REQUEST = 101
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(48, 64, 48, 48)
            setBackgroundColor(Color.BLACK)
        }

        val title = TextView(this).apply {
            text = "Glyph Decibel"
            textSize = 28f
            setTextColor(Color.WHITE)
            typeface = Typeface.create("sans-serif-light", Typeface.BOLD)
            gravity = Gravity.CENTER
        }
        layout.addView(title, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
            bottomMargin = 32
        })

        val icon = TextView(this).apply {
            text = "\uD83D\uDD0A"  // speaker emoji
            textSize = 48f
            gravity = Gravity.CENTER
        }
        layout.addView(icon, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
            bottomMargin = 32
        })

        val desc = TextView(this).apply {
            text = buildString {
                appendLine("Real-time sound level meter on your Glyph Matrix.")
                appendLine()
                appendLine("How to use:")
                appendLine("1. Grant microphone permission below")
                appendLine("2. Activate the toy in Glyph Toy Manager")
                appendLine("3. Press the Glyph Button to start")
                appendLine("4. Place your phone face-down on a surface")
                appendLine("5. The circular gauge shows the dB level live")
                appendLine()
                appendLine("Long press the Glyph Button to switch between the gauge view and a circular waveform view.")
                appendLine()
                appendLine("dB reference:")
                appendLine("  20 dB — quiet room")
                appendLine("  40 dB — library")
                appendLine("  60 dB — conversation")
                appendLine("  80 dB — busy street")
                appendLine("  100 dB — concert")
                appendLine("  120 dB — pain threshold")
            }
            textSize = 14f
            setTextColor(Color.parseColor("#CCCCCC"))
            setLineSpacing(4f, 1f)
        }
        layout.addView(desc, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
            bottomMargin = 48
        })

        val permBtn = Button(this).apply {
            text = if (hasMicPermission()) "✓ Microphone Permission Granted" else "Grant Microphone Permission"
            isEnabled = !hasMicPermission()
            setBackgroundColor(if (hasMicPermission()) Color.DKGRAY else Color.WHITE)
            setTextColor(if (hasMicPermission()) Color.GRAY else Color.BLACK)
            setPadding(32, 24, 32, 24)
            setOnClickListener {
                requestMicPermission()
            }
        }
        layout.addView(permBtn, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
            bottomMargin = 16
        })

        val toyManagerBtn = Button(this).apply {
            text = "Open Glyph Toy Manager"
            setBackgroundColor(Color.WHITE)
            setTextColor(Color.BLACK)
            setPadding(32, 24, 32, 24)
            setOnClickListener {
                openToyManager()
            }
        }
        layout.addView(toyManagerBtn, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))

        setContentView(layout)
    }

    private fun hasMicPermission(): Boolean {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
    }

    private fun requestMicPermission() {
        ActivityCompat.requestPermissions(
            this,
            arrayOf(Manifest.permission.RECORD_AUDIO),
            MIC_PERMISSION_REQUEST
        )
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == MIC_PERMISSION_REQUEST) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                Toast.makeText(this, "Microphone permission granted!", Toast.LENGTH_SHORT).show()
                recreate()
            } else {
                Toast.makeText(
                    this,
                    "Microphone permission is required for the decibel meter",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun openToyManager() {
        try {
            val intent = Intent().apply {
                component = ComponentName(
                    "com.nothing.thirdparty",
                    "com.nothing.thirdparty.matrix.toys.manager.ToysManagerActivity"
                )
            }
            startActivity(intent)
        } catch (e: Exception) {
            Toast.makeText(
                this,
                "Go to Settings > Glyph Interface > Glyph Toys to activate",
                Toast.LENGTH_LONG
            ).show()
        }
    }
}

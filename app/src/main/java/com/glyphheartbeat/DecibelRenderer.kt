package com.glyphheartbeat

import kotlin.math.*

/**
 * Renders a VU-meter style decibel display on the 25x25 Glyph Matrix.
 *
 * Design: Analog VU meter aesthetic
 * - Semicircular arc scale at the top (like classic analog meters)
 * - Needle/lancetta that sweeps from left to right with the level
 * - Tick marks along the arc for dB reference
 * - Large dB number below the arc
 * - Peak hold marker (bright dot on the arc)
 * - "dB" label at the bottom
 *
 * The circular display area is used to create a half-moon VU meter
 * that feels vintage and analog.
 */
class DecibelRenderer(private val size: Int = 25) {

    companion object {
        private const val LED_OFF = 0
        private const val LED_MAX = 4095
        private const val LED_BRIGHT = 3000
        private const val LED_MID = 1800
        private const val LED_DIM = 700
        private const val LED_FAINT = 250

        private const val DB_MIN = 25f
        private const val DB_MAX = 100f

        // Pivot point of the needle (bottom center of the semicircle)
        private const val PIVOT_X = 12f
        private const val PIVOT_Y = 20f

        // Arc radius for the scale
        private const val ARC_RADIUS = 16f

        // Needle sweeps from -70° to +70° (0° = straight up)
        private const val NEEDLE_MIN_ANGLE = -70.0
        private const val NEEDLE_MAX_ANGLE = 70.0
    }

    private var currentDb = DB_MIN
    private var displayDb = DB_MIN
    private var peakDb = DB_MIN
    private var peakDecayCounter = 0
    private var showWaveView = false

    // Wave view buffer
    private val waveBuffer = FloatArray(25) { 0f }

    fun setShowWaveView(show: Boolean) {
        showWaveView = show
    }

    fun update(db: Float) {
        currentDb = db.coerceIn(DB_MIN, DB_MAX)

        // Smooth: fast attack, slow release (like real VU meter ballistics)
        displayDb = if (currentDb > displayDb) {
            displayDb + (currentDb - displayDb) * 0.35f
        } else {
            displayDb + (currentDb - displayDb) * 0.06f
        }

        // Peak hold
        if (currentDb > peakDb) {
            peakDb = currentDb
            peakDecayCounter = 45  // ~1.5 sec hold
        } else if (peakDecayCounter > 0) {
            peakDecayCounter--
        } else {
            peakDb = peakDb * 0.98f + currentDb * 0.02f
        }

        // Wave buffer
        System.arraycopy(waveBuffer, 1, waveBuffer, 0, waveBuffer.size - 1)
        waveBuffer[waveBuffer.size - 1] = normalize(currentDb)
    }

    fun render(): IntArray {
        val frame = IntArray(size * size) { LED_OFF }

        if (showWaveView) {
            renderWaveView(frame)
        } else {
            renderVuMeter(frame)
        }

        return frame
    }

    // === VU METER VIEW (minimal) ===

    private fun renderVuMeter(frame: IntArray) {
        val level = normalize(displayDb)
        val peakLevel = normalize(peakDb)

        // 1. Sparse marker dots along the arc (just 7 dots)
        renderMarkers(frame)

        // 2. Thin needle (1px wide)
        renderNeedle(frame, level)

        // 3. Peak: single dot on the arc
        renderPeakDot(frame, peakLevel)

        // 4. Single-pixel pivot
        setPixel(frame, PIVOT_Y.roundToInt(), PIVOT_X.roundToInt(), LED_MID)

        // 5. dB number at bottom
        renderDbNumber(frame, displayDb.roundToInt())
    }

    private fun renderMarkers(frame: IntArray) {
        // Just 7 evenly-spaced dots along the arc — no continuous line
        val markerAngles = listOf(-70, -47, -23, 0, 23, 47, 70)
        for (angleDeg in markerAngles) {
            val angleRad = Math.toRadians(angleDeg.toDouble())
            val px = PIVOT_X + ARC_RADIUS * sin(angleRad).toFloat()
            val py = PIVOT_Y - ARC_RADIUS * cos(angleRad).toFloat()
            val col = px.roundToInt()
            val row = py.roundToInt()

            // Brighter toward the right (loud zone)
            val norm = (angleDeg + 70f) / 140f
            val bri = when {
                norm > 0.75f -> LED_BRIGHT
                norm > 0.5f -> LED_MID
                else -> LED_DIM
            }
            setPixel(frame, row, col, bri)
        }
    }

    private fun renderNeedle(frame: IntArray, level: Float) {
        val angleDeg = NEEDLE_MIN_ANGLE + level * (NEEDLE_MAX_ANGLE - NEEDLE_MIN_ANGLE)
        val angleRad = Math.toRadians(angleDeg)

        // Thin 1px needle from pivot to just before the arc
        val needleLength = ARC_RADIUS - 2f
        val steps = (needleLength * 2.5f).toInt()

        for (i in 0..steps) {
            val t = i.toFloat() / steps
            val r = t * needleLength
            val px = PIVOT_X + r * sin(angleRad).toFloat()
            val py = PIVOT_Y - r * cos(angleRad).toFloat()
            val col = px.roundToInt()
            val row = py.roundToInt()
            // Brighter at the tip
            val bri = if (t > 0.6f) LED_MAX else LED_BRIGHT
            setPixel(frame, row, col, bri)
        }
    }

    private fun renderPeakDot(frame: IntArray, peakLevel: Float) {
        // Single bright pixel on the arc at peak position
        val angleDeg = NEEDLE_MIN_ANGLE + peakLevel * (NEEDLE_MAX_ANGLE - NEEDLE_MIN_ANGLE)
        val angleRad = Math.toRadians(angleDeg)
        val px = PIVOT_X + (ARC_RADIUS + 1f) * sin(angleRad).toFloat()
        val py = PIVOT_Y - (ARC_RADIUS + 1f) * cos(angleRad).toFloat()
        setPixel(frame, py.roundToInt(), px.roundToInt(), LED_MAX)
    }

    private fun renderDbNumber(frame: IntArray, db: Int) {
        val dbStr = db.coerceIn(0, 999).toString()
        val digitWidth = 4
        val totalWidth = dbStr.length * digitWidth - 1
        val startCol = ((size - totalWidth) / 2f).roundToInt()
        val startRow = 21

        if (startRow + 4 < size) {
            var col = startCol
            for (ch in dbStr) {
                renderSmallDigit(frame, startRow, col, ch - '0', LED_BRIGHT)
                col += digitWidth
            }
        }
    }

    private fun setPixel(frame: IntArray, row: Int, col: Int, brightness: Int) {
        if (row in 0 until size && col in 0 until size) {
            frame[row * size + col] = maxOf(frame[row * size + col], brightness)
        }
    }

    // === WAVE VIEW (alternate) ===

    private fun renderWaveView(frame: IntArray) {
        val cx = 12f
        val cy = 12f
        val radius = 12f

        // No border — just the waveform bars inside the circle

        // Draw waveform as bars from center
        val centerRow = 12
        for (col in 0 until size) {
            val dx = col - cx
            if (abs(dx) > radius - 1) continue

            val level = waveBuffer[col]
            val maxHeight = sqrt(radius * radius - dx * dx).toInt()
            val barHeight = (level * maxHeight * 0.8f).toInt()

            for (i in 0..barHeight) {
                val rowUp = centerRow - i
                val rowDown = centerRow + i
                val brightness = if (i < barHeight / 2) LED_BRIGHT else LED_MID

                if (rowUp in 0 until size) {
                    val dy = rowUp - cy
                    if (sqrt(dx * dx + dy * dy) < radius) {
                        frame[rowUp * size + col] = brightness
                    }
                }
                if (rowDown in 0 until size && i > 0) {
                    val dy = rowDown - cy
                    if (sqrt(dx * dx + dy * dy) < radius) {
                        frame[rowDown * size + col] = brightness
                    }
                }
            }
        }

        // dB number in NEGATIVE (carve out dark digits on a bright background block)
        val dbStr = displayDb.roundToInt().toString()
        val digitWidth = 4
        val totalWidth = dbStr.length * digitWidth - 1
        val numberStartCol = ((size - totalWidth) / 2f).roundToInt()
        val numberStartRow = 10

        // First: draw a solid bright rectangle behind the number area
        val padH = 1  // horizontal padding
        val padV = 1  // vertical padding
        for (r in (numberStartRow - padV)..(numberStartRow + 4 + padV)) {
            for (c in (numberStartCol - padH)..(numberStartCol + totalWidth + padH)) {
                if (r in 0 until size && c in 0 until size) {
                    frame[r * size + c] = LED_BRIGHT
                }
            }
        }

        // Then: carve out the digits as dark (negative)
        var col = numberStartCol
        for (ch in dbStr) {
            renderSmallDigit(frame, numberStartRow, col, ch - '0', LED_OFF)
            col += digitWidth
        }
    }

    // === Helpers ===

    private fun normalize(db: Float): Float {
        return ((db - DB_MIN) / (DB_MAX - DB_MIN)).coerceIn(0f, 1f)
    }

    private val digitFont = arrayOf(
        arrayOf("...", ". .", ". .", ". .", "..."),  // 0
        arrayOf(" . ", ".. ", " . ", " . ", "..."),  // 1
        arrayOf("...", "  .", "...", ".  ", "..."),  // 2
        arrayOf("...", "  .", "...", "  .", "..."),  // 3
        arrayOf(". .", ". .", "...", "  .", "  ."),  // 4
        arrayOf("...", ".  ", "...", "  .", "..."),  // 5
        arrayOf("...", ".  ", "...", ". .", "..."),  // 6
        arrayOf("...", "  .", "  .", " . ", " . "),  // 7
        arrayOf("...", ". .", "...", ". .", "..."),  // 8
        arrayOf("...", ". .", "...", "  .", "...")   // 9
    )

    private fun renderSmallDigit(frame: IntArray, startRow: Int, startCol: Int, digit: Int, brightness: Int) {
        if (digit !in 0..9) return
        val pattern = digitFont[digit]
        for (r in pattern.indices) {
            for (c in pattern[r].indices) {
                if (pattern[r][c] == '.') {
                    val row = startRow + r
                    val col = startCol + c
                    if (row in 0 until size && col in 0 until size) {
                        frame[row * size + col] = brightness
                    }
                }
            }
        }
    }
}

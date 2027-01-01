package com.nitinindore99.chargepulse.service

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

data class IconTextSpec(
    val topLine: String,
    val bottomLine: String? = null
)

object StatusBarWattIconRenderer {

    const val COLOR_FAST_GREEN: Int = 0xFF15803D.toInt()
    const val COLOR_MID_BLACK: Int = Color.BLACK
    const val COLOR_SLOW_RED: Int = 0xFFDC2626.toInt()

    fun iconColorForWatts(watts: Double): Int {
        val absW = abs(watts)
        return when {
            absW > 20.0 -> COLOR_FAST_GREEN
            absW < 10.0 -> COLOR_SLOW_RED
            else -> COLOR_MID_BLACK
        }
    }

    fun formatIconText(watts: Double, isCharging: Boolean): IconTextSpec {
        val absW = abs(watts)
        val sign = if (!isCharging && watts < -0.5) "-" else ""
        return when {
            absW >= 10.0 -> IconTextSpec(
                topLine = "${sign}${absW.roundToInt()}",
                bottomLine = null
            )
            absW >= 1.0 -> {
                val tenths = (absW * 10.0).roundToInt() / 10.0
                val formatted = if (tenths >= 10.0) {
                    "${tenths.roundToInt()}"
                } else {
                    String.format(Locale.US, "%.1f", tenths)
                }
                IconTextSpec(
                    topLine = "${sign}${formatted}",
                    bottomLine = null
                )
            }
            else -> IconTextSpec(
                topLine = "0",
                bottomLine = null
            )
        }
    }

    fun renderBitmap(watts: Double, isCharging: Boolean, sizePx: Int = 96): Bitmap {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.TRANSPARENT)

        val spec = formatIconText(watts, isCharging)
        val maxWidth = sizePx * 0.96f

        // Match Android system status bar clock weight and normal sans-serif proportions
        val baseScale = when (spec.topLine.length) {
            1 -> 0.86f
            2 -> 0.78f
            else -> 0.66f
        }

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = iconColorForWatts(watts)
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, 500, false)
            textSize = sizePx * baseScale
        }
        val measuredWidth = textPaint.measureText(spec.topLine)
        if (measuredWidth > maxWidth && measuredWidth > 0f) {
            textPaint.textScaleX = (maxWidth / measuredWidth).coerceIn(0.68f, 1.0f)
        }

        val cx = sizePx / 2f
        val bounds = Rect()
        textPaint.getTextBounds(spec.topLine, 0, spec.topLine.length, bounds)
        val cy = if (!bounds.isEmpty) {
            sizePx / 2f - bounds.exactCenterY()
        } else {
            val fm = textPaint.fontMetrics
            sizePx / 2f - (fm.ascent + fm.descent) / 2f
        }
        canvas.drawText(spec.topLine, cx, cy, textPaint)

        return bitmap
    }
}

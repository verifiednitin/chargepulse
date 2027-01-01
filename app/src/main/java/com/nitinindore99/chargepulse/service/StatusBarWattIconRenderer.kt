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
        val maxWidth = sizePx * 0.94f

        val baseScale = when (spec.topLine.length) {
            1 -> 1.04f
            2 -> 0.96f
            else -> 0.84f
        }

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
            textSize = sizePx * baseScale
        }
        val measuredWidth = textPaint.measureText(spec.topLine)
        if (measuredWidth > maxWidth && measuredWidth > 0f) {
            textPaint.textScaleX = (maxWidth / measuredWidth).coerceIn(0.62f, 1.0f)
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

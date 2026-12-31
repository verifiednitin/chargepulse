package com.nitinindore99.chargepulse.service

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import kotlin.math.abs
import kotlin.math.roundToInt

data class IconTextSpec(
    val topLine: String,
    val bottomLine: String?
)

object StatusBarWattIconRenderer {

    fun formatIconText(watts: Double, isCharging: Boolean): IconTextSpec {
        val absW = abs(watts)
        val sign = if (!isCharging && watts < -0.5) "-" else ""
        return when {
            absW >= 100.0 -> IconTextSpec(
                topLine = "${sign}${absW.roundToInt()}",
                bottomLine = "W"
            )
            absW >= 10.0 -> IconTextSpec(
                topLine = "${sign}${absW.roundToInt()}",
                bottomLine = "W"
            )
            absW >= 1.0 -> {
                val tenths = (absW * 10.0).roundToInt() / 10.0
                val formatted = if (tenths >= 10.0) {
                    "${tenths.roundToInt()}"
                } else {
                    String.format(java.util.Locale.US, "%.1f", tenths)
                }
                IconTextSpec(
                    topLine = "${sign}${formatted}",
                    bottomLine = "W"
                )
            }
            else -> IconTextSpec(
                topLine = "0",
                bottomLine = "W"
            )
        }
    }

    fun renderBitmap(watts: Double, isCharging: Boolean, sizePx: Int = 96): Bitmap {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.TRANSPARENT)

        val spec = formatIconText(watts, isCharging)
        val maxWidth = sizePx * 0.92f

        val topPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
            textSize = sizePx * 0.64f
        }
        val measuredTop = topPaint.measureText(spec.topLine)
        if (measuredTop > maxWidth && measuredTop > 0f) {
            topPaint.textScaleX = (maxWidth / measuredTop).coerceIn(0.60f, 1.0f)
        }

        val bottomPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = sizePx * 0.30f
        }

        val cx = sizePx / 2f
        if (spec.bottomLine != null) {
            val topY = sizePx * 0.58f
            val bottomY = sizePx * 0.95f
            canvas.drawText(spec.topLine, cx, topY, topPaint)
            canvas.drawText(spec.bottomLine, cx, bottomY, bottomPaint)
        } else {
            val topFm = topPaint.fontMetrics
            val cy = sizePx / 2f - (topFm.ascent + topFm.descent) / 2f
            canvas.drawText(spec.topLine, cx, cy, topPaint)
        }

        return bitmap
    }
}

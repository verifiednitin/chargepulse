package com.nitinindore99.chargepulse.ui.sessions

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.nitinindore99.chargepulse.data.db.ChargeSampleEntity
import com.nitinindore99.chargepulse.domain.BatteryMath
import com.nitinindore99.chargepulse.ui.theme.InstrumentTypography
import com.nitinindore99.chargepulse.ui.theme.LocalInstrumentPalette
import com.nitinindore99.chargepulse.ui.theme.draftingPaperGrid
import kotlin.math.max

@Composable
fun SessionChartCanvas(
    samples: List<ChargeSampleEntity>,
    modifier: Modifier = Modifier
) {
    val palette = LocalInstrumentPalette.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(palette.background)
            .border(1.dp, palette.gridLine)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (samples.size < 2) {
            Text(
                text = "Awaiting >= 2 samples to plot Watt and % traces.",
                style = InstrumentTypography.bodyText,
                color = palette.inkSecondary
            )
            return
        }

        val sorted = samples.sortedBy { it.timestampMs }
        val minT = sorted.first().timestampMs
        val maxT = max(minT + 1L, sorted.last().timestampMs)
        val maxW = max(10.0, sorted.maxOf { it.watts } * 1.1)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "SOLID: WATT (0–${BatteryMath.formatWatts(maxW)}W)",
                style = InstrumentTypography.labelCaps,
                color = palette.accent
            )
            Text(
                text = "DASHED: LEVEL (0–100%)",
                style = InstrumentTypography.labelCaps,
                color = palette.inkPrimary
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .border(1.dp, palette.gridLine)
                .background(palette.background)
                .draftingPaperGrid(palette.paperGridMinor)
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .padding(6.dp)
            ) {
                val w = size.width
                val h = size.height

                // Horizontal grid lines (25%, 50%, 75%)
                listOf(0.25f, 0.5f, 0.75f).forEach { frac ->
                    val y = h * frac
                    drawLine(
                        color = palette.gridLine,
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                // Vertical grid lines (25%, 50%, 75%)
                listOf(0.25f, 0.5f, 0.75f).forEach { frac ->
                    val x = w * frac
                    drawLine(
                        color = palette.gridLine,
                        start = Offset(x, 0f),
                        end = Offset(x, h),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                val wattPath = Path()
                val pctPath = Path()

                sorted.forEachIndexed { idx, sample ->
                    val x = (((sample.timestampMs - minT).toDouble() / (maxT - minT)) * w).toFloat()
                    val yW = (h - (sample.watts.coerceIn(0.0, maxW) / maxW) * h).toFloat()
                    val yPct = (h - (sample.levelPct.coerceIn(0, 100) / 100.0) * h).toFloat()

                    if (idx == 0) {
                        wattPath.moveTo(x, yW)
                        pctPath.moveTo(x, yPct)
                    } else {
                        wattPath.lineTo(x, yW)
                        pctPath.lineTo(x, yPct)
                    }
                }

                drawPath(
                    path = pctPath,
                    color = palette.inkPrimary,
                    style = Stroke(
                        width = 1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                    )
                )

                drawPath(
                    path = wattPath,
                    color = palette.accent,
                    style = Stroke(width = 2.2.dp.toPx())
                )
            }
        }
    }
}

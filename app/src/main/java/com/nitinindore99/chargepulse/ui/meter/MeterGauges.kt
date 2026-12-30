package com.nitinindore99.chargepulse.ui.meter

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nitinindore99.chargepulse.domain.BatteryMath
import com.nitinindore99.chargepulse.ui.theme.InstrumentTypography
import com.nitinindore99.chargepulse.ui.theme.LocalInstrumentPalette
import com.nitinindore99.chargepulse.ui.theme.LocalReducedMotion
import com.nitinindore99.chargepulse.ui.theme.draftingPaperGrid
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

object MeterScaleMath {
    fun chooseDialScaleWatts(absWatts: Double): Double {
        return when {
            absWatts <= 15.0 -> 15.0
            absWatts <= 30.0 -> 30.0
            absWatts <= 60.0 -> 60.0
            absWatts <= 120.0 -> 120.0
            else -> 180.0
        }
    }
}

@Composable
fun AnalogWattMeterDial(
    watts: Double,
    currentMa: Double,
    voltageVolts: Double,
    isCharging: Boolean,
    dualCellApplied: Boolean,
    sensorNote: String,
    activeProfileName: String?,
    modifier: Modifier = Modifier
) {
    val palette = LocalInstrumentPalette.current
    val reducedMotion = LocalReducedMotion.current
    val textMeasurer = rememberTextMeasurer()

    val absWatts = abs(watts)
    val maxScaleW = MeterScaleMath.chooseDialScaleWatts(absWatts)
    val targetFraction = (absWatts / maxScaleW).toFloat().coerceIn(0f, 1f)

    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = if (reducedMotion) {
            snap()
        } else {
            spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        },
        label = "analogNeedleSweep"
    )

    val pulseAlpha = if (isCharging && !reducedMotion) {
        val infinite = rememberInfiniteTransition(label = "liveSamplePulse")
        val alpha by infinite.animateFloat(
            initialValue = 1f,
            targetValue = 0.25f,
            animationSpec = infiniteRepeatable(
                animation = tween(900, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "pulseAlpha"
        )
        alpha
    } else {
        1f
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(palette.background)
            .draftingPaperGrid(palette.paperGridMinor)
            .padding(horizontal = 14.dp, vertical = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(
                        if (isCharging) palette.accent.copy(alpha = pulseAlpha)
                        else palette.inkSecondary
                    )
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = if (isCharging) "CHARGING POWER · 1 HZ ESTIMATE" else "NET BATTERY POWER · 1 HZ ESTIMATE",
                style = InstrumentTypography.labelCaps,
                color = palette.inkSecondary,
                modifier = Modifier.weight(1f)
            )
            if (dualCellApplied) {
                Box(
                    modifier = Modifier
                        .border(1.dp, palette.accent)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "DUAL-CELL x2",
                        style = InstrumentTypography.labelCaps,
                        color = palette.accent
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(224.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(224.dp)
            ) {
                val center = Offset(size.width / 2f, size.height * 0.60f)
                val radius = (minOf(size.width * 0.43f, size.height * 0.52f))
                val startDeg = 150f
                val sweepDeg = 240f

                // Outer drafted bezel ring
                drawArc(
                    color = palette.gridLine,
                    startAngle = startDeg,
                    sweepAngle = sweepDeg,
                    useCenter = false,
                    topLeft = Offset(center.x - radius - 8.dp.toPx(), center.y - radius - 8.dp.toPx()),
                    size = Size((radius + 8.dp.toPx()) * 2, (radius + 8.dp.toPx()) * 2),
                    style = Stroke(width = 1.dp.toPx())
                )

                // Base ink track arc
                drawArc(
                    color = palette.inkPrimary.copy(alpha = 0.22f),
                    startAngle = startDeg,
                    sweepAngle = sweepDeg,
                    useCenter = false,
                    topLeft = Offset(center.x - radius, center.y - radius),
                    size = Size(radius * 2, radius * 2),
                    style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Butt)
                )

                // Active ink sweep arc
                drawArc(
                    color = if (isCharging) palette.accent else palette.inkPrimary,
                    startAngle = startDeg,
                    sweepAngle = sweepDeg * animatedFraction,
                    useCenter = false,
                    topLeft = Offset(center.x - radius, center.y - radius),
                    size = Size(radius * 2, radius * 2),
                    style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Butt)
                )

                // Precision tick marks (30 intervals, major every 5)
                val totalSteps = 30
                for (i in 0..totalSteps) {
                    val frac = i / totalSteps.toFloat()
                    val angleRad = Math.toRadians((startDeg + sweepDeg * frac).toDouble())
                    val isMajor = i % 5 == 0
                    val innerR = radius - (if (isMajor) 14.dp.toPx() else 8.dp.toPx())
                    val outerR = radius - 2.dp.toPx()

                    val p1 = Offset(
                        center.x + (innerR * cos(angleRad)).toFloat(),
                        center.y + (innerR * sin(angleRad)).toFloat()
                    )
                    val p2 = Offset(
                        center.x + (outerR * cos(angleRad)).toFloat(),
                        center.y + (outerR * sin(angleRad)).toFloat()
                    )

                    drawLine(
                        color = if (isMajor) palette.inkPrimary else palette.inkSecondary,
                        start = p1,
                        end = p2,
                        strokeWidth = if (isMajor) 1.8.dp.toPx() else 1.dp.toPx()
                    )

                    if (isMajor) {
                        val tickWatt = (maxScaleW * frac).toInt().toString()
                        val measured = textMeasurer.measure(
                            text = tickWatt,
                            style = InstrumentTypography.labelCaps.copy(
                                fontSize = 10.sp,
                                color = palette.inkSecondary
                            )
                        )
                        val labelR = radius - 26.dp.toPx()
                        val lx = center.x + (labelR * cos(angleRad)).toFloat() - measured.size.width / 2f
                        val ly = center.y + (labelR * sin(angleRad)).toFloat() - measured.size.height / 2f
                        drawText(
                            textLayoutResult = measured,
                            topLeft = Offset(lx, ly)
                        )
                    }
                }

                // Needle pointer
                val needleDeg = startDeg + sweepDeg * animatedFraction
                val needleRad = Math.toRadians(needleDeg.toDouble())
                val tipR = radius - 10.dp.toPx()
                val tailR = 16.dp.toPx()

                val tip = Offset(
                    center.x + (tipR * cos(needleRad)).toFloat(),
                    center.y + (tipR * sin(needleRad)).toFloat()
                )
                val tail = Offset(
                    center.x - (tailR * cos(needleRad)).toFloat(),
                    center.y - (tailR * sin(needleRad)).toFloat()
                )

                drawLine(
                    color = if (isCharging) palette.accent else palette.inkPrimary,
                    start = tail,
                    end = tip,
                    strokeWidth = 3.dp.toPx(),
                    cap = StrokeCap.Round
                )

                // Pivot cap
                drawCircle(
                    color = palette.inkPrimary,
                    radius = 7.dp.toPx(),
                    center = center
                )
                drawCircle(
                    color = palette.background,
                    radius = 2.5.dp.toPx(),
                    center = center
                )
            }

            // Digital precision readout nested neatly beneath the pivot
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = BatteryMath.formatWatts(watts),
                        style = InstrumentTypography.heroReadout,
                        color = if (isCharging) palette.accent else palette.inkPrimary
                    )
                    Text(
                        text = " W",
                        style = InstrumentTypography.metricValue,
                        color = palette.inkSecondary,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                }
                Text(
                    text = "Est. ${BatteryMath.formatMilliamps(currentMa)}  |  ${BatteryMath.formatVolts(voltageVolts)}",
                    style = InstrumentTypography.metricSubValue,
                    color = palette.inkPrimary
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = sensorNote,
            style = InstrumentTypography.bodyText,
            color = palette.inkSecondary
        )
        if (activeProfileName != null) {
            Text(
                text = "Active profile: $activeProfileName",
                style = InstrumentTypography.bodyText.copy(fontWeight = FontWeight.SemiBold),
                color = palette.accent,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
}

@Composable
fun LiveOscilloscopeTrace(
    samples: List<Double>,
    isCharging: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = LocalInstrumentPalette.current
    val maxVal = max(10.0, (samples.maxOfOrNull { abs(it) } ?: 10.0) * 1.15)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(palette.surfaceSubtle)
            .draftingPaperGrid(palette.paperGridMinor)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "LIVE OSCILLOSCOPE TRACE (LAST 60s)",
                style = InstrumentTypography.labelCaps,
                color = palette.inkSecondary
            )
            val peak = samples.maxOfOrNull { abs(it) } ?: 0.0
            Text(
                text = "PEAK ${BatteryMath.formatWatts(peak)} W",
                style = InstrumentTypography.labelCaps,
                color = palette.accent
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .border(1.dp, palette.gridLine)
                .background(palette.background)
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .padding(horizontal = 6.dp, vertical = 6.dp)
            ) {
                val w = size.width
                val h = size.height

                // Mid horizontal guide
                drawLine(
                    color = palette.paperGridMinor,
                    start = Offset(0f, h / 2f),
                    end = Offset(w, h / 2f),
                    strokeWidth = 1.dp.toPx()
                )

                if (samples.size < 2) return@Canvas

                val path = Path()
                var lastPt = Offset.Zero
                val denominator = max(1, samples.size - 1)
                samples.forEachIndexed { idx, v ->
                    val x = (idx / denominator.toFloat()) * w
                    val norm = (abs(v) / maxVal).toFloat().coerceIn(0f, 1f)
                    val y = h - norm * h
                    val pt = Offset(x, y)
                    if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    lastPt = pt
                }

                drawPath(
                    path = path,
                    color = if (isCharging) palette.accent else palette.inkPrimary,
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                )
                drawCircle(
                    color = if (isCharging) palette.accent else palette.inkPrimary,
                    radius = 3.5.dp.toPx(),
                    center = lastPt
                )
            }
        }
    }
}

@Composable
fun RuledLinearInkGauge(
    fraction: Float,
    markerFraction: Float?,
    fillColor: Color,
    modifier: Modifier = Modifier
) {
    val palette = LocalInstrumentPalette.current
    val reducedMotion = LocalReducedMotion.current
    val animated by animateFloatAsState(
        targetValue = fraction.coerceIn(0f, 1f),
        animationSpec = if (reducedMotion) snap() else tween(durationMillis = 320),
        label = "linearInkGauge"
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(12.dp)
            .border(1.dp, palette.gridLine)
            .background(palette.background)
    ) {
        val fillW = size.width * animated
        if (fillW > 0f) {
            drawRect(
                color = fillColor,
                topLeft = Offset.Zero,
                size = Size(fillW, size.height)
            )
        }
        // Quarter ticks
        listOf(0.25f, 0.5f, 0.75f).forEach { q ->
            val x = size.width * q
            drawLine(
                color = palette.gridLine,
                start = Offset(x, 0f),
                end = Offset(x, size.height),
                strokeWidth = 0.8.dp.toPx()
            )
        }
        // Alarm threshold tick
        if (markerFraction != null) {
            val mx = size.width * markerFraction.coerceIn(0f, 1f)
            drawLine(
                color = palette.inkPrimary,
                start = Offset(mx, 0f),
                end = Offset(mx, size.height),
                strokeWidth = 2.dp.toPx()
            )
        }
    }
}

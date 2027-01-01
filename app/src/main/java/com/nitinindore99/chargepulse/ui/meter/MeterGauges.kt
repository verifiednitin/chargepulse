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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nitinindore99.chargepulse.data.DeviceHardwareSnapshot
import com.nitinindore99.chargepulse.domain.BatteryHealthStatus
import com.nitinindore99.chargepulse.domain.BatteryMath
import com.nitinindore99.chargepulse.domain.ChargerType
import com.nitinindore99.chargepulse.domain.DetectedUnit
import com.nitinindore99.chargepulse.domain.HardwareInsights
import com.nitinindore99.chargepulse.domain.NormalizedBatteryMetrics
import com.nitinindore99.chargepulse.ui.components.MinimalCard
import com.nitinindore99.chargepulse.ui.theme.AppShapes
import com.nitinindore99.chargepulse.ui.theme.InstrumentTypography
import com.nitinindore99.chargepulse.ui.theme.LocalInstrumentPalette
import com.nitinindore99.chargepulse.ui.theme.LocalReducedMotion
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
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

    MinimalCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .clip(AppShapes.pill)
                    .background(
                        if (isCharging) palette.accent.copy(alpha = pulseAlpha)
                        else palette.inkSecondary
                    )
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (isCharging) "CHARGING POWER · ESTIMATE" else "NET BATTERY POWER · ESTIMATE",
                style = InstrumentTypography.labelCaps,
                color = palette.inkSecondary,
                modifier = Modifier.weight(1f)
            )
            if (dualCellApplied) {
                Box(
                    modifier = Modifier
                        .clip(AppShapes.pill)
                        .background(palette.accentSoft)
                        .padding(horizontal = 8.dp, vertical = 3.dp)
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
                .height(222.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(222.dp)
            ) {
                val center = Offset(size.width / 2f, size.height * 0.59f)
                val radius = minOf(size.width * 0.43f, size.height * 0.52f)
                val startDeg = 150f
                val sweepDeg = 240f

                drawArc(
                    color = palette.gridLine,
                    startAngle = startDeg,
                    sweepAngle = sweepDeg,
                    useCenter = false,
                    topLeft = Offset(center.x - radius, center.y - radius),
                    size = Size(radius * 2, radius * 2),
                    style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
                )

                drawArc(
                    color = if (isCharging) palette.accent else palette.inkPrimary,
                    startAngle = startDeg,
                    sweepAngle = sweepDeg * animatedFraction,
                    useCenter = false,
                    topLeft = Offset(center.x - radius, center.y - radius),
                    size = Size(radius * 2, radius * 2),
                    style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
                )

                val totalSteps = 30
                for (i in 0..totalSteps) {
                    val frac = i / totalSteps.toFloat()
                    val angleRad = Math.toRadians((startDeg + sweepDeg * frac).toDouble())
                    val isMajor = i % 5 == 0
                    val innerR = radius - (if (isMajor) 15.dp.toPx() else 10.dp.toPx())
                    val outerR = radius - 4.dp.toPx()

                    val p1 = Offset(
                        center.x + (innerR * cos(angleRad)).toFloat(),
                        center.y + (innerR * sin(angleRad)).toFloat()
                    )
                    val p2 = Offset(
                        center.x + (outerR * cos(angleRad)).toFloat(),
                        center.y + (outerR * sin(angleRad)).toFloat()
                    )

                    drawLine(
                        color = if (isMajor) palette.inkPrimary else palette.inkSecondary.copy(alpha = 0.6f),
                        start = p1,
                        end = p2,
                        strokeWidth = if (isMajor) 1.8.dp.toPx() else 1.dp.toPx(),
                        cap = StrokeCap.Round
                    )

                    if (isMajor) {
                        val tickWatt = (maxScaleW * frac).roundToInt().toString()
                        val measured = textMeasurer.measure(
                            text = tickWatt,
                            style = InstrumentTypography.labelCaps.copy(
                                fontSize = 10.5.sp,
                                color = palette.inkSecondary
                            )
                        )
                        val labelR = radius - 28.dp.toPx()
                        val lx = center.x + (labelR * cos(angleRad)).toFloat() - measured.size.width / 2f
                        val ly = center.y + (labelR * sin(angleRad)).toFloat() - measured.size.height / 2f
                        drawText(
                            textLayoutResult = measured,
                            topLeft = Offset(lx, ly)
                        )
                    }
                }

                val needleDeg = startDeg + sweepDeg * animatedFraction
                val needleRad = Math.toRadians(needleDeg.toDouble())
                val tipR = radius - 12.dp.toPx()
                val tailR = 14.dp.toPx()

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
                    strokeWidth = 3.2.dp.toPx(),
                    cap = StrokeCap.Round
                )

                drawCircle(
                    color = palette.inkPrimary,
                    radius = 7.dp.toPx(),
                    center = center
                )
                drawCircle(
                    color = palette.surface,
                    radius = 2.5.dp.toPx(),
                    center = center
                )
            }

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
                        modifier = Modifier.padding(bottom = 7.dp)
                    )
                }
                Text(
                    text = "Est. ${BatteryMath.formatMilliamps(currentMa)}  ·  ${BatteryMath.formatVolts(voltageVolts)}",
                    style = InstrumentTypography.metricSubValue,
                    color = palette.inkPrimary
                )
            }
        }

        if (activeProfileName != null) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Active profile: $activeProfileName",
                style = InstrumentTypography.bodyText.copy(fontWeight = FontWeight.SemiBold),
                color = palette.accent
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

    MinimalCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "LIVE POWER TRACE (60s)",
                style = InstrumentTypography.labelCaps,
                color = palette.inkSecondary
            )
            val peak = samples.maxOfOrNull { abs(it) } ?: 0.0
            Box(
                modifier = Modifier
                    .clip(AppShapes.pill)
                    .background(palette.accentSoft)
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = "PEAK ${BatteryMath.formatWatts(peak)} W",
                    style = InstrumentTypography.labelCaps,
                    color = palette.accent
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp)
                .clip(AppShapes.tile)
                .background(palette.surfaceSubtle)
                .border(1.dp, palette.gridLine, AppShapes.tile)
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(68.dp)
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                val w = size.width
                val h = size.height

                drawLine(
                    color = palette.gridLine,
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
                    style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)
                )
                drawCircle(
                    color = if (isCharging) palette.accent else palette.inkPrimary,
                    radius = 4.dp.toPx(),
                    center = lastPt
                )
            }
        }
    }
}

@Composable
fun BatteryAndThermalDeck(
    levelPct: Int,
    targetLimitPct: Int,
    remainingChargeMah: Double?,
    isFull: Boolean,
    isCharging: Boolean,
    temperatureCelsius: Double,
    highTempThresholdC: Double,
    modifier: Modifier = Modifier
) {
    val palette = LocalInstrumentPalette.current
    val reducedMotion = LocalReducedMotion.current

    val animatedLevel by animateFloatAsState(
        targetValue = (levelPct / 100f).coerceIn(0f, 1f),
        animationSpec = if (reducedMotion) snap() else spring(dampingRatio = Spring.DampingRatioNoBouncy),
        label = "batteryRingSweep"
    )
    val tempFractionTarget = ((temperatureCelsius - 15.0) / 40.0).toFloat().coerceIn(0f, 1f)
    val animatedTemp by animateFloatAsState(
        targetValue = tempFractionTarget,
        animationSpec = if (reducedMotion) snap() else spring(dampingRatio = Spring.DampingRatioNoBouncy),
        label = "thermalArcSweep"
    )

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        MinimalCard(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "LEVEL",
                    style = InstrumentTypography.labelCaps,
                    color = palette.inkSecondary
                )
                Text(
                    text = "LIM $targetLimitPct%",
                    style = InstrumentTypography.labelCaps,
                    color = palette.accent
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(102.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(98.dp)) {
                    val startDeg = 135f
                    val sweepDeg = 270f
                    val strokeW = 8.dp.toPx()
                    val pad = strokeW / 2f + 3.dp.toPx()
                    val arcSize = Size(size.width - pad * 2, size.height - pad * 2)
                    val topLeft = Offset(pad, pad)

                    drawArc(
                        color = palette.surfaceSubtle,
                        startAngle = startDeg,
                        sweepAngle = sweepDeg,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeW, cap = StrokeCap.Round)
                    )

                    val fillColor = when {
                        levelPct >= targetLimitPct && isCharging -> palette.danger
                        isCharging -> palette.accent
                        else -> palette.inkPrimary
                    }
                    drawArc(
                        color = fillColor,
                        startAngle = startDeg,
                        sweepAngle = sweepDeg * animatedLevel,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeW, cap = StrokeCap.Round)
                    )

                    val limitFrac = (targetLimitPct / 100f).coerceIn(0f, 1f)
                    val limitRad = Math.toRadians((startDeg + sweepDeg * limitFrac).toDouble())
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val rInner = size.width / 2f - pad - 5.dp.toPx()
                    val rOuter = size.width / 2f - pad + 5.dp.toPx()
                    drawLine(
                        color = palette.inkPrimary,
                        start = Offset(
                            center.x + (rInner * cos(limitRad)).toFloat(),
                            center.y + (rInner * sin(limitRad)).toFloat()
                        ),
                        end = Offset(
                            center.x + (rOuter * cos(limitRad)).toFloat(),
                            center.y + (rOuter * sin(limitRad)).toFloat()
                        ),
                        strokeWidth = 2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "$levelPct%",
                        style = InstrumentTypography.metricValue,
                        color = palette.inkPrimary
                    )
                    val ringSub = when {
                        isFull -> "FULL"
                        levelPct >= targetLimitPct && isCharging -> "AT LIMIT"
                        remainingChargeMah != null -> String.format(Locale.UK, "%.0f mAh", remainingChargeMah)
                        else -> "BATTERY"
                    }
                    Text(
                        text = ringSub,
                        style = InstrumentTypography.labelCaps.copy(fontSize = 9.5.sp),
                        color = if (levelPct >= targetLimitPct && isCharging) palette.danger else palette.inkSecondary
                    )
                }
            }
        }

        val isHot = temperatureCelsius >= highTempThresholdC
        MinimalCard(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "THERMAL",
                    style = InstrumentTypography.labelCaps,
                    color = palette.inkSecondary
                )
                Text(
                    text = "WARN ${highTempThresholdC.toInt()}°C",
                    style = InstrumentTypography.labelCaps,
                    color = if (isHot) palette.danger else palette.inkSecondary
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(102.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(98.dp)) {
                    val startDeg = 135f
                    val sweepDeg = 270f
                    val strokeW = 8.dp.toPx()
                    val pad = strokeW / 2f + 3.dp.toPx()
                    val arcSize = Size(size.width - pad * 2, size.height - pad * 2)
                    val topLeft = Offset(pad, pad)

                    drawArc(
                        color = palette.surfaceSubtle,
                        startAngle = startDeg,
                        sweepAngle = sweepDeg,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeW, cap = StrokeCap.Round)
                    )

                    val threshFrac = ((highTempThresholdC - 15.0) / 40.0).toFloat().coerceIn(0f, 1f)
                    drawArc(
                        color = palette.danger.copy(alpha = 0.25f),
                        startAngle = startDeg + sweepDeg * threshFrac,
                        sweepAngle = sweepDeg * (1f - threshFrac),
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeW, cap = StrokeCap.Round)
                    )

                    drawArc(
                        color = if (isHot) palette.danger else palette.accent,
                        startAngle = startDeg,
                        sweepAngle = sweepDeg * animatedTemp,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeW, cap = StrokeCap.Round)
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = String.format(Locale.UK, "%.1f°", temperatureCelsius),
                        style = InstrumentTypography.metricValue,
                        color = if (isHot) palette.danger else palette.inkPrimary
                    )
                    Text(
                        text = if (isHot) "WARM" else "NOMINAL",
                        style = InstrumentTypography.labelCaps.copy(fontSize = 9.5.sp),
                        color = if (isHot) palette.danger else palette.inkSecondary
                    )
                }
            }
        }
    }
}

@Composable
fun ChargerAndPowerSpecsCard(
    metrics: NormalizedBatteryMetrics,
    designCapacityMah: Double,
    showDualCellHint: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = LocalInstrumentPalette.current
    val reducedMotion = LocalReducedMotion.current
    val tier = HardwareInsights.classifyPowerTier(
        chargerType = metrics.chargerType,
        wattsEstimate = metrics.wattsEstimate,
        isCharging = metrics.isCharging,
        isPlugged = metrics.isPlugged,
        isFull = metrics.isFull
    )

    val flowPhase = if (metrics.isCharging && !reducedMotion) {
        val infinite = rememberInfiniteTransition(label = "powerFlowPhase")
        val phase by infinite.animateFloat(
            initialValue = 28f,
            targetValue = 0f,
            animationSpec = infiniteRepeatable(
                animation = tween(900, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "dashPhase"
        )
        phase
    } else {
        0f
    }

    MinimalCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "CHARGER & POWER SPECS",
                style = InstrumentTypography.labelCaps,
                color = palette.inkSecondary
            )
            Box(
                modifier = Modifier
                    .clip(AppShapes.pill)
                    .background(if (metrics.isCharging) palette.accentSoft else palette.surfaceSubtle)
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = tier.title.uppercase(Locale.UK),
                    style = InstrumentTypography.labelCaps.copy(fontSize = 9.5.sp),
                    color = if (metrics.isCharging) palette.accent else palette.inkPrimary
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(AppShapes.tile)
                .background(palette.surfaceSubtle)
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column {
                Text(
                    text = "SOURCE",
                    style = InstrumentTypography.labelCaps.copy(fontSize = 9.5.sp),
                    color = palette.inkSecondary
                )
                Text(
                    text = metrics.chargerType.label.uppercase(Locale.UK),
                    style = InstrumentTypography.labelCaps,
                    color = if (metrics.isPlugged) palette.accent else palette.inkPrimary
                )
            }

            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .height(16.dp)
            ) {
                val y = size.height / 2f
                drawLine(
                    color = if (metrics.isCharging) palette.accent else palette.gridLine,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 2.2.dp.toPx(),
                    cap = StrokeCap.Round,
                    pathEffect = PathEffect.dashPathEffect(
                        intervals = floatArrayOf(14f, 10f),
                        phase = flowPhase
                    )
                )
                if (metrics.isCharging) {
                    val ax = size.width - 2.dp.toPx()
                    drawLine(
                        color = palette.accent,
                        start = Offset(ax - 6.dp.toPx(), y - 4.dp.toPx()),
                        end = Offset(ax, y),
                        strokeWidth = 2.2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = palette.accent,
                        start = Offset(ax - 6.dp.toPx(), y + 4.dp.toPx()),
                        end = Offset(ax, y),
                        strokeWidth = 2.2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "ETA TO ${metrics.targetPct}%",
                    style = InstrumentTypography.labelCaps.copy(fontSize = 9.5.sp),
                    color = palette.inkSecondary
                )
                val etaStr = when {
                    metrics.isCharging && metrics.levelPct >= metrics.targetPct -> "LIMIT HIT"
                    metrics.estimatedMinutesToTarget != null -> "~${metrics.estimatedMinutesToTarget} MIN"
                    metrics.isPlugged -> "CALCULATING"
                    else -> "ON BATTERY"
                }
                Text(
                    text = etaStr,
                    style = InstrumentTypography.labelCaps,
                    color = if (metrics.isCharging) palette.accent else palette.inkPrimary
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = tier.detail,
            style = InstrumentTypography.bodyText,
            color = palette.inkSecondary
        )

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SpecBadgeCell(
                label = "C-RATE",
                value = String.format(Locale.UK, "%.2f C", metrics.cRateEstimate),
                subValue = HardwareInsights.classifyCRate(metrics.cRateEstimate, metrics.isCharging),
                valueColor = palette.inkPrimary,
                modifier = Modifier.weight(1f)
            )
            val energyText = metrics.remainingEnergyWh?.let {
                String.format(Locale.UK, "%.1f Wh", it)
            } ?: "N/A"
            val chargeText = metrics.remainingChargeMah?.let {
                String.format(Locale.UK, "~%.0f mAh", it)
            } ?: "Charge ctr N/A"
            SpecBadgeCell(
                label = "STORED ENERGY",
                value = energyText,
                subValue = chargeText,
                valueColor = palette.inkPrimary,
                modifier = Modifier.weight(1f)
            )
            val packText = metrics.inferredFullCapacityMah?.let {
                String.format(Locale.UK, "~%.0f mAh", it)
            } ?: String.format(Locale.UK, "%.0f mAh", designCapacityMah)
            val packSub = if (metrics.inferredFullCapacityMah != null) {
                "Est. vs ${designCapacityMah.toInt()}"
            } else {
                "Design spec"
            }
            SpecBadgeCell(
                label = "PACK CAPACITY",
                value = packText,
                subValue = packSub,
                valueColor = palette.accent,
                modifier = Modifier.weight(1f)
            )
        }

        if (showDualCellHint) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Dual-cell note: Many fast-charge OEM phones split pack current in two, so live Watts may read half until calibrated (x2) in Settings.",
                style = InstrumentTypography.bodyText,
                color = palette.inkSecondary
            )
        }
    }
}

@Composable
fun BatteryAndDeviceHardwareCard(
    metrics: NormalizedBatteryMetrics,
    device: DeviceHardwareSnapshot,
    modifier: Modifier = Modifier
) {
    val palette = LocalInstrumentPalette.current

    MinimalCard(modifier = modifier) {
        Text(
            text = "BATTERY & DEVICE HARDWARE",
            style = InstrumentTypography.labelCaps,
            color = palette.inkSecondary
        )

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SpecBadgeCell(
                label = "HEALTH",
                value = metrics.healthStatus.label,
                valueColor = if (metrics.healthStatus == BatteryHealthStatus.GOOD) palette.accent else palette.danger,
                modifier = Modifier.weight(1f)
            )
            SpecBadgeCell(
                label = "CHEMISTRY",
                value = metrics.technology ?: "Li-ion",
                valueColor = palette.inkPrimary,
                modifier = Modifier.weight(1f)
            )
            SpecBadgeCell(
                label = "CYCLES",
                value = metrics.cycleCount?.toString() ?: "N/A",
                valueColor = palette.inkPrimary,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SpecBadgeCell(
                label = "VOLTAGE BAND",
                value = HardwareInsights.classifyVoltageBand(metrics.voltageVolts),
                valueColor = palette.inkPrimary,
                modifier = Modifier.weight(1f)
            )
            SpecBadgeCell(
                label = "OS THERMAL",
                value = HardwareInsights.thermalStatusLabel(metrics.thermalStatusCode),
                valueColor = if (metrics.thermalStatusCode >= 2) palette.danger else palette.inkPrimary,
                modifier = Modifier.weight(1f)
            )
            val sensorShort = when (metrics.detectedUnit) {
                DetectedUnit.MICROAMPS -> if (metrics.polarityInvertedDetected) "uA (Inv)" else "uA -> mA"
                DetectedUnit.MILLIAMPS -> if (metrics.polarityInvertedDetected) "mA (Inv)" else "mA Direct"
                DetectedUnit.UNAVAILABLE -> "Unavailable"
            }
            SpecBadgeCell(
                label = "SENSOR READ",
                value = sensorShort,
                valueColor = palette.inkPrimary,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SpecBadgeCell(
                label = "DEVICE MODEL",
                value = device.brandAndModel,
                subValue = device.deviceCode,
                valueColor = palette.inkPrimary,
                modifier = Modifier.weight(1f)
            )
            SpecBadgeCell(
                label = "CHIPSET / SOC",
                value = device.chipset,
                subValue = if (metrics.isPowerSaveMode) "Battery Saver On" else "Normal Mode",
                valueColor = palette.inkPrimary,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SpecBadgeCell(
                label = "MEMORY (RAM)",
                value = String.format(Locale.UK, "%.1f / %.1f GB", device.availableRamGb, device.totalRamGb),
                subValue = "Free / Total",
                valueColor = palette.inkPrimary,
                modifier = Modifier.weight(1f)
            )
            SpecBadgeCell(
                label = "DISPLAY",
                value = "${device.refreshRateHz} Hz",
                subValue = device.resolutionPx,
                valueColor = palette.inkPrimary,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "${device.androidVersion} · Security patch ${device.securityPatch}",
            style = InstrumentTypography.bodyText,
            color = palette.inkSecondary
        )
    }
}

@Composable
private fun SpecBadgeCell(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier,
    subValue: String? = null
) {
    val palette = LocalInstrumentPalette.current
    Column(
        modifier = modifier
            .clip(AppShapes.tile)
            .background(palette.surfaceSubtle)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            style = InstrumentTypography.labelCaps.copy(fontSize = 9.sp),
            color = palette.inkSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = value,
            style = InstrumentTypography.metricSubValue.copy(fontWeight = FontWeight.Bold, fontSize = 12.sp),
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (subValue != null) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subValue,
                style = InstrumentTypography.labelCaps.copy(fontSize = 8.5.sp),
                color = palette.inkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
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
            .height(10.dp)
            .clip(AppShapes.pill)
            .background(palette.surfaceSubtle)
    ) {
        val fillW = size.width * animated
        if (fillW > 0f) {
            drawRect(
                color = fillColor,
                topLeft = Offset.Zero,
                size = Size(fillW, size.height)
            )
        }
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

package com.nitinindore99.chargepulse.ui.meter

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nitinindore99.chargepulse.data.db.ChargerProfileEntity
import com.nitinindore99.chargepulse.domain.ActiveAlerts
import com.nitinindore99.chargepulse.domain.AppThemeMode
import com.nitinindore99.chargepulse.domain.BatteryMath
import com.nitinindore99.chargepulse.domain.CalibrationSettings
import com.nitinindore99.chargepulse.domain.CurrentPolarityMode
import com.nitinindore99.chargepulse.domain.CurrentUnitMode
import com.nitinindore99.chargepulse.domain.DetectedUnit
import com.nitinindore99.chargepulse.domain.NormalizedBatteryMetrics
import com.nitinindore99.chargepulse.service.ServiceDiagnostics
import com.nitinindore99.chargepulse.ui.components.GridHairline
import com.nitinindore99.chargepulse.ui.components.InstrumentCell
import com.nitinindore99.chargepulse.ui.components.InstrumentSectionHeader
import com.nitinindore99.chargepulse.ui.components.InstrumentToggleChip
import com.nitinindore99.chargepulse.ui.theme.InstrumentTypography
import com.nitinindore99.chargepulse.ui.theme.LocalInstrumentPalette
import com.nitinindore99.chargepulse.ui.theme.LocalReducedMotion
import java.util.Locale

@Composable
fun LiveMeterScreen(
    metrics: NormalizedBatteryMetrics,
    settings: CalibrationSettings,
    alerts: ActiveAlerts,
    activeProfile: ChargerProfileEntity?,
    onSilenceAlarm: () -> Unit,
    onSetDualCell: (Boolean) -> Unit,
    onSetCalibrationFactor: (Double) -> Unit,
    onSetUnitMode: (CurrentUnitMode) -> Unit,
    onSetPolarityMode: (CurrentPolarityMode) -> Unit,
    onSetThemeMode: (AppThemeMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = LocalInstrumentPalette.current
    val reducedMotion = LocalReducedMotion.current
    var showCalibration by rememberSaveable { mutableStateOf(false) }

    val stateBorderColor by animateColorAsState(
        targetValue = if (metrics.isCharging) palette.accent else palette.gridLine,
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else 220),
        label = "chargingStateBorder"
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
            .verticalScroll(rememberScrollState())
    ) {
        // Top header bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(palette.surface)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "CHARGEPULSE",
                style = InstrumentTypography.labelCaps.copy(fontWeight = FontWeight.Bold),
                color = palette.inkPrimary,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .border(1.dp, stateBorderColor)
                    .background(if (metrics.isCharging) palette.accent else palette.background)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                val badgeText = when {
                    metrics.isFull && metrics.isPlugged -> "FULL"
                    metrics.isCharging -> metrics.chargerType.label.uppercase()
                    else -> "DISCHARGING"
                }
                Text(
                    text = badgeText,
                    style = InstrumentTypography.labelCaps,
                    color = if (metrics.isCharging) palette.onAccent else palette.inkPrimary
                )
            }
        }
        GridHairline()

        // Active Alarms & Warnings Banner
        if (alerts.shouldRingChargeLimitAlarm || alerts.shouldRingHighTempAlarm || alerts.showSlowChargerWarning) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.surfaceSubtle)
                    .border(1.dp, palette.danger)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (alerts.shouldRingChargeLimitAlarm) {
                    Text(
                        text = "CHARGE LIMIT REACHED (${metrics.levelPct}% >= ${settings.chargeLimitPct}%)",
                        style = InstrumentTypography.labelCaps.copy(fontWeight = FontWeight.Bold),
                        color = palette.danger
                    )
                    Text(
                        text = "Unplug the charger now. ChargePulse rings an alarm but cannot stop charging itself.",
                        style = InstrumentTypography.bodyText,
                        color = palette.inkPrimary
                    )
                }
                if (alerts.shouldRingHighTempAlarm) {
                    Text(
                        text = "HIGH TEMPERATURE ALARM (${BatteryMath.formatTemp(metrics.temperatureCelsius)})",
                        style = InstrumentTypography.labelCaps.copy(fontWeight = FontWeight.Bold),
                        color = palette.danger
                    )
                }
                if (alerts.showSlowChargerWarning) {
                    Text(
                        text = "SLOW CHARGER WARNING (${BatteryMath.formatWatts(metrics.wattsEstimate)} W < ${settings.slowChargerThresholdWatts.toInt()} W)",
                        style = InstrumentTypography.labelCaps.copy(fontWeight = FontWeight.Bold),
                        color = palette.accent
                    )
                    Text(
                        text = "Check cable seating or adaptor output.",
                        style = InstrumentTypography.bodyText,
                        color = palette.inkSecondary
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (alerts.shouldRingChargeLimitAlarm || alerts.shouldRingHighTempAlarm) {
                        InstrumentToggleChip(
                            label = "SILENCE ALARM",
                            selected = true,
                            onClick = onSilenceAlarm
                        )
                    }
                    if (alerts.shouldRingChargeLimitAlarm) {
                        InstrumentToggleChip(
                            label = "PHONE BATTERY SETTINGS",
                            selected = false,
                            onClick = { ServiceDiagnostics.openBuiltInBatterySettings(context) }
                        )
                    }
                }
            }
            GridHairline()
        }

        // Hero Multimeter Readout
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (metrics.isCharging) "CHARGING POWER (ESTIMATE)" else "NET BATTERY POWER (ESTIMATE)",
                    style = InstrumentTypography.labelCaps,
                    color = palette.inkSecondary,
                    modifier = Modifier.weight(1f)
                )
                if (metrics.dualCellApplied) {
                    Text(
                        text = "DUAL-CELL x2",
                        style = InstrumentTypography.labelCaps,
                        color = palette.accent
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = BatteryMath.formatWatts(metrics.wattsEstimate),
                    style = InstrumentTypography.heroReadout,
                    color = if (metrics.isCharging) palette.accent else palette.inkPrimary
                )
                Text(
                    text = " W",
                    style = InstrumentTypography.metricValue,
                    color = palette.inkSecondary,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "Est. ${BatteryMath.formatMilliamps(metrics.currentMaEstimate)}  |  ${BatteryMath.formatVolts(metrics.voltageVolts)}",
                style = InstrumentTypography.metricSubValue,
                color = palette.inkPrimary
            )

            val rawSourceNote = buildString {
                append("Sensor: ")
                when (metrics.detectedUnit) {
                    DetectedUnit.MICROAMPS -> append("uA normalised")
                    DetectedUnit.MILLIAMPS -> append("mA direct")
                    DetectedUnit.UNAVAILABLE -> append("current unavailable")
                }
                if (metrics.polarityInvertedDetected) append(" | sign inverted")
                if (metrics.usedAverageFallback) append(" | avg fallback")
                if (metrics.rawCurrentValue != null) append(" (raw ${metrics.rawCurrentValue})")
            }
            Text(
                text = rawSourceNote,
                style = InstrumentTypography.bodyText,
                color = palette.inkSecondary,
                modifier = Modifier.padding(top = 4.dp)
            )
            if (activeProfile != null) {
                Text(
                    text = "Active profile: ${activeProfile.name}",
                    style = InstrumentTypography.bodyText.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.accent,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
        GridHairline()

        // 2-column Precision Grid
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            InstrumentCell(
                label = "Battery Level",
                value = "${metrics.levelPct} %",
                subValue = if (metrics.isFull) "Full status reported" else "Alarm at ${settings.chargeLimitPct}%"
            )
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .fillMaxHeight()
                    .background(palette.gridLine)
            )
            InstrumentCell(
                label = "Temperature",
                value = BatteryMath.formatTemp(metrics.temperatureCelsius),
                valueColor = if (metrics.temperatureCelsius >= settings.highTempThresholdC) palette.danger else palette.inkPrimary,
                subValue = if (metrics.temperatureCelsius >= settings.highTempThresholdC) "Above threshold" else "Nominal"
            )
        }
        GridHairline()

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            InstrumentCell(
                label = "Charger Type",
                value = metrics.chargerType.label,
                subValue = if (metrics.isPlugged) "Power connected" else "On battery"
            )
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .fillMaxHeight()
                    .background(palette.gridLine)
            )
            InstrumentCell(
                label = "Battery Health",
                value = metrics.healthStatus.label,
                valueColor = if (metrics.healthStatus.label == "Good") palette.inkPrimary else palette.danger
            )
        }
        GridHairline()

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            InstrumentCell(
                label = "Cycle Count",
                value = metrics.cycleCount?.toString() ?: "—",
                subValue = if (metrics.cycleCount != null) "Device API" else "Not exposed by device"
            )
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .fillMaxHeight()
                    .background(palette.gridLine)
            )
            InstrumentCell(
                label = "Est. To ${metrics.targetPct}%",
                value = metrics.estimatedMinutesToTarget?.let { "$it min" } ?: "—",
                subValue = if (metrics.isCharging && metrics.levelPct >= metrics.targetPct) {
                    "Limit reached"
                } else if (metrics.isCharging) {
                    "Estimate only"
                } else {
                    "Not charging"
                }
            )
        }
        GridHairline()

        // Calibration & Display Section (Expandable)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(palette.surface)
                .clickable { showCalibration = !showCalibration }
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "CALIBRATION & DISPLAY",
                style = InstrumentTypography.labelCaps,
                color = palette.inkPrimary,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = if (showCalibration) "HIDE [-]" else "ADJUST [+]",
                style = InstrumentTypography.labelCaps,
                color = palette.accent
            )
        }
        GridHairline()

        if (showCalibration) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.surfaceSubtle)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Dual-cell battery (x2)",
                            style = InstrumentTypography.bodyText.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.inkPrimary
                        )
                        Text(
                            text = "Enable on dual-cell fast-charge phones that report half pack voltage or current.",
                            style = InstrumentTypography.bodyText,
                            color = palette.inkSecondary
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Switch(
                        checked = settings.dualCellMultiplier,
                        onCheckedChange = onSetDualCell,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = palette.onAccent,
                            checkedTrackColor = palette.accent
                        )
                    )
                }

                GridHairline()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Calibration multiplier",
                            style = InstrumentTypography.bodyText.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.inkPrimary
                        )
                        Text(
                            text = "Compare against a USB power meter. Current: ${String.format(Locale.UK, "%.2fx", settings.calibrationFactor)}",
                            style = InstrumentTypography.bodyText,
                            color = palette.inkSecondary
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        InstrumentToggleChip(
                            label = "-0.05",
                            selected = false,
                            onClick = { onSetCalibrationFactor(settings.calibrationFactor - 0.05) }
                        )
                        InstrumentToggleChip(
                            label = "1.00",
                            selected = kotlin.math.abs(settings.calibrationFactor - 1.0) < 0.01,
                            onClick = { onSetCalibrationFactor(1.0) }
                        )
                        InstrumentToggleChip(
                            label = "+0.05",
                            selected = false,
                            onClick = { onSetCalibrationFactor(settings.calibrationFactor + 0.05) }
                        )
                    }
                }

                GridHairline()

                Text(
                    text = "CURRENT UNIT NORMALISATION",
                    style = InstrumentTypography.labelCaps,
                    color = palette.inkSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CurrentUnitMode.entries.forEach { mode ->
                        InstrumentToggleChip(
                            label = when (mode) {
                                CurrentUnitMode.AUTO -> "Auto"
                                CurrentUnitMode.MICROAMPS -> "Force uA"
                                CurrentUnitMode.MILLIAMPS -> "Force mA"
                            },
                            selected = settings.unitMode == mode,
                            onClick = { onSetUnitMode(mode) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Text(
                    text = "BRAND POLARITY NORMALISATION",
                    style = InstrumentTypography.labelCaps,
                    color = palette.inkSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CurrentPolarityMode.entries.forEach { mode ->
                        InstrumentToggleChip(
                            label = when (mode) {
                                CurrentPolarityMode.AUTO -> "Auto"
                                CurrentPolarityMode.POSITIVE_CHARGING -> "Standard"
                                CurrentPolarityMode.INVERTED -> "Inverted"
                            },
                            selected = settings.polarityMode == mode,
                            onClick = { onSetPolarityMode(mode) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Text(
                    text = "INSTRUMENT THEME",
                    style = InstrumentTypography.labelCaps,
                    color = palette.inkSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AppThemeMode.entries.forEach { mode ->
                        InstrumentToggleChip(
                            label = mode.label,
                            selected = settings.themeMode == mode,
                            onClick = { onSetThemeMode(mode) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
            GridHairline()
        }

        InstrumentSectionHeader(
            title = "All wattage and current figures are sensor estimates",
            rightTag = "OFFLINE"
        )
        GridHairline()
    }
}

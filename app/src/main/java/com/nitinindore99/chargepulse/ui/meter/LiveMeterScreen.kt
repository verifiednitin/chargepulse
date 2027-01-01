package com.nitinindore99.chargepulse.ui.meter

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.nitinindore99.chargepulse.data.db.ChargerProfileEntity
import com.nitinindore99.chargepulse.domain.ActiveAlerts
import com.nitinindore99.chargepulse.domain.BatteryMath
import com.nitinindore99.chargepulse.domain.CalibrationSettings
import com.nitinindore99.chargepulse.domain.DetectedUnit
import com.nitinindore99.chargepulse.domain.NormalizedBatteryMetrics
import com.nitinindore99.chargepulse.domain.StatusBarMode
import com.nitinindore99.chargepulse.service.ChargeMonitorService
import com.nitinindore99.chargepulse.service.ServiceDiagnostics
import com.nitinindore99.chargepulse.ui.components.InstrumentToggleChip
import com.nitinindore99.chargepulse.ui.components.MinimalCard
import com.nitinindore99.chargepulse.ui.theme.AppShapes
import com.nitinindore99.chargepulse.ui.theme.InstrumentTypography
import com.nitinindore99.chargepulse.ui.theme.LocalInstrumentPalette
import com.nitinindore99.chargepulse.ui.theme.LocalReducedMotion
import com.nitinindore99.chargepulse.ui.theme.liquidGlass

@Composable
fun LiveMeterScreen(
    metrics: NormalizedBatteryMetrics,
    recentPowerHistory: List<Double>,
    settings: CalibrationSettings,
    alerts: ActiveAlerts,
    activeProfile: ChargerProfileEntity?,
    onSetChargeLimitPct: (Int) -> Unit,
    onRefreshNow: () -> Unit,
    onSilenceAlarm: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = LocalInstrumentPalette.current
    val reducedMotion = LocalReducedMotion.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val focusManager = LocalFocusManager.current

    var serviceDiagnostics by remember { mutableStateOf(ServiceDiagnostics.inspect(context)) }
    var limitInput by rememberSaveable { mutableStateOf(settings.chargeLimitPct.toString()) }

    LaunchedEffect(settings.chargeLimitPct) {
        limitInput = settings.chargeLimitPct.toString()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                serviceDiagnostics = ServiceDiagnostics.inspect(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        serviceDiagnostics = ServiceDiagnostics.inspect(context)
        if (granted && (settings.statusBarMode == StatusBarMode.ALWAYS ||
                (settings.statusBarMode == StatusBarMode.CHARGING_ONLY && metrics.isPlugged))
        ) {
            ChargeMonitorService.start(context)
        }
    }

    val badgeBg by animateColorAsState(
        targetValue = if (metrics.isCharging) palette.accent else palette.surfaceSubtle,
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else 220),
        label = "chargingBadgeBg"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 140.dp)),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top header bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "chargepulse",
                    style = InstrumentTypography.metricValue.copy(fontSize = 20.sp),
                    color = palette.inkPrimary,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .clip(AppShapes.pill)
                        .background(badgeBg)
                        .border(
                            1.dp,
                            if (metrics.isCharging) palette.accent else palette.gridLine,
                            AppShapes.pill
                        )
                        .padding(horizontal = 12.dp, vertical = 6.dp)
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

            // 1-tap Status Bar Watt Permission Card when needed
            val needsNotifGrant = settings.statusBarMode != StatusBarMode.OFF &&
                (!serviceDiagnostics.notificationPermissionGranted || !serviceDiagnostics.notificationsEnabledSystemWide)
            if (needsNotifGrant) {
                MinimalCard(subtle = true) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Allow notifications to show live wattage in the status bar while charging.",
                            style = InstrumentTypography.bodyText,
                            color = palette.inkPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        InstrumentToggleChip(
                            label = "ENABLE",
                            selected = true,
                            onClick = {
                                if (serviceDiagnostics.needsNotificationPermissionPrompt &&
                                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                                ) {
                                    notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    ServiceDiagnostics.openNotificationSettings(context)
                                }
                            }
                        )
                    }
                }
            }

            // Active Alarms & Warnings Card
            if (alerts.shouldRingChargeLimitAlarm || alerts.shouldRingHighTempAlarm || alerts.showSlowChargerWarning) {
                MinimalCard(
                    modifier = Modifier.border(1.5.dp, palette.danger, AppShapes.card)
                ) {
                    if (alerts.shouldRingChargeLimitAlarm) {
                        Text(
                            text = "CHARGE LIMIT REACHED (${metrics.levelPct}% >= ${settings.chargeLimitPct}%)",
                            style = InstrumentTypography.labelCaps,
                            color = palette.danger
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Unplug the charger now. ChargePulse rings an alarm and cannot stop charging itself.",
                            style = InstrumentTypography.bodyText,
                            color = palette.inkPrimary
                        )
                    }
                    if (alerts.shouldRingHighTempAlarm) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "HIGH TEMPERATURE ALARM (${BatteryMath.formatTemp(metrics.temperatureCelsius)})",
                            style = InstrumentTypography.labelCaps,
                            color = palette.danger
                        )
                    }
                    if (alerts.showSlowChargerWarning) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "SLOW CHARGER (${BatteryMath.formatWatts(metrics.wattsEstimate)} W < ${settings.slowChargerThresholdWatts.toInt()} W)",
                            style = InstrumentTypography.labelCaps,
                            color = palette.accent
                        )
                        Text(
                            text = "Check cable seating or adaptor output.",
                            style = InstrumentTypography.bodyText,
                            color = palette.inkSecondary
                        )
                    }
                    if (alerts.shouldRingChargeLimitAlarm) {
                        Spacer(modifier = Modifier.height(10.dp))
                        InstrumentToggleChip(
                            label = "OPEN PHONE BATTERY SETTINGS",
                            selected = false,
                            onClick = { ServiceDiagnostics.openBuiltInBatterySettings(context) }
                        )
                    }
                }
            }

            val rawSourceNote = buildString {
                append("Sensor: ")
                when (metrics.detectedUnit) {
                    DetectedUnit.MICROAMPS -> append("uA normalised")
                    DetectedUnit.MILLIAMPS -> append("mA direct")
                    DetectedUnit.UNAVAILABLE -> append("current unavailable")
                }
                if (metrics.polarityInvertedDetected) append(" · sign inverted")
                if (metrics.usedAverageFallback) append(" · avg fallback")
                if (metrics.rawCurrentValue != null) append(" (raw ${metrics.rawCurrentValue})")
            }

            // Hero Analog Multimeter Card
            AnalogWattMeterDial(
                watts = metrics.wattsEstimate,
                currentMa = metrics.currentMaEstimate,
                voltageVolts = metrics.voltageVolts,
                isCharging = metrics.isCharging,
                dualCellApplied = metrics.dualCellApplied,
                sensorNote = rawSourceNote,
                activeProfileName = activeProfile?.name
            )

            // Simple Central Input Box Card (Charge-Limit Alarm %)
            MinimalCard {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "CHARGE-LIMIT ALARM TARGET (%)",
                        style = InstrumentTypography.labelCaps,
                        color = palette.inkSecondary
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(120.dp)
                                .clip(AppShapes.input)
                                .background(palette.surfaceSubtle)
                                .border(1.dp, palette.gridLine, AppShapes.input)
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            BasicTextField(
                                value = limitInput,
                                onValueChange = { raw ->
                                    val digits = raw.filter { it.isDigit() }.take(3)
                                    limitInput = digits
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Number,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(
                                    onDone = {
                                        val parsed = limitInput.toIntOrNull()?.coerceIn(50, 100) ?: settings.chargeLimitPct
                                        limitInput = parsed.toString()
                                        onSetChargeLimitPct(parsed)
                                        focusManager.clearFocus()
                                    }
                                ),
                                textStyle = InstrumentTypography.metricValue.copy(
                                    color = palette.inkPrimary,
                                    textAlign = TextAlign.Center
                                ),
                                cursorBrush = SolidColor(palette.accent),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        InstrumentToggleChip(
                            label = "SET %",
                            selected = true,
                            onClick = {
                                val parsed = limitInput.toIntOrNull()?.coerceIn(50, 100) ?: settings.chargeLimitPct
                                limitInput = parsed.toString()
                                onSetChargeLimitPct(parsed)
                                focusManager.clearFocus()
                            }
                        )
                    }
                    Text(
                        text = "Valid 50–100%. Rings loudly until unplugged; app does not stop charging.",
                        style = InstrumentTypography.bodyText,
                        color = palette.inkSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            }

            // Live 60s Trace Card
            LiveOscilloscopeTrace(
                samples = recentPowerHistory,
                isCharging = metrics.isCharging
            )

            // Circular Level & Thermal Cards
            BatteryAndThermalDeck(
                levelPct = metrics.levelPct,
                targetLimitPct = settings.chargeLimitPct,
                isFull = metrics.isFull,
                isCharging = metrics.isCharging,
                temperatureCelsius = metrics.temperatureCelsius,
                highTempThresholdC = settings.highTempThresholdC
            )

            // Power Flow & Telemetry Specs Card
            ModernPowerFlowAndSpecsDeck(
                chargerType = metrics.chargerType,
                isPlugged = metrics.isPlugged,
                isCharging = metrics.isCharging,
                healthStatus = metrics.healthStatus,
                cycleCount = metrics.cycleCount,
                levelPct = metrics.levelPct,
                targetPct = metrics.targetPct,
                estimatedMinutesToTarget = metrics.estimatedMinutesToTarget
            )

            Text(
                text = "All wattage and current figures are sensor estimates · 100% offline",
                style = InstrumentTypography.bodyText,
                color = palette.inkSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
            )
        }

        // Floating Liquid Glass Action Button
        val alarmActive = alerts.shouldRingChargeLimitAlarm || alerts.shouldRingHighTempAlarm
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 92.dp)
                .liquidGlass(palette = palette, shape = AppShapes.pill)
                .clickable {
                    if (alarmActive) onSilenceAlarm() else onRefreshNow()
                }
                .padding(horizontal = 18.dp, vertical = 12.dp)
        ) {
            Text(
                text = if (alarmActive) "SILENCE ALARM" else "SAMPLE NOW",
                style = InstrumentTypography.labelCaps,
                color = if (alarmActive) palette.danger else palette.accent
            )
        }
    }
}

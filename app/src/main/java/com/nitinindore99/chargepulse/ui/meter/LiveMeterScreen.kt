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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.nitinindore99.chargepulse.data.DeviceHardwareInspector
import com.nitinindore99.chargepulse.data.db.ChargerProfileEntity
import com.nitinindore99.chargepulse.domain.ActiveAlerts
import com.nitinindore99.chargepulse.domain.BatteryMath
import com.nitinindore99.chargepulse.domain.CalibrationSettings
import com.nitinindore99.chargepulse.domain.HardwareInsights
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
    onSilenceAlarm: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = LocalInstrumentPalette.current
    val reducedMotion = LocalReducedMotion.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var serviceDiagnostics by remember { mutableStateOf(ServiceDiagnostics.inspect(context)) }
    val ramBucket = metrics.timestampMs / 5_000L
    val deviceHardware = remember(ramBucket) { DeviceHardwareInspector.inspect(context) }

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

    val alarmActive = alerts.shouldRingChargeLimitAlarm || alerts.shouldRingHighTempAlarm

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(
                    PaddingValues(
                        start = 14.dp,
                        end = 14.dp,
                        top = 12.dp,
                        bottom = if (alarmActive) 140.dp else 104.dp
                    )
                ),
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
                        metrics.isCharging -> "CHARGING"
                        else -> "DISCHARGING"
                    }
                    Text(
                        text = badgeText,
                        style = InstrumentTypography.labelCaps,
                        color = if (metrics.isCharging) palette.onAccent else palette.inkPrimary
                    )
                }
            }

            // 1-tap Status Bar Watt Permission Banner when needed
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

            // Active Alarms & Warnings Banner
            if (alarmActive || alerts.showSlowChargerWarning) {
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

            // Hero Analog Multimeter Card
            AnalogWattMeterDial(
                watts = metrics.wattsEstimate,
                currentMa = metrics.currentMaEstimate,
                voltageVolts = metrics.voltageVolts,
                isCharging = metrics.isCharging,
                dualCellApplied = metrics.dualCellApplied,
                activeProfileName = activeProfile?.name
            )

            // Live 60s Trace Card
            LiveOscilloscopeTrace(
                samples = recentPowerHistory,
                isCharging = metrics.isCharging
            )

            // Circular Level & Thermal Cards
            BatteryAndThermalDeck(
                levelPct = metrics.levelPct,
                targetLimitPct = settings.chargeLimitPct,
                remainingChargeMah = metrics.remainingChargeMah,
                isFull = metrics.isFull,
                isCharging = metrics.isCharging,
                temperatureCelsius = metrics.temperatureCelsius,
                highTempThresholdC = settings.highTempThresholdC
            )

            // Charger & Power Engineering Specs Card
            ChargerAndPowerSpecsCard(
                metrics = metrics,
                designCapacityMah = settings.designCapacityMah,
                showDualCellHint = HardwareInsights.shouldShowDualCellOemHint(
                    manufacturer = deviceHardware.manufacturer,
                    dualCellEnabled = settings.dualCellMultiplier,
                    isCharging = metrics.isCharging,
                    wattsEstimate = metrics.wattsEstimate,
                    voltageVolts = metrics.voltageVolts
                )
            )

            // Battery & Device Hardware Info Card
            BatteryAndDeviceHardwareCard(
                metrics = metrics,
                device = deviceHardware
            )

            Text(
                text = "All wattage, current, and capacity figures are sensor estimates · 100% offline",
                style = InstrumentTypography.bodyText,
                color = palette.inkSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
            )
        }

        // Floating Liquid Glass Silence Alarm Button (shown only when an alarm is actively ringing)
        if (alarmActive) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = 92.dp)
                    .liquidGlass(palette = palette, shape = AppShapes.pill)
                    .clickable(onClick = onSilenceAlarm)
                    .padding(horizontal = 18.dp, vertical = 12.dp)
            ) {
                Text(
                    text = "SILENCE ALARM",
                    style = InstrumentTypography.labelCaps,
                    color = palette.danger
                )
            }
        }
    }
}

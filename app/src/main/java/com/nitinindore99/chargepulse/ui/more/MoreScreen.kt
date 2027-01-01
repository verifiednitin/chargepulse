package com.nitinindore99.chargepulse.ui.more

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.nitinindore99.chargepulse.BuildConfig
import com.nitinindore99.chargepulse.data.DataPortabilityManager
import com.nitinindore99.chargepulse.domain.AppThemeMode
import com.nitinindore99.chargepulse.domain.CalibrationSettings
import com.nitinindore99.chargepulse.domain.CurrentPolarityMode
import com.nitinindore99.chargepulse.domain.CurrentUnitMode
import com.nitinindore99.chargepulse.domain.StatusBarMode
import com.nitinindore99.chargepulse.service.ChargeMonitorService
import com.nitinindore99.chargepulse.service.ServiceDiagnostics
import com.nitinindore99.chargepulse.ui.components.GridHairline
import com.nitinindore99.chargepulse.ui.components.InstrumentToggleChip
import com.nitinindore99.chargepulse.ui.components.MinimalCard
import com.nitinindore99.chargepulse.ui.theme.AppShapes
import com.nitinindore99.chargepulse.ui.theme.InstrumentTypography
import com.nitinindore99.chargepulse.ui.theme.LocalInstrumentPalette
import com.nitinindore99.chargepulse.ui.theme.liquidGlass
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun MoreScreen(
    settings: CalibrationSettings,
    portabilityManager: DataPortabilityManager,
    onSetStatusBarMode: (StatusBarMode) -> Unit,
    onSetChargeLimitPct: (Int) -> Unit,
    onSetChargeLimitAlarmEnabled: (Boolean) -> Unit,
    onSetHighTempThresholdC: (Double) -> Unit,
    onSetHighTempAlarmEnabled: (Boolean) -> Unit,
    onSetSlowChargerThresholdWatts: (Double) -> Unit,
    onSetSlowChargerWarningEnabled: (Boolean) -> Unit,
    onSetDesignCapacityMah: (Double) -> Unit,
    onSetDualCell: (Boolean) -> Unit,
    onSetCalibrationFactor: (Double) -> Unit,
    onSetUnitMode: (CurrentUnitMode) -> Unit,
    onSetPolarityMode: (CurrentPolarityMode) -> Unit,
    onSetThemeMode: (AppThemeMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = LocalInstrumentPalette.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var diagnostics by remember { mutableStateOf(ServiceDiagnostics.inspect(context)) }
    var serviceNotice by remember { mutableStateOf<String?>(null) }
    var dataStatusMessage by remember { mutableStateOf<String?>(null) }
    var pendingStatusBarMode by remember { mutableStateOf(StatusBarMode.CHARGING_ONLY) }

    var expandAlarms by rememberSaveable { mutableStateOf(true) }
    var expandStatusBar by rememberSaveable { mutableStateOf(true) }
    var expandCalibration by rememberSaveable { mutableStateOf(false) }
    var expandDataAbout by rememberSaveable { mutableStateOf(true) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                diagnostics = ServiceDiagnostics.inspect(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        diagnostics = ServiceDiagnostics.inspect(context)
        if (granted) {
            onSetStatusBarMode(pendingStatusBarMode)
            if (pendingStatusBarMode == StatusBarMode.ALWAYS) {
                ChargeMonitorService.start(context)
            }
            serviceNotice = null
        } else {
            onSetStatusBarMode(StatusBarMode.OFF)
            serviceNotice = "Notification permission denied. Live status bar wattage needs notification access."
        }
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching { portabilityManager.exportSessionsCsvToUri(uri) }
                    .onSuccess { count -> dataStatusMessage = "Exported $count sessions to CSV." }
                    .onFailure { e -> dataStatusMessage = "CSV export failed: ${e.message}" }
            }
        }
    }

    val backupJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching { portabilityManager.exportBackupJsonToUri(uri) }
                    .onSuccess { payload ->
                        dataStatusMessage = "Backup saved (${payload.sessions.size} sessions, ${payload.profiles.size} profiles)."
                    }
                    .onFailure { e -> dataStatusMessage = "Backup failed: ${e.message}" }
            }
        }
    }

    val restoreJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching { portabilityManager.restoreBackupJsonFromUri(uri) }
                    .onSuccess { payload ->
                        dataStatusMessage = "Restored ${payload.sessions.size} sessions and ${payload.profiles.size} profiles."
                    }
                    .onFailure { e -> dataStatusMessage = "Restore failed: ${e.message}" }
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 140.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Settings & About",
                    style = InstrumentTypography.metricValue.copy(fontSize = 20.sp),
                    color = palette.inkPrimary,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .clip(AppShapes.pill)
                        .background(palette.accentSoft)
                        .border(1.dp, palette.accent.copy(alpha = 0.25f), AppShapes.pill)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "v${BuildConfig.VERSION_NAME}",
                        style = InstrumentTypography.labelCaps,
                        color = palette.accent
                    )
                }
            }

            // 1. Alarms & Limits
            MinimalCard {
                CollapsibleHeader(
                    title = "ALARMS & LIMITS",
                    tag = "${settings.chargeLimitPct}% / ${settings.highTempThresholdC.toInt()}°C",
                    expanded = expandAlarms,
                    onToggle = { expandAlarms = !expandAlarms }
                )

                if (expandAlarms) {
                    Spacer(modifier = Modifier.height(10.dp))
                    GridHairline()
                    Spacer(modifier = Modifier.height(12.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Charge-limit alarm (${settings.chargeLimitPct}%)",
                                    style = InstrumentTypography.bodyText.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.inkPrimary
                                )
                                Text(
                                    text = "Rings a loud alarm until unplugged. ChargePulse cannot stop charging by itself.",
                                    style = InstrumentTypography.bodyText,
                                    color = palette.inkSecondary
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Switch(
                                checked = settings.chargeLimitAlarmEnabled,
                                onCheckedChange = onSetChargeLimitAlarmEnabled,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = palette.onAccent,
                                    checkedTrackColor = palette.accent
                                )
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(70, 75, 80, 85, 90).forEach { pct ->
                                InstrumentToggleChip(
                                    label = "$pct%",
                                    selected = settings.chargeLimitPct == pct,
                                    onClick = { onSetChargeLimitPct(pct) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Built-in phone charging limit:",
                                style = InstrumentTypography.bodyText,
                                color = palette.inkSecondary,
                                modifier = Modifier.weight(1f)
                            )
                            InstrumentToggleChip(
                                label = "BATTERY SETTINGS",
                                selected = false,
                                onClick = { ServiceDiagnostics.openBuiltInBatterySettings(context) }
                            )
                        }

                        GridHairline()

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "High-temperature alarm (${String.format(Locale.UK, "%.0f °C", settings.highTempThresholdC)})",
                                    style = InstrumentTypography.bodyText.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.inkPrimary
                                )
                                Text(
                                    text = "Alerts if battery reaches or exceeds this limit.",
                                    style = InstrumentTypography.bodyText,
                                    color = palette.inkSecondary
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Switch(
                                checked = settings.highTempAlarmEnabled,
                                onCheckedChange = onSetHighTempAlarmEnabled,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = palette.onAccent,
                                    checkedTrackColor = palette.accent
                                )
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(39.0, 41.0, 42.0, 44.0, 45.0).forEach { temp ->
                                InstrumentToggleChip(
                                    label = "${temp.toInt()}°C",
                                    selected = kotlin.math.abs(settings.highTempThresholdC - temp) < 0.2,
                                    onClick = { onSetHighTempThresholdC(temp) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        GridHairline()

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Slow-charger warning (< ${settings.slowChargerThresholdWatts.toInt()} W)",
                                    style = InstrumentTypography.bodyText.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.inkPrimary
                                )
                                Text(
                                    text = "Warns below threshold when battery is under 85%.",
                                    style = InstrumentTypography.bodyText,
                                    color = palette.inkSecondary
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Switch(
                                checked = settings.slowChargerWarningEnabled,
                                onCheckedChange = onSetSlowChargerWarningEnabled,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = palette.onAccent,
                                    checkedTrackColor = palette.accent
                                )
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(5.0, 7.0, 10.0, 15.0).forEach { w ->
                                InstrumentToggleChip(
                                    label = "<${w.toInt()}W",
                                    selected = kotlin.math.abs(settings.slowChargerThresholdWatts - w) < 0.2,
                                    onClick = { onSetSlowChargerThresholdWatts(w) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            // 2. Status Bar Wattage & Service
            MinimalCard {
                CollapsibleHeader(
                    title = "STATUS BAR WATTAGE",
                    tag = settings.statusBarMode.label.uppercase(),
                    expanded = expandStatusBar,
                    onToggle = { expandStatusBar = !expandStatusBar }
                )

                if (expandStatusBar) {
                    Spacer(modifier = Modifier.height(10.dp))
                    GridHairline()
                    Spacer(modifier = Modifier.height(12.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "Android only allows non-root apps to display a live Watt number in the top status bar via an ongoing notification icon.",
                            style = InstrumentTypography.bodyText,
                            color = palette.inkSecondary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            StatusBarMode.entries.forEach { mode ->
                                InstrumentToggleChip(
                                    label = mode.label,
                                    selected = settings.statusBarMode == mode,
                                    onClick = {
                                        if (mode == StatusBarMode.OFF) {
                                            ChargeMonitorService.stop(context)
                                            onSetStatusBarMode(mode)
                                            serviceNotice = null
                                        } else {
                                            diagnostics = ServiceDiagnostics.inspect(context)
                                            if (diagnostics.needsNotificationPermissionPrompt &&
                                                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                                            ) {
                                                pendingStatusBarMode = mode
                                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                            } else if (!diagnostics.notificationsEnabledSystemWide) {
                                                serviceNotice = "Notifications are blocked in phone settings."
                                                ServiceDiagnostics.openNotificationSettings(context)
                                            } else {
                                                onSetStatusBarMode(mode)
                                                if (mode == StatusBarMode.ALWAYS) {
                                                    ChargeMonitorService.start(context)
                                                }
                                                serviceNotice = null
                                            }
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        if (serviceNotice != null) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(AppShapes.tile)
                                    .background(palette.surfaceSubtle)
                                    .border(1.dp, palette.danger, AppShapes.tile)
                                    .padding(10.dp)
                            ) {
                                Text(
                                    text = serviceNotice!!,
                                    style = InstrumentTypography.bodyText,
                                    color = palette.danger
                                )
                            }
                        }

                        DiagnosticRow(
                            label = "Notification permission",
                            status = if (diagnostics.notificationPermissionGranted && diagnostics.notificationsEnabledSystemWide) {
                                "Granted"
                            } else {
                                "Missing / Blocked"
                            },
                            isHealthy = diagnostics.notificationPermissionGranted && diagnostics.notificationsEnabledSystemWide,
                            actionLabel = "Settings",
                            onAction = { ServiceDiagnostics.openNotificationSettings(context) }
                        )

                        DiagnosticRow(
                            label = "Battery optimisation",
                            status = if (diagnostics.ignoringBatteryOptimisations) {
                                "Unrestricted"
                            } else {
                                "Optimised (phone may pause service)"
                            },
                            isHealthy = diagnostics.ignoringBatteryOptimisations,
                            actionLabel = "Open",
                            onAction = { ServiceDiagnostics.openBatteryOptimisationSettings(context) }
                        )

                        Text(
                            text = "Tip: If your phone hides notification icons in the top status bar (Realme/ColorOS/OnePlus/Xiaomi), turn on 'Show notification icons' in phone Status Bar settings.",
                            style = InstrumentTypography.bodyText,
                            color = palette.inkSecondary
                        )
                    }
                }
            }

            // 3. Meter Calibration, Capacity & Theme
            MinimalCard {
                CollapsibleHeader(
                    title = "METER CALIBRATION & THEME",
                    tag = if (settings.dualCellMultiplier) "x2 · ${settings.themeMode.label.uppercase()}" else settings.themeMode.label.uppercase(),
                    expanded = expandCalibration,
                    onToggle = { expandCalibration = !expandCalibration }
                )

                if (expandCalibration) {
                    Spacer(modifier = Modifier.height(10.dp))
                    GridHairline()
                    Spacer(modifier = Modifier.height(12.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                                    text = "Turn on for dual-cell fast-charge phones that report half pack voltage or current.",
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
                                    text = "Current: ${String.format(Locale.UK, "%.2fx", settings.calibrationFactor)}",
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
                            text = "DESIGN BATTERY CAPACITY (FOR HEALTH %)",
                            style = InstrumentTypography.labelCaps,
                            color = palette.inkSecondary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(4000.0, 4500.0, 5000.0, 5500.0, 6000.0).forEach { mah ->
                                InstrumentToggleChip(
                                    label = "${(mah / 1000.0)}Ah",
                                    selected = kotlin.math.abs(settings.designCapacityMah - mah) < 50.0,
                                    onClick = { onSetDesignCapacityMah(mah) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        Text(
                            text = "APPEARANCE THEME",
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
                }
            }

            // 4. Data Export, Backup & About
            MinimalCard {
                CollapsibleHeader(
                    title = "EXPORT, BACKUP & ABOUT",
                    tag = "NO CLOUD",
                    expanded = expandDataAbout,
                    onToggle = { expandDataAbout = !expandDataAbout }
                )

                if (expandDataAbout) {
                    Spacer(modifier = Modifier.height(10.dp))
                    GridHairline()
                    Spacer(modifier = Modifier.height(12.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            InstrumentToggleChip(
                                label = "EXPORT CSV",
                                selected = false,
                                onClick = { exportCsvLauncher.launch("chargepulse-sessions.csv") },
                                modifier = Modifier.weight(1f)
                            )
                            InstrumentToggleChip(
                                label = "SAVE BACKUP",
                                selected = false,
                                onClick = { backupJsonLauncher.launch("chargepulse-backup.json") },
                                modifier = Modifier.weight(1f)
                            )
                            InstrumentToggleChip(
                                label = "RESTORE",
                                selected = false,
                                onClick = { restoreJsonLauncher.launch(arrayOf("application/json", "text/*")) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (dataStatusMessage != null) {
                            Text(
                                text = dataStatusMessage!!,
                                style = InstrumentTypography.bodyText,
                                color = palette.accent
                            )
                        }

                        GridHairline()

                        Text(
                            text = "Developer: Nithin Rajput",
                            style = InstrumentTypography.bodyText.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.inkPrimary
                        )
                        Text(
                            text = "GitHub: github.com/nitinindore99",
                            style = InstrumentTypography.bodyText.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.accent,
                            modifier = Modifier.clickable {
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/nitinindore99"))
                                    )
                                }
                            }
                        )
                        Text(
                            text = "Strictly offline. Zero ads, zero analytics, and no INTERNET permission. All data stays on your phone.",
                            style = InstrumentTypography.bodyText,
                            color = palette.inkSecondary
                        )
                    }
                }
            }
        }

        // Floating Liquid Glass Share Universal APK Button
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 92.dp)
                .liquidGlass(palette = palette, shape = AppShapes.pill)
                .clickable {
                    scope.launch {
                        runCatching {
                            val shareIntent = portabilityManager.prepareShareApkIntent()
                            context.startActivity(Intent.createChooser(shareIntent, "Share chargepulse APK"))
                        }.onFailure { e ->
                            dataStatusMessage = "Share APK failed: ${e.message}"
                        }
                    }
                }
                .padding(horizontal = 18.dp, vertical = 12.dp)
        ) {
            Text(
                text = "SHARE UNIVERSAL APK",
                style = InstrumentTypography.labelCaps,
                color = palette.accent
            )
        }
    }
}

@Composable
private fun CollapsibleHeader(
    title: String,
    tag: String,
    expanded: Boolean,
    onToggle: () -> Unit
) {
    val palette = LocalInstrumentPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(AppShapes.tile)
            .clickable(onClick = onToggle)
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = InstrumentTypography.labelCaps,
            color = palette.inkPrimary,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = "$tag  ${if (expanded) "Hide" else "Show"}",
            style = InstrumentTypography.labelCaps,
            color = palette.accent
        )
    }
}

@Composable
private fun DiagnosticRow(
    label: String,
    status: String,
    isHealthy: Boolean,
    actionLabel: String,
    onAction: () -> Unit
) {
    val palette = LocalInstrumentPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(AppShapes.tile)
            .background(palette.surfaceSubtle)
            .border(1.dp, palette.gridLine, AppShapes.tile)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label.uppercase(),
                style = InstrumentTypography.labelCaps,
                color = palette.inkSecondary
            )
            Text(
                text = status,
                style = InstrumentTypography.bodyText.copy(fontWeight = FontWeight.SemiBold),
                color = if (isHealthy) palette.inkPrimary else palette.danger
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        InstrumentToggleChip(
            label = actionLabel,
            selected = false,
            onClick = onAction
        )
    }
}

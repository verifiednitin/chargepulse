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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.nitinindore99.chargepulse.BuildConfig
import com.nitinindore99.chargepulse.data.DataPortabilityManager
import com.nitinindore99.chargepulse.domain.CalibrationSettings
import com.nitinindore99.chargepulse.service.ChargeMonitorService
import com.nitinindore99.chargepulse.service.ServiceDiagnostics
import com.nitinindore99.chargepulse.ui.components.GridHairline
import com.nitinindore99.chargepulse.ui.components.InstrumentSectionHeader
import com.nitinindore99.chargepulse.ui.components.InstrumentToggleChip
import com.nitinindore99.chargepulse.ui.theme.InstrumentTypography
import com.nitinindore99.chargepulse.ui.theme.LocalInstrumentPalette
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun MoreScreen(
    settings: CalibrationSettings,
    portabilityManager: DataPortabilityManager,
    onSetStatusBarMode: (com.nitinindore99.chargepulse.domain.StatusBarMode) -> Unit,
    onSetChargeLimitPct: (Int) -> Unit,
    onSetChargeLimitAlarmEnabled: (Boolean) -> Unit,
    onSetHighTempThresholdC: (Double) -> Unit,
    onSetHighTempAlarmEnabled: (Boolean) -> Unit,
    onSetSlowChargerThresholdWatts: (Double) -> Unit,
    onSetSlowChargerWarningEnabled: (Boolean) -> Unit,
    onSetDesignCapacityMah: (Double) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = LocalInstrumentPalette.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var diagnostics by remember { mutableStateOf(ServiceDiagnostics.inspect(context)) }
    var serviceNotice by remember { mutableStateOf<String?>(null) }
    var dataStatusMessage by remember { mutableStateOf<String?>(null) }
    var pendingStatusBarMode by remember {
        mutableStateOf(com.nitinindore99.chargepulse.domain.StatusBarMode.CHARGING_ONLY)
    }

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
            if (pendingStatusBarMode == com.nitinindore99.chargepulse.domain.StatusBarMode.ALWAYS) {
                ChargeMonitorService.start(context)
            }
            serviceNotice = null
        } else {
            onSetStatusBarMode(com.nitinindore99.chargepulse.domain.StatusBarMode.OFF)
            serviceNotice = "Notification permission denied. Status bar wattage requires notification access."
        }
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching { portabilityManager.exportSessionsCsvToUri(uri) }
                    .onSuccess { count ->
                        dataStatusMessage = "Exported $count sessions to CSV."
                    }
                    .onFailure { e ->
                        dataStatusMessage = "CSV export failed: ${e.message}"
                    }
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
                    .onFailure { e ->
                        dataStatusMessage = "Backup failed: ${e.message}"
                    }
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
                    .onFailure { e ->
                        dataStatusMessage = "Restore failed: ${e.message}"
                    }
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
            .verticalScroll(rememberScrollState())
    ) {
        // Section 1: Smart Alarms
        InstrumentSectionHeader(
            title = "ALARMS & WARNINGS",
            rightTag = "APP DOES NOT STOP CHARGING"
        )
        GridHairline()

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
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
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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
                    text = "If your phone has a built-in 80% charging limit:",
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
                        text = "Alerts if battery reaches or exceeds threshold.",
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
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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
                        text = "Warns below threshold when level is under 85%.",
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
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(5.0, 7.0, 10.0, 15.0).forEach { w ->
                    InstrumentToggleChip(
                        label = "<${w.toInt()}W",
                        selected = kotlin.math.abs(settings.slowChargerThresholdWatts - w) < 0.2,
                        onClick = { onSetSlowChargerThresholdWatts(w) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            GridHairline()

            Text(
                text = "DESIGN BATTERY CAPACITY (FOR HEALTH %)",
                style = InstrumentTypography.labelCaps,
                color = palette.inkSecondary
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(4000.0, 4500.0, 5000.0, 5500.0, 6000.0).forEach { mah ->
                    InstrumentToggleChip(
                        label = "${(mah / 1000.0)}Ah",
                        selected = kotlin.math.abs(settings.designCapacityMah - mah) < 50.0,
                        onClick = { onSetDesignCapacityMah(mah) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
        GridHairline()

        // Section 2: Status Bar & Service
        InstrumentSectionHeader(
            title = "STATUS BAR & FOREGROUND SERVICE",
            rightTag = settings.statusBarMode.label.uppercase()
        )
        GridHairline()

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Live status bar wattage",
                style = InstrumentTypography.bodyText.copy(fontWeight = FontWeight.SemiBold),
                color = palette.inkPrimary
            )
            Text(
                text = "Draws live Watts as the status bar small icon (next to network/battery icons) via an Android 14+ specialUse foreground service.",
                style = InstrumentTypography.bodyText,
                color = palette.inkSecondary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                com.nitinindore99.chargepulse.domain.StatusBarMode.entries.forEach { mode ->
                    InstrumentToggleChip(
                        label = mode.label,
                        selected = settings.statusBarMode == mode,
                        onClick = {
                            if (mode == com.nitinindore99.chargepulse.domain.StatusBarMode.OFF) {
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
                                    serviceNotice = "Notifications are blocked in system settings."
                                    ServiceDiagnostics.openNotificationSettings(context)
                                } else {
                                    onSetStatusBarMode(mode)
                                    if (mode == com.nitinindore99.chargepulse.domain.StatusBarMode.ALWAYS) {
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
                        .border(1.dp, palette.danger)
                        .background(palette.surface)
                        .padding(10.dp)
                ) {
                    Text(
                        text = serviceNotice!!,
                        style = InstrumentTypography.bodyText,
                        color = palette.danger
                    )
                }
            }

            GridHairline()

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
                    "Optimised (OEM may stop service)"
                },
                isHealthy = diagnostics.ignoringBatteryOptimisations,
                actionLabel = "Open",
                onAction = { ServiceDiagnostics.openBatteryOptimisationSettings(context) }
            )

            Text(
                text = "Honest note on reboots & OEMs: When enabled, ChargePulse restarts on device boot via BOOT_COMPLETED. However, Xiaomi (MIUI/HyperOS), Oppo/Realme/OnePlus, and Vivo phones may still pause background services unless you set Battery to Unrestricted and allow Autostart.",
                style = InstrumentTypography.bodyText,
                color = palette.inkSecondary
            )
        }
        GridHairline()

        // Section 3: Data Export & Local Backup
        InstrumentSectionHeader(
            title = "CSV EXPORT & LOCAL BACKUP",
            rightTag = "NO CLOUD"
        )
        GridHairline()

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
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
        }
        GridHairline()

        // Section 4: About & Share APK
        InstrumentSectionHeader(
            title = "ABOUT CHARGEPULSE",
            rightTag = "v${BuildConfig.VERSION_NAME}"
        )
        GridHairline()

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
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
                text = "Strictly offline. Zero ads, zero analytics, and no INTERNET permission.",
                style = InstrumentTypography.bodyText,
                color = palette.inkSecondary
            )
            Spacer(modifier = Modifier.height(4.dp))
            InstrumentToggleChip(
                label = "SHARE UNIVERSAL APK",
                selected = true,
                onClick = {
                    scope.launch {
                        runCatching {
                            val shareIntent = portabilityManager.prepareShareApkIntent()
                            context.startActivity(Intent.createChooser(shareIntent, "Share chargepulse APK"))
                        }.onFailure { e ->
                            dataStatusMessage = "Share APK failed: ${e.message}"
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
        GridHairline()
        Spacer(modifier = Modifier.height(16.dp))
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
        modifier = Modifier.fillMaxWidth(),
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
        InstrumentToggleChip(
            label = actionLabel,
            selected = false,
            onClick = onAction
        )
    }
}

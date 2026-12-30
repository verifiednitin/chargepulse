package com.nitinindore99.chargepulse.ui.more

import android.Manifest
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.nitinindore99.chargepulse.domain.CalibrationSettings
import com.nitinindore99.chargepulse.service.ChargeMonitorService
import com.nitinindore99.chargepulse.service.ServiceDiagnostics
import com.nitinindore99.chargepulse.ui.components.GridHairline
import com.nitinindore99.chargepulse.ui.components.InstrumentSectionHeader
import com.nitinindore99.chargepulse.ui.components.InstrumentToggleChip
import com.nitinindore99.chargepulse.ui.theme.InstrumentTypography
import com.nitinindore99.chargepulse.ui.theme.LocalInstrumentPalette

@Composable
fun MoreScreen(
    settings: CalibrationSettings,
    onSetStatusBarEnabled: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = LocalInstrumentPalette.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var diagnostics by remember { mutableStateOf(ServiceDiagnostics.inspect(context)) }
    var serviceNotice by remember { mutableStateOf<String?>(null) }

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
            val started = ChargeMonitorService.start(context)
            onSetStatusBarEnabled(started)
            serviceNotice = if (started) null else "Could not start foreground service on this device."
        } else {
            onSetStatusBarEnabled(false)
            serviceNotice = "Notification permission denied. Status bar wattage requires notification access."
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
            .verticalScroll(rememberScrollState())
    ) {
        InstrumentSectionHeader(
            title = "STATUS BAR & FOREGROUND SERVICE",
            rightTag = if (settings.statusBarEnabled) "ACTIVE" else "OFF"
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
                        text = "Live status bar wattage",
                        style = InstrumentTypography.bodyText.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.inkPrimary
                    )
                    Text(
                        text = "Draws estimated Watts as the small status bar icon using an Android 14+ specialUse foreground service.",
                        style = InstrumentTypography.bodyText,
                        color = palette.inkSecondary
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Switch(
                    checked = settings.statusBarEnabled,
                    onCheckedChange = { wantEnable ->
                        if (wantEnable) {
                            diagnostics = ServiceDiagnostics.inspect(context)
                            if (diagnostics.needsNotificationPermissionPrompt &&
                                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                            ) {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else if (!diagnostics.notificationsEnabledSystemWide) {
                                serviceNotice = "Notifications are blocked in system settings."
                                ServiceDiagnostics.openNotificationSettings(context)
                            } else {
                                val started = ChargeMonitorService.start(context)
                                onSetStatusBarEnabled(started)
                                serviceNotice = if (started) null else "Unable to start foreground service."
                            }
                        } else {
                            ChargeMonitorService.stop(context)
                            onSetStatusBarEnabled(false)
                            serviceNotice = null
                        }
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = palette.onAccent,
                        checkedTrackColor = palette.accent
                    )
                )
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

            // Honest Diagnostics Grid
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

        InstrumentSectionHeader(
            title = "ABOUT CHARGEPULSE",
            rightTag = "OFFLINE"
        )
        GridHairline()

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "Developer: Nithin Rajput",
                style = InstrumentTypography.bodyText.copy(fontWeight = FontWeight.SemiBold),
                color = palette.inkPrimary
            )
            Text(
                text = "GitHub: github.com/nitinindore99",
                style = InstrumentTypography.bodyText,
                color = palette.inkSecondary
            )
            Text(
                text = "No ads, no analytics, and no INTERNET permission. Alarms, CSV export, backup, and Share APK arrive in Stages 4–5.",
                style = InstrumentTypography.bodyText,
                color = palette.inkSecondary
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

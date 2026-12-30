package com.nitinindore99.chargepulse.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nitinindore99.chargepulse.data.BatteryMonitorRepository
import com.nitinindore99.chargepulse.data.SettingsRepository
import com.nitinindore99.chargepulse.domain.CalibrationSettings
import com.nitinindore99.chargepulse.ui.components.GridHairline
import com.nitinindore99.chargepulse.ui.meter.LiveMeterScreen
import com.nitinindore99.chargepulse.ui.more.MoreScreen
import com.nitinindore99.chargepulse.ui.theme.ChargePulseTheme
import com.nitinindore99.chargepulse.ui.theme.InstrumentTypography
import com.nitinindore99.chargepulse.ui.theme.LocalInstrumentPalette
import kotlinx.coroutines.launch

enum class AppTab(val label: String) {
    METER("METER"),
    SESSIONS("SESSIONS"),
    CHARGERS("CHARGERS"),
    MORE("MORE")
}

@Composable
fun ChargePulseApp(
    batteryRepository: BatteryMonitorRepository,
    settingsRepository: SettingsRepository
) {
    val metrics by batteryRepository.metrics.collectAsStateWithLifecycle()
    val settings by settingsRepository.settingsFlow.collectAsStateWithLifecycle(
        initialValue = CalibrationSettings()
    )
    val scope = rememberCoroutineScope()
    var activeTab by rememberSaveable { mutableStateOf(AppTab.METER) }

    ChargePulseTheme(themeMode = settings.themeMode) {
        val palette = LocalInstrumentPalette.current
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.background)
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
        ) {
            Box(modifier = Modifier.weight(1f)) {
                when (activeTab) {
                    AppTab.METER -> LiveMeterScreen(
                        metrics = metrics,
                        settings = settings,
                        onSetDualCell = { scope.launch { settingsRepository.setDualCell(it) } },
                        onSetCalibrationFactor = {
                            scope.launch { settingsRepository.setCalibrationFactor(it) }
                        },
                        onSetUnitMode = { scope.launch { settingsRepository.setUnitMode(it) } },
                        onSetPolarityMode = { scope.launch { settingsRepository.setPolarityMode(it) } },
                        onSetThemeMode = { scope.launch { settingsRepository.setThemeMode(it) } }
                    )
                    AppTab.SESSIONS -> StagePlaceholderScreen(
                        title = "SESSIONS & GRAPHS",
                        detail = "Auto-recorded sessions, Watt/% graphs, and range-matched speed comparisons are scheduled for Stage 3."
                    )
                    AppTab.CHARGERS -> StagePlaceholderScreen(
                        title = "CHARGERS & HEALTH TREND",
                        detail = "Charger/cable rankings, battery capacity trend, and idle drain report are scheduled for Stage 4."
                    )
                    AppTab.MORE -> MoreScreen(
                        settings = settings,
                        onSetStatusBarEnabled = {
                            scope.launch { settingsRepository.setStatusBarEnabled(it) }
                        }
                    )
                }
            }

            GridHairline()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.surface)
            ) {
                AppTab.entries.forEach { tab ->
                    val selected = activeTab == tab
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .background(if (selected) palette.accent else palette.surface)
                            .clickable { activeTab = tab }
                            .padding(vertical = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = tab.label,
                            style = InstrumentTypography.labelCaps.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (selected) palette.onAccent else palette.inkPrimary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StagePlaceholderScreen(
    title: String,
    detail: String
) {
    val palette = LocalInstrumentPalette.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .padding(16.dp)
    ) {
        Text(
            text = title,
            style = InstrumentTypography.labelCaps.copy(fontWeight = FontWeight.Bold),
            color = palette.accent
        )
        Text(
            text = detail,
            style = InstrumentTypography.bodyText,
            color = palette.inkSecondary,
            modifier = Modifier.padding(top = 8.dp)
        )
    }
}

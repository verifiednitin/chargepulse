package com.nitinindore99.chargepulse.ui

import com.nitinindore99.chargepulse.ui.theme.AppShapes
import com.nitinindore99.chargepulse.ui.theme.liquidGlass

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
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nitinindore99.chargepulse.data.BatteryMonitorRepository
import com.nitinindore99.chargepulse.data.DataPortabilityManager
import com.nitinindore99.chargepulse.data.SettingsRepository
import com.nitinindore99.chargepulse.data.UsageStatsRepository
import com.nitinindore99.chargepulse.data.db.ChargePulseDao
import com.nitinindore99.chargepulse.domain.CalibrationSettings
import com.nitinindore99.chargepulse.service.ChargeAlarmController
import com.nitinindore99.chargepulse.ui.apps.TopAppsScreen
import com.nitinindore99.chargepulse.ui.chargers.ChargersHealthScreen
import com.nitinindore99.chargepulse.ui.components.GridHairline
import com.nitinindore99.chargepulse.ui.meter.LiveMeterScreen
import com.nitinindore99.chargepulse.ui.more.MoreScreen
import com.nitinindore99.chargepulse.ui.sessions.SessionsScreen
import com.nitinindore99.chargepulse.ui.theme.ChargePulseTheme
import com.nitinindore99.chargepulse.ui.theme.InstrumentTypography
import com.nitinindore99.chargepulse.ui.theme.LocalInstrumentPalette
import kotlinx.coroutines.launch

enum class AppTab(val label: String) {
    METER("METER"),
    SESSIONS("SESSIONS"),
    APPS("APPS"),
    CHARGERS("CHARGERS"),
    SETTINGS("SETTINGS")
}

@Composable
fun ChargePulseApp(
    batteryRepository: BatteryMonitorRepository,
    settingsRepository: SettingsRepository,
    alarmController: ChargeAlarmController,
    dao: ChargePulseDao,
    portabilityManager: DataPortabilityManager,
    usageStatsRepository: UsageStatsRepository
) {
    val metrics by batteryRepository.metrics.collectAsStateWithLifecycle()
    val recentPowerHistory by batteryRepository.recentPowerHistory.collectAsStateWithLifecycle()
    val settings by settingsRepository.settingsFlow.collectAsStateWithLifecycle(
        initialValue = CalibrationSettings()
    )
    val alerts by alarmController.activeAlerts.collectAsStateWithLifecycle()
    val profiles by dao.observeProfiles().collectAsStateWithLifecycle(initialValue = emptyList())
    val activeProfile = profiles.firstOrNull { it.id == settings.activeProfileId }

    val scope = rememberCoroutineScope()
    var activeTab by rememberSaveable { mutableStateOf(AppTab.METER) }

    ChargePulseTheme(themeMode = settings.themeMode) {
        val palette = LocalInstrumentPalette.current
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.background)
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                when (activeTab) {
                    AppTab.METER -> LiveMeterScreen(
                        metrics = metrics,
                        recentPowerHistory = recentPowerHistory,
                        settings = settings,
                        alerts = alerts,
                        activeProfile = activeProfile,
                        onSetChargeLimitPct = {
                            scope.launch { settingsRepository.setChargeLimitPct(it) }
                        },
                        onRefreshNow = { batteryRepository.refreshOnce(recordHistory = true) },
                        onSilenceAlarm = { alarmController.silenceCurrentPlugSession() }
                    )
                    AppTab.SESSIONS -> SessionsScreen(dao = dao)
                    AppTab.APPS -> TopAppsScreen(
                        usageStatsRepository = usageStatsRepository,
                        metrics = metrics,
                        settings = settings
                    )
                    AppTab.CHARGERS -> ChargersHealthScreen(
                        dao = dao,
                        settings = settings,
                        onSelectActiveProfile = {
                            scope.launch { settingsRepository.setActiveProfileId(it) }
                        }
                    )
                    AppTab.SETTINGS -> MoreScreen(
                        settings = settings,
                        portabilityManager = portabilityManager,
                        onSetStatusBarMode = {
                            scope.launch { settingsRepository.setStatusBarMode(it) }
                        },
                        onSetChargeLimitPct = {
                            scope.launch { settingsRepository.setChargeLimitPct(it) }
                        },
                        onSetChargeLimitAlarmEnabled = {
                            scope.launch { settingsRepository.setChargeLimitAlarmEnabled(it) }
                        },
                        onSetHighTempThresholdC = {
                            scope.launch { settingsRepository.setHighTempThresholdC(it) }
                        },
                        onSetHighTempAlarmEnabled = {
                            scope.launch { settingsRepository.setHighTempAlarmEnabled(it) }
                        },
                        onSetSlowChargerThresholdWatts = {
                            scope.launch { settingsRepository.setSlowChargerThresholdWatts(it) }
                        },
                        onSetSlowChargerWarningEnabled = {
                            scope.launch { settingsRepository.setSlowChargerWarningEnabled(it) }
                        },
                        onSetDesignCapacityMah = {
                            scope.launch { settingsRepository.setDesignCapacityMah(it) }
                        },
                        onSetDualCell = { scope.launch { settingsRepository.setDualCell(it) } },
                        onSetCalibrationFactor = {
                            scope.launch { settingsRepository.setCalibrationFactor(it) }
                        },
                        onSetUnitMode = { scope.launch { settingsRepository.setUnitMode(it) } },
                        onSetPolarityMode = { scope.launch { settingsRepository.setPolarityMode(it) } },
                        onSetThemeMode = { scope.launch { settingsRepository.setThemeMode(it) } }
                    )
                }
            }

            // Floating Liquid Glass Navigation Bar
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .fillMaxWidth()
                    .liquidGlass(palette = palette, shape = AppShapes.pill)
                    .padding(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppTab.entries.forEach { tab ->
                    val selected = activeTab == tab
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 2.dp)
                            .background(
                                color = if (selected) palette.accent else palette.surface.copy(alpha = 0f),
                                shape = AppShapes.pill
                            )
                            .clickable { activeTab = tab }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = tab.label,
                            style = InstrumentTypography.labelCaps.copy(
                                fontSize = 9.5.sp,
                                letterSpacing = 0.4.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
                            ),
                            color = if (selected) palette.onAccent else palette.inkPrimary,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

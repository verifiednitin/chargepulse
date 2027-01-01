package com.nitinindore99.chargepulse.data

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import com.nitinindore99.chargepulse.domain.BatteryMath
import com.nitinindore99.chargepulse.domain.CalibrationSettings
import com.nitinindore99.chargepulse.domain.NormalizedBatteryMetrics
import com.nitinindore99.chargepulse.domain.RawBatteryReading
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class BatteryMonitorRepository(
    context: Context,
    private val settingsRepository: SettingsRepository
) {
    private val appContext = context.applicationContext
    private val batteryManager = appContext.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
    private val powerManager = appContext.getSystemService(Context.POWER_SERVICE) as PowerManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _metrics = MutableStateFlow(NormalizedBatteryMetrics.empty())
    val metrics: StateFlow<NormalizedBatteryMetrics> = _metrics.asStateFlow()

    private val _recentPowerHistory = MutableStateFlow<List<Double>>(emptyList())
    val recentPowerHistory: StateFlow<List<Double>> = _recentPowerHistory.asStateFlow()

    @Volatile
    private var latestSettings = CalibrationSettings()

    init {
        scope.launch {
            settingsRepository.settingsFlow.collect { settings ->
                latestSettings = settings
                refreshOnce(recordHistory = false)
            }
        }
        scope.launch {
            while (isActive) {
                refreshOnce(recordHistory = true)
                delay(1000L)
            }
        }
    }

    fun refreshOnce(recordHistory: Boolean = false): NormalizedBatteryMetrics {
        val raw = readRawBattery()
        val normalized = BatteryMath.normalizeReading(raw, latestSettings)
        _metrics.value = normalized
        if (recordHistory) {
            val updated = (_recentPowerHistory.value + normalized.wattsEstimate).takeLast(60)
            _recentPowerHistory.value = updated
        }
        return normalized
    }

    fun readRawBattery(): RawBatteryReading {
        val intent: Intent? = appContext.registerReceiver(
            null,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        )

        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val levelPct = if (level >= 0 && scale > 0) {
            ((level * 100f) / scale).toInt().coerceIn(0, 100)
        } else {
            batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY).coerceIn(0, 100)
        }

        val voltageMv = intent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0
        val tempDeciC = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN)
            ?: BatteryManager.BATTERY_STATUS_UNKNOWN
        val plugged = intent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        val health = intent?.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_UNKNOWN)
            ?: BatteryManager.BATTERY_HEALTH_UNKNOWN
        val technology = intent?.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY)
        val batteryPresent = intent?.getBooleanExtra(BatteryManager.EXTRA_PRESENT, true) ?: true

        val currentNow = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
        val currentAvg = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_AVERAGE)
        val chargeCounter = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER)
            .takeIf { it != Int.MIN_VALUE && it > 0 }
        val energyCounter = batteryManager.getLongProperty(BatteryManager.BATTERY_PROPERTY_ENERGY_COUNTER)
            .takeIf { it != Long.MIN_VALUE && it > 0L }

        val cycleCount: Int? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val extraCycles = intent?.getIntExtra(BatteryManager.EXTRA_CYCLE_COUNT, -1) ?: -1
            if (extraCycles >= 0) extraCycles else null
        } else {
            null
        }

        return RawBatteryReading(
            timestampMs = System.currentTimeMillis(),
            levelPct = levelPct,
            voltageMv = voltageMv,
            temperatureDeciC = tempDeciC,
            status = status,
            plugged = plugged,
            health = health,
            rawCurrentNow = currentNow,
            rawCurrentAvg = currentAvg,
            chargeCounterUah = chargeCounter,
            cycleCount = cycleCount,
            energyCounterNwh = energyCounter,
            technology = technology,
            batteryPresent = batteryPresent,
            thermalStatusCode = powerManager.currentThermalStatus,
            isPowerSaveMode = powerManager.isPowerSaveMode
        )
    }
}

package com.nitinindore99.chargepulse.domain

import android.os.BatteryManager

enum class ChargerType(val label: String) {
    AC("AC Charger"),
    USB("USB Port"),
    WIRELESS("Wireless"),
    DOCK("Dock"),
    BATTERY("Discharging"),
    UNKNOWN("Connected (Other)")
}

enum class BatteryHealthStatus(val label: String) {
    GOOD("Good"),
    OVERHEAT("Overheat"),
    DEAD("Dead"),
    OVER_VOLTAGE("Over Voltage"),
    UNSPECIFIED_FAILURE("Failure"),
    COLD("Cold"),
    UNKNOWN("Unknown")
}

enum class CurrentUnitMode(val label: String) {
    AUTO("Auto (uA / mA)"),
    MICROAMPS("Force uA (/ 1000)"),
    MILLIAMPS("Force mA (x 1)")
}

enum class CurrentPolarityMode(val label: String) {
    AUTO("Auto (+Charge / -Drain)"),
    POSITIVE_CHARGING("Standard (+Charge)"),
    INVERTED("Inverted (-Charge)")
}

enum class AppThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark")
}

enum class StatusBarMode(val label: String) {
    CHARGING_ONLY("While Charging"),
    ALWAYS("Always On"),
    OFF("Off")
}

data class CalibrationSettings(
    val dualCellMultiplier: Boolean = false,
    val calibrationFactor: Double = 1.0,
    val unitMode: CurrentUnitMode = CurrentUnitMode.AUTO,
    val polarityMode: CurrentPolarityMode = CurrentPolarityMode.AUTO,
    val designCapacityMah: Double = 4500.0,
    val chargeLimitPct: Int = 80,
    val chargeLimitAlarmEnabled: Boolean = true,
    val highTempThresholdC: Double = 42.0,
    val highTempAlarmEnabled: Boolean = true,
    val slowChargerThresholdWatts: Double = 7.0,
    val slowChargerWarningEnabled: Boolean = true,
    val activeProfileId: Long? = null,
    val themeMode: AppThemeMode = AppThemeMode.LIGHT,
    val statusBarEnabled: Boolean = true,
    val statusBarMode: StatusBarMode = StatusBarMode.CHARGING_ONLY
)

data class RawBatteryReading(
    val timestampMs: Long,
    val levelPct: Int,
    val voltageMv: Int,
    val temperatureDeciC: Int,
    val status: Int,
    val plugged: Int,
    val health: Int,
    val rawCurrentNow: Int?,
    val rawCurrentAvg: Int?,
    val chargeCounterUah: Int?,
    val cycleCount: Int?,
    val energyCounterNwh: Long? = null,
    val technology: String? = null,
    val batteryPresent: Boolean = true,
    val thermalStatusCode: Int = 0,
    val isPowerSaveMode: Boolean = false
)

enum class DetectedUnit {
    MICROAMPS,
    MILLIAMPS,
    UNAVAILABLE
}

data class CurrentNormalizationResult(
    val normalizedCurrentMa: Double,
    val detectedUnit: DetectedUnit,
    val polarityInvertedDetected: Boolean,
    val usedAverageFallback: Boolean
)

data class NormalizedBatteryMetrics(
    val timestampMs: Long,
    val wattsEstimate: Double,
    val currentMaEstimate: Double,
    val voltageVolts: Double,
    val levelPct: Int,
    val temperatureCelsius: Double,
    val chargerType: ChargerType,
    val healthStatus: BatteryHealthStatus,
    val cycleCount: Int?,
    val isCharging: Boolean,
    val isFull: Boolean,
    val isPlugged: Boolean,
    val estimatedMinutesToTarget: Int?,
    val targetPct: Int,
    val detectedUnit: DetectedUnit,
    val polarityInvertedDetected: Boolean,
    val usedAverageFallback: Boolean,
    val rawCurrentValue: Int?,
    val dualCellApplied: Boolean,
    val calibrationFactorApplied: Double,
    val remainingChargeMah: Double? = null,
    val remainingEnergyWh: Double? = null,
    val inferredFullCapacityMah: Double? = null,
    val cRateEstimate: Double = 0.0,
    val technology: String? = null,
    val batteryPresent: Boolean = true,
    val thermalStatusCode: Int = 0,
    val isPowerSaveMode: Boolean = false
) {
    companion object {
        fun empty(targetPct: Int = 80) = NormalizedBatteryMetrics(
            timestampMs = 0L,
            wattsEstimate = 0.0,
            currentMaEstimate = 0.0,
            voltageVolts = 0.0,
            levelPct = 0,
            temperatureCelsius = 0.0,
            chargerType = ChargerType.BATTERY,
            healthStatus = BatteryHealthStatus.UNKNOWN,
            cycleCount = null,
            isCharging = false,
            isFull = false,
            isPlugged = false,
            estimatedMinutesToTarget = null,
            targetPct = targetPct,
            detectedUnit = DetectedUnit.UNAVAILABLE,
            polarityInvertedDetected = false,
            usedAverageFallback = false,
            rawCurrentValue = null,
            dualCellApplied = false,
            calibrationFactorApplied = 1.0
        )
    }
}

fun mapPluggedToChargerType(plugged: Int): ChargerType = when {
    (plugged and BatteryManager.BATTERY_PLUGGED_AC) != 0 -> ChargerType.AC
    (plugged and BatteryManager.BATTERY_PLUGGED_USB) != 0 -> ChargerType.USB
    (plugged and BatteryManager.BATTERY_PLUGGED_WIRELESS) != 0 -> ChargerType.WIRELESS
    (plugged and BatteryManager.BATTERY_PLUGGED_DOCK) != 0 -> ChargerType.DOCK
    plugged > 0 -> ChargerType.UNKNOWN
    else -> ChargerType.BATTERY
}

fun mapHealthStatus(health: Int): BatteryHealthStatus = when (health) {
    BatteryManager.BATTERY_HEALTH_GOOD -> BatteryHealthStatus.GOOD
    BatteryManager.BATTERY_HEALTH_OVERHEAT -> BatteryHealthStatus.OVERHEAT
    BatteryManager.BATTERY_HEALTH_DEAD -> BatteryHealthStatus.DEAD
    BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> BatteryHealthStatus.OVER_VOLTAGE
    BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE -> BatteryHealthStatus.UNSPECIFIED_FAILURE
    BatteryManager.BATTERY_HEALTH_COLD -> BatteryHealthStatus.COLD
    else -> BatteryHealthStatus.UNKNOWN
}

package com.nitinindore99.chargepulse.domain

import android.os.BatteryManager
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

object BatteryMath {

    private const val MIN_CALIBRATION = 0.25
    private const val MAX_CALIBRATION = 4.0

    fun normalizeReading(
        raw: RawBatteryReading,
        settings: CalibrationSettings
    ): NormalizedBatteryMetrics {
        val isPlugged = raw.plugged > 0
        val isCharging = raw.status == BatteryManager.BATTERY_STATUS_CHARGING
        val isFull = raw.status == BatteryManager.BATTERY_STATUS_FULL

        val currentResult = normalizeCurrentMa(
            rawCurrentNow = raw.rawCurrentNow,
            rawCurrentAvg = raw.rawCurrentAvg,
            status = raw.status,
            isPlugged = isPlugged,
            levelPct = raw.levelPct,
            unitMode = settings.unitMode,
            polarityMode = settings.polarityMode
        )

        val calibratedCurrentMa = currentResult.normalizedCurrentMa *
            settings.calibrationFactor.coerceIn(MIN_CALIBRATION, MAX_CALIBRATION)

        val watts = computeWatts(
            voltageMv = raw.voltageMv,
            normalizedCurrentMa = currentResult.normalizedCurrentMa,
            dualCellMultiplier = settings.dualCellMultiplier,
            calibrationFactor = settings.calibrationFactor
        )

        val etaMinutes = if (isCharging && raw.levelPct < settings.chargeLimitPct) {
            estimateMinutesToTarget(
                currentPct = raw.levelPct,
                targetPct = settings.chargeLimitPct,
                chargeCounterUah = raw.chargeCounterUah,
                normalizedCurrentMa = calibratedCurrentMa,
                designCapacityMah = settings.designCapacityMah
            )
        } else {
            null
        }

        val voltageVolts = raw.voltageMv.coerceAtLeast(0) / 1000.0
        val levelPct = raw.levelPct.coerceIn(0, 100)
        val remainingChargeMah = raw.chargeCounterUah?.takeIf { it > 0 }?.let { it / 1000.0 }
        val remainingEnergyWh = raw.energyCounterNwh?.takeIf { it > 0L }?.let { it / 1_000_000_000.0 }
            ?: remainingChargeMah?.let { mah ->
                if (voltageVolts > 0.0) (mah * voltageVolts) / 1000.0 else null
            }
        val inferredFullCapacityMah = if (remainingChargeMah != null && levelPct in 10..99) {
            (remainingChargeMah / (levelPct / 100.0)).coerceIn(1500.0, 12000.0)
        } else {
            null
        }
        val cRate = if (settings.designCapacityMah > 0.0) {
            abs(calibratedCurrentMa) / settings.designCapacityMah
        } else {
            0.0
        }

        return NormalizedBatteryMetrics(
            timestampMs = raw.timestampMs,
            wattsEstimate = watts,
            currentMaEstimate = calibratedCurrentMa,
            voltageVolts = voltageVolts,
            levelPct = levelPct,
            temperatureCelsius = raw.temperatureDeciC / 10.0,
            chargerType = mapPluggedToChargerType(raw.plugged),
            healthStatus = mapHealthStatus(raw.health),
            cycleCount = raw.cycleCount?.takeIf { it >= 0 },
            isCharging = isCharging,
            isFull = isFull,
            isPlugged = isPlugged,
            estimatedMinutesToTarget = etaMinutes,
            targetPct = settings.chargeLimitPct,
            detectedUnit = currentResult.detectedUnit,
            polarityInvertedDetected = currentResult.polarityInvertedDetected,
            usedAverageFallback = currentResult.usedAverageFallback,
            rawCurrentValue = if (currentResult.usedAverageFallback) raw.rawCurrentAvg else raw.rawCurrentNow,
            dualCellApplied = settings.dualCellMultiplier,
            calibrationFactorApplied = settings.calibrationFactor.coerceIn(MIN_CALIBRATION, MAX_CALIBRATION),
            remainingChargeMah = remainingChargeMah,
            remainingEnergyWh = remainingEnergyWh,
            inferredFullCapacityMah = inferredFullCapacityMah,
            cRateEstimate = cRate,
            technology = raw.technology?.takeIf { it.isNotBlank() },
            batteryPresent = raw.batteryPresent,
            thermalStatusCode = raw.thermalStatusCode,
            isPowerSaveMode = raw.isPowerSaveMode
        )
    }

    fun normalizeCurrentMa(
        rawCurrentNow: Int?,
        rawCurrentAvg: Int?,
        status: Int,
        isPlugged: Boolean,
        levelPct: Int,
        unitMode: CurrentUnitMode,
        polarityMode: CurrentPolarityMode
    ): CurrentNormalizationResult {
        val validNow = rawCurrentNow?.takeIf { it != Int.MIN_VALUE && it != 0 }
        val validAvg = rawCurrentAvg?.takeIf { it != Int.MIN_VALUE && it != 0 }

        val usedAverageFallback: Boolean
        val selectedRaw: Int? = when {
            validNow != null -> {
                usedAverageFallback = false
                validNow
            }
            validAvg != null -> {
                usedAverageFallback = true
                validAvg
            }
            rawCurrentNow != null && rawCurrentNow != Int.MIN_VALUE -> {
                usedAverageFallback = false
                rawCurrentNow
            }
            else -> {
                usedAverageFallback = false
                null
            }
        }

        if (selectedRaw == null) {
            return CurrentNormalizationResult(
                normalizedCurrentMa = 0.0,
                detectedUnit = DetectedUnit.UNAVAILABLE,
                polarityInvertedDetected = false,
                usedAverageFallback = false
            )
        }

        val absRaw = abs(selectedRaw.toLong())
        val detectedUnit: DetectedUnit
        val magnitudeMa: Double

        when (unitMode) {
            CurrentUnitMode.MICROAMPS -> {
                detectedUnit = DetectedUnit.MICROAMPS
                magnitudeMa = absRaw / 1000.0
            }
            CurrentUnitMode.MILLIAMPS -> {
                detectedUnit = DetectedUnit.MILLIAMPS
                magnitudeMa = absRaw.toDouble()
            }
            CurrentUnitMode.AUTO -> {
                val isHighNearFullMicroampTrickle = levelPct >= 98 && isPlugged && absRaw in 2000L..9999L
                if (absRaw >= 10_000L || isHighNearFullMicroampTrickle) {
                    detectedUnit = DetectedUnit.MICROAMPS
                    magnitudeMa = absRaw / 1000.0
                } else {
                    detectedUnit = DetectedUnit.MILLIAMPS
                    magnitudeMa = absRaw.toDouble()
                }
            }
        }

        if (magnitudeMa == 0.0) {
            return CurrentNormalizationResult(
                normalizedCurrentMa = 0.0,
                detectedUnit = detectedUnit,
                polarityInvertedDetected = false,
                usedAverageFallback = usedAverageFallback
            )
        }

        val rawIsPositive = selectedRaw > 0
        var invertedDetected = false

        val signedMa: Double = when (polarityMode) {
            CurrentPolarityMode.POSITIVE_CHARGING -> {
                if (rawIsPositive) magnitudeMa else -magnitudeMa
            }
            CurrentPolarityMode.INVERTED -> {
                if (rawIsPositive) -magnitudeMa else magnitudeMa
            }
            CurrentPolarityMode.AUTO -> {
                when {
                    status == BatteryManager.BATTERY_STATUS_CHARGING ||
                        (isPlugged && status == BatteryManager.BATTERY_STATUS_FULL) -> {
                        if (!rawIsPositive) invertedDetected = true
                        magnitudeMa
                    }
                    status == BatteryManager.BATTERY_STATUS_DISCHARGING || !isPlugged -> {
                        if (rawIsPositive) invertedDetected = true
                        -magnitudeMa
                    }
                    else -> {
                        if (rawIsPositive) magnitudeMa else -magnitudeMa
                    }
                }
            }
        }

        return CurrentNormalizationResult(
            normalizedCurrentMa = signedMa,
            detectedUnit = detectedUnit,
            polarityInvertedDetected = invertedDetected,
            usedAverageFallback = usedAverageFallback
        )
    }

    fun computeWatts(
        voltageMv: Int,
        normalizedCurrentMa: Double,
        dualCellMultiplier: Boolean,
        calibrationFactor: Double
    ): Double {
        if (voltageMv <= 0 || normalizedCurrentMa == 0.0) return 0.0
        val voltageV = voltageMv / 1000.0
        val currentA = normalizedCurrentMa / 1000.0
        val dualFactor = if (dualCellMultiplier) 2.0 else 1.0
        val clampedCalibration = calibrationFactor.coerceIn(MIN_CALIBRATION, MAX_CALIBRATION)
        return voltageV * currentA * dualFactor * clampedCalibration
    }

    fun estimateMinutesToTarget(
        currentPct: Int,
        targetPct: Int,
        chargeCounterUah: Int?,
        normalizedCurrentMa: Double,
        designCapacityMah: Double
    ): Int? {
        if (currentPct >= targetPct) return 0
        if (normalizedCurrentMa < 50.0) return null

        val inferredTotalMah = if (chargeCounterUah != null && chargeCounterUah > 0 && currentPct in 10..99) {
            ((chargeCounterUah / 1000.0) / (currentPct / 100.0)).coerceIn(1500.0, 12000.0)
        } else {
            designCapacityMah.coerceIn(1500.0, 12000.0)
        }

        val pctDelta = (targetPct - currentPct) / 100.0
        val mahNeeded = inferredTotalMah * pctDelta
        val taperMultiplier = if (targetPct > 80) 1.15 else 1.0
        val hours = (mahNeeded / normalizedCurrentMa) * taperMultiplier
        val minutes = (hours * 60.0).roundToInt()
        return minutes.coerceIn(1, 999)
    }

    fun formatWatts(watts: Double): String {
        val absW = abs(watts)
        val sign = if (watts < -0.05) "-" else ""
        return when {
            absW >= 100.0 -> String.format(Locale.UK, "%s%.0f", sign, absW)
            absW >= 10.0 -> String.format(Locale.UK, "%s%.1f", sign, absW)
            else -> String.format(Locale.UK, "%s%.2f", sign, absW)
        }
    }

    fun formatMilliamps(ma: Double): String {
        val rounded = ma.roundToInt()
        return if (rounded > 0) "+%,d mA".format(Locale.UK, rounded)
        else "%,d mA".format(Locale.UK, rounded)
    }

    fun formatVolts(volts: Double): String = String.format(Locale.UK, "%.2f V", volts)

    fun formatTemp(celsius: Double): String = String.format(Locale.UK, "%.1f \u00B0C", celsius)
}

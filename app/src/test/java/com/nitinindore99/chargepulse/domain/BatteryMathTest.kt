package com.nitinindore99.chargepulse.domain

import android.os.BatteryManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BatteryMathTest {

    @Test
    fun `normalizes standard microamp charging current and computes watts`() {
        val raw = RawBatteryReading(
            timestampMs = 1_000L,
            levelPct = 42,
            voltageMv = 4350,
            temperatureDeciC = 342,
            status = BatteryManager.BATTERY_STATUS_CHARGING,
            plugged = BatteryManager.BATTERY_PLUGGED_AC,
            health = BatteryManager.BATTERY_HEALTH_GOOD,
            rawCurrentNow = 3_200_000,
            rawCurrentAvg = 3_100_000,
            chargeCounterUah = 2_100_000,
            cycleCount = 85
        )
        val result = BatteryMath.normalizeReading(raw, CalibrationSettings())

        assertEquals(DetectedUnit.MICROAMPS, result.detectedUnit)
        assertFalse(result.polarityInvertedDetected)
        assertEquals(3200.0, result.currentMaEstimate, 0.01)
        assertEquals(4.35, result.voltageVolts, 0.001)
        // 4.35 V * 3.2 A = 13.92 W
        assertEquals(13.92, result.wattsEstimate, 0.01)
        assertEquals(85, result.cycleCount)
        assertEquals(ChargerType.AC, result.chargerType)
    }

    @Test
    fun `inverts negative charging current automatically on inverted OEM kernels`() {
        val raw = RawBatteryReading(
            timestampMs = 1_000L,
            levelPct = 50,
            voltageMv = 4200,
            temperatureDeciC = 310,
            status = BatteryManager.BATTERY_STATUS_CHARGING,
            plugged = BatteryManager.BATTERY_PLUGGED_USB,
            health = BatteryManager.BATTERY_HEALTH_GOOD,
            rawCurrentNow = -1_800_000,
            rawCurrentAvg = null,
            chargeCounterUah = null,
            cycleCount = null
        )
        val result = BatteryMath.normalizeReading(raw, CalibrationSettings())

        assertTrue(result.polarityInvertedDetected)
        assertEquals(1800.0, result.currentMaEstimate, 0.01)
        assertEquals(7.56, result.wattsEstimate, 0.01)
    }

    @Test
    fun `handles OEMs reporting direct milliamps instead of microamps`() {
        val res = BatteryMath.normalizeCurrentMa(
            rawCurrentNow = 1950,
            rawCurrentAvg = null,
            status = BatteryManager.BATTERY_STATUS_CHARGING,
            isPlugged = true,
            levelPct = 40,
            unitMode = CurrentUnitMode.AUTO,
            polarityMode = CurrentPolarityMode.AUTO
        )

        assertEquals(DetectedUnit.MILLIAMPS, res.detectedUnit)
        assertEquals(1950.0, res.normalizedCurrentMa, 0.01)
    }

    @Test
    fun `treats small readings near 99 percent full as microamp trickle`() {
        val res = BatteryMath.normalizeCurrentMa(
            rawCurrentNow = 5000,
            rawCurrentAvg = null,
            status = BatteryManager.BATTERY_STATUS_CHARGING,
            isPlugged = true,
            levelPct = 99,
            unitMode = CurrentUnitMode.AUTO,
            polarityMode = CurrentPolarityMode.AUTO
        )

        assertEquals(DetectedUnit.MICROAMPS, res.detectedUnit)
        assertEquals(5.0, res.normalizedCurrentMa, 0.01)
    }

    @Test
    fun `applies dual-cell x2 and calibration factor accurately`() {
        val watts = BatteryMath.computeWatts(
            voltageMv = 4400,
            normalizedCurrentMa = 4000.0,
            dualCellMultiplier = true,
            calibrationFactor = 1.10
        )
        // 4.4 V * 4.0 A * 2 * 1.10 = 38.72 W
        assertEquals(38.72, watts, 0.01)
    }

    @Test
    fun `falls back to current average when instantaneous current is Int MIN_VALUE`() {
        val res = BatteryMath.normalizeCurrentMa(
            rawCurrentNow = Int.MIN_VALUE,
            rawCurrentAvg = -450_000,
            status = BatteryManager.BATTERY_STATUS_DISCHARGING,
            isPlugged = false,
            levelPct = 60,
            unitMode = CurrentUnitMode.AUTO,
            polarityMode = CurrentPolarityMode.AUTO
        )

        assertTrue(res.usedAverageFallback)
        assertEquals(-450.0, res.normalizedCurrentMa, 0.01)
    }

    @Test
    fun `estimates minutes to target percentage`() {
        val eta = BatteryMath.estimateMinutesToTarget(
            currentPct = 50,
            targetPct = 80,
            chargeCounterUah = 2_500_000, // implies 5000 mAh total
            normalizedCurrentMa = 3000.0, // 3000 mA -> needs 1500 mAh -> 0.5 hr = 30 min
            designCapacityMah = 4500.0
        )
        assertEquals(30, eta)

        val etaDone = BatteryMath.estimateMinutesToTarget(
            currentPct = 80,
            targetPct = 80,
            chargeCounterUah = 4_000_000,
            normalizedCurrentMa = 2000.0,
            designCapacityMah = 4500.0
        )
        assertEquals(0, etaDone)

        val etaNotCharging = BatteryMath.estimateMinutesToTarget(
            currentPct = 50,
            targetPct = 80,
            chargeCounterUah = 2_500_000,
            normalizedCurrentMa = -400.0,
            designCapacityMah = 4500.0
        )
        assertNull(etaNotCharging)
    }

    @Test
    fun `chooses appropriate analog dial scale range`() {
        assertEquals(15.0, com.nitinindore99.chargepulse.ui.meter.MeterScaleMath.chooseDialScaleWatts(8.5), 0.01)
        assertEquals(30.0, com.nitinindore99.chargepulse.ui.meter.MeterScaleMath.chooseDialScaleWatts(24.0), 0.01)
        assertEquals(60.0, com.nitinindore99.chargepulse.ui.meter.MeterScaleMath.chooseDialScaleWatts(45.0), 0.01)
        assertEquals(120.0, com.nitinindore99.chargepulse.ui.meter.MeterScaleMath.chooseDialScaleWatts(95.0), 0.01)
    }
}

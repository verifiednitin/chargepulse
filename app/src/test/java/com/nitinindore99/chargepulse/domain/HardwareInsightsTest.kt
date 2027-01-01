package com.nitinindore99.chargepulse.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HardwareInsightsTest {

    @Test
    fun `classifies AC charger wattage into accurate protocol tiers`() {
        val fastPd = HardwareInsights.classifyPowerTier(
            chargerType = ChargerType.AC,
            wattsEstimate = 18.2,
            isCharging = true,
            isPlugged = true,
            isFull = false
        )
        assertEquals("Fast (QC / PD 18W)", fastPd.title)

        val rapid = HardwareInsights.classifyPowerTier(
            chargerType = ChargerType.AC,
            wattsEstimate = 27.5,
            isCharging = true,
            isPlugged = true,
            isFull = false
        )
        assertEquals("Rapid (PD / PPS)", rapid.title)

        val superFast = HardwareInsights.classifyPowerTier(
            chargerType = ChargerType.AC,
            wattsEstimate = 45.0,
            isCharging = true,
            isPlugged = true,
            isFull = false
        )
        assertEquals("Super Fast / High-W", superFast.title)
    }

    @Test
    fun `classifies voltage bands thermal status and dual cell OEM hint`() {
        assertEquals("High-V CV Band", HardwareInsights.classifyVoltageBand(4.25))
        assertEquals("Nominal Band", HardwareInsights.classifyVoltageBand(3.85))
        assertEquals("Dual-Cell Pack", HardwareInsights.classifyVoltageBand(8.50))

        assertEquals("Nominal", HardwareInsights.thermalStatusLabel(0))
        assertEquals("Moderate Throttle", HardwareInsights.thermalStatusLabel(2))

        assertTrue(
            HardwareInsights.shouldShowDualCellOemHint(
                manufacturer = "realme",
                dualCellEnabled = false,
                isCharging = true,
                wattsEstimate = 14.4,
                voltageVolts = 4.25
            )
        )
        assertFalse(
            HardwareInsights.shouldShowDualCellOemHint(
                manufacturer = "realme",
                dualCellEnabled = true,
                isCharging = true,
                wattsEstimate = 28.8,
                voltageVolts = 4.25
            )
        )
    }

    @Test
    fun `battery math computes remaining mAh Wh inferred full capacity and C-rate`() {
        val raw = RawBatteryReading(
            timestampMs = 1_000L,
            levelPct = 50,
            voltageMv = 4000,
            temperatureDeciC = 320,
            status = android.os.BatteryManager.BATTERY_STATUS_CHARGING,
            plugged = android.os.BatteryManager.BATTERY_PLUGGED_AC,
            health = android.os.BatteryManager.BATTERY_HEALTH_GOOD,
            rawCurrentNow = 2_250_000,
            rawCurrentAvg = 2_200_000,
            chargeCounterUah = 2_250_000,
            cycleCount = 42,
            technology = "Li-poly",
            thermalStatusCode = 1,
            isPowerSaveMode = false
        )
        val metrics = BatteryMath.normalizeReading(raw, CalibrationSettings(designCapacityMah = 4500.0))
        assertEquals(2250.0, metrics.remainingChargeMah!!, 0.1)
        assertEquals(9.0, metrics.remainingEnergyWh!!, 0.05)
        assertEquals(4500.0, metrics.inferredFullCapacityMah!!, 0.1)
        assertEquals(0.5, metrics.cRateEstimate, 0.01)
        assertEquals("Li-poly", metrics.technology)
        assertEquals(1, metrics.thermalStatusCode)
    }
}

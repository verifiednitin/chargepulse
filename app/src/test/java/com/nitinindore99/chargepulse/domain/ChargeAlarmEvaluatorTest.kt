package com.nitinindore99.chargepulse.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChargeAlarmEvaluatorTest {

    private fun sampleMetrics(
        levelPct: Int = 50,
        tempC: Double = 34.0,
        watts: Double = 20.0,
        isCharging: Boolean = true,
        isPlugged: Boolean = true
    ) = NormalizedBatteryMetrics.empty().copy(
        timestampMs = 100_000L,
        levelPct = levelPct,
        temperatureCelsius = tempC,
        wattsEstimate = watts,
        isCharging = isCharging,
        isPlugged = isPlugged
    )

    @Test
    fun `rings charge limit alarm at 80 percent until unplugged`() {
        val settings = CalibrationSettings(chargeLimitPct = 80, chargeLimitAlarmEnabled = true)
        val at80 = ChargeAlarmEvaluator.evaluate(
            metrics = sampleMetrics(levelPct = 80),
            settings = settings,
            prevState = AlarmEvaluationState(),
            nowMs = 100_000L
        )
        assertTrue(at80.shouldRingChargeLimitAlarm)

        // Unplug resets alarm
        val unplugged = ChargeAlarmEvaluator.evaluate(
            metrics = sampleMetrics(levelPct = 80, isCharging = false, isPlugged = false),
            settings = settings,
            prevState = at80.nextState,
            nowMs = 101_000L
        )
        assertFalse(unplugged.shouldRingChargeLimitAlarm)
        assertFalse(unplugged.nextState.chargeLimitSilencedForPlugSession)
    }

    @Test
    fun `high temperature alarm uses hysteresis before clearing`() {
        val settings = CalibrationSettings(highTempThresholdC = 42.0, highTempAlarmEnabled = true)
        val hot = ChargeAlarmEvaluator.evaluate(
            metrics = sampleMetrics(tempC = 42.5),
            settings = settings,
            prevState = AlarmEvaluationState(),
            nowMs = 100_000L
        )
        assertTrue(hot.shouldRingHighTempAlarm)

        // 41.2 C is within 1.5 C hysteresis band -> stays triggered
        val stillWarm = ChargeAlarmEvaluator.evaluate(
            metrics = sampleMetrics(tempC = 41.2),
            settings = settings,
            prevState = hot.nextState,
            nowMs = 101_000L
        )
        assertTrue(stillWarm.shouldRingHighTempAlarm)

        // 40.4 C <= 40.5 C -> clears
        val cooled = ChargeAlarmEvaluator.evaluate(
            metrics = sampleMetrics(tempC = 40.4),
            settings = settings,
            prevState = stillWarm.nextState,
            nowMs = 102_000L
        )
        assertFalse(cooled.shouldRingHighTempAlarm)
    }

    @Test
    fun `slow charger warning suppresses during warmup and above 85 percent CV taper`() {
        val settings = CalibrationSettings(slowChargerThresholdWatts = 7.0, slowChargerWarningEnabled = true)
        val firstTick = ChargeAlarmEvaluator.evaluate(
            metrics = sampleMetrics(levelPct = 40, watts = 3.5),
            settings = settings,
            prevState = AlarmEvaluationState(),
            nowMs = 10_000L
        )
        assertFalse(firstTick.showSlowChargerWarning)

        val afterWarmup = ChargeAlarmEvaluator.evaluate(
            metrics = sampleMetrics(levelPct = 40, watts = 3.5),
            settings = settings,
            prevState = firstTick.nextState,
            nowMs = 35_000L
        )
        assertTrue(afterWarmup.showSlowChargerWarning)

        val nearFullTaper = ChargeAlarmEvaluator.evaluate(
            metrics = sampleMetrics(levelPct = 90, watts = 3.5),
            settings = settings,
            prevState = afterWarmup.nextState,
            nowMs = 40_000L
        )
        assertFalse(nearFullTaper.showSlowChargerWarning)
    }
}

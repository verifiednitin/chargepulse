package com.nitinindore99.chargepulse.domain

data class AlarmEvaluationState(
    val chargeLimitTriggered: Boolean = false,
    val chargeLimitSilencedForPlugSession: Boolean = false,
    val highTempTriggered: Boolean = false,
    val highTempSilencedForPlugSession: Boolean = false,
    val slowChargerWarningActive: Boolean = false,
    val pluggedSinceMs: Long? = null
)

data class ActiveAlerts(
    val shouldRingChargeLimitAlarm: Boolean,
    val shouldRingHighTempAlarm: Boolean,
    val showSlowChargerWarning: Boolean,
    val nextState: AlarmEvaluationState
)

object ChargeAlarmEvaluator {

    private const val TEMP_HYSTERESIS_C = 1.5
    private const val SLOW_CHARGER_WARMUP_MS = 20_000L
    private const val SLOW_CHARGER_MAX_SOC_PCT = 85

    fun evaluate(
        metrics: NormalizedBatteryMetrics,
        settings: CalibrationSettings,
        prevState: AlarmEvaluationState,
        nowMs: Long
    ): ActiveAlerts {
        if (!metrics.isPlugged) {
            // Unplugged: reset plug-session silences and limit alarm immediately
            val nextHighTemp = if (settings.highTempAlarmEnabled &&
                metrics.temperatureCelsius >= settings.highTempThresholdC
            ) {
                true
            } else if (metrics.temperatureCelsius <= settings.highTempThresholdC - TEMP_HYSTERESIS_C) {
                false
            } else {
                prevState.highTempTriggered && settings.highTempAlarmEnabled
            }

            val silencedHighTemp = if (!nextHighTemp) false else prevState.highTempSilencedForPlugSession
            return ActiveAlerts(
                shouldRingChargeLimitAlarm = false,
                shouldRingHighTempAlarm = nextHighTemp && !silencedHighTemp,
                showSlowChargerWarning = false,
                nextState = AlarmEvaluationState(
                    chargeLimitTriggered = false,
                    chargeLimitSilencedForPlugSession = false,
                    highTempTriggered = nextHighTemp,
                    highTempSilencedForPlugSession = silencedHighTemp,
                    slowChargerWarningActive = false,
                    pluggedSinceMs = null
                )
            )
        }

        val pluggedSince = prevState.pluggedSinceMs ?: nowMs

        // 1. Charge-limit alarm (rings until unplugged or silenced for this plug session)
        val limitHit = settings.chargeLimitAlarmEnabled && metrics.levelPct >= settings.chargeLimitPct
        val shouldRingLimit = limitHit && !prevState.chargeLimitSilencedForPlugSession

        // 2. High-temp alarm with 1.5 C hysteresis
        val tempTriggered = when {
            !settings.highTempAlarmEnabled -> false
            metrics.temperatureCelsius >= settings.highTempThresholdC -> true
            metrics.temperatureCelsius <= settings.highTempThresholdC - TEMP_HYSTERESIS_C -> false
            else -> prevState.highTempTriggered
        }
        val tempSilenced = if (!tempTriggered) false else prevState.highTempSilencedForPlugSession
        val shouldRingTemp = tempTriggered && !tempSilenced

        // 3. Slow-charger warning (only after 20s warmup and below 85% SoC where CC fast charge applies)
        val warmedUp = (nowMs - pluggedSince) >= SLOW_CHARGER_WARMUP_MS
        val slowCharger = settings.slowChargerWarningEnabled &&
            metrics.isCharging &&
            warmedUp &&
            metrics.levelPct < SLOW_CHARGER_MAX_SOC_PCT &&
            metrics.wattsEstimate in 0.1..<settings.slowChargerThresholdWatts

        return ActiveAlerts(
            shouldRingChargeLimitAlarm = shouldRingLimit,
            shouldRingHighTempAlarm = shouldRingTemp,
            showSlowChargerWarning = slowCharger,
            nextState = prevState.copy(
                chargeLimitTriggered = limitHit,
                highTempTriggered = tempTriggered,
                highTempSilencedForPlugSession = tempSilenced,
                slowChargerWarningActive = slowCharger,
                pluggedSinceMs = pluggedSince
            )
        )
    }
}

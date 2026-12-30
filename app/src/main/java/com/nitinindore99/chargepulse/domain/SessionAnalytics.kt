package com.nitinindore99.chargepulse.domain

import com.nitinindore99.chargepulse.data.db.ChargeSampleEntity
import com.nitinindore99.chargepulse.data.db.ChargeSessionEntity
import kotlin.math.abs

data class EnergyDelta(
    val mahAdded: Double,
    val whAdded: Double
)

data class SessionSpeedGains(
    val sessionId: Long,
    val startPct: Int,
    val endPct: Int,
    val pctGainedIn1Min: Double?,
    val pctGainedIn10Min: Double?
)

data class SpeedComparisonResult(
    val rangeLabel: String,
    val recent1MinGainPct: Double?,
    val past1MinGainPct: Double?,
    val recent10MinGainPct: Double?,
    val past10MinGainPct: Double?,
    val pastPeriodLabel: String
)

enum class HistoryRange(val label: String, val days: Long) {
    WEEK("WEEK", 7L),
    MONTH("MONTH", 30L)
}

object SessionAnalytics {

    private const val MAX_STEP_MS = 60_000L
    private const val ONE_MIN_MS = 60_000L
    private const val TEN_MIN_MS = 600_000L

    fun integrateEnergyDelta(
        prevTimestampMs: Long,
        currTimestampMs: Long,
        prevWatts: Double,
        currWatts: Double,
        prevCurrentMa: Double,
        currCurrentMa: Double
    ): EnergyDelta {
        val rawDtMs = currTimestampMs - prevTimestampMs
        if (rawDtMs <= 0L) return EnergyDelta(0.0, 0.0)
        val dtMs = rawDtMs.coerceAtMost(MAX_STEP_MS)
        val dtHours = dtMs / 3_600_000.0

        val avgMa = ((prevCurrentMa + currCurrentMa) / 2.0).coerceAtLeast(0.0)
        val avgW = ((prevWatts + currWatts) / 2.0).coerceAtLeast(0.0)

        return EnergyDelta(
            mahAdded = avgMa * dtHours,
            whAdded = avgW * dtHours
        )
    }

    fun computeSessionSpeedGains(
        sessionId: Long,
        samples: List<ChargeSampleEntity>
    ): SessionSpeedGains? {
        if (samples.size < 2) return null
        val sorted = samples.sortedBy { it.timestampMs }
        val first = sorted.first()
        val last = sorted.last()
        val durationMs = last.timestampMs - first.timestampMs
        if (durationMs < ONE_MIN_MS) return null

        val gain1m = interpolatePctAtOffset(sorted, first.timestampMs + ONE_MIN_MS)
            ?.let { (it - first.levelPct).coerceAtLeast(0.0) }

        val gain10m = if (durationMs >= TEN_MIN_MS) {
            interpolatePctAtOffset(sorted, first.timestampMs + TEN_MIN_MS)
                ?.let { (it - first.levelPct).coerceAtLeast(0.0) }
        } else {
            null
        }

        return SessionSpeedGains(
            sessionId = sessionId,
            startPct = first.levelPct,
            endPct = last.levelPct,
            pctGainedIn1Min = gain1m,
            pctGainedIn10Min = gain10m
        )
    }

    private fun interpolatePctAtOffset(
        sortedSamples: List<ChargeSampleEntity>,
        targetTimeMs: Long
    ): Double? {
        val first = sortedSamples.first()
        val last = sortedSamples.last()
        if (targetTimeMs < first.timestampMs || targetTimeMs > last.timestampMs) return null

        for (i in 1 until sortedSamples.size) {
            val prev = sortedSamples[i - 1]
            val curr = sortedSamples[i]
            if (curr.timestampMs >= targetTimeMs) {
                val span = (curr.timestampMs - prev.timestampMs).toDouble()
                if (span <= 0.0) return curr.levelPct.toDouble()
                val frac = (targetTimeMs - prev.timestampMs) / span
                return prev.levelPct + (curr.levelPct - prev.levelPct) * frac
            }
        }
        return last.levelPct.toDouble()
    }

    /**
     * Compares latest qualifying session against historical sessions (~14-45 days ago,
     * falling back to >7 days ago if older history is short) ONLY when starting battery %
     * falls within the same +/- 10% SOC window.
     */
    fun compareSpeedAcrossSimilarRanges(
        sessions: List<ChargeSessionEntity>,
        samplesBySessionId: Map<Long, List<ChargeSampleEntity>>,
        nowMs: Long
    ): SpeedComparisonResult? {
        val completedOrLong = sessions
            .filter { !it.isActive || (nowMs - it.startTimeMs) >= ONE_MIN_MS }
            .sortedByDescending { it.startTimeMs }

        for (recent in completedOrLong) {
            val recentSamples = samplesBySessionId[recent.id].orEmpty()
            val recentGains = computeSessionSpeedGains(recent.id, recentSamples) ?: continue

            val minMatchPct = (recent.startPct - 10).coerceAtLeast(0)
            val maxMatchPct = (recent.startPct + 10).coerceAtMost(100)

            val oneMonthCandidates = completedOrLong.filter { candidate ->
                candidate.id != recent.id &&
                    (nowMs - candidate.startTimeMs) in (14L * 86_400_000L)..(45L * 86_400_000L) &&
                    abs(candidate.startPct - recent.startPct) <= 10
            }

            val fallbackOlderCandidates = if (oneMonthCandidates.isEmpty()) {
                completedOrLong.filter { candidate ->
                    candidate.id != recent.id &&
                        (recent.startTimeMs - candidate.startTimeMs) >= (7L * 86_400_000L) &&
                        abs(candidate.startPct - recent.startPct) <= 10
                }
            } else {
                emptyList()
            }

            val pastPool = oneMonthCandidates.ifEmpty { fallbackOlderCandidates }
            if (pastPool.isEmpty()) {
                return SpeedComparisonResult(
                    rangeLabel = "$minMatchPct%–$maxMatchPct% start range",
                    recent1MinGainPct = recentGains.pctGainedIn1Min,
                    past1MinGainPct = null,
                    recent10MinGainPct = recentGains.pctGainedIn10Min,
                    past10MinGainPct = null,
                    pastPeriodLabel = "Awaiting >= 14d match"
                )
            }

            val pastGainsList = pastPool.mapNotNull { candidate ->
                computeSessionSpeedGains(
                    candidate.id,
                    samplesBySessionId[candidate.id].orEmpty()
                )
            }
            if (pastGainsList.isEmpty()) continue

            val past1m = pastGainsList.mapNotNull { it.pctGainedIn1Min }
                .takeIf { it.isNotEmpty() }?.average()
            val past10m = pastGainsList.mapNotNull { it.pctGainedIn10Min }
                .takeIf { it.isNotEmpty() }?.average()

            val periodLabel = if (oneMonthCandidates.isNotEmpty()) "~1 month ago" else "7–13 days ago"

            return SpeedComparisonResult(
                rangeLabel = "$minMatchPct%–$maxMatchPct% start range",
                recent1MinGainPct = recentGains.pctGainedIn1Min,
                past1MinGainPct = past1m,
                recent10MinGainPct = recentGains.pctGainedIn10Min,
                past10MinGainPct = past10m,
                pastPeriodLabel = periodLabel
            )
        }

        return null
    }
}

package com.nitinindore99.chargepulse.domain

import com.nitinindore99.chargepulse.data.db.ChargeSessionEntity
import com.nitinindore99.chargepulse.data.db.ChargerProfileEntity
import com.nitinindore99.chargepulse.data.db.IdleDrainEntity

data class RankedChargerProfile(
    val profile: ChargerProfileEntity,
    val sessionCount: Int,
    val avgWatts: Double,
    val peakWatts: Double,
    val avgMaxTempCelsius: Double
)

data class CapacityEstimatePoint(
    val sessionId: Long,
    val timestampMs: Long,
    val estimatedFullMah: Double,
    val healthPct: Double
)

data class CapacityHealthReport(
    val isUnlocked: Boolean,
    val qualifyingSessionsCount: Int,
    val requiredSessionsCount: Int,
    val designCapacityMah: Double,
    val latestEstimatedMah: Double?,
    val averageEstimatedMah: Double?,
    val estimatedHealthPct: Double?,
    val trendDeltaMah: Double?,
    val points: List<CapacityEstimatePoint>
)

data class IdleDrainSummary(
    val entryCount: Int,
    val latestDropPerHourPct: Double?,
    val averageDropPerHourPct: Double?,
    val averageEstimatedMa: Double?,
    val recentEntries: List<IdleDrainEntity>
)

object HealthAndProfileAnalytics {

    const val MIN_QUALIFYING_SESSIONS = 5
    const val MIN_QUALIFYING_SOC_SPAN_PCT = 40

    fun rankChargerProfiles(
        profiles: List<ChargerProfileEntity>,
        sessions: List<ChargeSessionEntity>
    ): List<RankedChargerProfile> {
        val sessionsByProfile = sessions.filter { it.profileId != null }.groupBy { it.profileId!! }
        return profiles.map { profile ->
            val matched = sessionsByProfile[profile.id].orEmpty()
            if (matched.isEmpty()) {
                RankedChargerProfile(
                    profile = profile,
                    sessionCount = 0,
                    avgWatts = 0.0,
                    peakWatts = 0.0,
                    avgMaxTempCelsius = 0.0
                )
            } else {
                RankedChargerProfile(
                    profile = profile,
                    sessionCount = matched.size,
                    avgWatts = matched.map { it.avgWatts }.average(),
                    peakWatts = matched.maxOf { it.peakWatts },
                    avgMaxTempCelsius = matched.map { it.maxTempCelsius }.average()
                )
            }
        }.sortedWith(
            compareByDescending<RankedChargerProfile> { it.sessionCount > 0 }
                .thenByDescending { it.avgWatts }
                .thenByDescending { it.peakWatts }
                .thenBy { it.profile.name.lowercase() }
        )
    }

    fun computeCapacityHealthReport(
        sessions: List<ChargeSessionEntity>,
        designCapacityMah: Double
    ): CapacityHealthReport {
        val safeDesign = designCapacityMah.coerceIn(1500.0, 12000.0)

        val qualifying = sessions
            .filter {
                !it.isActive &&
                    (it.endPct - it.startPct) >= MIN_QUALIFYING_SOC_SPAN_PCT &&
                    it.mahAdded > 100.0
            }
            .sortedBy { it.startTimeMs }

        val points = qualifying.mapNotNull { s ->
            val spanPct = (s.endPct - s.startPct).toDouble()
            if (spanPct <= 0.0) return@mapNotNull null
            val fullEst = (s.mahAdded / (spanPct / 100.0))
            if (fullEst < safeDesign * 0.4 || fullEst > safeDesign * 1.35) {
                return@mapNotNull null
            }
            CapacityEstimatePoint(
                sessionId = s.id,
                timestampMs = s.startTimeMs,
                estimatedFullMah = fullEst,
                healthPct = (fullEst / safeDesign) * 100.0
            )
        }

        val unlocked = points.size >= MIN_QUALIFYING_SESSIONS
        if (!unlocked) {
            return CapacityHealthReport(
                isUnlocked = false,
                qualifyingSessionsCount = points.size,
                requiredSessionsCount = MIN_QUALIFYING_SESSIONS,
                designCapacityMah = safeDesign,
                latestEstimatedMah = null,
                averageEstimatedMah = null,
                estimatedHealthPct = null,
                trendDeltaMah = null,
                points = points
            )
        }

        val avgMah = points.map { it.estimatedFullMah }.average()
        val latestMah = points.last().estimatedFullMah
        val healthPct = (avgMah / safeDesign) * 100.0

        val split = points.size / 2
        val earlierAvg = points.take(split).map { it.estimatedFullMah }.average()
        val recentAvg = points.drop(split).map { it.estimatedFullMah }.average()
        val trendDelta = recentAvg - earlierAvg

        return CapacityHealthReport(
            isUnlocked = true,
            qualifyingSessionsCount = points.size,
            requiredSessionsCount = MIN_QUALIFYING_SESSIONS,
            designCapacityMah = safeDesign,
            latestEstimatedMah = latestMah,
            averageEstimatedMah = avgMah,
            estimatedHealthPct = healthPct,
            trendDeltaMah = trendDelta,
            points = points
        )
    }

    fun summarizeIdleDrain(entries: List<IdleDrainEntity>): IdleDrainSummary {
        if (entries.isEmpty()) {
            return IdleDrainSummary(
                entryCount = 0,
                latestDropPerHourPct = null,
                averageDropPerHourPct = null,
                averageEstimatedMa = null,
                recentEntries = emptyList()
            )
        }
        val sorted = entries.sortedByDescending { it.endTimeMs }
        return IdleDrainSummary(
            entryCount = sorted.size,
            latestDropPerHourPct = sorted.first().pctDropPerHour,
            averageDropPerHourPct = sorted.map { it.pctDropPerHour }.average(),
            averageEstimatedMa = sorted.map { it.estimatedDrainMa }.average(),
            recentEntries = sorted.take(10)
        )
    }
}

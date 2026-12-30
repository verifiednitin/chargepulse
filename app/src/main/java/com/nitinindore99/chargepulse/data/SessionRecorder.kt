package com.nitinindore99.chargepulse.data

import com.nitinindore99.chargepulse.data.db.ChargePulseDao
import com.nitinindore99.chargepulse.data.db.ChargeSampleEntity
import com.nitinindore99.chargepulse.data.db.ChargeSessionEntity
import com.nitinindore99.chargepulse.data.db.IdleDrainEntity
import com.nitinindore99.chargepulse.domain.NormalizedBatteryMetrics
import com.nitinindore99.chargepulse.domain.SessionAnalytics
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.math.max

class SessionRecorder(
    private val dao: ChargePulseDao,
    private val batteryMonitorRepository: BatteryMonitorRepository,
    private val settingsRepository: SettingsRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()

    private var activeSession: ChargeSessionEntity? = null
    private var lastSampleTimeMs: Long = 0L
    private var lastSampleWatts: Double = 0.0
    private var lastSampleCurrentMa: Double = 0.0
    private var lastSamplePct: Int = -1
    private var wattSum: Double = 0.0
    private var sampleCounter: Int = 0

    private var unpluggedStartMs: Long? = null
    private var unpluggedStartPct: Int = -1

    @Volatile
    private var latestActiveProfileId: Long? = null

    init {
        scope.launch {
            settingsRepository.settingsFlow.collectLatest { settings ->
                latestActiveProfileId = settings.activeProfileId
            }
        }
        scope.launch {
            restoreOrCloseStaleSession()
            batteryMonitorRepository.metrics.collectLatest { metrics ->
                if (metrics.timestampMs > 0L) {
                    processReading(metrics)
                }
            }
        }
    }

    private suspend fun restoreOrCloseStaleSession() = mutex.withLock {
        val existing = dao.getActiveSession()
        if (existing != null) {
            val current = batteryMonitorRepository.metrics.value
            if (current.isCharging || current.isPlugged) {
                activeSession = existing
                val samples = dao.getSamplesForSessionOnce(existing.id)
                val last = samples.lastOrNull()
                if (last != null) {
                    lastSampleTimeMs = last.timestampMs
                    lastSampleWatts = last.watts
                    lastSampleCurrentMa = last.currentMa
                    lastSamplePct = last.levelPct
                }
                wattSum = existing.avgWatts * max(1, samples.size)
                sampleCounter = samples.size
            } else {
                dao.updateSession(
                    existing.copy(
                        endTimeMs = System.currentTimeMillis(),
                        isActive = false
                    )
                )
            }
        }
    }

    private suspend fun processReading(metrics: NormalizedBatteryMetrics) = mutex.withLock {
        if (metrics.isCharging) {
            // Finalise any pending idle drain period
            val idleStart = unpluggedStartMs
            if (idleStart != null && unpluggedStartPct in 0..100) {
                val durationMin = (metrics.timestampMs - idleStart) / 60_000L
                val pctDrop = (unpluggedStartPct - metrics.levelPct).coerceAtLeast(0)
                if (durationMin >= 30L && pctDrop >= 1) {
                    val hours = durationMin / 60.0
                    val dropPerHr = pctDrop / hours
                    val estMa = (pctDrop / 100.0) * 4500.0 / hours
                    dao.insertIdleDrain(
                        IdleDrainEntity(
                            startTimeMs = idleStart,
                            endTimeMs = metrics.timestampMs,
                            startPct = unpluggedStartPct,
                            endPct = metrics.levelPct,
                            durationMinutes = durationMin,
                            pctDropPerHour = dropPerHr,
                            estimatedDrainMa = estMa
                        )
                    )
                }
                unpluggedStartMs = null
                unpluggedStartPct = -1
            }

            val currentSession = activeSession
            if (currentSession == null) {
                val newSession = ChargeSessionEntity(
                    startTimeMs = metrics.timestampMs,
                    endTimeMs = null,
                    startPct = metrics.levelPct,
                    endPct = metrics.levelPct,
                    estimatedMinutesAtStart = metrics.estimatedMinutesToTarget,
                    avgWatts = metrics.wattsEstimate,
                    peakWatts = metrics.wattsEstimate,
                    mahAdded = 0.0,
                    whAdded = 0.0,
                    maxTempCelsius = metrics.temperatureCelsius,
                    chargerType = metrics.chargerType.label,
                    profileId = latestActiveProfileId,
                    isActive = true
                )
                val insertedId = dao.insertSession(newSession)
                val saved = newSession.copy(id = insertedId)
                activeSession = saved
                wattSum = metrics.wattsEstimate
                sampleCounter = 1
                lastSampleTimeMs = metrics.timestampMs
                lastSampleWatts = metrics.wattsEstimate
                lastSampleCurrentMa = metrics.currentMaEstimate
                lastSamplePct = metrics.levelPct

                dao.insertSample(
                    ChargeSampleEntity(
                        sessionId = insertedId,
                        timestampMs = metrics.timestampMs,
                        levelPct = metrics.levelPct,
                        watts = metrics.wattsEstimate,
                        currentMa = metrics.currentMaEstimate,
                        voltageVolts = metrics.voltageVolts,
                        tempCelsius = metrics.temperatureCelsius
                    )
                )
            } else {
                val delta = SessionAnalytics.integrateEnergyDelta(
                    prevTimestampMs = lastSampleTimeMs,
                    currTimestampMs = metrics.timestampMs,
                    prevWatts = lastSampleWatts,
                    currWatts = metrics.wattsEstimate,
                    prevCurrentMa = lastSampleCurrentMa,
                    currCurrentMa = metrics.currentMaEstimate
                )

                wattSum += metrics.wattsEstimate
                sampleCounter += 1
                val newAvg = wattSum / sampleCounter
                val newPeak = max(currentSession.peakWatts, metrics.wattsEstimate)
                val newMaxTemp = max(currentSession.maxTempCelsius, metrics.temperatureCelsius)
                val etaStart = currentSession.estimatedMinutesAtStart ?: metrics.estimatedMinutesToTarget

                val updated = currentSession.copy(
                    endPct = metrics.levelPct,
                    estimatedMinutesAtStart = etaStart,
                    avgWatts = newAvg,
                    peakWatts = newPeak,
                    mahAdded = currentSession.mahAdded + delta.mahAdded,
                    whAdded = currentSession.whAdded + delta.whAdded,
                    maxTempCelsius = newMaxTemp,
                    chargerType = metrics.chargerType.label
                )
                activeSession = updated

                val shouldPersistSample =
                    (metrics.timestampMs - lastSampleTimeMs) >= 5000L ||
                        metrics.levelPct != lastSamplePct

                lastSampleTimeMs = metrics.timestampMs
                lastSampleWatts = metrics.wattsEstimate
                lastSampleCurrentMa = metrics.currentMaEstimate

                if (shouldPersistSample) {
                    lastSamplePct = metrics.levelPct
                    dao.updateSession(updated)
                    dao.insertSample(
                        ChargeSampleEntity(
                            sessionId = updated.id,
                            timestampMs = metrics.timestampMs,
                            levelPct = metrics.levelPct,
                            watts = metrics.wattsEstimate,
                            currentMa = metrics.currentMaEstimate,
                            voltageVolts = metrics.voltageVolts,
                            tempCelsius = metrics.temperatureCelsius
                        )
                    )
                }
            }
        } else {
            // Discharging or unplugged
            val currentSession = activeSession
            if (currentSession != null && !metrics.isPlugged) {
                val closed = currentSession.copy(
                    endTimeMs = metrics.timestampMs,
                    endPct = metrics.levelPct,
                    isActive = false
                )
                dao.updateSession(closed)
                activeSession = null
                wattSum = 0.0
                sampleCounter = 0
            }
            if (!metrics.isPlugged && unpluggedStartMs == null) {
                unpluggedStartMs = metrics.timestampMs
                unpluggedStartPct = metrics.levelPct
            }
        }
    }
}

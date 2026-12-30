package com.nitinindore99.chargepulse.domain

import com.nitinindore99.chargepulse.data.db.ChargeSampleEntity
import com.nitinindore99.chargepulse.data.db.ChargeSessionEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class SessionAnalyticsTest {

    @Test
    fun `integrates mAh and Wh accurately across step`() {
        // 30 seconds at 20 W and 4000 mA -> 20 * (30/3600) = 0.1667 Wh, 4000 * (30/3600) = 33.33 mAh
        val delta = SessionAnalytics.integrateEnergyDelta(
            prevTimestampMs = 0L,
            currTimestampMs = 30_000L,
            prevWatts = 20.0,
            currWatts = 20.0,
            prevCurrentMa = 4000.0,
            currCurrentMa = 4000.0
        )

        assertEquals(33.333, delta.mahAdded, 0.05)
        assertEquals(0.1667, delta.whAdded, 0.002)
    }

    @Test
    fun `caps integration step to 60 seconds across sleep gaps`() {
        val delta = SessionAnalytics.integrateEnergyDelta(
            prevTimestampMs = 0L,
            currTimestampMs = 600_000L, // 10 min gap
            prevWatts = 30.0,
            currWatts = 30.0,
            prevCurrentMa = 6000.0,
            currCurrentMa = 6000.0
        )
        // Capped to 60s = 1/60 hr -> 100 mAh, 0.5 Wh
        assertEquals(100.0, delta.mahAdded, 0.05)
        assertEquals(0.5, delta.whAdded, 0.005)
    }

    @Test
    fun `computes 1 min and 10 min percent gained accurately`() {
        val base = 1_000_000L
        val samples = listOf(
            ChargeSampleEntity(1, 1, base, 20, 25.0, 5000.0, 5.0, 32.0),
            ChargeSampleEntity(2, 1, base + 60_000L, 23, 25.0, 5000.0, 5.0, 33.0),
            ChargeSampleEntity(3, 1, base + 600_000L, 45, 22.0, 4400.0, 5.0, 36.0)
        )

        val gains = SessionAnalytics.computeSessionSpeedGains(1L, samples)
        assertNotNull(gains)
        assertEquals(3.0, gains!!.pctGainedIn1Min!!, 0.01)
        assertEquals(25.0, gains.pctGainedIn10Min!!, 0.01)
    }

    @Test
    fun `compares speed only against matching battery percentage range`() {
        val dayMs = 86_400_000L
        val now = 100L * dayMs

        val recent = ChargeSessionEntity(
            id = 10L,
            startTimeMs = now - 3_600_000L,
            endTimeMs = now - 1_800_000L,
            startPct = 22,
            endPct = 60,
            avgWatts = 24.0,
            peakWatts = 28.0,
            chargerType = "AC Charger",
            isActive = false
        )
        val oldMismatchHigh = ChargeSessionEntity(
            id = 11L,
            startTimeMs = now - 30L * dayMs,
            endTimeMs = now - 30L * dayMs + 1_800_000L,
            startPct = 78,
            endPct = 98,
            avgWatts = 8.0,
            peakWatts = 12.0,
            chargerType = "AC Charger",
            isActive = false
        )
        val oldMatching = ChargeSessionEntity(
            id = 12L,
            startTimeMs = now - 28L * dayMs,
            endTimeMs = now - 28L * dayMs + 1_800_000L,
            startPct = 25,
            endPct = 65,
            avgWatts = 20.0,
            peakWatts = 25.0,
            chargerType = "AC Charger",
            isActive = false
        )

        val samplesMap = mapOf(
            10L to listOf(
                ChargeSampleEntity(1, 10L, recent.startTimeMs, 22, 24.0, 4800.0, 5.0, 32.0),
                ChargeSampleEntity(2, 10L, recent.startTimeMs + 60_000L, 25, 24.0, 4800.0, 5.0, 33.0),
                ChargeSampleEntity(3, 10L, recent.startTimeMs + 600_000L, 44, 24.0, 4800.0, 5.0, 35.0)
            ),
            11L to listOf(
                ChargeSampleEntity(4, 11L, oldMismatchHigh.startTimeMs, 78, 8.0, 1800.0, 4.4, 34.0),
                ChargeSampleEntity(5, 11L, oldMismatchHigh.startTimeMs + 60_000L, 79, 8.0, 1800.0, 4.4, 34.5),
                ChargeSampleEntity(6, 11L, oldMismatchHigh.startTimeMs + 600_000L, 84, 7.0, 1500.0, 4.4, 35.0)
            ),
            12L to listOf(
                ChargeSampleEntity(7, 12L, oldMatching.startTimeMs, 25, 20.0, 4000.0, 5.0, 32.0),
                ChargeSampleEntity(8, 12L, oldMatching.startTimeMs + 60_000L, 27, 20.0, 4000.0, 5.0, 33.0),
                ChargeSampleEntity(9, 12L, oldMatching.startTimeMs + 600_000L, 42, 20.0, 4000.0, 5.0, 35.0)
            )
        )

        val result = SessionAnalytics.compareSpeedAcrossSimilarRanges(
            sessions = listOf(recent, oldMismatchHigh, oldMatching),
            samplesBySessionId = samplesMap,
            nowMs = now
        )

        assertNotNull(result)
        assertEquals(3.0, result!!.recent1MinGainPct!!, 0.01)
        assertEquals(2.0, result.past1MinGainPct!!, 0.01)
        assertEquals(22.0, result.recent10MinGainPct!!, 0.01)
        assertEquals(17.0, result.past10MinGainPct!!, 0.01)
        assertEquals("~1 month ago", result.pastPeriodLabel)
    }

    @Test
    fun `does not match when only mismatched SOC range exists in history`() {
        val dayMs = 86_400_000L
        val now = 100L * dayMs

        val recent = ChargeSessionEntity(
            id = 1L, startTimeMs = now - 3_600_000L, endTimeMs = now - 1_800_000L,
            startPct = 15, endPct = 50, chargerType = "AC Charger", isActive = false
        )
        val oldHigh = ChargeSessionEntity(
            id = 2L, startTimeMs = now - 30L * dayMs, endTimeMs = now - 30L * dayMs + 1_800_000L,
            startPct = 70, endPct = 95, chargerType = "AC Charger", isActive = false
        )

        val samplesMap = mapOf(
            1L to listOf(
                ChargeSampleEntity(1, 1L, recent.startTimeMs, 15, 25.0, 5000.0, 5.0, 32.0),
                ChargeSampleEntity(2, 1L, recent.startTimeMs + 60_000L, 18, 25.0, 5000.0, 5.0, 33.0)
            ),
            2L to listOf(
                ChargeSampleEntity(3, 2L, oldHigh.startTimeMs, 70, 9.0, 2000.0, 4.4, 34.0),
                ChargeSampleEntity(4, 2L, oldHigh.startTimeMs + 60_000L, 71, 9.0, 2000.0, 4.4, 34.5)
            )
        )

        val result = SessionAnalytics.compareSpeedAcrossSimilarRanges(
            sessions = listOf(recent, oldHigh),
            samplesBySessionId = samplesMap,
            nowMs = now
        )

        assertNotNull(result)
        assertNull(result!!.past1MinGainPct)
    }
}

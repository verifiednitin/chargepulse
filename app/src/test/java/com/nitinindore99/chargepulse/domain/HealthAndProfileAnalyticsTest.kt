package com.nitinindore99.chargepulse.domain

import com.nitinindore99.chargepulse.data.db.ChargeSessionEntity
import com.nitinindore99.chargepulse.data.db.ChargerProfileEntity
import com.nitinindore99.chargepulse.data.db.IdleDrainEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HealthAndProfileAnalyticsTest {

    @Test
    fun `keeps capacity health trend locked until 5 qualifying wide sessions exist`() {
        val sessions = listOf(
            ChargeSessionEntity(1, 1000L, 2000L, 20, 70, avgWatts = 20.0, mahAdded = 2250.0, chargerType = "AC", isActive = false),
            ChargeSessionEntity(2, 3000L, 4000L, 25, 80, avgWatts = 20.0, mahAdded = 2475.0, chargerType = "AC", isActive = false),
            // Too short (< 40% span) -> excluded
            ChargeSessionEntity(3, 5000L, 6000L, 50, 75, avgWatts = 18.0, mahAdded = 1100.0, chargerType = "AC", isActive = false),
            ChargeSessionEntity(4, 7000L, 8000L, 15, 75, avgWatts = 22.0, mahAdded = 2700.0, chargerType = "AC", isActive = false),
            ChargeSessionEntity(5, 9000L, 10000L, 30, 80, avgWatts = 21.0, mahAdded = 2250.0, chargerType = "AC", isActive = false)
        )

        val lockedReport = HealthAndProfileAnalytics.computeCapacityHealthReport(sessions, 4500.0)
        assertFalse(lockedReport.isUnlocked)
        assertEquals(4, lockedReport.qualifyingSessionsCount)
        assertNull(lockedReport.averageEstimatedMah)

        val withFifth = sessions + ChargeSessionEntity(
            6, 11000L, 12000L, 20, 80, avgWatts = 21.0, mahAdded = 2640.0, chargerType = "AC", isActive = false
        )
        val unlockedReport = HealthAndProfileAnalytics.computeCapacityHealthReport(withFifth, 4500.0)
        assertTrue(unlockedReport.isUnlocked)
        assertEquals(5, unlockedReport.qualifyingSessionsCount)
        assertTrue(unlockedReport.averageEstimatedMah!! in 4300.0..4600.0)
    }

    @Test
    fun `ranks charger profiles by average charging watts descending`() {
        val slow = ChargerProfileEntity(1L, "10W Brick", 10.0, "Old micro", 100L)
        val fast = ChargerProfileEntity(2L, "33W GaN", 33.0, "5A USB-C", 200L)
        val sessions = listOf(
            ChargeSessionEntity(1, 1000L, 2000L, 20, 60, avgWatts = 8.5, peakWatts = 9.5, chargerType = "AC", profileId = 1L, isActive = false),
            ChargeSessionEntity(2, 3000L, 4000L, 20, 70, avgWatts = 26.0, peakWatts = 31.0, chargerType = "AC", profileId = 2L, isActive = false)
        )

        val ranked = HealthAndProfileAnalytics.rankChargerProfiles(listOf(slow, fast), sessions)
        assertEquals(2L, ranked.first().profile.id)
        assertEquals(26.0, ranked.first().avgWatts, 0.01)
    }

    @Test
    fun `summarizes idle drain cleanly`() {
        val entries = listOf(
            IdleDrainEntity(1L, 0L, 3_600_000L, 80, 78, 60L, 2.0, 90.0),
            IdleDrainEntity(2L, 3_600_000L, 10_800_000L, 78, 76, 120L, 1.0, 45.0)
        )
        val summary = HealthAndProfileAnalytics.summarizeIdleDrain(entries)
        assertEquals(2, summary.entryCount)
        assertEquals(1.0, summary.latestDropPerHourPct!!, 0.01)
        assertEquals(1.5, summary.averageDropPerHourPct!!, 0.01)
    }
}

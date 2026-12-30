package com.nitinindore99.chargepulse.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppPowerEstimatorTest {

    @Test
    fun `aggregates foreground durations, filters short apps, and ranks top consumers`() {
        val entries = listOf(
            AppUsageRawEntry("com.video.app", "Video Player", 3_600_000L, 1000L), // 60m -> 400 mAh
            AppUsageRawEntry("com.video.app", "Video Player", 1_800_000L, 2000L), // +30m = 90m -> 600 mAh
            AppUsageRawEntry("com.chat.app", "Chat", 1_800_000L, 1500L),          // 30m -> 200 mAh
            AppUsageRawEntry("com.tiny.app", "Tiny", 20_000L, 1200L)              // <1m -> ignored
        )

        val ranked = AppPowerEstimator.rankAppConsumption(
            entries = entries,
            avgActiveDrainMa = 400.0,
            designCapacityMah = 4000.0
        )

        assertEquals(2, ranked.size)
        assertEquals("com.video.app", ranked[0].packageName)
        assertEquals(75.0, ranked[0].sharePct, 0.01)
        assertEquals(600.0, ranked[0].estimatedMah, 0.5)
        assertEquals(15.0, ranked[0].estimatedBatteryPct, 0.05)

        assertEquals("com.chat.app", ranked[1].packageName)
        assertEquals(25.0, ranked[1].sharePct, 0.01)
        assertTrue(AppPowerEstimator.formatDuration(5_400_000L) == "1h 30m")
    }
}

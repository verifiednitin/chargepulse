package com.nitinindore99.chargepulse.domain

import com.nitinindore99.chargepulse.data.db.ChargeSampleEntity
import com.nitinindore99.chargepulse.data.db.ChargeSessionEntity
import com.nitinindore99.chargepulse.data.db.ChargerProfileEntity
import com.nitinindore99.chargepulse.data.db.IdleDrainEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CsvAndBackupSerializerTest {

    @Test
    fun `exports CSV with proper quoting and columns`() {
        val profile = ChargerProfileEntity(1L, "GaN, \"33W\"", 33.0, "1m", 100L)
        val session = ChargeSessionEntity(
            id = 5L,
            startTimeMs = 1_700_000_000_000L,
            endTimeMs = 1_700_001_800_000L,
            startPct = 20,
            endPct = 80,
            estimatedMinutesAtStart = 32,
            avgWatts = 24.5,
            peakWatts = 31.2,
            mahAdded = 2600.0,
            whAdded = 10.4,
            maxTempCelsius = 38.5,
            chargerType = "AC Charger",
            profileId = 1L,
            isActive = false
        )

        val csv = CsvAndBackupSerializer.sessionsToCsv(listOf(session), listOf(profile))
        assertTrue(csv.startsWith("session_id,start_utc,"))
        assertTrue(csv.contains("\"GaN, \"\"33W\"\"\""))
        assertTrue(csv.contains(",30,32,20,80,24.50,31.20,2600.0,10.400,38.5,AC Charger,"))
    }

    @Test
    fun `round-trips backup JSON cleanly`() {
        val original = BackupPayload(
            schemaVersion = 1,
            exportedAtMs = 1_700_005_000_000L,
            profiles = listOf(
                ChargerProfileEntity(1L, "65W PD\nDesk", 65.0, "C-to-C \"5A\"", 500L)
            ),
            sessions = listOf(
                ChargeSessionEntity(
                    id = 2L,
                    startTimeMs = 1000L,
                    endTimeMs = 2000L,
                    startPct = 15,
                    endPct = 80,
                    estimatedMinutesAtStart = 40,
                    avgWatts = 28.0,
                    peakWatts = 45.0,
                    mahAdded = 2900.0,
                    whAdded = 12.3,
                    maxTempCelsius = 39.2,
                    chargerType = "AC Charger",
                    profileId = 1L,
                    isActive = false
                )
            ),
            samples = listOf(
                ChargeSampleEntity(10L, 2L, 1000L, 15, 25.0, 5000.0, 5.0, 32.0),
                ChargeSampleEntity(11L, 2L, 2000L, 80, 12.0, 2700.0, 4.44, 39.2)
            ),
            idleDrains = listOf(
                IdleDrainEntity(3L, 5000L, 9000L, 80, 78, 120L, 1.0, 45.0)
            )
        )

        val json = CsvAndBackupSerializer.toBackupJson(original)
        val restored = CsvAndBackupSerializer.fromBackupJson(json)

        assertEquals(original.schemaVersion, restored.schemaVersion)
        assertEquals(original.profiles, restored.profiles)
        assertEquals(original.sessions, restored.sessions)
        assertEquals(original.samples, restored.samples)
        assertEquals(original.idleDrains, restored.idleDrains)
    }
}

package com.nitinindore99.chargepulse.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ChargePulseDao {

    // Sessions
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: ChargeSessionEntity): Long

    @Update
    suspend fun updateSession(session: ChargeSessionEntity)

    @Query("SELECT * FROM charge_sessions WHERE isActive = 1 ORDER BY startTimeMs DESC LIMIT 1")
    suspend fun getActiveSession(): ChargeSessionEntity?

    @Query("SELECT * FROM charge_sessions ORDER BY startTimeMs DESC")
    fun observeAllSessions(): Flow<List<ChargeSessionEntity>>

    @Query("SELECT * FROM charge_sessions WHERE startTimeMs >= :sinceMs ORDER BY startTimeMs DESC")
    fun observeSessionsSince(sinceMs: Long): Flow<List<ChargeSessionEntity>>

    @Query("SELECT * FROM charge_sessions ORDER BY startTimeMs DESC")
    suspend fun getAllSessionsOnce(): List<ChargeSessionEntity>

    @Query("UPDATE charge_sessions SET profileId = :profileId WHERE id = :sessionId")
    suspend fun assignProfileToSession(sessionId: Long, profileId: Long?)

    @Query("DELETE FROM charge_sessions")
    suspend fun deleteAllSessions()

    // Samples
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSample(sample: ChargeSampleEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSamples(samples: List<ChargeSampleEntity>)

    @Query("SELECT * FROM charge_samples WHERE sessionId = :sessionId ORDER BY timestampMs ASC")
    fun observeSamplesForSession(sessionId: Long): Flow<List<ChargeSampleEntity>>

    @Query("SELECT * FROM charge_samples WHERE sessionId = :sessionId ORDER BY timestampMs ASC")
    suspend fun getSamplesForSessionOnce(sessionId: Long): List<ChargeSampleEntity>

    @Query("SELECT * FROM charge_samples ORDER BY timestampMs ASC")
    suspend fun getAllSamplesOnce(): List<ChargeSampleEntity>

    // Charger Profiles
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProfile(profile: ChargerProfileEntity): Long

    @Query("SELECT * FROM charger_profiles ORDER BY createdAtMs DESC")
    fun observeProfiles(): Flow<List<ChargerProfileEntity>>

    @Query("SELECT * FROM charger_profiles ORDER BY createdAtMs DESC")
    suspend fun getAllProfilesOnce(): List<ChargerProfileEntity>

    @Query("DELETE FROM charger_profiles WHERE id = :profileId")
    suspend fun deleteProfile(profileId: Long)

    @Query("DELETE FROM charger_profiles")
    suspend fun deleteAllProfiles()

    // Idle Drain
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertIdleDrain(entry: IdleDrainEntity): Long

    @Query("SELECT * FROM idle_drain_logs ORDER BY endTimeMs DESC LIMIT 30")
    fun observeRecentIdleDrains(): Flow<List<IdleDrainEntity>>

    @Query("SELECT * FROM idle_drain_logs ORDER BY endTimeMs DESC")
    suspend fun getAllIdleDrainsOnce(): List<IdleDrainEntity>

    @Query("DELETE FROM idle_drain_logs")
    suspend fun deleteAllIdleDrains()
}

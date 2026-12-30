package com.nitinindore99.chargepulse.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "charger_profiles")
data class ChargerProfileEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    val ratedWatts: Double,
    val cableNote: String,
    val createdAtMs: Long
)

@Entity(tableName = "charge_sessions")
data class ChargeSessionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val startTimeMs: Long,
    val endTimeMs: Long? = null,
    val startPct: Int,
    val endPct: Int,
    val estimatedMinutesAtStart: Int? = null,
    val avgWatts: Double = 0.0,
    val peakWatts: Double = 0.0,
    val mahAdded: Double = 0.0,
    val whAdded: Double = 0.0,
    val maxTempCelsius: Double = 0.0,
    val chargerType: String,
    val profileId: Long? = null,
    val isActive: Boolean = true
)

@Entity(
    tableName = "charge_samples",
    foreignKeys = [
        ForeignKey(
            entity = ChargeSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["sessionId", "timestampMs"])]
)
data class ChargeSampleEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val sessionId: Long,
    val timestampMs: Long,
    val levelPct: Int,
    val watts: Double,
    val currentMa: Double,
    val voltageVolts: Double,
    val tempCelsius: Double
)

@Entity(tableName = "idle_drain_logs")
data class IdleDrainEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val startTimeMs: Long,
    val endTimeMs: Long,
    val startPct: Int,
    val endPct: Int,
    val durationMinutes: Long,
    val pctDropPerHour: Double,
    val estimatedDrainMa: Double
)

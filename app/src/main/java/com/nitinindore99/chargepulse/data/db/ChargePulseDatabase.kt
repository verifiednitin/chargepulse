package com.nitinindore99.chargepulse.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ChargeSessionEntity::class,
        ChargeSampleEntity::class,
        ChargerProfileEntity::class,
        IdleDrainEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class ChargePulseDatabase : RoomDatabase() {
    abstract fun dao(): ChargePulseDao

    companion object {
        @Volatile
        private var instance: ChargePulseDatabase? = null

        fun getInstance(context: Context): ChargePulseDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    ChargePulseDatabase::class.java,
                    "chargepulse.db"
                ).build().also { instance = it }
            }
        }
    }
}

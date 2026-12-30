package com.nitinindore99.chargepulse

import android.app.Application
import com.nitinindore99.chargepulse.data.BatteryMonitorRepository
import com.nitinindore99.chargepulse.data.SessionRecorder
import com.nitinindore99.chargepulse.data.SettingsRepository
import com.nitinindore99.chargepulse.data.db.ChargePulseDatabase

class ChargePulseApplication : Application() {
    lateinit var settingsRepository: SettingsRepository
        private set
    lateinit var batteryMonitorRepository: BatteryMonitorRepository
        private set
    lateinit var database: ChargePulseDatabase
        private set
    lateinit var sessionRecorder: SessionRecorder
        private set

    override fun onCreate() {
        super.onCreate()
        settingsRepository = SettingsRepository(this)
        batteryMonitorRepository = BatteryMonitorRepository(this, settingsRepository)
        database = ChargePulseDatabase.getInstance(this)
        sessionRecorder = SessionRecorder(database.dao(), batteryMonitorRepository)
    }
}

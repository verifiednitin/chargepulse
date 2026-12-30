package com.nitinindore99.chargepulse

import android.app.Application
import com.nitinindore99.chargepulse.data.BatteryMonitorRepository
import com.nitinindore99.chargepulse.data.SettingsRepository

class ChargePulseApplication : Application() {
    lateinit var settingsRepository: SettingsRepository
        private set
    lateinit var batteryMonitorRepository: BatteryMonitorRepository
        private set

    override fun onCreate() {
        super.onCreate()
        settingsRepository = SettingsRepository(this)
        batteryMonitorRepository = BatteryMonitorRepository(this, settingsRepository)
    }
}

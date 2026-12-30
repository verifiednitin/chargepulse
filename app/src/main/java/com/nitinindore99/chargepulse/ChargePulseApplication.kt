package com.nitinindore99.chargepulse

import android.app.Application
import com.nitinindore99.chargepulse.data.BatteryMonitorRepository
import com.nitinindore99.chargepulse.data.DataPortabilityManager
import com.nitinindore99.chargepulse.data.SessionRecorder
import com.nitinindore99.chargepulse.data.SettingsRepository
import com.nitinindore99.chargepulse.data.UsageStatsRepository
import com.nitinindore99.chargepulse.data.db.ChargePulseDatabase
import com.nitinindore99.chargepulse.service.ChargeAlarmController

class ChargePulseApplication : Application() {
    lateinit var settingsRepository: SettingsRepository
        private set
    lateinit var batteryMonitorRepository: BatteryMonitorRepository
        private set
    lateinit var database: ChargePulseDatabase
        private set
    lateinit var sessionRecorder: SessionRecorder
        private set
    lateinit var chargeAlarmController: ChargeAlarmController
        private set
    lateinit var dataPortabilityManager: DataPortabilityManager
        private set
    lateinit var usageStatsRepository: UsageStatsRepository
        private set

    override fun onCreate() {
        super.onCreate()
        settingsRepository = SettingsRepository(this)
        batteryMonitorRepository = BatteryMonitorRepository(this, settingsRepository)
        database = ChargePulseDatabase.getInstance(this)
        sessionRecorder = SessionRecorder(database.dao(), batteryMonitorRepository, settingsRepository)
        chargeAlarmController = ChargeAlarmController(this, batteryMonitorRepository, settingsRepository)
        dataPortabilityManager = DataPortabilityManager(this, database)
        usageStatsRepository = UsageStatsRepository(this)
    }
}

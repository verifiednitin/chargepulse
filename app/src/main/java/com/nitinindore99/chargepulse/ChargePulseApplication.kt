package com.nitinindore99.chargepulse

import android.app.Application
import com.nitinindore99.chargepulse.data.BatteryMonitorRepository
import com.nitinindore99.chargepulse.data.DataPortabilityManager
import com.nitinindore99.chargepulse.data.SessionRecorder
import com.nitinindore99.chargepulse.data.SettingsRepository
import com.nitinindore99.chargepulse.data.UsageStatsRepository
import com.nitinindore99.chargepulse.data.db.ChargePulseDatabase
import com.nitinindore99.chargepulse.domain.StatusBarMode
import com.nitinindore99.chargepulse.service.ChargeAlarmController
import com.nitinindore99.chargepulse.service.ChargeMonitorService
import com.nitinindore99.chargepulse.service.ServiceDiagnostics
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class ChargePulseApplication : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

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

        appScope.launch {
            var serviceRequested = false
            combine(
                batteryMonitorRepository.metrics,
                settingsRepository.settingsFlow
            ) { metrics, settings -> metrics to settings }
                .collect { (metrics, settings) ->
                    val diag = ServiceDiagnostics.inspect(this@ChargePulseApplication)
                    val canPost = diag.notificationPermissionGranted && diag.notificationsEnabledSystemWide
                    val shouldRun = canPost && when (settings.statusBarMode) {
                        StatusBarMode.ALWAYS -> true
                        StatusBarMode.CHARGING_ONLY -> metrics.isPlugged || metrics.isCharging
                        StatusBarMode.OFF -> false
                    }
                    if (shouldRun && !serviceRequested) {
                        serviceRequested = ChargeMonitorService.start(this@ChargePulseApplication)
                    } else if (!shouldRun) {
                        serviceRequested = false
                    }
                }
        }
    }
}

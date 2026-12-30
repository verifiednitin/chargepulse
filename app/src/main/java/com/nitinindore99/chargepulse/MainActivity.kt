package com.nitinindore99.chargepulse

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.nitinindore99.chargepulse.ui.ChargePulseApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as ChargePulseApplication
        setContent {
            ChargePulseApp(
                batteryRepository = app.batteryMonitorRepository,
                settingsRepository = app.settingsRepository,
                alarmController = app.chargeAlarmController,
                dao = app.database.dao(),
                portabilityManager = app.dataPortabilityManager,
                usageStatsRepository = app.usageStatsRepository
            )
        }
    }
}

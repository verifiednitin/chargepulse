package com.nitinindore99.chargepulse.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import com.nitinindore99.chargepulse.ChargePulseApplication
import com.nitinindore99.chargepulse.domain.StatusBarMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            return
        }

        val pendingResult = goAsync()
        val app = context.applicationContext as? ChargePulseApplication
        if (app == null) {
            pendingResult.finish()
            return
        }

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val settings = app.settingsRepository.settingsFlow.first()
                val shouldStart = when (settings.statusBarMode) {
                    StatusBarMode.ALWAYS -> true
                    StatusBarMode.CHARGING_ONLY -> {
                        val bat = context.applicationContext.registerReceiver(
                            null,
                            IntentFilter(Intent.ACTION_BATTERY_CHANGED)
                        )
                        val plugged = bat?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
                        plugged > 0
                    }
                    StatusBarMode.OFF -> false
                }
                if (shouldStart) {
                    ChargeMonitorService.start(context.applicationContext)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}

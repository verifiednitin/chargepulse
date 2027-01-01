package com.nitinindore99.chargepulse.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.IconCompat
import com.nitinindore99.chargepulse.ChargePulseApplication
import com.nitinindore99.chargepulse.MainActivity
import com.nitinindore99.chargepulse.domain.BatteryMath
import com.nitinindore99.chargepulse.domain.NormalizedBatteryMetrics
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class ChargeMonitorService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var notificationManager: NotificationManager

    private var wasCharging = false
    private var wattSum = 0.0
    private var sampleCount = 0

    override fun onCreate() {
        super.onCreate()
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val app = application as ChargePulseApplication
        when (intent?.action) {
            ACTION_STOP -> {
                serviceScope.launch {
                    app.settingsRepository.setStatusBarEnabled(false)
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                }
                return START_NOT_STICKY
            }
            ACTION_SILENCE_ALARM -> {
                app.chargeAlarmController.silenceCurrentPlugSession()
                return START_STICKY
            }
        }

        val initialMetrics = app.batteryMonitorRepository.refreshOnce()
        val notification = buildNotification(initialMetrics)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        serviceScope.launch {
            kotlinx.coroutines.flow.combine(
                app.batteryMonitorRepository.metrics,
                app.settingsRepository.settingsFlow
            ) { metrics, settings -> metrics to settings }
                .collectLatest { (metrics, settings) ->
                    if (settings.statusBarMode == com.nitinindore99.chargepulse.domain.StatusBarMode.OFF) {
                        stopForeground(STOP_FOREGROUND_REMOVE)
                        stopSelf()
                        return@collectLatest
                    }
                    if (settings.statusBarMode == com.nitinindore99.chargepulse.domain.StatusBarMode.CHARGING_ONLY &&
                        !metrics.isPlugged
                    ) {
                        stopForeground(STOP_FOREGROUND_REMOVE)
                        stopSelf()
                        return@collectLatest
                    }
                    updateRunningSessionAverage(metrics)
                    notificationManager.notify(NOTIFICATION_ID, buildNotification(metrics))
                    com.nitinindore99.chargepulse.widget.ChargePulseWidgetProvider.updateAllWidgets(
                        this@ChargeMonitorService,
                        metrics
                    )
                }
        }

        return START_STICKY
    }

    private fun updateRunningSessionAverage(metrics: NormalizedBatteryMetrics) {
        if (metrics.isCharging) {
            if (!wasCharging) {
                wattSum = 0.0
                sampleCount = 0
                wasCharging = true
            }
            wattSum += metrics.wattsEstimate
            sampleCount += 1
        } else {
            wasCharging = false
        }
    }

    private fun sessionAverageWatts(metrics: NormalizedBatteryMetrics): Double? {
        if (sampleCount <= 0) return null
        return if (metrics.isCharging) wattSum / sampleCount else null
    }

    private fun ensureChannel() {
        notificationManager.deleteNotificationChannel("chargepulse_live_meter")
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Live Status Bar Wattage",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Displays live charging wattage as a small icon in the top status bar."
            setShowBadge(false)
            enableLights(false)
            enableVibration(false)
            setSound(null, null)
        }
        notificationManager.createNotificationChannel(channel)
    }

    private fun buildNotification(metrics: NormalizedBatteryMetrics): Notification {
        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, ChargeMonitorService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val bitmap = StatusBarWattIconRenderer.renderBitmap(
            watts = metrics.wattsEstimate,
            isCharging = metrics.isCharging
        )
        val smallIcon = IconCompat.createWithBitmap(bitmap)

        val wattsStr = "${BatteryMath.formatWatts(metrics.wattsEstimate)} W (est.)"
        val stateLabel = if (metrics.isCharging) metrics.chargerType.label else "Discharging"
        val title = "$wattsStr · $stateLabel"

        val etaText = metrics.estimatedMinutesToTarget?.let {
            if (it == 0) "${metrics.targetPct}% reached" else "~${it}m to ${metrics.targetPct}%"
        } ?: "—"

        val avgWatts = sessionAverageWatts(metrics)
        val avgText = avgWatts?.let { "${BatteryMath.formatWatts(it)} W avg" } ?: "No active charge avg"

        val compactSummary = "${metrics.levelPct}% · ${BatteryMath.formatTemp(metrics.temperatureCelsius)} · $etaText"
        val expandedText = buildString {
            append("Level: ${metrics.levelPct}%\n")
            append("Temperature: ${BatteryMath.formatTemp(metrics.temperatureCelsius)}\n")
            append("Est. time to ${metrics.targetPct}%: $etaText\n")
            append("Session avg: $avgText · ${BatteryMath.formatMilliamps(metrics.currentMaEstimate)} at ${BatteryMath.formatVolts(metrics.voltageVolts)}")
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(smallIcon)
            .setColor(StatusBarWattIconRenderer.iconColorForWatts(metrics.wattsEstimate))
            .setContentTitle(title)
            .setContentText(compactSummary)
            .setStyle(NotificationCompat.BigTextStyle().bigText(expandedText))
            .setContentIntent(contentPendingIntent)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(0, "Stop monitor", stopPendingIntent)
            .build()
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val CHANNEL_ID = "chargepulse_live_watt_v2"
        const val NOTIFICATION_ID = 1001
        const val ACTION_STOP = "com.nitinindore99.chargepulse.action.STOP_MONITOR"
        const val ACTION_SILENCE_ALARM = "com.nitinindore99.chargepulse.action.SILENCE_ALARM"

        fun start(context: Context): Boolean {
            return try {
                val intent = Intent(context, ChargeMonitorService::class.java)
                ContextCompat.startForegroundService(context, intent)
                true
            } catch (_: Exception) {
                false
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, ChargeMonitorService::class.java))
        }
    }
}

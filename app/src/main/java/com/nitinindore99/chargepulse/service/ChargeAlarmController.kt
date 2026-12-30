package com.nitinindore99.chargepulse.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import androidx.core.app.NotificationCompat
import androidx.core.graphics.drawable.IconCompat
import com.nitinindore99.chargepulse.MainActivity
import com.nitinindore99.chargepulse.data.BatteryMonitorRepository
import com.nitinindore99.chargepulse.data.SettingsRepository
import com.nitinindore99.chargepulse.domain.ActiveAlerts
import com.nitinindore99.chargepulse.domain.AlarmEvaluationState
import com.nitinindore99.chargepulse.domain.BatteryMath
import com.nitinindore99.chargepulse.domain.CalibrationSettings
import com.nitinindore99.chargepulse.domain.ChargeAlarmEvaluator
import com.nitinindore99.chargepulse.domain.NormalizedBatteryMetrics
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class ChargeAlarmController(
    context: Context,
    private val batteryMonitorRepository: BatteryMonitorRepository,
    private val settingsRepository: SettingsRepository
) {
    private val appContext = context.applicationContext
    private val notificationManager =
        appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var evalState = AlarmEvaluationState()
    private var mediaPlayer: MediaPlayer? = null
    private var isRinging = false
    private var lastAlertTitle: String? = null

    private val _activeAlerts = MutableStateFlow(
        ActiveAlerts(
            shouldRingChargeLimitAlarm = false,
            shouldRingHighTempAlarm = false,
            showSlowChargerWarning = false,
            nextState = AlarmEvaluationState()
        )
    )
    val activeAlerts: StateFlow<ActiveAlerts> = _activeAlerts.asStateFlow()

    init {
        ensureAlertChannel()
        scope.launch {
            combine(
                batteryMonitorRepository.metrics,
                settingsRepository.settingsFlow
            ) { metrics, settings -> metrics to settings }
                .collect { (metrics, settings) ->
                    if (metrics.timestampMs > 0L) {
                        handleTick(metrics, settings)
                    }
                }
        }
    }

    private fun handleTick(metrics: NormalizedBatteryMetrics, settings: CalibrationSettings) {
        val evaluated = ChargeAlarmEvaluator.evaluate(
            metrics = metrics,
            settings = settings,
            prevState = evalState,
            nowMs = metrics.timestampMs
        )
        evalState = evaluated.nextState
        _activeAlerts.value = evaluated

        val shouldSound = evaluated.shouldRingChargeLimitAlarm || evaluated.shouldRingHighTempAlarm
        if (shouldSound) {
            startAlarmSoundIfNeeded()
            val title = when {
                evaluated.shouldRingChargeLimitAlarm ->
                    "Charge limit ${settings.chargeLimitPct}% reached (${metrics.levelPct}%)"
                else ->
                    "High battery temperature (${BatteryMath.formatTemp(metrics.temperatureCelsius)})"
            }
            val body = if (evaluated.shouldRingChargeLimitAlarm) {
                "Unplug charger now. ChargePulse alerts you — it cannot stop charging by itself."
            } else {
                "Battery temperature exceeded ${BatteryMath.formatTemp(settings.highTempThresholdC)}."
            }
            if (title != lastAlertTitle) {
                lastAlertTitle = title
                postAlarmNotification(title, body, metrics)
            }
        } else {
            stopAlarmSound()
            if (lastAlertTitle != null) {
                lastAlertTitle = null
                notificationManager.cancel(ALERT_NOTIFICATION_ID)
            }
        }
    }

    fun silenceCurrentPlugSession() {
        evalState = evalState.copy(
            chargeLimitSilencedForPlugSession = true,
            highTempSilencedForPlugSession = true
        )
        stopAlarmSound()
        lastAlertTitle = null
        notificationManager.cancel(ALERT_NOTIFICATION_ID)
        _activeAlerts.value = _activeAlerts.value.copy(
            shouldRingChargeLimitAlarm = false,
            shouldRingHighTempAlarm = false,
            nextState = evalState
        )
    }

    private fun startAlarmSoundIfNeeded() {
        if (isRinging) return
        val alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            ?: return

        runCatching {
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                setDataSource(appContext, alarmUri)
                isLooping = true
                prepare()
                start()
            }
            mediaPlayer = player
            isRinging = true
        }
    }

    private fun stopAlarmSound() {
        if (!isRinging) return
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        }
        mediaPlayer = null
        isRinging = false
    }

    private fun ensureAlertChannel() {
        val channel = NotificationChannel(
            ALERT_CHANNEL_ID,
            "Charge & Temperature Alarms",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Loud alarms when battery reaches charge limit or high temperature."
            enableVibration(true)
            setSound(null, null) // Sound is handled by MediaPlayer USAGE_ALARM loop until unplugged
        }
        notificationManager.createNotificationChannel(channel)
    }

    private fun postAlarmNotification(
        title: String,
        body: String,
        metrics: NormalizedBatteryMetrics
    ) {
        val openIntent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            appContext,
            10,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val silenceIntent = Intent(appContext, ChargeMonitorService::class.java).apply {
            action = ChargeMonitorService.ACTION_SILENCE_ALARM
        }
        val silencePending = PendingIntent.getService(
            appContext,
            11,
            silenceIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val icon = IconCompat.createWithBitmap(
            StatusBarWattIconRenderer.renderBitmap(metrics.wattsEstimate, metrics.isCharging)
        )

        val notification = NotificationCompat.Builder(appContext, ALERT_CHANNEL_ID)
            .setSmallIcon(icon)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setOngoing(true)
            .setContentIntent(openPending)
            .addAction(0, "Silence alarm", silencePending)
            .build()

        runCatching { notificationManager.notify(ALERT_NOTIFICATION_ID, notification) }
    }

    companion object {
        const val ALERT_CHANNEL_ID = "chargepulse_alarms"
        const val ALERT_NOTIFICATION_ID = 1002
    }
}

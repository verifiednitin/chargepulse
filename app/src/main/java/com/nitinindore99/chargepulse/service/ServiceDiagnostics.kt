package com.nitinindore99.chargepulse.service

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

data class ServiceHealthStatus(
    val notificationPermissionGranted: Boolean,
    val notificationsEnabledSystemWide: Boolean,
    val ignoringBatteryOptimisations: Boolean,
    val needsNotificationPermissionPrompt: Boolean
)

object ServiceDiagnostics {
    fun inspect(context: Context): ServiceHealthStatus {
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        val ignoringOptimisations = pm.isIgnoringBatteryOptimizations(context.packageName)

        val runtimeGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

        val systemEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()

        return ServiceHealthStatus(
            notificationPermissionGranted = runtimeGranted,
            notificationsEnabledSystemWide = systemEnabled,
            ignoringBatteryOptimisations = ignoringOptimisations,
            needsNotificationPermissionPrompt = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !runtimeGranted
        )
    }

    fun openNotificationSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun openBatteryOptimisationSettings(context: Context) {
        val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun openBuiltInBatterySettings(context: Context) {
        val intent = Intent(Intent.ACTION_POWER_USAGE_SUMMARY).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (runCatching { context.startActivity(intent) }.isFailure) {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        }
    }
}

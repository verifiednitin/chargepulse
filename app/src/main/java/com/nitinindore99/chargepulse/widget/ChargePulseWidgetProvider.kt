package com.nitinindore99.chargepulse.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.nitinindore99.chargepulse.ChargePulseApplication
import com.nitinindore99.chargepulse.MainActivity
import com.nitinindore99.chargepulse.R
import com.nitinindore99.chargepulse.domain.BatteryMath
import com.nitinindore99.chargepulse.domain.NormalizedBatteryMetrics

class ChargePulseWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val app = context.applicationContext as? ChargePulseApplication
        val metrics = app?.batteryMonitorRepository?.refreshOnce() ?: NormalizedBatteryMetrics.empty()
        appWidgetIds.forEach { widgetId ->
            updateSingleWidget(context, appWidgetManager, widgetId, metrics)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == Intent.ACTION_POWER_CONNECTED ||
            intent.action == Intent.ACTION_POWER_DISCONNECTED
        ) {
            val app = context.applicationContext as? ChargePulseApplication ?: return
            val metrics = app.batteryMonitorRepository.refreshOnce()
            updateAllWidgets(context, metrics)
        }
    }

    companion object {
        fun updateAllWidgets(context: Context, metrics: NormalizedBatteryMetrics) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, ChargePulseWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            if (ids.isEmpty()) return
            ids.forEach { id ->
                updateSingleWidget(context, manager, id, metrics)
            }
        }

        private fun updateSingleWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            widgetId: Int,
            metrics: NormalizedBatteryMetrics
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_chargepulse)

            val stateText = when {
                metrics.isFull && metrics.isPlugged -> "FULL"
                metrics.isCharging -> metrics.chargerType.label.uppercase()
                else -> "BATTERY"
            }
            views.setTextViewText(R.id.widget_state, stateText)
            views.setTextViewText(
                R.id.widget_watts,
                "${BatteryMath.formatWatts(metrics.wattsEstimate)} W (est)"
            )
            views.setTextViewText(R.id.widget_level, "${metrics.levelPct}%")
            views.setTextViewText(
                R.id.widget_temp,
                BatteryMath.formatTemp(metrics.temperatureCelsius)
            )

            val launchIntent = Intent(context, MainActivity::class.java)
            val pendingIntent = PendingIntent.getActivity(
                context,
                widgetId,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, pendingIntent)

            appWidgetManager.updateAppWidget(widgetId, views)
        }
    }
}

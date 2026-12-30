package com.nitinindore99.chargepulse.data

import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings
import com.nitinindore99.chargepulse.domain.AppPowerEstimate
import com.nitinindore99.chargepulse.domain.AppPowerEstimator
import com.nitinindore99.chargepulse.domain.AppUsageRawEntry
import com.nitinindore99.chargepulse.domain.AppUsageWindow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class TopAppsSnapshot(
    val hasUsagePermission: Boolean,
    val estimates: List<AppPowerEstimate>,
    val iconsByPackage: Map<String, Bitmap>
)

class UsageStatsRepository(private val context: Context) {

    private val appContext = context.applicationContext
    private val usageStatsManager =
        appContext.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
    private val packageManager = appContext.packageManager

    fun hasUsageAccessPermission(): Boolean {
        val appOps = appContext.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                appContext.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                appContext.packageName
            )
        }
        if (mode == AppOpsManager.MODE_ALLOWED) return true
        if (mode == AppOpsManager.MODE_DEFAULT) {
            return appContext.checkCallingOrSelfPermission(
                android.Manifest.permission.PACKAGE_USAGE_STATS
            ) == PackageManager.PERMISSION_GRANTED
        }
        return false
    }

    suspend fun loadTopApps(
        window: AppUsageWindow,
        observedDrainMa: Double,
        designCapacityMah: Double
    ): TopAppsSnapshot = withContext(Dispatchers.IO) {
        val granted = hasUsageAccessPermission()
        if (!granted) {
            return@withContext TopAppsSnapshot(
                hasUsagePermission = false,
                estimates = emptyList(),
                iconsByPackage = emptyMap()
            )
        }

        val endMs = System.currentTimeMillis()
        val startMs = endMs - window.hours * 3_600_000L
        val stats = usageStatsManager.queryUsageStats(
            UsageStatsManager.INTERVAL_DAILY,
            startMs,
            endMs
        ).orEmpty()

        val rawEntries = stats.mapNotNull { stat ->
            val fgMs = stat.totalTimeInForeground
            if (fgMs <= 0L) return@mapNotNull null
            val pkg = stat.packageName ?: return@mapNotNull null
            val label = resolveAppLabel(pkg)
            AppUsageRawEntry(
                packageName = pkg,
                appLabel = label,
                foregroundTimeMs = fgMs,
                lastTimeUsedMs = stat.lastTimeUsed
            )
        }

        val ranked = AppPowerEstimator.rankAppConsumption(
            entries = rawEntries,
            avgActiveDrainMa = observedDrainMa,
            designCapacityMah = designCapacityMah
        )

        val icons = HashMap<String, Bitmap>(ranked.size)
        ranked.forEach { item ->
            resolveAppIconBitmap(item.packageName)?.let { bmp ->
                icons[item.packageName] = bmp
            }
        }

        TopAppsSnapshot(
            hasUsagePermission = true,
            estimates = ranked,
            iconsByPackage = icons
        )
    }

    private fun resolveAppLabel(packageName: String): String {
        return runCatching {
            val appInfo = packageManager.getApplicationInfo(packageName, 0)
            packageManager.getApplicationLabel(appInfo).toString()
        }.getOrElse { packageName }
    }

    private fun resolveAppIconBitmap(packageName: String, sizePx: Int = 72): Bitmap? {
        return runCatching {
            val drawable = packageManager.getApplicationIcon(packageName)
            val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            drawable.setBounds(0, 0, sizePx, sizePx)
            drawable.draw(canvas)
            bmp
        }.getOrNull()
    }

    fun openUsageAccessSettings() {
        val targeted = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            data = Uri.parse("package:${appContext.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (runCatching { appContext.startActivity(targeted) }.isFailure) {
            runCatching {
                appContext.startActivity(
                    Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        }
    }
}

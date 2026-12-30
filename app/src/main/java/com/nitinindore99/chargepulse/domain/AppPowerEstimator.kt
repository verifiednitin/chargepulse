package com.nitinindore99.chargepulse.domain

data class AppUsageRawEntry(
    val packageName: String,
    val appLabel: String,
    val foregroundTimeMs: Long,
    val lastTimeUsedMs: Long
)

data class AppPowerEstimate(
    val packageName: String,
    val appLabel: String,
    val foregroundTimeMs: Long,
    val lastTimeUsedMs: Long,
    val sharePct: Double,
    val estimatedMah: Double,
    val estimatedBatteryPct: Double
)

enum class AppUsageWindow(val label: String, val hours: Long) {
    DAY("24 HOURS", 24L),
    WEEK("7 DAYS", 24L * 7L)
}

object AppPowerEstimator {

    const val DEFAULT_ACTIVE_DRAIN_MA = 380.0
    private const val MIN_FOREGROUND_MS = 60_000L

    fun rankAppConsumption(
        entries: List<AppUsageRawEntry>,
        avgActiveDrainMa: Double = DEFAULT_ACTIVE_DRAIN_MA,
        designCapacityMah: Double = 4500.0,
        limit: Int = 30
    ): List<AppPowerEstimate> {
        val safeDrainMa = avgActiveDrainMa.coerceIn(150.0, 1500.0)
        val safeCapMah = designCapacityMah.coerceIn(1500.0, 12000.0)

        val aggregated = entries
            .groupBy { it.packageName }
            .mapNotNull { (pkg, rows) ->
                val totalFgMs = rows.sumOf { it.foregroundTimeMs.coerceAtLeast(0L) }
                if (totalFgMs < MIN_FOREGROUND_MS) return@mapNotNull null
                val label = rows.firstOrNull { it.appLabel.isNotBlank() }?.appLabel ?: pkg
                val lastUsed = rows.maxOfOrNull { it.lastTimeUsedMs } ?: 0L
                AppUsageRawEntry(
                    packageName = pkg,
                    appLabel = label,
                    foregroundTimeMs = totalFgMs,
                    lastTimeUsedMs = lastUsed
                )
            }
            .sortedByDescending { it.foregroundTimeMs }

        val totalFgMs = aggregated.sumOf { it.foregroundTimeMs }.coerceAtLeast(1L)

        return aggregated.take(limit).map { entry ->
            val hours = entry.foregroundTimeMs / 3_600_000.0
            val estMah = hours * safeDrainMa
            val estBatteryPct = (estMah / safeCapMah) * 100.0
            val sharePct = (entry.foregroundTimeMs.toDouble() / totalFgMs.toDouble()) * 100.0
            AppPowerEstimate(
                packageName = entry.packageName,
                appLabel = entry.appLabel,
                foregroundTimeMs = entry.foregroundTimeMs,
                lastTimeUsedMs = entry.lastTimeUsedMs,
                sharePct = sharePct,
                estimatedMah = estMah,
                estimatedBatteryPct = estBatteryPct
            )
        }
    }

    fun formatDuration(ms: Long): String {
        val totalMin = (ms / 60_000L).coerceAtLeast(1L)
        val hrs = totalMin / 60L
        val mins = totalMin % 60L
        return if (hrs > 0) "${hrs}h ${mins}m" else "${mins}m"
    }
}

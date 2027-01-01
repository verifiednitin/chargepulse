package com.nitinindore99.chargepulse.data

import android.app.ActivityManager
import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Build
import android.view.Display
import java.util.Locale
import kotlin.math.roundToInt

data class DeviceHardwareSnapshot(
    val manufacturer: String,
    val brandAndModel: String,
    val deviceCode: String,
    val chipset: String,
    val androidVersion: String,
    val securityPatch: String,
    val totalRamGb: Double,
    val availableRamGb: Double,
    val refreshRateHz: Int,
    val resolutionPx: String
)

object DeviceHardwareInspector {

    fun inspect(context: Context): DeviceHardwareSnapshot {
        val rawMfg = Build.MANUFACTURER.trim()
        val mfgDisplay = rawMfg.replaceFirstChar {
            if (it.isLowerCase()) it.titlecase(Locale.UK) else it.toString()
        }
        val rawModel = Build.MODEL.trim()
        val brandAndModel = if (rawModel.lowercase(Locale.UK).startsWith(rawMfg.lowercase(Locale.UK))) {
            rawModel
        } else {
            "$mfgDisplay $rawModel"
        }

        val chipset = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val socMfg = Build.SOC_MANUFACTURER.takeIf { !it.equals("unknown", ignoreCase = true) && it.isNotBlank() }
            val socModel = Build.SOC_MODEL.takeIf { !it.equals("unknown", ignoreCase = true) && it.isNotBlank() }
            listOfNotNull(socMfg, socModel).joinToString(" ")
                .ifBlank { Build.HARDWARE.uppercase(Locale.UK) }
        } else {
            Build.HARDWARE.uppercase(Locale.UK)
        }

        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        activityManager?.getMemoryInfo(memInfo)
        val totalRamGb = memInfo.totalMem / (1024.0 * 1024.0 * 1024.0)
        val availRamGb = memInfo.availMem / (1024.0 * 1024.0 * 1024.0)

        val displayManager = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        val display = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)
        val refreshRateHz = display?.refreshRate?.roundToInt() ?: 60
        val mode = display?.mode
        val resolutionPx = if (mode != null && mode.physicalWidth > 0 && mode.physicalHeight > 0) {
            "${mode.physicalWidth}×${mode.physicalHeight}"
        } else {
            val dm = context.resources.displayMetrics
            "${dm.widthPixels}×${dm.heightPixels}"
        }

        return DeviceHardwareSnapshot(
            manufacturer = rawMfg,
            brandAndModel = brandAndModel,
            deviceCode = "${Build.DEVICE} · ${Build.BOARD}",
            chipset = chipset,
            androidVersion = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            securityPatch = Build.VERSION.SECURITY_PATCH.ifBlank { "N/A" },
            totalRamGb = totalRamGb,
            availableRamGb = availRamGb,
            refreshRateHz = refreshRateHz,
            resolutionPx = resolutionPx
        )
    }
}

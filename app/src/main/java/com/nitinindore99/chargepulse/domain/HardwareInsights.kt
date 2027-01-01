package com.nitinindore99.chargepulse.domain

import kotlin.math.abs

data class ChargeTierClassification(
    val title: String,
    val detail: String
)

object HardwareInsights {

    fun classifyPowerTier(
        chargerType: ChargerType,
        wattsEstimate: Double,
        isCharging: Boolean,
        isPlugged: Boolean,
        isFull: Boolean
    ): ChargeTierClassification {
        val absW = abs(wattsEstimate)
        if (isFull && isPlugged) {
            return ChargeTierClassification(
                title = "Full / Float",
                detail = "Battery is full; adaptor supplies maintenance trickle or system load."
            )
        }
        if (!isCharging && !isPlugged) {
            return when {
                absW < 1.2 -> ChargeTierClassification(
                    title = "Deep Idle",
                    detail = "Very low background draw (< 1.2 W)."
                )
                absW < 4.5 -> ChargeTierClassification(
                    title = "Light Load",
                    detail = "Typical standby or light screen usage."
                )
                else -> ChargeTierClassification(
                    title = "Heavy Load",
                    detail = "High CPU/GPU, screen brightness, or 5G radio draw."
                )
            }
        }
        if (chargerType == ChargerType.USB) {
            return if (absW >= 7.5) {
                ChargeTierClassification(
                    title = "Fast USB / PD",
                    detail = "High-current USB-C or downstream PD host (~7.5 W+)."
                )
            } else {
                ChargeTierClassification(
                    title = "USB 2.0 / 3.0 Port",
                    detail = "Standard 5 V PC or data port (typically 2.5–4.5 W)."
                )
            }
        }
        if (chargerType == ChargerType.WIRELESS) {
            return if (absW >= 9.0) {
                ChargeTierClassification(
                    title = "Fast Wireless (Qi)",
                    detail = "Inductive fast wireless pad (~9–15 W class)."
                )
            } else {
                ChargeTierClassification(
                    title = "Standard Qi Wireless",
                    detail = "Standard 5 W wireless charging coil."
                )
            }
        }
        return when {
            absW < 7.5 -> ChargeTierClassification(
                title = "Slow / 5V Trickle",
                detail = "Low-wattage 5 V (~1 A) output or tapered CV trickle above 80%."
            )
            absW < 12.5 -> ChargeTierClassification(
                title = "Standard 5V 2A",
                detail = "Regular 10 W class 5 V adaptor."
            )
            absW < 20.0 -> ChargeTierClassification(
                title = "Fast (QC / PD 18W)",
                detail = "Quick Charge or USB-PD 18 W class fast charging."
            )
            absW < 35.0 -> ChargeTierClassification(
                title = "Rapid (PD / PPS)",
                detail = "USB-PD / PPS or OEM fast charging (20–35 W class)."
            )
            else -> ChargeTierClassification(
                title = "Super Fast / High-W",
                detail = "High-wattage PPS, SuperVOOC, or dual-cell fast charge (35 W+)."
            )
        }
    }

    fun classifyVoltageBand(voltageVolts: Double): String = when {
        voltageVolts <= 0.0 -> "Reading..."
        voltageVolts < 3.55 -> "Low (<3.55 V)"
        voltageVolts < 4.10 -> "Nominal Band"
        voltageVolts < 4.55 -> "High-V CV Band"
        else -> "Dual-Cell Pack"
    }

    fun classifyCRate(cRate: Double, isCharging: Boolean): String = if (isCharging) {
        when {
            cRate < 0.30 -> "Gentle (<0.3C)"
            cRate < 0.70 -> "Balanced"
            cRate < 1.10 -> "Fast Rate"
            else -> "High Stress"
        }
    } else {
        when {
            cRate < 0.15 -> "Minimal Drain"
            cRate < 0.40 -> "Normal Drain"
            else -> "Heavy Drain"
        }
    }

    fun thermalStatusLabel(statusCode: Int): String = when (statusCode) {
        0 -> "Nominal"
        1 -> "Light Throttle"
        2 -> "Moderate Throttle"
        3 -> "Severe Throttle"
        4 -> "Critical"
        5 -> "Emergency"
        6 -> "Shutdown"
        else -> "Nominal"
    }

    fun shouldShowDualCellOemHint(
        manufacturer: String,
        dualCellEnabled: Boolean,
        isCharging: Boolean,
        wattsEstimate: Double,
        voltageVolts: Double
    ): Boolean {
        if (dualCellEnabled || !isCharging) return false
        if (wattsEstimate !in 9.5..26.0 || voltageVolts !in 3.5..4.7) return false
        val brand = manufacturer.lowercase()
        return listOf("realme", "oppo", "oneplus", "vivo", "iqoo", "xiaomi", "poco", "redmi")
            .any { brand.contains(it) }
    }
}

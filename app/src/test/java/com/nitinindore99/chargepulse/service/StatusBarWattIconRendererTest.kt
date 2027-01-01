package com.nitinindore99.chargepulse.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StatusBarWattIconRendererTest {

    @Test
    fun `formats high wattage as number only without decimals`() {
        val spec = StatusBarWattIconRenderer.formatIconText(27.4, isCharging = true)
        assertEquals("27", spec.topLine)
        assertNull(spec.bottomLine)
    }

    @Test
    fun `formats single digit wattage with one decimal and no unit label`() {
        val spec = StatusBarWattIconRenderer.formatIconText(4.64, isCharging = true)
        assertEquals("4.6", spec.topLine)
        assertNull(spec.bottomLine)
    }

    @Test
    fun `formats negative discharging wattage cleanly without unit label`() {
        val spec = StatusBarWattIconRenderer.formatIconText(-2.3, isCharging = false)
        assertEquals("-2.3", spec.topLine)
        assertNull(spec.bottomLine)
    }

    @Test
    fun `formats near-zero wattage as 0 without unit label`() {
        val spec = StatusBarWattIconRenderer.formatIconText(0.2, isCharging = false)
        assertEquals("0", spec.topLine)
        assertNull(spec.bottomLine)
    }
}

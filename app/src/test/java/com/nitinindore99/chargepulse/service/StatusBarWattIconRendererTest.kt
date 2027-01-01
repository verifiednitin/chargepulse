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

    @Test
    fun `assigns green above 20W black for 10 to 20W and red below 10W`() {
        assertEquals(StatusBarWattIconRenderer.COLOR_FAST_GREEN, StatusBarWattIconRenderer.iconColorForWatts(20.1))
        assertEquals(StatusBarWattIconRenderer.COLOR_FAST_GREEN, StatusBarWattIconRenderer.iconColorForWatts(45.0))
        assertEquals(StatusBarWattIconRenderer.COLOR_MID_BLACK, StatusBarWattIconRenderer.iconColorForWatts(20.0))
        assertEquals(StatusBarWattIconRenderer.COLOR_MID_BLACK, StatusBarWattIconRenderer.iconColorForWatts(14.4))
        assertEquals(StatusBarWattIconRenderer.COLOR_MID_BLACK, StatusBarWattIconRenderer.iconColorForWatts(10.0))
        assertEquals(StatusBarWattIconRenderer.COLOR_SLOW_RED, StatusBarWattIconRenderer.iconColorForWatts(9.9))
        assertEquals(StatusBarWattIconRenderer.COLOR_SLOW_RED, StatusBarWattIconRenderer.iconColorForWatts(0.0))
    }
}

package com.custom.dynamicisland.charging

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BatteryMathTest {

    @Test
    fun normalizesMicroampsAndMilliampsAndSign() {
        assertEquals(3250.0, BatteryMath.normalizeCurrentMa(3_250_000L), 0.01)
        assertEquals(3250.0, BatteryMath.normalizeCurrentMa(-3_250_000L), 0.01)
        assertEquals(2400.0, BatteryMath.normalizeCurrentMa(-2400L), 0.01)
        assertEquals(0.0, BatteryMath.normalizeCurrentMa(Long.MIN_VALUE), 0.01)
    }

    @Test
    fun computesWattsAndDualCellMultiplier() {
        assertEquals(18.0, BatteryMath.computeWatts(4000, 4500.0, 1), 0.01)
        assertEquals(36.0, BatteryMath.computeWatts(4000, 4500.0, 2), 0.01)
        assertEquals(0.0, BatteryMath.computeWatts(0, 4500.0, 1), 0.01)
    }

    @Test
    fun compactFormatsFitHostLimit() {
        val snap = BatterySnapshot(
            percent = 78,
            isCharging = true,
            isFull = false,
            pluggedLabel = "AC",
            temperatureC = 34.2,
            voltageMv = 4210,
            currentMa = 5320.0,
            watts = 22.4,
            healthLabel = "Good",
            etaMinutes = 35,
        )
        assertEquals("78% 34° 22.4W", BatteryMath.formatCompact(snap, CompactStyle.MINIMAL, false))
        assertEquals("78% 34.2° 22.4W", BatteryMath.formatCompact(snap, CompactStyle.DECIMAL_TEMP, false))
        assertEquals("78% · 22W", BatteryMath.formatCompact(snap, CompactStyle.ULTRA, false))

        CompactStyle.entries.forEach { style ->
            val text = BatteryMath.formatCompact(snap, style, useFahrenheit = true)
            assertTrue("Compact text too long (${text.length}): $text", text.length <= 24)
        }
    }

    @Test
    fun formatsEtaCleanly() {
        assertEquals("1h 15m left", BatteryMath.formatEta(75))
        assertEquals("2h left", BatteryMath.formatEta(120))
        assertEquals("18m left", BatteryMath.formatEta(18))
        assertEquals(null, BatteryMath.formatEta(-1))
    }
}

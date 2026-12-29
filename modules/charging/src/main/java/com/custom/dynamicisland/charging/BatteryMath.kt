package com.custom.dynamicisland.charging

import kotlin.math.abs
import kotlin.math.roundToInt
import java.util.Locale

enum class CompactStyle(val id: String, val label: String) {
    MINIMAL("minimal", "78% 34° 22.4W"),
    DECIMAL_TEMP("decimal", "78% 34.2° 22.4W"),
    ULTRA("ultra", "78% · 22W");

    companion object {
        fun fromId(id: String?): CompactStyle = entries.firstOrNull { it.id == id } ?: MINIMAL
    }
}

data class BatterySnapshot(
    val percent: Int,
    val isCharging: Boolean,
    val isFull: Boolean,
    val pluggedLabel: String,
    val temperatureC: Double,
    val voltageMv: Int,
    val currentMa: Double,
    val watts: Double,
    val healthLabel: String,
    val etaMinutes: Int?,
)

object BatteryMath {
    /**
     * Normalize raw BATTERY_PROPERTY_CURRENT_NOW to milliamps (mA).
     * Most devices report microamps (µA), e.g. 3_200_000, while a few OEMs report milliamps (mA), e.g. 3200.
     * Sign convention also varies across kernels (positive vs negative when charging).
     */
    fun normalizeCurrentMa(rawCurrent: Long): Double {
        if (rawCurrent == Long.MIN_VALUE || rawCurrent == Int.MIN_VALUE.toLong()) return 0.0
        val magnitude = abs(rawCurrent.toDouble())
        return if (magnitude > 20_000.0) magnitude / 1000.0 else magnitude
    }

    /** Compute real-time power delivery in watts from battery voltage (mV) and current (mA). */
    fun computeWatts(voltageMv: Int, currentMa: Double, dualCellMultiplier: Int = 1): Double {
        if (voltageMv <= 0 || currentMa <= 0.0) return 0.0
        val multiplier = dualCellMultiplier.coerceIn(1, 2)
        return (voltageMv / 1000.0) * (currentMa / 1000.0) * multiplier
    }

    fun cToF(c: Double): Double = c * 9.0 / 5.0 + 32.0

    fun formatWatts(watts: Double, decimals: Int = 1): String {
        if (watts <= 0.05) return "0W"
        return if (decimals <= 0) {
            "${watts.roundToInt()}W"
        } else {
            String.format(Locale.US, "%.1fW", watts)
        }
    }

    fun formatTemp(tempC: Double, useFahrenheit: Boolean, decimals: Int = 0): String {
        val value = if (useFahrenheit) cToF(tempC) else tempC
        return if (decimals <= 0) {
            "${value.roundToInt()}°"
        } else {
            String.format(Locale.US, "%.1f°", value)
        }
    }

    fun formatTempWithUnit(tempC: Double, useFahrenheit: Boolean): String {
        val value = if (useFahrenheit) cToF(tempC) else tempC
        val unit = if (useFahrenheit) "°F" else "°C"
        return String.format(Locale.US, "%.1f%s", value, unit)
    }

    /**
     * Format the compact island pill text (must stay <= 24 chars per host IslandContract).
     * Always prioritizes battery %, temperature, and watts so it stays as small as possible.
     */
    fun formatCompact(
        snapshot: BatterySnapshot,
        style: CompactStyle,
        useFahrenheit: Boolean,
    ): String {
        val raw = when (style) {
            CompactStyle.MINIMAL ->
                "${snapshot.percent}% ${formatTemp(snapshot.temperatureC, useFahrenheit, 0)} ${formatWatts(snapshot.watts, 1)}"
            CompactStyle.DECIMAL_TEMP ->
                "${snapshot.percent}% ${formatTemp(snapshot.temperatureC, useFahrenheit, 1)} ${formatWatts(snapshot.watts, 1)}"
            CompactStyle.ULTRA ->
                "${snapshot.percent}% · ${formatWatts(snapshot.watts, 0)}"
        }
        return raw.take(24)
    }

    fun accentFor(snapshot: BatterySnapshot): Int = when {
        snapshot.isFull -> 0xFF0A84FF.toInt()          // Blue when full
        snapshot.temperatureC >= 42.0 -> 0xFFFF453A.toInt() // Red when hot
        snapshot.temperatureC >= 38.0 -> 0xFFFF9F0A.toInt() // Amber when warm
        snapshot.watts >= 18.0 -> 0xFF30D158.toInt()        // Bright green when fast charging
        else -> 0xFF34C759.toInt()                          // Green when normal charging
    }

    fun titleFor(snapshot: BatterySnapshot): String = when {
        snapshot.isFull -> "Full · ${snapshot.percent}%"
        snapshot.isCharging && snapshot.watts >= 18.0 -> "Fast charging · ${snapshot.percent}%"
        snapshot.isCharging -> "Charging · ${snapshot.percent}%"
        else -> "Battery · ${snapshot.percent}%"
    }

    fun formatEta(minutes: Int?): String? {
        if (minutes == null || minutes <= 0) return null
        val h = minutes / 60
        val m = minutes % 60
        return when {
            h > 0 && m > 0 -> "${h}h ${m}m left"
            h > 0 -> "${h}h left"
            else -> "${m}m left"
        }
    }

    fun bodyFor(snapshot: BatterySnapshot, useFahrenheit: Boolean): String {
        val parts = mutableListOf(
            formatWatts(snapshot.watts, 1),
            formatTempWithUnit(snapshot.temperatureC, useFahrenheit),
            String.format(Locale.US, "%.2fV", snapshot.voltageMv / 1000.0),
            "${snapshot.currentMa.roundToInt()} mA",
        )
        if (snapshot.isCharging && snapshot.pluggedLabel.isNotEmpty()) {
            parts.add(snapshot.pluggedLabel)
        }
        formatEta(snapshot.etaMinutes)?.let { if (snapshot.isCharging && !snapshot.isFull) parts.add(it) }
        return parts.joinToString(" · ")
    }
}

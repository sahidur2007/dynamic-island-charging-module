package com.custom.dynamicisland.charging

import android.content.Context

object Prefs {
    private fun sp(c: Context) = c.getSharedPreferences("charging_prefs", Context.MODE_PRIVATE)

    fun compactStyle(c: Context): CompactStyle =
        CompactStyle.fromId(sp(c).getString("compact_style", CompactStyle.MINIMAL.id))

    fun setCompactStyle(c: Context, style: CompactStyle) {
        sp(c).edit().putString("compact_style", style.id).apply()
    }

    fun useFahrenheit(c: Context): Boolean = sp(c).getBoolean("use_fahrenheit", false)

    fun setUseFahrenheit(c: Context, value: Boolean) {
        sp(c).edit().putBoolean("use_fahrenheit", value).apply()
    }

    fun intervalMs(c: Context): Long = sp(c).getLong("interval_ms", 2000L).coerceIn(1000L, 10_000L)

    fun setIntervalMs(c: Context, ms: Long) {
        sp(c).edit().putLong("interval_ms", ms.coerceIn(1000L, 10_000L)).apply()
    }

    /** Optional 2x multiplier for dual-cell fast-charging phones where the kernel reports half pack voltage. */
    fun dualCell(c: Context): Boolean = sp(c).getBoolean("dual_cell", false)

    fun setDualCell(c: Context, value: Boolean) {
        sp(c).edit().putBoolean("dual_cell", value).apply()
    }

    fun enabled(c: Context): Boolean = sp(c).getBoolean("module_enabled", true)

    fun setEnabled(c: Context, value: Boolean) {
        sp(c).edit().putBoolean("module_enabled", value).apply()
    }
}

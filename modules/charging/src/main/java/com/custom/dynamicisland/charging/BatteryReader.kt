package com.custom.dynamicisland.charging

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager

/** Reads real-time battery level, temperature, voltage, current, and charging power without extra permissions. */
object BatteryReader {

    fun read(context: Context, stickyIntent: Intent? = null): BatterySnapshot {
        val intent = stickyIntent
            ?: context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager

        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val percent = if (level >= 0 && scale > 0) ((level * 100f) / scale).toInt().coerceIn(0, 100) else {
            bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY).coerceIn(0, 100)
        }

        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN)
            ?: BatteryManager.BATTERY_STATUS_UNKNOWN
        val plugged = intent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        val isFull = status == BatteryManager.BATTERY_STATUS_FULL
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING || isFull || plugged != 0

        val pluggedLabel = when (plugged) {
            BatteryManager.BATTERY_PLUGGED_AC -> "AC"
            BatteryManager.BATTERY_PLUGGED_USB -> "USB"
            BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Wireless"
            BatteryManager.BATTERY_PLUGGED_DOCK -> "Dock"
            else -> if (isCharging) "Power" else ""
        }

        val tempTenthsC = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        val temperatureC = tempTenthsC / 10.0

        val voltageMv = intent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0
        val rawCurrentNow = bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
        val rawCurrentAvg = bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_AVERAGE)
        val rawCurrent = if (rawCurrentNow != 0L && rawCurrentNow != Long.MIN_VALUE && rawCurrentNow != Int.MIN_VALUE.toLong()) {
            rawCurrentNow
        } else {
            rawCurrentAvg
        }
        val currentMa = BatteryMath.normalizeCurrentMa(rawCurrent)

        val multiplier = if (Prefs.dualCell(context)) 2 else 1
        val watts = BatteryMath.computeWatts(voltageMv, currentMa, multiplier)

        val healthLabel = when (intent?.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_UNKNOWN)) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheat"
            BatteryManager.BATTERY_HEALTH_DEAD -> "Dead"
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over voltage"
            BatteryManager.BATTERY_HEALTH_COLD -> "Cold"
            else -> "Unknown"
        }

        val etaMs = if (isCharging && !isFull) {
            try { bm.computeChargeTimeRemaining() } catch (_: Throwable) { -1L }
        } else {
            -1L
        }
        val etaMinutes = if (etaMs > 0L) (etaMs / 60_000L).toInt() else null

        return BatterySnapshot(
            percent = percent,
            isCharging = isCharging,
            isFull = isFull,
            pluggedLabel = pluggedLabel,
            temperatureC = temperatureC,
            voltageMv = voltageMv,
            currentMa = currentMa,
            watts = watts,
            healthLabel = healthLabel,
            etaMinutes = etaMinutes,
        )
    }
}

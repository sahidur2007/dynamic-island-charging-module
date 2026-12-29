package com.custom.dynamicisland.charging

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Handler
import android.os.Looper
import com.ajit.dynamicisland.sdk.ActionStyle
import com.ajit.dynamicisland.sdk.IslandCard
import com.ajit.dynamicisland.sdk.IslandContract
import com.ajit.dynamicisland.sdk.IslandModuleService
import com.ajit.dynamicisland.sdk.IslandTile
import com.ajit.dynamicisland.sdk.ModuleTool

/**
 * Always-on compact Dynamic Island module for real-time charging information:
 * battery percentage, temperature, and charging power in watts.
 */
class ChargingModule : IslandModuleService() {

    private val handler = Handler(Looper.getMainLooper())
    private var receiverRegistered = false
    private var isChargingActive = false
    private var lastCardKey: String? = null
    private var lastTileKey: String? = null
    private var cardVersion = 0

    override val tools = listOf(
        ModuleTool("stats", "Battery info", R.drawable.ic_bolt),
    )

    override val mainActivity: Class<*> get() = MainActivity::class.java

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_POWER_CONNECTED -> {
                    isChargingActive = true
                    updateNow(peekOnConnect = true)
                    scheduleTick()
                }
                Intent.ACTION_POWER_DISCONNECTED -> {
                    isChargingActive = false
                    stopTick()
                    removeChargingCard()
                    updateTile(BatteryReader.read(this@ChargingModule))
                }
                Intent.ACTION_BATTERY_CHANGED -> {
                    val snap = BatteryReader.read(this@ChargingModule, intent)
                    val wasCharging = isChargingActive
                    isChargingActive = snap.isCharging
                    if (isChargingActive) {
                        postChargingCard(snap, peek = !wasCharging)
                        scheduleTick()
                    } else if (wasCharging) {
                        stopTick()
                        removeChargingCard()
                    }
                    updateTile(snap)
                }
            }
        }
    }

    private val tick = object : Runnable {
        override fun run() {
            if (!island.isConnected || !Prefs.enabled(this@ChargingModule)) {
                stopTick()
                return
            }
            val snap = BatteryReader.read(this@ChargingModule)
            isChargingActive = snap.isCharging
            if (snap.isCharging) {
                postChargingCard(snap, peek = false)
                updateTile(snap)
                handler.postDelayed(this, Prefs.intervalMs(this@ChargingModule))
            } else {
                removeChargingCard()
                updateTile(snap)
            }
        }
    }

    override fun onIslandConnected() {
        instance = this
        registerBatteryReceiver()
        if (Prefs.enabled(this)) {
            updateNow(peekOnConnect = false)
        }
    }

    override fun onIslandDisconnected() {
        stopTick()
        unregisterBatteryReceiver()
    }

    override fun onDestroy() {
        stopTick()
        unregisterBatteryReceiver()
        if (instance === this) instance = null
        super.onDestroy()
    }

    override fun onToolTapped(toolId: String) {
        if (toolId == "stats") {
            previewCard(temporary = true)
        }
    }

    override fun onAction(cardId: String, actionId: String, input: String?) {
        if (actionId == IslandContract.ACTION_TAP) {
            val intent = Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(intent)
        }
    }

    fun onModuleStateChanged(enabled: Boolean) {
        if (!island.isConnected) return
        if (enabled) {
            updateNow(peekOnConnect = false)
        } else {
            stopTick()
            removeChargingCard()
        }
    }

    fun refreshFromSettings() {
        if (!island.isConnected || !Prefs.enabled(this)) return
        lastCardKey = null
        lastTileKey = null
        updateNow(peekOnConnect = false)
    }

    fun previewCard(temporary: Boolean = true) {
        if (!island.isConnected) return
        val snap = BatteryReader.read(this)
        val style = Prefs.compactStyle(this)
        val useF = Prefs.useFahrenheit(this)
        cardVersion++
        val builder = IslandCard.Builder(this, if (temporary) CARD_PREVIEW_ID else CARD_CHARGING_ID)
            .style(IslandContract.STYLE_PROGRESS)
            .title(BatteryMath.titleFor(snap))
            .text(BatteryMath.bodyFor(snap, useF))
            .compact(BatteryMath.formatCompact(snap, style, useF))
            .icon(R.drawable.ic_bolt)
            .accent(BatteryMath.accentFor(snap))
            .progress(snap.percent / 100f)
            .tapCallback()
            .action("details", "Details", ActionStyle.NORMAL)
            .version(cardVersion)
            .peek(if (temporary) 6000L else 3500L)
        if (temporary) {
            builder.expiresIn(8000L)
        }
        island.post(builder.build())
    }

    private fun updateNow(peekOnConnect: Boolean) {
        val snap = BatteryReader.read(this)
        isChargingActive = snap.isCharging
        updateTile(snap)
        if (snap.isCharging) {
            postChargingCard(snap, peek = peekOnConnect)
            scheduleTick()
        } else {
            stopTick()
            removeChargingCard()
        }
    }

    private fun postChargingCard(snap: BatterySnapshot, peek: Boolean) {
        if (!island.isConnected || !Prefs.enabled(this)) return
        val style = Prefs.compactStyle(this)
        val useF = Prefs.useFahrenheit(this)
        val compact = BatteryMath.formatCompact(snap, style, useF)
        val title = BatteryMath.titleFor(snap)
        val body = BatteryMath.bodyFor(snap, useF)
        val key = "$compact|$title|$body|${snap.isFull}"
        if (key == lastCardKey && !peek) return
        lastCardKey = key

        if (peek) cardVersion++
        val builder = IslandCard.Builder(this, CARD_CHARGING_ID)
            .style(IslandContract.STYLE_PROGRESS)
            .title(title)
            .text(body)
            .compact(compact)
            .icon(R.drawable.ic_bolt)
            .accent(BatteryMath.accentFor(snap))
            .progress(snap.percent / 100f)
            .tapCallback()
            .version(cardVersion)

        // Only peek briefly on initial plug-in so it never interrupts while charging.
        if (peek) {
            builder.peek(3500L)
        }
        island.post(builder.build())
    }

    private fun removeChargingCard() {
        lastCardKey = null
        if (island.isConnected) {
            island.remove(CARD_CHARGING_ID)
        }
    }

    private fun updateTile(snap: BatterySnapshot) {
        if (!island.isConnected) return
        val useF = Prefs.useFahrenheit(this)
        val text = if (snap.isCharging) {
            "${BatteryMath.formatWatts(snap.watts, 1)} · ${BatteryMath.formatTempWithUnit(snap.temperatureC, useF)}" +
                (if (snap.pluggedLabel.isNotEmpty()) " · ${snap.pluggedLabel}" else "")
        } else {
            "Not charging · ${BatteryMath.formatTempWithUnit(snap.temperatureC, useF)}"
        }
        val key = "${snap.percent}|$text"
        if (key == lastTileKey) return
        lastTileKey = key

        island.postTile(
            IslandTile.Builder(this)
                .title(if (snap.isCharging) "Charging · ${snap.percent}%" else "Battery · ${snap.percent}%")
                .text(text)
                .icon(R.drawable.ic_bolt)
                .tapActivity(MainActivity::class.java)
                .build()
        )
    }

    private fun scheduleTick() {
        handler.removeCallbacks(tick)
        handler.postDelayed(tick, Prefs.intervalMs(this))
    }

    private fun stopTick() {
        handler.removeCallbacks(tick)
    }

    private fun registerBatteryReceiver() {
        if (receiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
        }
        registerReceiver(batteryReceiver, filter)
        receiverRegistered = true
    }

    private fun unregisterBatteryReceiver() {
        if (!receiverRegistered) return
        try {
            unregisterReceiver(batteryReceiver)
        } catch (_: IllegalArgumentException) {
            // Already unregistered
        }
        receiverRegistered = false
    }

    companion object {
        const val CARD_CHARGING_ID = "charging"
        const val CARD_PREVIEW_ID = "charging_preview"

        @Volatile
        var instance: ChargingModule? = null
    }
}

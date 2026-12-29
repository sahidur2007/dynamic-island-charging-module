package com.custom.dynamicisland.charging

import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.materialswitch.MaterialSwitch
import java.util.Locale
import kotlin.math.roundToInt

/** Live battery dashboard & settings for the Charging Info module. */
class MainActivity : AppCompatActivity() {

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var pillPreview: TextView
    private lateinit var statusView: TextView
    private lateinit var statsView: TextView

    private val uiTick = object : Runnable {
        override fun run() {
            renderLiveStats()
            handler.postDelayed(this, Prefs.intervalMs(this@MainActivity))
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(48), dp(20), dp(32))
        }

        root.addView(TextView(this).apply {
            text = "Charging Info"
            textSize = 26f
            setTypeface(typeface, Typeface.BOLD)
        })
        root.addView(TextView(this).apply {
            text = "Compact always-on pill while charging: %, temperature, and watts."
            textSize = 14f
            alpha = 0.72f
            setPadding(0, dp(4), 0, dp(16))
        })

        // Live preview card
        val previewCard = MaterialCardView(this).apply {
            radius = dp(20).toFloat()
            cardElevation = 0f
            setContentPadding(dp(18), dp(16), dp(18), dp(16))
        }
        val previewBody = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        statusView = TextView(this).apply {
            textSize = 18f
            setTypeface(typeface, Typeface.BOLD)
        }
        pillPreview = TextView(this).apply {
            textSize = 15f
            setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
            setPadding(dp(14), dp(8), dp(14), dp(8))
            gravity = Gravity.CENTER_VERTICAL
        }
        statsView = TextView(this).apply {
            textSize = 13f
            alpha = 0.8f
            setPadding(0, dp(8), 0, 0)
            setLineSpacing(dp(3).toFloat(), 1f)
        }
        previewBody.addView(statusView)
        previewBody.addView(TextView(this).apply {
            text = "Pill preview:"
            textSize = 12f
            alpha = 0.65f
            setPadding(0, dp(10), 0, dp(2))
        })
        previewBody.addView(pillPreview)
        previewBody.addView(statsView)
        previewCard.addView(previewBody)
        root.addView(previewCard, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))

        // Preview in Island button
        root.addView(MaterialButton(this).apply {
            text = "Preview in Island (8s)"
            setOnClickListener {
                ChargingModule.instance?.previewCard(temporary = true)
            }
        }, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
            topMargin = dp(12)
        })

        // Compact format selector
        root.addView(sectionTitle("Compact pill format"))
        val styleGroup = RadioGroup(this).apply {
            orientation = RadioGroup.VERTICAL
        }
        val currentStyle = Prefs.compactStyle(this)
        CompactStyle.entries.forEach { style ->
            val rb = RadioButton(this).apply {
                text = style.label
                id = style.ordinal + 100
                isChecked = style == currentStyle
            }
            styleGroup.addView(rb)
        }
        styleGroup.setOnCheckedChangeListener { _, checkedId ->
            val picked = CompactStyle.entries.getOrNull(checkedId - 100) ?: CompactStyle.MINIMAL
            Prefs.setCompactStyle(this, picked)
            ChargingModule.instance?.refreshFromSettings()
            renderLiveStats()
        }
        root.addView(styleGroup)

        // Update interval selector
        root.addView(sectionTitle("Refresh interval"))
        val intervals = listOf(1000L to "Every 1 second", 2000L to "Every 2 seconds", 5000L to "Every 5 seconds")
        val intervalGroup = RadioGroup(this).apply {
            orientation = RadioGroup.VERTICAL
        }
        val currentInterval = Prefs.intervalMs(this)
        intervals.forEachIndexed { idx, (ms, label) ->
            intervalGroup.addView(RadioButton(this).apply {
                text = label
                id = 200 + idx
                isChecked = ms == currentInterval
            })
        }
        intervalGroup.setOnCheckedChangeListener { _, checkedId ->
            val picked = intervals.getOrNull(checkedId - 200)?.first ?: 2000L
            Prefs.setIntervalMs(this, picked)
            ChargingModule.instance?.refreshFromSettings()
        }
        root.addView(intervalGroup)

        // Switches
        root.addView(sectionTitle("Display & calibration"))
        root.addView(MaterialSwitch(this).apply {
            text = "Use Fahrenheit (°F)"
            isChecked = Prefs.useFahrenheit(this@MainActivity)
            setOnCheckedChangeListener { _, checked ->
                Prefs.setUseFahrenheit(this@MainActivity, checked)
                ChargingModule.instance?.refreshFromSettings()
                renderLiveStats()
            }
        }, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))

        root.addView(MaterialSwitch(this).apply {
            text = "Dual-cell battery (2× watts)"
            isChecked = Prefs.dualCell(this@MainActivity)
            setOnCheckedChangeListener { _, checked ->
                Prefs.setDualCell(this@MainActivity, checked)
                ChargingModule.instance?.refreshFromSettings()
                renderLiveStats()
            }
        }, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
            topMargin = dp(4)
        })

        root.addView(TextView(this).apply {
            text = "Enable 2× only if your fast-charging phone (e.g. OnePlus, OPPO, realme, Xiaomi) reports half the real charging wattage."
            textSize = 12f
            alpha = 0.65f
            setPadding(0, dp(4), 0, dp(16))
        })

        setContentView(ScrollView(this).apply { addView(root) })
    }

    override fun onResume() {
        super.onResume()
        renderLiveStats()
        handler.postDelayed(uiTick, Prefs.intervalMs(this))
    }

    override fun onPause() {
        handler.removeCallbacks(uiTick)
        super.onPause()
    }

    private fun renderLiveStats() {
        val snap = BatteryReader.read(this)
        val useF = Prefs.useFahrenheit(this)
        val style = Prefs.compactStyle(this)

        statusView.text = BatteryMath.titleFor(snap)
        pillPreview.text = BatteryMath.formatCompact(snap, style, useF)
        val eta = BatteryMath.formatEta(snap.etaMinutes) ?: "—"
        statsView.text = buildString {
            appendLine("Power: ${BatteryMath.formatWatts(snap.watts, 1)}")
            appendLine("Temperature: ${BatteryMath.formatTempWithUnit(snap.temperatureC, useF)}")
            appendLine("Voltage: ${String.format(Locale.US, "%.2f V", snap.voltageMv / 1000.0)}")
            appendLine("Current: ${snap.currentMa.roundToInt()} mA")
            appendLine("Source: ${if (snap.isCharging) snap.pluggedLabel else "Battery"}")
            appendLine("Health: ${snap.healthLabel}")
            append("ETA to full: $eta")
        }
    }

    private fun sectionTitle(label: String) = TextView(this).apply {
        text = label
        textSize = 13f
        alpha = 0.7f
        setTypeface(typeface, Typeface.BOLD)
        setPadding(0, dp(20), 0, dp(6))
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}

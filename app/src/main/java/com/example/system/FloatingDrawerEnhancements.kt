package com.example.system

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.TypedValue
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.roundToInt

enum class DrawerTab(val label: String) {
    PLUGINS("PLUGINS"),
    APPS("APPS"),
    TUNING("TUNING"),
    SYSTEM("SYSTEM")
}

object FloatingDrawerEnhancements {

    fun formatHardwareProps(t: SystemTelemetry, activePkg: String?): String {
        val sb = StringBuilder()
        if (t.deviceModel.isNotBlank()) sb.append("Device: ${t.deviceModel}\n")
        if (t.androidVersion.isNotBlank()) sb.append("Android: ${t.androidVersion}\n")
        if (t.socInfo.isNotBlank()) sb.append("SoC: ${t.socInfo}\n")
        if (t.platformBoard.isNotBlank()) sb.append("Board: ${t.platformBoard}\n")
        val modes = t.supportedRefreshRates.joinToString("/") { "${it}Hz" }
        sb.append("Display: ${t.refreshRateHz.roundToInt()}Hz (Modes: $modes)\n")
        if (t.screenDensityDpi > 0) sb.append("Density: ${t.screenDensityDpi} dpi  •  ABI: ${t.abi.ifBlank { "—" }}\n")
        val cpuMhz = if (t.cpuFreqMhz > 0 && t.cpuMaxFreqMhz > 0) "${t.cpuFreqMhz}/${t.cpuMaxFreqMhz} MHz" else "—"
        sb.append("CPU: ${t.cpuCores} cores  •  $cpuMhz\n")
        sb.append("RAM: ${t.ramUsedMb} / ${t.ramTotalMb} MB (${t.ramPercent}%)\n")
        val charge = if (t.isCharging) "Charging" else "Battery"
        val volt = if (t.batteryVoltageMv > 0) " • ${t.batteryVoltageMv}mV" else ""
        sb.append("Power: ${t.batteryLevel}% ($charge)$volt\n")
        sb.append("Thermal: ${t.thermalStatusLabel}")
        if (t.batteryTempC > 0f) sb.append(" (${String.format("%.1f", t.batteryTempC)}°C)")
        if (!activePkg.isNullOrBlank()) {
            sb.append("\nGame: $activePkg")
        }
        return sb.toString()
    }

    fun vibratePulse(context: Context, durationMs: Long = 60L) {
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(durationMs)
            }
        }
    }

    fun stylePillButton(
        btn: Button,
        active: Boolean,
        activeColor: Int,
        inactiveTextColor: Int,
        radiusPx: Float,
        strokeWidthPx: Int
    ) {
        btn.setTextColor(if (active) activeColor else inactiveTextColor)
        btn.background = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            if (active) {
                intArrayOf(
                    Color.argb(92, Color.red(activeColor), Color.green(activeColor), Color.blue(activeColor)),
                    Color.argb(58, Color.red(activeColor), Color.green(activeColor), Color.blue(activeColor))
                )
            } else {
                intArrayOf(Color.argb(46, 18, 28, 44), Color.argb(32, 9, 15, 26))
            }
        ).apply {
            cornerRadius = radiusPx
            setStroke(
                strokeWidthPx,
                if (active) activeColor else Color.argb(105, 255, 255, 255)
            )
        }
    }

    fun smallChip(
        context: Context,
        label: String,
        heightPx: Int,
        marginEndPx: Int = 0,
        onClick: () -> Unit
    ): Button = Button(context).apply {
        text = label
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f)
        typeface = Typeface.DEFAULT_BOLD
        isAllCaps = false
        setPadding(0, 0, 0, 0)
        minHeight = 0
        minimumHeight = 0
        layoutParams = LinearLayout.LayoutParams(0, heightPx, 1f).apply {
            if (marginEndPx > 0) this.marginEnd = marginEndPx
        }
        setOnClickListener { onClick() }
    }

    fun sectionLabel(context: Context, text: String, color: Int, topMarginPx: Int, bottomMarginPx: Int): TextView =
        TextView(context).apply {
            this.text = text
            setTextColor(color)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.START
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = topMarginPx
                bottomMargin = bottomMarginPx
            }
        }
}

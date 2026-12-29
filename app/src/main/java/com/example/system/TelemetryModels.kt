package com.example.system

import android.graphics.drawable.Drawable

enum class BoostProfile(val label: String, val shortLabel: String) {
    ECO("Battery Saver", "ECO"),
    BALANCED("Balanced Pro", "BAL"),
    TURBO("Turbo Max", "MAX")
}

enum class DndMode(val label: String, val shortLabel: String) {
    PRIORITY("Priority Only", "PRIORITY"),
    ALARMS("Alarms Only", "ALARMS"),
    TOTAL_SILENCE("Total Silence", "SILENCE")
}

enum class CrosshairStyle(val label: String) {
    DOT("Dot"),
    CROSS("Cross"),
    RING("Ring"),
    APEX("Apex")
}

enum class GameSpaceTier(val label: String, val shortLabel: String) {
    ECO("Eco", "ECO"),
    BALANCE("Balance", "BAL"),
    RISE("Rise", "RISE"),
    DIABLO("Diablo", "DIABLO")
}

enum class ScoutFilterMode(val label: String, val shortLabel: String) {
    OFF("Off", "OFF"),
    NIGHT("Night Vision", "NIGHT"),
    WARM("Hunt Amber", "WARM"),
    CLEAR("Clarity Cool", "CLEAR")
}

enum class BarrageSpeed(val label: String, val durationMs: Long) {
    SLOW("Slow", 9000L),
    NORMAL("Normal", 6200L),
    FAST("Fast", 4200L),
    FASTER("Faster", 2800L)
}

enum class VoicePreset(
    val label: String,
    val shortLabel: String,
    val subtitle: String,
    val defaultPitchSt: Float,
    val defaultWarmth: Float,
    val defaultFxMix: Float,
    val defaultReverb: Float
) {
    NATURAL("Natural", "CLEAN", "Bypass • Studio clarity", 0f, 0f, 0f, 0f),
    PRO_DEEP("Pro Deep", "DEEP", "Broadcast chest warmth", -3.2f, -0.55f, 0.25f, 0.08f),
    FEMALE_SMOOTH("Smooth High", "HIGH", "Natural brighter tone", 4.0f, 0.45f, 0.12f, 0.06f),
    ANIME_BRIGHT("Anime Spark", "ANIME", "Light airy pitch lift", 6.2f, 0.72f, 0.20f, 0.10f),
    TACTICAL_RADIO("Squad Radio", "RADIO", "Band-pass comms grit", -0.5f, 0.15f, 0.90f, 0.04f),
    MECH_ROBOT("Cyber Mech", "MECH", "Ring-mod & comb synth", -1.8f, 0.25f, 0.85f, 0.16f),
    TITAN_DEMON("Dark Titan", "TITAN", "Sub-bass + tube drive", -7.2f, -0.82f, 0.78f, 0.28f),
    ARENA_HALL("Arena Hall", "ARENA", "Wide stadium echo", 0f, -0.10f, 0.20f, 0.72f)
}

enum class GameShortcutId(val label: String, val shortLabel: String) {
    WLAN("WLAN", "WLAN"),
    BARRAGE("Barrage\nnotification", "BARRAGE"),
    MACRO("Macro Studio", "MACRO"),
    AI_PRELAUNCH("AI Pre-launch", "PRELOAD"),
    AI_KEEP_ALIVE("AI Keep alive", "ALIVE"),
    REFRESH_RATE("Refresh rate", "HZ"),
    BYPASS_CHARGING("Bypass Charge", "BYPASS"),
    TOUCH_CONTROL("Touch control", "TOUCH"),
    WIFI_OPT("WiFi Optim", "PING"),
    DISABLE_GESTURES("Disable gestures", "NO-GEST"),
    BLOCK_QUICK("Block quick\ngestures", "EDGELOCK"),
    FLOATING_DISPLAY("Floating display", "HUD"),
    HANG_UP("Hang Up", "AFK DIM"),
    POPUP_BLOCK("Pop-up block", "POP-BLK"),
    BLOCK_CALLS("Block calls", "NO-CALL"),
    AIM_CROSSHAIR("Crosshair", "AIM"),
    SCOUT_FILTER("Scout Vision", "SCOUT"),
    SORT_SETTINGS("Sort settings", "SORT");

    companion object {
        val defaultOrder: List<GameShortcutId> = entries.toList()

        fun fromCsv(csv: String): List<GameShortcutId> {
            if (csv.isBlank()) return defaultOrder
            val parsed = csv.split(",")
                .mapNotNull { token -> runCatching { valueOf(token.trim()) }.getOrNull() }
                .distinct()
            val missing = defaultOrder.filterNot { it in parsed }
            return parsed + missing
        }

        fun toCsv(list: List<GameShortcutId>): String = list.joinToString(",") { it.name }
    }
}

data class BarrageMessage(
    val id: Long = System.currentTimeMillis(),
    val appLabel: String,
    val text: String,
    val timestampMs: Long = System.currentTimeMillis()
)

enum class MacroStepType(val label: String) {
    TAP("Tap"),
    HOLD("Hold"),
    SWIPE("Swipe"),
    DELAY("Delay")
}

data class MacroStep(
    val type: MacroStepType,
    val x: Float = 0.5f,
    val y: Float = 0.5f,
    val endX: Float = 0.5f,
    val endY: Float = 0.5f,
    val durationMs: Long = 120L,
    val delayBeforeMs: Long = 220L
)

object MacroStepSerializer {
    fun encode(steps: List<MacroStep>): String {
        return steps.joinToString(";") { s ->
            listOf(
                s.type.name,
                String.format(java.util.Locale.US, "%.4f", s.x.coerceIn(0f, 1f)),
                String.format(java.util.Locale.US, "%.4f", s.y.coerceIn(0f, 1f)),
                String.format(java.util.Locale.US, "%.4f", s.endX.coerceIn(0f, 1f)),
                String.format(java.util.Locale.US, "%.4f", s.endY.coerceIn(0f, 1f)),
                s.durationMs.coerceIn(0L, 10_000L).toString(),
                s.delayBeforeMs.coerceIn(0L, 10_000L).toString()
            ).joinToString(",")
        }
    }

    fun decode(encoded: String): List<MacroStep> {
        if (encoded.isBlank()) return emptyList()
        return encoded.split(";").mapNotNull { chunk ->
            val p = chunk.split(",")
            if (p.size < 7) return@mapNotNull null
            val type = runCatching { MacroStepType.valueOf(p[0]) }.getOrNull() ?: return@mapNotNull null
            MacroStep(
                type = type,
                x = p[1].toFloatOrNull()?.coerceIn(0f, 1f) ?: 0.5f,
                y = p[2].toFloatOrNull()?.coerceIn(0f, 1f) ?: 0.5f,
                endX = p[3].toFloatOrNull()?.coerceIn(0f, 1f) ?: 0.5f,
                endY = p[4].toFloatOrNull()?.coerceIn(0f, 1f) ?: 0.5f,
                durationMs = p[5].toLongOrNull()?.coerceIn(0L, 10_000L) ?: 120L,
                delayBeforeMs = p[6].toLongOrNull()?.coerceIn(0L, 10_000L) ?: 220L
            )
        }
    }
}

data class SystemTelemetry(
    val fps: Int = 0,
    val fpsAvg: Int = 0,
    val fpsOnePercentLow: Int = 0,
    val frameTimeMs: Float = 0f,
    val fpsHistory: List<Int> = emptyList(),
    val ramUsedMb: Long = 0L,
    val ramTotalMb: Long = 1L,
    val ramAvailableMb: Long = 0L,
    val ramPercent: Int = 0,
    val isLowMemory: Boolean = false,
    val cpuLoadPercent: Int = 0,
    val cpuFreqMhz: Int = 0,
    val cpuMaxFreqMhz: Int = 0,
    val cpuCores: Int = 1,
    val batteryLevel: Int = 100,
    val batteryTempC: Float = 0f,
    val batteryVoltageMv: Int = 0,
    val isCharging: Boolean = false,
    val thermalStatusLabel: String = "Nominal",
    val thermalLevel: Int = 0,
    val refreshRateHz: Float = 60f,
    val supportedRefreshRates: List<Int> = listOf(60),
    val pingMs: Int? = null,
    val isNetworkConnected: Boolean = false,
    val dndGranted: Boolean = false,
    val dndActive: Boolean = false,
    val usageAccessGranted: Boolean = false,
    val overlayPermissionGranted: Boolean = false,
    val overlayServiceRunning: Boolean = false,
    val barragePermissionGranted: Boolean = false,
    val deviceModel: String = "",
    val androidVersion: String = "",
    val abi: String = "",
    val socInfo: String = "",
    val platformBoard: String = "",
    val screenDensityDpi: Int = 0
) {
    val boostReadinessScore: Int
        get() {
            val ramScore = ((100 - ramPercent).coerceIn(0, 100) * 0.40f)
            val cpuScore = ((100 - cpuLoadPercent).coerceIn(0, 100) * 0.25f)
            val tempScore = when {
                batteryTempC <= 0f -> 90f
                batteryTempC <= 34f -> 100f
                batteryTempC <= 39f -> 82f
                batteryTempC <= 43f -> 60f
                else -> 35f
            } * 0.20f
            val dndBonus = if (dndActive) 15f else 8f
            return (ramScore + cpuScore + tempScore + dndBonus).toInt().coerceIn(15, 100)
        }
}

data class BoostResult(
    val freedMb: Long,
    val processesSignaled: Int,
    val ramBeforePercent: Int,
    val ramAfterPercent: Int,
    val timestampMs: Long = System.currentTimeMillis()
)

data class InstalledAppInfo(
    val packageName: String,
    val label: String,
    val isDetectedGame: Boolean,
    val icon: Drawable?,
    val systemUsageMs: Long = 0L
)

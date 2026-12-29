package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.system.BarrageSpeed
import com.example.system.CrosshairStyle
import com.example.system.DndMode
import com.example.system.GameShortcutId
import com.example.system.GameSpaceTier
import com.example.system.ScoutFilterMode
import com.example.system.VoicePreset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.apexDataStore: DataStore<Preferences> by preferencesDataStore(name = "apex_preferences")

data class ApexSettings(
    val overlayEnabled: Boolean = true,
    val overlayCompact: Boolean = true,
    val overlayOpacity: Float = 0.58f,
    val overlayShowFps: Boolean = true,
    val overlayShowRam: Boolean = true,
    val overlayShowCpu: Boolean = true,
    val overlayShowTemp: Boolean = true,
    val overlayShowBattery: Boolean = false,
    val overlayShowPing: Boolean = false,
    val overlaySnapEdge: Boolean = true,
    val gridColumns: Int = 2,
    val dndMode: DndMode = DndMode.PRIORITY,
    val autoDndOnLaunch: Boolean = true,
    val keepScreenOn: Boolean = true,
    val lockOrientation: Boolean = false,
    val hapticsEnabled: Boolean = true,
    val brightnessLockPct: Int = 0,
    val crosshairEnabled: Boolean = false,
    val crosshairStyle: CrosshairStyle = CrosshairStyle.APEX,
    val crosshairColorIndex: Int = 0,
    val crosshairSizeDp: Int = 24,
    val touchSensitivity: Float = 1.25f,
    val swipeResponsiveness: Float = 1.15f,
    val edgeGuardDp: Int = 14,
    val pointerAcceleration: Float = 0.28f,
    val aimDeadzone: Float = 0.04f,
    val boostCount: Int = 0,
    val lastBoostFreedMb: Long = 0L,
    val lastBoostTimeMs: Long = 0L,
    val hasInitialSeedDone: Boolean = false,
    val gameSpaceTier: GameSpaceTier = GameSpaceTier.RISE,
    val scoutFilterMode: ScoutFilterMode = ScoutFilterMode.OFF,
    val edgeGuardVisual: Boolean = false,
    // Barrage notification settings (matching RedMagic Barrage Studio)
    val barrageEnabled: Boolean = true,
    val barrageSpeed: BarrageSpeed = BarrageSpeed.NORMAL,
    val barrageOpacity: Float = 0.90f,
    val barrageLines: Int = 1,
    // Shortcut Sort customizable order + feature toggles
    val shortcutOrderCsv: String = GameShortcutId.toCsv(GameShortcutId.defaultOrder),
    val aiPreLaunchEnabled: Boolean = true,
    val disableGesturesEnabled: Boolean = false,
    val blockQuickGesturesEnabled: Boolean = false,
    val popUpBlockEnabled: Boolean = false,
    val blockCallsEnabled: Boolean = false,
    val hangUpDimEnabled: Boolean = false,
    val gameBlockEnabled: Boolean = false,
    val hasCompletedPermissionOnboarding: Boolean = false,
    // Realistic Voice Changer settings
    val voicePreset: VoicePreset = VoicePreset.NATURAL,
    val voicePitchSt: Float = 0f,
    val voiceWarmth: Float = 0f,
    val voiceFxMix: Float = 0f,
    val voiceReverb: Float = 0f,
    // Quick small-window app launcher settings
    val quickLaunchAppsCsv: String = "",
    val popupWindowSize: Int = 1,
    val popupLaunchAdjacent: Boolean = false,
    val activeMacroId: Long = 0L
)

class ApexPreferences(private val context: Context) {

    private object Keys {
        val OVERLAY_ENABLED = booleanPreferencesKey("overlay_enabled")
        val OVERLAY_COMPACT = booleanPreferencesKey("overlay_compact")
        val OVERLAY_OPACITY = floatPreferencesKey("overlay_opacity")
        val OVERLAY_SHOW_FPS = booleanPreferencesKey("overlay_show_fps")
        val OVERLAY_SHOW_RAM = booleanPreferencesKey("overlay_show_ram")
        val OVERLAY_SHOW_CPU = booleanPreferencesKey("overlay_show_cpu")
        val OVERLAY_SHOW_TEMP = booleanPreferencesKey("overlay_show_temp")
        val OVERLAY_SHOW_BATTERY = booleanPreferencesKey("overlay_show_battery")
        val OVERLAY_SHOW_PING = booleanPreferencesKey("overlay_show_ping")
        val OVERLAY_SNAP_EDGE = booleanPreferencesKey("overlay_snap_edge")
        val GRID_COLUMNS = intPreferencesKey("grid_columns")
        val DND_MODE = stringPreferencesKey("dnd_mode")
        val AUTO_DND_ON_LAUNCH = booleanPreferencesKey("auto_dnd_on_launch")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val LOCK_ORIENTATION = booleanPreferencesKey("lock_orientation")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val BRIGHTNESS_LOCK_PCT = intPreferencesKey("brightness_lock_pct")
        val CROSSHAIR_ENABLED = booleanPreferencesKey("crosshair_enabled")
        val CROSSHAIR_STYLE = stringPreferencesKey("crosshair_style")
        val CROSSHAIR_COLOR_INDEX = intPreferencesKey("crosshair_color_index")
        val CROSSHAIR_SIZE_DP = intPreferencesKey("crosshair_size_dp")
        val TOUCH_SENSITIVITY = floatPreferencesKey("touch_sensitivity")
        val SWIPE_RESPONSIVENESS = floatPreferencesKey("swipe_responsiveness")
        val EDGE_GUARD_DP = intPreferencesKey("edge_guard_dp")
        val POINTER_ACCEL = floatPreferencesKey("pointer_accel")
        val AIM_DEADZONE = floatPreferencesKey("aim_deadzone")
        val BOOST_COUNT = intPreferencesKey("boost_count")
        val LAST_BOOST_FREED_MB = longPreferencesKey("last_boost_freed_mb")
        val LAST_BOOST_TIME_MS = longPreferencesKey("last_boost_time_ms")
        val HAS_INITIAL_SEED = booleanPreferencesKey("has_initial_seed")
        val GAME_SPACE_TIER = stringPreferencesKey("game_space_tier")
        val SCOUT_FILTER_MODE = stringPreferencesKey("scout_filter_mode")
        val EDGE_GUARD_VISUAL = booleanPreferencesKey("edge_guard_visual")
        val BARRAGE_ENABLED = booleanPreferencesKey("barrage_enabled")
        val BARRAGE_SPEED = stringPreferencesKey("barrage_speed")
        val BARRAGE_OPACITY = floatPreferencesKey("barrage_opacity")
        val BARRAGE_LINES = intPreferencesKey("barrage_lines")
        val SHORTCUT_ORDER_CSV = stringPreferencesKey("shortcut_order_csv")
        val AI_PRELAUNCH_ENABLED = booleanPreferencesKey("ai_prelaunch_enabled")
        val DISABLE_GESTURES_ENABLED = booleanPreferencesKey("disable_gestures_enabled")
        val BLOCK_QUICK_GESTURES_ENABLED = booleanPreferencesKey("block_quick_gestures_enabled")
        val POPUP_BLOCK_ENABLED = booleanPreferencesKey("popup_block_enabled")
        val BLOCK_CALLS_ENABLED = booleanPreferencesKey("block_calls_enabled")
        val HANG_UP_DIM_ENABLED = booleanPreferencesKey("hang_up_dim_enabled")
        val GAME_BLOCK_ENABLED = booleanPreferencesKey("game_block_enabled")
        val HAS_COMPLETED_PERMISSION_ONBOARDING = booleanPreferencesKey("has_completed_permission_onboarding")
        val VOICE_PRESET = stringPreferencesKey("voice_preset")
        val VOICE_PITCH_ST = floatPreferencesKey("voice_pitch_st")
        val VOICE_WARMTH = floatPreferencesKey("voice_warmth")
        val VOICE_FX_MIX = floatPreferencesKey("voice_fx_mix")
        val VOICE_REVERB = floatPreferencesKey("voice_reverb")
        val QUICK_LAUNCH_APPS_CSV = stringPreferencesKey("quick_launch_apps_csv")
        val POPUP_WINDOW_SIZE = intPreferencesKey("popup_window_size")
        val POPUP_LAUNCH_ADJACENT = booleanPreferencesKey("popup_launch_adjacent")
        val ACTIVE_MACRO_ID = longPreferencesKey("active_macro_id")
    }

    private fun readSettings(prefs: Preferences): ApexSettings = ApexSettings(
        overlayEnabled = prefs[Keys.OVERLAY_ENABLED] ?: true,
        overlayCompact = prefs[Keys.OVERLAY_COMPACT] ?: true,
        overlayOpacity = (prefs[Keys.OVERLAY_OPACITY] ?: 0.58f).coerceIn(0.25f, 0.95f),
        overlayShowFps = prefs[Keys.OVERLAY_SHOW_FPS] ?: true,
        overlayShowRam = prefs[Keys.OVERLAY_SHOW_RAM] ?: true,
        overlayShowCpu = prefs[Keys.OVERLAY_SHOW_CPU] ?: true,
        overlayShowTemp = prefs[Keys.OVERLAY_SHOW_TEMP] ?: true,
        overlayShowBattery = prefs[Keys.OVERLAY_SHOW_BATTERY] ?: false,
        overlayShowPing = prefs[Keys.OVERLAY_SHOW_PING] ?: false,
        overlaySnapEdge = prefs[Keys.OVERLAY_SNAP_EDGE] ?: true,
        gridColumns = (prefs[Keys.GRID_COLUMNS] ?: 2).coerceIn(2, 3),
        dndMode = runCatching {
            DndMode.valueOf(prefs[Keys.DND_MODE] ?: DndMode.PRIORITY.name)
        }.getOrDefault(DndMode.PRIORITY),
        autoDndOnLaunch = prefs[Keys.AUTO_DND_ON_LAUNCH] ?: true,
        keepScreenOn = prefs[Keys.KEEP_SCREEN_ON] ?: true,
        lockOrientation = prefs[Keys.LOCK_ORIENTATION] ?: false,
        hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
        brightnessLockPct = prefs[Keys.BRIGHTNESS_LOCK_PCT] ?: 0,
        crosshairEnabled = prefs[Keys.CROSSHAIR_ENABLED] ?: false,
        crosshairStyle = runCatching {
            CrosshairStyle.valueOf(prefs[Keys.CROSSHAIR_STYLE] ?: CrosshairStyle.APEX.name)
        }.getOrDefault(CrosshairStyle.APEX),
        crosshairColorIndex = prefs[Keys.CROSSHAIR_COLOR_INDEX] ?: 0,
        crosshairSizeDp = (prefs[Keys.CROSSHAIR_SIZE_DP] ?: 24).coerceIn(14, 46),
        touchSensitivity = (prefs[Keys.TOUCH_SENSITIVITY] ?: 1.25f).coerceIn(0.5f, 2.5f),
        swipeResponsiveness = (prefs[Keys.SWIPE_RESPONSIVENESS] ?: 1.15f).coerceIn(0.5f, 2.5f),
        edgeGuardDp = (prefs[Keys.EDGE_GUARD_DP] ?: 14).coerceIn(0, 40),
        pointerAcceleration = (prefs[Keys.POINTER_ACCEL] ?: 0.28f).coerceIn(0f, 1f),
        aimDeadzone = (prefs[Keys.AIM_DEADZONE] ?: 0.04f).coerceIn(0f, 0.25f),
        boostCount = prefs[Keys.BOOST_COUNT] ?: 0,
        lastBoostFreedMb = prefs[Keys.LAST_BOOST_FREED_MB] ?: 0L,
        lastBoostTimeMs = prefs[Keys.LAST_BOOST_TIME_MS] ?: 0L,
        hasInitialSeedDone = prefs[Keys.HAS_INITIAL_SEED] ?: false,
        gameSpaceTier = runCatching {
            GameSpaceTier.valueOf(prefs[Keys.GAME_SPACE_TIER] ?: GameSpaceTier.RISE.name)
        }.getOrDefault(GameSpaceTier.RISE),
        scoutFilterMode = runCatching {
            ScoutFilterMode.valueOf(prefs[Keys.SCOUT_FILTER_MODE] ?: ScoutFilterMode.OFF.name)
        }.getOrDefault(ScoutFilterMode.OFF),
        edgeGuardVisual = prefs[Keys.EDGE_GUARD_VISUAL] ?: false,
        barrageEnabled = prefs[Keys.BARRAGE_ENABLED] ?: true,
        barrageSpeed = runCatching {
            BarrageSpeed.valueOf(prefs[Keys.BARRAGE_SPEED] ?: BarrageSpeed.NORMAL.name)
        }.getOrDefault(BarrageSpeed.NORMAL),
        barrageOpacity = (prefs[Keys.BARRAGE_OPACITY] ?: 0.90f).coerceIn(0.20f, 1.0f),
        barrageLines = (prefs[Keys.BARRAGE_LINES] ?: 1).coerceIn(1, 3),
        shortcutOrderCsv = prefs[Keys.SHORTCUT_ORDER_CSV] ?: GameShortcutId.toCsv(GameShortcutId.defaultOrder),
        aiPreLaunchEnabled = prefs[Keys.AI_PRELAUNCH_ENABLED] ?: true,
        disableGesturesEnabled = prefs[Keys.DISABLE_GESTURES_ENABLED] ?: false,
        blockQuickGesturesEnabled = prefs[Keys.BLOCK_QUICK_GESTURES_ENABLED] ?: false,
        popUpBlockEnabled = prefs[Keys.POPUP_BLOCK_ENABLED] ?: false,
        blockCallsEnabled = prefs[Keys.BLOCK_CALLS_ENABLED] ?: false,
        hangUpDimEnabled = prefs[Keys.HANG_UP_DIM_ENABLED] ?: false,
        gameBlockEnabled = prefs[Keys.GAME_BLOCK_ENABLED] ?: false,
        hasCompletedPermissionOnboarding = prefs[Keys.HAS_COMPLETED_PERMISSION_ONBOARDING] ?: false,
        voicePreset = runCatching {
            VoicePreset.valueOf(prefs[Keys.VOICE_PRESET] ?: VoicePreset.NATURAL.name)
        }.getOrDefault(VoicePreset.NATURAL),
        voicePitchSt = (prefs[Keys.VOICE_PITCH_ST] ?: 0f).coerceIn(-12f, 12f),
        voiceWarmth = (prefs[Keys.VOICE_WARMTH] ?: 0f).coerceIn(-1f, 1f),
        voiceFxMix = (prefs[Keys.VOICE_FX_MIX] ?: 0f).coerceIn(0f, 1f),
        voiceReverb = (prefs[Keys.VOICE_REVERB] ?: 0f).coerceIn(0f, 1f),
        quickLaunchAppsCsv = prefs[Keys.QUICK_LAUNCH_APPS_CSV] ?: "",
        popupWindowSize = (prefs[Keys.POPUP_WINDOW_SIZE] ?: 1).coerceIn(0, 2),
        popupLaunchAdjacent = prefs[Keys.POPUP_LAUNCH_ADJACENT] ?: false,
        activeMacroId = prefs[Keys.ACTIVE_MACRO_ID] ?: 0L
    )

    val settingsFlow: Flow<ApexSettings> = context.apexDataStore.data.map(::readSettings)

    suspend fun update(block: (ApexSettings) -> ApexSettings) {
        context.apexDataStore.edit { prefs ->
            val next = block(readSettings(prefs))
            prefs[Keys.OVERLAY_ENABLED] = next.overlayEnabled
            prefs[Keys.OVERLAY_COMPACT] = next.overlayCompact
            prefs[Keys.OVERLAY_OPACITY] = next.overlayOpacity
            prefs[Keys.OVERLAY_SHOW_FPS] = next.overlayShowFps
            prefs[Keys.OVERLAY_SHOW_RAM] = next.overlayShowRam
            prefs[Keys.OVERLAY_SHOW_CPU] = next.overlayShowCpu
            prefs[Keys.OVERLAY_SHOW_TEMP] = next.overlayShowTemp
            prefs[Keys.OVERLAY_SHOW_BATTERY] = next.overlayShowBattery
            prefs[Keys.OVERLAY_SHOW_PING] = next.overlayShowPing
            prefs[Keys.OVERLAY_SNAP_EDGE] = next.overlaySnapEdge
            prefs[Keys.GRID_COLUMNS] = next.gridColumns
            prefs[Keys.DND_MODE] = next.dndMode.name
            prefs[Keys.AUTO_DND_ON_LAUNCH] = next.autoDndOnLaunch
            prefs[Keys.KEEP_SCREEN_ON] = next.keepScreenOn
            prefs[Keys.LOCK_ORIENTATION] = next.lockOrientation
            prefs[Keys.HAPTICS_ENABLED] = next.hapticsEnabled
            prefs[Keys.BRIGHTNESS_LOCK_PCT] = next.brightnessLockPct
            prefs[Keys.CROSSHAIR_ENABLED] = next.crosshairEnabled
            prefs[Keys.CROSSHAIR_STYLE] = next.crosshairStyle.name
            prefs[Keys.CROSSHAIR_COLOR_INDEX] = next.crosshairColorIndex
            prefs[Keys.CROSSHAIR_SIZE_DP] = next.crosshairSizeDp
            prefs[Keys.TOUCH_SENSITIVITY] = next.touchSensitivity
            prefs[Keys.SWIPE_RESPONSIVENESS] = next.swipeResponsiveness
            prefs[Keys.EDGE_GUARD_DP] = next.edgeGuardDp
            prefs[Keys.POINTER_ACCEL] = next.pointerAcceleration
            prefs[Keys.AIM_DEADZONE] = next.aimDeadzone
            prefs[Keys.BOOST_COUNT] = next.boostCount
            prefs[Keys.LAST_BOOST_FREED_MB] = next.lastBoostFreedMb
            prefs[Keys.LAST_BOOST_TIME_MS] = next.lastBoostTimeMs
            prefs[Keys.HAS_INITIAL_SEED] = next.hasInitialSeedDone
            prefs[Keys.GAME_SPACE_TIER] = next.gameSpaceTier.name
            prefs[Keys.SCOUT_FILTER_MODE] = next.scoutFilterMode.name
            prefs[Keys.EDGE_GUARD_VISUAL] = next.edgeGuardVisual
            prefs[Keys.BARRAGE_ENABLED] = next.barrageEnabled
            prefs[Keys.BARRAGE_SPEED] = next.barrageSpeed.name
            prefs[Keys.BARRAGE_OPACITY] = next.barrageOpacity
            prefs[Keys.BARRAGE_LINES] = next.barrageLines
            prefs[Keys.SHORTCUT_ORDER_CSV] = next.shortcutOrderCsv
            prefs[Keys.AI_PRELAUNCH_ENABLED] = next.aiPreLaunchEnabled
            prefs[Keys.DISABLE_GESTURES_ENABLED] = next.disableGesturesEnabled
            prefs[Keys.BLOCK_QUICK_GESTURES_ENABLED] = next.blockQuickGesturesEnabled
            prefs[Keys.POPUP_BLOCK_ENABLED] = next.popUpBlockEnabled
            prefs[Keys.BLOCK_CALLS_ENABLED] = next.blockCallsEnabled
            prefs[Keys.HANG_UP_DIM_ENABLED] = next.hangUpDimEnabled
            prefs[Keys.GAME_BLOCK_ENABLED] = next.gameBlockEnabled
            prefs[Keys.HAS_COMPLETED_PERMISSION_ONBOARDING] = next.hasCompletedPermissionOnboarding
            prefs[Keys.VOICE_PRESET] = next.voicePreset.name
            prefs[Keys.VOICE_PITCH_ST] = next.voicePitchSt
            prefs[Keys.VOICE_WARMTH] = next.voiceWarmth
            prefs[Keys.VOICE_FX_MIX] = next.voiceFxMix
            prefs[Keys.VOICE_REVERB] = next.voiceReverb
            prefs[Keys.QUICK_LAUNCH_APPS_CSV] = next.quickLaunchAppsCsv
            prefs[Keys.POPUP_WINDOW_SIZE] = next.popupWindowSize
            prefs[Keys.POPUP_LAUNCH_ADJACENT] = next.popupLaunchAdjacent
            prefs[Keys.ACTIVE_MACRO_ID] = next.activeMacroId
        }
    }
}

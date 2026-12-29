package com.example.ui.screens

import android.content.Context
import android.media.AudioManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DeveloperBoard
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Nightlight
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ApexSettings
import com.example.data.GameSessionEntity
import com.example.system.CrosshairStyle
import com.example.system.GameSpaceTier
import com.example.system.ScoutFilterMode
import com.example.system.SystemTelemetry
import com.example.ui.components.FpsSparklineChart
import com.example.ui.components.GlassContainer
import com.example.ui.components.MetricProgressBar
import com.example.ui.components.crosshairPaletteColor
import com.example.ui.components.gameSpaceTierColor
import com.example.ui.components.glassBorderBrush
import com.example.ui.formatPlaytime
import com.example.ui.formatRelativeTime
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.ElectricLime
import com.example.ui.theme.InkOnAccent
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.ShieldCrimson
import com.example.ui.theme.TacticalBorder
import com.example.ui.theme.TelemetryBigStyle
import com.example.ui.theme.TelemetryMedStyle
import com.example.ui.theme.ThermalAmber
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HudTelemetryScreen(
    telemetry: SystemTelemetry,
    settings: ApexSettings,
    sessions: List<GameSessionEntity>,
    isBoosting: Boolean,
    onBoostNow: () -> Unit,
    onUpdateSettings: ((ApexSettings) -> ApexSettings) -> Unit,
    onGrantOverlayPermission: () -> Unit,
    onToggleSystemOverlay: () -> Unit,
    onOpenBarrageSheet: () -> Unit,
    onOpenShortcutSort: () -> Unit,
    onToggleHangUpDim: () -> Unit,
    onGrantUsageAccess: () -> Unit,
    onClearSessions: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val audioManager = remember(context) { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVolume = remember(audioManager) { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    var mediaVolume by remember { mutableIntStateOf(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)) }
    var savedVolumeBeforeMute by remember { mutableIntStateOf(-1) }

    val fpsColor = when {
        telemetry.fps >= 55 -> ElectricLime
        telemetry.fps >= 38 -> ThermalAmber
        else -> ShieldCrimson
    }
    val activeTierColor = gameSpaceTierColor(settings.gameSpaceTier)

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Transparent),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column {
                Text("PERFORMANCE HUD", style = MaterialTheme.typography.headlineMedium, color = InkPrimary)
                Text(
                    text = "Real-time Choreographer frame monitor & Game Space plugin studio",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary
                )
            }
        }

        item {
            GlassContainer(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), topAlpha = 0.18f, bottomAlpha = 0.05f) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column {
                            Text("LIVE FRAME RATE", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("${telemetry.fps}", style = TelemetryBigStyle, color = fpsColor)
                                Text("FPS", style = MaterialTheme.typography.labelLarge, color = InkSecondary, modifier = Modifier.padding(bottom = 6.dp))
                            }
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(CyberCyan.copy(alpha = 0.18f))
                                .border(1.dp, glassBorderBrush(CyberCyan, 0.55f), RoundedCornerShape(12.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text("${telemetry.refreshRateHz.roundToInt()} Hz", style = MaterialTheme.typography.labelLarge, color = CyberCyan)
                        }
                    }

                    FpsSparklineChart(
                        history = telemetry.fpsHistory,
                        maxScaleFps = telemetry.supportedRefreshRates.maxOrNull()?.coerceAtLeast(60) ?: 120,
                        lineColor = fpsColor,
                        modifier = Modifier.fillMaxWidth().height(104.dp)
                    )

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        HudSubMetric("AVG FPS", "${telemetry.fpsAvg}", InkPrimary)
                        HudSubMetric("1% LOW", "${telemetry.fpsOnePercentLow}", ThermalAmber)
                        HudSubMetric("FRAME TIME", "${String.format("%.1f", telemetry.frameTimeMs)} ms", CyberCyan)
                    }
                }
            }
        }

        // RedMagic Game Space Plugins Card
        item {
            GlassContainer(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                accent = activeTierColor.copy(alpha = 0.72f),
                topAlpha = 0.18f,
                bottomAlpha = 0.05f
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Tune, contentDescription = null, tint = activeTierColor)
                            Column {
                                Text("GAME SPACE PLUGINS", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                                Text("Tier accent, Scout display filter & live audio", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                            }
                        }
                        Box(
                            modifier = Modifier
                                .width(6.dp)
                                .height(30.dp)
                                .clip(CircleShape)
                                .background(activeTierColor)
                        )
                    }

                    Text("PERFORMANCE TIER", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        GameSpaceTier.entries.forEach { tier ->
                            val selected = settings.gameSpaceTier == tier
                            val c = gameSpaceTierColor(tier)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (selected) c else Color.White.copy(alpha = 0.09f))
                                    .border(
                                        width = 1.dp,
                                        color = if (selected) c else Color.White.copy(alpha = 0.22f),
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .clickable { onUpdateSettings { it.copy(gameSpaceTier = tier) } }
                                    .testTag("hud_tier_${tier.name.lowercase()}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = tier.shortLabel,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = if (selected) InkOnAccent else InkPrimary,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    Text("SCOUT DISPLAY FILTER", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ScoutFilterMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.scoutFilterMode == mode,
                                onClick = { onUpdateSettings { it.copy(scoutFilterMode = mode) } },
                                label = { Text(mode.label, style = MaterialTheme.typography.labelLarge) },
                                modifier = Modifier.testTag("hud_scout_${mode.name.lowercase()}"),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CyberCyan.copy(alpha = 0.24f),
                                    selectedLabelColor = CyberCyan,
                                    containerColor = Color.White.copy(alpha = 0.08f)
                                )
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val isMuted = mediaVolume == 0
                        IconButton(
                            onClick = {
                                val cur = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                                if (cur > 0) {
                                    savedVolumeBeforeMute = cur
                                    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, 0, 0)
                                } else {
                                    val restore = if (savedVolumeBeforeMute > 0) savedVolumeBeforeMute else (maxVolume / 2).coerceAtLeast(1)
                                    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, restore, 0)
                                }
                                mediaVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                            },
                            modifier = Modifier.testTag("hud_media_mute_button")
                        ) {
                            Icon(
                                imageVector = if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = if (isMuted) "Unmute media audio" else "Mute media audio",
                                tint = if (isMuted) ThermalAmber else CyberCyan
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Media Volume", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                                Text(
                                    text = if (isMuted) "MUTED" else "${(mediaVolume * 100f / maxVolume).roundToInt()}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isMuted) ThermalAmber else CyberCyan
                                )
                            }
                            Slider(
                                value = mediaVolume.toFloat(),
                                onValueChange = { v ->
                                    val target = v.roundToInt().coerceIn(0, maxVolume)
                                    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
                                    mediaVolume = target
                                },
                                valueRange = 0f..maxVolume.toFloat(),
                                modifier = Modifier.testTag("hud_media_volume_slider"),
                                colors = SliderDefaults.colors(
                                    thumbColor = CyberCyan,
                                    activeTrackColor = CyberCyan,
                                    inactiveTrackColor = TacticalBorder
                                )
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        QuickSpaceActionTile(
                            icon = Icons.Rounded.Campaign,
                            label = "Barrage",
                            active = settings.barrageEnabled,
                            accent = CyberCyan,
                            testTag = "hud_open_barrage_button",
                            modifier = Modifier.weight(1f),
                            onClick = onOpenBarrageSheet
                        )
                        QuickSpaceActionTile(
                            icon = Icons.Rounded.GridView,
                            label = "Sort Grid",
                            active = false,
                            accent = ElectricLime,
                            testTag = "hud_open_shortcut_sort_button",
                            modifier = Modifier.weight(1f),
                            onClick = onOpenShortcutSort
                        )
                        QuickSpaceActionTile(
                            icon = Icons.Rounded.Nightlight,
                            label = "Hang Up",
                            active = settings.hangUpDimEnabled,
                            accent = ThermalAmber,
                            testTag = "hud_toggle_hangup_button",
                            modifier = Modifier.weight(1f),
                            onClick = onToggleHangUpDim
                        )
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    HardwareGlassCard(
                        icon = Icons.Rounded.Memory,
                        title = "RAM USAGE",
                        bigValue = "${telemetry.ramPercent}%",
                        subtitle = "${telemetry.ramUsedMb} / ${telemetry.ramTotalMb} MB",
                        fraction = telemetry.ramPercent / 100f,
                        accent = if (telemetry.ramPercent > 82) ShieldCrimson else CyberCyan,
                        modifier = Modifier.weight(1f)
                    )
                    HardwareGlassCard(
                        icon = Icons.Rounded.Speed,
                        title = "CPU LOAD",
                        bigValue = "${telemetry.cpuLoadPercent}%",
                        subtitle = if (telemetry.cpuFreqMhz > 0) "${telemetry.cpuFreqMhz} MHz • ${telemetry.cpuCores}c"
                        else "${telemetry.cpuCores} cores active",
                        fraction = telemetry.cpuLoadPercent / 100f,
                        accent = if (telemetry.cpuLoadPercent > 85) ThermalAmber else ElectricLime,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    HardwareGlassCard(
                        icon = Icons.Rounded.Thermostat,
                        title = "THERMAL",
                        bigValue = if (telemetry.batteryTempC > 0f) "${String.format("%.1f", telemetry.batteryTempC)}°C" else "—",
                        subtitle = "OS State: ${telemetry.thermalStatusLabel}",
                        fraction = ((telemetry.batteryTempC - 20f) / 30f).coerceIn(0f, 1f),
                        accent = when {
                            telemetry.batteryTempC >= 43f -> ShieldCrimson
                            telemetry.batteryTempC >= 38f -> ThermalAmber
                            else -> ElectricLime
                        },
                        modifier = Modifier.weight(1f)
                    )
                    HardwareGlassCard(
                        icon = if (telemetry.isCharging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryStd,
                        title = "BATTERY",
                        bigValue = "${telemetry.batteryLevel}%",
                        subtitle = if (telemetry.isCharging) "Charging • ${telemetry.batteryVoltageMv}mV"
                        else "${telemetry.batteryVoltageMv} mV",
                        fraction = telemetry.batteryLevel / 100f,
                        accent = if (telemetry.batteryLevel <= 20) ShieldCrimson else ElectricLime,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Read-only Hardware & System Prop Specs Card
                GlassContainer(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), topAlpha = 0.14f, bottomAlpha = 0.04f) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.DeveloperBoard, contentDescription = null, tint = ElectricLime, modifier = Modifier.size(18.dp))
                            Text("DEVICE & SYSTEM PROPS", style = MaterialTheme.typography.labelLarge, color = InkPrimary)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            PropCell("CHIPSET", telemetry.socInfo.ifBlank { "—" }, Modifier.weight(1f))
                            PropCell("BOARD", telemetry.platformBoard.ifBlank { "—" }, Modifier.weight(1f))
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            PropCell("ABI", telemetry.abi.ifBlank { "—" }, Modifier.weight(1f))
                            PropCell("DENSITY", if (telemetry.screenDensityDpi > 0) "${telemetry.screenDensityDpi} dpi" else "—", Modifier.weight(1f))
                            PropCell("MODES", telemetry.supportedRefreshRates.joinToString("/") { "${it}" } + "Hz", Modifier.weight(1f))
                        }
                    }
                }

                GlassContainer(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), topAlpha = 0.16f, bottomAlpha = 0.05f) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Rounded.NetworkCheck, contentDescription = null, tint = CyberCyan)
                            Column {
                                Text("NETWORK LATENCY", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                                Text(
                                    text = when {
                                        !telemetry.isNetworkConnected -> "Offline"
                                        telemetry.pingMs != null -> "${telemetry.pingMs} ms"
                                        else -> "Measuring…"
                                    },
                                    style = TelemetryMedStyle,
                                    color = if ((telemetry.pingMs ?: 0) > 120) ThermalAmber else CyberCyan
                                )
                            }
                        }
                        Button(
                            onClick = onBoostNow,
                            enabled = !isBoosting,
                            modifier = Modifier.height(48.dp).testTag("hud_boost_button"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricLime.copy(alpha = 0.88f), contentColor = InkOnAccent)
                        ) {
                            Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (isBoosting) "TUNING" else "Free RAM", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }

        item {
            GlassContainer(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), topAlpha = 0.16f, bottomAlpha = 0.05f) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("GAME LAUNCHER SIDEBAR", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                            Text(
                                text = when {
                                    !telemetry.overlayPermissionGranted -> "Allow Display Over Apps to show the side bar in launcher games"
                                    !telemetry.usageAccessGranted -> "Allow Usage Access so the bar auto-shows only inside your Game Launcher apps"
                                    telemetry.overlayServiceRunning -> "Auto-detect ON — shows only when a Game Launcher app is open"
                                    else -> "Ready — toggle on to enable the normal side bar in games"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = when {
                                    telemetry.overlayServiceRunning && telemetry.usageAccessGranted -> ElectricLime
                                    !telemetry.overlayPermissionGranted || !telemetry.usageAccessGranted -> ThermalAmber
                                    else -> InkSecondary
                                }
                            )
                        }
                        Switch(
                            checked = settings.overlayEnabled && telemetry.overlayPermissionGranted,
                            onCheckedChange = { onToggleSystemOverlay() },
                            modifier = Modifier.testTag("hud_overlay_master_switch"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = InkOnAccent,
                                checkedTrackColor = ElectricLime,
                                uncheckedTrackColor = Color.White.copy(alpha = 0.12f)
                            )
                        )
                    }

                    if (!telemetry.overlayPermissionGranted) {
                        Button(
                            onClick = onGrantOverlayPermission,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("hud_grant_overlay_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ThermalAmber.copy(alpha = 0.88f),
                                contentColor = InkOnAccent
                            )
                        ) {
                            Text("Allow Display Over Other Apps", style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    if (telemetry.overlayPermissionGranted && !telemetry.usageAccessGranted) {
                        Button(
                            onClick = onGrantUsageAccess,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("hud_grant_usage_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CyberCyan.copy(alpha = 0.88f),
                                contentColor = InkOnAccent
                            )
                        ) {
                            Text("Allow Usage Access (Launcher Apps Only)", style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Snap to screen edge", style = MaterialTheme.typography.bodyMedium, color = InkPrimary)
                        Switch(
                            checked = settings.overlaySnapEdge,
                            onCheckedChange = { v -> onUpdateSettings { it.copy(overlaySnapEdge = v) } },
                            modifier = Modifier.testTag("hud_snap_edge_switch"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = InkOnAccent,
                                checkedTrackColor = CyberCyan,
                                uncheckedTrackColor = Color.White.copy(alpha = 0.12f)
                            )
                        )
                    }

                    Column {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("HUD Glass Opacity", style = MaterialTheme.typography.bodyMedium, color = InkSecondary)
                            Text("${(settings.overlayOpacity * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium, color = CyberCyan)
                        }
                        Slider(
                            value = settings.overlayOpacity,
                            onValueChange = { v -> onUpdateSettings { it.copy(overlayOpacity = v) } },
                            valueRange = 0.25f..0.95f,
                            modifier = Modifier.testTag("hud_opacity_slider"),
                            colors = SliderDefaults.colors(thumbColor = CyberCyan, activeTrackColor = CyberCyan, inactiveTrackColor = TacticalBorder)
                        )
                    }

                    Text("VISIBLE COMPACT METRICS", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OverlayGlassMetricChip("FPS", settings.overlayShowFps) { onUpdateSettings { it.copy(overlayShowFps = !it.overlayShowFps) } }
                        OverlayGlassMetricChip("RAM", settings.overlayShowRam) { onUpdateSettings { it.copy(overlayShowRam = !it.overlayShowRam) } }
                        OverlayGlassMetricChip("CPU", settings.overlayShowCpu) { onUpdateSettings { it.copy(overlayShowCpu = !it.overlayShowCpu) } }
                        OverlayGlassMetricChip("Temp", settings.overlayShowTemp) { onUpdateSettings { it.copy(overlayShowTemp = !it.overlayShowTemp) } }
                    }
                }
            }
        }

        item {
            GlassContainer(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), topAlpha = 0.16f, bottomAlpha = 0.05f) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.GpsFixed, contentDescription = null, tint = ElectricLime)
                            Column {
                                Text("TACTICAL CROSSHAIR", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                                Text("Optional centered reticle overlay", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                            }
                        }
                        Switch(
                            checked = settings.crosshairEnabled,
                            onCheckedChange = { v -> onUpdateSettings { it.copy(crosshairEnabled = v) } },
                            modifier = Modifier.testTag("hud_crosshair_switch"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = InkOnAccent,
                                checkedTrackColor = ElectricLime,
                                uncheckedTrackColor = Color.White.copy(alpha = 0.12f)
                            )
                        )
                    }

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CrosshairStyle.entries.forEach { style ->
                            FilterChip(
                                selected = settings.crosshairStyle == style,
                                onClick = { onUpdateSettings { it.copy(crosshairStyle = style) } },
                                label = { Text(style.label, style = MaterialTheme.typography.labelLarge) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ElectricLime.copy(alpha = 0.22f),
                                    selectedLabelColor = ElectricLime,
                                    containerColor = Color.White.copy(alpha = 0.08f)
                                )
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Reticle Color", style = MaterialTheme.typography.bodyMedium, color = InkSecondary)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            (0..4).forEach { idx ->
                                val c = crosshairPaletteColor(idx)
                                val selected = settings.crosshairColorIndex == idx
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(c)
                                        .border(
                                            width = if (selected) 2.5.dp else 1.dp,
                                            color = if (selected) InkPrimary else TacticalBorder,
                                            shape = CircleShape
                                        )
                                        .clickable { onUpdateSettings { it.copy(crosshairColorIndex = idx) } }
                                )
                            }
                        }
                    }

                    Column {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Reticle Size", style = MaterialTheme.typography.bodyMedium, color = InkSecondary)
                            Text("${settings.crosshairSizeDp} dp", style = MaterialTheme.typography.labelMedium, color = ElectricLime)
                        }
                        Slider(
                            value = settings.crosshairSizeDp.toFloat(),
                            onValueChange = { v -> onUpdateSettings { it.copy(crosshairSizeDp = v.roundToInt()) } },
                            valueRange = 14f..46f,
                            colors = SliderDefaults.colors(thumbColor = ElectricLime, activeTrackColor = ElectricLime, inactiveTrackColor = TacticalBorder)
                        )
                    }
                }
            }
        }

        if (sessions.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("RECENT SESSIONS", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                    IconButton(onClick = onClearSessions, modifier = Modifier.testTag("clear_sessions_button")) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = "Clear session history", tint = InkSecondary)
                    }
                }
            }
            items(sessions.take(8), key = { it.id }) { session ->
                GlassContainer(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), topAlpha = 0.14f, bottomAlpha = 0.04f) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(session.gameName, style = MaterialTheme.typography.titleSmall, color = InkPrimary)
                            Text("${formatRelativeTime(session.startedAt)} • ${session.boostProfile}", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(formatPlaytime(session.durationMs), style = MaterialTheme.typography.labelLarge, color = ElectricLime)
                            Text("${session.avgFpsSnapshot} FPS avg", style = MaterialTheme.typography.labelSmall, color = CyberCyan)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PropCell(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = InkSecondary)
        Text(value, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium), color = InkPrimary, maxLines = 1)
    }
}

@Composable
private fun HudSubMetric(label: String, value: String, color: Color) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = InkSecondary)
        Text(value, style = TelemetryMedStyle, color = color)
    }
}

@Composable
private fun HardwareGlassCard(
    icon: ImageVector,
    title: String,
    bigValue: String,
    subtitle: String,
    fraction: Float,
    accent: Color,
    modifier: Modifier = Modifier
) {
    GlassContainer(modifier = modifier, shape = RoundedCornerShape(20.dp), topAlpha = 0.16f, bottomAlpha = 0.05f) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                Text(title, style = MaterialTheme.typography.labelSmall, color = InkSecondary)
            }
            Text(bigValue, style = TelemetryMedStyle.copy(fontWeight = FontWeight.Bold), color = InkPrimary)
            MetricProgressBar(fraction = fraction, color = accent, modifier = Modifier.fillMaxWidth().height(6.dp))
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = InkSecondary, maxLines = 1)
        }
    }
}

@Composable
private fun OverlayGlassMetricChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, style = MaterialTheme.typography.labelLarge) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = CyberCyan.copy(alpha = 0.24f),
            selectedLabelColor = CyberCyan,
            containerColor = Color.White.copy(alpha = 0.08f)
        )
    )
}

@Composable
private fun QuickSpaceActionTile(
    icon: ImageVector,
    label: String,
    active: Boolean,
    accent: Color,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .height(52.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (active) accent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.08f))
            .border(1.dp, if (active) accent else Color.White.copy(alpha = 0.22f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Icon(icon, contentDescription = label, tint = if (active) accent else InkPrimary, modifier = Modifier.size(18.dp))
            Text(label, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = if (active) accent else InkPrimary)
        }
    }
}

package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DoNotDisturbOff
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.ScreenLockRotation
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.ApexSettings
import com.example.data.GameProfileEntity
import com.example.system.DndMode
import com.example.system.SystemTelemetry
import com.example.ui.components.GlassContainer
import com.example.ui.formatPlaytime
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.ElectricLime
import com.example.ui.theme.InkOnAccent
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.ShieldCrimson
import com.example.ui.theme.TacticalBorder
import com.example.ui.theme.ThermalAmber
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShieldSettingsScreen(
    telemetry: SystemTelemetry,
    settings: ApexSettings,
    profiles: List<GameProfileEntity>,
    onToggleDnd: () -> Unit,
    onSetDndMode: (DndMode) -> Unit,
    onOpenDndSettings: () -> Unit,
    onOpenUsageSettings: () -> Unit,
    onUpdateSettings: ((ApexSettings) -> ApexSettings) -> Unit,
    modifier: Modifier = Modifier
) {
    val totalTrackedMs = profiles.sumOf { it.trackedPlaytimeMs }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Transparent),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column {
                Text("SHIELD & SYSTEM", style = MaterialTheme.typography.headlineMedium, color = InkPrimary)
                Text(
                    text = "Do Not Disturb blocking, focus guards, usage access & hardware profile",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary
                )
            }
        }

        item {
            GlassContainer(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                accent = if (telemetry.dndActive) ShieldCrimson else null,
                tint = if (telemetry.dndActive) ShieldCrimson else Color.White,
                topAlpha = if (telemetry.dndActive) 0.22f else 0.16f,
                bottomAlpha = if (telemetry.dndActive) 0.08f else 0.05f
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (telemetry.dndActive) Icons.Rounded.DoNotDisturbOn else Icons.Rounded.DoNotDisturbOff,
                                contentDescription = null,
                                tint = if (telemetry.dndActive) ShieldCrimson else InkSecondary,
                                modifier = Modifier.size(26.dp)
                            )
                            Column {
                                Text("DO NOT DISTURB SHIELD", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                                Text(
                                    text = when {
                                        !telemetry.dndGranted -> "Requires Notification Policy permission"
                                        telemetry.dndActive -> "Blocking alerts (${settings.dndMode.label})"
                                        else -> "Notifications currently allowed"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (telemetry.dndActive) ShieldCrimson else InkSecondary
                                )
                            }
                        }
                        if (telemetry.dndGranted) {
                            Switch(
                                checked = telemetry.dndActive,
                                onCheckedChange = { onToggleDnd() },
                                modifier = Modifier.testTag("shield_dnd_switch"),
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = InkPrimary,
                                    checkedTrackColor = ShieldCrimson,
                                    uncheckedTrackColor = Color.White.copy(alpha = 0.12f)
                                )
                            )
                        }
                    }

                    if (!telemetry.dndGranted) {
                        Button(
                            onClick = onOpenDndSettings,
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("grant_dnd_access_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ShieldCrimson.copy(alpha = 0.85f), contentColor = InkPrimary)
                        ) {
                            Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Grant DND Access", style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    Text("SILENCE PROFILE", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DndMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.dndMode == mode,
                                onClick = { onSetDndMode(mode) },
                                label = { Text(mode.label, style = MaterialTheme.typography.labelLarge) },
                                modifier = Modifier.testTag("dnd_mode_${mode.name.lowercase()}"),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ShieldCrimson.copy(alpha = 0.24f),
                                    selectedLabelColor = ShieldCrimson,
                                    containerColor = Color.White.copy(alpha = 0.08f)
                                )
                            )
                        }
                    }

                    HorizontalDivider(color = Color.White.copy(alpha = 0.14f))

                    ShieldGlassToggleRow(
                        icon = Icons.Rounded.DoNotDisturbOn,
                        title = "Auto-DND on game launch",
                        subtitle = "Automatically silence notifications when launching Arena games",
                        checked = settings.autoDndOnLaunch,
                        accent = ShieldCrimson,
                        testTag = "shield_auto_dnd_switch",
                        onToggle = { onUpdateSettings { it.copy(autoDndOnLaunch = !it.autoDndOnLaunch) } }
                    )
                }
            }
        }

        item {
            GlassContainer(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), topAlpha = 0.16f, bottomAlpha = 0.05f) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("DISPLAY & FOCUS GUARDS", style = MaterialTheme.typography.titleMedium, color = InkPrimary)

                    ShieldGlassToggleRow(Icons.Rounded.WbSunny, "Keep screen awake", "Prevents screen timeout while using Goat Game Space", settings.keepScreenOn, ElectricLime, "shield_keep_awake_switch") {
                        onUpdateSettings { it.copy(keepScreenOn = !it.keepScreenOn) }
                    }
                    ShieldGlassToggleRow(Icons.Rounded.ScreenLockRotation, "Lock orientation", "Locks current portrait/landscape orientation inside app", settings.lockOrientation, CyberCyan, "shield_lock_rotation_switch") {
                        onUpdateSettings { it.copy(lockOrientation = !it.lockOrientation) }
                    }
                    ShieldGlassToggleRow(Icons.Rounded.Vibration, "Tactical haptics", "Subtle haptic pulses on boost and quick toggles", settings.hapticsEnabled, ThermalAmber, "shield_haptics_switch") {
                        onUpdateSettings { it.copy(hapticsEnabled = !it.hapticsEnabled) }
                    }
                    ShieldGlassToggleRow(Icons.Rounded.Memory, "AI Pre-launch boost", "Automatically frees RAM before launching Arena games", settings.aiPreLaunchEnabled, ElectricLime, "shield_prelaunch_switch") {
                        onUpdateSettings { it.copy(aiPreLaunchEnabled = !it.aiPreLaunchEnabled) }
                    }
                    ShieldGlassToggleRow(Icons.Rounded.Settings, "Disable edge gestures", "Applies Android edge gesture exclusion guards", settings.disableGesturesEnabled, ThermalAmber, "shield_disable_gestures_switch") {
                        onUpdateSettings { it.copy(disableGesturesEnabled = !it.disableGesturesEnabled) }
                    }
                    ShieldGlassToggleRow(Icons.Rounded.DoNotDisturbOff, "Pop-up & call blocking", "Uses DND Alarms Only when launching protected games", settings.blockCallsEnabled, ShieldCrimson, "shield_block_calls_switch") {
                        onUpdateSettings { it.copy(blockCallsEnabled = !it.blockCallsEnabled) }
                    }

                    HorizontalDivider(color = Color.White.copy(alpha = 0.14f))

                    Column {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.Brightness6, contentDescription = null, tint = ThermalAmber, modifier = Modifier.size(18.dp))
                                Text("Window Brightness Lock", style = MaterialTheme.typography.titleSmall, color = InkPrimary)
                            }
                            Text(
                                text = if (settings.brightnessLockPct == 0) "System Auto" else "${settings.brightnessLockPct}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = ThermalAmber
                            )
                        }
                        Slider(
                            value = settings.brightnessLockPct.toFloat(),
                            onValueChange = { v ->
                                val rounded = v.roundToInt()
                                val snapped = if (rounded < 15) 0 else rounded
                                onUpdateSettings { it.copy(brightnessLockPct = snapped) }
                            },
                            valueRange = 0f..100f,
                            modifier = Modifier.testTag("shield_brightness_slider"),
                            colors = SliderDefaults.colors(thumbColor = ThermalAmber, activeTrackColor = ThermalAmber, inactiveTrackColor = TacticalBorder)
                        )
                    }
                }
            }
        }

        item {
            GlassContainer(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), topAlpha = 0.16f, bottomAlpha = 0.05f) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Schedule, contentDescription = null, tint = CyberCyan)
                            Column {
                                Text("PLAYTIME TRACKING", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                                Text(
                                    text = if (telemetry.usageAccessGranted) "OS Usage Access granted" else "Using Apex launch session tracking",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (telemetry.usageAccessGranted) ElectricLime else InkSecondary
                                )
                            }
                        }
                        if (telemetry.usageAccessGranted) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = "Granted", tint = ElectricLime)
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Total Arena playtime", style = MaterialTheme.typography.bodyMedium, color = InkSecondary)
                        Text(formatPlaytime(totalTrackedMs), style = MaterialTheme.typography.labelLarge, color = CyberCyan)
                    }

                    if (!telemetry.usageAccessGranted) {
                        GlassContainer(
                            shape = RoundedCornerShape(14.dp),
                            accent = CyberCyan,
                            tint = CyberCyan,
                            topAlpha = 0.18f,
                            bottomAlpha = 0.06f,
                            onClick = onOpenUsageSettings,
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("grant_usage_access_button")
                        ) {
                            Row(modifier = Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                                Text("Grant Usage Access for 30-Day OS Stats", style = MaterialTheme.typography.labelLarge, color = CyberCyan)
                            }
                        }
                    }
                }
            }
        }

        item {
            GlassContainer(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), topAlpha = 0.16f, bottomAlpha = 0.05f) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Memory, contentDescription = null, tint = ElectricLime)
                        Text("DEVICE HARDWARE PROFILE", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                    }
                    SpecGlassRow("Device", telemetry.deviceModel)
                    SpecGlassRow("OS Build", telemetry.androidVersion)
                    SpecGlassRow("Architecture", telemetry.abi)
                    SpecGlassRow("CPU Cores", "${telemetry.cpuCores} cores")
                    SpecGlassRow("Peak CPU Freq", if (telemetry.cpuMaxFreqMhz > 0) "${telemetry.cpuMaxFreqMhz} MHz" else "Protected by OS")
                    SpecGlassRow("Total Memory", "${telemetry.ramTotalMb} MB")
                    SpecGlassRow("Refresh Modes", telemetry.supportedRefreshRates.joinToString(" / ") { "${it}Hz" })
                    SpecGlassRow("Boost Runs", "${settings.boostCount} optimizations")
                }
            }
        }
    }
}

@Composable
private fun ShieldGlassToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    accent: Color,
    testTag: String,
    onToggle: () -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f).padding(end = 8.dp)
        ) {
            Icon(icon, contentDescription = null, tint = if (checked) accent else InkSecondary, modifier = Modifier.size(20.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall, color = InkPrimary)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = InkSecondary)
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = { onToggle() },
            modifier = Modifier.testTag(testTag),
            colors = SwitchDefaults.colors(
                checkedThumbColor = InkOnAccent,
                checkedTrackColor = accent,
                uncheckedTrackColor = Color.White.copy(alpha = 0.12f)
            )
        )
    }
}

@Composable
private fun SpecGlassRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = InkSecondary)
        Text(value, style = MaterialTheme.typography.labelMedium, color = InkPrimary)
    }
}

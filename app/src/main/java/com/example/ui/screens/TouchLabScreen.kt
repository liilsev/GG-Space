package com.example.ui.screens

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ApexSettings
import com.example.data.MacroEntity
import com.example.ui.components.GlassContainer
import com.example.ui.components.MacroStudioSection
import com.example.ui.components.VoiceChangerSection
import com.example.ui.components.glassBorderBrush
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.ElectricLime
import com.example.ui.theme.InkOnAccent
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.ShieldCrimson
import com.example.ui.theme.TacticalBorder
import com.example.ui.theme.TelemetryMedStyle
import com.example.ui.theme.ThermalAmber
import kotlin.math.hypot
import kotlin.math.roundToInt

private data class TouchPreset(
    val name: String,
    val sensitivity: Float,
    val swipe: Float,
    val edgeGuard: Int,
    val accel: Float,
    val deadzone: Float
)

private val TouchPresets = listOf(
    TouchPreset("Sniper", 0.85f, 0.90f, 18, 0.08f, 0.08f),
    TouchPreset("Balanced", 1.25f, 1.15f, 14, 0.28f, 0.04f),
    TouchPreset("Rapid", 1.75f, 1.65f, 10, 0.55f, 0.02f),
    TouchPreset("MOBA", 1.45f, 1.35f, 22, 0.20f, 0.05f)
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TouchLabScreen(
    settings: ApexSettings,
    macros: List<MacroEntity>,
    showMacros: Boolean,
    onToggleShowMacros: (Boolean) -> Unit,
    onUpdateSettings: ((ApexSettings) -> ApexSettings) -> Unit,
    onApplyPreset: (String, Float, Float, Int, Float, Float) -> Unit,
    onSaveMacro: (MacroEntity) -> Unit,
    onDeleteMacro: (Long) -> Unit,
    onToggleMacroFavorite: (MacroEntity) -> Unit,
    onSetActiveMacro: (Long) -> Unit,
    onMarkMacroRun: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val trail = remember { mutableStateListOf<Offset>() }
    var activePointers by remember { mutableIntStateOf(0) }
    var measuredHz by remember { mutableIntStateOf(0) }
    var swipeVelocityPx by remember { mutableFloatStateOf(0f) }
    var rawPos by remember { mutableStateOf<Offset?>(null) }
    var scaledPos by remember { mutableStateOf<Offset?>(null) }
    var edgeBlocked by remember { mutableStateOf(false) }
    var lastEventMs by remember { mutableLongStateOf(0L) }
    var eventCountWindow by remember { mutableIntStateOf(0) }
    var windowStartMs by remember { mutableLongStateOf(0L) }
    var showVoice by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Transparent),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Column {
                    Text(
                        text = when {
                            showVoice -> "VOICE CHANGER"
                            showMacros -> "MACRO STUDIO"
                            else -> "TOUCH LAB"
                        },
                        style = MaterialTheme.typography.headlineMedium,
                        color = InkPrimary
                    )
                    Text(
                        text = when {
                            showVoice -> "Real-time DSP vocal presets, headset monitor & WAV share"
                            showMacros -> "Record timed touch combos, test replay visuals & save to library"
                            else -> "Fine-grained touch sensitivity profiles & clear glass response tester"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary
                    )
                }

                // Clear-glass mode switcher: Touch | Macros | Voice
                GlassContainer(shape = RoundedCornerShape(18.dp), topAlpha = 0.16f, bottomAlpha = 0.05f) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        LabModeTab(
                            icon = Icons.Rounded.TouchApp,
                            label = "Touch",
                            selected = !showMacros && !showVoice,
                            accent = CyberCyan,
                            testTag = "lab_tab_touch",
                            modifier = Modifier.weight(1f),
                            onClick = { showVoice = false; onToggleShowMacros(false) }
                        )
                        LabModeTab(
                            icon = Icons.Rounded.AutoAwesome,
                            label = "Macros",
                            selected = showMacros && !showVoice,
                            accent = ElectricLime,
                            testTag = "lab_tab_macros",
                            modifier = Modifier.weight(1f),
                            onClick = { showVoice = false; onToggleShowMacros(true) }
                        )
                        LabModeTab(
                            icon = Icons.Rounded.GraphicEq,
                            label = "Voice",
                            selected = showVoice,
                            accent = ThermalAmber,
                            testTag = "lab_tab_voice",
                            modifier = Modifier.weight(1f),
                            onClick = { showVoice = true }
                        )
                    }
                }
            }
        }

        if (showVoice) {
            item {
                VoiceChangerSection(
                    settings = settings,
                    onUpdateSettings = onUpdateSettings
                )
            }
        } else if (showMacros) {
            item {
                MacroStudioSection(
                    macros = macros,
                    activeMacroId = settings.activeMacroId,
                    onSaveMacro = onSaveMacro,
                    onDeleteMacro = onDeleteMacro,
                    onToggleFavorite = onToggleMacroFavorite,
                    onSetActiveMacro = onSetActiveMacro,
                    onMarkMacroRun = onMarkMacroRun
                )
            }
        } else {
            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TouchPresets.forEach { preset ->
                        val active = kotlin.math.abs(settings.touchSensitivity - preset.sensitivity) < 0.03f &&
                            settings.edgeGuardDp == preset.edgeGuard
                        FilterChip(
                            selected = active,
                            onClick = {
                                onApplyPreset(preset.name, preset.sensitivity, preset.swipe, preset.edgeGuard, preset.accel, preset.deadzone)
                            },
                            label = { Text(preset.name, style = MaterialTheme.typography.labelLarge) },
                            modifier = Modifier.testTag("touch_preset_${preset.name.lowercase()}"),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CyberCyan.copy(alpha = 0.24f),
                                selectedLabelColor = CyberCyan,
                                containerColor = Color.White.copy(alpha = 0.08f)
                            )
                        )
                    }
                }
            }

            item {
                GlassContainer(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), topAlpha = 0.17f, bottomAlpha = 0.05f) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Rounded.TouchApp, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(18.dp))
                                Text("LIVE RESPONSE PAD", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                            }
                            if (edgeBlocked) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(ThermalAmber.copy(alpha = 0.22f))
                                        .border(1.dp, glassBorderBrush(ThermalAmber, 0.55f), RoundedCornerShape(8.dp))
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text("EDGE GUARDED", style = MaterialTheme.typography.labelSmall, color = ThermalAmber)
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(210.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(Color.Black.copy(alpha = 0.22f))
                                .border(1.dp, glassBorderBrush(CyberCyan, 0.35f), RoundedCornerShape(18.dp))
                                .testTag("touch_test_pad")
                                .pointerInput(
                                    settings.touchSensitivity,
                                    settings.swipeResponsiveness,
                                    settings.edgeGuardDp,
                                    settings.aimDeadzone,
                                    settings.pointerAcceleration
                                ) {
                                    val edgePx = settings.edgeGuardDp.dp.toPx()
                                    val center = Offset(size.width / 2f, size.height / 2f)
                                    awaitEachGesture {
                                        var prevOffset: Offset? = null
                                        while (true) {
                                            val event = awaitPointerEvent()
                                            val pressed = event.changes.filter { it.pressed }
                                            activePointers = pressed.size
                                            if (pressed.isEmpty()) {
                                                edgeBlocked = false
                                                break
                                            }
                                            val p = pressed.first()
                                            val pos = p.position
                                            p.consume()

                                            val inEdge = pos.x < edgePx || pos.x > size.width - edgePx
                                            edgeBlocked = inEdge

                                            val now = SystemClock.elapsedRealtime()
                                            if (windowStartMs == 0L || now - windowStartMs >= 500L) {
                                                if (windowStartMs != 0L) {
                                                    measuredHz = ((eventCountWindow * 1000f) / (now - windowStartMs)).roundToInt()
                                                }
                                                windowStartMs = now
                                                eventCountWindow = 0
                                            }
                                            eventCountWindow++

                                            if (prevOffset != null && lastEventMs > 0L) {
                                                val dt = ((now - lastEventMs) / 1000f).coerceAtLeast(0.004f)
                                                val dist = hypot(pos.x - prevOffset.x, pos.y - prevOffset.y)
                                                swipeVelocityPx = (dist / dt) * settings.swipeResponsiveness
                                            }
                                            lastEventMs = now
                                            prevOffset = pos

                                            if (!inEdge) {
                                                rawPos = pos
                                                val delta = pos - center
                                                val distNorm = (hypot(delta.x, delta.y) / (size.width / 2f)).coerceIn(0f, 1f)
                                                if (distNorm > settings.aimDeadzone) {
                                                    val accelBoost = 1f + settings.pointerAcceleration * distNorm
                                                    val multiplier = settings.touchSensitivity * accelBoost
                                                    scaledPos = Offset(
                                                        x = (center.x + delta.x * multiplier).coerceIn(8f, size.width - 8f),
                                                        y = (center.y + delta.y * multiplier).coerceIn(8f, size.height - 8f)
                                                    )
                                                } else {
                                                    scaledPos = center
                                                }
                                                trail.add(pos)
                                                if (trail.size > 48) trail.removeAt(0)
                                            }
                                        }
                                    }
                                }
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val w = size.width
                                val h = size.height
                                val edgePx = settings.edgeGuardDp.dp.toPx()

                                val gridColor = Color.White.copy(alpha = 0.14f)
                                for (i in 1..5) drawLine(gridColor, Offset(w * i / 6f, 0f), Offset(w * i / 6f, h), 1.dp.toPx())
                                for (i in 1..3) drawLine(gridColor, Offset(0f, h * i / 4f), Offset(w, h * i / 4f), 1.dp.toPx())

                                if (edgePx > 0f) {
                                    drawRect(ThermalAmber.copy(alpha = 0.16f), Offset.Zero, Size(edgePx, h))
                                    drawRect(ThermalAmber.copy(alpha = 0.16f), Offset(w - edgePx, 0f), Size(edgePx, h))
                                }

                                val dzRadius = (w * 0.25f) * settings.aimDeadzone.coerceAtLeast(0.01f) * 2f
                                drawCircle(ShieldCrimson.copy(alpha = 0.45f), dzRadius, Offset(w / 2f, h / 2f), style = Stroke(1.2.dp.toPx()))

                                if (trail.size >= 2) {
                                    val path = Path()
                                    trail.forEachIndexed { idx, pt -> if (idx == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y) }
                                    drawPath(path, CyberCyan.copy(alpha = 0.85f), style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                                }

                                rawPos?.let { p ->
                                    drawCircle(InkPrimary.copy(alpha = 0.35f), 14.dp.toPx(), p)
                                    drawCircle(InkPrimary, 4.dp.toPx(), p)
                                }
                                scaledPos?.let { s ->
                                    rawPos?.let { p -> drawLine(ElectricLime.copy(alpha = 0.6f), p, s, 1.5.dp.toPx()) }
                                    drawCircle(ElectricLime.copy(alpha = 0.28f), 16.dp.toPx(), s)
                                    drawCircle(ElectricLime, 6.dp.toPx(), s)
                                }
                            }
                            if (rawPos == null) {
                                Text(
                                    text = "Swipe or drag here to test sensitivity\nWhite = raw finger • Lime = tuned aim output",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkSecondary,
                                    modifier = Modifier.align(Alignment.Center)
                                )
                            }
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            TouchStatReadout("POLL RATE", if (measuredHz > 0) "$measuredHz Hz" else "—", CyberCyan)
                            TouchStatReadout("POINTERS", "$activePointers", InkPrimary)
                            TouchStatReadout("SWIPE SPD", "${swipeVelocityPx.roundToInt()} px/s", ElectricLime)
                        }
                    }
                }
            }

            item {
                GlassContainer(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), topAlpha = 0.16f, bottomAlpha = 0.05f) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("FINE-GRAINED SENSITIVITY", style = MaterialTheme.typography.titleMedium, color = InkPrimary)

                        TouchGlassSlider("Touch Sensitivity Multiplier", "Overall horizontal & vertical aim responsiveness", "${String.format("%.2f", settings.touchSensitivity)}x", settings.touchSensitivity, 0.5f..2.5f, CyberCyan, "lab_touch_sensitivity_slider") { v ->
                            onUpdateSettings { it.copy(touchSensitivity = v) }
                        }
                        TouchGlassSlider("Swipe Responsiveness", "Boosts fast flick turns and camera swipes", "${String.format("%.2f", settings.swipeResponsiveness)}x", settings.swipeResponsiveness, 0.5f..2.5f, ElectricLime, "lab_swipe_slider") { v ->
                            onUpdateSettings { it.copy(swipeResponsiveness = v) }
                        }
                        TouchGlassSlider("Pointer Acceleration", "Non-linear acceleration for rapid camera pans", "${(settings.pointerAcceleration * 100).roundToInt()}%", settings.pointerAcceleration, 0f..1f, CyberCyan, "lab_accel_slider") { v ->
                            onUpdateSettings { it.copy(pointerAcceleration = v) }
                        }
                        TouchGlassSlider("Edge Accidental-Touch Guard", "Prevents palm misfires along screen borders", "${settings.edgeGuardDp} dp", settings.edgeGuardDp.toFloat(), 0f..40f, ThermalAmber, "lab_edge_guard_slider") { v ->
                            onUpdateSettings { it.copy(edgeGuardDp = v.roundToInt()) }
                        }
                        TouchGlassSlider("Aim Micro-Deadzone", "Filters tiny thumb jitter near neutral center", "${(settings.aimDeadzone * 100).roundToInt()}%", settings.aimDeadzone, 0f..0.25f, ShieldCrimson, "lab_deadzone_slider") { v ->
                            onUpdateSettings { it.copy(aimDeadzone = v) }
                        }

                        GlassContainer(
                            shape = RoundedCornerShape(14.dp),
                            topAlpha = 0.14f,
                            bottomAlpha = 0.05f,
                            onClick = {
                                trail.clear()
                                rawPos = null
                                scaledPos = null
                                onApplyPreset("Balanced", 1.25f, 1.15f, 14, 0.28f, 0.04f)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("touch_reset_button")
                        ) {
                            Row(modifier = Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, tint = InkPrimary, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Reset Defaults", style = MaterialTheme.typography.labelLarge, color = InkPrimary)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LabModeTab(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    selected: Boolean,
    accent: Color,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) accent else Color.Transparent)
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(icon, contentDescription = null, tint = if (selected) InkOnAccent else InkSecondary, modifier = Modifier.size(18.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = if (selected) InkOnAccent else InkSecondary
            )
        }
    }
}

@Composable
private fun TouchStatReadout(label: String, value: String, color: Color) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = InkSecondary)
        Text(value, style = TelemetryMedStyle.copy(fontWeight = FontWeight.Bold), color = color)
    }
}

@Composable
private fun TouchGlassSlider(
    title: String,
    description: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    accent: Color,
    testTag: String,
    onValueChange: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = InkPrimary)
                Text(description, style = MaterialTheme.typography.bodySmall, color = InkSecondary)
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(accent.copy(alpha = 0.16f))
                    .border(1.dp, glassBorderBrush(accent, 0.5f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(valueLabel, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = accent)
            }
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            modifier = Modifier.testTag(testTag),
            colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent, inactiveTrackColor = TacticalBorder)
        )
    }
}

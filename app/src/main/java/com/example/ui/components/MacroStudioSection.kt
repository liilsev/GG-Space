package com.example.ui.components

import android.os.SystemClock
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.MacroEntity
import com.example.system.MacroStep
import com.example.system.MacroStepSerializer
import com.example.system.MacroStepType
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.ElectricLime
import com.example.ui.theme.InkOnAccent
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.ShieldCrimson
import com.example.ui.theme.TacticalBorder
import com.example.ui.theme.ThermalAmber
import kotlinx.coroutines.delay
import kotlin.math.hypot
import kotlin.math.roundToInt

private val MacroCategories = listOf("Combo", "Rapid Tap", "Swipe", "Custom")
private val RepeatChoices = listOf(1, 3, 5, 10, 0) // 0 = Loop

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MacroStudioSection(
    macros: List<MacroEntity>,
    activeMacroId: Long,
    onSaveMacro: (MacroEntity) -> Unit,
    onDeleteMacro: (Long) -> Unit,
    onToggleFavorite: (MacroEntity) -> Unit,
    onSetActiveMacro: (Long) -> Unit,
    onMarkMacroRun: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val recordedSteps = remember { mutableStateListOf<MacroStep>() }
    var macroName by remember { mutableStateOf("Rapid Combo") }
    var macroCategory by remember { mutableStateOf("Combo") }
    var repeatCount by remember { mutableIntStateOf(1) }
    var speedMultiplier by remember { mutableFloatStateOf(1.0f) }

    var isRecording by remember { mutableStateOf(false) }
    var isReplaying by remember { mutableStateOf(false) }
    var replayIndex by remember { mutableIntStateOf(-1) }
    var replayCursor by remember { mutableStateOf<Offset?>(null) }
    var lastActionEndMs by remember { mutableStateOf(0L) }
    var replayPulse by remember { mutableFloatStateOf(0f) }
    val animatedPulse by animateFloatAsState(replayPulse, tween(220), label = "macroPulse")

    // Replay engine on the interactive glass pad
    LaunchedEffect(isReplaying) {
        if (!isReplaying || recordedSteps.isEmpty()) {
            replayIndex = -1
            replayCursor = null
            replayPulse = 0f
            return@LaunchedEffect
        }
        val loops = if (repeatCount <= 0) Int.MAX_VALUE else repeatCount
        var currentLoop = 0
        while (isReplaying && currentLoop < loops) {
            for (idx in recordedSteps.indices) {
                if (!isReplaying) break
                val step = recordedSteps[idx]
                replayIndex = idx
                val scaledDelay = (step.delayBeforeMs / speedMultiplier).toLong().coerceIn(40L, 4000L)
                delay(scaledDelay)
                if (!isReplaying) break
                when (step.type) {
                    MacroStepType.TAP, MacroStepType.HOLD -> {
                        replayCursor = Offset(step.x, step.y)
                        replayPulse = 1f
                        delay((step.durationMs / speedMultiplier).toLong().coerceIn(80L, 2500L))
                        replayPulse = 0f
                    }
                    MacroStepType.SWIPE -> {
                        val frames = 10
                        val perFrame = ((step.durationMs / speedMultiplier).toLong().coerceIn(120L, 2400L)) / frames
                        for (f in 0..frames) {
                            if (!isReplaying) break
                            val t = f / frames.toFloat()
                            replayCursor = Offset(
                                x = step.x + (step.endX - step.x) * t,
                                y = step.y + (step.endY - step.y) * t
                            )
                            replayPulse = 0.85f
                            delay(perFrame.coerceAtLeast(16L))
                        }
                        replayPulse = 0f
                    }
                    MacroStepType.DELAY -> {
                        replayCursor = null
                        delay((step.durationMs / speedMultiplier).toLong().coerceIn(80L, 4000L))
                    }
                }
            }
            currentLoop++
        }
        isReplaying = false
        replayIndex = -1
        replayCursor = null
        replayPulse = 0f
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Recorder & Visual Replay Pad Card
        GlassContainer(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), topAlpha = 0.17f, bottomAlpha = 0.05f) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = ElectricLime, modifier = Modifier.size(18.dp))
                        Text("MACRO RECORDER", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                when {
                                    isRecording -> ShieldCrimson.copy(alpha = 0.28f)
                                    isReplaying -> ElectricLime.copy(alpha = 0.24f)
                                    else -> Color.White.copy(alpha = 0.08f)
                                }
                            )
                            .border(
                                1.dp,
                                when {
                                    isRecording -> ShieldCrimson
                                    isReplaying -> ElectricLime
                                    else -> Color.White.copy(alpha = 0.20f)
                                },
                                RoundedCornerShape(10.dp)
                            )
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = when {
                                isRecording -> "REC • ${recordedSteps.size}"
                                isReplaying -> "STEP ${replayIndex + 1}/${recordedSteps.size}"
                                else -> "${recordedSteps.size} steps"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = when {
                                isRecording -> ShieldCrimson
                                isReplaying -> ElectricLime
                                else -> InkSecondary
                            }
                        )
                    }
                }

                // Touch Recording & Replay Canvas
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color.Black.copy(alpha = 0.26f))
                        .border(
                            width = if (isRecording) 1.6.dp else 1.dp,
                            color = when {
                                isRecording -> ShieldCrimson
                                isReplaying -> ElectricLime
                                else -> glassBorderColor()
                            },
                            shape = RoundedCornerShape(18.dp)
                        )
                        .testTag("macro_record_pad")
                        .pointerInput(isRecording) {
                            if (!isRecording) return@pointerInput
                            awaitEachGesture {
                                val firstDown = awaitPointerEvent().changes.firstOrNull { it.pressed } ?: return@awaitEachGesture
                                val downPos = firstDown.position
                                val downMs = SystemClock.elapsedRealtime()
                                val delayBefore = if (lastActionEndMs == 0L) 180L else (downMs - lastActionEndMs).coerceIn(60L, 3000L)
                                var lastPos = downPos
                                firstDown.consume()
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val active = event.changes.firstOrNull { it.pressed }
                                    if (active == null) break
                                    lastPos = active.position
                                    active.consume()
                                }
                                val upMs = SystemClock.elapsedRealtime()
                                lastActionEndMs = upMs
                                val duration = (upMs - downMs).coerceIn(60L, 3000L)
                                val dist = hypot(lastPos.x - downPos.x, lastPos.y - downPos.y)
                                val w = size.width.toFloat().coerceAtLeast(1f)
                                val h = size.height.toFloat().coerceAtLeast(1f)
                                val type = when {
                                    dist > 28f -> MacroStepType.SWIPE
                                    duration >= 320L -> MacroStepType.HOLD
                                    else -> MacroStepType.TAP
                                }
                                recordedSteps.add(
                                    MacroStep(
                                        type = type,
                                        x = (downPos.x / w).coerceIn(0.03f, 0.97f),
                                        y = (downPos.y / h).coerceIn(0.03f, 0.97f),
                                        endX = (lastPos.x / w).coerceIn(0.03f, 0.97f),
                                        endY = (lastPos.y / h).coerceIn(0.03f, 0.97f),
                                        durationMs = duration,
                                        delayBeforeMs = delayBefore
                                    )
                                )
                            }
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val w = size.width
                        val h = size.height
                        val gridColor = Color.White.copy(alpha = 0.12f)
                        for (i in 1..5) drawLine(gridColor, Offset(w * i / 6f, 0f), Offset(w * i / 6f, h), 1.dp.toPx())
                        for (i in 1..3) drawLine(gridColor, Offset(0f, h * i / 4f), Offset(w, h * i / 4f), 1.dp.toPx())

                        // Draw recorded sequence nodes & swipe vectors
                        recordedSteps.forEachIndexed { idx, step ->
                            val active = idx == replayIndex
                            val start = Offset(step.x * w, step.y * h)
                            val end = Offset(step.endX * w, step.endY * h)
                            val nodeColor = when {
                                active -> ElectricLime
                                step.type == MacroStepType.SWIPE -> CyberCyan
                                step.type == MacroStepType.HOLD -> ThermalAmber
                                else -> InkPrimary
                            }
                            if (step.type == MacroStepType.SWIPE) {
                                drawLine(nodeColor.copy(alpha = 0.8f), start, end, 3.dp.toPx(), cap = StrokeCap.Round)
                                drawCircle(nodeColor, 6.dp.toPx(), end, style = Stroke(2.dp.toPx()))
                            }
                            if (step.type != MacroStepType.DELAY) {
                                drawCircle(nodeColor.copy(alpha = if (active) 0.35f else 0.20f), if (active) 18.dp.toPx() else 12.dp.toPx(), start)
                                drawCircle(nodeColor, if (active) 6.dp.toPx() else 4.5.dp.toPx(), start)
                            }
                        }

                        // Active animated replay dot
                        replayCursor?.let { norm ->
                            val pt = Offset(norm.x * w, norm.y * h)
                            drawCircle(ElectricLime.copy(alpha = 0.28f + animatedPulse * 0.2f), (14f + animatedPulse * 14f).dp.toPx(), pt)
                            drawCircle(ElectricLime, 6.dp.toPx(), pt)
                        }
                    }

                    if (recordedSteps.isEmpty() && !isRecording) {
                        Text(
                            text = "Tap Record, then tap, hold, or swipe here\nto capture timed touch combo steps",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    } else if (isRecording && recordedSteps.isEmpty()) {
                        Text(
                            text = "Recording active — touch pad now!",
                            style = MaterialTheme.typography.labelLarge,
                            color = ShieldCrimson,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                }

                // Controls Row: Record / Play / Clear
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            isReplaying = false
                            isRecording = !isRecording
                            if (isRecording) {
                                recordedSteps.clear()
                                lastActionEndMs = 0L
                            }
                        },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("macro_record_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isRecording) ShieldCrimson else Color.White.copy(alpha = 0.14f),
                            contentColor = InkPrimary
                        )
                    ) {
                        Icon(if (isRecording) Icons.Rounded.Stop else Icons.Rounded.FiberManualRecord, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isRecording) "Stop" else "Record", style = MaterialTheme.typography.labelLarge)
                    }

                    Button(
                        onClick = {
                            isRecording = false
                            isReplaying = !isReplaying
                        },
                        enabled = recordedSteps.isNotEmpty(),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("macro_play_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricLime, contentColor = InkOnAccent)
                    ) {
                        Icon(if (isReplaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isReplaying) "Stop" else "Test", style = MaterialTheme.typography.labelLarge)
                    }

                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = 0.10f))
                            .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(14.dp))
                            .clickable {
                                recordedSteps.add(MacroStep(MacroStepType.TAP, x = 0.5f, y = 0.5f, durationMs = 110L, delayBeforeMs = 180L))
                            }
                            .testTag("macro_add_tap_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Add manual tap step", tint = CyberCyan)
                    }
                }

                // Name + Category + Repeat + Speed + Save
                OutlinedTextField(
                    value = macroName,
                    onValueChange = { macroName = it.take(28) },
                    label = { Text("Macro Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("macro_name_input"),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CyberCyan,
                        unfocusedBorderColor = TacticalBorder,
                        focusedTextColor = InkPrimary,
                        unfocusedTextColor = InkPrimary,
                        focusedLabelColor = CyberCyan,
                        unfocusedLabelColor = InkSecondary
                    )
                )

                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    MacroCategories.forEach { cat ->
                        FilterChip(
                            selected = macroCategory == cat,
                            onClick = { macroCategory = cat },
                            label = { Text(cat, style = MaterialTheme.typography.labelMedium) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CyberCyan.copy(alpha = 0.22f),
                                selectedLabelColor = CyberCyan,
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
                    Text("Repeat", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        RepeatChoices.forEach { count ->
                            val selected = repeatCount == count
                            Box(
                                modifier = Modifier
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) ElectricLime.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.08f))
                                    .border(1.dp, if (selected) ElectricLime else Color.White.copy(alpha = 0.20f), RoundedCornerShape(10.dp))
                                    .clickable { repeatCount = count }
                                    .padding(horizontal = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (count == 0) "∞" else "${count}×",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = if (selected) ElectricLime else InkPrimary
                                )
                            }
                        }
                    }
                }

                Column {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Playback Speed", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                        Text("${String.format("%.1f", speedMultiplier)}×", style = MaterialTheme.typography.labelMedium, color = CyberCyan)
                    }
                    Slider(
                        value = speedMultiplier,
                        onValueChange = { speedMultiplier = it },
                        valueRange = 0.5f..2.0f,
                        modifier = Modifier.testTag("macro_speed_slider"),
                        colors = SliderDefaults.colors(thumbColor = CyberCyan, activeTrackColor = CyberCyan, inactiveTrackColor = TacticalBorder)
                    )
                }

                Button(
                    onClick = {
                        if (recordedSteps.isNotEmpty() && macroName.isNotBlank()) {
                            onSaveMacro(
                                MacroEntity(
                                    name = macroName.trim(),
                                    category = macroCategory,
                                    stepsEncoded = MacroStepSerializer.encode(recordedSteps),
                                    repeatCount = repeatCount,
                                    speedMultiplier = speedMultiplier
                                )
                            )
                        }
                    },
                    enabled = recordedSteps.isNotEmpty() && macroName.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("macro_save_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = InkOnAccent)
                ) {
                    Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Save Macro to Library", style = MaterialTheme.typography.labelLarge)
                }

                Text(
                    text = "Play-compliant preview: macros are saved in Room, tested visually on this pad, and pinned to your Game Space drawer without risky hidden injection APIs.",
                    style = MaterialTheme.typography.labelSmall,
                    color = InkSecondary
                )
            }
        }

        // Saved Macro Library
        Text("SAVED MACROS (${macros.size})", style = MaterialTheme.typography.titleMedium, color = InkPrimary)

        if (macros.isEmpty()) {
            GlassContainer(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), topAlpha = 0.12f, bottomAlpha = 0.04f) {
                Text(
                    text = "No macros saved yet. Record a combo or tap + above, then save it here.",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary,
                    modifier = Modifier.padding(16.dp)
                )
            }
        } else {
            macros.forEach { macro ->
                val steps = remember(macro.stepsEncoded) { MacroStepSerializer.decode(macro.stepsEncoded) }
                val isPinnedActive = macro.id == activeMacroId
                GlassContainer(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    accent = if (isPinnedActive) ElectricLime else null,
                    topAlpha = 0.15f,
                    bottomAlpha = 0.05f
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(macro.name, style = MaterialTheme.typography.titleSmall, color = InkPrimary)
                                if (isPinnedActive) {
                                    Text(
                                        "PINNED",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                                        color = ElectricLime
                                    )
                                }
                            }
                            Text(
                                text = "${macro.category} • ${steps.size} steps • ${if (macro.repeatCount == 0) "Loop" else "${macro.repeatCount}×"} • ${String.format("%.1f", macro.speedMultiplier)}×",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSecondary
                            )
                        }
                        IconButton(onClick = { onToggleFavorite(macro) }, modifier = Modifier.testTag("macro_fav_${macro.id}")) {
                            Icon(
                                imageVector = if (macro.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                contentDescription = "Favorite macro",
                                tint = if (macro.isFavorite) ThermalAmber else InkSecondary
                            )
                        }
                        IconButton(
                            onClick = {
                                recordedSteps.clear()
                                recordedSteps.addAll(steps)
                                macroName = macro.name
                                macroCategory = macro.category
                                repeatCount = macro.repeatCount
                                speedMultiplier = macro.speedMultiplier
                                onSetActiveMacro(macro.id)
                                onMarkMacroRun(macro.id)
                                isRecording = false
                                isReplaying = true
                            },
                            modifier = Modifier.testTag("macro_load_run_${macro.id}")
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = "Load and test macro", tint = ElectricLime)
                        }
                        IconButton(onClick = { onDeleteMacro(macro.id) }, modifier = Modifier.testTag("macro_delete_${macro.id}")) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete macro", tint = ShieldCrimson)
                        }
                    }
                }
            }
        }
    }
}

private fun glassBorderColor(): Color = Color.White.copy(alpha = 0.24f)

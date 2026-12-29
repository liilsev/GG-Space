package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.HeadsetMic
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ApexSettings
import com.example.system.VoiceChangerEngine
import com.example.system.VoiceEngineMode
import com.example.system.VoiceParams
import com.example.system.VoicePreset
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.ElectricLime
import com.example.ui.theme.InkOnAccent
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.ShieldCrimson
import com.example.ui.theme.ThermalAmber
import kotlin.math.roundToInt

@Composable
fun VoiceChangerSection(
    settings: ApexSettings,
    onUpdateSettings: ((ApexSettings) -> ApexSettings) -> Unit
) {
    val context = LocalContext.current
    val engine = remember(context) { VoiceChangerEngine(context.applicationContext) }

    val mode by engine.mode.collectAsStateWithLifecycle()
    val level by engine.level.collectAsStateWithLifecycle()
    val recordedSec by engine.recordedDurationSec.collectAsStateWithLifecycle()
    val playProgress by engine.playbackProgress.collectAsStateWithLifecycle()
    val errorText by engine.statusError.collectAsStateWithLifecycle()

    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var pendingAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var micDeniedOnce by remember { mutableStateOf(false) }

    val micLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission = granted
        micDeniedOnce = !granted
        if (granted) {
            pendingAction?.invoke()
        }
        pendingAction = null
    }

    fun requireMic(action: () -> Unit) {
        if (hasMicPermission) {
            action()
        } else {
            pendingAction = action
            micLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val currentParams = remember(
        settings.voicePreset,
        settings.voicePitchSt,
        settings.voiceWarmth,
        settings.voiceFxMix,
        settings.voiceReverb
    ) {
        VoiceParams(
            preset = settings.voicePreset,
            pitchSt = settings.voicePitchSt,
            warmth = settings.voiceWarmth,
            fxMix = settings.voiceFxMix,
            reverb = settings.voiceReverb
        )
    }

    LaunchedEffect(currentParams) {
        engine.updateParams(currentParams)
    }

    val barHistory = remember { mutableStateListOf<Float>().apply { repeat(32) { add(0.06f) } } }
    LaunchedEffect(level, mode) {
        val v = if (mode == VoiceEngineMode.IDLE) 0.05f else level.coerceIn(0.05f, 1f)
        barHistory.add(v)
        if (barHistory.size > 32) barHistory.removeAt(0)
    }

    DisposableEffect(Unit) {
        onDispose { engine.release() }
    }

    val accentColor = when (mode) {
        VoiceEngineMode.RECORDING -> ShieldCrimson
        VoiceEngineMode.LIVE_MONITOR -> CyberCyan
        VoiceEngineMode.PLAYING -> ElectricLime
        VoiceEngineMode.IDLE -> ElectricLime
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Hero Visualizer & Transport Card
        GlassContainer(
            shape = RoundedCornerShape(24.dp),
            topAlpha = 0.18f,
            bottomAlpha = 0.06f,
            accent = if (mode != VoiceEngineMode.IDLE) accentColor else null,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(accentColor.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = accentColor)
                        }
                        Column {
                            Text(
                                text = settings.voicePreset.label,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = InkPrimary
                            )
                            Text(
                                text = when (mode) {
                                    VoiceEngineMode.RECORDING -> "Recording raw voice • ${String.format("%.1f", recordedSec)}s"
                                    VoiceEngineMode.PLAYING -> "Playing transformed • ${(playProgress * 100).roundToInt()}%"
                                    VoiceEngineMode.LIVE_MONITOR -> "Live headset monitor active"
                                    VoiceEngineMode.IDLE -> if (recordedSec > 0.1f) {
                                        "Clip ready (${String.format("%.1f", recordedSec)}s) • Tap presets live"
                                    } else {
                                        settings.voicePreset.subtitle
                                    }
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (mode != VoiceEngineMode.IDLE) accentColor else InkSecondary
                            )
                        }
                    }

                    if (recordedSec > 0.1f && mode == VoiceEngineMode.IDLE) {
                        IconButton(
                            onClick = { engine.clearRecording() },
                            modifier = Modifier.testTag("voice_clear_button")
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Clear recording", tint = InkSecondary)
                        }
                    }
                }

                // Live Reactive Glass Waveform Canvas
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.Black.copy(alpha = 0.24f))
                        .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    val count = barHistory.size.coerceAtLeast(1)
                    val gap = 4.dp.toPx()
                    val barW = ((size.width - gap * (count - 1)) / count).coerceAtLeast(2f)
                    val centerY = size.height / 2f
                    barHistory.forEachIndexed { idx, amp ->
                        val h = (amp * size.height * 0.92f).coerceAtLeast(4f)
                        val x = idx * (barW + gap)
                        val barColor = if (mode == VoiceEngineMode.IDLE) {
                            Color.White.copy(alpha = 0.24f)
                        } else {
                            accentColor.copy(alpha = (0.35f + amp * 0.65f).coerceIn(0.35f, 1f))
                        }
                        drawRoundRect(
                            color = barColor,
                            topLeft = Offset(x, centerY - h / 2f),
                            size = Size(barW, h),
                            cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                        )
                    }
                }

                if (micDeniedOnce && !hasMicPermission) {
                    Text(
                        text = "Microphone permission is needed to record or monitor your voice.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ThermalAmber
                    )
                }
                errorText?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = ShieldCrimson
                    )
                }

                // Primary Transport Row: Record / Play / Share WAV
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            if (mode == VoiceEngineMode.RECORDING) engine.stopAll()
                            else requireMic { engine.startRecording() }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (mode == VoiceEngineMode.RECORDING) ShieldCrimson else Color.White.copy(alpha = 0.16f),
                            contentColor = if (mode == VoiceEngineMode.RECORDING) Color.White else InkPrimary
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("voice_record_button")
                    ) {
                        Icon(
                            imageVector = if (mode == VoiceEngineMode.RECORDING) Icons.Rounded.Stop else Icons.Rounded.Mic,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(if (mode == VoiceEngineMode.RECORDING) "Stop" else "Record", fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = {
                            if (mode == VoiceEngineMode.PLAYING) engine.stopAll()
                            else engine.startPlayback()
                        },
                        enabled = recordedSec > 0.1f || mode == VoiceEngineMode.PLAYING,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ElectricLime,
                            contentColor = InkOnAccent,
                            disabledContainerColor = Color.White.copy(alpha = 0.08f),
                            disabledContentColor = InkSecondary
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("voice_play_button")
                    ) {
                        Icon(
                            imageVector = if (mode == VoiceEngineMode.PLAYING) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(if (mode == VoiceEngineMode.PLAYING) "Stop" else "Play FX", fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = { engine.exportAndShareWav(currentParams) },
                        enabled = recordedSec > 0.1f,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("voice_share_button")
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = "Share WAV clip", tint = CyberCyan, modifier = Modifier.size(18.dp))
                    }
                }

                // Live Headset Monitor toggle
                GlassContainer(
                    shape = RoundedCornerShape(14.dp),
                    topAlpha = 0.12f,
                    bottomAlpha = 0.04f,
                    accent = if (mode == VoiceEngineMode.LIVE_MONITOR) CyberCyan else null,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.HeadsetMic,
                            contentDescription = null,
                            tint = if (mode == VoiceEngineMode.LIVE_MONITOR) CyberCyan else InkSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Live Headset Monitor", style = MaterialTheme.typography.labelLarge, color = InkPrimary)
                            Text("Use headphones to avoid speaker feedback", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                        }
                        Switch(
                            checked = mode == VoiceEngineMode.LIVE_MONITOR,
                            onCheckedChange = { enable ->
                                if (enable) requireMic { engine.startLiveMonitor() }
                                else engine.stopAll()
                            },
                            modifier = Modifier.testTag("voice_live_monitor_switch"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = InkOnAccent,
                                checkedTrackColor = CyberCyan
                            )
                        )
                    }
                }
            }
        }

        // 8 Realistic Voice Presets Grid (2 columns)
        Text(
            text = "REALISTIC VOICE PRESETS",
            style = MaterialTheme.typography.labelMedium,
            color = CyberCyan,
            modifier = Modifier.padding(horizontal = 2.dp)
        )
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            VoicePreset.entries.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    pair.forEach { preset ->
                        val selected = settings.voicePreset == preset
                        val pColor = when (preset) {
                            VoicePreset.TITAN_DEMON -> ShieldCrimson
                            VoicePreset.TACTICAL_RADIO -> ThermalAmber
                            VoicePreset.MECH_ROBOT, VoicePreset.ARENA_HALL -> CyberCyan
                            else -> ElectricLime
                        }
                        GlassContainer(
                            shape = RoundedCornerShape(16.dp),
                            topAlpha = if (selected) 0.24f else 0.12f,
                            bottomAlpha = if (selected) 0.09f else 0.04f,
                            tint = if (selected) pColor else Color.White,
                            accent = if (selected) pColor else null,
                            onClick = {
                                onUpdateSettings {
                                    it.copy(
                                        voicePreset = preset,
                                        voicePitchSt = preset.defaultPitchSt,
                                        voiceWarmth = preset.defaultWarmth,
                                        voiceFxMix = preset.defaultFxMix,
                                        voiceReverb = preset.defaultReverb
                                    )
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("voice_preset_${preset.name.lowercase()}")
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = preset.label,
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = if (selected) pColor else InkPrimary
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(if (selected) pColor else Color.White.copy(alpha = 0.18f))
                                    )
                                }
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = preset.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkSecondary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        // Fine-Tune DSP Sliders
        GlassContainer(
            shape = RoundedCornerShape(22.dp),
            topAlpha = 0.16f,
            bottomAlpha = 0.05f,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "FINE-TUNE VOCAL DSP",
                        style = MaterialTheme.typography.labelMedium,
                        color = ElectricLime
                    )
                    IconButton(
                        onClick = {
                            val p = settings.voicePreset
                            onUpdateSettings {
                                it.copy(
                                    voicePitchSt = p.defaultPitchSt,
                                    voiceWarmth = p.defaultWarmth,
                                    voiceFxMix = p.defaultFxMix,
                                    voiceReverb = p.defaultReverb
                                )
                            }
                        },
                        modifier = Modifier.testTag("voice_reset_dsp_button")
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Reset preset sliders", tint = InkSecondary)
                    }
                }

                VoiceSliderRow(
                    label = "Pitch Shift",
                    valueText = String.format("%+.1f st", settings.voicePitchSt),
                    value = settings.voicePitchSt,
                    range = -12f..12f,
                    accent = ElectricLime,
                    testTag = "voice_pitch_slider"
                ) { v -> onUpdateSettings { it.copy(voicePitchSt = v) } }

                VoiceSliderRow(
                    label = "Formant / Warmth",
                    valueText = "${(settings.voiceWarmth * 100).roundToInt()}%",
                    value = settings.voiceWarmth,
                    range = -1f..1f,
                    accent = CyberCyan,
                    testTag = "voice_warmth_slider"
                ) { v -> onUpdateSettings { it.copy(voiceWarmth = v) } }

                VoiceSliderRow(
                    label = "Character FX Mix",
                    valueText = "${(settings.voiceFxMix * 100).roundToInt()}%",
                    value = settings.voiceFxMix,
                    range = 0f..1f,
                    accent = ThermalAmber,
                    testTag = "voice_fx_slider"
                ) { v -> onUpdateSettings { it.copy(voiceFxMix = v) } }

                VoiceSliderRow(
                    label = "Space / Echo Reverb",
                    valueText = "${(settings.voiceReverb * 100).roundToInt()}%",
                    value = settings.voiceReverb,
                    range = 0f..1f,
                    accent = CyberCyan,
                    testTag = "voice_reverb_slider"
                ) { v -> onUpdateSettings { it.copy(voiceReverb = v) } }
            }
        }

        Text(
            text = "Note: Non-root Android isolates other apps' live call microphones. Use Live Headset Monitor to preview in real time, or tap Share to send transformed WAV voice clips to game chats.",
            style = MaterialTheme.typography.bodySmall,
            color = InkSecondary.copy(alpha = 0.78f),
            modifier = Modifier.padding(horizontal = 4.dp)
        )
    }
}

@Composable
private fun VoiceSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    accent: Color,
    testTag: String,
    onChange: (Float) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = InkSecondary)
            Text(
                valueText,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = accent
            )
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = Color.White.copy(alpha = 0.14f)
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}

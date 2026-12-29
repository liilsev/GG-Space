package com.example.ui.sheets

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ApexSettings
import com.example.system.BarrageSpeed
import com.example.ui.components.GlassContainer
import com.example.ui.components.glassBorderBrush
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.ElectricLime
import com.example.ui.theme.GlassSheetTint
import com.example.ui.theme.InkOnAccent
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.TacticalBorder
import com.example.ui.theme.ThermalAmber
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BarrageNotificationSheet(
    settings: ApexSettings,
    listenerGranted: Boolean,
    onUpdateSettings: ((ApexSettings) -> ApexSettings) -> Unit,
    onOpenListenerSettings: () -> Unit,
    onSendTestBarrage: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val speedIndex = BarrageSpeed.entries.indexOf(settings.barrageSpeed).coerceAtLeast(0)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        sheetMaxWidth = 820.dp,
        containerColor = GlassSheetTint,
        scrimColor = Color.Black.copy(alpha = 0.56f),
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 8.dp, bottom = 4.dp)
                    .size(width = 40.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.35f))
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.94f)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Campaign, contentDescription = null, tint = CyberCyan)
                    Text("BARRAGE NOTIFICATION", style = MaterialTheme.typography.titleLarge, color = InkPrimary)
                }
                IconButton(onClick = onDismiss, modifier = Modifier.testTag("barrage_close_button")) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = InkSecondary)
                }
            }

            // Live Animated Barrage Preview Banner (inspired by RedMagic preview frame)
            BarrageLivePreviewBanner(
                speed = settings.barrageSpeed,
                opacity = settings.barrageOpacity,
                lines = settings.barrageLines
            )

            Text(
                text = "Customize scrolling notification speed, transparency, and line count while gaming.",
                style = MaterialTheme.typography.bodySmall,
                color = InkSecondary
            )

            // Master Enable + Access Row
            GlassContainer(
                shape = RoundedCornerShape(18.dp),
                accent = if (settings.barrageEnabled && listenerGranted) ElectricLime else null,
                topAlpha = 0.16f,
                bottomAlpha = 0.05f
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = if (listenerGranted) Icons.Rounded.CheckCircle else Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = if (listenerGranted) ElectricLime else ThermalAmber
                        )
                        Column {
                            Text("Enable Barrage Ticker", style = MaterialTheme.typography.titleSmall, color = InkPrimary)
                            Text(
                                text = if (listenerGranted) "Notification listener active" else "Needs Notification Access for live alerts",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (listenerGranted) ElectricLime else ThermalAmber
                            )
                        }
                    }
                    Switch(
                        checked = settings.barrageEnabled,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(barrageEnabled = v) } },
                        modifier = Modifier.testTag("barrage_enable_switch"),
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = InkOnAccent,
                            checkedTrackColor = ElectricLime,
                            uncheckedTrackColor = Color.White.copy(alpha = 0.12f)
                        )
                    )
                }
            }

            if (!listenerGranted) {
                Button(
                    onClick = onOpenListenerSettings,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("barrage_grant_access_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ThermalAmber, contentColor = InkOnAccent)
                ) {
                    Text("Allow Notification Access", style = MaterialTheme.typography.labelLarge)
                }
            }

            // Barrage Speed 4-step slider (Slow / Normal / Fast / Faster)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Barrage Speed", style = MaterialTheme.typography.titleSmall, color = InkPrimary)
                    Text(settings.barrageSpeed.label, style = MaterialTheme.typography.labelLarge, color = CyberCyan)
                }
                Slider(
                    value = speedIndex.toFloat(),
                    onValueChange = { v ->
                        val picked = BarrageSpeed.entries[v.roundToInt().coerceIn(0, BarrageSpeed.entries.lastIndex)]
                        onUpdateSettings { it.copy(barrageSpeed = picked) }
                    },
                    valueRange = 0f..3f,
                    steps = 2,
                    modifier = Modifier.testTag("barrage_speed_slider"),
                    colors = SliderDefaults.colors(
                        thumbColor = CyberCyan,
                        activeTrackColor = CyberCyan,
                        inactiveTrackColor = TacticalBorder
                    )
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    BarrageSpeed.entries.forEach { spd ->
                        Text(
                            text = spd.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (spd == settings.barrageSpeed) CyberCyan else InkSecondary,
                            fontWeight = if (spd == settings.barrageSpeed) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }

            // Opacity Slider (20% - 100%)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Opacity", style = MaterialTheme.typography.titleSmall, color = InkPrimary)
                    Text("${(settings.barrageOpacity * 100).roundToInt()}%", style = MaterialTheme.typography.labelLarge, color = ElectricLime)
                }
                Slider(
                    value = settings.barrageOpacity,
                    onValueChange = { v -> onUpdateSettings { it.copy(barrageOpacity = v.coerceIn(0.20f, 1.0f)) } },
                    valueRange = 0.20f..1.0f,
                    modifier = Modifier.testTag("barrage_opacity_slider"),
                    colors = SliderDefaults.colors(
                        thumbColor = ElectricLime,
                        activeTrackColor = ElectricLime,
                        inactiveTrackColor = TacticalBorder
                    )
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("20%", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                    Text("100%", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                }
            }

            // Barrage Lines (1 / 2 / 3)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Barrage Lines", style = MaterialTheme.typography.titleSmall, color = InkPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    (1..3).forEach { count ->
                        val selected = settings.barrageLines == count
                        Box(
                            modifier = Modifier
                                .height(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) CyberCyan.copy(alpha = 0.26f) else Color.White.copy(alpha = 0.08f))
                                .border(1.dp, if (selected) CyberCyan else Color.White.copy(alpha = 0.22f), RoundedCornerShape(12.dp))
                                .clickable { onUpdateSettings { it.copy(barrageLines = count) } }
                                .padding(horizontal = 14.dp)
                                .testTag("barrage_lines_$count"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "$count ${if (count == 1) "Line" else "Lines"}",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) CyberCyan else InkPrimary
                            )
                        }
                    }
                }
            }

            Button(
                onClick = onSendTestBarrage,
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("barrage_test_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = InkOnAccent)
            ) {
                Icon(Icons.Rounded.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Send Test Barrage", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun BarrageLivePreviewBanner(
    speed: BarrageSpeed,
    opacity: Float,
    lines: Int
) {
    val transition = rememberInfiniteTransition(label = "barragePreview")
    val progress by transition.animateFloat(
        initialValue = 1.0f,
        targetValue = -1.1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = speed.durationMs.toInt(), easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "barrageOffset"
    )

    val sampleMessages = listOf(
        "Squad: Ready up — final circle starting!",
        "Apex: Barrage speed & opacity preview active",
        "Msg: On my way to mid lane, hold up!"
    )

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(126.dp)
            .clip(RoundedCornerShape(20.dp))
            .border(1.5.dp, glassBorderBrush(CyberCyan, 0.55f), RoundedCornerShape(20.dp))
    ) {
        val widthPx = constraints.maxWidth.toFloat().coerceAtLeast(300f)

        Image(
            painter = painterResource(id = R.drawable.img_arena_hero_1798467629125),
            contentDescription = "Barrage notification preview background",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = 0.45f), Color.Black.copy(alpha = 0.28f), Color.Black.copy(alpha = 0.55f))
                    )
                )
        )

        repeat(lines.coerceIn(1, 3)) { idx ->
            val phase = ((progress + idx * 0.34f + 1.1f) % 2.1f) - 1.1f
            val yDp = (16 + idx * 32).dp
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = yDp)
                    .offset { IntOffset((phase * widthPx).roundToInt(), 0) }
                    .alpha(opacity.coerceIn(0.2f, 1f))
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.48f))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (idx == 0) ElectricLime else if (idx == 1) CyberCyan else ThermalAmber)
                )
                Text(
                    text = sampleMessages[idx % sampleMessages.size],
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Clip
                )
            }
        }
    }
}

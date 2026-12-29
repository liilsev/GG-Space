package com.example.ui.components

import android.content.Context
import android.media.AudioManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DoNotDisturbOff
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.Nightlight
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ApexSettings
import com.example.system.BarrageNotificationBus
import com.example.system.CrosshairStyle
import com.example.system.GameShortcutActions
import com.example.system.GameSpaceTier
import com.example.system.ScoutFilterMode
import com.example.system.SystemTelemetry
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.ElectricLime
import com.example.ui.theme.GlassNavTint
import com.example.ui.theme.InkOnAccent
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.ShieldCrimson
import com.example.ui.theme.TacticalBorder
import com.example.ui.theme.ThermalAmber
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

fun gameSpaceTierColor(tier: GameSpaceTier): Color = when (tier) {
    GameSpaceTier.ECO -> CyberCyan
    GameSpaceTier.BALANCE -> ElectricLime
    GameSpaceTier.RISE -> ThermalAmber
    GameSpaceTier.DIABLO -> ShieldCrimson
}

fun scoutFilterOverlayColor(mode: ScoutFilterMode): Color = when (mode) {
    ScoutFilterMode.OFF -> Color.Transparent
    ScoutFilterMode.NIGHT -> Color(0x2235F59A)
    ScoutFilterMode.WARM -> Color(0x22FFB830)
    ScoutFilterMode.CLEAR -> Color(0x1E32D2FF)
}

@Composable
fun FloatingOverlayHud(
    telemetry: SystemTelemetry,
    settings: ApexSettings,
    expanded: Boolean,
    isBoosting: Boolean,
    onToggleExpanded: () -> Unit,
    onHideOverlay: () -> Unit,
    onBoostNow: () -> Unit,
    onToggleDnd: () -> Unit,
    onUpdateSettings: ((ApexSettings) -> ApexSettings) -> Unit,
    modifier: Modifier = Modifier
) {
    if (!settings.overlayEnabled) return

    val fpsColor = when {
        telemetry.fps >= 55 -> ElectricLime
        telemetry.fps >= 38 -> ThermalAmber
        else -> ShieldCrimson
    }
    val tierColor = gameSpaceTierColor(settings.gameSpaceTier)
    val handleAccent = if (telemetry.dndActive) ShieldCrimson else tierColor

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        val density = LocalDensity.current
        val maxH = with(density) { maxHeight.toPx() }
        val defaultY = (maxH * 0.26f).coerceAtLeast(with(density) { 48.dp.toPx() })
        var handleOffsetY by remember { mutableFloatStateOf(defaultY) }
        val minY = with(density) { 36.dp.toPx() }
        val maxHandleY = (maxH - with(density) { 140.dp.toPx() }).coerceAtLeast(minY)
        val clampedHandleY = handleOffsetY.coerceIn(minY, maxHandleY)

        // Subtle scrim when Game Space drawer is open — tap outside to tuck back into left edge
        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.28f))
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() },
                        onClick = onToggleExpanded
                    )
            )
        }

        // Invisible left-edge swipe catcher strip when collapsed
        if (!expanded) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset { IntOffset(0, clampedHandleY.roundToInt()) }
                    .width(28.dp)
                    .height(104.dp)
                    .pointerInput(Unit) {
                        var totalDx = 0f
                        detectHorizontalDragGestures(
                            onDragStart = { totalDx = 0f },
                            onHorizontalDrag = { _, dragAmount ->
                                totalDx += dragAmount
                                if (totalDx > 24f) {
                                    totalDx = 0f
                                    onToggleExpanded()
                                }
                            }
                        )
                    }
            )
        }

        // Slim glowing left-edge pull handle colored by active RedMagic tier (or crimson on DND)
        AnimatedVisibility(
            visible = !expanded,
            enter = fadeIn() + slideInHorizontally { -it },
            exit = fadeOut() + slideOutHorizontally { -it },
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset { IntOffset(0, clampedHandleY.roundToInt()) }
        ) {
            LeftEdgePullHandle(
                telemetry = telemetry,
                settings = settings,
                accentColor = handleAccent,
                fpsColor = fpsColor,
                onSwipeRightOrTap = onToggleExpanded,
                onVerticalDrag = { dy ->
                    handleOffsetY = (handleOffsetY + dy).coerceIn(minY, maxHandleY)
                }
            )
        }

        // Slide-out clear glass RedMagic-style Game Space drawer from left edge
        AnimatedVisibility(
            visible = expanded,
            enter = slideInHorizontally(
                animationSpec = spring(dampingRatio = 0.82f, stiffness = 360f),
                initialOffsetX = { -it }
            ) + fadeIn(),
            exit = slideOutHorizontally(
                animationSpec = spring(stiffness = 400f),
                targetOffsetX = { -it }
            ) + fadeOut(),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(vertical = 20.dp)
        ) {
            LeftEdgeGameModeDrawer(
                telemetry = telemetry,
                settings = settings,
                fpsColor = fpsColor,
                tierColor = tierColor,
                isBoosting = isBoosting,
                onCollapse = onToggleExpanded,
                onHide = onHideOverlay,
                onBoostNow = onBoostNow,
                onToggleDnd = onToggleDnd,
                onUpdateSettings = onUpdateSettings
            )
        }
    }
}

@Composable
private fun LeftEdgePullHandle(
    telemetry: SystemTelemetry,
    settings: ApexSettings,
    accentColor: Color,
    fpsColor: Color,
    onSwipeRightOrTap: () -> Unit,
    onVerticalDrag: (Float) -> Unit
) {
    val edgeShape = RoundedCornerShape(topEnd = 18.dp, bottomEnd = 18.dp)
    val glassAlpha = (settings.overlayOpacity * 0.42f).coerceIn(0.14f, 0.45f)

    GlassContainer(
        shape = edgeShape,
        accent = Color.White.copy(alpha = 0.45f),
        topAlpha = glassAlpha,
        bottomAlpha = glassAlpha * 0.4f,
        borderWidth = 1.dp,
        onClick = onSwipeRightOrTap,
        modifier = Modifier
            .testTag("floating_hud_pill")
            .semantics { contentDescription = "Swipe right from left edge to open Game Space panel" }
            .pointerInput(Unit) {
                var accumX = 0f
                var triggered = false
                detectDragGestures(
                    onDragStart = {
                        accumX = 0f
                        triggered = false
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        accumX += dragAmount.x
                        if (!triggered && accumX > 26f && abs(dragAmount.x) >= abs(dragAmount.y) * 0.8f) {
                            triggered = true
                            onSwipeRightOrTap()
                        } else if (!triggered && abs(dragAmount.y) > abs(dragAmount.x)) {
                            onVerticalDrag(dragAmount.y)
                        }
                    }
                )
            }
    ) {
        Box(
            modifier = Modifier
                .background(GlassNavTint.copy(alpha = 0.46f))
                .padding(start = 4.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(52.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.82f))
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LeftEdgeGameModeDrawer(
    telemetry: SystemTelemetry,
    settings: ApexSettings,
    fpsColor: Color,
    tierColor: Color,
    isBoosting: Boolean,
    onCollapse: () -> Unit,
    onHide: () -> Unit,
    onBoostNow: () -> Unit,
    onToggleDnd: () -> Unit,
    onUpdateSettings: ((ApexSettings) -> ApexSettings) -> Unit
) {
    val context = LocalContext.current
    val audioManager = remember(context) { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVolume = remember(audioManager) { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    var mediaVolume by remember { mutableIntStateOf(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)) }
    var savedVolumeBeforeMute by remember { mutableIntStateOf(-1) }

    var timerRunning by remember { mutableStateOf(false) }
    var timerSeconds by remember { mutableIntStateOf(0) }
    LaunchedEffect(timerRunning) {
        while (timerRunning) {
            delay(1000L)
            timerSeconds++
        }
    }

    val veilAlpha = (settings.overlayOpacity * 0.64f).coerceIn(0.28f, 0.76f)
    val drawerShape = RoundedCornerShape(topEnd = 26.dp, bottomEnd = 26.dp)
    val isMuted = mediaVolume == 0

    GlassContainer(
        shape = drawerShape,
        accent = tierColor.copy(alpha = 0.78f),
        topAlpha = 0.24f,
        bottomAlpha = 0.08f,
        borderWidth = 1.dp,
        modifier = Modifier
            .widthIn(min = 294.dp, max = 324.dp)
            .testTag("floating_hud_panel")
            .pointerInput(Unit) {
                var accumX = 0f
                var closed = false
                detectHorizontalDragGestures(
                    onDragStart = { accumX = 0f; closed = false },
                    onHorizontalDrag = { _, dragAmount ->
                        accumX += dragAmount
                        if (!closed && accumX < -58f) {
                            closed = true
                            onCollapse()
                        }
                    }
                )
            }
    ) {
        Column(
            modifier = Modifier
                .background(GlassNavTint.copy(alpha = veilAlpha))
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Drawer header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("GG SPACE", style = MaterialTheme.typography.labelLarge, color = tierColor)
                Spacer(Modifier.width(6.dp))
                Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(fpsColor))
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onCollapse, modifier = Modifier.testTag("overlay_collapse_button")) {
                    Icon(
                        Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = "Tuck back to left edge",
                        tint = InkPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                }
                IconButton(onClick = onHide, modifier = Modifier.testTag("overlay_close_button")) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "Disable edge sidebar",
                        tint = InkSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // RedMagic-style 4-tier Performance Mode Switcher
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                GameSpaceTier.entries.forEach { tier ->
                    val selected = settings.gameSpaceTier == tier
                    val c = gameSpaceTierColor(tier)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) c else Color.White.copy(alpha = 0.09f))
                            .border(
                                width = 1.dp,
                                color = if (selected) c else Color.White.copy(alpha = 0.22f),
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable { onUpdateSettings { it.copy(gameSpaceTier = tier) } }
                            .testTag("overlay_tier_${tier.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = tier.shortLabel,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            ),
                            color = if (selected) InkOnAccent else InkPrimary,
                            maxLines = 1
                        )
                    }
                }
            }

            // Inner telemetry well
            GlassContainer(
                shape = RoundedCornerShape(16.dp),
                topAlpha = 0.14f,
                bottomAlpha = 0.04f,
                accent = fpsColor.copy(alpha = 0.7f)
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("${telemetry.fps}", style = MaterialTheme.typography.headlineMedium, color = fpsColor)
                            Text("FPS", style = MaterialTheme.typography.labelMedium, color = InkSecondary, modifier = Modifier.padding(bottom = 4.dp))
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("AVG ${telemetry.fpsAvg} • 1% ${telemetry.fpsOnePercentLow}", style = MaterialTheme.typography.labelSmall, color = InkPrimary)
                            Text("${String.format("%.1f", telemetry.frameTimeMs)} ms • ${telemetry.refreshRateHz.roundToInt()}Hz", style = MaterialTheme.typography.labelSmall, color = CyberCyan)
                        }
                    }
                    FpsSparklineChart(
                        history = telemetry.fpsHistory,
                        lineColor = fpsColor,
                        modifier = Modifier.fillMaxWidth().height(40.dp)
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        DrawerStatCell("RAM", "${telemetry.ramPercent}%", CyberCyan)
                        DrawerStatCell("CPU", "${telemetry.cpuLoadPercent}%", ElectricLime)
                        DrawerStatCell(
                            "TEMP",
                            if (telemetry.batteryTempC > 0f) "${String.format("%.1f", telemetry.batteryTempC)}°" else "—",
                            if (telemetry.batteryTempC >= 40f) ThermalAmber else InkPrimary
                        )
                        DrawerStatCell(
                            "PING",
                            telemetry.pingMs?.let { "${it}ms" } ?: "—",
                            if ((telemetry.pingMs ?: 0) > 110) ThermalAmber else CyberCyan
                        )
                    }
                }
            }

            // 3x2 RedMagic Plugin Grid — Row 1 (BOOST | DND | AIM)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                DrawerPluginTile(
                    icon = Icons.Rounded.Bolt,
                    label = if (isBoosting) "TUNING" else "BOOST",
                    active = true,
                    activeAccent = tierColor,
                    filledWhenActive = true,
                    testTag = "overlay_boost_button",
                    modifier = Modifier.weight(1f),
                    onClick = { if (!isBoosting) onBoostNow() }
                )
                DrawerPluginTile(
                    icon = if (telemetry.dndActive) Icons.Rounded.DoNotDisturbOn else Icons.Rounded.DoNotDisturbOff,
                    label = if (telemetry.dndActive) "DND ON" else "DND",
                    active = telemetry.dndActive,
                    activeAccent = ShieldCrimson,
                    testTag = "overlay_dnd_toggle",
                    modifier = Modifier.weight(1f),
                    onClick = onToggleDnd
                )
                DrawerPluginTile(
                    icon = Icons.Rounded.GpsFixed,
                    label = if (settings.crosshairEnabled) "AIM ON" else "AIM",
                    active = settings.crosshairEnabled,
                    activeAccent = ElectricLime,
                    testTag = "overlay_crosshair_switch",
                    modifier = Modifier.weight(1f),
                    onClick = { onUpdateSettings { it.copy(crosshairEnabled = !it.crosshairEnabled) } }
                )
            }

            // 3x2 RedMagic Plugin Grid — Row 2 (SCOUT | AUDIO | TIMER)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val scoutActive = settings.scoutFilterMode != ScoutFilterMode.OFF
                DrawerPluginTile(
                    icon = Icons.Rounded.Visibility,
                    label = if (scoutActive) settings.scoutFilterMode.shortLabel else "SCOUT",
                    active = scoutActive,
                    activeAccent = CyberCyan,
                    testTag = "overlay_scout_button",
                    modifier = Modifier.weight(1f),
                    onClick = {
                        val modes = ScoutFilterMode.entries
                        val next = modes[(modes.indexOf(settings.scoutFilterMode) + 1) % modes.size]
                        onUpdateSettings { it.copy(scoutFilterMode = next) }
                    }
                )
                DrawerPluginTile(
                    icon = if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                    label = if (isMuted) "MUTED" else "AUDIO",
                    active = isMuted,
                    activeAccent = ThermalAmber,
                    testTag = "overlay_mute_button",
                    modifier = Modifier.weight(1f),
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
                    }
                )
                val timerText = String.format("%02d:%02d", timerSeconds / 60, timerSeconds % 60)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(if (timerRunning) ElectricLime.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.10f))
                        .border(
                            width = 1.dp,
                            color = if (timerRunning) ElectricLime else Color.White.copy(alpha = 0.26f),
                            shape = RoundedCornerShape(13.dp)
                        )
                        .combinedClickable(
                            onClick = { timerRunning = !timerRunning },
                            onLongClick = {
                                timerRunning = false
                                timerSeconds = 0
                            }
                        )
                        .testTag("overlay_timer_button")
                        .semantics { contentDescription = "Match stopwatch, tap to start or pause, long press to reset" },
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Icon(
                            Icons.Rounded.Timer,
                            contentDescription = null,
                            tint = if (timerRunning) ElectricLime else InkPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = timerText,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (timerRunning) ElectricLime else InkPrimary,
                            maxLines = 1
                        )
                    }
                }
            }

            // Row 3 (BARRAGE | AFK DIM | WLAN)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                DrawerPluginTile(
                    icon = Icons.Rounded.Campaign,
                    label = if (settings.barrageEnabled) "BARRAGE" else "BAR OFF",
                    active = settings.barrageEnabled,
                    activeAccent = CyberCyan,
                    testTag = "overlay_barrage_button",
                    modifier = Modifier.weight(1f),
                    onClick = {
                        val next = !settings.barrageEnabled
                        onUpdateSettings { it.copy(barrageEnabled = next) }
                        if (next) BarrageNotificationBus.emit("Apex", "Barrage notifications active!")
                    }
                )
                DrawerPluginTile(
                    icon = Icons.Rounded.Nightlight,
                    label = if (settings.hangUpDimEnabled) "WAKE" else "AFK DIM",
                    active = settings.hangUpDimEnabled,
                    activeAccent = ThermalAmber,
                    testTag = "overlay_hangup_button",
                    modifier = Modifier.weight(1f),
                    onClick = {
                        onUpdateSettings { it.copy(hangUpDimEnabled = !it.hangUpDimEnabled) }
                        onCollapse()
                    }
                )
                DrawerPluginTile(
                    icon = Icons.Rounded.Wifi,
                    label = "WLAN",
                    active = false,
                    activeAccent = CyberCyan,
                    testTag = "overlay_wlan_button",
                    modifier = Modifier.weight(1f),
                    onClick = {
                        GameShortcutActions.openWifiPanel(context)
                        onCollapse()
                    }
                )
            }

            // Quick Reticle Style & Color Cycler Strip
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White.copy(alpha = 0.08f))
                    .border(1.dp, Color.White.copy(alpha = 0.20f), RoundedCornerShape(12.dp))
                    .clickable {
                        val styles = CrosshairStyle.entries
                        val nextStyle = styles[(styles.indexOf(settings.crosshairStyle) + 1) % styles.size]
                        val nextColor = (settings.crosshairColorIndex + 1) % 5
                        onUpdateSettings {
                            it.copy(crosshairEnabled = true, crosshairStyle = nextStyle, crosshairColorIndex = nextColor)
                        }
                    }
                    .testTag("overlay_reticle_cycler"),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(crosshairPaletteColor(settings.crosshairColorIndex))
                    )
                    Text(
                        text = "Reticle: ${settings.crosshairStyle.label} • Tap to cycle",
                        style = MaterialTheme.typography.labelMedium,
                        color = InkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Live Awake toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(
                        Icons.Rounded.WbSunny,
                        contentDescription = null,
                        tint = if (settings.keepScreenOn) ThermalAmber else InkSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text("Keep Screen Awake", style = MaterialTheme.typography.bodySmall, color = InkPrimary)
                }
                Switch(
                    checked = settings.keepScreenOn,
                    onCheckedChange = { onUpdateSettings { s -> s.copy(keepScreenOn = !s.keepScreenOn) } },
                    modifier = Modifier.testTag("overlay_awake_switch"),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = InkOnAccent,
                        checkedTrackColor = ThermalAmber,
                        uncheckedTrackColor = Color.White.copy(alpha = 0.14f),
                        uncheckedBorderColor = Color.White.copy(alpha = 0.30f)
                    )
                )
            }

            HorizontalDivider(color = Color.White.copy(alpha = 0.16f))

            // Live Media Volume Slider
            DrawerSliderRow(
                label = "Media Volume",
                valueLabel = "${(mediaVolume * 100f / maxVolume).roundToInt()}%",
                value = mediaVolume.toFloat(),
                valueRange = 0f..maxVolume.toFloat(),
                accent = CyberCyan,
                testTag = "overlay_volume_slider"
            ) { v ->
                val target = v.roundToInt().coerceIn(0, maxVolume)
                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
                mediaVolume = target
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.TouchApp, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(16.dp))
                Text("LIVE TOUCH TUNING", style = MaterialTheme.typography.labelLarge, color = InkPrimary)
            }

            DrawerSliderRow("Sensitivity", "${String.format("%.2f", settings.touchSensitivity)}x", settings.touchSensitivity, 0.5f..2.5f, CyberCyan, "overlay_touch_sensitivity_slider") { v ->
                onUpdateSettings { it.copy(touchSensitivity = v) }
            }
            DrawerSliderRow("Swipe Response", "${String.format("%.2f", settings.swipeResponsiveness)}x", settings.swipeResponsiveness, 0.5f..2.5f, ElectricLime, "overlay_swipe_slider") { v ->
                onUpdateSettings { it.copy(swipeResponsiveness = v) }
            }
            DrawerSliderRow("Edge Guard", "${settings.edgeGuardDp} dp", settings.edgeGuardDp.toFloat(), 0f..40f, ThermalAmber, "overlay_edge_guard_slider") { v ->
                onUpdateSettings { it.copy(edgeGuardDp = v.roundToInt()) }
            }
            DrawerSliderRow("Glass Opacity", "${(settings.overlayOpacity * 100).roundToInt()}%", settings.overlayOpacity, 0.25f..0.95f, InkPrimary, "overlay_opacity_slider") { v ->
                onUpdateSettings { it.copy(overlayOpacity = v) }
            }

            Text(
                text = "Hold timer to reset • Swipe left to tuck",
                style = MaterialTheme.typography.labelSmall,
                color = InkSecondary,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
        }
    }
}

@Composable
private fun DrawerPluginTile(
    icon: ImageVector,
    label: String,
    active: Boolean,
    activeAccent: Color,
    testTag: String,
    modifier: Modifier = Modifier,
    filledWhenActive: Boolean = false,
    onClick: () -> Unit
) {
    val bg = when {
        active && filledWhenActive -> activeAccent.copy(alpha = 0.90f)
        active -> activeAccent.copy(alpha = 0.24f)
        else -> Color.White.copy(alpha = 0.10f)
    }
    val fg = when {
        active && filledWhenActive -> InkOnAccent
        active -> activeAccent
        else -> InkPrimary
    }
    val border = if (active) activeAccent else Color.White.copy(alpha = 0.26f)

    Box(
        modifier = modifier
            .height(52.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(13.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Icon(icon, contentDescription = label, tint = fg, modifier = Modifier.size(16.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DrawerStatCell(label: String, value: String, valueColor: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = InkSecondary)
        Text(value, style = MaterialTheme.typography.labelMedium, color = valueColor)
    }
}

@Composable
private fun DrawerSliderRow(
    label: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    accent: Color,
    testTag: String,
    onValueChange: (Float) -> Unit
) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = InkSecondary)
            Text(valueLabel, style = MaterialTheme.typography.labelMedium, color = accent, fontWeight = FontWeight.Bold)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            modifier = Modifier.testTag(testTag),
            colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent, inactiveTrackColor = TacticalBorder)
        )
    }
}

package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DoNotDisturbOff
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import coil.compose.AsyncImage
import com.example.R
import com.example.data.ApexSettings
import com.example.data.GameProfileEntity
import com.example.system.BoostProfile
import com.example.system.BoostResult
import com.example.system.InstalledAppInfo
import com.example.system.SystemTelemetry
import com.example.ui.components.BoostScoreRing
import com.example.ui.components.GlassContainer
import com.example.ui.components.glassBorderBrush
import com.example.ui.coverArtDrawableRes
import com.example.ui.formatPlaytime
import com.example.ui.parseBoostProfile
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.ElectricLime
import com.example.ui.theme.InkOnAccent
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.ShieldCrimson
import com.example.ui.theme.TelemetryBigStyle
import com.example.ui.theme.ThermalAmber
import kotlin.math.roundToInt

@Composable
fun ArenaDashboardScreen(
    profiles: List<GameProfileEntity>,
    installedApps: List<InstalledAppInfo>,
    telemetry: SystemTelemetry,
    settings: ApexSettings,
    isBoosting: Boolean,
    lastBoostResult: BoostResult?,
    isOrganizeMode: Boolean,
    onBoostNow: () -> Unit,
    onToggleOverlay: () -> Unit,
    onGrantOverlayPermission: () -> Unit,
    onToggleDnd: () -> Unit,
    onOpenAddGame: () -> Unit,
    onToggleOrganize: () -> Unit,
    onSetGridColumns: (Int) -> Unit,
    onLaunchGame: (GameProfileEntity) -> Unit,
    onCycleBoostProfile: (GameProfileEntity) -> Unit,
    onToggleGameDnd: (GameProfileEntity) -> Unit,
    onOpenGameEditor: (String) -> Unit,
    onTogglePin: (GameProfileEntity) -> Unit,
    onMoveGame: (String, Int) -> Unit,
    onRemoveGame: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val appsByPkg = remember(installedApps) { installedApps.associateBy { it.packageName } }
    val columns = settings.gridColumns.coerceIn(2, 3)

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Transparent),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("GOAT GAME SPACE", style = MaterialTheme.typography.headlineMedium, color = InkPrimary)
                    Text(
                        text = "${profiles.size} in Arena • ${telemetry.refreshRateHz.roundToInt()}Hz Display",
                        style = MaterialTheme.typography.labelMedium,
                        color = CyberCyan
                    )
                }
                GlassContainer(
                    shape = RoundedCornerShape(14.dp),
                    accent = if (settings.overlayEnabled) ElectricLime else null,
                    topAlpha = if (settings.overlayEnabled) 0.24f else 0.14f,
                    bottomAlpha = if (settings.overlayEnabled) 0.08f else 0.04f,
                    tint = if (settings.overlayEnabled) ElectricLime else Color.White,
                    onClick = onToggleOverlay,
                    modifier = Modifier.testTag("arena_hud_chip")
                ) {
                    Row(
                        modifier = Modifier
                            .height(48.dp)
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PictureInPictureAlt,
                            contentDescription = "Toggle floating HUD",
                            tint = if (settings.overlayEnabled) ElectricLime else InkSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (settings.overlayEnabled) "HUD ON" else "HUD OFF",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (settings.overlayEnabled) ElectricLime else InkPrimary
                        )
                    }
                }
            }
        }

        item {
            HeroCockpitGlassCard(
                telemetry = telemetry,
                settings = settings,
                isBoosting = isBoosting,
                lastBoostResult = lastBoostResult,
                onBoostNow = onBoostNow,
                onToggleDnd = onToggleDnd
            )
        }

        if (settings.overlayEnabled && !telemetry.overlayPermissionGranted) {
            item {
                GlassContainer(
                    shape = RoundedCornerShape(18.dp),
                    accent = ThermalAmber,
                    tint = ThermalAmber,
                    topAlpha = 0.22f,
                    bottomAlpha = 0.08f,
                    onClick = onGrantOverlayPermission,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("arena_grant_overlay_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PictureInPictureAlt,
                            contentDescription = null,
                            tint = ThermalAmber,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Show Side Bar in Launcher Games",
                                style = MaterialTheme.typography.titleSmall,
                                color = InkPrimary
                            )
                            Text(
                                text = "Allow \"Display over other apps\" so the side bar shows only when you open an app added to your Arena.",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSecondary
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(ThermalAmber.copy(alpha = 0.24f))
                                .border(1.dp, glassBorderBrush(ThermalAmber, 0.6f), RoundedCornerShape(10.dp))
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Text("Enable", style = MaterialTheme.typography.labelLarge, color = ThermalAmber)
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassContainer(
                    shape = RoundedCornerShape(16.dp),
                    onClick = onOpenAddGame,
                    topAlpha = 0.18f,
                    bottomAlpha = 0.06f,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("add_game_button")
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = ElectricLime, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add Game", style = MaterialTheme.typography.labelLarge, color = InkPrimary, maxLines = 1)
                    }
                }

                GlassContainer(
                    shape = RoundedCornerShape(16.dp),
                    onClick = { onSetGridColumns(if (columns == 2) 3 else 2) },
                    topAlpha = 0.18f,
                    bottomAlpha = 0.06f,
                    modifier = Modifier.testTag("grid_columns_toggle")
                ) {
                    Row(
                        modifier = Modifier.height(48.dp).padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (columns == 2) Icons.Rounded.GridView else Icons.Rounded.ViewAgenda,
                            contentDescription = "Switch grid columns",
                            tint = CyberCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Text("${columns}×", style = MaterialTheme.typography.labelLarge, color = InkPrimary)
                    }
                }

                GlassContainer(
                    shape = RoundedCornerShape(16.dp),
                    accent = if (isOrganizeMode) ThermalAmber else null,
                    tint = if (isOrganizeMode) ThermalAmber else Color.White,
                    topAlpha = if (isOrganizeMode) 0.26f else 0.18f,
                    bottomAlpha = if (isOrganizeMode) 0.10f else 0.06f,
                    onClick = onToggleOrganize,
                    modifier = Modifier.testTag("organize_mode_toggle")
                ) {
                    Row(
                        modifier = Modifier.height(48.dp).padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (isOrganizeMode) Icons.Rounded.Close else Icons.Rounded.DragHandle,
                            contentDescription = "Organize launcher grid",
                            tint = if (isOrganizeMode) ThermalAmber else InkPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (isOrganizeMode) "Done" else "Edit",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isOrganizeMode) ThermalAmber else InkPrimary
                        )
                    }
                }
            }
        }

        item {
            AnimatedVisibility(visible = isOrganizeMode) {
                GlassContainer(
                    shape = RoundedCornerShape(14.dp),
                    accent = ThermalAmber,
                    tint = ThermalAmber,
                    topAlpha = 0.18f,
                    bottomAlpha = 0.08f,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Organize mode: Pin favorites, reorder tiles left or right, or remove apps from your Arena grid.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ThermalAmber,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("GAME LAUNCHER", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                val totalPlaytime = remember(profiles, appsByPkg) {
                    profiles.sumOf { maxOf(it.trackedPlaytimeMs, appsByPkg[it.packageName]?.systemUsageMs ?: 0L) }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Rounded.Schedule, contentDescription = null, tint = InkSecondary, modifier = Modifier.size(14.dp))
                    Text("${formatPlaytime(totalPlaytime)} total", style = MaterialTheme.typography.labelMedium, color = InkSecondary)
                }
            }
        }

        if (profiles.isEmpty()) {
            item {
                EmptyArenaGlassCard(
                    detectedCount = installedApps.size,
                    onBrowseApps = onOpenAddGame
                )
            }
        } else {
            val rows = profiles.chunked(columns)
            rows.forEachIndexed { rowIndex, rowItems ->
                item(key = "row_${rowIndex}_${rowItems.joinToString("_") { it.packageName }}") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowItems.forEachIndexed { colIndex, profile ->
                            val globalIndex = rowIndex * columns + colIndex
                            val appInfo = appsByPkg[profile.packageName]
                            val canMoveLeft = globalIndex > 0 && profiles[globalIndex - 1].isPinned == profile.isPinned
                            val canMoveRight = globalIndex < profiles.lastIndex && profiles[globalIndex + 1].isPinned == profile.isPinned
                            GameLauncherGlassCard(
                                profile = profile,
                                appInfo = appInfo,
                                compact = columns == 3,
                                isOrganizeMode = isOrganizeMode,
                                canMoveLeft = canMoveLeft,
                                canMoveRight = canMoveRight,
                                onLaunch = { onLaunchGame(profile) },
                                onCycleBoost = { onCycleBoostProfile(profile) },
                                onToggleDnd = { onToggleGameDnd(profile) },
                                onEdit = { onOpenGameEditor(profile.packageName) },
                                onTogglePin = { onTogglePin(profile) },
                                onMoveLeft = { onMoveGame(profile.packageName, -1) },
                                onMoveRight = { onMoveGame(profile.packageName, 1) },
                                onRemove = { onRemoveGame(profile.packageName) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        repeat(columns - rowItems.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroCockpitGlassCard(
    telemetry: SystemTelemetry,
    settings: ApexSettings,
    isBoosting: Boolean,
    lastBoostResult: BoostResult?,
    onBoostNow: () -> Unit,
    onToggleDnd: () -> Unit
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_arena_hero_1798467629125)
    } else null
    val boostScale by animateFloatAsState(
        targetValue = if (isBoosting) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 400f),
        label = "boostBtnScale"
    )

    GlassContainer(
        shape = RoundedCornerShape(26.dp),
        topAlpha = 0.20f,
        bottomAlpha = 0.06f,
        borderWidth = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            AsyncImage(
                model = R.drawable.img_arena_hero_1798467629125,
                contentDescription = "Goat Game Space performance cockpit banner",
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                alpha = 0.34f,
                modifier = Modifier.matchParentSize()
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                ObsidianVoid.copy(alpha = 0.42f),
                                Color.Transparent,
                                ElectricLime.copy(alpha = 0.08f)
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
                        Text("PERFORMANCE READY", style = MaterialTheme.typography.labelSmall, color = ElectricLime)
                        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("${telemetry.fps}", style = TelemetryBigStyle, color = InkPrimary)
                            Text("FPS", style = MaterialTheme.typography.labelLarge, color = CyberCyan, modifier = Modifier.padding(bottom = 6.dp))
                        }
                        val freedNote = when {
                            lastBoostResult != null && lastBoostResult.freedMb > 0 ->
                                "Last boost reclaimed ${lastBoostResult.freedMb} MB"
                            settings.lastBoostFreedMb > 0 ->
                                "Last boost: ${settings.lastBoostFreedMb} MB • ${settings.boostCount} runs"
                            else -> "RAM ${telemetry.ramUsedMb}/${telemetry.ramTotalMb} MB"
                        }
                        Text(freedNote, style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                    }

                    Box(modifier = Modifier.size(92.dp), contentAlignment = Alignment.Center) {
                        BoostScoreRing(score = telemetry.boostReadinessScore, modifier = Modifier.fillMaxSize(), strokeWidth = 7.dp)
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${telemetry.boostReadinessScore}", style = MaterialTheme.typography.headlineSmall, color = InkPrimary)
                            Text("SCORE", style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = InkSecondary)
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HeroGlassMetricPill("RAM", "${telemetry.ramPercent}%", CyberCyan, Modifier.weight(1f))
                    HeroGlassMetricPill("CPU", "${telemetry.cpuLoadPercent}%", ElectricLime, Modifier.weight(1f))
                    HeroGlassMetricPill(
                        "TEMP",
                        if (telemetry.batteryTempC > 0f) "${telemetry.batteryTempC.roundToInt()}°C" else "—",
                        if (telemetry.batteryTempC >= 40f) ThermalAmber else InkPrimary,
                        Modifier.weight(1f)
                    )
                    HeroGlassMetricPill(
                        "BAT",
                        "${telemetry.batteryLevel}%",
                        if (telemetry.batteryLevel <= 20) ShieldCrimson else ElectricLime,
                        Modifier.weight(1f)
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onBoostNow,
                        enabled = !isBoosting,
                        modifier = Modifier
                            .weight(1.35f)
                            .height(50.dp)
                            .scale(boostScale)
                            .testTag("hero_boost_button"),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ElectricLime.copy(alpha = 0.88f),
                            contentColor = InkOnAccent
                        )
                    ) {
                        Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isBoosting) "OPTIMIZING…" else "BOOST NOW", style = MaterialTheme.typography.labelLarge)
                    }

                    GlassContainer(
                        shape = RoundedCornerShape(16.dp),
                        accent = if (telemetry.dndActive) ShieldCrimson else null,
                        tint = if (telemetry.dndActive) ShieldCrimson else Color.White,
                        topAlpha = if (telemetry.dndActive) 0.28f else 0.16f,
                        bottomAlpha = if (telemetry.dndActive) 0.10f else 0.06f,
                        onClick = onToggleDnd,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("hero_dnd_button")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = if (telemetry.dndActive) Icons.Rounded.DoNotDisturbOn else Icons.Rounded.DoNotDisturbOff,
                                contentDescription = "Do Not Disturb toggle",
                                tint = if (telemetry.dndActive) ShieldCrimson else InkPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (telemetry.dndActive) "DND ON" else "DND",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (telemetry.dndActive) ShieldCrimson else InkPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroGlassMetricPill(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    GlassContainer(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        topAlpha = 0.16f,
        bottomAlpha = 0.04f
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = InkSecondary)
            Text(text = value, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = color)
        }
    }
}

@Composable
private fun GameLauncherGlassCard(
    profile: GameProfileEntity,
    appInfo: InstalledAppInfo?,
    compact: Boolean,
    isOrganizeMode: Boolean,
    canMoveLeft: Boolean,
    canMoveRight: Boolean,
    onLaunch: () -> Unit,
    onCycleBoost: () -> Unit,
    onToggleDnd: () -> Unit,
    onEdit: () -> Unit,
    onTogglePin: () -> Unit,
    onMoveLeft: () -> Unit,
    onMoveRight: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier
) {
    val mode = parseBoostProfile(profile.boostProfile)
    val modeColor = when (mode) {
        BoostProfile.ECO -> CyberCyan
        BoostProfile.BALANCED -> ElectricLime
        BoostProfile.TURBO -> ShieldCrimson
    }
    val effectivePlaytime = maxOf(profile.trackedPlaytimeMs, appInfo?.systemUsageMs ?: 0L)
    val coverRes = coverArtDrawableRes(profile.coverArtKey)
    val previewPainter = if (LocalInspectionMode.current && coverRes != null) {
        painterResource(coverRes)
    } else null
    val iconBitmap = remember(appInfo?.icon) {
        runCatching { appInfo?.icon?.toBitmap(128, 128)?.asImageBitmap() }.getOrNull()
    }

    GlassContainer(
        modifier = modifier.testTag("game_card_${profile.packageName}"),
        shape = RoundedCornerShape(20.dp),
        accent = if (profile.isPinned) ElectricLime else null,
        borderWidth = if (profile.isPinned) 1.5.dp else 1.dp,
        topAlpha = 0.17f,
        bottomAlpha = 0.05f,
        onClick = { if (isOrganizeMode) onEdit() else onLaunch() }
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(if (compact) 1.15f else 1.38f)
            ) {
                if (coverRes != null) {
                    AsyncImage(
                        model = coverRes,
                        contentDescription = profile.displayName,
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, ObsidianVoid.copy(alpha = 0.62f))
                                )
                            )
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.White.copy(alpha = 0.05f)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (iconBitmap != null) {
                            Image(
                                bitmap = iconBitmap,
                                contentDescription = profile.displayName,
                                modifier = Modifier
                                    .size(if (compact) 46.dp else 62.dp)
                                    .clip(RoundedCornerShape(16.dp))
                            )
                        } else {
                            Icon(Icons.Rounded.SportsEsports, contentDescription = profile.displayName, tint = CyberCyan, modifier = Modifier.size(44.dp))
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(ObsidianVoid.copy(alpha = 0.45f))
                            .border(1.dp, glassBorderBrush(modeColor, 0.55f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 6.dp, vertical = 3.dp)
                    ) {
                        Text("${profile.targetFps} FPS", style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = modeColor)
                    }
                    if (profile.isPinned) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(ObsidianVoid.copy(alpha = 0.50f))
                                .border(1.dp, glassBorderBrush(ElectricLime, 0.6f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.PushPin, contentDescription = "Pinned", tint = ElectricLime, modifier = Modifier.size(13.dp))
                        }
                    }
                }

                if (coverRes != null && iconBitmap != null) {
                    Image(
                        bitmap = iconBitmap,
                        contentDescription = null,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(8.dp)
                            .size(if (compact) 26.dp else 32.dp)
                            .clip(RoundedCornerShape(9.dp))
                    )
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(ObsidianVoid.copy(alpha = 0.45f))
                        .border(1.dp, glassBorderBrush(brightAlpha = 0.35f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 6.dp, vertical = 3.dp)
                ) {
                    Text(formatPlaytime(effectivePlaytime), style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = InkPrimary)
                }
            }

            Column(
                modifier = Modifier.padding(horizontal = if (compact) 8.dp else 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = profile.displayName,
                    style = if (compact) MaterialTheme.typography.titleSmall.copy(fontSize = 12.sp)
                    else MaterialTheme.typography.titleMedium,
                    color = InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                if (isOrganizeMode) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onTogglePin, modifier = Modifier.testTag("pin_game_${profile.packageName}")) {
                            Icon(Icons.Rounded.PushPin, contentDescription = "Pin or unpin game", tint = if (profile.isPinned) ElectricLime else InkSecondary, modifier = Modifier.size(18.dp))
                        }
                        if (!compact) {
                            IconButton(onClick = onMoveLeft, enabled = canMoveLeft, modifier = Modifier.testTag("move_left_${profile.packageName}")) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Move earlier", tint = if (canMoveLeft) InkPrimary else InkSecondary.copy(alpha = 0.3f), modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = onMoveRight, enabled = canMoveRight, modifier = Modifier.testTag("move_right_${profile.packageName}")) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Move later", tint = if (canMoveRight) InkPrimary else InkSecondary.copy(alpha = 0.3f), modifier = Modifier.size(18.dp))
                            }
                        }
                        IconButton(onClick = onRemove, modifier = Modifier.testTag("remove_game_${profile.packageName}")) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove from Arena", tint = ShieldCrimson, modifier = Modifier.size(18.dp))
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(modeColor.copy(alpha = 0.18f))
                                .border(1.dp, glassBorderBrush(modeColor, 0.55f), RoundedCornerShape(10.dp))
                                .clickable(onClick = onCycleBoost)
                                .height(48.dp)
                                .padding(horizontal = 10.dp)
                                .testTag("boost_chip_${profile.packageName}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(mode.shortLabel, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = modeColor)
                        }

                        if (!compact) {
                            IconButton(onClick = onToggleDnd, modifier = Modifier.testTag("game_dnd_${profile.packageName}")) {
                                Icon(
                                    imageVector = if (profile.autoDnd) Icons.Rounded.DoNotDisturbOn else Icons.Rounded.DoNotDisturbOff,
                                    contentDescription = "Toggle auto Do Not Disturb",
                                    tint = if (profile.autoDnd) ShieldCrimson else InkSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        IconButton(onClick = onEdit, modifier = Modifier.testTag("tune_game_${profile.packageName}")) {
                            Icon(Icons.Rounded.Tune, contentDescription = "Customize game profile", tint = CyberCyan, modifier = Modifier.size(18.dp))
                        }
                    }

                    if (!compact) {
                        Button(
                            onClick = onLaunch,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("launch_game_${profile.packageName}"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = modeColor.copy(alpha = 0.85f), contentColor = InkOnAccent),
                            contentPadding = PaddingValues(horizontal = 10.dp)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Launch", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyArenaGlassCard(
    detectedCount: Int,
    onBrowseApps: () -> Unit
) {
    GlassContainer(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        topAlpha = 0.18f,
        bottomAlpha = 0.05f
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(ElectricLime.copy(alpha = 0.18f))
                    .border(1.dp, glassBorderBrush(ElectricLime, 0.6f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.SportsEsports, contentDescription = null, tint = ElectricLime, modifier = Modifier.size(34.dp))
            }
            Text("Your Arena Is Empty", style = MaterialTheme.typography.headlineSmall, color = InkPrimary)
            Text(
                text = "Add installed games or apps to build your customizable clear-glass launcher grid with playtime tracking, auto Do Not Disturb, and per-game performance toggles.",
                style = MaterialTheme.typography.bodyMedium,
                color = InkSecondary
            )
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = onBrowseApps,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("empty_add_game_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ElectricLime.copy(alpha = 0.88f), contentColor = InkOnAccent)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (detectedCount > 0) "Browse $detectedCount Installed Apps" else "Scan Installed Apps",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

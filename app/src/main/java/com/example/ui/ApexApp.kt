package com.example.ui

import android.Manifest
import android.app.Activity
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.graphics.Rect
import android.os.Build
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.rounded.Nightlight
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.system.BarrageMessage
import com.example.system.BarrageNotificationBus
import com.example.system.GameShortcutId
import com.example.system.ScoutFilterMode
import com.example.ui.components.AmbientGlassBackdrop
import com.example.ui.components.FloatingOverlayHud
import com.example.ui.components.GlassContainer
import com.example.ui.components.TacticalCrosshairOverlay
import com.example.ui.components.crosshairPaletteColor
import com.example.ui.components.glassBorderBrush
import com.example.ui.components.scoutFilterOverlayColor
import com.example.ui.screens.ArenaDashboardScreen
import com.example.ui.screens.HudTelemetryScreen
import com.example.ui.screens.ShieldSettingsScreen
import com.example.ui.screens.TouchLabScreen
import com.example.ui.sheets.AddGamePickerSheet
import com.example.ui.sheets.BarrageNotificationSheet
import com.example.ui.sheets.GameProfileSheet
import com.example.ui.sheets.PermissionOnboardingSheet
import com.example.ui.sheets.ShortcutSortSheet
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.ElectricLime
import com.example.ui.theme.GlassNavTint
import com.example.ui.theme.InkOnAccent
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.ThermalAmber
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private data class NavTabSpec(
    val destination: ApexDestination,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val NavTabs = listOf(
    NavTabSpec(ApexDestination.ARENA, Icons.Rounded.SportsEsports, Icons.Outlined.SportsEsports, "nav_arena"),
    NavTabSpec(ApexDestination.HUD, Icons.Rounded.Speed, Icons.Outlined.Speed, "nav_hud"),
    NavTabSpec(ApexDestination.TOUCH, Icons.Rounded.TouchApp, Icons.Outlined.TouchApp, "nav_touch"),
    NavTabSpec(ApexDestination.SHIELD, Icons.Rounded.Shield, Icons.Outlined.Shield, "nav_shield")
)

@Composable
fun ApexApp(viewModel: ApexViewModel) {
    val profiles by viewModel.profiles.collectAsStateWithLifecycle()
    val sessions by viewModel.recentSessions.collectAsStateWithLifecycle()
    val macros by viewModel.macros.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
    val isScanning by viewModel.isScanningApps.collectAsStateWithLifecycle()
    val isBoosting by viewModel.isBoosting.collectAsStateWithLifecycle()
    val lastBoostResult by viewModel.lastBoostResult.collectAsStateWithLifecycle()
    val currentTab by viewModel.currentTab.collectAsStateWithLifecycle()
    val isOrganizeMode by viewModel.isOrganizeMode.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val editingPackage by viewModel.editingGamePackage.collectAsStateWithLifecycle()
    val showAddGameSheet by viewModel.showAddGameSheet.collectAsStateWithLifecycle()
    val showBarrageSheet by viewModel.showBarrageSheet.collectAsStateWithLifecycle()
    val showShortcutSortSheet by viewModel.showShortcutSortSheet.collectAsStateWithLifecycle()
    val showPermissionSheet by viewModel.showPermissionSheet.collectAsStateWithLifecycle()
    val settingsLoaded by viewModel.settingsLoaded.collectAsStateWithLifecycle()
    val touchLabShowMacros by viewModel.touchLabShowMacros.collectAsStateWithLifecycle()
    val overlayExpanded by viewModel.overlayExpanded.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val haptics = LocalHapticFeedback.current
    val context = LocalContext.current
    val activity = context as? Activity
    val rootView = LocalView.current

    val hapticTick: () -> Unit = {
        if (settings.hapticsEnabled) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        viewModel.startSystemOverlayIfAllowed()
    }

    val ensureNotifAndToggleOverlay: () -> Unit = {
        hapticTick()
        if (!settings.overlayEnabled &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        viewModel.toggleOverlayEnabled()
    }

    // Apply real Android system gesture exclusion rects when Disable Gestures is ON
    LaunchedEffect(settings.disableGesturesEnabled, settings.edgeGuardDp) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            rootView.post {
                if (settings.disableGesturesEnabled || settings.blockQuickGesturesEnabled) {
                    val w = rootView.width
                    val h = rootView.height
                    val band = (settings.edgeGuardDp.coerceAtLeast(20) * rootView.resources.displayMetrics.density).roundToInt()
                    val half = (h / 2)
                    val rectH = (190 * rootView.resources.displayMetrics.density).roundToInt()
                    rootView.systemGestureExclusionRects = listOf(
                        Rect(0, (half - rectH).coerceAtLeast(0), band, (half + rectH).coerceAtMost(h)),
                        Rect((w - band).coerceAtLeast(0), (half - rectH).coerceAtLeast(0), w, (half + rectH).coerceAtMost(h))
                    )
                } else {
                    rootView.systemGestureExclusionRects = emptyList()
                }
            }
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.snackbarEvents.collect { msg -> snackbarHostState.showSnackbar(msg) }
    }

    LaunchedEffect(settings.keepScreenOn, settings.brightnessLockPct, settings.lockOrientation) {
        val window = activity?.window ?: return@LaunchedEffect
        if (settings.keepScreenOn) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val lp = window.attributes
        lp.screenBrightness = if (settings.brightnessLockPct in 15..100) {
            settings.brightnessLockPct / 100f
        } else {
            WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        }
        window.attributes = lp

        activity.requestedOrientation = if (settings.lockOrientation) {
            ActivityInfo.SCREEN_ORIENTATION_LOCKED
        } else {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
    }

    BackHandler(enabled = currentTab != ApexDestination.ARENA) {
        viewModel.selectTab(ApexDestination.ARENA)
    }

    val activeShortcutsSet = remember(settings, telemetry) {
        buildSet {
            if (settings.barrageEnabled) add(GameShortcutId.BARRAGE)
            if (settings.aiPreLaunchEnabled) add(GameShortcutId.AI_PRELAUNCH)
            if (settings.keepScreenOn) add(GameShortcutId.AI_KEEP_ALIVE)
            if (settings.disableGesturesEnabled) add(GameShortcutId.DISABLE_GESTURES)
            if (settings.blockQuickGesturesEnabled) add(GameShortcutId.BLOCK_QUICK)
            if (settings.overlayEnabled) add(GameShortcutId.FLOATING_DISPLAY)
            if (settings.hangUpDimEnabled) add(GameShortcutId.HANG_UP)
            if (settings.popUpBlockEnabled) add(GameShortcutId.POPUP_BLOCK)
            if (settings.blockCallsEnabled) add(GameShortcutId.BLOCK_CALLS)
            if (settings.crosshairEnabled) add(GameShortcutId.AIM_CROSSHAIR)
            if (settings.scoutFilterMode != ScoutFilterMode.OFF) add(GameShortcutId.SCOUT_FILTER)
            if (settings.activeMacroId > 0L) add(GameShortcutId.MACRO)
            if (telemetry.dndActive) add(GameShortcutId.POPUP_BLOCK)
        }
    }

    AmbientGlassBackdrop {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = {
                    SnackbarHost(hostState = snackbarHostState) { data ->
                        Snackbar(
                            snackbarData = data,
                            shape = RoundedCornerShape(16.dp),
                            containerColor = GlassNavTint,
                            contentColor = InkPrimary,
                            modifier = Modifier
                                .padding(horizontal = 16.dp, vertical = if (useRail) 12.dp else 88.dp)
                                .border(1.dp, glassBorderBrush(), RoundedCornerShape(16.dp))
                        )
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            top = innerPadding.calculateTopPadding(),
                            bottom = if (useRail) innerPadding.calculateBottomPadding() else 0.dp
                        )
                ) {
                    if (useRail) {
                        NavigationRail(
                            containerColor = Color.White.copy(alpha = 0.08f),
                            contentColor = InkPrimary,
                            modifier = Modifier.fillMaxHeight().windowInsetsPadding(WindowInsets.navigationBars)
                        ) {
                            Spacer(Modifier.weight(0.2f))
                            NavTabs.forEach { tab ->
                                val selected = currentTab == tab.destination
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { hapticTick(); viewModel.selectTab(tab.destination) },
                                    icon = { Icon(if (selected) tab.selectedIcon else tab.unselectedIcon, tab.destination.label) },
                                    label = { Text(tab.destination.label, style = MaterialTheme.typography.labelSmall) },
                                    modifier = Modifier.testTag(tab.testTag),
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = InkOnAccent,
                                        selectedTextColor = ElectricLime,
                                        indicatorColor = ElectricLime,
                                        unselectedIconColor = InkSecondary,
                                        unselectedTextColor = InkSecondary
                                    )
                                )
                            }
                            Spacer(Modifier.weight(1f))
                        }
                    }

                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                        Box(modifier = Modifier.widthIn(max = 840.dp).fillMaxSize()) {
                            AnimatedContent(
                                targetState = currentTab,
                                transitionSpec = { fadeIn() togetherWith fadeOut() },
                                label = "screenSwitch"
                            ) { destination ->
                                when (destination) {
                                    ApexDestination.ARENA -> ArenaDashboardScreen(
                                        profiles = profiles,
                                        installedApps = installedApps,
                                        telemetry = telemetry,
                                        settings = settings,
                                        isBoosting = isBoosting,
                                        lastBoostResult = lastBoostResult,
                                        isOrganizeMode = isOrganizeMode,
                                        onBoostNow = { hapticTick(); viewModel.triggerBoostNow() },
                                        onToggleOverlay = ensureNotifAndToggleOverlay,
                                        onGrantOverlayPermission = { hapticTick(); viewModel.openOverlayPermissionSettings() },
                                        onToggleDnd = { hapticTick(); viewModel.toggleDndNow() },
                                        onOpenAddGame = { viewModel.openAddGameSheet() },
                                        onToggleOrganize = { viewModel.toggleOrganizeMode() },
                                        onSetGridColumns = { viewModel.setGridColumns(it) },
                                        onLaunchGame = { hapticTick(); viewModel.launchGame(it) },
                                        onCycleBoostProfile = { hapticTick(); viewModel.cycleBoostProfile(it) },
                                        onToggleGameDnd = { hapticTick(); viewModel.toggleGameAutoDnd(it) },
                                        onOpenGameEditor = { viewModel.openGameProfileEditor(it) },
                                        onTogglePin = { viewModel.togglePinGame(it) },
                                        onMoveGame = { pkg, dir -> viewModel.moveGame(pkg, dir) },
                                        onRemoveGame = { viewModel.removeGame(it) }
                                    )

                                    ApexDestination.HUD -> HudTelemetryScreen(
                                        telemetry = telemetry,
                                        settings = settings,
                                        sessions = sessions,
                                        isBoosting = isBoosting,
                                        onBoostNow = { hapticTick(); viewModel.triggerBoostNow() },
                                        onUpdateSettings = { viewModel.updateSettings(it) },
                                        onGrantOverlayPermission = { hapticTick(); viewModel.openOverlayPermissionSettings() },
                                        onToggleSystemOverlay = ensureNotifAndToggleOverlay,
                                        onOpenBarrageSheet = { hapticTick(); viewModel.openBarrageSheet() },
                                        onOpenShortcutSort = { hapticTick(); viewModel.openShortcutSortSheet() },
                                        onToggleHangUpDim = {
                                            hapticTick()
                                            viewModel.executeShortcut(GameShortcutId.HANG_UP)
                                        },
                                        onGrantUsageAccess = {
                                            hapticTick()
                                            viewModel.openUsageAccessSettings()
                                        },
                                        onClearSessions = { viewModel.clearSessionHistory() }
                                    )

                                    ApexDestination.TOUCH -> TouchLabScreen(
                                        settings = settings,
                                        macros = macros,
                                        showMacros = touchLabShowMacros,
                                        onToggleShowMacros = { viewModel.setTouchLabShowMacros(it) },
                                        onUpdateSettings = { viewModel.updateSettings(it) },
                                        onApplyPreset = { name, sens, swipe, edge, accel, dz ->
                                            hapticTick()
                                            viewModel.applyTouchPreset(name, sens, swipe, edge, accel, dz)
                                        },
                                        onSaveMacro = { hapticTick(); viewModel.saveMacro(it) },
                                        onDeleteMacro = { viewModel.deleteMacro(it) },
                                        onToggleMacroFavorite = { viewModel.toggleMacroFavorite(it) },
                                        onSetActiveMacro = { viewModel.setActiveMacro(it) },
                                        onMarkMacroRun = { viewModel.markMacroRun(it) }
                                    )

                                    ApexDestination.SHIELD -> ShieldSettingsScreen(
                                        telemetry = telemetry,
                                        settings = settings,
                                        profiles = profiles,
                                        onToggleDnd = { hapticTick(); viewModel.toggleDndNow() },
                                        onSetDndMode = { viewModel.setDndMode(it) },
                                        onOpenDndSettings = { viewModel.openDndAccessSettings() },
                                        onOpenUsageSettings = { viewModel.openUsageAccessSettings() },
                                        onUpdateSettings = { viewModel.updateSettings(it) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (!useRail) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    GlassFloatingNavDock(
                        currentTab = currentTab,
                        onSelectTab = { dest -> hapticTick(); viewModel.selectTab(dest) }
                    )
                }
            }

            // In-app Barrage ticker overlay when system overlay service is not active
            if (!telemetry.overlayServiceRunning && settings.barrageEnabled) {
                InAppBarrageOverlay(
                    speedMs = settings.barrageSpeed.durationMs,
                    opacity = settings.barrageOpacity,
                    maxLines = settings.barrageLines
                )
            }

            // Subtle non-blocking Scout display filter tint inside Apex Mode
            if (!telemetry.overlayServiceRunning && settings.scoutFilterMode != ScoutFilterMode.OFF) {
                Box(modifier = Modifier.fillMaxSize().background(scoutFilterOverlayColor(settings.scoutFilterMode)))
            }

            // Crosshair & sidebar only show over apps added to the Game Launcher via FloatingHudService.
            // In-app Barrage & Scout previews remain available inside Barrage Studio and the dashboard.

            // Hang Up / AFK Dim Curtain (double-tap to wake!)
            if (!telemetry.overlayServiceRunning && settings.hangUpDimEnabled) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.88f))
                        .pointerInput(Unit) {
                            detectTapGestures(onDoubleTap = {
                                hapticTick()
                                viewModel.updateSettings { it.copy(hangUpDimEnabled = false) }
                            })
                        }
                        .testTag("hang_up_dim_curtain"),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Nightlight, contentDescription = null, tint = ThermalAmber.copy(alpha = 0.72f), modifier = Modifier.size(34.dp))
                        Text("HANG UP • AFK DIM", style = MaterialTheme.typography.titleMedium, color = InkPrimary.copy(alpha = 0.72f))
                        Text("Double-tap anywhere to wake screen", style = MaterialTheme.typography.bodySmall, color = InkSecondary.copy(alpha = 0.6f))
                    }
                }
            }

            if (showAddGameSheet) {
                AddGamePickerSheet(
                    installedApps = installedApps,
                    addedPackages = profiles.map { it.packageName }.toSet(),
                    isScanning = isScanning,
                    searchQuery = searchQuery,
                    onSearchChange = { viewModel.updateSearchQuery(it) },
                    onRefreshScan = { viewModel.refreshInstalledAppsAndSeedGames() },
                    onToggleApp = { app, coverKey -> hapticTick(); viewModel.addOrRemoveInstalledApp(app, coverKey) },
                    onDismiss = { viewModel.closeAddGameSheet() }
                )
            }

            if (showBarrageSheet) {
                BarrageNotificationSheet(
                    settings = settings,
                    listenerGranted = telemetry.barragePermissionGranted,
                    onUpdateSettings = { viewModel.updateSettings(it) },
                    onOpenListenerSettings = { viewModel.openBarrageListenerSettings() },
                    onSendTestBarrage = { hapticTick(); viewModel.sendTestBarrage() },
                    onDismiss = { viewModel.closeBarrageSheet() }
                )
            }

            if (showShortcutSortSheet) {
                ShortcutSortSheet(
                    currentOrder = GameShortcutId.fromCsv(settings.shortcutOrderCsv),
                    activeSet = activeShortcutsSet,
                    onSaveOrder = { hapticTick(); viewModel.saveShortcutOrder(it) },
                    onDismiss = { viewModel.closeShortcutSortSheet() }
                )
            }

            if (settingsLoaded && showPermissionSheet) {
                PermissionOnboardingSheet(
                    telemetry = telemetry,
                    onOpenOverlaySettings = { hapticTick(); viewModel.openOverlayPermissionSettings() },
                    onOpenUsageSettings = { hapticTick(); viewModel.openUsageAccessSettings() },
                    onOpenDndSettings = { hapticTick(); viewModel.openDndAccessSettings() },
                    onOpenBarrageSettings = { hapticTick(); viewModel.openBarrageListenerSettings() },
                    onOpenWriteSettings = { hapticTick(); viewModel.openWriteSettings() },
                    onRefreshStatus = { viewModel.refreshPermissionsStatus() },
                    onComplete = { hapticTick(); viewModel.completePermissionOnboarding() }
                )
            }

            val editingProfile = profiles.find { it.packageName == editingPackage }
            if (editingProfile != null) {
                GameProfileSheet(
                    profile = editingProfile,
                    supportedRefreshRates = telemetry.supportedRefreshRates,
                    onSave = { viewModel.saveGameProfile(it) },
                    onLaunch = { viewModel.launchGame(it) },
                    onRemove = { viewModel.removeGame(it) },
                    onDismiss = { viewModel.closeGameProfileEditor() }
                )
            }
        }
    }
}

@Composable
private fun InAppBarrageOverlay(
    speedMs: Long,
    opacity: Float,
    maxLines: Int
) {
    val active = remember { mutableStateListOf<Pair<BarrageMessage, Int>>() }
    var laneCounter = remember { 0 }

    LaunchedEffect(Unit) {
        BarrageNotificationBus.messages.collect { msg ->
            val lane = laneCounter % maxLines.coerceIn(1, 3)
            laneCounter++
            active.add(msg to lane)
            if (active.size > 6) active.removeAt(0)
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(top = 8.dp)
            .height((maxLines.coerceIn(1, 3) * 34).dp)
    ) {
        val widthPx = with(LocalDensity.current) { maxWidth.toPx() }.coerceAtLeast(320f)
        active.forEach { (msg, lane) ->
            val progress = remember(msg.id) { Animatable(widthPx + 40f) }
            LaunchedEffect(msg.id) {
                launch {
                    progress.animateTo(
                        targetValue = -widthPx * 1.15f,
                        animationSpec = tween(durationMillis = speedMs.toInt(), easing = LinearEasing)
                    )
                    active.removeAll { it.first.id == msg.id }
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .padding(top = (lane * 30).dp)
                    .offset { IntOffset(progress.value.roundToInt(), 0) }
                    .alpha(opacity.coerceIn(0.2f, 1f))
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.56f))
                    .border(0.8.dp, CyberCyan.copy(alpha = 0.5f), CircleShape)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(msg.appLabel, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = CyberCyan)
                Text(msg.text, style = MaterialTheme.typography.labelMedium, color = InkPrimary, maxLines = 1, overflow = TextOverflow.Clip)
            }
        }
    }
}

@Composable
private fun GlassFloatingNavDock(
    currentTab: ApexDestination,
    onSelectTab: (ApexDestination) -> Unit
) {
    GlassContainer(
        shape = RoundedCornerShape(30.dp),
        topAlpha = 0.22f,
        bottomAlpha = 0.08f,
        tint = Color.White,
        borderWidth = 1.dp,
        modifier = Modifier.widthIn(max = 460.dp).fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(GlassNavTint.copy(alpha = 0.42f))
                .padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            NavTabs.forEach { tab ->
                val selected = currentTab == tab.destination
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .then(
                            if (selected) {
                                Modifier
                                    .background(ElectricLime.copy(alpha = 0.24f))
                                    .border(1.dp, glassBorderBrush(ElectricLime, 0.7f), RoundedCornerShape(24.dp))
                            } else Modifier
                        )
                        .clickable { onSelectTab(tab.destination) }
                        .testTag(tab.testTag),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Icon(
                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                            contentDescription = tab.destination.label,
                            tint = if (selected) ElectricLime else InkSecondary,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = tab.destination.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) ElectricLime else InkSecondary,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

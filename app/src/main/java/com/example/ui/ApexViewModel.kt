package com.example.ui

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ApexDatabase
import com.example.data.ApexPreferences
import com.example.data.ApexSettings
import com.example.data.GameProfileEntity
import com.example.data.GameRepository
import com.example.data.GameSessionEntity
import com.example.data.MacroEntity
import com.example.system.BarrageNotificationBus
import com.example.system.BoostProfile
import com.example.system.BoostResult
import com.example.system.CrosshairStyle
import com.example.system.DndController
import com.example.system.DndMode
import com.example.system.GameShortcutActions
import com.example.system.GameShortcutId
import com.example.system.HardwareTelemetryEngine
import com.example.system.InstalledAppInfo
import com.example.system.InstalledAppScanner
import com.example.system.ScoutFilterMode
import com.example.system.SystemTelemetry
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class ApexDestination(val label: String) {
    ARENA("Arena"),
    HUD("HUD"),
    TOUCH("Lab"),
    SHIELD("Shield")
}

data class ActiveLaunchSession(
    val packageName: String,
    val displayName: String,
    val startedAtWall: Long,
    val startedAtElapsed: Long,
    val boostProfile: String,
    val fpsSnapshot: Int
)

class ApexViewModel(application: Application) : AndroidViewModel(application) {

    private val database = ApexDatabase.getInstance(application)
    private val preferences = ApexPreferences(application)
    private val telemetryEngine = HardwareTelemetryEngine(application)
    private val appScanner = InstalledAppScanner(application)
    private val dndController = DndController(application)
    private val repository = GameRepository(
        gameDao = database.gameDao(),
        preferences = preferences,
        telemetryEngine = telemetryEngine,
        appScanner = appScanner,
        dndController = dndController
    )

    val profiles: StateFlow<List<GameProfileEntity>> = repository.profilesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentSessions: StateFlow<List<GameSessionEntity>> = repository.recentSessionsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val macros: StateFlow<List<MacroEntity>> = repository.macrosFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _settingsLoaded = MutableStateFlow(false)
    val settingsLoaded: StateFlow<Boolean> = _settingsLoaded.asStateFlow()

    val settings: StateFlow<ApexSettings> = repository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ApexSettings())

    private val _telemetry = MutableStateFlow(SystemTelemetry())
    val telemetry: StateFlow<SystemTelemetry> = _telemetry.asStateFlow()

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps.asStateFlow()

    private val _isScanningApps = MutableStateFlow(false)
    val isScanningApps: StateFlow<Boolean> = _isScanningApps.asStateFlow()

    private val _isBoosting = MutableStateFlow(false)
    val isBoosting: StateFlow<Boolean> = _isBoosting.asStateFlow()

    private val _lastBoostResult = MutableStateFlow<BoostResult?>(null)
    val lastBoostResult: StateFlow<BoostResult?> = _lastBoostResult.asStateFlow()

    private val _currentTab = MutableStateFlow(ApexDestination.ARENA)
    val currentTab: StateFlow<ApexDestination> = _currentTab.asStateFlow()

    private val _isOrganizeMode = MutableStateFlow(false)
    val isOrganizeMode: StateFlow<Boolean> = _isOrganizeMode.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _editingGamePackage = MutableStateFlow<String?>(null)
    val editingGamePackage: StateFlow<String?> = _editingGamePackage.asStateFlow()

    private val _showAddGameSheet = MutableStateFlow(false)
    val showAddGameSheet: StateFlow<Boolean> = _showAddGameSheet.asStateFlow()

    private val _showBarrageSheet = MutableStateFlow(false)
    val showBarrageSheet: StateFlow<Boolean> = _showBarrageSheet.asStateFlow()

    private val _showShortcutSortSheet = MutableStateFlow(false)
    val showShortcutSortSheet: StateFlow<Boolean> = _showShortcutSortSheet.asStateFlow()

    private val _showPermissionSheet = MutableStateFlow(false)
    val showPermissionSheet: StateFlow<Boolean> = _showPermissionSheet.asStateFlow()

    private val _touchLabShowMacros = MutableStateFlow(false)
    val touchLabShowMacros: StateFlow<Boolean> = _touchLabShowMacros.asStateFlow()

    private val _overlayExpanded = MutableStateFlow(false)
    val overlayExpanded: StateFlow<Boolean> = _overlayExpanded.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    private var activeLaunchSession: ActiveLaunchSession? = null
    private var telemetryLoopStarted = false

    init {
        viewModelScope.launch {
            var checkedOnboarding = false
            repository.settingsFlow.collect { loaded ->
                _settingsLoaded.value = true
                if (!checkedOnboarding) {
                    checkedOnboarding = true
                    if (!loaded.hasCompletedPermissionOnboarding) {
                        _showPermissionSheet.value = true
                    }
                }
            }
        }
        refreshInstalledAppsAndSeedGames()
        startTelemetryLoop()
    }

    fun onAppResumed() {
        telemetryEngine.startFrameMonitoring()
        finalizeActiveLaunchSessionIfAny()
        val app = getApplication<Application>()
        if (settings.value.overlayEnabled && com.example.system.FloatingHudService.canDrawOverlays(app)) {
            if (!com.example.system.FloatingHudService.isRunning.value) {
                com.example.system.FloatingHudService.start(app)
            } else {
                com.example.system.FloatingHudService.clearLaunchedGame(app)
            }
        }
        refreshQuickSystemStatus()
    }

    fun onAppPaused() {
        telemetryEngine.stopFrameMonitoring()
    }

    private fun startTelemetryLoop() {
        if (telemetryLoopStarted) return
        telemetryLoopStarted = true
        telemetryEngine.startFrameMonitoring()
        viewModelScope.launch {
            while (true) {
                val sample = repository.sampleTelemetry(getApplication())
                _telemetry.value = sample
                delay(1000L)
            }
        }
    }

    private fun refreshQuickSystemStatus() {
        viewModelScope.launch {
            _telemetry.value = repository.sampleTelemetry(getApplication())
        }
    }

    fun refreshInstalledAppsAndSeedGames() {
        if (_isScanningApps.value) return
        viewModelScope.launch {
            _isScanningApps.value = true
            try {
                val apps = repository.scanInstalledApps()
                _installedApps.value = apps
                val currentSettings = repository.settingsFlow.first()
                if (!currentSettings.hasInitialSeedDone) {
                    val detectedGames = apps.filter { it.isDetectedGame }
                    if (detectedGames.isNotEmpty()) {
                        val coverKeys = listOf("sci_fi", "tactical", "fantasy")
                        val seedEntities = detectedGames.mapIndexed { index, app ->
                            GameProfileEntity(
                                packageName = app.packageName,
                                displayName = app.label,
                                genreTag = "Game",
                                coverArtKey = coverKeys[index % coverKeys.size],
                                sortOrder = index,
                                isPinned = index == 0,
                                boostProfile = BoostProfile.BALANCED.name,
                                targetFps = 60,
                                autoDnd = true,
                                trackedPlaytimeMs = app.systemUsageMs
                            )
                        }
                        repository.insertProfilesIgnore(seedEntities)
                    }
                    repository.updateSettings { it.copy(hasInitialSeedDone = true) }
                }
            } finally {
                _isScanningApps.value = false
            }
        }
    }

    fun selectTab(destination: ApexDestination) {
        _currentTab.value = destination
        if (destination != ApexDestination.ARENA) {
            _isOrganizeMode.value = false
        }
    }

    fun setTouchLabShowMacros(show: Boolean) {
        _touchLabShowMacros.value = show
    }

    fun toggleOrganizeMode() {
        _isOrganizeMode.value = !_isOrganizeMode.value
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun openAddGameSheet() {
        _showAddGameSheet.value = true
        if (_installedApps.value.isEmpty()) refreshInstalledAppsAndSeedGames()
    }

    fun closeAddGameSheet() {
        _showAddGameSheet.value = false
    }

    fun openBarrageSheet() {
        _showBarrageSheet.value = true
    }

    fun closeBarrageSheet() {
        _showBarrageSheet.value = false
    }

    fun openShortcutSortSheet() {
        _showShortcutSortSheet.value = true
    }

    fun closeShortcutSortSheet() {
        _showShortcutSortSheet.value = false
    }

    fun openBarrageListenerSettings() {
        BarrageNotificationBus.openListenerSettings(getApplication())
    }

    fun sendTestBarrage() {
        BarrageNotificationBus.emit("Apex Test", "Barrage speed & opacity test message drifting across screen!")
        if (!settings.value.barrageEnabled) {
            updateSettings { it.copy(barrageEnabled = true) }
        }
        viewModelScope.launch {
            _snackbarEvents.emit("Test barrage sent!")
        }
    }

    fun saveShortcutOrder(order: List<GameShortcutId>) {
        updateSettings { it.copy(shortcutOrderCsv = GameShortcutId.toCsv(order)) }
        viewModelScope.launch {
            _snackbarEvents.emit("Shortcut order saved to Game Space")
        }
    }

    fun executeShortcut(shortcut: GameShortcutId) {
        val app = getApplication<Application>()
        when (shortcut) {
            GameShortcutId.WLAN -> GameShortcutActions.openWifiPanel(app)
            GameShortcutId.BARRAGE -> openBarrageSheet()
            GameShortcutId.MACRO -> {
                _touchLabShowMacros.value = true
                _currentTab.value = ApexDestination.TOUCH
            }
            GameShortcutId.AI_PRELAUNCH -> {
                val next = !settings.value.aiPreLaunchEnabled
                updateSettings { it.copy(aiPreLaunchEnabled = next) }
                emitToast(if (next) "AI Pre-launch boost enabled" else "AI Pre-launch boost disabled")
            }
            GameShortcutId.AI_KEEP_ALIVE -> {
                val next = !settings.value.keepScreenOn
                updateSettings { it.copy(keepScreenOn = next) }
                emitToast(if (next) "Keep screen alive ON" else "Keep screen alive OFF")
            }
            GameShortcutId.REFRESH_RATE -> {
                GameShortcutActions.openDisplaySettings(app)
                emitToast("Adjust display refresh rate in System Display settings")
            }
            GameShortcutId.BYPASS_CHARGING -> {
                GameShortcutActions.openBatterySettings(app)
                emitToast("Hardware bypass charging requires OEM firmware; opened Battery settings")
            }
            GameShortcutId.TOUCH_CONTROL -> {
                _touchLabShowMacros.value = false
                _currentTab.value = ApexDestination.TOUCH
            }
            GameShortcutId.WIFI_OPT -> {
                triggerBoostNow()
                GameShortcutActions.openWifiPanel(app)
            }
            GameShortcutId.DISABLE_GESTURES -> {
                val next = !settings.value.disableGesturesEnabled
                updateSettings { it.copy(disableGesturesEnabled = next) }
                emitToast(if (next) "Edge back-gestures guarded" else "Edge back-gestures restored")
            }
            GameShortcutId.BLOCK_QUICK -> {
                val next = !settings.value.blockQuickGesturesEnabled
                updateSettings { it.copy(blockQuickGesturesEnabled = next) }
                emitToast(if (next) "Quick edge gestures locked" else "Quick edge gestures unlocked")
            }
            GameShortcutId.FLOATING_DISPLAY -> toggleOverlayEnabled()
            GameShortcutId.HANG_UP -> {
                val next = !settings.value.hangUpDimEnabled
                updateSettings { it.copy(hangUpDimEnabled = next) }
                emitToast(if (next) "Hang Up AFK dim active — double-tap to wake" else "Screen restored")
            }
            GameShortcutId.POPUP_BLOCK -> {
                val next = !settings.value.popUpBlockEnabled
                updateSettings { it.copy(popUpBlockEnabled = next) }
                if (dndController.isAccessGranted()) {
                    repository.toggleDnd(next, if (next) DndMode.PRIORITY else settings.value.dndMode)
                    refreshQuickSystemStatus()
                    emitToast(if (next) "Pop-up blocking ON (DND Priority)" else "Pop-up blocking OFF")
                } else {
                    dndController.openDndAccessSettings()
                    emitToast("Grant DND access to block notification pop-ups")
                }
            }
            GameShortcutId.BLOCK_CALLS -> {
                val next = !settings.value.blockCallsEnabled
                updateSettings { it.copy(blockCallsEnabled = next) }
                if (dndController.isAccessGranted()) {
                    repository.toggleDnd(next, if (next) DndMode.ALARMS else settings.value.dndMode)
                    refreshQuickSystemStatus()
                    emitToast(if (next) "Call silencing ON (Alarms Only)" else "Call silencing OFF")
                } else {
                    dndController.openDndAccessSettings()
                    emitToast("Grant DND access to silence incoming calls")
                }
            }
            GameShortcutId.AIM_CROSSHAIR -> {
                val next = !settings.value.crosshairEnabled
                updateSettings { it.copy(crosshairEnabled = next) }
                emitToast(if (next) "Crosshair ON" else "Crosshair OFF")
            }
            GameShortcutId.SCOUT_FILTER -> {
                val modes = ScoutFilterMode.entries
                val next = modes[(modes.indexOf(settings.value.scoutFilterMode) + 1) % modes.size]
                updateSettings { it.copy(scoutFilterMode = next) }
                emitToast("Scout Filter: ${next.label}")
            }
            GameShortcutId.SORT_SETTINGS -> openShortcutSortSheet()
        }
    }

    private fun emitToast(msg: String) {
        viewModelScope.launch { _snackbarEvents.emit(msg) }
    }

    fun openGameProfileEditor(packageName: String) {
        _editingGamePackage.value = packageName
    }

    fun closeGameProfileEditor() {
        _editingGamePackage.value = null
    }

    fun setOverlayExpanded(expanded: Boolean) {
        _overlayExpanded.value = expanded
    }

    fun toggleOverlayEnabled() {
        val app = getApplication<Application>()
        val targetEnabled = !settings.value.overlayEnabled
        viewModelScope.launch {
            repository.updateSettings { it.copy(overlayEnabled = targetEnabled) }
            if (targetEnabled) {
                if (com.example.system.FloatingHudService.canDrawOverlays(app)) {
                    com.example.system.FloatingHudService.start(app)
                    _snackbarEvents.emit("Floating HUD active over all games")
                } else {
                    com.example.system.FloatingHudService.openOverlayPermissionSettings(app)
                    _snackbarEvents.emit("Allow \"Display over other apps\" to show HUD in games")
                }
            } else {
                com.example.system.FloatingHudService.stop(app)
                _snackbarEvents.emit("Floating HUD stopped")
            }
            refreshQuickSystemStatus()
        }
    }

    fun openOverlayPermissionSettings() {
        com.example.system.FloatingHudService.openOverlayPermissionSettings(getApplication())
    }

    fun startSystemOverlayIfAllowed() {
        val app = getApplication<Application>()
        if (settings.value.overlayEnabled && com.example.system.FloatingHudService.canDrawOverlays(app)) {
            com.example.system.FloatingHudService.start(app)
            refreshQuickSystemStatus()
        }
    }

    fun updateSettings(block: (ApexSettings) -> ApexSettings) {
        viewModelScope.launch { repository.updateSettings(block) }
    }

    fun setGridColumns(columns: Int) {
        updateSettings { it.copy(gridColumns = columns.coerceIn(2, 3)) }
    }

    fun setCrosshairStyle(style: CrosshairStyle) {
        updateSettings { it.copy(crosshairStyle = style) }
    }

    // Macro CRUD
    fun saveMacro(macro: MacroEntity) {
        viewModelScope.launch {
            val id = repository.upsertMacro(macro)
            repository.updateSettings { it.copy(activeMacroId = id) }
            _snackbarEvents.emit("Saved macro \"${macro.name}\"")
        }
    }

    fun deleteMacro(id: Long) {
        viewModelScope.launch {
            repository.deleteMacro(id)
            if (settings.value.activeMacroId == id) {
                repository.updateSettings { it.copy(activeMacroId = 0L) }
            }
            _snackbarEvents.emit("Macro deleted")
        }
    }

    fun toggleMacroFavorite(macro: MacroEntity) {
        viewModelScope.launch {
            repository.upsertMacro(macro.copy(isFavorite = !macro.isFavorite))
        }
    }

    fun setActiveMacro(id: Long) {
        updateSettings { it.copy(activeMacroId = id) }
    }

    fun markMacroRun(id: Long) {
        viewModelScope.launch { repository.markMacroRun(id) }
    }

    fun addOrRemoveInstalledApp(app: InstalledAppInfo, coverKey: String = "app_icon") {
        viewModelScope.launch {
            val existing = repository.getAllProfilesSnapshot().find { it.packageName == app.packageName }
            if (existing != null) {
                repository.deleteProfile(app.packageName)
                _snackbarEvents.emit("Removed ${app.label} from Arena")
            } else {
                val maxOrder = repository.getAllProfilesSnapshot().maxOfOrNull { it.sortOrder } ?: -1
                val entity = GameProfileEntity(
                    packageName = app.packageName,
                    displayName = app.label,
                    genreTag = if (app.isDetectedGame) "Game" else "App",
                    coverArtKey = coverKey,
                    sortOrder = maxOrder + 1,
                    isPinned = false,
                    boostProfile = BoostProfile.BALANCED.name,
                    targetFps = if (_telemetry.value.supportedRefreshRates.any { it >= 90 }) 90 else 60,
                    autoDnd = settings.value.autoDndOnLaunch,
                    touchSensitivity = settings.value.touchSensitivity,
                    swipeResponsiveness = settings.value.swipeResponsiveness,
                    edgeGuardDp = settings.value.edgeGuardDp,
                    pointerAcceleration = settings.value.pointerAcceleration,
                    aimDeadzone = settings.value.aimDeadzone,
                    trackedPlaytimeMs = app.systemUsageMs
                )
                repository.upsertProfile(entity)
                _snackbarEvents.emit("Added ${app.label} to Arena")
            }
        }
    }

    fun removeGame(packageName: String) {
        viewModelScope.launch {
            val name = profiles.value.find { it.packageName == packageName }?.displayName ?: "App"
            repository.deleteProfile(packageName)
            if (_editingGamePackage.value == packageName) _editingGamePackage.value = null
            _snackbarEvents.emit("Removed $name from Arena")
        }
    }

    fun togglePinGame(profile: GameProfileEntity) {
        viewModelScope.launch { repository.updateProfile(profile.copy(isPinned = !profile.isPinned)) }
    }

    fun cycleBoostProfile(profile: GameProfileEntity) {
        val next = when (parseBoostProfile(profile.boostProfile)) {
            BoostProfile.ECO -> BoostProfile.BALANCED
            BoostProfile.BALANCED -> BoostProfile.TURBO
            BoostProfile.TURBO -> BoostProfile.ECO
        }
        viewModelScope.launch {
            repository.updateProfile(profile.copy(boostProfile = next.name))
            _snackbarEvents.emit("${profile.displayName}: ${next.label}")
        }
    }

    fun toggleGameAutoDnd(profile: GameProfileEntity) {
        viewModelScope.launch { repository.updateProfile(profile.copy(autoDnd = !profile.autoDnd)) }
    }

    fun saveGameProfile(updated: GameProfileEntity) {
        viewModelScope.launch {
            repository.updateProfile(updated)
            _editingGamePackage.value = null
            _snackbarEvents.emit("Saved ${updated.displayName} profile")
        }
    }

    fun moveGame(packageName: String, direction: Int) {
        viewModelScope.launch {
            val list = profiles.value.toMutableList()
            val index = list.indexOfFirst { it.packageName == packageName }
            if (index == -1) return@launch
            val targetIndex = index + direction
            if (targetIndex !in list.indices) return@launch
            if (list[index].isPinned != list[targetIndex].isPinned) return@launch
            val moved = list.removeAt(index)
            list.add(targetIndex, moved)
            repository.updateProfiles(list.mapIndexed { idx, entity -> entity.copy(sortOrder = idx) })
        }
    }

    fun triggerBoostNow() {
        if (_isBoosting.value) return
        viewModelScope.launch {
            _isBoosting.value = true
            try {
                val activeGamePkgs = profiles.value.map { it.packageName }.toSet()
                val candidates = _installedApps.value.map { it.packageName }.filter { it !in activeGamePkgs }
                val result = repository.runBoost(candidates)
                _lastBoostResult.value = result
                _telemetry.value = repository.sampleTelemetry(getApplication())
                val msg = if (result.freedMb > 0) {
                    "Boost complete • Reclaimed ${result.freedMb} MB RAM"
                } else {
                    "Memory tuned • ${result.processesSignaled} background apps signaled"
                }
                _snackbarEvents.emit(msg)
            } finally {
                _isBoosting.value = false
            }
        }
    }

    fun toggleDndNow() {
        val current = _telemetry.value
        if (!dndController.isAccessGranted()) {
            dndController.openDndAccessSettings()
            emitToast("Enable Do Not Disturb access for Goat Game Space")
            return
        }
        val target = !current.dndActive
        val ok = repository.toggleDnd(target, settings.value.dndMode)
        refreshQuickSystemStatus()
        emitToast(
            if (ok) {
                if (target) "Do Not Disturb ON (${settings.value.dndMode.shortLabel})" else "Do Not Disturb OFF"
            } else {
                "Unable to change Do Not Disturb state"
            }
        )
    }

    fun setDndMode(mode: DndMode) {
        updateSettings { it.copy(dndMode = mode) }
        if (_telemetry.value.dndActive && dndController.isAccessGranted()) {
            repository.toggleDnd(true, mode)
            refreshQuickSystemStatus()
        }
    }

    fun openDndAccessSettings() = dndController.openDndAccessSettings()

    fun openUsageAccessSettings() = appScanner.openUsageAccessSettings()

    fun openWriteSettings() = com.example.system.GameShortcutActions.openWriteSettings(getApplication())

    fun refreshPermissionsStatus() {
        refreshQuickSystemStatus()
        val app = getApplication<Application>()
        if (settings.value.overlayEnabled && com.example.system.FloatingHudService.canDrawOverlays(app)) {
            if (!com.example.system.FloatingHudService.isRunning.value) {
                com.example.system.FloatingHudService.start(app)
            }
        }
    }

    fun openPermissionSetupSheet() {
        _showPermissionSheet.value = true
    }

    fun completePermissionOnboarding() {
        _showPermissionSheet.value = false
        updateSettings { it.copy(hasCompletedPermissionOnboarding = true) }
        val app = getApplication<Application>()
        if (settings.value.overlayEnabled && com.example.system.FloatingHudService.canDrawOverlays(app)) {
            if (!com.example.system.FloatingHudService.isRunning.value) {
                com.example.system.FloatingHudService.start(app)
            }
        }
    }

    fun clearSessionHistory() {
        viewModelScope.launch {
            repository.clearSessions()
            _snackbarEvents.emit("Cleared session history")
        }
    }

    fun applyTouchPreset(name: String, sensitivity: Float, swipe: Float, edgeGuard: Int, accel: Float, deadzone: Float) {
        updateSettings {
            it.copy(
                touchSensitivity = sensitivity,
                swipeResponsiveness = swipe,
                edgeGuardDp = edgeGuard,
                pointerAcceleration = accel,
                aimDeadzone = deadzone
            )
        }
        emitToast("Applied $name touch preset")
    }

    fun launchGame(profile: GameProfileEntity) {
        viewModelScope.launch {
            val shouldBoost = profile.boostProfile == BoostProfile.TURBO.name || settings.value.aiPreLaunchEnabled
            if (shouldBoost) {
                val otherPkgs = _installedApps.value.map { it.packageName }.filter { it != profile.packageName }
                runCatching { repository.runBoost(otherPkgs) }
            }
            if ((profile.autoDnd || settings.value.popUpBlockEnabled || settings.value.blockCallsEnabled) &&
                dndController.isAccessGranted()
            ) {
                val mode = if (settings.value.blockCallsEnabled) DndMode.ALARMS else settings.value.dndMode
                repository.toggleDnd(true, mode)
            }
            val app = getApplication<Application>()
            if (settings.value.overlayEnabled) {
                if (com.example.system.FloatingHudService.canDrawOverlays(app)) {
                    com.example.system.FloatingHudService.start(app, launchedGamePkg = profile.packageName)
                } else {
                    _snackbarEvents.emit("Grant Display Over Apps permission to see sidebar in game")
                }
            }

            val launched = repository.launchApp(profile.packageName)
            if (launched) {
                val nowWall = System.currentTimeMillis()
                activeLaunchSession = ActiveLaunchSession(
                    packageName = profile.packageName,
                    displayName = profile.displayName,
                    startedAtWall = nowWall,
                    startedAtElapsed = SystemClock.elapsedRealtime(),
                    boostProfile = profile.boostProfile,
                    fpsSnapshot = _telemetry.value.fpsAvg.coerceAtLeast(profile.targetFps)
                )
                repository.updateProfile(
                    profile.copy(lastLaunchedAt = nowWall, launchCount = profile.launchCount + 1)
                )
            } else {
                _snackbarEvents.emit("Could not launch ${profile.displayName}. Is it still installed?")
            }
        }
    }

    private fun finalizeActiveLaunchSessionIfAny() {
        val active = activeLaunchSession ?: return
        activeLaunchSession = null
        val elapsed = (SystemClock.elapsedRealtime() - active.startedAtElapsed).coerceAtLeast(0L)
        if (elapsed < 1000L) return
        val endedAt = System.currentTimeMillis()
        viewModelScope.launch {
            repository.recordSession(
                GameSessionEntity(
                    packageName = active.packageName,
                    gameName = active.displayName,
                    startedAt = active.startedAtWall,
                    endedAt = endedAt,
                    durationMs = elapsed,
                    avgFpsSnapshot = active.fpsSnapshot,
                    boostProfile = active.boostProfile
                )
            )
            val existing = repository.getAllProfilesSnapshot().find { it.packageName == active.packageName }
            if (existing != null) {
                repository.updateProfile(existing.copy(trackedPlaytimeMs = existing.trackedPlaytimeMs + elapsed))
            }
            _snackbarEvents.emit("Session logged: ${active.displayName} (${formatPlaytime(elapsed)})")
        }
    }
}

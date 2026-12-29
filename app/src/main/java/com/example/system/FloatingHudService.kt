package com.example.system

import android.animation.ValueAnimator
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import com.example.MainActivity
import com.example.R
import com.example.data.ApexDatabase
import com.example.data.ApexPreferences
import com.example.data.ApexSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt

class FloatingHudService : Service() {

    companion object {
        const val ACTION_START = "com.example.action.START_FLOATING_HUD"
        const val ACTION_STOP = "com.example.action.STOP_FLOATING_HUD"
        const val ACTION_CLEAR_LAUNCHED = "com.example.action.CLEAR_LAUNCHED_GAME"
        const val EXTRA_LAUNCHED_GAME_PKG = "com.example.extra.LAUNCHED_GAME_PKG"
        private const val CHANNEL_ID = "apex_floating_hud_channel"
        private const val NOTIF_ID = 4401

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        fun canDrawOverlays(context: Context): Boolean = Settings.canDrawOverlays(context)

        fun openOverlayPermissionSettings(context: Context) {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:${context.packageName}")
            ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            val fallback = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(intent) }
                .onFailure { runCatching { context.startActivity(fallback) } }
        }

        fun start(context: Context, launchedGamePkg: String? = null): Boolean {
            if (!canDrawOverlays(context)) return false
            val intent = Intent(context, FloatingHudService::class.java).apply {
                action = ACTION_START
                if (!launchedGamePkg.isNullOrBlank()) {
                    putExtra(EXTRA_LAUNCHED_GAME_PKG, launchedGamePkg)
                }
            }
            return runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
                true
            }.getOrDefault(false)
        }

        fun clearLaunchedGame(context: Context) {
            if (!_isRunning.value) return
            val intent = Intent(context, FloatingHudService::class.java).apply {
                action = ACTION_CLEAR_LAUNCHED
            }
            runCatching { context.startService(intent) }
        }

        fun stop(context: Context) {
            val intent = Intent(context, FloatingHudService::class.java).apply { action = ACTION_STOP }
            runCatching { context.stopService(intent) }
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var telemetryJob: Job? = null
    private var foregroundWatchJob: Job? = null
    private var timerJob: Job? = null

    private lateinit var windowManager: WindowManager
    private lateinit var audioManager: AudioManager
    private lateinit var usageStatsManager: UsageStatsManager
    private lateinit var telemetryEngine: HardwareTelemetryEngine
    private lateinit var dndController: DndController
    private lateinit var preferences: ApexPreferences
    private lateinit var appScanner: InstalledAppScanner

    private var launcherPackages: Set<String> = emptySet()
    private var activeForegroundPkg: String? = null
    private var launchedGameFallbackPkg: String? = null
    private var shouldShowForCurrentApp: Boolean = false

    private var hudContainer: FrameLayout? = null
    private var hudParams: WindowManager.LayoutParams? = null
    private var crosshairView: CrosshairReticleView? = null
    private var scoutOverlayView: View? = null
    private var barrageContainer: FrameLayout? = null
    private var hangUpView: View? = null
    private var gameBlockView: View? = null
    private var edgeGuardLeftView: View? = null
    private var edgeGuardRightView: View? = null
    private var barrageLaneCounter = 0

    private var isExpanded = false
    private var activeTab: DrawerTab = DrawerTab.PLUGINS
    private var handleY = 0
    private var currentSettings = ApexSettings()
    private var latestTelemetry = SystemTelemetry()

    private var timerRunning = false
    private var timerSeconds = 0
    private var timerCountdownMode = false
    private var savedVolumeBeforeMute = -1

    // Left-edge swipe handle views
    private var edgeHandleLayout: LinearLayout? = null
    private var handleGlowBar: View? = null
    private var handleFpsMiniTv: TextView? = null

    // Slide-out RedMagic-style Game Space drawer views
    private var drawerLayout: LinearLayout? = null
    private var headerTitleTv: TextView? = null
    private val tierButtons = mutableMapOf<GameSpaceTier, Button>()
    private val tabButtons = mutableMapOf<DrawerTab, Button>()
    private var pluginsTabContainer: LinearLayout? = null
    private var appsTabContainer: LinearLayout? = null
    private var appsGridContainer: LinearLayout? = null
    private val popupSizeButtons = mutableMapOf<PopupWindowSize, Button>()
    private var popupModeBtn: Button? = null
    private var quickAppsCacheKey: String = ""
    private var tuningTabContainer: LinearLayout? = null
    private var systemTabContainer: LinearLayout? = null

    private var expFpsTv: TextView? = null
    private var expMetaTv: TextView? = null
    private var expRamTv: TextView? = null
    private var expCpuTv: TextView? = null
    private var expTempTv: TextView? = null
    private var expPingTv: TextView? = null
    private var expBattTv: TextView? = null
    private var expSparkline: SparklineCanvasView? = null

    private var expBoostBtn: Button? = null
    private var expDndBtn: Button? = null
    private var expCrosshairBtn: Button? = null
    private var expScoutBtn: Button? = null
    private var expMuteBtn: Button? = null
    private var expTimerBtn: Button? = null
    private var expBarrageBtn: Button? = null
    private var expHangUpBtn: Button? = null
    private var expGameBlockBtn: Button? = null
    private var expQuitGameBtn: Button? = null
    private var quitArmedUntilMs: Long = 0L
    private var quitDisarmJob: Job? = null
    private var expKeepOnBtn: Button? = null
    private var expPopupBlkBtn: Button? = null
    private var expCallBlkBtn: Button? = null
    private var expNoGestBtn: Button? = null
    private var expAiPreBtn: Button? = null
    private var expQuickGestBtn: Button? = null
    private var expEdgeVisBtn: Button? = null
    private var expRotateBtn: Button? = null
    private var expAimStyleTv: TextView? = null
    private var expVoiceStripTv: TextView? = null
    private val barrageSpeedBtns = mutableMapOf<BarrageSpeed, Button>()
    private val barrageLineBtns = mutableMapOf<Int, Button>()

    // Tuning sliders
    private var volumeValTv: TextView? = null
    private var volumeSeek: SeekBar? = null
    private var brightnessValTv: TextView? = null
    private var brightnessSeek: SeekBar? = null
    private var brightnessGrantBtn: Button? = null
    private var crosshairSizeValTv: TextView? = null
    private var crosshairSizeSeek: SeekBar? = null
    private var sensValTv: TextView? = null
    private var swipeValTv: TextView? = null
    private var accelValTv: TextView? = null
    private var deadzoneValTv: TextView? = null
    private var edgeValTv: TextView? = null
    private var opacityValTv: TextView? = null
    private var barrageOpValTv: TextView? = null
    private var sensSeek: SeekBar? = null
    private var swipeSeek: SeekBar? = null
    private var accelSeek: SeekBar? = null
    private var deadzoneSeek: SeekBar? = null
    private var edgeSeek: SeekBar? = null
    private var opacitySeek: SeekBar? = null
    private var barrageOpSeek: SeekBar? = null
    private var dndModeBtn: Button? = null

    // System tab views
    private var sysPropsTv: TextView? = null
    private var metricFpsBtn: Button? = null
    private var metricRamBtn: Button? = null
    private var metricCpuBtn: Button? = null
    private var metricTempBtn: Button? = null
    private var metricBattBtn: Button? = null
    private var metricPingBtn: Button? = null

    private var slideAnimator: ValueAnimator? = null

    private val lime = Color.parseColor("#35F59A")
    private val cyan = Color.parseColor("#32D2FF")
    private val amber = Color.parseColor("#FFB830")
    private val crimson = Color.parseColor("#FF4D6A")
    private val inkPrimary = Color.parseColor("#F6FAFF")
    private val inkSecondary = Color.parseColor("#C2D0E3")

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        usageStatsManager = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        telemetryEngine = HardwareTelemetryEngine(this)
        dndController = DndController(this)
        preferences = ApexPreferences(this)
        appScanner = InstalledAppScanner(this)

        handleY = (resources.displayMetrics.heightPixels * 0.24f).roundToInt()

        createNotificationChannel()
        startForegroundSafely()

        if (!canDrawOverlays(this)) {
            stopSelf()
            return
        }

        _isRunning.value = true
        buildAndAttachOverlay()
        updateOverlayVisibility()

        // Keep live list of packages added to the Game Launcher
        scope.launch {
            ApexDatabase.getInstance(this@FloatingHudService)
                .gameDao()
                .observeAllProfiles()
                .collect { profiles ->
                    launcherPackages = profiles.map { it.packageName }.toSet()
                    updateOverlayVisibility()
                }
        }

        scope.launch {
            preferences.settingsFlow.collect { s ->
                currentSettings = s
                applyGlassAppearance()
                updateOverlayVisibility()
                syncSlidersFromSettings()
            }
        }

        scope.launch {
            BarrageNotificationBus.messages.collect { msg ->
                if (shouldShowForCurrentApp && currentSettings.barrageEnabled) {
                    showSystemBarrageMessage(msg)
                }
            }
        }

        // Poll foreground app via UsageStatsManager so sidebar shows ONLY inside Game Launcher apps
        foregroundWatchJob = scope.launch {
            while (isActive) {
                if (appScanner.isUsageAccessGranted()) {
                    val detected = readLatestForegroundPackage()
                    if (detected != null) {
                        activeForegroundPkg = detected
                    }
                    updateOverlayVisibility()
                } else {
                    updateOverlayVisibility()
                }
                delay(750L)
            }
        }

        telemetryJob = scope.launch {
            while (isActive) {
                if (shouldShowForCurrentApp) {
                    val sample = telemetryEngine.sample(
                        dndGranted = dndController.isAccessGranted(),
                        dndActive = dndController.isDndActive(),
                        usageAccessGranted = appScanner.isUsageAccessGranted(),
                        overlayPermissionGranted = canDrawOverlays(this@FloatingHudService),
                        overlayServiceRunning = true,
                        barragePermissionGranted = BarrageNotificationBus.isListenerEnabled(this@FloatingHudService)
                    )
                    latestTelemetry = sample
                    bindTelemetry(sample)
                }
                delay(1000L)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_CLEAR_LAUNCHED -> {
                launchedGameFallbackPkg = null
                updateOverlayVisibility()
                return START_STICKY
            }
            else -> {
                val pkg = intent?.getStringExtra(EXTRA_LAUNCHED_GAME_PKG)
                if (!pkg.isNullOrBlank()) {
                    launchedGameFallbackPkg = pkg
                    activeForegroundPkg = pkg
                    updateOverlayVisibility()
                }
            }
        }
        startForegroundSafely()
        return START_STICKY
    }

    override fun onDestroy() {
        _isRunning.value = false
        slideAnimator?.cancel()
        telemetryJob?.cancel()
        foregroundWatchJob?.cancel()
        timerJob?.cancel()
        telemetryEngine.stopFrameMonitoring()
        removeViewsSafely()
        scope.cancel()
        super.onDestroy()
    }

    private fun readLatestForegroundPackage(): String? {
        return runCatching {
            val end = System.currentTimeMillis()
            val start = end - 12_000L
            val events = usageStatsManager.queryEvents(start, end)
            val event = UsageEvents.Event()
            var latestPkg: String? = null
            var latestTs = 0L
            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                val isForeground = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    event.eventType == UsageEvents.Event.ACTIVITY_RESUMED
                } else {
                    @Suppress("DEPRECATION")
                    event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND
                }
                if (isForeground && event.timeStamp >= latestTs && !event.packageName.isNullOrBlank()) {
                    latestTs = event.timeStamp
                    latestPkg = event.packageName
                }
            }
            latestPkg
        }.getOrNull()
    }

    private fun updateOverlayVisibility() {
        val currentPkg = if (appScanner.isUsageAccessGranted()) {
            activeForegroundPkg ?: launchedGameFallbackPkg
        } else {
            launchedGameFallbackPkg
        }
        val show = currentSettings.overlayEnabled &&
            !currentPkg.isNullOrBlank() &&
            currentPkg in launcherPackages &&
            currentPkg != packageName

        val changed = show != shouldShowForCurrentApp
        shouldShowForCurrentApp = show

        if (show) {
            hudContainer?.visibility = View.VISIBLE
            if (changed) {
                telemetryEngine.startFrameMonitoring()
            }
            applyWindowProtectionFlags(show = true)
            syncCrosshairWindow()
            syncScoutOverlayWindow()
            syncBarrageWindow()
            syncHangUpWindow()
            syncGameBlockWindow()
            syncEdgeGuardWindows()
        } else {
            if (isExpanded) {
                isExpanded = false
                drawerLayout?.visibility = View.GONE
                edgeHandleLayout?.visibility = View.VISIBLE
            }
            applyWindowProtectionFlags(show = false)
            hudContainer?.visibility = View.GONE
            if (changed) {
                telemetryEngine.stopFrameMonitoring()
            }
            removeSecondaryOverlaysOnly()
        }
    }

    private fun applyWindowProtectionFlags(show: Boolean) {
        val params = hudParams ?: return
        val root = hudContainer ?: return
        val wantKeepOn = show && currentSettings.keepScreenOn
        val newFlags = if (wantKeepOn) {
            params.flags or WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        } else {
            params.flags and WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON.inv()
        }
        if (newFlags != params.flags) {
            params.flags = newFlags
            runCatching { windowManager.updateViewLayout(root, params) }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val handle = edgeHandleLayout
            if (handle != null && handle.isAttachedToWindow) {
                if (show && currentSettings.disableGesturesEnabled) {
                    val h = handle.height.coerceAtLeast(dp(74))
                    val w = handle.width.coerceAtLeast(dp(24))
                    handle.systemGestureExclusionRects = listOf(Rect(0, 0, w, h))
                } else {
                    handle.systemGestureExclusionRects = emptyList()
                }
            }
        }
    }

    private fun removeSecondaryOverlaysOnly() {
        crosshairView?.let { runCatching { windowManager.removeView(it) } }
        crosshairView = null
        scoutOverlayView?.let { runCatching { windowManager.removeView(it) } }
        scoutOverlayView = null
        barrageContainer?.let { runCatching { windowManager.removeView(it) } }
        barrageContainer = null
        hangUpView?.let { runCatching { windowManager.removeView(it) } }
        hangUpView = null
        gameBlockView?.let { runCatching { windowManager.removeView(it) } }
        gameBlockView = null
        edgeGuardLeftView?.let { runCatching { windowManager.removeView(it) } }
        edgeGuardLeftView = null
        edgeGuardRightView?.let { runCatching { windowManager.removeView(it) } }
        edgeGuardRightView = null
    }

    private fun startForegroundSafely() {
        val notif = buildNotification()
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            } else {
                startForeground(NOTIF_ID, notif)
            }
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                CHANNEL_ID,
                "GG Space Sidebar",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Swipe from left edge handle over any game to open Game Space."
                setShowBadge(false)
            }
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, FloatingHudService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
        return builder
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("GG Space Ready")
            .setContentText("Swipe from left edge over any game to open")
            .setContentIntent(openIntent)
            .addAction(Notification.Action.Builder(null, "Stop", stopIntent).build())
            .setOngoing(true)
            .build()
    }

    private fun overlayWindowType(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

    private fun tierAccentColor(tier: GameSpaceTier): Int = when (tier) {
        GameSpaceTier.ECO -> cyan
        GameSpaceTier.BALANCE -> lime
        GameSpaceTier.RISE -> amber
        GameSpaceTier.DIABLO -> crimson
    }

    private fun buildAndAttachOverlay() {
        val root = FrameLayout(this)
        val edgeHandle = buildLeftEdgeHandle()
        val drawer = buildSlideOutDrawer().apply { visibility = View.GONE }

        root.addView(edgeHandle)
        root.addView(drawer)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 0
            y = handleY
        }

        hudContainer = root
        hudParams = params
        edgeHandleLayout = edgeHandle
        drawerLayout = drawer

        attachEdgeSwipeToOpen(edgeHandle)
        applyGlassAppearance()

        runCatching { windowManager.addView(root, params) }
            .onFailure {
                Toast.makeText(this, "Allow Display Over Apps to use left-edge Game Space", Toast.LENGTH_SHORT).show()
                stopSelf()
            }
    }

    private fun buildLeftEdgeHandle(): LinearLayout {
        // Normal, slim, understated translucent side handle
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), dp(10), dp(6), dp(10))
            handleGlowBar = View(context).apply {
                layoutParams = LinearLayout.LayoutParams(dp(4), dp(54))
                background = GradientDrawable().apply {
                    cornerRadius = dp(99).toFloat()
                    setColor(Color.argb(200, 235, 242, 250))
                }
            }
            addView(handleGlowBar)

            handleFpsMiniTv = TextView(context).apply {
                visibility = View.GONE
            }
            addView(handleFpsMiniTv)
        }
    }

    private fun buildSlideOutDrawer(): LinearLayout {
        val drawerWidth = dp(306).coerceAtMost((resources.displayMetrics.widthPixels * 0.88f).roundToInt())
        val outer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(drawerWidth, FrameLayout.LayoutParams.WRAP_CONTENT)
            setPadding(dp(12), dp(10), dp(12), dp(12))
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            headerTitleTv = TextView(context).apply {
                text = "‹  GG SPACE"
                setTextColor(tierAccentColor(currentSettings.gameSpaceTier))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                typeface = Typeface.DEFAULT_BOLD
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            addView(headerTitleTv)

            addView(TextView(context).apply {
                text = "HOME"
                setTextColor(cyan)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                typeface = Typeface.DEFAULT_BOLD
                setPadding(dp(8), dp(8), dp(8), dp(8))
                setOnClickListener {
                    runCatching {
                        startActivity(Intent(this@FloatingHudService, MainActivity::class.java).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
                        })
                    }
                    animateDrawer(open = false)
                }
            })

            addView(TextView(context).apply {
                text = "‹ Hide"
                setTextColor(inkPrimary)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                setPadding(dp(8), dp(8), dp(8), dp(8))
                setOnClickListener { animateDrawer(open = false) }
            })

            addView(TextView(context).apply {
                text = "✕"
                setTextColor(inkSecondary)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                setPadding(dp(8), dp(8), dp(4), dp(8))
                setOnClickListener {
                    scope.launch { preferences.update { it.copy(overlayEnabled = false) } }
                    stopSelf()
                }
            })
        }
        attachSwipeLeftToClose(header)
        outer.addView(header)

        // RedMagic-style 4-tier Performance Mode Switcher
        val tierRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(2); bottomMargin = dp(8) }
        }
        GameSpaceTier.entries.forEachIndexed { idx, tier ->
            val btn = Button(this).apply {
                text = tier.shortLabel
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
                typeface = Typeface.DEFAULT_BOLD
                setPadding(0, 0, 0, 0)
                layoutParams = LinearLayout.LayoutParams(0, dp(34), 1f).apply {
                    if (idx < GameSpaceTier.entries.lastIndex) marginEnd = dp(4)
                }
                setOnClickListener {
                    scope.launch { preferences.update { it.copy(gameSpaceTier = tier) } }
                    Toast.makeText(this@FloatingHudService, "${tier.label} Mode active", Toast.LENGTH_SHORT).show()
                }
            }
            tierButtons[tier] = btn
            tierRow.addView(btn)
        }
        outer.addView(tierRow)

        val maxScrollH = (resources.displayMetrics.heightPixels * 0.56f).roundToInt().coerceAtLeast(dp(220))

        // Live Telemetry Crystal Well (always visible above tabs)
        val well = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), dp(7), dp(10), dp(7))
            background = glassDrawable(alpha = 52, radiusDp = 14f, strokeColor = Color.argb(115, 53, 245, 154), allCorners = true)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(7)
            }
            val fpsRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.BOTTOM
                expFpsTv = TextView(context).apply {
                    text = "-- FPS"
                    setTextColor(lime)
                    typeface = Typeface.MONOSPACE
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 19f)
                    setTypeface(typeface, Typeface.BOLD)
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                }
                addView(expFpsTv)
                expMetaTv = TextView(context).apply {
                    text = "AVG -- • 1% --"
                    setTextColor(cyan)
                    typeface = Typeface.MONOSPACE
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f)
                }
                addView(expMetaTv)
            }
            addView(fpsRow)
            expSparkline = SparklineCanvasView(context).apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(30)).apply {
                    topMargin = dp(3); bottomMargin = dp(5)
                }
            }
            addView(expSparkline)
            val statsRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                expRamTv = miniStatTv("RAM --%", cyan)
                expCpuTv = miniStatTv("CPU --%", lime)
                expTempTv = miniStatTv("TMP --", inkPrimary)
                expPingTv = miniStatTv("PNG --", cyan)
                expBattTv = miniStatTv("BAT --", amber)
                addView(expRamTv); addView(expCpuTv); addView(expTempTv); addView(expPingTv); addView(expBattTv)
            }
            addView(statsRow)
        }
        outer.addView(well)

        // 3-Tab Switcher: PLUGINS | TUNING | SYSTEM
        val tabRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(7) }
        }
        DrawerTab.entries.forEachIndexed { idx, tab ->
            val btn = FloatingDrawerEnhancements.smallChip(
                context = this,
                label = tab.label,
                heightPx = dp(30),
                marginEndPx = if (idx < DrawerTab.entries.lastIndex) dp(4) else 0
            ) {
                activeTab = tab
                syncTabVisibility()
            }
            tabButtons[tab] = btn
            tabRow.addView(btn)
        }
        outer.addView(tabRow)

        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, maxScrollH)
            isVerticalScrollBarEnabled = false
        }
        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 0, 0, dp(4))
        }

        // ==================== TAB 1: PLUGINS ====================
        val pluginsTab = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        pluginsTabContainer = pluginsTab

        // Row 0: GAME BLOCK (double-tap to unlock) | 2x QUIT (double-tap to exit game)
        pluginsTab.addView(tileRow(bottomMarginDp = 6) {
            expGameBlockBtn = pluginTileButton("GAME BLOCK") {
                val next = !currentSettings.gameBlockEnabled
                scope.launch { preferences.update { it.copy(gameBlockEnabled = next) } }
                if (next) {
                    FloatingDrawerEnhancements.vibratePulse(this@FloatingHudService, 45L)
                    animateDrawer(open = false)
                    Toast.makeText(this@FloatingHudService, "Game blocked • Double-tap to unlock", Toast.LENGTH_SHORT).show()
                }
            }.apply {
                layoutParams = LinearLayout.LayoutParams(0, dp(38), 1f).apply { marginEnd = dp(4) }
            }
            expQuitGameBtn = pluginTileButton("2x QUIT") {
                handleDoubleTapQuit()
            }.apply {
                layoutParams = LinearLayout.LayoutParams(0, dp(38), 1f)
            }
            addView(expGameBlockBtn); addView(expQuitGameBtn)
        })

        // Row 1: BOOST | DND | AIM
        pluginsTab.addView(tileRow {
            expBoostBtn = pluginTileButton("BOOST") { runBoostFromOverlay() }.apply {
                layoutParams = LinearLayout.LayoutParams(0, dp(38), 1f).apply { marginEnd = dp(4) }
            }
            expDndBtn = pluginTileButton("DND") { toggleDndFromOverlay() }.apply {
                layoutParams = LinearLayout.LayoutParams(0, dp(38), 1f).apply { marginEnd = dp(4) }
            }
            expCrosshairBtn = pluginTileButton("AIM") {
                scope.launch { preferences.update { it.copy(crosshairEnabled = !it.crosshairEnabled) } }
            }.apply { layoutParams = LinearLayout.LayoutParams(0, dp(38), 1f) }
            addView(expBoostBtn); addView(expDndBtn); addView(expCrosshairBtn)
        })

        // Row 2: SCOUT | AUDIO | TIMER
        pluginsTab.addView(tileRow {
            expScoutBtn = pluginTileButton("SCOUT") { cycleScoutFilter() }.apply {
                layoutParams = LinearLayout.LayoutParams(0, dp(38), 1f).apply { marginEnd = dp(4) }
            }
            expMuteBtn = pluginTileButton("AUDIO") { toggleMediaMute() }.apply {
                layoutParams = LinearLayout.LayoutParams(0, dp(38), 1f).apply { marginEnd = dp(4) }
            }
            expTimerBtn = pluginTileButton("00:00") { toggleTimer() }.apply {
                layoutParams = LinearLayout.LayoutParams(0, dp(38), 1f)
                setOnLongClickListener { resetTimer(); true }
            }
            addView(expScoutBtn); addView(expMuteBtn); addView(expTimerBtn)
        })

        // Row 3: BARRAGE | AFK DIM | KEEP ON
        pluginsTab.addView(tileRow {
            expBarrageBtn = pluginTileButton("BARRAGE") {
                val next = !currentSettings.barrageEnabled
                scope.launch { preferences.update { it.copy(barrageEnabled = next) } }
                if (next) BarrageNotificationBus.emit("Apex", "Barrage notifications active!")
                Toast.makeText(this@FloatingHudService, if (next) "Barrage ON" else "Barrage OFF", Toast.LENGTH_SHORT).show()
            }.apply { layoutParams = LinearLayout.LayoutParams(0, dp(38), 1f).apply { marginEnd = dp(4) } }
            expHangUpBtn = pluginTileButton("AFK DIM") {
                val next = !currentSettings.hangUpDimEnabled
                scope.launch { preferences.update { it.copy(hangUpDimEnabled = next) } }
                animateDrawer(open = false)
            }.apply { layoutParams = LinearLayout.LayoutParams(0, dp(38), 1f).apply { marginEnd = dp(4) } }
            expKeepOnBtn = pluginTileButton("KEEP ON") {
                val next = !currentSettings.keepScreenOn
                scope.launch { preferences.update { it.copy(keepScreenOn = next) } }
                Toast.makeText(this@FloatingHudService, if (next) "Keep Screen On" else "Normal screen timeout", Toast.LENGTH_SHORT).show()
            }.apply { layoutParams = LinearLayout.LayoutParams(0, dp(38), 1f) }
            addView(expBarrageBtn); addView(expHangUpBtn); addView(expKeepOnBtn)
        })

        // Row 4: POP-BLK | NO-CALL | NO-GEST
        pluginsTab.addView(tileRow {
            expPopupBlkBtn = pluginTileButton("POP-BLK") {
                val next = !currentSettings.popUpBlockEnabled
                scope.launch { preferences.update { it.copy(popUpBlockEnabled = next) } }
                Toast.makeText(this@FloatingHudService, if (next) "Pop-up block ON" else "Pop-up block OFF", Toast.LENGTH_SHORT).show()
            }.apply { layoutParams = LinearLayout.LayoutParams(0, dp(38), 1f).apply { marginEnd = dp(4) } }
            expCallBlkBtn = pluginTileButton("NO-CALL") {
                val next = !currentSettings.blockCallsEnabled
                scope.launch { preferences.update { it.copy(blockCallsEnabled = next) } }
                Toast.makeText(this@FloatingHudService, if (next) "Call block reminder ON" else "Call block OFF", Toast.LENGTH_SHORT).show()
            }.apply { layoutParams = LinearLayout.LayoutParams(0, dp(38), 1f).apply { marginEnd = dp(4) } }
            expNoGestBtn = pluginTileButton("NO-GEST") {
                val next = !currentSettings.disableGesturesEnabled
                scope.launch { preferences.update { it.copy(disableGesturesEnabled = next) } }
                Toast.makeText(this@FloatingHudService, if (next) "Edge gestures blocked" else "Gestures normal", Toast.LENGTH_SHORT).show()
            }.apply { layoutParams = LinearLayout.LayoutParams(0, dp(38), 1f) }
            addView(expPopupBlkBtn); addView(expCallBlkBtn); addView(expNoGestBtn)
        })

        // Row 5: AI PRE | Q-GEST | EDGE VIS
        pluginsTab.addView(tileRow {
            expAiPreBtn = pluginTileButton("AI PRE") {
                val next = !currentSettings.aiPreLaunchEnabled
                scope.launch { preferences.update { it.copy(aiPreLaunchEnabled = next) } }
            }.apply { layoutParams = LinearLayout.LayoutParams(0, dp(38), 1f).apply { marginEnd = dp(4) } }
            expQuickGestBtn = pluginTileButton("Q-GEST") {
                val next = !currentSettings.blockQuickGesturesEnabled
                scope.launch { preferences.update { it.copy(blockQuickGesturesEnabled = next) } }
            }.apply { layoutParams = LinearLayout.LayoutParams(0, dp(38), 1f).apply { marginEnd = dp(4) } }
            expEdgeVisBtn = pluginTileButton("EDGE VIS") {
                val next = !currentSettings.edgeGuardVisual
                scope.launch { preferences.update { it.copy(edgeGuardVisual = next) } }
            }.apply { layoutParams = LinearLayout.LayoutParams(0, dp(38), 1f) }
            addView(expAiPreBtn); addView(expQuickGestBtn); addView(expEdgeVisBtn)
        })

        // Row 6: ROTATE | WLAN | SOUND
        pluginsTab.addView(tileRow {
            expRotateBtn = pluginTileButton("ROTATE") { toggleAutoRotate() }.apply {
                layoutParams = LinearLayout.LayoutParams(0, dp(38), 1f).apply { marginEnd = dp(4) }
            }
            val wlanBtn = pluginTileButton("WLAN") {
                GameShortcutActions.openWifiPanel(this@FloatingHudService)
                animateDrawer(open = false)
            }.apply { layoutParams = LinearLayout.LayoutParams(0, dp(38), 1f).apply { marginEnd = dp(4) } }
            val soundBtn = pluginTileButton("SOUND") {
                GameShortcutActions.openSoundPanel(this@FloatingHudService)
                animateDrawer(open = false)
            }.apply { layoutParams = LinearLayout.LayoutParams(0, dp(38), 1f) }
            addView(expRotateBtn); addView(wlanBtn); addView(soundBtn)
        })

        // Row 7: B-TOOTH | DISPLAY | BATTERY
        pluginsTab.addView(tileRow(bottomMarginDp = 7) {
            val btBtn = pluginTileButton("B-TOOTH") {
                GameShortcutActions.openBluetoothSettings(this@FloatingHudService)
                animateDrawer(open = false)
            }.apply { layoutParams = LinearLayout.LayoutParams(0, dp(38), 1f).apply { marginEnd = dp(4) } }
            val dispBtn = pluginTileButton("DISPLAY") {
                GameShortcutActions.openDisplaySettings(this@FloatingHudService)
                animateDrawer(open = false)
            }.apply { layoutParams = LinearLayout.LayoutParams(0, dp(38), 1f).apply { marginEnd = dp(4) } }
            val battBtn = pluginTileButton("BATTERY") {
                GameShortcutActions.openBatterySettings(this@FloatingHudService)
                animateDrawer(open = false)
            }.apply { layoutParams = LinearLayout.LayoutParams(0, dp(38), 1f) }
            addView(btBtn); addView(dispBtn); addView(battBtn)
        })

        // Crosshair quick cycler
        expAimStyleTv = TextView(this).apply {
            text = "Reticle: Apex • Tap to cycle style & color"
            setTextColor(inkSecondary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(6), dp(8), dp(6))
            background = glassDrawable(alpha = 40, radiusDp = 10f, strokeColor = Color.argb(90, 255, 255, 255), allCorners = true)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(6) }
            setOnClickListener {
                val styles = CrosshairStyle.entries
                val nextStyle = styles[(styles.indexOf(currentSettings.crosshairStyle) + 1) % styles.size]
                val nextColor = (currentSettings.crosshairColorIndex + 1) % 5
                scope.launch { preferences.update { it.copy(crosshairEnabled = true, crosshairStyle = nextStyle, crosshairColorIndex = nextColor) } }
            }
        }
        pluginsTab.addView(expAimStyleTv)

        // Quick Voice Changer preset cycler (synced with Voice Studio in Apex Mode)
        expVoiceStripTv = TextView(this).apply {
            text = "Voice FX: Natural • Tap to cycle preset"
            setTextColor(inkPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(6), dp(8), dp(6))
            background = glassDrawable(alpha = 44, radiusDp = 10f, strokeColor = Color.argb(110, 50, 210, 255), allCorners = true)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(6) }
            setOnClickListener {
                val all = VoicePreset.entries
                val next = all[(all.indexOf(currentSettings.voicePreset) + 1) % all.size]
                scope.launch {
                    preferences.update {
                        it.copy(
                            voicePreset = next,
                            voicePitchSt = next.defaultPitchSt,
                            voiceWarmth = next.defaultWarmth,
                            voiceFxMix = next.defaultFxMix,
                            voiceReverb = next.defaultReverb
                        )
                    }
                }
                Toast.makeText(this@FloatingHudService, "Voice: ${next.label}", Toast.LENGTH_SHORT).show()
            }
            setOnLongClickListener {
                runCatching { startActivity(Intent(this@FloatingHudService, MainActivity::class.java).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }) }
                animateDrawer(open = false)
                true
            }
        }
        pluginsTab.addView(expVoiceStripTv)

        // Inline Barrage Controls
        pluginsTab.addView(FloatingDrawerEnhancements.sectionLabel(this, "BARRAGE SPEED & LINES", cyan, dp(2), dp(4)))
        pluginsTab.addView(tileRow(bottomMarginDp = 4) {
            BarrageSpeed.entries.forEachIndexed { idx, speed ->
                val lbl = when (speed) {
                    BarrageSpeed.SLOW -> "SLOW"
                    BarrageSpeed.NORMAL -> "NORM"
                    BarrageSpeed.FAST -> "FAST"
                    BarrageSpeed.FASTER -> "MAX"
                }
                val btn = FloatingDrawerEnhancements.smallChip(
                    context = this@FloatingHudService,
                    label = lbl,
                    heightPx = dp(28),
                    marginEndPx = if (idx < BarrageSpeed.entries.lastIndex) dp(3) else 0
                ) {
                    scope.launch { preferences.update { it.copy(barrageSpeed = speed) } }
                }
                barrageSpeedBtns[speed] = btn
                addView(btn)
            }
        })
        pluginsTab.addView(tileRow(bottomMarginDp = 6) {
            listOf(1, 2, 3).forEach { lines ->
                val btn = FloatingDrawerEnhancements.smallChip(
                    context = this@FloatingHudService,
                    label = "${lines}L",
                    heightPx = dp(28),
                    marginEndPx = dp(3)
                ) {
                    scope.launch { preferences.update { it.copy(barrageLines = lines) } }
                }
                barrageLineBtns[lines] = btn
                addView(btn)
            }
            addView(FloatingDrawerEnhancements.smallChip(this@FloatingHudService, "TEST", dp(28)) {
                scope.launch { if (!currentSettings.barrageEnabled) preferences.update { it.copy(barrageEnabled = true) } }
                BarrageNotificationBus.emit("Apex", "Barrage speed: ${currentSettings.barrageSpeed.label} (${currentSettings.barrageLines}L)")
            }.also {
                FloatingDrawerEnhancements.stylePillButton(it, true, cyan, inkPrimary, dp(8).toFloat(), dp(1))
            })
        })

        // Match Countdown Presets
        pluginsTab.addView(FloatingDrawerEnhancements.sectionLabel(this, "MATCH TIMER PRESETS (HOLD TIMER TO RESET)", amber, dp(2), dp(4)))
        pluginsTab.addView(tileRow(bottomMarginDp = 2) {
            listOf(5, 15, 30).forEachIndexed { idx, mins ->
                val btn = FloatingDrawerEnhancements.smallChip(
                    context = this@FloatingHudService,
                    label = "${mins}M",
                    heightPx = dp(28),
                    marginEndPx = if (idx < 2) dp(4) else 0
                ) { startCountdown(mins * 60) }
                FloatingDrawerEnhancements.stylePillButton(btn, false, amber, inkPrimary, dp(8).toFloat(), dp(1))
                addView(btn)
            }
        })

        body.addView(pluginsTab)

        // ==================== TAB 2: QUICK APPS (SMALL WINDOW) ====================
        val appsTab = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
        }
        appsTabContainer = appsTab

        appsTab.addView(FloatingDrawerEnhancements.sectionLabel(this, "OPEN IN SMALL WINDOW OVER GAME", cyan, dp(0), dp(4)))
        appsTab.addView(tileRow(bottomMarginDp = 6) {
            PopupWindowSize.entries.forEach { size ->
                val btn = FloatingDrawerEnhancements.smallChip(
                    context = this@FloatingHudService,
                    label = size.label,
                    heightPx = dp(28),
                    marginEndPx = dp(3)
                ) {
                    scope.launch { preferences.update { it.copy(popupWindowSize = size.code) } }
                }
                popupSizeButtons[size] = btn
                addView(btn)
            }
            popupModeBtn = FloatingDrawerEnhancements.smallChip(
                context = this@FloatingHudService,
                label = "POP-UP",
                heightPx = dp(28)
            ) {
                scope.launch { preferences.update { it.copy(popupLaunchAdjacent = !it.popupLaunchAdjacent) } }
            }.also { addView(it) }
        })

        val gridHost = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        appsGridContainer = gridHost
        appsTab.addView(gridHost)

        appsTab.addView(pluginTileButton("TIP: ENABLE 'FREEFORM WINDOWS' IN DEV OPTS") {
            GameShortcutActions.openDeveloperSettings(this@FloatingHudService)
            animateDrawer(open = false)
        }.apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 9f)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(32)
            ).apply { topMargin = dp(4) }
        })

        body.addView(appsTab)

        // ==================== TAB 3: TUNING ====================
        val tuningTab = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
        }
        tuningTabContainer = tuningTab

        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        val (vRow, vVal, vBar) = buildSliderRow("Media Volume", maxVol, cyan) { progress ->
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, progress, 0)
            volumeValTv?.text = "${(progress * 100f / maxVol).roundToInt()}%"
            updateMuteButtonLabel()
        }
        vBar.progress = curVol
        vVal.text = "${(curVol * 100f / maxVol).roundToInt()}%"
        volumeValTv = vVal; volumeSeek = vBar
        tuningTab.addView(vRow)

        val (bRow, bVal, bBar) = buildSliderRow("Screen Brightness", 95, amber) { progress ->
            val pct = (progress + 5).coerceIn(5, 100)
            brightnessValTv?.text = "$pct%"
            if (GameShortcutActions.canWriteSystemSettings(this@FloatingHudService)) {
                GameShortcutActions.writeSystemBrightnessPercent(this@FloatingHudService, pct)
            }
        }
        val curBr = GameShortcutActions.readSystemBrightnessPercent(this)
        bBar.progress = (curBr - 5).coerceIn(0, 95)
        bVal.text = "$curBr%"
        brightnessValTv = bVal; brightnessSeek = bBar
        tuningTab.addView(bRow)

        brightnessGrantBtn = FloatingDrawerEnhancements.smallChip(this, "ALLOW BRIGHTNESS / ROTATE ACCESS", dp(30)) {
            GameShortcutActions.openWriteSettings(this@FloatingHudService)
            animateDrawer(open = false)
        }.apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(30)).apply { bottomMargin = dp(6) }
        }
        tuningTab.addView(brightnessGrantBtn)

        val (chRow, chVal, chBar) = buildSliderRow("Crosshair Size", 32, lime) { progress ->
            val sz = (progress + 14).coerceIn(14, 46)
            crosshairSizeValTv?.text = "$sz dp"
            scope.launch { preferences.update { it.copy(crosshairSizeDp = sz) } }
        }
        crosshairSizeValTv = chVal; crosshairSizeSeek = chBar
        tuningTab.addView(chRow)

        val (sRow, sVal, sBar) = buildSliderRow("Touch Sensitivity", 200, cyan) { progress ->
            val v = 0.5f + (progress / 100f)
            sensValTv?.text = String.format("%.2fx", v)
            scope.launch { preferences.update { it.copy(touchSensitivity = v) } }
        }
        sensValTv = sVal; sensSeek = sBar
        tuningTab.addView(sRow)

        val (swRow, swVal, swBar) = buildSliderRow("Swipe Response", 200, lime) { progress ->
            val v = 0.5f + (progress / 100f)
            swipeValTv?.text = String.format("%.2fx", v)
            scope.launch { preferences.update { it.copy(swipeResponsiveness = v) } }
        }
        swipeValTv = swVal; swipeSeek = swBar
        tuningTab.addView(swRow)

        val (acRow, acVal, acBar) = buildSliderRow("Pointer Acceleration", 100, cyan) { progress ->
            val v = (progress / 100f).coerceIn(0f, 1f)
            accelValTv?.text = "$progress%"
            scope.launch { preferences.update { it.copy(pointerAcceleration = v) } }
        }
        accelValTv = acVal; accelSeek = acBar
        tuningTab.addView(acRow)

        val (dzRow, dzVal, dzBar) = buildSliderRow("Aim Deadzone", 25, amber) { progress ->
            val v = (progress / 100f).coerceIn(0f, 0.25f)
            deadzoneValTv?.text = "$progress%"
            scope.launch { preferences.update { it.copy(aimDeadzone = v) } }
        }
        deadzoneValTv = dzVal; deadzoneSeek = dzBar
        tuningTab.addView(dzRow)

        val (eRow, eVal, eBar) = buildSliderRow("Edge Guard Zone", 40, amber) { progress ->
            edgeValTv?.text = "$progress dp"
            scope.launch { preferences.update { it.copy(edgeGuardDp = progress) } }
        }
        edgeValTv = eVal; edgeSeek = eBar
        tuningTab.addView(eRow)

        val (oRow, oVal, oBar) = buildSliderRow("Glass Opacity", 70, inkPrimary) { progress ->
            val v = (0.25f + (progress / 100f)).coerceIn(0.25f, 0.95f)
            opacityValTv?.text = "${(v * 100).roundToInt()}%"
            scope.launch { preferences.update { it.copy(overlayOpacity = v) } }
        }
        opacityValTv = oVal; opacitySeek = oBar
        tuningTab.addView(oRow)

        val (boRow, boVal, boBar) = buildSliderRow("Barrage Opacity", 80, cyan) { progress ->
            val v = (0.20f + (progress / 100f)).coerceIn(0.20f, 1.0f)
            barrageOpValTv?.text = "${(v * 100).roundToInt()}%"
            scope.launch { preferences.update { it.copy(barrageOpacity = v) } }
        }
        barrageOpValTv = boVal; barrageOpSeek = boBar
        tuningTab.addView(boRow)

        dndModeBtn = pluginTileButton("DND Mode: Priority") {
            val modes = DndMode.entries
            val next = modes[(modes.indexOf(currentSettings.dndMode) + 1) % modes.size]
            scope.launch { preferences.update { it.copy(dndMode = next) } }
            if (dndController.isDndActive()) dndController.setDndEnabled(true, next)
            Toast.makeText(this@FloatingHudService, "DND Mode: ${next.label}", Toast.LENGTH_SHORT).show()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(34)).apply { topMargin = dp(4); bottomMargin = dp(5) }
        }
        tuningTab.addView(dndModeBtn)

        val resetBtn = pluginTileButton("RESET TUNING DEFAULTS") {
            scope.launch {
                preferences.update {
                    it.copy(
                        touchSensitivity = 1.25f,
                        swipeResponsiveness = 1.15f,
                        pointerAcceleration = 0.28f,
                        aimDeadzone = 0.04f,
                        edgeGuardDp = 14,
                        crosshairSizeDp = 24,
                        overlayOpacity = 0.58f,
                        barrageOpacity = 0.90f
                    )
                }
            }
            Toast.makeText(this@FloatingHudService, "Tuning reset to defaults", Toast.LENGTH_SHORT).show()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(34))
        }
        tuningTab.addView(resetBtn)

        body.addView(tuningTab)

        // ==================== TAB 3: SYSTEM ====================
        val systemTab = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
        }
        systemTabContainer = systemTab

        systemTab.addView(FloatingDrawerEnhancements.sectionLabel(this, "TELEMETRY STATS VISIBLE", lime, dp(0), dp(4)))
        systemTab.addView(tileRow(bottomMarginDp = 4) {
            metricFpsBtn = FloatingDrawerEnhancements.smallChip(this@FloatingHudService, "FPS", dp(28), dp(3)) {
                scope.launch { preferences.update { it.copy(overlayShowFps = !it.overlayShowFps) } }
            }
            metricRamBtn = FloatingDrawerEnhancements.smallChip(this@FloatingHudService, "RAM", dp(28), dp(3)) {
                scope.launch { preferences.update { it.copy(overlayShowRam = !it.overlayShowRam) } }
            }
            metricCpuBtn = FloatingDrawerEnhancements.smallChip(this@FloatingHudService, "CPU", dp(28)) {
                scope.launch { preferences.update { it.copy(overlayShowCpu = !it.overlayShowCpu) } }
            }
            addView(metricFpsBtn); addView(metricRamBtn); addView(metricCpuBtn)
        })
        systemTab.addView(tileRow(bottomMarginDp = 7) {
            metricTempBtn = FloatingDrawerEnhancements.smallChip(this@FloatingHudService, "TEMP", dp(28), dp(3)) {
                scope.launch { preferences.update { it.copy(overlayShowTemp = !it.overlayShowTemp) } }
            }
            metricBattBtn = FloatingDrawerEnhancements.smallChip(this@FloatingHudService, "BATT", dp(28), dp(3)) {
                scope.launch { preferences.update { it.copy(overlayShowBattery = !it.overlayShowBattery) } }
            }
            metricPingBtn = FloatingDrawerEnhancements.smallChip(this@FloatingHudService, "PING", dp(28)) {
                scope.launch { preferences.update { it.copy(overlayShowPing = !it.overlayShowPing) } }
            }
            addView(metricTempBtn); addView(metricBattBtn); addView(metricPingBtn)
        })

        systemTab.addView(FloatingDrawerEnhancements.sectionLabel(this, "HARDWARE & DEVICE PROPS", cyan, dp(0), dp(4)))
        sysPropsTv = TextView(this).apply {
            text = FloatingDrawerEnhancements.formatHardwareProps(latestTelemetry, activeForegroundPkg ?: launchedGameFallbackPkg)
            setTextColor(inkPrimary)
            typeface = Typeface.MONOSPACE
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f)
            setLineSpacing(dp(2).toFloat(), 1f)
            setPadding(dp(9), dp(8), dp(9), dp(8))
            background = glassDrawable(alpha = 46, radiusDp = 12f, strokeColor = Color.argb(100, 50, 210, 255), allCorners = true)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) }
        }
        systemTab.addView(sysPropsTv)

        systemTab.addView(FloatingDrawerEnhancements.sectionLabel(this, "QUICK SYSTEM SHORTCUTS", amber, dp(0), dp(4)))
        systemTab.addView(tileRow {
            addView(pluginTileButton("DND KEY") {
                dndController.openDndAccessSettings(); animateDrawer(open = false)
            }.apply { layoutParams = LinearLayout.LayoutParams(0, dp(36), 1f).apply { marginEnd = dp(4) } })
            addView(pluginTileButton("USAGE") {
                GameShortcutActions.openUsageAccessSettings(this@FloatingHudService); animateDrawer(open = false)
            }.apply { layoutParams = LinearLayout.LayoutParams(0, dp(36), 1f).apply { marginEnd = dp(4) } })
            addView(pluginTileButton("NOTIFS") {
                GameShortcutActions.openNotificationListenerSettings(this@FloatingHudService); animateDrawer(open = false)
            }.apply { layoutParams = LinearLayout.LayoutParams(0, dp(36), 1f) })
        })
        systemTab.addView(tileRow(bottomMarginDp = 6) {
            addView(pluginTileButton("GAME INFO") {
                val pkg = activeForegroundPkg ?: launchedGameFallbackPkg
                if (!pkg.isNullOrBlank()) {
                    GameShortcutActions.openAppInfo(this@FloatingHudService, pkg)
                    animateDrawer(open = false)
                } else {
                    Toast.makeText(this@FloatingHudService, "No active game detected", Toast.LENGTH_SHORT).show()
                }
            }.apply { layoutParams = LinearLayout.LayoutParams(0, dp(36), 1f).apply { marginEnd = dp(4) } })
            addView(pluginTileButton("DEV OPTS") {
                GameShortcutActions.openDeveloperSettings(this@FloatingHudService); animateDrawer(open = false)
            }.apply { layoutParams = LinearLayout.LayoutParams(0, dp(36), 1f).apply { marginEnd = dp(4) } })
            addView(pluginTileButton("APEX LAB") {
                runCatching { startActivity(Intent(this@FloatingHudService, MainActivity::class.java).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }) }
                animateDrawer(open = false)
            }.apply { layoutParams = LinearLayout.LayoutParams(0, dp(36), 1f) })
        })

        body.addView(systemTab)

        scroll.addView(body)
        outer.addView(scroll)

        outer.addView(TextView(this).apply {
            text = "Swipe left to hide • Drag handle vertically to move"
            setTextColor(inkSecondary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 9f)
            gravity = Gravity.CENTER
            setPadding(0, dp(4), 0, 0)
        })

        syncTabVisibility()
        return outer
    }

    private fun tileRow(bottomMarginDp: Int = 5, block: LinearLayout.() -> Unit): LinearLayout =
        LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(bottomMarginDp) }
            block()
        }

    private fun syncTabVisibility() {
        pluginsTabContainer?.visibility = if (activeTab == DrawerTab.PLUGINS) View.VISIBLE else View.GONE
        appsTabContainer?.visibility = if (activeTab == DrawerTab.APPS) View.VISIBLE else View.GONE
        tuningTabContainer?.visibility = if (activeTab == DrawerTab.TUNING) View.VISIBLE else View.GONE
        systemTabContainer?.visibility = if (activeTab == DrawerTab.SYSTEM) View.VISIBLE else View.GONE
        val tierColor = tierAccentColor(currentSettings.gameSpaceTier)
        tabButtons.forEach { (tab, btn) ->
            FloatingDrawerEnhancements.stylePillButton(btn, activeTab == tab, tierColor, inkSecondary, dp(8).toFloat(), dp(1))
        }
        if (activeTab == DrawerTab.APPS) {
            refreshQuickLaunchGridIfNeeded()
        }
    }

    private fun refreshQuickLaunchGridIfNeeded() {
        val grid = appsGridContainer ?: return
        val currentGame = activeForegroundPkg ?: launchedGameFallbackPkg ?: ""
        val pinnedCsv = currentSettings.quickLaunchAppsCsv
        val key = "$currentGame|$pinnedCsv"
        if (key == quickAppsCacheKey && grid.childCount > 0) return
        quickAppsCacheKey = key

        val exclude = buildSet {
            add(packageName)
            if (currentGame.isNotBlank()) add(currentGame)
        }
        val pinned = QuickAppLauncher.parsePinnedCsv(pinnedCsv)

        if (grid.childCount == 0) {
            grid.addView(TextView(this).apply {
                text = "Loading installed apps…"
                setTextColor(inkSecondary)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                gravity = Gravity.CENTER
                setPadding(0, dp(16), 0, dp(16))
            })
        }

        scope.launch {
            val apps = withContext(Dispatchers.IO) {
                QuickAppLauncher.loadQuickLaunchApps(
                    context = this@FloatingHudService,
                    excludePackages = exclude,
                    pinnedPackages = pinned,
                    maxCount = 24
                )
            }
            grid.removeAllViews()
            if (apps.isEmpty()) {
                grid.addView(TextView(this@FloatingHudService).apply {
                    text = "No other launchable apps found"
                    setTextColor(inkSecondary)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                    gravity = Gravity.CENTER
                    setPadding(0, dp(16), 0, dp(16))
                })
                return@launch
            }
            apps.chunked(3).forEach { rowApps ->
                val row = LinearLayout(this@FloatingHudService).apply {
                    orientation = LinearLayout.HORIZONTAL
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = dp(5) }
                }
                rowApps.forEachIndexed { idx, app ->
                    val card = LinearLayout(this@FloatingHudService).apply {
                        orientation = LinearLayout.VERTICAL
                        gravity = Gravity.CENTER
                        setPadding(dp(4), dp(7), dp(4), dp(6))
                        background = glassDrawable(
                            alpha = if (app.isPinned) 82 else 46,
                            radiusDp = 12f,
                            strokeColor = if (app.isPinned) lime else Color.argb(95, 255, 255, 255),
                            allCorners = true
                        )
                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                            if (idx < 2) marginEnd = dp(4)
                        }
                        addView(ImageView(context).apply {
                            layoutParams = LinearLayout.LayoutParams(dp(30), dp(30))
                            scaleType = ImageView.ScaleType.FIT_CENTER
                            if (app.icon != null) setImageDrawable(app.icon)
                            contentDescription = app.label
                        })
                        addView(TextView(context).apply {
                            text = if (app.isPinned) "★ ${app.label}" else app.label
                            setTextColor(if (app.isPinned) lime else inkPrimary)
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 9f)
                            gravity = Gravity.CENTER
                            maxLines = 1
                            ellipsize = TextUtils.TruncateAt.END
                            setPadding(dp(2), dp(3), dp(2), 0)
                        })
                        setOnClickListener {
                            val size = PopupWindowSize.fromCode(currentSettings.popupWindowSize)
                            val ok = QuickAppLauncher.launchInSmallWindow(
                                context = this@FloatingHudService,
                                packageName = app.packageName,
                                size = size,
                                preferAdjacentSplit = currentSettings.popupLaunchAdjacent
                            )
                            FloatingDrawerEnhancements.vibratePulse(this@FloatingHudService, 30L)
                            animateDrawer(open = false)
                            if (ok) {
                                val modeText = if (currentSettings.popupLaunchAdjacent) "split view" else "${size.label.lowercase()} window"
                                Toast.makeText(this@FloatingHudService, "Opening ${app.label} ($modeText)", Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(this@FloatingHudService, "Could not launch ${app.label}", Toast.LENGTH_SHORT).show()
                            }
                        }
                        setOnLongClickListener {
                            val nextPinned = QuickAppLauncher.parsePinnedCsv(currentSettings.quickLaunchAppsCsv).toMutableSet()
                            val added = if (app.packageName in nextPinned) {
                                nextPinned.remove(app.packageName)
                                false
                            } else {
                                nextPinned.add(app.packageName)
                                true
                            }
                            FloatingDrawerEnhancements.vibratePulse(this@FloatingHudService, 40L)
                            scope.launch {
                                preferences.update { it.copy(quickLaunchAppsCsv = QuickAppLauncher.toPinnedCsv(nextPinned)) }
                            }
                            Toast.makeText(
                                this@FloatingHudService,
                                if (added) "Pinned ${app.label} to top" else "Unpinned ${app.label}",
                                Toast.LENGTH_SHORT
                            ).show()
                            true
                        }
                    }
                    row.addView(card)
                }
                // Balance trailing empty columns in partial row
                repeat(3 - rowApps.size) {
                    row.addView(View(this@FloatingHudService).apply {
                        layoutParams = LinearLayout.LayoutParams(0, 0, 1f)
                    })
                }
                grid.addView(row)
            }
            grid.addView(TextView(this@FloatingHudService).apply {
                text = "Tap to open small window • Hold app to pin/unpin"
                setTextColor(inkSecondary)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 9f)
                gravity = Gravity.CENTER
                setPadding(0, dp(2), 0, dp(2))
            })
        }
    }

    private fun toggleAutoRotate() {
        if (!GameShortcutActions.canWriteSystemSettings(this)) {
            GameShortcutActions.openWriteSettings(this)
            Toast.makeText(this, "Grant Modify System Settings for Rotate toggle", Toast.LENGTH_SHORT).show()
            animateDrawer(open = false)
            return
        }
        val next = !GameShortcutActions.readAutoRotateEnabled(this)
        GameShortcutActions.writeAutoRotateEnabled(this, next)
        Toast.makeText(this, if (next) "Auto-rotate ON" else "Rotation LOCKED", Toast.LENGTH_SHORT).show()
        applyGlassAppearance()
    }

    private fun pluginTileButton(label: String, onClick: () -> Unit): Button = Button(this).apply {
        text = label
        setTextColor(inkPrimary)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
        typeface = Typeface.DEFAULT_BOLD
        setPadding(0, 0, 0, 0)
        background = glassDrawable(alpha = 48, radiusDp = 11f, strokeColor = Color.argb(120, 255, 255, 255), allCorners = true)
        setOnClickListener { onClick() }
    }

    private fun cycleScoutFilter() {
        val modes = ScoutFilterMode.entries
        val next = modes[(modes.indexOf(currentSettings.scoutFilterMode) + 1) % modes.size]
        scope.launch { preferences.update { it.copy(scoutFilterMode = next) } }
        Toast.makeText(this, "Scout Filter: ${next.label}", Toast.LENGTH_SHORT).show()
    }

    private fun toggleMediaMute() {
        val cur = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        if (cur > 0) {
            savedVolumeBeforeMute = cur
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, 0, 0)
        } else {
            val restore = if (savedVolumeBeforeMute > 0) savedVolumeBeforeMute else (max / 2).coerceAtLeast(1)
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, restore, 0)
        }
        val updated = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        volumeSeek?.progress = updated
        volumeValTv?.text = "${(updated * 100f / max).roundToInt()}%"
        updateMuteButtonLabel()
    }

    private fun updateMuteButtonLabel() {
        val muted = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC) == 0
        expMuteBtn?.apply {
            text = if (muted) "MUTED" else "AUDIO"
            setTextColor(if (muted) amber else inkPrimary)
            background = glassDrawable(
                alpha = if (muted) 88 else 48,
                radiusDp = 11f,
                strokeColor = if (muted) amber else Color.argb(120, 255, 255, 255),
                allCorners = true
            )
        }
    }

    private fun startCountdown(seconds: Int) {
        timerCountdownMode = true
        timerSeconds = seconds.coerceAtLeast(1)
        timerRunning = true
        timerJob?.cancel()
        timerJob = scope.launch {
            while (isActive && timerRunning && timerSeconds > 0) {
                delay(1000L)
                timerSeconds--
                updateTimerButton()
            }
            if (timerRunning && timerSeconds == 0) {
                timerRunning = false
                timerCountdownMode = false
                FloatingDrawerEnhancements.vibratePulse(this@FloatingHudService, 180L)
                Toast.makeText(this@FloatingHudService, "Match timer finished!", Toast.LENGTH_LONG).show()
                updateTimerButton()
            }
        }
        Toast.makeText(this, "Countdown started (${seconds / 60}m)", Toast.LENGTH_SHORT).show()
        updateTimerButton()
    }

    private fun toggleTimer() {
        timerRunning = !timerRunning
        if (timerRunning) {
            timerJob?.cancel()
            timerJob = scope.launch {
                while (isActive && timerRunning) {
                    delay(1000L)
                    if (timerCountdownMode) {
                        if (timerSeconds > 0) timerSeconds--
                        if (timerSeconds == 0) {
                            timerRunning = false
                            timerCountdownMode = false
                            FloatingDrawerEnhancements.vibratePulse(this@FloatingHudService, 180L)
                            Toast.makeText(this@FloatingHudService, "Match timer finished!", Toast.LENGTH_LONG).show()
                        }
                    } else {
                        timerSeconds++
                    }
                    updateTimerButton()
                }
            }
        } else {
            timerJob?.cancel()
        }
        updateTimerButton()
    }

    private fun resetTimer() {
        timerRunning = false
        timerCountdownMode = false
        timerJob?.cancel()
        timerSeconds = 0
        updateTimerButton()
        Toast.makeText(this, "Timer reset", Toast.LENGTH_SHORT).show()
    }

    private fun updateTimerButton() {
        val m = timerSeconds / 60
        val s = timerSeconds % 60
        expTimerBtn?.apply {
            text = String.format("%02d:%02d", m, s)
            val color = if (timerCountdownMode && timerRunning) amber else lime
            setTextColor(if (timerRunning) color else inkPrimary)
            background = glassDrawable(
                alpha = if (timerRunning) 85 else 48,
                radiusDp = 11f,
                strokeColor = if (timerRunning) color else Color.argb(120, 255, 255, 255),
                allCorners = true
            )
        }
    }

    private fun attachEdgeSwipeToOpen(handle: View) {
        var downX = 0f
        var downY = 0f
        var startY = 0
        var draggedVertically = false
        var openedBySwipe = false

        handle.setOnTouchListener { _, event ->
            val params = hudParams ?: return@setOnTouchListener false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.rawX; downY = event.rawY; startY = params.y
                    draggedVertically = false; openedBySwipe = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downX
                    val dy = event.rawY - downY
                    if (!openedBySwipe && dx > dp(22) && abs(dx) > abs(dy) * 1.1f) {
                        openedBySwipe = true
                        animateDrawer(open = true)
                    } else if (!openedBySwipe && abs(dy) > dp(10) && abs(dy) > abs(dx)) {
                        draggedVertically = true
                        val maxY = (resources.displayMetrics.heightPixels - dp(120)).coerceAtLeast(dp(40))
                        params.y = (startY + dy.roundToInt()).coerceIn(dp(40), maxY)
                        handleY = params.y
                        runCatching { windowManager.updateViewLayout(hudContainer, params) }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!openedBySwipe && !draggedVertically) animateDrawer(open = true)
                    true
                }
                else -> false
            }
        }
    }

    private fun attachSwipeLeftToClose(header: View) {
        var downX = 0f
        var closedBySwipe = false
        header.setOnTouchListener { _, event ->
            val drawer = drawerLayout ?: return@setOnTouchListener false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> { downX = event.rawX; closedBySwipe = false; true }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downX
                    if (dx < 0f) drawer.translationX = dx.coerceAtLeast(-drawer.width.toFloat())
                    if (!closedBySwipe && dx < -dp(56)) {
                        closedBySwipe = true
                        animateDrawer(open = false)
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (!closedBySwipe) drawer.animate().translationX(0f).setDuration(180L).start()
                    true
                }
                else -> false
            }
        }
    }

    private fun animateDrawer(open: Boolean) {
        val params = hudParams ?: return
        val handle = edgeHandleLayout ?: return
        val drawer = drawerLayout ?: return
        val maxY = (resources.displayMetrics.heightPixels - dp(480)).coerceAtLeast(dp(24))

        slideAnimator?.cancel()
        isExpanded = open

        if (open) {
            handle.visibility = View.GONE
            drawer.visibility = View.VISIBLE
            params.x = 0
            params.y = handleY.coerceIn(dp(24), maxY)
            syncSlidersFromSettings()
            updateMuteButtonLabel()
            runCatching { windowManager.updateViewLayout(hudContainer, params) }
            drawer.translationX = -dp(306).toFloat()
            drawer.alpha = 0f
            drawer.animate().translationX(0f).alpha(1f).setDuration(240L).setInterpolator(DecelerateInterpolator()).start()
        } else {
            drawer.animate().translationX(-dp(306).toFloat()).alpha(0f).setDuration(190L).withEndAction {
                drawer.visibility = View.GONE
                drawer.translationX = 0f
                drawer.alpha = 1f
                handle.visibility = View.VISIBLE
                params.x = 0
                params.y = handleY
                runCatching { windowManager.updateViewLayout(hudContainer, params) }
            }.start()
        }
    }

    private fun buildSliderRow(label: String, max: Int, accent: Int, onChanged: (Int) -> Unit): Triple<LinearLayout, TextView, SeekBar> {
        val wrap = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(2), 0, dp(4)) }
        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(TextView(context).apply {
                text = label
                setTextColor(inkSecondary)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
        }
        val valueTv = TextView(this).apply {
            text = "--"; setTextColor(accent); typeface = Typeface.MONOSPACE; setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
        }
        top.addView(valueTv)
        val seek = SeekBar(this).apply {
            this.max = max
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) { if (fromUser) onChanged(progress) }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }
        wrap.addView(top); wrap.addView(seek)
        return Triple(wrap, valueTv, seek)
    }

    private fun miniStatTv(text: String, color: Int): TextView = TextView(this).apply {
        this.text = text; setTextColor(color); typeface = Typeface.MONOSPACE
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f); gravity = Gravity.CENTER
        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
    }

    private fun applyGlassAppearance() {
        val opacity = currentSettings.overlayOpacity.coerceIn(0.25f, 0.95f)
        // Frosted glass rendered strictly inside the handle and drawer bounds (never blurs the screen behind)
        val handleBaseAlpha = (opacity * 110f).roundToInt().coerceIn(64, 132)
        val drawerBaseAlpha = (opacity * 175f).roundToInt().coerceIn(92, 196)
        val tierColor = tierAccentColor(currentSettings.gameSpaceTier)

        headerTitleTv?.setTextColor(inkPrimary)
        edgeHandleLayout?.background = frostedBlurGlassDrawable(
            baseAlpha = handleBaseAlpha,
            radiusDp = 14f,
            allCorners = false,
            strokeAlpha = 142
        )
        handleGlowBar?.background = GradientDrawable().apply {
            cornerRadius = dp(99).toFloat()
            setColor(Color.argb(230, 244, 248, 255))
        }
        drawerLayout?.background = frostedBlurGlassDrawable(
            baseAlpha = drawerBaseAlpha,
            radiusDp = 22f,
            allCorners = false,
            strokeAlpha = 148
        )

        tierButtons.forEach { (tier, btn) ->
            val selected = currentSettings.gameSpaceTier == tier
            val c = tierAccentColor(tier)
            btn.setTextColor(if (selected) Color.parseColor("#04140D") else inkPrimary)
            btn.background = if (selected) {
                GradientDrawable().apply { cornerRadius = dp(9).toFloat(); setColor(c) }
            } else {
                glassDrawable(alpha = 46, radiusDp = 9f, strokeColor = Color.argb(90, 255, 255, 255), allCorners = true)
            }
        }

        expBoostBtn?.background = GradientDrawable().apply {
            cornerRadius = dp(11).toFloat()
            setColor(Color.argb(232, Color.red(tierColor), Color.green(tierColor), Color.blue(tierColor)))
        }
        expBoostBtn?.setTextColor(Color.parseColor("#04140D"))

        expCrosshairBtn?.apply {
            text = if (currentSettings.crosshairEnabled) "AIM ON" else "AIM"
            setTextColor(if (currentSettings.crosshairEnabled) lime else inkPrimary)
            background = glassDrawable(if (currentSettings.crosshairEnabled) 85 else 48, 11f, if (currentSettings.crosshairEnabled) lime else Color.argb(120, 255, 255, 255), true)
        }
        expScoutBtn?.apply {
            val active = currentSettings.scoutFilterMode != ScoutFilterMode.OFF
            text = if (active) currentSettings.scoutFilterMode.shortLabel else "SCOUT"
            setTextColor(if (active) cyan else inkPrimary)
            background = glassDrawable(if (active) 85 else 48, 11f, if (active) cyan else Color.argb(120, 255, 255, 255), true)
        }
        expBarrageBtn?.apply {
            val active = currentSettings.barrageEnabled
            text = if (active) "BARRAGE" else "BAR OFF"
            setTextColor(if (active) cyan else inkSecondary)
            background = glassDrawable(if (active) 82 else 44, 11f, if (active) cyan else Color.argb(95, 255, 255, 255), true)
        }
        expHangUpBtn?.apply {
            val active = currentSettings.hangUpDimEnabled
            text = if (active) "WAKE" else "AFK DIM"
            setTextColor(if (active) amber else inkPrimary)
            background = glassDrawable(if (active) 88 else 48, 11f, if (active) amber else Color.argb(120, 255, 255, 255), true)
        }
        expGameBlockBtn?.apply {
            val active = currentSettings.gameBlockEnabled
            text = if (active) "UNLOCK" else "GAME BLOCK"
            FloatingDrawerEnhancements.stylePillButton(this, active, amber, inkPrimary, dp(11).toFloat(), dp(1))
        }
        expQuitGameBtn?.apply {
            val armed = System.currentTimeMillis() < quitArmedUntilMs
            text = if (armed) "TAP TO QUIT" else "2x QUIT"
            FloatingDrawerEnhancements.stylePillButton(this, armed, crimson, inkPrimary, dp(11).toFloat(), dp(1))
        }
        expKeepOnBtn?.let { FloatingDrawerEnhancements.stylePillButton(it, currentSettings.keepScreenOn, lime, inkPrimary, dp(11).toFloat(), dp(1)) }
        expPopupBlkBtn?.let { FloatingDrawerEnhancements.stylePillButton(it, currentSettings.popUpBlockEnabled, crimson, inkPrimary, dp(11).toFloat(), dp(1)) }
        expCallBlkBtn?.let { FloatingDrawerEnhancements.stylePillButton(it, currentSettings.blockCallsEnabled, crimson, inkPrimary, dp(11).toFloat(), dp(1)) }
        expNoGestBtn?.let { FloatingDrawerEnhancements.stylePillButton(it, currentSettings.disableGesturesEnabled, amber, inkPrimary, dp(11).toFloat(), dp(1)) }
        expAiPreBtn?.let { FloatingDrawerEnhancements.stylePillButton(it, currentSettings.aiPreLaunchEnabled, cyan, inkPrimary, dp(11).toFloat(), dp(1)) }
        expQuickGestBtn?.let { FloatingDrawerEnhancements.stylePillButton(it, currentSettings.blockQuickGesturesEnabled, amber, inkPrimary, dp(11).toFloat(), dp(1)) }
        expEdgeVisBtn?.let { FloatingDrawerEnhancements.stylePillButton(it, currentSettings.edgeGuardVisual, amber, inkPrimary, dp(11).toFloat(), dp(1)) }
        expRotateBtn?.let {
            val canWrite = GameShortcutActions.canWriteSystemSettings(this)
            val rotOn = canWrite && GameShortcutActions.readAutoRotateEnabled(this)
            it.text = if (!canWrite) "ROTATE" else if (rotOn) "ROT ON" else "ROT LOCK"
            FloatingDrawerEnhancements.stylePillButton(it, canWrite && !rotOn, amber, inkPrimary, dp(11).toFloat(), dp(1))
        }
        barrageSpeedBtns.forEach { (speed, btn) ->
            FloatingDrawerEnhancements.stylePillButton(btn, currentSettings.barrageSpeed == speed, cyan, inkSecondary, dp(8).toFloat(), dp(1))
        }
        barrageLineBtns.forEach { (lines, btn) ->
            FloatingDrawerEnhancements.stylePillButton(btn, currentSettings.barrageLines == lines, cyan, inkSecondary, dp(8).toFloat(), dp(1))
        }
        brightnessGrantBtn?.visibility = if (GameShortcutActions.canWriteSystemSettings(this)) View.GONE else View.VISIBLE
        dndModeBtn?.text = "DND Mode: ${currentSettings.dndMode.label} (Tap to cycle)"

        metricFpsBtn?.let { FloatingDrawerEnhancements.stylePillButton(it, currentSettings.overlayShowFps, lime, inkSecondary, dp(8).toFloat(), dp(1)) }
        metricRamBtn?.let { FloatingDrawerEnhancements.stylePillButton(it, currentSettings.overlayShowRam, cyan, inkSecondary, dp(8).toFloat(), dp(1)) }
        metricCpuBtn?.let { FloatingDrawerEnhancements.stylePillButton(it, currentSettings.overlayShowCpu, lime, inkSecondary, dp(8).toFloat(), dp(1)) }
        metricTempBtn?.let { FloatingDrawerEnhancements.stylePillButton(it, currentSettings.overlayShowTemp, amber, inkSecondary, dp(8).toFloat(), dp(1)) }
        metricBattBtn?.let { FloatingDrawerEnhancements.stylePillButton(it, currentSettings.overlayShowBattery, amber, inkSecondary, dp(8).toFloat(), dp(1)) }
        metricPingBtn?.let { FloatingDrawerEnhancements.stylePillButton(it, currentSettings.overlayShowPing, cyan, inkSecondary, dp(8).toFloat(), dp(1)) }

        popupSizeButtons.forEach { (size, btn) ->
            FloatingDrawerEnhancements.stylePillButton(btn, currentSettings.popupWindowSize == size.code, cyan, inkSecondary, dp(8).toFloat(), dp(1))
        }
        popupModeBtn?.let {
            it.text = if (currentSettings.popupLaunchAdjacent) "SPLIT" else "POP-UP"
            FloatingDrawerEnhancements.stylePillButton(it, currentSettings.popupLaunchAdjacent, amber, cyan, dp(8).toFloat(), dp(1))
        }
        syncTabVisibility()
        expAimStyleTv?.text = "Reticle: ${currentSettings.crosshairStyle.label} (${currentSettings.crosshairSizeDp}dp) • Tap to cycle"
        expVoiceStripTv?.text = "Voice FX: ${currentSettings.voicePreset.label} • Tap to cycle • Hold to open"
        updateMuteButtonLabel()
        updateTimerButton()
    }

    private fun syncSlidersFromSettings() {
        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        volumeSeek?.let { if (it.progress != curVol) it.progress = curVol }
        volumeValTv?.text = "${(curVol * 100f / maxVol).roundToInt()}%"

        val curBr = GameShortcutActions.readSystemBrightnessPercent(this)
        brightnessSeek?.let { val t = (curBr - 5).coerceIn(0, 95); if (it.progress != t) it.progress = t }
        brightnessValTv?.text = "$curBr%"

        crosshairSizeSeek?.let { val t = (currentSettings.crosshairSizeDp - 14).coerceIn(0, 32); if (it.progress != t) it.progress = t }
        crosshairSizeValTv?.text = "${currentSettings.crosshairSizeDp} dp"

        sensSeek?.let { val t = ((currentSettings.touchSensitivity - 0.5f) * 100f).roundToInt().coerceIn(0, 200); if (it.progress != t) it.progress = t }
        sensValTv?.text = String.format("%.2fx", currentSettings.touchSensitivity)
        swipeSeek?.let { val t = ((currentSettings.swipeResponsiveness - 0.5f) * 100f).roundToInt().coerceIn(0, 200); if (it.progress != t) it.progress = t }
        swipeValTv?.text = String.format("%.2fx", currentSettings.swipeResponsiveness)
        accelSeek?.let { val t = (currentSettings.pointerAcceleration * 100f).roundToInt().coerceIn(0, 100); if (it.progress != t) it.progress = t }
        accelValTv?.text = "${(currentSettings.pointerAcceleration * 100f).roundToInt()}%"
        deadzoneSeek?.let { val t = (currentSettings.aimDeadzone * 100f).roundToInt().coerceIn(0, 25); if (it.progress != t) it.progress = t }
        deadzoneValTv?.text = "${(currentSettings.aimDeadzone * 100f).roundToInt()}%"
        edgeSeek?.let { if (it.progress != currentSettings.edgeGuardDp) it.progress = currentSettings.edgeGuardDp }
        edgeValTv?.text = "${currentSettings.edgeGuardDp} dp"
        opacitySeek?.let { val t = ((currentSettings.overlayOpacity - 0.25f) * 100f).roundToInt().coerceIn(0, 70); if (it.progress != t) it.progress = t }
        opacityValTv?.text = "${(currentSettings.overlayOpacity * 100).roundToInt()}%"
        barrageOpSeek?.let { val t = ((currentSettings.barrageOpacity - 0.20f) * 100f).roundToInt().coerceIn(0, 80); if (it.progress != t) it.progress = t }
        barrageOpValTv?.text = "${(currentSettings.barrageOpacity * 100).roundToInt()}%"
    }

    private fun bindTelemetry(t: SystemTelemetry) {
        val fpsColor = fpsColorFor(t.fps)
        expFpsTv?.apply {
            visibility = if (currentSettings.overlayShowFps) View.VISIBLE else View.GONE
            text = "${t.fps} FPS"
            setTextColor(fpsColor)
        }
        expMetaTv?.text = "AVG ${t.fpsAvg} • 1% ${t.fpsOnePercentLow} • ${t.refreshRateHz.roundToInt()}Hz"
        expRamTv?.apply { visibility = if (currentSettings.overlayShowRam) View.VISIBLE else View.GONE; text = "RAM ${t.ramPercent}%" }
        expCpuTv?.apply { visibility = if (currentSettings.overlayShowCpu) View.VISIBLE else View.GONE; text = "CPU ${t.cpuLoadPercent}%" }
        expTempTv?.apply { visibility = if (currentSettings.overlayShowTemp) View.VISIBLE else View.GONE; text = if (t.batteryTempC > 0f) "${t.batteryTempC.roundToInt()}°C" else "—" }
        expPingTv?.apply { visibility = if (currentSettings.overlayShowPing) View.VISIBLE else View.GONE; text = t.pingMs?.let { "${it}ms" } ?: "—" }
        expBattTv?.apply { visibility = if (currentSettings.overlayShowBattery) View.VISIBLE else View.GONE; text = "${t.batteryLevel}%" }
        expSparkline?.update(t.fpsHistory, fpsColor)
        expDndBtn?.apply {
            text = if (t.dndActive) "DND ON" else "DND"
            setTextColor(if (t.dndActive) crimson else inkPrimary)
            background = glassDrawable(if (t.dndActive) 92 else 48, 11f, if (t.dndActive) crimson else Color.argb(120, 255, 255, 255), true)
        }
        sysPropsTv?.text = FloatingDrawerEnhancements.formatHardwareProps(t, activeForegroundPkg ?: launchedGameFallbackPkg)
        applyGlassAppearance()
    }

    private fun runBoostFromOverlay() {
        expBoostBtn?.isEnabled = false
        expBoostBtn?.text = "TUNING"
        scope.launch {
            val result = telemetryEngine.performMemoryBoost(emptyList())
            preferences.update {
                it.copy(boostCount = it.boostCount + 1, lastBoostFreedMb = result.freedMb, lastBoostTimeMs = result.timestampMs)
            }
            Toast.makeText(this@FloatingHudService, if (result.freedMb > 0) "Reclaimed ${result.freedMb} MB RAM" else "Memory tuned", Toast.LENGTH_SHORT).show()
            expBoostBtn?.isEnabled = true
            expBoostBtn?.text = "BOOST"
        }
    }

    private fun toggleDndFromOverlay() {
        if (!dndController.isAccessGranted()) {
            dndController.openDndAccessSettings()
            Toast.makeText(this, "Grant DND access in Settings", Toast.LENGTH_SHORT).show()
            return
        }
        val next = !dndController.isDndActive()
        dndController.setDndEnabled(next, currentSettings.dndMode)
        Toast.makeText(this, if (next) "Do Not Disturb ON" else "Do Not Disturb OFF", Toast.LENGTH_SHORT).show()
    }

    private fun syncScoutOverlayWindow() {
        val mode = currentSettings.scoutFilterMode
        val colorInt = when (mode) {
            ScoutFilterMode.OFF -> Color.TRANSPARENT
            ScoutFilterMode.NIGHT -> Color.argb(34, 53, 245, 154)
            ScoutFilterMode.WARM -> Color.argb(34, 255, 184, 48)
            ScoutFilterMode.CLEAR -> Color.argb(30, 50, 210, 255)
        }
        if (mode != ScoutFilterMode.OFF && scoutOverlayView == null) {
            val view = View(this).apply { setBackgroundColor(colorInt) }
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                overlayWindowType(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            )
            scoutOverlayView = view
            runCatching { windowManager.addView(view, params) }
        } else if (mode != ScoutFilterMode.OFF && scoutOverlayView != null) {
            scoutOverlayView?.setBackgroundColor(colorInt)
        } else if (mode == ScoutFilterMode.OFF && scoutOverlayView != null) {
            runCatching { windowManager.removeView(scoutOverlayView) }
            scoutOverlayView = null
        }
    }

    private fun syncCrosshairWindow() {
        if (currentSettings.crosshairEnabled && crosshairView == null) {
            val view = CrosshairReticleView(this).apply {
                configure(currentSettings.crosshairStyle, crosshairColorInt(currentSettings.crosshairColorIndex))
            }
            val sizePx = dp(currentSettings.crosshairSizeDp.coerceIn(18, 48))
            val params = WindowManager.LayoutParams(
                sizePx, sizePx, overlayWindowType(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply { gravity = Gravity.CENTER }
            crosshairView = view
            runCatching { windowManager.addView(view, params) }
        } else if (currentSettings.crosshairEnabled && crosshairView != null) {
            val view = crosshairView!!
            view.configure(currentSettings.crosshairStyle, crosshairColorInt(currentSettings.crosshairColorIndex))
            val sizePx = dp(currentSettings.crosshairSizeDp.coerceIn(18, 48))
            (view.layoutParams as? WindowManager.LayoutParams)?.apply {
                width = sizePx; height = sizePx
                runCatching { windowManager.updateViewLayout(view, this) }
            }
        } else if (!currentSettings.crosshairEnabled && crosshairView != null) {
            runCatching { windowManager.removeView(crosshairView) }
            crosshairView = null
        }
    }

    private fun syncBarrageWindow() {
        val show = currentSettings.barrageEnabled
        if (show && barrageContainer == null) {
            val container = FrameLayout(this)
            val heightPx = dp(currentSettings.barrageLines.coerceIn(1, 3) * 34 + 12)
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                heightPx,
                overlayWindowType(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                y = dp(32)
            }
            barrageContainer = container
            runCatching { windowManager.addView(container, params) }
        } else if (show && barrageContainer != null) {
            val heightPx = dp(currentSettings.barrageLines.coerceIn(1, 3) * 34 + 12)
            (barrageContainer?.layoutParams as? WindowManager.LayoutParams)?.apply {
                if (height != heightPx) {
                    height = heightPx
                    runCatching { windowManager.updateViewLayout(barrageContainer, this) }
                }
            }
        } else if (!show && barrageContainer != null) {
            runCatching { windowManager.removeView(barrageContainer) }
            barrageContainer = null
        }
    }

    private fun showSystemBarrageMessage(msg: BarrageMessage) {
        val container = barrageContainer ?: run {
            syncBarrageWindow()
            barrageContainer ?: return
        }
        val screenW = resources.displayMetrics.widthPixels.toFloat().coerceAtLeast(480f)
        val lane = barrageLaneCounter % currentSettings.barrageLines.coerceIn(1, 3)
        barrageLaneCounter++

        val tv = TextView(this).apply {
            text = "${msg.appLabel}: ${msg.text}"
            setTextColor(inkPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.DEFAULT_BOLD
            maxLines = 1
            alpha = currentSettings.barrageOpacity.coerceIn(0.2f, 1f)
            setPadding(dp(12), dp(4), dp(12), dp(4))
            background = GradientDrawable().apply {
                cornerRadius = dp(99).toFloat()
                setColor(Color.argb(145, 7, 15, 28))
                setStroke(dp(1), Color.argb(130, 50, 210, 255))
            }
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                topMargin = dp(lane * 32 + 2)
            }
            translationX = screenW + dp(24)
        }
        container.addView(tv)
        tv.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED)
        val endX = -(tv.measuredWidth.coerceAtLeast(dp(200)) + dp(40)).toFloat()
        tv.animate()
            .translationX(endX)
            .setDuration(currentSettings.barrageSpeed.durationMs)
            .setInterpolator(android.view.animation.LinearInterpolator())
            .withEndAction { container.removeView(tv) }
            .start()
    }

    private fun syncHangUpWindow() {
        val show = currentSettings.hangUpDimEnabled
        if (show && hangUpView == null) {
            var lastTapMs = 0L
            val curtain = FrameLayout(this).apply {
                setBackgroundColor(Color.argb(232, 0, 0, 0))
                addView(TextView(context).apply {
                    text = "HANG UP • AFK DIM\nDouble-tap anywhere to wake"
                    setTextColor(Color.argb(185, 255, 184, 48))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                    gravity = Gravity.CENTER
                    typeface = Typeface.DEFAULT_BOLD
                    layoutParams = FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.WRAP_CONTENT,
                        FrameLayout.LayoutParams.WRAP_CONTENT,
                        Gravity.CENTER
                    )
                })
                setOnClickListener {
                    val now = System.currentTimeMillis()
                    if (now - lastTapMs < 420L) {
                        scope.launch { preferences.update { it.copy(hangUpDimEnabled = false) } }
                    }
                    lastTapMs = now
                }
            }
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                overlayWindowType(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            )
            hangUpView = curtain
            runCatching { windowManager.addView(curtain, params) }
        } else if (!show && hangUpView != null) {
            runCatching { windowManager.removeView(hangUpView) }
            hangUpView = null
        }
    }

    private fun handleDoubleTapQuit() {
        val now = System.currentTimeMillis()
        if (now < quitArmedUntilMs) {
            quitDisarmJob?.cancel()
            quitArmedUntilMs = 0L
            FloatingDrawerEnhancements.vibratePulse(this, 75L)
            scope.launch { preferences.update { it.copy(gameBlockEnabled = false, hangUpDimEnabled = false) } }
            launchedGameFallbackPkg = null
            animateDrawer(open = false)
            val homeIntent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_HOME)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { startActivity(homeIntent) }
            Toast.makeText(this, "Exited game to Home", Toast.LENGTH_SHORT).show()
        } else {
            quitArmedUntilMs = now + 2200L
            FloatingDrawerEnhancements.vibratePulse(this, 35L)
            applyGlassAppearance()
            Toast.makeText(this, "Tap again to quit game", Toast.LENGTH_SHORT).show()
            quitDisarmJob?.cancel()
            quitDisarmJob = scope.launch {
                delay(2250L)
                if (System.currentTimeMillis() >= quitArmedUntilMs) {
                    quitArmedUntilMs = 0L
                    applyGlassAppearance()
                }
            }
        }
    }

    private fun syncGameBlockWindow() {
        val show = shouldShowForCurrentApp && currentSettings.gameBlockEnabled
        if (show && gameBlockView == null) {
            var lastTapMs = 0L
            var resetHintJob: Job? = null

            val shield = FrameLayout(this).apply {
                // Clear light tint keeps the game fully visible while blocking accidental touches
                setBackgroundColor(Color.argb(36, 8, 14, 24))

                val hintTv = TextView(context).apply {
                    text = "Double-tap anywhere to unlock"
                    setTextColor(inkSecondary)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                    gravity = Gravity.CENTER
                }

                val badge = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    setPadding(dp(20), dp(12), dp(20), dp(12))
                    background = frostedBlurGlassDrawable(
                        baseAlpha = 148,
                        radiusDp = 18f,
                        allCorners = true,
                        strokeAlpha = 160
                    )
                    layoutParams = FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.WRAP_CONTENT,
                        FrameLayout.LayoutParams.WRAP_CONTENT,
                        Gravity.TOP or Gravity.CENTER_HORIZONTAL
                    ).apply { topMargin = dp(48) }

                    addView(TextView(context).apply {
                        text = "GAME BLOCKED"
                        setTextColor(amber)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                        typeface = Typeface.DEFAULT_BOLD
                        gravity = Gravity.CENTER
                        setPadding(0, 0, 0, dp(2))
                    })
                    addView(hintTv)
                }
                addView(badge)

                // Block edge back-gestures while touch lock is active on Android 10+
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
                        val edgePx = dp(28)
                        val h = v.height.coerceAtLeast(dp(200))
                        v.systemGestureExclusionRects = listOf(
                            Rect(0, 0, edgePx, h),
                            Rect((v.width - edgePx).coerceAtLeast(0), 0, v.width, h)
                        )
                    }
                }

                setOnClickListener {
                    val now = System.currentTimeMillis()
                    if (now - lastTapMs < 460L) {
                        resetHintJob?.cancel()
                        FloatingDrawerEnhancements.vibratePulse(this@FloatingHudService, 55L)
                        scope.launch { preferences.update { it.copy(gameBlockEnabled = false) } }
                        Toast.makeText(this@FloatingHudService, "Game unlocked", Toast.LENGTH_SHORT).show()
                    } else {
                        FloatingDrawerEnhancements.vibratePulse(this@FloatingHudService, 25L)
                        hintTv.text = "Tap again to unlock"
                        hintTv.setTextColor(amber)
                        badge.animate().scaleX(1.06f).scaleY(1.06f).setDuration(90L).withEndAction {
                            badge.animate().scaleX(1f).scaleY(1f).setDuration(120L).start()
                        }.start()
                        resetHintJob?.cancel()
                        resetHintJob = scope.launch {
                            delay(900L)
                            hintTv.text = "Double-tap anywhere to unlock"
                            hintTv.setTextColor(inkSecondary)
                        }
                    }
                    lastTapMs = now
                }
            }

            var flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
            if (currentSettings.keepScreenOn) {
                flags = flags or WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
            }
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                overlayWindowType(),
                flags,
                PixelFormat.TRANSLUCENT
            )
            gameBlockView = shield
            runCatching { windowManager.addView(shield, params) }
        } else if (!show && gameBlockView != null) {
            runCatching { windowManager.removeView(gameBlockView) }
            gameBlockView = null
        }
    }

    private fun syncEdgeGuardWindows() {
        val show = shouldShowForCurrentApp && currentSettings.edgeGuardVisual && currentSettings.edgeGuardDp > 0
        val widthPx = dp(currentSettings.edgeGuardDp.coerceIn(4, 40))
        val stripColor = Color.argb(56, 255, 184, 48)
        if (show) {
            if (edgeGuardLeftView == null) {
                val lv = View(this).apply { setBackgroundColor(stripColor) }
                val lp = WindowManager.LayoutParams(
                    widthPx, WindowManager.LayoutParams.MATCH_PARENT, overlayWindowType(),
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                    PixelFormat.TRANSLUCENT
                ).apply { gravity = Gravity.TOP or Gravity.START }
                edgeGuardLeftView = lv
                runCatching { windowManager.addView(lv, lp) }
            } else {
                (edgeGuardLeftView?.layoutParams as? WindowManager.LayoutParams)?.apply {
                    if (width != widthPx) { width = widthPx; runCatching { windowManager.updateViewLayout(edgeGuardLeftView, this) } }
                }
            }
            if (edgeGuardRightView == null) {
                val rv = View(this).apply { setBackgroundColor(stripColor) }
                val rp = WindowManager.LayoutParams(
                    widthPx, WindowManager.LayoutParams.MATCH_PARENT, overlayWindowType(),
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                    PixelFormat.TRANSLUCENT
                ).apply { gravity = Gravity.TOP or Gravity.END }
                edgeGuardRightView = rv
                runCatching { windowManager.addView(rv, rp) }
            } else {
                (edgeGuardRightView?.layoutParams as? WindowManager.LayoutParams)?.apply {
                    if (width != widthPx) { width = widthPx; runCatching { windowManager.updateViewLayout(edgeGuardRightView, this) } }
                }
            }
        } else {
            edgeGuardLeftView?.let { runCatching { windowManager.removeView(it) } }
            edgeGuardLeftView = null
            edgeGuardRightView?.let { runCatching { windowManager.removeView(it) } }
            edgeGuardRightView = null
        }
    }

    private fun removeViewsSafely() {
        hudContainer?.let { runCatching { windowManager.removeView(it) } }
        hudContainer = null
        crosshairView?.let { runCatching { windowManager.removeView(it) } }
        crosshairView = null
        scoutOverlayView?.let { runCatching { windowManager.removeView(it) } }
        scoutOverlayView = null
        barrageContainer?.let { runCatching { windowManager.removeView(it) } }
        barrageContainer = null
        hangUpView?.let { runCatching { windowManager.removeView(it) } }
        hangUpView = null
        gameBlockView?.let { runCatching { windowManager.removeView(it) } }
        gameBlockView = null
        edgeGuardLeftView?.let { runCatching { windowManager.removeView(it) } }
        edgeGuardLeftView = null
        edgeGuardRightView?.let { runCatching { windowManager.removeView(it) } }
        edgeGuardRightView = null
    }

    private fun frostedBlurGlassDrawable(
        baseAlpha: Int,
        radiusDp: Float,
        allCorners: Boolean,
        strokeAlpha: Int = 140
    ): Drawable {
        val r = dp(radiusDp.roundToInt()).toFloat()
        val radii = if (allCorners) floatArrayOf(r, r, r, r, r, r, r, r) else floatArrayOf(0f, 0f, r, r, r, r, 0f, 0f)

        // Layer 1: cool translucent frosted slate tint strictly within the view bounds
        val frostBase = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(
                Color.argb((baseAlpha + 26).coerceIn(48, 214), 34, 46, 66),
                Color.argb(baseAlpha.coerceIn(36, 196), 16, 24, 38),
                Color.argb((baseAlpha + 10).coerceIn(40, 206), 22, 32, 48)
            )
        ).apply {
            cornerRadii = radii
        }

        // Layer 2: soft diagonal icy frost haze
        val frostHaze = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(
                Color.argb(72, 232, 244, 255),
                Color.argb(26, 200, 224, 255),
                Color.argb(0, 255, 255, 255)
            )
        ).apply {
            cornerRadii = radii
        }

        // Layer 3: top-edge specular glass reflection
        val mistSheen = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(
                Color.argb(68, 255, 255, 255),
                Color.argb(14, 255, 255, 255),
                Color.argb(0, 255, 255, 255)
            )
        ).apply {
            cornerRadii = radii
        }

        // Layer 4: crisp crystal rim highlight
        val rim = GradientDrawable().apply {
            cornerRadii = radii
            setColor(Color.TRANSPARENT)
            setStroke(dp(1), Color.argb(strokeAlpha.coerceIn(64, 196), 255, 255, 255))
        }

        return LayerDrawable(arrayOf(frostBase, frostHaze, mistSheen, rim))
    }

    private fun glassDrawable(alpha: Int, radiusDp: Float, strokeColor: Int, allCorners: Boolean): GradientDrawable {
        val top = Color.argb(alpha.coerceIn(30, 220), 18, 28, 44)
        val bottom = Color.argb((alpha * 0.72f).roundToInt().coerceIn(20, 195), 9, 15, 26)
        val r = dp(radiusDp.roundToInt()).toFloat()
        return GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(top, bottom)).apply {
            cornerRadii = if (allCorners) floatArrayOf(r, r, r, r, r, r, r, r) else floatArrayOf(0f, 0f, r, r, r, r, 0f, 0f)
            setStroke(dp(1), strokeColor)
        }
    }

    private fun fpsColorFor(fps: Int): Int = when { fps >= 55 -> lime; fps >= 38 -> amber; else -> crimson }

    private fun crosshairColorInt(idx: Int): Int = when (idx) { 1 -> cyan; 2 -> amber; 3 -> crimson; 4 -> inkPrimary; else -> lime }

    private fun dp(value: Int): Int = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), resources.displayMetrics).roundToInt()

    private class SparklineCanvasView(context: Context) : View(context) {
        private var samples: List<Int> = emptyList()
        private var linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 4f; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND; color = Color.parseColor("#35F59A")
        }
        private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(45, 255, 255, 255); strokeWidth = 1.5f }
        private val path = Path()
        fun update(history: List<Int>, color: Int) { samples = history; linePaint.color = color; invalidate() }
        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat(); val h = height.toFloat()
            canvas.drawLine(0f, h * 0.5f, w, h * 0.5f, gridPaint)
            if (samples.size < 2) return
            val maxVal = (samples.maxOrNull() ?: 60).coerceAtLeast(60).toFloat()
            val step = w / (samples.size - 1)
            path.reset()
            samples.forEachIndexed { idx, v ->
                val x = idx * step; val y = h * (1f - (v / maxVal).coerceIn(0.05f, 0.95f))
                if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            canvas.drawPath(path, linePaint)
        }
    }

    private class CrosshairReticleView(context: Context) : View(context) {
        private var style: CrosshairStyle = CrosshairStyle.APEX
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 4.5f; strokeCap = Paint.Cap.ROUND }
        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 7f; strokeCap = Paint.Cap.ROUND; color = Color.argb(140, 0, 0, 0) }
        fun configure(newStyle: CrosshairStyle, color: Int) { style = newStyle; paint.color = color; fillPaint.color = color; invalidate() }
        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val cx = width / 2f; val cy = height / 2f; val r = minOf(width, height) / 2f - 4f; val gap = r * 0.30f
            when (style) {
                CrosshairStyle.DOT -> { canvas.drawCircle(cx, cy, 8f, shadowPaint); canvas.drawCircle(cx, cy, 6f, fillPaint) }
                CrosshairStyle.CROSS -> {
                    listOf(shadowPaint, paint).forEach { p ->
                        canvas.drawLine(cx - r, cy, cx - gap, cy, p); canvas.drawLine(cx + gap, cy, cx + r, cy, p)
                        canvas.drawLine(cx, cy - r, cx, cy - gap, p); canvas.drawLine(cx, cy + gap, cx, cy + r, p)
                    }
                    canvas.drawCircle(cx, cy, 3.5f, fillPaint)
                }
                CrosshairStyle.RING -> { canvas.drawCircle(cx, cy, r * 0.78f, shadowPaint); canvas.drawCircle(cx, cy, r * 0.78f, paint); canvas.drawCircle(cx, cy, 4f, fillPaint) }
                CrosshairStyle.APEX -> {
                    val wing = r * 0.85f
                    listOf(shadowPaint, paint).forEach { p ->
                        canvas.drawLine(cx - wing, cy + r * 0.4f, cx, cy - r * 0.35f, p)
                        canvas.drawLine(cx + wing, cy + r * 0.4f, cx, cy - r * 0.35f, p)
                        canvas.drawLine(cx - r, cy, cx - gap * 1.4f, cy, p); canvas.drawLine(cx + gap * 1.4f, cy, cx + r, cy, p)
                    }
                    canvas.drawCircle(cx, cy + r * 0.05f, 3.5f, fillPaint)
                }
            }
        }
    }
}

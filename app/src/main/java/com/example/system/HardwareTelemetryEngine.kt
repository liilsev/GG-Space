package com.example.system

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.display.DisplayManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.os.SystemClock
import android.view.Choreographer
import android.view.Display
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.InetSocketAddress
import java.net.Socket
import kotlin.math.max
import kotlin.math.roundToInt

class HardwareTelemetryEngine(private val context: Context) {

    private val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    private val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    private val displayManager = context.getSystemService(DisplayManager::class.java)
    private val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    private val frameDeltasNs = ArrayDeque<Long>(120)
    private val fpsHistory = ArrayDeque<Int>(40)
    private var lastFrameNs: Long = 0L
    private var isChoreographerRunning = false

    private var lastCpuTotal: Long = 0L
    private var lastCpuIdle: Long = 0L
    private var lastProcCpuMs: Long = 0L
    private var lastProcWallMs: Long = 0L

    private var cachedPingMs: Int? = null
    private var lastPingProbeMs: Long = 0L

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!isChoreographerRunning) return
            if (lastFrameNs != 0L) {
                val delta = frameTimeNanos - lastFrameNs
                if (delta in 1_000_000L..500_000_000L) {
                    synchronized(frameDeltasNs) {
                        if (frameDeltasNs.size >= 90) frameDeltasNs.removeFirst()
                        frameDeltasNs.addLast(delta)
                    }
                }
            }
            lastFrameNs = frameTimeNanos
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    fun startFrameMonitoring() {
        if (isChoreographerRunning) return
        isChoreographerRunning = true
        lastFrameNs = 0L
        Choreographer.getInstance().postFrameCallback(frameCallback)
    }

    fun stopFrameMonitoring() {
        isChoreographerRunning = false
        Choreographer.getInstance().removeFrameCallback(frameCallback)
    }

    suspend fun sample(
        dndGranted: Boolean,
        dndActive: Boolean,
        usageAccessGranted: Boolean,
        overlayPermissionGranted: Boolean = false,
        overlayServiceRunning: Boolean = false,
        barragePermissionGranted: Boolean = false
    ): SystemTelemetry = withContext(Dispatchers.IO) {
        val (fps, fpsAvg, fpsLow, frameMs) = computeFrameStats()
        if (fps > 0) {
            synchronized(fpsHistory) {
                if (fpsHistory.size >= 36) fpsHistory.removeFirst()
                fpsHistory.addLast(fps)
            }
        }

        val memInfo = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memInfo)
        val totalMb = max(1L, memInfo.totalMem / (1024L * 1024L))
        val availMb = (memInfo.availMem / (1024L * 1024L)).coerceAtLeast(0L)
        val usedMb = (totalMb - availMb).coerceAtLeast(0L)
        val ramPct = ((usedMb * 100f) / totalMb).roundToInt().coerceIn(0, 100)

        val cpuLoad = readCpuLoadPercent()
        val (curMhz, maxMhz) = readCpuFrequenciesMhz()
        val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)

        val batteryIntent = runCatching {
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull()
        val bLevel = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val bScale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val batteryPct = if (bLevel >= 0 && bScale > 0) (bLevel * 100 / bScale).coerceIn(0, 100) else 100
        val tempTenths = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        val batteryTempC = tempTenths / 10f
        val voltageMv = batteryIntent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL

        val (thermalLabel, thermalLvl) = readThermalStatus(batteryTempC)
        val (activeHz, supportedRates) = readDisplayRates()

        val connected = isNetworkAvailable()
        val now = SystemClock.elapsedRealtime()
        if (connected && now - lastPingProbeMs > 4000L) {
            lastPingProbeMs = now
            cachedPingMs = probeLatencyMs()
        } else if (!connected) {
            cachedPingMs = null
        }

        val historySnapshot = synchronized(fpsHistory) { fpsHistory.toList() }

        SystemTelemetry(
            fps = fps,
            fpsAvg = fpsAvg,
            fpsOnePercentLow = fpsLow,
            frameTimeMs = frameMs,
            fpsHistory = historySnapshot,
            ramUsedMb = usedMb,
            ramTotalMb = totalMb,
            ramAvailableMb = availMb,
            ramPercent = ramPct,
            isLowMemory = memInfo.lowMemory,
            cpuLoadPercent = cpuLoad,
            cpuFreqMhz = curMhz,
            cpuMaxFreqMhz = maxMhz,
            cpuCores = cores,
            batteryLevel = batteryPct,
            batteryTempC = batteryTempC,
            batteryVoltageMv = voltageMv,
            isCharging = isCharging,
            thermalStatusLabel = thermalLabel,
            thermalLevel = thermalLvl,
            refreshRateHz = activeHz,
            supportedRefreshRates = supportedRates,
            pingMs = cachedPingMs,
            isNetworkConnected = connected,
            dndGranted = dndGranted,
            dndActive = dndActive,
            usageAccessGranted = usageAccessGranted,
            overlayPermissionGranted = overlayPermissionGranted,
            overlayServiceRunning = overlayServiceRunning,
            barragePermissionGranted = barragePermissionGranted,
            deviceModel = "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}",
            androidVersion = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown",
            socInfo = readSocInfo(),
            platformBoard = readSystemProp("ro.board.platform").ifBlank { Build.HARDWARE },
            screenDensityDpi = context.resources.displayMetrics.densityDpi
        )
    }

    suspend fun performMemoryBoost(candidatePackages: List<String>): BoostResult =
        withContext(Dispatchers.IO) {
            val before = ActivityManager.MemoryInfo()
            activityManager.getMemoryInfo(before)
            val beforePct = (((before.totalMem - before.availMem) * 100f) / max(1L, before.totalMem))
                .roundToInt().coerceIn(0, 100)

            var signaled = 0
            val ownPackage = context.packageName
            val running = runCatching { activityManager.runningAppProcesses }.getOrNull().orEmpty()
            val targetSet = buildSet {
                addAll(candidatePackages)
                running.forEach { proc ->
                    if (proc.importance >= ActivityManager.RunningAppProcessInfo.IMPORTANCE_BACKGROUND) {
                        addAll(proc.pkgList)
                    }
                }
            }
            targetSet.forEach { pkg ->
                if (pkg != ownPackage) {
                    runCatching {
                        activityManager.killBackgroundProcesses(pkg)
                        signaled++
                    }
                }
            }

            System.gc()
            kotlinx.coroutines.delay(250L)

            val after = ActivityManager.MemoryInfo()
            activityManager.getMemoryInfo(after)
            val afterPct = (((after.totalMem - after.availMem) * 100f) / max(1L, after.totalMem))
                .roundToInt().coerceIn(0, 100)
            val freedMb = ((after.availMem - before.availMem) / (1024L * 1024L)).coerceAtLeast(0L)

            BoostResult(
                freedMb = freedMb,
                processesSignaled = signaled,
                ramBeforePercent = beforePct,
                ramAfterPercent = afterPct
            )
        }

    private fun computeFrameStats(): FrameStats {
        val snapshot = synchronized(frameDeltasNs) { frameDeltasNs.toList() }
        if (snapshot.isEmpty()) {
            val fallbackHz = readDisplayRates().first.roundToInt().coerceAtLeast(60)
            return FrameStats(fallbackHz, fallbackHz, fallbackHz, 1000f / fallbackHz)
        }
        val latestMs = snapshot.last() / 1_000_000f
        val instFps = (1000f / max(1f, latestMs)).roundToInt().coerceIn(1, 240)
        val avgMs = snapshot.average().toFloat() / 1_000_000f
        val avgFps = (1000f / max(1f, avgMs)).roundToInt().coerceIn(1, 240)
        val sortedSlowest = snapshot.sortedDescending()
        val lowIndex = (sortedSlowest.size * 0.05).toInt().coerceIn(0, sortedSlowest.lastIndex)
        val lowMs = sortedSlowest[lowIndex] / 1_000_000f
        val onePercentLow = (1000f / max(1f, lowMs)).roundToInt().coerceIn(1, avgFps)
        return FrameStats(instFps, avgFps, onePercentLow, avgMs)
    }

    private fun readCpuLoadPercent(): Int {
        // Attempt /proc/stat first (works on API < 26 and some OEM devices)
        runCatching {
            val line = File("/proc/stat").bufferedReader().use { it.readLine() }
            if (line != null && line.startsWith("cpu ")) {
                val tokens = line.trim().split(Regex("\\s+")).drop(1).mapNotNull { it.toLongOrNull() }
                if (tokens.size >= 4) {
                    val idle = tokens[3] + tokens.getOrElse(4) { 0L }
                    val total = tokens.sum()
                    val dTotal = total - lastCpuTotal
                    val dIdle = idle - lastCpuIdle
                    lastCpuTotal = total
                    lastCpuIdle = idle
                    if (dTotal > 0L) {
                        return (((dTotal - dIdle) * 100f) / dTotal).roundToInt().coerceIn(2, 100)
                    }
                }
            }
        }
        // Fallback: our own process CPU usage normalized by available cores
        val nowCpu = Process.getElapsedCpuTime()
        val nowWall = SystemClock.elapsedRealtime()
        val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
        val dCpu = (nowCpu - lastProcCpuMs).coerceAtLeast(0L)
        val dWall = (nowWall - lastProcWallMs).coerceAtLeast(1L)
        lastProcCpuMs = nowCpu
        lastProcWallMs = nowWall
        return ((dCpu * 100f) / (dWall * cores)).roundToInt().coerceIn(1, 100)
    }

    private fun readCpuFrequenciesMhz(): Pair<Int, Int> {
        val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
        var maxCurKhz = 0L
        var maxCapKhz = 0L
        for (core in 0 until cores) {
            runCatching {
                val cur = File("/sys/devices/system/cpu/cpu$core/cpufreq/scaling_cur_freq")
                    .readText().trim().toLongOrNull() ?: 0L
                if (cur > maxCurKhz) maxCurKhz = cur
            }
            runCatching {
                val max = File("/sys/devices/system/cpu/cpu$core/cpufreq/cpuinfo_max_freq")
                    .readText().trim().toLongOrNull() ?: 0L
                if (max > maxCapKhz) maxCapKhz = max
            }
        }
        return (maxCurKhz / 1000L).toInt() to (maxCapKhz / 1000L).toInt()
    }

    private fun readThermalStatus(batteryTempC: Float): Pair<String, Int> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            return when (powerManager.currentThermalStatus) {
                PowerManager.THERMAL_STATUS_NONE -> "Nominal" to 0
                PowerManager.THERMAL_STATUS_LIGHT -> "Light" to 1
                PowerManager.THERMAL_STATUS_MODERATE -> "Warm" to 2
                PowerManager.THERMAL_STATUS_SEVERE -> "Hot" to 3
                PowerManager.THERMAL_STATUS_CRITICAL -> "Critical" to 4
                PowerManager.THERMAL_STATUS_EMERGENCY,
                PowerManager.THERMAL_STATUS_SHUTDOWN -> "Throttle" to 5
                else -> "Nominal" to 0
            }
        }
        return when {
            batteryTempC >= 45f -> "Hot" to 3
            batteryTempC >= 40f -> "Warm" to 2
            batteryTempC >= 36f -> "Light" to 1
            else -> "Nominal" to 0
        }
    }

    private fun readDisplayRates(): Pair<Float, List<Int>> {
        val display: Display? = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)
        val activeHz = display?.refreshRate ?: 60f
        val modes = display?.supportedModes
            ?.map { it.refreshRate.roundToInt() }
            ?.distinct()
            ?.sorted()
            ?.ifEmpty { listOf(activeHz.roundToInt()) }
            ?: listOf(activeHz.roundToInt())
        return activeHz to modes
    }

    private fun isNetworkAvailable(): Boolean {
        val network = connectivityManager.activeNetwork ?: return false
        val caps = connectivityManager.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun probeLatencyMs(): Int? {
        return runCatching {
            val start = SystemClock.elapsedRealtime()
            Socket().use { socket ->
                socket.connect(InetSocketAddress("1.1.1.1", 53), 1200)
            }
            (SystemClock.elapsedRealtime() - start).toInt().coerceIn(1, 999)
        }.getOrNull()
    }

    private fun readSocInfo(): String {
        val socFromApi = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            listOf(Build.SOC_MANUFACTURER, Build.SOC_MODEL)
                .filter { it.isNotBlank() && !it.equals("unknown", ignoreCase = true) }
                .joinToString(" ")
        } else {
            ""
        }
        if (socFromApi.isNotBlank()) return socFromApi

        val propSoc = readSystemProp("ro.soc.model")
        val propMfg = readSystemProp("ro.soc.manufacturer")
        val combined = listOf(propMfg, propSoc).filter { it.isNotBlank() }.joinToString(" ")
        if (combined.isNotBlank()) return combined

        return readSystemProp("ro.hardware").ifBlank { Build.HARDWARE }
    }

    private fun readSystemProp(key: String): String {
        return runCatching {
            val clazz = Class.forName("android.os.SystemProperties")
            val method = clazz.getMethod("get", String::class.java, String::class.java)
            (method.invoke(null, key, "") as? String)?.trim().orEmpty()
        }.getOrDefault("")
    }

    private data class FrameStats(
        val instFps: Int,
        val avgFps: Int,
        val lowFps: Int,
        val avgFrameMs: Float
    )
}

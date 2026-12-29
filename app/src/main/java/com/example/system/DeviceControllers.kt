package com.example.system

import android.app.AppOpsManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import android.provider.Settings
import android.app.usage.UsageStatsManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

class DndController(private val context: Context) {

    private val notificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    fun isAccessGranted(): Boolean = notificationManager.isNotificationPolicyAccessGranted

    fun isDndActive(): Boolean {
        return runCatching {
            notificationManager.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL
        }.getOrDefault(false)
    }

    fun setDndEnabled(enabled: Boolean, mode: DndMode): Boolean {
        if (!isAccessGranted()) return false
        val filter = if (!enabled) {
            NotificationManager.INTERRUPTION_FILTER_ALL
        } else {
            when (mode) {
                DndMode.PRIORITY -> NotificationManager.INTERRUPTION_FILTER_PRIORITY
                DndMode.ALARMS -> NotificationManager.INTERRUPTION_FILTER_ALARMS
                DndMode.TOTAL_SILENCE -> NotificationManager.INTERRUPTION_FILTER_NONE
            }
        }
        return runCatching {
            notificationManager.setInterruptionFilter(filter)
            true
        }.getOrDefault(false)
    }

    fun openDndAccessSettings() {
        val intent = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }
}

class InstalledAppScanner(private val context: Context) {

    private val packageManager: PackageManager = context.packageManager

    fun isUsageAccessGranted(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun openUsageAccessSettings() {
        val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    suspend fun scanLaunchableApps(): List<InstalledAppInfo> = withContext(Dispatchers.IO) {
        val launcherIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val usageMap = readUsageStatsMap()
        val ownPackage = context.packageName
        val resolveInfos = runCatching {
            packageManager.queryIntentActivities(launcherIntent, 0)
        }.getOrDefault(emptyList())

        resolveInfos
            .distinctBy { it.activityInfo.packageName }
            .filter { it.activityInfo.packageName != ownPackage }
            .mapNotNull { info ->
                val pkg = info.activityInfo.packageName
                val appInfo = info.activityInfo.applicationInfo
                val label = runCatching { info.loadLabel(packageManager).toString() }.getOrDefault(pkg)
                val icon = runCatching { info.loadIcon(packageManager) }.getOrNull()
                val isGame = isGameApp(appInfo, pkg)
                InstalledAppInfo(
                    packageName = pkg,
                    label = label,
                    isDetectedGame = isGame,
                    icon = icon,
                    systemUsageMs = usageMap[pkg] ?: 0L
                )
            }
            .sortedWith(
                compareByDescending<InstalledAppInfo> { it.isDetectedGame }
                    .thenBy { it.label.lowercase() }
            )
    }

    fun readUsageStatsMap(): Map<String, Long> {
        if (!isUsageAccessGranted()) return emptyMap()
        val usageStatsManager = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val end = System.currentTimeMillis()
        val start = end - TimeUnit.DAYS.toMillis(30)
        return runCatching {
            val list = usageStatsManager.queryUsageStats(UsageStatsManager.INTERVAL_MONTHLY, start, end)
            list.groupBy { it.packageName }
                .mapValues { (_, stats) -> stats.sumOf { it.totalTimeInForeground } }
        }.getOrDefault(emptyMap())
    }

    fun launchPackage(packageName: String): Boolean {
        val intent = packageManager.getLaunchIntentForPackage(packageName) ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    @Suppress("DEPRECATION")
    private fun isGameApp(appInfo: ApplicationInfo, packageName: String): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && appInfo.category == ApplicationInfo.CATEGORY_GAME) {
            return true
        }
        if ((appInfo.flags and ApplicationInfo.FLAG_IS_GAME) != 0) {
            return true
        }
        val lower = packageName.lowercase()
        val gameHints = listOf(
            "game", "pubg", "callofduty", "fortnite", "roblox", "minecraft",
            "genshin", "brawlstars", "clash", "amongus", "asphalt", "valorant",
            "apex", "freefire", "mobilelegends", "hearthstone", "pokemon", "supercell"
        )
        return gameHints.any { lower.contains(it) }
    }
}

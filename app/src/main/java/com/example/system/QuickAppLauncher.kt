package com.example.system

import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.os.Build
import kotlin.math.roundToInt

enum class PopupWindowSize(val code: Int, val label: String, val widthRatio: Float, val heightRatio: Float) {
    SMALL(0, "SMALL", 0.56f, 0.58f),
    MEDIUM(1, "MED", 0.68f, 0.72f),
    TALL(2, "TALL", 0.54f, 0.86f);

    companion object {
        fun fromCode(code: Int): PopupWindowSize = entries.firstOrNull { it.code == code } ?: MEDIUM
    }
}

data class QuickAppEntry(
    val packageName: String,
    val label: String,
    val icon: Drawable?,
    val isPinned: Boolean
)

object QuickAppLauncher {

    private val priorityTokens = listOf(
        "whatsapp",
        "discord",
        "telegram",
        "messenger",
        "orca",
        "wechat",
        "chrome",
        "browser",
        "youtube",
        "spotify",
        "messaging",
        "mms",
        "calculator",
        "notes",
        "keep",
        "twitch",
        "reddit",
        "settings"
    )

    fun loadQuickLaunchApps(
        context: Context,
        excludePackages: Set<String>,
        pinnedPackages: Set<String>,
        maxCount: Int = 24
    ): List<QuickAppEntry> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolved = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(intent, 0)
            }
        }.getOrDefault(emptyList())

        val seen = mutableSetOf<String>()
        val entries = mutableListOf<QuickAppEntry>()
        for (ri in resolved) {
            val pkg = ri.activityInfo?.packageName ?: continue
            if (pkg in excludePackages || !seen.add(pkg)) continue
            val label = runCatching { ri.loadLabel(pm).toString() }.getOrDefault(pkg)
            val icon = runCatching { ri.loadIcon(pm) }.getOrNull()
            entries.add(
                QuickAppEntry(
                    packageName = pkg,
                    label = label.ifBlank { pkg.substringAfterLast('.') },
                    icon = icon,
                    isPinned = pkg in pinnedPackages
                )
            )
        }

        return entries
            .sortedWith(
                compareByDescending<QuickAppEntry> { it.isPinned }
                    .thenBy { priorityRank(it.packageName, it.label) }
                    .thenBy { it.label.lowercase() }
            )
            .take(maxCount)
    }

    private fun priorityRank(pkg: String, label: String): Int {
        val haystack = "${pkg.lowercase()} ${label.lowercase()}"
        val idx = priorityTokens.indexOfFirst { token -> haystack.contains(token) }
        return if (idx >= 0) idx else priorityTokens.size + 1
    }

    fun calculatePopupBounds(context: Context, size: PopupWindowSize): Rect {
        val dm = context.resources.displayMetrics
        val screenW = dm.widthPixels.coerceAtLeast(480)
        val screenH = dm.heightPixels.coerceAtLeast(480)
        val isLandscape = screenW > screenH

        val wRatio = if (isLandscape) (size.widthRatio * 0.78f).coerceIn(0.36f, 0.72f) else size.widthRatio
        val hRatio = if (isLandscape) (size.heightRatio * 1.05f).coerceIn(0.55f, 0.90f) else size.heightRatio

        val w = (screenW * wRatio).roundToInt().coerceAtLeast(320)
        val h = (screenH * hRatio).roundToInt().coerceAtLeast(380)
        val left = ((screenW - w) / 2f).roundToInt().coerceAtLeast(0)
        val top = ((screenH - h) / 2f).roundToInt().coerceAtLeast(0)
        return Rect(left, top, (left + w).coerceAtMost(screenW), (top + h).coerceAtMost(screenH))
    }

    /**
     * Launches another installed app using Android's multi-window / freeform launch bounds API.
     * On devices with Freeform / Pop-up View enabled (or Developer Options -> Enable freeform windows),
     * Android opens the app in a small floating window right over the running game.
     */
    fun launchInSmallWindow(
        context: Context,
        packageName: String,
        size: PopupWindowSize = PopupWindowSize.MEDIUM,
        preferAdjacentSplit: Boolean = false
    ): Boolean {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
        launchIntent.addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_MULTIPLE_TASK or
                if (preferAdjacentSplit) Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT else 0
        )

        val options = ActivityOptions.makeBasic()
        if (!preferAdjacentSplit) {
            options.launchBounds = calculatePopupBounds(context, size)
        }
        // Best-effort freeform windowing mode hint via public safe bundle check only?
        // Using launchBounds + public multi-window flags keeps Play Policy compliance clean.
        return runCatching {
            context.startActivity(launchIntent, options.toBundle())
            true
        }.getOrElse {
            runCatching {
                context.startActivity(launchIntent)
                true
            }.getOrDefault(false)
        }
    }

    fun parsePinnedCsv(csv: String): Set<String> {
        if (csv.isBlank()) return emptySet()
        return csv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
    }

    fun toPinnedCsv(set: Set<String>): String = set.joinToString(",")
}

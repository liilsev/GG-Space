package com.example.ui

import com.example.R
import com.example.system.BoostProfile
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun formatPlaytime(durationMs: Long): String {
    if (durationMs <= 0L) return "0m"
    val totalMinutes = durationMs / 60_000L
    val hours = totalMinutes / 60L
    val minutes = totalMinutes % 60L
    return when {
        hours > 0 && minutes > 0 -> "${hours}h ${minutes}m"
        hours > 0 -> "${hours}h"
        totalMinutes > 0 -> "${totalMinutes}m"
        else -> "${(durationMs / 1000L).coerceAtLeast(1L)}s"
    }
}

fun formatRelativeTime(timestampMs: Long): String {
    if (timestampMs <= 0L) return "Never"
    val diff = (System.currentTimeMillis() - timestampMs).coerceAtLeast(0L)
    val minutes = diff / 60_000L
    val hours = minutes / 60L
    val days = hours / 24L
    return when {
        minutes < 1 -> "Just now"
        minutes < 60 -> "${minutes}m ago"
        hours < 24 -> "${hours}h ago"
        days < 7 -> "${days}d ago"
        else -> SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(timestampMs))
    }
}

fun formatShortClock(timestampMs: Long): String {
    if (timestampMs <= 0L) return "--:--"
    return SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(timestampMs))
}

fun parseBoostProfile(raw: String): BoostProfile {
    return runCatching { BoostProfile.valueOf(raw) }.getOrDefault(BoostProfile.BALANCED)
}

fun coverArtDrawableRes(coverKey: String): Int? = when (coverKey) {
    "sci_fi" -> R.drawable.img_game_sci_fi_1798467628979
    "tactical" -> R.drawable.img_game_tactical_1798467631611
    "fantasy" -> R.drawable.img_game_fantasy_1798467632124
    else -> null
}

fun coverArtLabel(coverKey: String): String = when (coverKey) {
    "sci_fi" -> "Cyber Racer"
    "tactical" -> "Tactical Grid"
    "fantasy" -> "Crystal Keep"
    else -> "App Icon"
}

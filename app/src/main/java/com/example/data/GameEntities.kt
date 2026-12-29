package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "game_profiles")
data class GameProfileEntity(
    @PrimaryKey val packageName: String,
    val displayName: String,
    val genreTag: String = "Game",
    val coverArtKey: String = "app_icon", // "app_icon", "sci_fi", "tactical", "fantasy"
    val sortOrder: Int = 0,
    val isPinned: Boolean = false,
    val boostProfile: String = "BALANCED", // "ECO", "BALANCED", "TURBO"
    val targetFps: Int = 60,
    val autoDnd: Boolean = true,
    val touchSensitivity: Float = 1.15f,
    val swipeResponsiveness: Float = 1.1f,
    val edgeGuardDp: Int = 12,
    val pointerAcceleration: Float = 0.25f,
    val aimDeadzone: Float = 0.04f,
    val keepScreenOn: Boolean = true,
    val brightnessLockPct: Int = 0, // 0 = auto/unchanged, 20..100
    val trackedPlaytimeMs: Long = 0L,
    val lastLaunchedAt: Long = 0L,
    val launchCount: Int = 0,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "game_sessions")
data class GameSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val packageName: String,
    val gameName: String,
    val startedAt: Long,
    val endedAt: Long,
    val durationMs: Long,
    val avgFpsSnapshot: Int,
    val boostProfile: String
)

@Entity(tableName = "game_macros")
data class MacroEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val category: String = "Combo", // "Combo", "Rapid Tap", "Swipe", "Custom"
    val stepsEncoded: String,
    val repeatCount: Int = 1, // 0 = infinite loop
    val speedMultiplier: Float = 1.0f,
    val isFavorite: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val lastRunAt: Long = 0L
)

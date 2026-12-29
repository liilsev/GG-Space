package com.example.data

import com.example.system.BarrageNotificationBus
import com.example.system.BoostResult
import com.example.system.DndController
import com.example.system.DndMode
import com.example.system.HardwareTelemetryEngine
import com.example.system.InstalledAppInfo
import com.example.system.InstalledAppScanner
import com.example.system.SystemTelemetry
import kotlinx.coroutines.flow.Flow

class GameRepository(
    private val gameDao: GameDao,
    private val preferences: ApexPreferences,
    val telemetryEngine: HardwareTelemetryEngine,
    val appScanner: InstalledAppScanner,
    val dndController: DndController
) {
    val profilesFlow: Flow<List<GameProfileEntity>> = gameDao.observeAllProfiles()
    val recentSessionsFlow: Flow<List<GameSessionEntity>> = gameDao.observeRecentSessions()
    val macrosFlow: Flow<List<MacroEntity>> = gameDao.observeAllMacros()
    val settingsFlow: Flow<ApexSettings> = preferences.settingsFlow

    suspend fun getAllProfilesSnapshot(): List<GameProfileEntity> = gameDao.getAllProfilesSnapshot()

    suspend fun upsertProfile(profile: GameProfileEntity) = gameDao.upsertProfile(profile)

    suspend fun updateProfile(profile: GameProfileEntity) = gameDao.updateProfile(profile)

    suspend fun updateProfiles(profiles: List<GameProfileEntity>) = gameDao.updateProfiles(profiles)

    suspend fun insertProfilesIgnore(profiles: List<GameProfileEntity>) = gameDao.insertProfilesIgnore(profiles)

    suspend fun deleteProfile(packageName: String) = gameDao.deleteProfile(packageName)

    suspend fun recordSession(session: GameSessionEntity) = gameDao.insertSession(session)

    suspend fun clearSessions() = gameDao.clearSessions()

    suspend fun upsertMacro(macro: MacroEntity): Long = gameDao.upsertMacro(macro)

    suspend fun deleteMacro(id: Long) = gameDao.deleteMacro(id)

    suspend fun markMacroRun(id: Long) = gameDao.markMacroRun(id, System.currentTimeMillis())

    suspend fun updateSettings(block: (ApexSettings) -> ApexSettings) = preferences.update(block)

    suspend fun scanInstalledApps(): List<InstalledAppInfo> = appScanner.scanLaunchableApps()

    suspend fun sampleTelemetry(context: android.content.Context): SystemTelemetry {
        return telemetryEngine.sample(
            dndGranted = dndController.isAccessGranted(),
            dndActive = dndController.isDndActive(),
            usageAccessGranted = appScanner.isUsageAccessGranted(),
            overlayPermissionGranted = com.example.system.FloatingHudService.canDrawOverlays(context),
            overlayServiceRunning = com.example.system.FloatingHudService.isRunning.value,
            barragePermissionGranted = BarrageNotificationBus.isListenerEnabled(context)
        )
    }

    suspend fun runBoost(candidatePackages: List<String>): BoostResult {
        val result = telemetryEngine.performMemoryBoost(candidatePackages)
        preferences.update {
            it.copy(
                boostCount = it.boostCount + 1,
                lastBoostFreedMb = result.freedMb,
                lastBoostTimeMs = result.timestampMs
            )
        }
        return result
    }

    fun toggleDnd(enable: Boolean, mode: DndMode): Boolean {
        return dndController.setDndEnabled(enable, mode)
    }

    fun launchApp(packageName: String): Boolean = appScanner.launchPackage(packageName)
}

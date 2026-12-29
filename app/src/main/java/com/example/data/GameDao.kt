package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface GameDao {
    @Query("SELECT * FROM game_profiles ORDER BY isPinned DESC, sortOrder ASC, addedAt ASC")
    fun observeAllProfiles(): Flow<List<GameProfileEntity>>

    @Query("SELECT * FROM game_profiles")
    suspend fun getAllProfilesSnapshot(): List<GameProfileEntity>

    @Query("SELECT * FROM game_profiles WHERE packageName = :packageName LIMIT 1")
    suspend fun getProfile(packageName: String): GameProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: GameProfileEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertProfilesIgnore(profiles: List<GameProfileEntity>)

    @Update
    suspend fun updateProfile(profile: GameProfileEntity)

    @Update
    suspend fun updateProfiles(profiles: List<GameProfileEntity>)

    @Query("DELETE FROM game_profiles WHERE packageName = :packageName")
    suspend fun deleteProfile(packageName: String)

    @Query("SELECT * FROM game_sessions ORDER BY startedAt DESC LIMIT 25")
    fun observeRecentSessions(): Flow<List<GameSessionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: GameSessionEntity)

    @Query("DELETE FROM game_sessions")
    suspend fun clearSessions()

    @Query("SELECT * FROM game_macros ORDER BY isFavorite DESC, createdAt DESC")
    fun observeAllMacros(): Flow<List<MacroEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMacro(macro: MacroEntity): Long

    @Query("DELETE FROM game_macros WHERE id = :id")
    suspend fun deleteMacro(id: Long)

    @Query("UPDATE game_macros SET lastRunAt = :timestamp WHERE id = :id")
    suspend fun markMacroRun(id: Long, timestamp: Long)
}

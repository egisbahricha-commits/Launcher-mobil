package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface MusicDao {

    @Query("SELECT * FROM MusicPreferences WHERE id = 1")
    fun observePreferences(): Flow<MusicPreferencesEntity?>

    @Query("SELECT * FROM MusicPreferences WHERE id = 1")
    suspend fun getPreferencesOnce(): MusicPreferencesEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPreferences(preferences: MusicPreferencesEntity)

    @Query("SELECT * FROM VoiceMemory ORDER BY updatedAtEpochMs DESC")
    fun observeVoiceMemories(): Flow<List<VoiceMemoryEntity>>

    @Query("SELECT * FROM VoiceMemory ORDER BY updatedAtEpochMs DESC")
    suspend fun getVoiceMemoriesOnce(): List<VoiceMemoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVoiceMemory(memory: VoiceMemoryEntity)

    @Query("DELETE FROM VoiceMemory WHERE memoryKey = :key")
    suspend fun deleteVoiceMemoryByKey(key: String)

    @Query("DELETE FROM VoiceMemory")
    suspend fun clearVoiceMemories()

    @Query("SELECT * FROM ListeningHistory ORDER BY playedAtEpochMs DESC LIMIT 100")
    fun observeListeningHistory(): Flow<List<ListeningHistoryEntity>>

    @Query("SELECT * FROM ListeningHistory ORDER BY playedAtEpochMs DESC LIMIT 100")
    suspend fun getListeningHistoryOnce(): List<ListeningHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertListeningHistory(entry: ListeningHistoryEntity): Long

    @Query("DELETE FROM ListeningHistory")
    suspend fun clearListeningHistory()

    @Query("SELECT * FROM GenrePreferences ORDER BY affinityScore DESC")
    fun observeGenrePreferences(): Flow<List<GenrePreferencesEntity>>

    @Query("SELECT * FROM GenrePreferences")
    suspend fun getGenrePreferencesOnce(): List<GenrePreferencesEntity>

    @Query("SELECT * FROM GenrePreferences WHERE id = :id")
    suspend fun getGenrePreferenceById(id: String): GenrePreferencesEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGenrePreference(entity: GenrePreferencesEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGenrePreferences(entities: List<GenrePreferencesEntity>)

    @Query("DELETE FROM GenrePreferences")
    suspend fun clearGenrePreferences()

    @Query("SELECT * FROM MoodPreferences ORDER BY affinityScore DESC")
    fun observeMoodPreferences(): Flow<List<MoodPreferencesEntity>>

    @Query("SELECT * FROM MoodPreferences")
    suspend fun getMoodPreferencesOnce(): List<MoodPreferencesEntity>

    @Query("SELECT * FROM MoodPreferences WHERE id = :id")
    suspend fun getMoodPreferenceById(id: String): MoodPreferencesEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMoodPreference(entity: MoodPreferencesEntity)

    @Query("DELETE FROM MoodPreferences")
    suspend fun clearMoodPreferences()

    @Query("SELECT * FROM TimePreferences")
    fun observeTimePreferences(): Flow<List<TimePreferencesEntity>>

    @Query("SELECT * FROM TimePreferences")
    suspend fun getTimePreferencesOnce(): List<TimePreferencesEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTimePreference(entity: TimePreferencesEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTimePreferences(entities: List<TimePreferencesEntity>)

    @Query("SELECT * FROM PlaylistPreferences ORDER BY isFavorite DESC, playCount DESC")
    fun observePlaylistPreferences(): Flow<List<PlaylistPreferencesEntity>>

    @Query("SELECT * FROM PlaylistPreferences ORDER BY isFavorite DESC, playCount DESC")
    suspend fun getPlaylistPreferencesOnce(): List<PlaylistPreferencesEntity>

    @Query("SELECT * FROM PlaylistPreferences WHERE id = :id")
    suspend fun getPlaylistById(id: String): PlaylistPreferencesEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlaylistPreference(entity: PlaylistPreferencesEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlaylistPreferences(entities: List<PlaylistPreferencesEntity>)

    @Query("DELETE FROM PlaylistPreferences")
    suspend fun clearPlaylistPreferences()
}

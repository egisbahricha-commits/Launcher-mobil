package com.example.engine

import com.example.data.local.GenrePreferencesEntity
import com.example.data.local.ListeningHistoryEntity
import com.example.data.local.MoodPreferencesEntity
import com.example.data.local.MusicDao
import com.example.data.local.MusicPreferencesEntity
import com.example.data.local.PlaylistPreferencesEntity
import com.example.data.local.TimePreferencesEntity
import com.example.data.local.VoiceMemoryEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class UserPreferenceEngine(
    private val dao: MusicDao,
    private val timeEngine: TimeEngine
) {
    val preferencesFlow: Flow<MusicPreferencesEntity> = dao.observePreferences().map {
        it ?: MusicPreferencesEntity()
    }
    val voiceMemoriesFlow: Flow<List<VoiceMemoryEntity>> = dao.observeVoiceMemories()
    val listeningHistoryFlow: Flow<List<ListeningHistoryEntity>> = dao.observeListeningHistory()
    val genrePreferencesFlow: Flow<List<GenrePreferencesEntity>> = dao.observeGenrePreferences()
    val moodPreferencesFlow: Flow<List<MoodPreferencesEntity>> = dao.observeMoodPreferences()
    val timePreferencesFlow: Flow<List<TimePreferencesEntity>> = dao.observeTimePreferences()
    val playlistPreferencesFlow: Flow<List<PlaylistPreferencesEntity>> = dao.observePlaylistPreferences()

    suspend fun ensureInitialized() {
        if (dao.getPreferencesOnce() == null) {
            dao.upsertPreferences(MusicPreferencesEntity())
        }
        if (dao.getTimePreferencesOnce().isEmpty()) {
            dao.upsertTimePreferences(timeEngine.defaultTimePreferenceEntities())
        }
        if (dao.getPlaylistPreferencesOnce().isEmpty()) {
            dao.upsertPlaylistPreferences(defaultStarterPlaylists())
        }
    }

    suspend fun recordPlayback(
        trackTitle: String,
        artist: String,
        genre: String,
        mood: MoodCategory,
        timePeriod: TimePeriod,
        weather: WeatherCondition,
        providerId: String,
        playlistId: String? = null
    ) {
        dao.insertListeningHistory(
            ListeningHistoryEntity(
                trackTitle = trackTitle.ifBlank { "Pemutaran $genre" },
                artist = artist.ifBlank { providerId },
                genre = genre,
                mood = mood.id,
                timeSlot = timePeriod.id,
                weatherCondition = weather.id,
                providerId = providerId,
                wasSkipped = false
            )
        )

        val prefs = dao.getPreferencesOnce() ?: MusicPreferencesEntity()
        if (!prefs.learningEnabled) return

        // Reinforce genre for this time slot
        val genreKey = genreKey(genre, timePeriod)
        val existingGenre = dao.getGenrePreferenceById(genreKey)
        val newScore = ((existingGenre?.affinityScore ?: 50.0) + 12.0).coerceAtMost(200.0)
        dao.upsertGenrePreference(
            GenrePreferencesEntity(
                id = genreKey,
                genre = genre,
                timeSlot = timePeriod.id,
                affinityScore = newScore,
                playCount = (existingGenre?.playCount ?: 0) + 1,
                skipCount = existingGenre?.skipCount ?: 0,
                lastSelectedEpochMs = System.currentTimeMillis()
            )
        )

        // Reinforce mood -> genre link
        val moodKey = moodKey(mood, genre)
        val existingMood = dao.getMoodPreferenceById(moodKey)
        dao.upsertMoodPreference(
            MoodPreferencesEntity(
                id = moodKey,
                mood = mood.id,
                preferredGenre = genre,
                affinityScore = ((existingMood?.affinityScore ?: 50.0) + 10.0).coerceAtMost(200.0),
                selectionCount = (existingMood?.selectionCount ?: 0) + 1,
                lastSelectedEpochMs = System.currentTimeMillis()
            )
        )

        if (playlistId != null) {
            val playlist = dao.getPlaylistById(playlistId)
            if (playlist != null) {
                dao.upsertPlaylistPreference(
                    playlist.copy(
                        playCount = playlist.playCount + 1,
                        lastPlayedEpochMs = System.currentTimeMillis()
                    )
                )
            }
        }
    }

    suspend fun recordSkip(
        trackTitle: String,
        artist: String,
        genre: String,
        mood: MoodCategory,
        timePeriod: TimePeriod,
        weather: WeatherCondition,
        providerId: String
    ) {
        dao.insertListeningHistory(
            ListeningHistoryEntity(
                trackTitle = trackTitle.ifBlank { "Lagu Dilewati ($genre)" },
                artist = artist.ifBlank { providerId },
                genre = genre,
                mood = mood.id,
                timeSlot = timePeriod.id,
                weatherCondition = weather.id,
                providerId = providerId,
                wasSkipped = true
            )
        )

        val prefs = dao.getPreferencesOnce() ?: MusicPreferencesEntity()
        if (!prefs.learningEnabled) return

        val genreKey = genreKey(genre, timePeriod)
        val existing = dao.getGenrePreferenceById(genreKey)
        val penalizedScore = ((existing?.affinityScore ?: 50.0) - 8.0).coerceAtLeast(5.0)
        dao.upsertGenrePreference(
            GenrePreferencesEntity(
                id = genreKey,
                genre = genre,
                timeSlot = timePeriod.id,
                affinityScore = penalizedScore,
                playCount = existing?.playCount ?: 0,
                skipCount = (existing?.skipCount ?: 0) + 1,
                lastSelectedEpochMs = System.currentTimeMillis()
            )
        )
    }

    suspend fun recordGenreSelection(genre: String, timePeriod: TimePeriod) {
        val prefs = dao.getPreferencesOnce() ?: MusicPreferencesEntity()
        if (!prefs.learningEnabled) return
        val key = genreKey(genre, timePeriod)
        val existing = dao.getGenrePreferenceById(key)
        dao.upsertGenrePreference(
            GenrePreferencesEntity(
                id = key,
                genre = genre,
                timeSlot = timePeriod.id,
                affinityScore = ((existing?.affinityScore ?: 50.0) + 15.0).coerceAtMost(200.0),
                playCount = (existing?.playCount ?: 0) + 1,
                skipCount = existing?.skipCount ?: 0,
                lastSelectedEpochMs = System.currentTimeMillis()
            )
        )
    }

    suspend fun updateTimeGenres(period: TimePeriod, genresCsv: String) {
        val cleaned = genresCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.joinToString(", ")
        if (cleaned.isBlank()) return
        dao.upsertTimePreference(
            TimePreferencesEntity(
                timeSlot = period.id,
                startHour = period.startHour,
                endHour = period.endHour,
                configuredGenresCsv = cleaned,
                autoPlayEnabled = true
            )
        )
    }

    suspend fun togglePlaylistFavorite(playlistId: String) {
        val existing = dao.getPlaylistById(playlistId) ?: return
        dao.upsertPlaylistPreference(existing.copy(isFavorite = !existing.isFavorite))
    }

    suspend fun addCustomPlaylist(
        title: String,
        providerId: String,
        deepLinkUri: String,
        genre: String,
        mood: MoodCategory
    ) {
        val id = "pl_${System.currentTimeMillis()}"
        dao.upsertPlaylistPreference(
            PlaylistPreferencesEntity(
                id = id,
                title = title.trim(),
                providerId = providerId,
                deepLinkUri = deepLinkUri.trim(),
                genre = genre.trim(),
                mood = mood.id,
                playCount = 0,
                isFavorite = true
            )
        )
    }

    suspend fun updatePreferences(transform: (MusicPreferencesEntity) -> MusicPreferencesEntity) {
        val current = dao.getPreferencesOnce() ?: MusicPreferencesEntity()
        dao.upsertPreferences(transform(current).copy(updatedAtEpochMs = System.currentTimeMillis()))
    }

    suspend fun saveVoiceMemory(key: String, label: String, value: String) {
        val cleanKey = key.trim().lowercase().take(64)
        val cleanValue = value.trim().take(120)
        if (cleanKey.isBlank() || cleanValue.isBlank()) return
        dao.upsertVoiceMemory(
            VoiceMemoryEntity(
                memoryKey = cleanKey,
                memoryLabel = label.trim().ifBlank { cleanKey }.take(80),
                memoryValue = cleanValue,
                updatedAtEpochMs = System.currentTimeMillis()
            )
        )
    }

    suspend fun getVoiceMemoriesOnce(): List<VoiceMemoryEntity> = dao.getVoiceMemoriesOnce()

    suspend fun deleteVoiceMemory(key: String) {
        dao.deleteVoiceMemoryByKey(key)
    }

    suspend fun clearHistory() {
        dao.clearListeningHistory()
    }

    suspend fun resetAllPreferences() {
        dao.clearListeningHistory()
        dao.clearGenrePreferences()
        dao.clearMoodPreferences()
        dao.clearPlaylistPreferences()
        dao.clearVoiceMemories()
        dao.upsertPreferences(MusicPreferencesEntity())
        dao.upsertTimePreferences(timeEngine.defaultTimePreferenceEntities())
        dao.upsertPlaylistPreferences(defaultStarterPlaylists())
    }

    private fun genreKey(genre: String, period: TimePeriod): String =
        "${period.id}_${genre.trim().lowercase().replace(" ", "_")}"

    private fun moodKey(mood: MoodCategory, genre: String): String =
        "${mood.id}_${genre.trim().lowercase().replace(" ", "_")}"

    private fun defaultStarterPlaylists(): List<PlaylistPreferencesEntity> = listOf(
        PlaylistPreferencesEntity(
            id = "pl_morning_acoustic",
            title = "Morning Acoustic Drive",
            providerId = "yt_music_morphe",
            deepLinkUri = "https://music.youtube.com/search?q=morning+acoustic+drive",
            genre = "Acoustic",
            mood = MoodCategory.HAPPY.id,
            isFavorite = true
        ),
        PlaylistPreferencesEntity(
            id = "pl_rainy_chill",
            title = "Rainy Afternoon Chill Acoustic",
            providerId = "yt_music_morphe",
            deepLinkUri = "https://music.youtube.com/search?q=chill+acoustic+rainy+day",
            genre = "Chill Acoustic",
            mood = MoodCategory.RAINY_DAY.id,
            isFavorite = true
        ),
        PlaylistPreferencesEntity(
            id = "pl_road_trip_id",
            title = "Road Trip Hits Indonesia",
            providerId = "spotify",
            deepLinkUri = "spotify:search:road%20trip%20indonesia%20pop",
            genre = "Pop",
            mood = MoodCategory.ROAD_TRIP.id,
            isFavorite = false
        ),
        PlaylistPreferencesEntity(
            id = "pl_night_lofi",
            title = "Late Night Lo-Fi Cruise",
            providerId = "yt_music_morphe",
            deepLinkUri = "https://music.youtube.com/search?q=late+night+lofi+drive",
            genre = "Lo-fi",
            mood = MoodCategory.NIGHT_DRIVE.id,
            isFavorite = false
        ),
        PlaylistPreferencesEntity(
            id = "pl_evening_jazz",
            title = "Evening Smooth Jazz & Instrumental",
            providerId = "spotify",
            deepLinkUri = "spotify:search:evening%20smooth%20jazz%20instrumental",
            genre = "Jazz",
            mood = MoodCategory.RELAXING.id,
            isFavorite = false
        )
    )
}

package com.example

import com.example.data.local.GenrePreferencesEntity
import com.example.data.local.ListeningHistoryEntity
import com.example.data.local.MoodPreferencesEntity
import com.example.data.local.MusicDao
import com.example.data.local.MusicPreferencesEntity
import com.example.data.local.PlaylistPreferencesEntity
import com.example.data.local.TimePreferencesEntity
import com.example.data.local.VoiceMemoryEntity
import com.example.engine.MoodCategory
import com.example.engine.MoodEngine
import com.example.engine.MusicDecisionEngine
import com.example.engine.TimeEngine
import com.example.engine.TimePeriod
import com.example.engine.UserPreferenceEngine
import com.example.engine.WeatherCondition
import com.example.engine.WeatherState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

private class InMemoryMusicDao : MusicDao {
    private val prefsFlow = MutableStateFlow<MusicPreferencesEntity?>(null)
    private val voiceMemoryFlow = MutableStateFlow<List<VoiceMemoryEntity>>(emptyList())
    private val historyFlow = MutableStateFlow<List<ListeningHistoryEntity>>(emptyList())
    private val genresFlow = MutableStateFlow<List<GenrePreferencesEntity>>(emptyList())
    private val moodsFlow = MutableStateFlow<List<MoodPreferencesEntity>>(emptyList())
    private val timesFlow = MutableStateFlow<List<TimePreferencesEntity>>(emptyList())
    private val playlistsFlow = MutableStateFlow<List<PlaylistPreferencesEntity>>(emptyList())
    private var nextHistoryId = 1L

    override fun observePreferences(): Flow<MusicPreferencesEntity?> = prefsFlow
    override suspend fun getPreferencesOnce(): MusicPreferencesEntity? = prefsFlow.value
    override suspend fun upsertPreferences(preferences: MusicPreferencesEntity) {
        prefsFlow.value = preferences
    }

    override fun observeVoiceMemories(): Flow<List<VoiceMemoryEntity>> = voiceMemoryFlow
    override suspend fun getVoiceMemoriesOnce(): List<VoiceMemoryEntity> = voiceMemoryFlow.value
    override suspend fun upsertVoiceMemory(memory: VoiceMemoryEntity) {
        voiceMemoryFlow.value = listOf(memory) + voiceMemoryFlow.value.filterNot { it.memoryKey == memory.memoryKey }
    }
    override suspend fun deleteVoiceMemoryByKey(key: String) {
        voiceMemoryFlow.value = voiceMemoryFlow.value.filterNot { it.memoryKey == key }
    }
    override suspend fun clearVoiceMemories() {
        voiceMemoryFlow.value = emptyList()
    }

    override fun observeListeningHistory(): Flow<List<ListeningHistoryEntity>> = historyFlow
    override suspend fun getListeningHistoryOnce(): List<ListeningHistoryEntity> = historyFlow.value
    override suspend fun insertListeningHistory(entry: ListeningHistoryEntity): Long {
        val withId = entry.copy(id = nextHistoryId++)
        historyFlow.value = listOf(withId) + historyFlow.value
        return withId.id
    }
    override suspend fun clearListeningHistory() {
        historyFlow.value = emptyList()
    }

    override fun observeGenrePreferences(): Flow<List<GenrePreferencesEntity>> = genresFlow
    override suspend fun getGenrePreferencesOnce(): List<GenrePreferencesEntity> = genresFlow.value
    override suspend fun getGenrePreferenceById(id: String): GenrePreferencesEntity? =
        genresFlow.value.firstOrNull { it.id == id }
    override suspend fun upsertGenrePreference(entity: GenrePreferencesEntity) {
        genresFlow.value = (genresFlow.value.filterNot { it.id == entity.id } + entity)
            .sortedByDescending { it.affinityScore }
    }
    override suspend fun upsertGenrePreferences(entities: List<GenrePreferencesEntity>) {
        entities.forEach { upsertGenrePreference(it) }
    }
    override suspend fun clearGenrePreferences() {
        genresFlow.value = emptyList()
    }

    override fun observeMoodPreferences(): Flow<List<MoodPreferencesEntity>> = moodsFlow
    override suspend fun getMoodPreferencesOnce(): List<MoodPreferencesEntity> = moodsFlow.value
    override suspend fun getMoodPreferenceById(id: String): MoodPreferencesEntity? =
        moodsFlow.value.firstOrNull { it.id == id }
    override suspend fun upsertMoodPreference(entity: MoodPreferencesEntity) {
        moodsFlow.value = (moodsFlow.value.filterNot { it.id == entity.id } + entity)
            .sortedByDescending { it.affinityScore }
    }
    override suspend fun clearMoodPreferences() {
        moodsFlow.value = emptyList()
    }

    override fun observeTimePreferences(): Flow<List<TimePreferencesEntity>> = timesFlow
    override suspend fun getTimePreferencesOnce(): List<TimePreferencesEntity> = timesFlow.value
    override suspend fun upsertTimePreference(entity: TimePreferencesEntity) {
        timesFlow.value = timesFlow.value.filterNot { it.timeSlot == entity.timeSlot } + entity
    }
    override suspend fun upsertTimePreferences(entities: List<TimePreferencesEntity>) {
        entities.forEach { upsertTimePreference(it) }
    }

    override fun observePlaylistPreferences(): Flow<List<PlaylistPreferencesEntity>> = playlistsFlow
    override suspend fun getPlaylistPreferencesOnce(): List<PlaylistPreferencesEntity> = playlistsFlow.value
    override suspend fun getPlaylistById(id: String): PlaylistPreferencesEntity? =
        playlistsFlow.value.firstOrNull { it.id == id }
    override suspend fun upsertPlaylistPreference(entity: PlaylistPreferencesEntity) {
        playlistsFlow.value = playlistsFlow.value.filterNot { it.id == entity.id } + entity
    }
    override suspend fun upsertPlaylistPreferences(entities: List<PlaylistPreferencesEntity>) {
        entities.forEach { upsertPlaylistPreference(it) }
    }
    override suspend fun clearPlaylistPreferences() {
        playlistsFlow.value = emptyList()
    }
}

class MonyetPreferenceLearningUnitTest {

    private lateinit var dao: InMemoryMusicDao
    private lateinit var timeEngine: TimeEngine
    private lateinit var moodEngine: MoodEngine
    private lateinit var preferenceEngine: UserPreferenceEngine
    private lateinit var decisionEngine: MusicDecisionEngine

    @Before
    fun setup() {
        dao = InMemoryMusicDao()
        timeEngine = TimeEngine()
        moodEngine = MoodEngine()
        preferenceEngine = UserPreferenceEngine(dao, timeEngine)
        decisionEngine = MusicDecisionEngine(timeEngine, moodEngine)
    }

    @Test
    fun `preference learning increases affinity on play and decreases on skip`() = runBlocking {
        preferenceEngine.ensureInitialized()

        preferenceEngine.recordPlayback(
            trackTitle = "Senja Akustik",
            artist = "Indie ID",
            genre = "Acoustic",
            mood = MoodCategory.RELAXING,
            timePeriod = TimePeriod.MORNING,
            weather = WeatherCondition.CLEAR,
            providerId = "yt_music_morphe"
        )
        val afterPlay = dao.getGenrePreferenceById("MORNING_acoustic")!!
        assertEquals(62.0, afterPlay.affinityScore, 0.1)
        assertEquals(1, afterPlay.playCount)

        preferenceEngine.recordSkip(
            trackTitle = "Senja Akustik",
            artist = "Indie ID",
            genre = "Acoustic",
            mood = MoodCategory.RELAXING,
            timePeriod = TimePeriod.MORNING,
            weather = WeatherCondition.CLEAR,
            providerId = "yt_music_morphe"
        )
        val afterSkip = dao.getGenrePreferenceById("MORNING_acoustic")!!
        assertEquals(54.0, afterSkip.affinityScore, 0.1)
        assertEquals(1, afterSkip.skipCount)
    }

    @Test
    fun `disabling learning prevents new genre score mutations`() = runBlocking {
        preferenceEngine.ensureInitialized()
        preferenceEngine.updatePreferences { it.copy(learningEnabled = false) }

        preferenceEngine.recordGenreSelection("Jazz", TimePeriod.EVENING)
        val jazz = dao.getGenrePreferenceById("EVENING_jazz")
        assertNull(jazz)
    }

    @Test
    fun `bluetooth auto playback defaults enabled and decision engine respects weights`() = runBlocking {
        preferenceEngine.ensureInitialized()
        val prefs = dao.getPreferencesOnce()!!
        assertTrue(prefs.autoMusicEnabled)
        assertTrue(prefs.bluetoothAutoPlay)
        assertTrue(prefs.weatherRecEnabled)
        assertTrue(prefs.learningEnabled)

        // Boost Acoustic on Morning and verify DecisionEngine ranks it high
        preferenceEngine.recordGenreSelection("Acoustic", TimePeriod.MORNING)
        preferenceEngine.recordGenreSelection("Acoustic", TimePeriod.MORNING)

        val rec = decisionEngine.decide(
            preferences = prefs,
            currentHour = 8,
            weather = WeatherState(condition = WeatherCondition.CLEAR),
            explicitMood = null,
            genrePrefs = dao.getGenrePreferencesOnce(),
            moodPrefs = dao.getMoodPreferencesOnce(),
            timePrefs = dao.getTimePreferencesOnce(),
            playlists = dao.getPlaylistPreferencesOnce(),
            history = dao.getListeningHistoryOnce(),
            providerDisplayName = "YouTube Music Morphe"
        )
        assertTrue(rec.candidateScores.any { it.genre == "Acoustic" })
        assertTrue(rec.explanation.isNotBlank())
    }
}

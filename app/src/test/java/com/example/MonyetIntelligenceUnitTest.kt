package com.example

import com.example.ai.CommandRegistry
import com.example.data.local.GenrePreferencesEntity
import com.example.data.local.MusicPreferencesEntity
import com.example.engine.MoodCategory
import com.example.engine.MoodEngine
import com.example.engine.MusicDecisionEngine
import com.example.engine.TimeEngine
import com.example.engine.TimePeriod
import com.example.engine.VoiceCommandType
import com.example.engine.WeatherClassifier
import com.example.engine.WeatherCondition
import com.example.engine.WeatherState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MonyetIntelligenceUnitTest {

    private val timeEngine = TimeEngine()
    private val moodEngine = MoodEngine()
    private val decisionEngine = MusicDecisionEngine(timeEngine, moodEngine)
    private val commandRegistry = CommandRegistry(moodEngine)

    @Test
    fun `time classification maps all 24 hours accurately`() {
        assertEquals(TimePeriod.MORNING, timeEngine.classifyHour(5))
        assertEquals(TimePeriod.MORNING, timeEngine.classifyHour(9))
        assertEquals(TimePeriod.DAYTIME, timeEngine.classifyHour(10))
        assertEquals(TimePeriod.DAYTIME, timeEngine.classifyHour(14))
        assertEquals(TimePeriod.AFTERNOON, timeEngine.classifyHour(15))
        assertEquals(TimePeriod.AFTERNOON, timeEngine.classifyHour(17))
        assertEquals(TimePeriod.EVENING, timeEngine.classifyHour(18))
        assertEquals(TimePeriod.EVENING, timeEngine.classifyHour(21))
        assertEquals(TimePeriod.LATE_NIGHT, timeEngine.classifyHour(22))
        assertEquals(TimePeriod.LATE_NIGHT, timeEngine.classifyHour(4))
    }

    @Test
    fun `weather classification maps official WMO codes accurately`() {
        assertEquals(WeatherCondition.CLEAR, WeatherClassifier.classifyWmoCode(0))
        assertEquals(WeatherCondition.PARTLY_CLOUDY, WeatherClassifier.classifyWmoCode(2))
        assertEquals(WeatherCondition.OVERCAST, WeatherClassifier.classifyWmoCode(3))
        assertEquals(WeatherCondition.RAINY, WeatherClassifier.classifyWmoCode(61))
        assertEquals(WeatherCondition.RAINY, WeatherClassifier.classifyWmoCode(95))
        assertEquals(WeatherCondition.UNKNOWN, WeatherClassifier.classifyWmoCode(null))
    }

    @Test
    fun `decision engine recommends Chill Acoustic for rainy afternoon and Happy Pop for clear morning`() {
        val prefs = MusicPreferencesEntity()
        val timePrefs = timeEngine.defaultTimePreferenceEntities()

        val rainyAfternoon = decisionEngine.decide(
            preferences = prefs,
            currentHour = 16,
            weather = WeatherState(condition = WeatherCondition.RAINY),
            explicitMood = null,
            genrePrefs = emptyList(),
            moodPrefs = emptyList(),
            timePrefs = timePrefs,
            playlists = emptyList(),
            history = emptyList(),
            providerDisplayName = "YouTube Music Morphe"
        )
        assertEquals(TimePeriod.AFTERNOON, rainyAfternoon.timePeriod)
        assertEquals(WeatherCondition.RAINY, rainyAfternoon.weatherCondition)
        assertEquals("Chill Acoustic", rainyAfternoon.recommendedGenre)

        val clearMorning = decisionEngine.decide(
            preferences = prefs,
            currentHour = 8,
            weather = WeatherState(condition = WeatherCondition.CLEAR),
            explicitMood = null,
            genrePrefs = emptyList(),
            moodPrefs = emptyList(),
            timePrefs = timePrefs,
            playlists = emptyList(),
            history = emptyList(),
            providerDisplayName = "YouTube Music Morphe"
        )
        assertEquals(TimePeriod.MORNING, clearMorning.timePeriod)
        assertTrue(clearMorning.recommendedGenre in listOf("Happy Pop", "Pop", "Happy"))
    }

    @Test
    fun `explicit user mood overrides automatic recommendation priority`() {
        val prefs = MusicPreferencesEntity()
        val timePrefs = timeEngine.defaultTimePreferenceEntities()
        val learnedMorningAcoustic = listOf(
            GenrePreferencesEntity(
                id = "MORNING_acoustic",
                genre = "Acoustic",
                timeSlot = TimePeriod.MORNING.id,
                affinityScore = 150.0,
                playCount = 10
            )
        )

        val rec = decisionEngine.decide(
            preferences = prefs,
            currentHour = 8,
            weather = WeatherState(condition = WeatherCondition.CLEAR),
            explicitMood = MoodCategory.ENERGETIC,
            genrePrefs = learnedMorningAcoustic,
            moodPrefs = emptyList(),
            timePrefs = timePrefs,
            playlists = emptyList(),
            history = emptyList(),
            providerDisplayName = "Spotify"
        )
        assertTrue(rec.isMoodExplicit)
        assertEquals(MoodCategory.ENERGETIC, rec.selectedMood)
        assertTrue(rec.recommendedGenre in MoodCategory.ENERGETIC.linkedGenres)
    }

    @Test
    fun `indonesian voice command parsing and command registry validation`() {
        val relaxCmd = commandRegistry.parseOffline("Hey Monyet, aku ingin musik santai")
        assertEquals(VoiceCommandType.SET_MOOD, relaxCmd.type)
        assertEquals(MoodCategory.RELAXING, relaxCmd.detectedMood)
        assertTrue(relaxCmd.isValidated)

        val comboCmd = commandRegistry.parseOffline("Pagi ini hujan, putarkan musik yang cocok")
        assertEquals(TimePeriod.MORNING, comboCmd.detectedTimePeriod)
        assertEquals(WeatherCondition.RAINY, comboCmd.detectedWeather)

        val stopAutoCmd = commandRegistry.parseOffline("Hey Monyet, jangan ganti lagu otomatis")
        assertEquals(VoiceCommandType.DISABLE_AUTO_SWITCH, stopAutoCmd.type)
        assertFalse(commandRegistry.containsWakeWord("putar musik santai"))
        assertTrue(commandRegistry.containsWakeWord("Hey Monyet, putar musik santai"))
    }
}

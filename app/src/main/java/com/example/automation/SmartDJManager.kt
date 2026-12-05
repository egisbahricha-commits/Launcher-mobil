package com.example.automation

import com.example.data.local.AutomationDao
import com.example.data.local.GenrePreferencesEntity
import com.example.data.local.JourneyMusicProfileEntity
import com.example.data.local.ListeningHistoryEntity
import com.example.data.local.MoodPreferencesEntity
import com.example.data.local.MusicPreferencesEntity
import com.example.data.local.PlaylistPreferencesEntity
import com.example.data.local.TimePreferencesEntity
import com.example.engine.MoodCategory
import com.example.engine.MusicDecisionEngine
import com.example.engine.SmartDjRecommendation
import com.example.engine.WeatherState

data class SmartDjV5Plan(
    val recommendation: SmartDjRecommendation,
    val appliedMode: SmartCarMode,
    val tripProfile: JourneyMusicProfileEntity,
    val targetMediaVolumePercent: Int,
    val shouldSuppressSwitchWhilePlaying: Boolean
)

/**
 * Smart DJ V5 coordinator uniting V2 MusicDecisionEngine with V5 SmartCarMode
 * and JourneyMusicProfiles while safeguarding active playback against unpermitted cuts.
 */
class SmartDJManager(
    private val decisionEngine: MusicDecisionEngine
) {
    fun defaultJourneyMusicProfiles(): List<JourneyMusicProfileEntity> {
        return JourneyTripType.entries.map { trip ->
            JourneyMusicProfileEntity(
                tripType = trip.id,
                displayName = trip.displayName,
                preferredMoodId = trip.defaultMood.id,
                preferredGenre = trip.defaultGenre,
                preferredProviderId = "yt_music_morphe",
                targetMediaVolumePercent = trip.targetVolumePercent,
                description = trip.description
            )
        }
    }

    suspend fun ensureSeeded(dao: AutomationDao): List<JourneyMusicProfileEntity> {
        val existing = dao.getJourneyMusicProfilesOnce()
        val existingIds = existing.map { it.tripType }.toSet()
        val missing = defaultJourneyMusicProfiles().filter { it.tripType !in existingIds }
        if (missing.isNotEmpty()) {
            dao.upsertJourneyMusicProfiles(missing)
            return dao.getJourneyMusicProfilesOnce()
        }
        return existing
    }

    fun tripTypeForMode(mode: SmartCarMode): JourneyTripType = when (mode) {
        SmartCarMode.LONG_JOURNEY -> JourneyTripType.LONG_TRIP
        SmartCarMode.NIGHT_DRIVE -> JourneyTripType.NIGHT_TRIP
        SmartCarMode.RAINY_DRIVE -> JourneyTripType.RAINY_TRIP
        SmartCarMode.RELAX_DRIVE -> JourneyTripType.RELAX_TRIP
        SmartCarMode.DAILY_DRIVE,
        SmartCarMode.FOCUS_DRIVE,
        SmartCarMode.PARKING_MODE -> JourneyTripType.SHORT_TRIP
    }

    fun buildSmartDjV5Plan(
        activeMode: SmartCarMode,
        tripType: JourneyTripType,
        tripProfiles: List<JourneyMusicProfileEntity>,
        preferences: MusicPreferencesEntity,
        currentHour: Int,
        weather: WeatherState,
        genrePrefs: List<GenrePreferencesEntity>,
        moodPrefs: List<MoodPreferencesEntity>,
        timePrefs: List<TimePreferencesEntity>,
        playlists: List<PlaylistPreferencesEntity>,
        history: List<ListeningHistoryEntity>,
        providerDisplayName: String,
        isCurrentlyPlaying: Boolean,
        fromAutoTrigger: Boolean
    ): SmartDjV5Plan {
        val tripProfile = tripProfiles.firstOrNull { it.tripType == tripType.id }
            ?: defaultJourneyMusicProfiles().first { it.tripType == tripType.id }

        val explicitMood = MoodCategory.fromId(preferences.selectedMoodOverride)
            ?: MoodCategory.fromId(tripProfile.preferredMoodId)
            ?: activeMode.defaultMood

        val effectivePrefs = preferences.copy(
            selectedMoodOverride = explicitMood.id,
            defaultProviderId = preferences.defaultProviderId.ifBlank { tripProfile.preferredProviderId }
        )

        val baseRec = decisionEngine.decide(
            preferences = effectivePrefs,
            currentHour = currentHour,
            weather = weather,
            explicitMood = explicitMood,
            genrePrefs = genrePrefs,
            moodPrefs = moodPrefs,
            timePrefs = timePrefs,
            playlists = playlists,
            history = history,
            providerDisplayName = providerDisplayName
        )

        val suppressed = fromAutoTrigger && isCurrentlyPlaying && !preferences.allowAutoPlaylistSwitch

        return SmartDjV5Plan(
            recommendation = baseRec.copy(
                explanation = "${baseRec.explanation} • Profil ${tripProfile.displayName} (${activeMode.displayName})."
            ),
            appliedMode = activeMode,
            tripProfile = tripProfile,
            targetMediaVolumePercent = tripProfile.targetMediaVolumePercent,
            shouldSuppressSwitchWhilePlaying = suppressed
        )
    }
}

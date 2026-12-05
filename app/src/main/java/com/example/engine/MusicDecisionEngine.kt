package com.example.engine

import com.example.data.local.GenrePreferencesEntity
import com.example.data.local.ListeningHistoryEntity
import com.example.data.local.MoodPreferencesEntity
import com.example.data.local.MusicPreferencesEntity
import com.example.data.local.PlaylistPreferencesEntity
import com.example.data.local.TimePreferencesEntity

class MusicDecisionEngine(
    private val timeEngine: TimeEngine,
    private val moodEngine: MoodEngine
) {

    fun decide(
        preferences: MusicPreferencesEntity,
        currentHour: Int,
        weather: WeatherState,
        explicitMood: MoodCategory?,
        genrePrefs: List<GenrePreferencesEntity>,
        moodPrefs: List<MoodPreferencesEntity>,
        timePrefs: List<TimePreferencesEntity>,
        playlists: List<PlaylistPreferencesEntity>,
        history: List<ListeningHistoryEntity>,
        providerDisplayName: String
    ): SmartDjRecommendation {
        val period = timeEngine.classifyHour(currentHour)
        val effectiveWeather = if (preferences.weatherRecEnabled) weather.condition else WeatherCondition.UNKNOWN
        val effectiveMood = explicitMood ?: moodEngine.inferContextDefaultMood(period, effectiveWeather)
        val isMoodExplicit = explicitMood != null

        val timeGenres = if (preferences.timeRecEnabled) {
            timeEngine.getGenresForPeriod(period, timePrefs)
        } else {
            emptyList()
        }
        val weatherGenres = if (preferences.weatherRecEnabled) {
            effectiveWeather.recommendedGenres
        } else {
            emptyList()
        }
        val moodGenres = effectiveMood.linkedGenres

        // Collect all candidate genres from active sources
        val candidates = linkedSetOf<String>().apply {
            addAll(moodGenres)
            addAll(timeGenres)
            addAll(weatherGenres)
            if (preferences.personalizationEnabled) {
                genrePrefs.filter { it.timeSlot == period.id }.forEach { add(it.genre) }
            }
            if (isEmpty()) {
                addAll(period.defaultGenres)
            }
        }

        // Normalize weights cleanly
        val rawPrefW = if (preferences.personalizationEnabled) preferences.weightPreference else 0
        val rawMoodW = if (isMoodExplicit) maxOf(preferences.weightMood, 45) else preferences.weightMood
        val rawTimeW = if (preferences.timeRecEnabled) preferences.weightTime else 0
        val rawWeatherW = if (preferences.weatherRecEnabled && effectiveWeather != WeatherCondition.UNKNOWN) {
            preferences.weightWeather
        } else {
            0
        }
        val weightSum = (rawPrefW + rawMoodW + rawTimeW + rawWeatherW).coerceAtLeast(1).toDouble()

        val wPref = rawPrefW / weightSum
        val wMood = rawMoodW / weightSum
        val wTime = rawTimeW / weightSum
        val wWeather = rawWeatherW / weightSum

        val scored = candidates.map { genre ->
            val prefNorm = computePreferenceNormalized(genre, period, effectiveMood, genrePrefs, moodPrefs, history)
            val moodNorm = computeListMatchScore(genre, moodGenres)
            val timeNorm = computeListMatchScore(genre, timeGenres)
            val weatherNorm = computeListMatchScore(genre, weatherGenres)

            // Combo boost for iconic weather + time pairings (e.g., Hujan + Sore = Chill Acoustic)
            val comboBonus = computeContextComboBonus(genre, period, effectiveWeather)

            val prefComp = prefNorm * wPref
            val moodComp = moodNorm * wMood
            val timeComp = timeNorm * wTime
            val weatherComp = weatherNorm * wWeather
            val total = (prefComp + moodComp + timeComp + weatherComp + comboBonus).coerceIn(0.0, 1.2)

            GenreCandidateScore(
                genre = genre,
                totalScore = total,
                preferenceComponent = prefComp,
                moodComponent = moodComp,
                timeComponent = timeComp,
                weatherComponent = weatherComp
            )
        }.sortedByDescending { it.totalScore }

        val topGenre = scored.firstOrNull()?.genre ?: "Chill Acoustic"

        // Pick best matching playlist (prefer favorite & matching genre/mood & preferred provider)
        val bestPlaylist = playlists
            .sortedWith(
                compareByDescending<PlaylistPreferencesEntity> {
                    it.genre.equals(topGenre, ignoreCase = true)
                }.thenByDescending {
                    it.mood == effectiveMood.id
                }.thenByDescending {
                    it.providerId == preferences.defaultProviderId
                }.thenByDescending {
                    it.isFavorite
                }.thenByDescending {
                    it.playCount
                }
            )
            .firstOrNull()

        val explanation = buildExplanation(
            period = period,
            weather = effectiveWeather,
            mood = effectiveMood,
            isMoodExplicit = isMoodExplicit,
            topGenre = topGenre,
            topScore = scored.firstOrNull(),
            personalizationEnabled = preferences.personalizationEnabled
        )

        return SmartDjRecommendation(
            timePeriod = period,
            weatherCondition = effectiveWeather,
            selectedMood = effectiveMood,
            isMoodExplicit = isMoodExplicit,
            recommendedGenre = topGenre,
            candidateScores = scored.take(5),
            targetPlaylistTitle = bestPlaylist?.title,
            targetPlaylistUri = bestPlaylist?.deepLinkUri,
            providerId = preferences.defaultProviderId,
            providerDisplayName = providerDisplayName,
            explanation = explanation
        )
    }

    private fun computePreferenceNormalized(
        genre: String,
        period: TimePeriod,
        mood: MoodCategory,
        genrePrefs: List<GenrePreferencesEntity>,
        moodPrefs: List<MoodPreferencesEntity>,
        history: List<ListeningHistoryEntity>
    ): Double {
        val matchingGenrePref = genrePrefs.firstOrNull {
            it.genre.equals(genre, ignoreCase = true) && it.timeSlot == period.id
        } ?: genrePrefs.firstOrNull { it.genre.equals(genre, ignoreCase = true) }

        val baseAffinity = matchingGenrePref?.affinityScore ?: 50.0
        val moodAffinity = moodPrefs.firstOrNull {
            it.mood == mood.id && it.preferredGenre.equals(genre, ignoreCase = true)
        }?.affinityScore ?: 50.0

        val recentPlays = history.take(20).count { it.genre.equals(genre, ignoreCase = true) && !it.wasSkipped }
        val recentSkips = history.take(20).count { it.genre.equals(genre, ignoreCase = true) && it.wasSkipped }

        val combined = (baseAffinity * 0.65 + moodAffinity * 0.35 + (recentPlays * 8.0) - (recentSkips * 10.0))
        return (combined / 120.0).coerceIn(0.0, 1.0)
    }

    private fun computeListMatchScore(genre: String, targets: List<String>): Double {
        if (targets.isEmpty()) return 0.0
        val exactIndex = targets.indexOfFirst { it.equals(genre, ignoreCase = true) }
        if (exactIndex >= 0) {
            return (1.0 - (exactIndex * 0.12)).coerceAtLeast(0.5)
        }
        val partial = targets.any {
            it.contains(genre, ignoreCase = true) || genre.contains(it, ignoreCase = true)
        }
        return if (partial) 0.65 else 0.0
    }

    private fun computeContextComboBonus(
        genre: String,
        period: TimePeriod,
        weather: WeatherCondition
    ): Double {
        return when {
            weather == WeatherCondition.RAINY && period == TimePeriod.AFTERNOON &&
                genre.equals("Chill Acoustic", ignoreCase = true) -> 0.12
            weather == WeatherCondition.CLEAR && period == TimePeriod.MORNING &&
                (genre.equals("Happy Pop", ignoreCase = true) || genre.equals("Pop", ignoreCase = true)) -> 0.10
            weather == WeatherCondition.OVERCAST && (period == TimePeriod.EVENING || period == TimePeriod.LATE_NIGHT) &&
                genre.equals("Instrumental", ignoreCase = true) -> 0.10
            else -> 0.0
        }
    }

    private fun buildExplanation(
        period: TimePeriod,
        weather: WeatherCondition,
        mood: MoodCategory,
        isMoodExplicit: Boolean,
        topGenre: String,
        topScore: GenreCandidateScore?,
        personalizationEnabled: Boolean
    ): String {
        val parts = mutableListOf<String>()
        if (isMoodExplicit) {
            parts.add("Anda meminta suasana ${mood.indonesianLabel}")
        }
        parts.add("sekarang waktu ${period.indonesianLabel.lowercase()}")
        if (weather != WeatherCondition.UNKNOWN) {
            parts.add("cuaca ${weather.indonesianLabel.lowercase()}")
        }
        if (personalizationEnabled && (topScore?.preferenceComponent ?: 0.0) >= 0.18) {
            parts.add("Anda sering memilih musik ${topGenre.lowercase()}")
        }
        val joined = when (parts.size) {
            0 -> "konteks lokal saat ini"
            1 -> parts[0]
            else -> parts.dropLast(1).joinToString(", ") + ", dan " + parts.last()
        }
        return "Musik $topGenre direkomendasikan karena $joined."
    }
}

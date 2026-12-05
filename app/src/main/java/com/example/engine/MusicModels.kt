package com.example.engine

enum class TimePeriod(
    val id: String,
    val englishTitle: String,
    val indonesianLabel: String,
    val greeting: String,
    val startHour: Int,
    val endHour: Int,
    val defaultGenres: List<String>
) {
    MORNING(
        id = "MORNING",
        englishTitle = "Good Morning",
        indonesianLabel = "Pagi",
        greeting = "Selamat Pagi",
        startHour = 5,
        endHour = 10,
        defaultGenres = listOf("Pop", "Acoustic", "Happy", "Motivational")
    ),
    DAYTIME(
        id = "DAYTIME",
        englishTitle = "Good Daytime",
        indonesianLabel = "Siang",
        greeting = "Selamat Siang",
        startHour = 10,
        endHour = 15,
        defaultGenres = listOf("Pop", "Upbeat", "Electronic", "Favorite Songs")
    ),
    AFTERNOON(
        id = "AFTERNOON",
        englishTitle = "Good Afternoon",
        indonesianLabel = "Sore",
        greeting = "Selamat Sore",
        startHour = 15,
        endHour = 18,
        defaultGenres = listOf("Indie", "Chill", "Acoustic", "Nostalgic")
    ),
    EVENING(
        id = "EVENING",
        englishTitle = "Good Evening",
        indonesianLabel = "Malam",
        greeting = "Selamat Malam",
        startHour = 18,
        endHour = 22,
        defaultGenres = listOf("Relaxing", "Slow Pop", "Jazz", "Instrumental")
    ),
    LATE_NIGHT(
        id = "LATE_NIGHT",
        englishTitle = "Late Night",
        indonesianLabel = "Larut Malam",
        greeting = "Selamat Malam",
        startHour = 22,
        endHour = 5,
        defaultGenres = listOf("Lo-fi", "Ambient", "Jazz", "Night Drive")
    );

    companion object {
        fun fromId(raw: String?): TimePeriod =
            entries.firstOrNull { it.id.equals(raw, ignoreCase = true) } ?: MORNING
    }
}

enum class WeatherCondition(
    val id: String,
    val englishLabel: String,
    val indonesianLabel: String,
    val suggestedMood: MoodCategory,
    val recommendedGenres: List<String>
) {
    CLEAR(
        id = "CLEAR",
        englishLabel = "Clear",
        indonesianLabel = "Cerah",
        suggestedMood = MoodCategory.HAPPY,
        recommendedGenres = listOf("Happy Pop", "Upbeat", "Pop", "Road Trip")
    ),
    PARTLY_CLOUDY(
        id = "PARTLY_CLOUDY",
        englishLabel = "Cloudy",
        indonesianLabel = "Berawan",
        suggestedMood = MoodCategory.RELAXING,
        recommendedGenres = listOf("Indie", "Slow Pop", "Chill", "Acoustic")
    ),
    OVERCAST(
        id = "OVERCAST",
        englishLabel = "Overcast",
        indonesianLabel = "Mendung",
        suggestedMood = MoodCategory.FOCUS,
        recommendedGenres = listOf("Instrumental", "Jazz", "Lo-fi", "Ambient")
    ),
    RAINY(
        id = "RAINY",
        englishLabel = "Rainy",
        indonesianLabel = "Hujan",
        suggestedMood = MoodCategory.RAINY_DAY,
        recommendedGenres = listOf("Chill Acoustic", "Acoustic", "Lo-fi", "Jazz", "Relaxing")
    ),
    UNKNOWN(
        id = "UNKNOWN",
        englishLabel = "Offline / Unknown",
        indonesianLabel = "Tidak Diketahui",
        suggestedMood = MoodCategory.RELAXING,
        recommendedGenres = emptyList()
    );

    companion object {
        fun fromId(raw: String?): WeatherCondition =
            entries.firstOrNull { it.id.equals(raw, ignoreCase = true) } ?: UNKNOWN
    }
}

enum class MoodCategory(
    val id: String,
    val displayName: String,
    val indonesianLabel: String,
    val linkedGenres: List<String>
) {
    HAPPY("HAPPY", "Happy", "Ceria", listOf("Happy", "Pop", "Happy Pop", "Upbeat")),
    RELAXING("RELAXING", "Relaxing", "Santai", listOf("Relaxing", "Chill", "Chill Acoustic", "Slow Pop", "Lo-fi")),
    ENERGETIC("ENERGETIC", "Energetic", "Berenergi", listOf("Upbeat", "Electronic", "Motivational", "Pop")),
    ROMANTIC("ROMANTIC", "Romantic", "Romantis", listOf("Slow Pop", "Acoustic", "Jazz")),
    NOSTALGIC("NOSTALGIC", "Nostalgic", "Nostalgia", listOf("Nostalgic", "Indie", "Slow Pop", "Acoustic")),
    FOCUS("FOCUS", "Focus", "Fokus", listOf("Instrumental", "Lo-fi", "Ambient", "Jazz")),
    RAINY_DAY("RAINY_DAY", "Rainy Day", "Hari Hujan", listOf("Chill Acoustic", "Acoustic", "Jazz", "Lo-fi")),
    ROAD_TRIP("ROAD_TRIP", "Road Trip", "Perjalanan Jauh", listOf("Pop", "Upbeat", "Indie", "Happy Pop", "Road Trip")),
    NIGHT_DRIVE("NIGHT_DRIVE", "Night Drive", "Berkendara Malam", listOf("Night Drive", "Lo-fi", "Ambient", "Electronic")),
    ACOUSTIC("ACOUSTIC", "Acoustic", "Akustik", listOf("Acoustic", "Chill Acoustic", "Indie")),
    INSTRUMENTAL("INSTRUMENTAL", "Instrumental", "Instrumental", listOf("Instrumental", "Jazz", "Ambient", "Lo-fi"));

    companion object {
        fun fromId(raw: String?): MoodCategory? =
            entries.firstOrNull {
                it.id.equals(raw, ignoreCase = true) ||
                    it.displayName.equals(raw, ignoreCase = true) ||
                    it.indonesianLabel.equals(raw, ignoreCase = true)
            }
    }
}

data class WeatherState(
    val condition: WeatherCondition = WeatherCondition.UNKNOWN,
    val temperatureCelsius: Double? = null,
    val locationName: String = "Lokasi Belum Dipilih",
    val latitude: Double = -6.2088,
    val longitude: Double = 106.8456,
    val isManualLocation: Boolean = true,
    val isFromCache: Boolean = true,
    val isOffline: Boolean = false,
    val fetchedAtEpochMs: Long = 0L,
    val statusNote: String = "Menggunakan cache lokal"
)

data class GenreCandidateScore(
    val genre: String,
    val totalScore: Double,
    val preferenceComponent: Double,
    val moodComponent: Double,
    val timeComponent: Double,
    val weatherComponent: Double
)

data class SmartDjRecommendation(
    val timePeriod: TimePeriod,
    val weatherCondition: WeatherCondition,
    val selectedMood: MoodCategory,
    val isMoodExplicit: Boolean,
    val recommendedGenre: String,
    val candidateScores: List<GenreCandidateScore>,
    val targetPlaylistTitle: String?,
    val targetPlaylistUri: String?,
    val providerId: String,
    val providerDisplayName: String,
    val explanation: String,
    val generatedAtEpochMs: Long = System.currentTimeMillis()
)

enum class VoiceCommandType {
    PLAY_TIME_MUSIC,
    RECOMMEND_NOW,
    PLAY_FAVORITES,
    SET_MOOD,
    PLAY_ROAD_TRIP,
    SWITCH_MOOD,
    DISABLE_AUTO_SWITCH,
    ENABLE_SMART_DJ,
    DISABLE_SMART_DJ,
    OPEN_CAR_MODE,
    SHOW_STATUS,
    UNKNOWN
}

data class ParsedVoiceCommand(
    val type: VoiceCommandType,
    val rawTranscript: String,
    val detectedMood: MoodCategory? = null,
    val detectedGenre: String? = null,
    val detectedTimePeriod: TimePeriod? = null,
    val detectedWeather: WeatherCondition? = null,
    val spokenReplyId: String = "",
    val isValidated: Boolean = false
)

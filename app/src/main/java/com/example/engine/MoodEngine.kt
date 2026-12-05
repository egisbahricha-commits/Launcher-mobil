package com.example.engine

/**
 * Deterministic Indonesian & English natural-language mood and context detector.
 * Serves both offline command processing and validation/enrichment alongside Gemini AI.
 */
class MoodEngine {

    data class MoodInferenceResult(
        val mood: MoodCategory?,
        val requestedTimePeriod: TimePeriod? = null,
        val requestedWeather: WeatherCondition? = null,
        val confidenceReason: String = ""
    )

    fun detectMoodAndContext(input: String): MoodInferenceResult {
        val text = input.lowercase().trim()
        if (text.isEmpty()) return MoodInferenceResult(null)

        val detectedTime = when {
            "pagi" in text || "morning" in text -> TimePeriod.MORNING
            "siang" in text || "daytime" in text -> TimePeriod.DAYTIME
            "sore" in text || "afternoon" in text -> TimePeriod.AFTERNOON
            "larut" in text || "tengah malam" in text || "late night" in text -> TimePeriod.LATE_NIGHT
            "malam" in text || "evening" in text -> TimePeriod.EVENING
            else -> null
        }

        val detectedWeather = when {
            "hujan" in text || "gerimis" in text || "rain" in text -> WeatherCondition.RAINY
            "cerah" in text || "terik" in text || "sunny" in text || "clear" in text -> WeatherCondition.CLEAR
            "mendung" in text || "overcast" in text -> WeatherCondition.OVERCAST
            "berawan" in text || "cloudy" in text -> WeatherCondition.PARTLY_CLOUDY
            else -> null
        }

        val detectedMood = when {
            listOf("santai", "rileks", "tenang", "relax", "chill", "adem").any { it in text } -> MoodCategory.RELAXING
            listOf("nostalgia", "kenangan", "jadul", "lawas", "nostalgic").any { it in text } -> MoodCategory.NOSTALGIC
            listOf("perjalanan jauh", "road trip", "mudik", "touring", "nyetir jauh").any { it in text } -> MoodCategory.ROAD_TRIP
            listOf("night drive", "berkendara malam", "nyetir malam", "jalan malam").any { it in text } -> MoodCategory.NIGHT_DRIVE
            listOf("hujan", "rainy").any { it in text } -> MoodCategory.RAINY_DAY
            listOf("senang", "ceria", "happy", "gembira", "bahagia").any { it in text } -> MoodCategory.HAPPY
            listOf("semangat", "energi", "energetic", "upbeat", "kencang", "olahraga").any { it in text } -> MoodCategory.ENERGETIC
            listOf("romantis", "cinta", "romantic", "baper", "galau").any { it in text } -> MoodCategory.ROMANTIC
            listOf("fokus", "kerja", "belajar", "focus", "konsentrasi").any { it in text } -> MoodCategory.FOCUS
            listOf("akustik", "acoustic", "gitar").any { it in text } -> MoodCategory.ACOUSTIC
            listOf("instrumental", "tanpa vokal", "piano", "jazz").any { it in text } -> MoodCategory.INSTRUMENTAL
            else -> null
        }

        val reason = buildString {
            if (detectedMood != null) append("Mood: ${detectedMood.indonesianLabel}. ")
            if (detectedTime != null) append("Waktu: ${detectedTime.indonesianLabel}. ")
            if (detectedWeather != null) append("Cuaca: ${detectedWeather.indonesianLabel}.")
        }.trim()

        return MoodInferenceResult(
            mood = detectedMood,
            requestedTimePeriod = detectedTime,
            requestedWeather = detectedWeather,
            confidenceReason = reason
        )
    }

    fun inferContextDefaultMood(
        timePeriod: TimePeriod,
        weather: WeatherCondition
    ): MoodCategory {
        if (weather == WeatherCondition.RAINY) {
            return if (timePeriod == TimePeriod.AFTERNOON || timePeriod == TimePeriod.EVENING) {
                MoodCategory.RELAXING
            } else {
                MoodCategory.RAINY_DAY
            }
        }
        return when (timePeriod) {
            TimePeriod.MORNING -> if (weather == WeatherCondition.OVERCAST) MoodCategory.ACOUSTIC else MoodCategory.HAPPY
            TimePeriod.DAYTIME -> MoodCategory.ENERGETIC
            TimePeriod.AFTERNOON -> MoodCategory.RELAXING
            TimePeriod.EVENING -> if (weather == WeatherCondition.OVERCAST) MoodCategory.INSTRUMENTAL else MoodCategory.RELAXING
            TimePeriod.LATE_NIGHT -> MoodCategory.NIGHT_DRIVE
        }
    }
}

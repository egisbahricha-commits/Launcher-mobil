package com.example.voice

import com.example.engine.MoodCategory
import com.example.engine.MoodEngine
import com.example.engine.TimePeriod
import com.example.engine.WeatherCondition

/**
 * Deterministic Indonesian NLU & multi-command parser.
 * Handles offline speech parsing, relative follow-ups using [ConversationContextSnapshot],
 * and multi-clause commands joined by "dan", "lalu", "kemudian", or commas.
 */
class CommandParser(
    private val moodEngine: MoodEngine,
    private val wakeWordEngine: WakeWordEngineContract = DefaultWakeWordWrapper()
) {
    interface WakeWordEngineContract {
        fun strip(text: String): String
    }

    private class DefaultWakeWordWrapper : WakeWordEngineContract {
        private val delegate = LocalWakeWordEngine()
        override fun strip(text: String): String = delegate.stripCommandWakeWord(text)
    }

    private val unsafeOrUnsupportedKeywords = listOf(
        "hapus sistem", "format", "factory reset", "reset hp", "reset tablet",
        "transfer uang", "kirim email", "kirim whatsapp", "telepon polisi",
        "jalankan kode", "root", "adb ", "shell ", "rm -rf", "sudo "
    )

    fun parseOfflineMulti(
        transcript: String,
        context: ConversationContextSnapshot = ConversationContextSnapshot()
    ): List<VoiceActionCommand> {
        val cleaned = wakeWordEngine.strip(transcript).trim()
        if (cleaned.isEmpty()) {
            return listOf(VoiceActionCommand(intent = RegisteredIntent.SHOW_STATUS, rawClause = transcript))
        }

        val lowerFull = cleaned.lowercase()
        if (unsafeOrUnsupportedKeywords.any { it in lowerFull }) {
            return listOf(VoiceActionCommand(intent = RegisteredIntent.UNSUPPORTED, rawClause = cleaned))
        }

        val clauses = splitMultiCommandClauses(cleaned)
        val parsed = clauses.mapNotNull { clause ->
            parseSingleClause(clause, context)
        }
        return if (parsed.isNotEmpty()) parsed else listOf(
            VoiceActionCommand(intent = RegisteredIntent.UNSUPPORTED, rawClause = cleaned)
        )
    }

    internal fun splitMultiCommandClauses(cleaned: String): List<String> {
        return cleaned
            .split(Regex("(?i)(?:\\s*,\\s*|\\s+lalu\\s+|\\s+kemudian\\s+|\\s+terus\\s+|\\s+dan\\s+)"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .ifEmpty { listOf(cleaned) }
    }

    private fun parseSingleClause(
        clause: String,
        context: ConversationContextSnapshot
    ): VoiceActionCommand? {
        val text = clause.lowercase().trim()
        val inference = moodEngine.detectMoodAndContext(text)

        // 0. Reject obviously unsupported requests
        if (unsafeOrUnsupportedKeywords.any { it in text }) {
            return VoiceActionCommand(intent = RegisteredIntent.UNSUPPORTED, rawClause = clause)
        }

        // 1. Memory commands ("Ingat aplikasi musik utamaku...", "Ubah musik favoritku...", "Reset preferensi musikku")
        if ("reset preferensi" in text || "hapus preferensi" in text || "reset profil musik" in text) {
            return VoiceActionCommand(intent = RegisteredIntent.RESET_MUSIC_PREFERENCES, rawClause = clause)
        }
        if ("ingat " in text || "simpan preferensi" in text || "ubah musik favorit" in text || "musik favoritku" in text) {
            return parseMemoryCommand(clause, text)
        }

        // 2. Volume commands (absolute percent & relative "musiknya terlalu keras" / "kecilkan sedikit")
        parseVolumeCommand(clause, text)?.let { return it }

        // 3. Automation, Smart Car Mode & Journey commands (V5)
        when {
            ("nonaktifkan" in text || "matikan" in text || "hentikan" in text) && "smart dj" in text ->
                return VoiceActionCommand(intent = RegisteredIntent.DISABLE_SMART_DJ, rawClause = clause)
            ("aktifkan" in text || "nyalakan" in text || "buka" in text) && ("car mode" in text || "mode mobil" in text) ->
                return VoiceActionCommand(intent = RegisteredIntent.ENABLE_CAR_MODE, rawClause = clause)
            ("matikan" in text || "nonaktifkan" in text || "keluar" in text) && ("car mode" in text || "mode mobil" in text) ->
                return VoiceActionCommand(intent = RegisteredIntent.DISABLE_CAR_MODE, rawClause = clause)
            ("aktifkan" in text || "nyalakan" in text) && ("musik otomatis" in text || "auto music" in text) ->
                return VoiceActionCommand(intent = RegisteredIntent.ENABLE_AUTO_MUSIC, rawClause = clause)
            ("matikan" in text || "nonaktifkan" in text || "jangan ganti lagu" in text || "tahan lagu" in text) &&
                ("musik otomatis" in text || "auto music" in text || "ganti lagu" in text) ->
                return VoiceActionCommand(intent = RegisteredIntent.DISABLE_AUTO_MUSIC, rawClause = clause)
            "akhiri perjalanan" in text || "selesai perjalanan" in text || "stop perjalanan" in text || "hentikan perjalanan" in text ->
                return VoiceActionCommand(intent = RegisteredIntent.END_JOURNEY, rawClause = clause)
            ("mulai perjalanan" in text || "catat perjalanan" in text) -> {
                val tripType = when {
                    "jauh" in text || "antar kota" in text -> "LONG_TRIP"
                    "malam" in text -> "NIGHT_TRIP"
                    "hujan" in text -> "RAINY_TRIP"
                    "santai" in text -> "RELAX_TRIP"
                    else -> "SHORT_TRIP"
                }
                return VoiceActionCommand(
                    intent = RegisteredIntent.START_JOURNEY,
                    tripTypeId = tripType,
                    rawClause = clause
                )
            }
            "automation" in text || "otomatisasi" in text || "aturan otomatis" in text ->
                return VoiceActionCommand(intent = RegisteredIntent.OPEN_AUTOMATION_CENTER, rawClause = clause)
        }

        // V5 Smart Car Mode phrases ("aktifkan Night Drive", "aktifkan mode hujan", "kita mau perjalanan jauh")
        parseSmartCarModeClause(clause, text)?.let { return it }

        // 4. Smart DJ explicit activation
        if (("aktifkan" in text || "nyalakan" in text || "mulai" in text) && "smart dj" in text) {
            return VoiceActionCommand(intent = RegisteredIntent.ACTIVATE_SMART_DJ, mood = inference.mood, rawClause = clause)
        }

        // 5. Playback transport controls
        when {
            text in listOf("pause", "jeda", "stop musik", "hentikan musik") ||
                "jeda musik" in text || "pause musik" in text || "hentikan lagu" in text || "stop lagu" in text ->
                return VoiceActionCommand(intent = RegisteredIntent.PAUSE_MUSIC, rawClause = clause)

            "ganti lagu" in text || "lagu berikutnya" in text || "next" in text || "skip lagu" in text || "lewati lagu" in text ->
                return VoiceActionCommand(intent = RegisteredIntent.NEXT_TRACK, rawClause = clause)

            "lagu sebelumnya" in text || "sebelumnya" in text || "previous" in text || "putar ulang" in text ->
                return VoiceActionCommand(intent = RegisteredIntent.PREVIOUS_TRACK, rawClause = clause)
        }

        // 6. Follow-up relative mood / music shift ("yang lebih semangat", "yang lebih santai", "lebih ceria")
        if ("lebih semangat" in text || "yang semangat" in text || "lebih cepat" in text || "yang upbeat" in text) {
            return VoiceActionCommand(
                intent = RegisteredIntent.CHANGE_MOOD,
                mood = MoodCategory.ENERGETIC,
                rawClause = clause
            )
        }
        if ("lebih santai" in text || "yang santai" in text || "lebih tenang" in text || "lebih pelan" in text) {
            return VoiceActionCommand(
                intent = RegisteredIntent.CHANGE_MOOD,
                mood = MoodCategory.RELAXING,
                rawClause = clause
            )
        }

        // 7. Information queries
        when {
            "jam berapa" in text || "pukul berapa" in text || ("waktu" in text && ("sekarang" in text || "cek" in text)) ->
                return VoiceActionCommand(intent = RegisteredIntent.GET_TIME, rawClause = clause)
            "cuaca" in text && ("bagaimana" in text || "cek" in text || "apa" in text || "info" in text || "status" in text) ->
                return VoiceActionCommand(intent = RegisteredIntent.GET_WEATHER, rawClause = clause)
            "bluetooth" in text ->
                return VoiceActionCommand(intent = RegisteredIntent.GET_BLUETOOTH_STATUS, rawClause = clause)
            "lagu apa" in text || "sedang diputar" in text || "status musik" in text || "status pemutaran" in text ->
                return VoiceActionCommand(intent = RegisteredIntent.GET_PLAYBACK_STATUS, rawClause = clause)
        }

        // 8. Theme & Launcher navigation
        when {
            ("ubah tema" in text || "ganti tema" in text) -> {
                val targetTheme = when {
                    "amber" in text || "malam" in text || "hangat" in text -> "AMBER_CRUISE"
                    "kontras" in text || "contrast" in text || "terang" in text -> "HIGH_CONTRAST"
                    "teal" in text || "biru" in text || "hijau" in text -> "MIDNIGHT_TEAL"
                    else -> "VIOLET_COCKPIT"
                }
                return VoiceActionCommand(
                    intent = RegisteredIntent.CHANGE_THEME,
                    themeMode = targetTheme,
                    rawClause = clause
                )
            }
            "kembali ke beranda" in text || "ke beranda" in text || "home" == text || "layar utama" in text ->
                return VoiceActionCommand(intent = RegisteredIntent.GO_HOME, rawClause = clause)
            "dashboard" in text || "dasbor" in text ->
                return VoiceActionCommand(intent = RegisteredIntent.SHOW_DASHBOARD, rawClause = clause)
            "pengaturan" in text || "settings" in text || "setelan" in text ->
                return VoiceActionCommand(intent = RegisteredIntent.OPEN_SETTINGS, rawClause = clause)
        }

        // 9. Navigation & App Launching
        if ("pusat navigasi" in text || "navigation center" in text) {
            return VoiceActionCommand(intent = RegisteredIntent.OPEN_NAVIGATION_CENTER, rawClause = clause)
        }
        if ("navigasi" in text || "maps" in text || "google maps" in text || "waze" in text || "rute ke" in text || "arah ke" in text) {
            val destination = Regex("(?i)(?:rute ke|arah ke|navigasi ke)\\s+(.+)$")
                .find(clause)?.groupValues?.getOrNull(1)?.trim()
            val explicitApp = when {
                "waze" in text -> "Waze"
                "maps" in text -> "Google Maps"
                else -> null
            }
            return VoiceActionCommand(
                intent = RegisteredIntent.OPEN_NAVIGATION,
                appName = explicitApp,
                destinationQuery = destination,
                rawClause = clause
            )
        }

        val detectedProvider = detectProviderId(text)
        if (detectedProvider != null) {
            return if ("pilih" in text || "pakai" in text || "gunakan" in text || "ganti pemutar" in text) {
                VoiceActionCommand(
                    intent = RegisteredIntent.SELECT_MUSIC_PROVIDER,
                    providerId = detectedProvider,
                    rawClause = clause
                )
            } else if ("buka" in text && "putar" !in text) {
                VoiceActionCommand(
                    intent = RegisteredIntent.OPEN_MUSIC_APP,
                    providerId = detectedProvider,
                    rawClause = clause
                )
            } else {
                VoiceActionCommand(
                    intent = RegisteredIntent.PLAY_MUSIC,
                    providerId = detectedProvider,
                    mood = inference.mood ?: context.currentMood,
                    timePeriod = inference.requestedTimePeriod,
                    weatherCondition = inference.requestedWeather,
                    rawClause = clause
                )
            }
        }

        if (text.startsWith("buka aplikasi musik") || text == "buka musik") {
            return VoiceActionCommand(intent = RegisteredIntent.OPEN_MUSIC_APP, rawClause = clause)
        }

        if (text.startsWith("buka ")) {
            val targetApp = clause.replace(Regex("(?i)^buka\\s+(?:aplikasi\\s+)?"), "").trim()
            if (targetApp.isNotBlank()) {
                return VoiceActionCommand(
                    intent = RegisteredIntent.OPEN_APP,
                    appName = targetApp,
                    rawClause = clause
                )
            }
        }

        // 10. Mood change or general music request ("Putarkan lagu yang enak", "Ganti ke musik nostalgia")
        if ("ganti ke" in text && inference.mood != null) {
            return VoiceActionCommand(
                intent = RegisteredIntent.CHANGE_MOOD,
                mood = inference.mood,
                timePeriod = inference.requestedTimePeriod,
                weatherCondition = inference.requestedWeather,
                rawClause = clause
            )
        }

        val isMusicRequest = listOf(
            "putar", "lagu", "musik", "playlist", "favorit", "rekomendasi", "cocok", "enak", "smart dj", "kemarin"
        ).any { it in text }

        if (isMusicRequest || inference.mood != null || inference.requestedTimePeriod != null || inference.requestedWeather != null) {
            val isYesterdayRef = "seperti kemarin" in text || "lagu kemarin" in text || "musik kemarin" in text
            val isForJourney = "untuk perjalanan" in text || "perjalanan" in text
            val resolvedMood = inference.mood ?: when {
                isForJourney -> MoodCategory.ROAD_TRIP
                isYesterdayRef -> context.currentMood ?: MoodCategory.NOSTALGIC
                else -> null
            }
            val requestedGenre = when {
                "favorit" in text -> "Favorite Songs"
                isYesterdayRef -> context.currentGenre
                else -> null
            }
            return VoiceActionCommand(
                intent = RegisteredIntent.PLAY_MUSIC,
                mood = resolvedMood,
                genre = requestedGenre,
                timePeriod = inference.requestedTimePeriod,
                weatherCondition = inference.requestedWeather,
                tripTypeId = if (isForJourney) "LONG_TRIP" else null,
                rawClause = clause
            )
        }

        if ("status" in text || "hai" == text || "halo" == text) {
            return VoiceActionCommand(intent = RegisteredIntent.SHOW_STATUS, rawClause = clause)
        }

        return VoiceActionCommand(intent = RegisteredIntent.UNSUPPORTED, rawClause = clause)
    }

    private fun parseSmartCarModeClause(clause: String, text: String): VoiceActionCommand? {
        if ("musik" in text && "perjalanan" in text) return null // Handled by PLAY_MUSIC with ROAD_TRIP
        return when {
            "night drive" in text || "mode malam" in text ->
                VoiceActionCommand(
                    intent = RegisteredIntent.SET_DRIVING_MODE,
                    drivingModeId = "NIGHT_DRIVE",
                    tripTypeId = "NIGHT_TRIP",
                    rawClause = clause
                )
            "rainy drive" in text || "mode hujan" in text ->
                VoiceActionCommand(
                    intent = RegisteredIntent.SET_DRIVING_MODE,
                    drivingModeId = "RAINY_DRIVE",
                    tripTypeId = "RAINY_TRIP",
                    rawClause = clause
                )
            "long journey" in text || "perjalanan jauh" in text || "mode tol" in text ->
                VoiceActionCommand(
                    intent = RegisteredIntent.SET_DRIVING_MODE,
                    drivingModeId = "LONG_JOURNEY",
                    tripTypeId = "LONG_TRIP",
                    rawClause = clause
                )
            "relax drive" in text || "mode santai" in text ->
                VoiceActionCommand(
                    intent = RegisteredIntent.SET_DRIVING_MODE,
                    drivingModeId = "RELAX_DRIVE",
                    tripTypeId = "RELAX_TRIP",
                    rawClause = clause
                )
            "focus drive" in text || "mode fokus" in text ->
                VoiceActionCommand(
                    intent = RegisteredIntent.SET_DRIVING_MODE,
                    drivingModeId = "FOCUS_DRIVE",
                    tripTypeId = "SHORT_TRIP",
                    rawClause = clause
                )
            "parking mode" in text || "mode parkir" in text || "sudah parkir" in text ->
                VoiceActionCommand(
                    intent = RegisteredIntent.SET_DRIVING_MODE,
                    drivingModeId = "PARKING_MODE",
                    rawClause = clause
                )
            "daily drive" in text || "mode harian" in text ->
                VoiceActionCommand(
                    intent = RegisteredIntent.SET_DRIVING_MODE,
                    drivingModeId = "DAILY_DRIVE",
                    tripTypeId = "SHORT_TRIP",
                    rawClause = clause
                )
            else -> null
        }
    }

    private fun parseVolumeCommand(clause: String, text: String): VoiceActionCommand? {
        val percentMatch = Regex("(?i)(?:volume(?:nya)?\\s*(?:ke|di|menjadi)?\\s*(\\d{1,3})\\s*(?:persen|%)?)|(\\d{1,3})\\s*(?:persen|%)")
            .find(text)
        val parsedPercent = percentMatch?.groupValues?.drop(1)?.firstOrNull { it.isNotEmpty() }?.toIntOrNull()
        if (parsedPercent != null && ("volume" in text || "suara" in text || "atur" in text || "stel" in text)) {
            return VoiceActionCommand(
                intent = RegisteredIntent.SET_VOLUME,
                volumePercent = parsedPercent.coerceIn(0, 100),
                rawClause = clause
            )
        }
        if ("terlalu keras" in text || "kecilkan" in text || "pelankan" in text || "turunkan volume" in text || "kurangi volume" in text) {
            return VoiceActionCommand(
                intent = RegisteredIntent.SET_VOLUME,
                volumeDelta = -15,
                rawClause = clause
            )
        }
        if ("terlalu pelan" in text || "keraskan" in text || "besarkan" in text || "naikkan volume" in text || "tambah volume" in text) {
            return VoiceActionCommand(
                intent = RegisteredIntent.SET_VOLUME,
                volumeDelta = 15,
                rawClause = clause
            )
        }
        if ("bisukan" in text || "mute" in text) {
            return VoiceActionCommand(
                intent = RegisteredIntent.SET_VOLUME,
                volumePercent = 0,
                rawClause = clause
            )
        }
        return null
    }

    private fun parseMemoryCommand(clause: String, text: String): VoiceActionCommand {
        val provider = detectProviderId(text)
        if (provider != null && ("musik" in text || "pemutar" in text || "aplikasi" in text)) {
            return VoiceActionCommand(
                intent = RegisteredIntent.REMEMBER_PREFERENCE,
                providerId = provider,
                memoryKey = "default_music_app",
                memoryValue = provider,
                rawClause = clause
            )
        }
        if ("navigasi" in text || "maps" in text || "waze" in text) {
            val navVal = if ("waze" in text) "com.waze" else "com.google.android.apps.maps"
            return VoiceActionCommand(
                intent = RegisteredIntent.REMEMBER_PREFERENCE,
                appName = if ("waze" in text) "Waze" else "Google Maps",
                memoryKey = "default_navigation_app",
                memoryValue = navVal,
                rawClause = clause
            )
        }
        val favGenre = extractTrailingPreferenceValue(clause)
        return VoiceActionCommand(
            intent = RegisteredIntent.REMEMBER_PREFERENCE,
            genre = favGenre,
            memoryKey = "favorite_music",
            memoryValue = favGenre,
            rawClause = clause
        )
    }

    private fun extractTrailingPreferenceValue(clause: String): String {
        val marker = Regex("(?i)(?:adalah|ke|menjadi|suka)\\s+(.+)$").find(clause)
        return marker?.groupValues?.getOrNull(1)?.trim()?.take(60)
            ?: clause.replace(Regex("(?i)^ingat\\s+"), "").trim().take(60)
    }

    private fun detectProviderId(text: String): String? = when {
        "youtube music" in text || "yt music" in text || "ytm" in text || "morphe" in text -> "yt_music_morphe"
        "spotify" in text -> "spotify"
        "pemutar lain" in text || "musik bawaan" in text || "musik android" in text -> "android_other"
        else -> null
    }
}

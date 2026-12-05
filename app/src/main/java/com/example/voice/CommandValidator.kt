package com.example.voice

import com.example.engine.MoodCategory
import com.example.engine.MoodEngine
import com.example.engine.TimePeriod
import com.example.engine.WeatherCondition

/**
 * Security & Registry Gatekeeper.
 * Ensures Gemini or voice inputs can NEVER execute arbitrary commands or out-of-bounds parameters.
 */
class CommandValidator(
    private val moodEngine: MoodEngine
) {
    private val registeredSet: Set<RegisteredIntent> = RegisteredIntent.entries.toSet()

    fun validatePlan(
        rawActions: List<RawAiActionInput>,
        rawReply: String?,
        originalTranscript: String,
        usedOfflineParser: Boolean,
        isUnsupportedFlag: Boolean = false
    ): ValidatedVoicePlan {
        if (isUnsupportedFlag || rawActions.isEmpty()) {
            return ValidatedVoicePlan(
                originalTranscript = originalTranscript,
                actions = listOf(VoiceActionCommand(intent = RegisteredIntent.UNSUPPORTED, rawClause = originalTranscript)),
                spokenReplyId = rawReply?.takeIf { it.isNotBlank() }
                    ?: "Maaf, perintah tersebut di luar kemampuan MONYET AI saat ini.",
                isValidated = false,
                usedOfflineParser = usedOfflineParser,
                rejectedReason = "Perintah tidak terdaftar di Command Registry."
            )
        }

        val validatedActions = mutableListOf<VoiceActionCommand>()
        val rejectedNotes = mutableListOf<String>()
        val localInference = moodEngine.detectMoodAndContext(originalTranscript)

        rawActions.take(5).forEach { raw ->
            val intent = RegisteredIntent.fromName(raw.intentName)
            if (intent == null || intent !in registeredSet || intent == RegisteredIntent.UNSUPPORTED) {
                rejectedNotes.add(raw.intentName ?: "UNKNOWN")
                return@forEach
            }

            val validatedMood = MoodCategory.fromId(raw.mood) ?: localInference.mood
            val validatedTime = raw.timeSlot?.let { TimePeriod.fromId(it) } ?: localInference.requestedTimePeriod
            val validatedWeather = raw.weatherCondition?.let { WeatherCondition.fromId(it) } ?: localInference.requestedWeather
            val clampedVolume = raw.volumePercent?.coerceIn(0, 100)
            val clampedDelta = raw.volumeDelta?.coerceIn(-50, 50)
            val normalizedProvider = normalizeProviderId(raw.providerId ?: raw.appName)
            val normalizedTheme = normalizeTheme(raw.themeMode)

            validatedActions.add(
                VoiceActionCommand(
                    intent = intent,
                    mood = validatedMood,
                    genre = raw.genre?.trim()?.take(48)?.takeIf { it.isNotEmpty() },
                    volumePercent = clampedVolume,
                    volumeDelta = clampedDelta,
                    appName = raw.appName?.trim()?.take(64)?.takeIf { it.isNotEmpty() },
                    providerId = normalizedProvider,
                    themeMode = normalizedTheme,
                    timePeriod = validatedTime,
                    weatherCondition = validatedWeather,
                    destinationQuery = raw.destinationQuery?.trim()?.take(100)?.takeIf { it.isNotEmpty() },
                    memoryKey = raw.memoryKey?.trim()?.take(48)?.takeIf { it.isNotEmpty() },
                    memoryValue = raw.memoryValue?.trim()?.take(100)?.takeIf { it.isNotEmpty() },
                    drivingModeId = normalizeDrivingModeId(raw.drivingModeId),
                    tripTypeId = normalizeTripTypeId(raw.tripTypeId),
                    rawClause = raw.rawClause.ifBlank { originalTranscript }
                )
            )
        }

        if (validatedActions.isEmpty()) {
            return ValidatedVoicePlan(
                originalTranscript = originalTranscript,
                actions = listOf(VoiceActionCommand(intent = RegisteredIntent.UNSUPPORTED, rawClause = originalTranscript)),
                spokenReplyId = "Maaf, saya belum bisa menjalankan perintah tersebut karena tidak terdaftar di Command Registry.",
                isValidated = false,
                usedOfflineParser = usedOfflineParser,
                rejectedReason = "Semua intent ditolak: ${rejectedNotes.joinToString()}"
            )
        }

        val reply = rawReply?.trim()?.takeIf { it.isNotEmpty() } ?: defaultReplyFor(validatedActions)
        return ValidatedVoicePlan(
            originalTranscript = originalTranscript,
            actions = validatedActions,
            spokenReplyId = reply,
            isValidated = true,
            usedOfflineParser = usedOfflineParser,
            rejectedReason = rejectedNotes.takeIf { it.isNotEmpty() }?.joinToString()
        )
    }

    fun fromOfflineCommands(
        commands: List<VoiceActionCommand>,
        originalTranscript: String
    ): ValidatedVoicePlan {
        val rawInputs = commands.map {
            RawAiActionInput(
                intentName = it.intent.name,
                mood = it.mood?.id,
                genre = it.genre,
                volumePercent = it.volumePercent,
                volumeDelta = it.volumeDelta,
                appName = it.appName,
                providerId = it.providerId,
                themeMode = it.themeMode,
                timeSlot = it.timePeriod?.id,
                weatherCondition = it.weatherCondition?.id,
                destinationQuery = it.destinationQuery,
                memoryKey = it.memoryKey,
                memoryValue = it.memoryValue,
                drivingModeId = it.drivingModeId,
                tripTypeId = it.tripTypeId,
                rawClause = it.rawClause
            )
        }
        return validatePlan(
            rawActions = rawInputs,
            rawReply = null,
            originalTranscript = originalTranscript,
            usedOfflineParser = true,
            isUnsupportedFlag = commands.all { it.intent == RegisteredIntent.UNSUPPORTED }
        )
    }

    private fun normalizeProviderId(raw: String?): String? {
        val clean = raw?.trim()?.lowercase() ?: return null
        return when {
            "youtube" in clean || "yt_music" in clean || "ytm" in clean || "morphe" in clean -> "yt_music_morphe"
            "spotify" in clean -> "spotify"
            "android_other" in clean || "lain" in clean -> "android_other"
            else -> null
        }
    }

    private fun normalizeTheme(raw: String?): String? {
        val clean = raw?.trim()?.uppercase() ?: return null
        return when {
            "VIOLET" in clean || "OBSIDIAN" in clean || "UNGU" in clean -> "VIOLET_COCKPIT"
            "AMBER" in clean -> "AMBER_CRUISE"
            "HIGH" in clean || "CONTRAST" in clean || "LIGHT" in clean -> "HIGH_CONTRAST"
            "MIDNIGHT" in clean || "TEAL" in clean || "DARK" in clean -> "MIDNIGHT_TEAL"
            else -> null
        }
    }

    private fun normalizeDrivingModeId(raw: String?): String? {
        val clean = raw?.trim()?.uppercase() ?: return null
        return when (clean) {
            "DAILY_DRIVE", "LONG_JOURNEY", "NIGHT_DRIVE", "RAINY_DRIVE",
            "RELAX_DRIVE", "FOCUS_DRIVE", "PARKING_MODE" -> clean
            else -> null
        }
    }

    private fun normalizeTripTypeId(raw: String?): String? {
        val clean = raw?.trim()?.uppercase() ?: return null
        return when (clean) {
            "SHORT_TRIP", "LONG_TRIP", "NIGHT_TRIP", "RAINY_TRIP", "RELAX_TRIP" -> clean
            else -> null
        }
    }

    private fun defaultReplyFor(actions: List<VoiceActionCommand>): String {
        if (actions.size > 1) {
            val summary = actions.joinToString(", ") { it.intent.indonesianTitle.lowercase() }
            return "Siap, menjalankan $summary."
        }
        val first = actions.first()
        return when (first.intent) {
            RegisteredIntent.PLAY_MUSIC -> if (first.mood != null) {
                "Siap, memutar musik suasana ${first.mood.indonesianLabel}."
            } else {
                "Siap, memutar musik rekomendasi Smart DJ."
            }
            RegisteredIntent.PAUSE_MUSIC -> "Baik, musik dijeda."
            RegisteredIntent.NEXT_TRACK -> "Siap, beralih ke lagu berikutnya."
            RegisteredIntent.PREVIOUS_TRACK -> "Memutar lagu sebelumnya."
            RegisteredIntent.SET_VOLUME -> when {
                first.volumePercent != null -> "Volume diatur ke ${first.volumePercent}%."
                (first.volumeDelta ?: 0) < 0 -> "Siap, volume dikecilkan."
                else -> "Siap, volume dinaikkan."
            }
            RegisteredIntent.CHANGE_MOOD -> "Siap, mengganti suasana musik ke ${first.mood?.indonesianLabel ?: "pilihan Anda"}."
            RegisteredIntent.SELECT_MUSIC_PROVIDER -> "Aplikasi musik utama diperbarui."
            RegisteredIntent.ACTIVATE_SMART_DJ -> "Smart DJ MONYET AI diaktifkan."
            RegisteredIntent.DISABLE_SMART_DJ -> "Smart DJ dinonaktifkan agar pemutaran tetap manual."
            RegisteredIntent.OPEN_APP -> "Membuka ${first.appName ?: "aplikasi"}."
            RegisteredIntent.OPEN_NAVIGATION -> "Membuka aplikasi navigasi."
            RegisteredIntent.OPEN_NAVIGATION_CENTER -> "Membuka Pusat Navigasi."
            RegisteredIntent.OPEN_MUSIC_APP -> "Membuka aplikasi musik."
            RegisteredIntent.OPEN_SETTINGS -> "Membuka halaman Pengaturan."
            RegisteredIntent.GET_TIME -> "Mengecek waktu saat ini."
            RegisteredIntent.GET_WEATHER -> "Mengecek informasi cuaca terkini."
            RegisteredIntent.GET_BLUETOOTH_STATUS -> "Mengecek status Bluetooth mobil."
            RegisteredIntent.GET_PLAYBACK_STATUS -> "Mengecek lagu yang sedang diputar."
            RegisteredIntent.GO_HOME -> "Kembali ke beranda launcher."
            RegisteredIntent.CHANGE_THEME -> "Mengubah tema kokpit."
            RegisteredIntent.SHOW_DASHBOARD -> "Menampilkan dashboard."
            RegisteredIntent.ENABLE_CAR_MODE -> "Car Mode diaktifkan."
            RegisteredIntent.DISABLE_CAR_MODE -> "Car Mode dimatikan."
            RegisteredIntent.ENABLE_AUTO_MUSIC -> "Musik otomatis diaktifkan."
            RegisteredIntent.DISABLE_AUTO_MUSIC -> "Musik otomatis dimatikan."
            RegisteredIntent.SET_DRIVING_MODE -> "Mode berkendara disesuaikan."
            RegisteredIntent.START_JOURNEY -> "Pencatatan perjalanan dimulai."
            RegisteredIntent.END_JOURNEY -> "Perjalanan diakhiri dan disimpan."
            RegisteredIntent.OPEN_AUTOMATION_CENTER -> "Membuka Automation Center."
            RegisteredIntent.REMEMBER_PREFERENCE -> "Baik, preferensi Anda sudah saya ingat."
            RegisteredIntent.RESET_MUSIC_PREFERENCES -> "Preferensi musik direset ke pengaturan awal."
            RegisteredIntent.SHOW_STATUS -> "MONYET AI siap membantu perjalanan Anda."
            RegisteredIntent.UNSUPPORTED -> "Maaf, perintah tersebut belum didukung."
        }
    }
}

data class RawAiActionInput(
    val intentName: String?,
    val mood: String? = null,
    val genre: String? = null,
    val volumePercent: Int? = null,
    val volumeDelta: Int? = null,
    val appName: String? = null,
    val providerId: String? = null,
    val themeMode: String? = null,
    val timeSlot: String? = null,
    val weatherCondition: String? = null,
    val destinationQuery: String? = null,
    val memoryKey: String? = null,
    val memoryValue: String? = null,
    val drivingModeId: String? = null,
    val tripTypeId: String? = null,
    val rawClause: String = ""
)

package com.example.voice

import android.util.Log
import com.example.engine.TimePeriod
import com.example.engine.WeatherCondition
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

@JsonClass(generateAdapter = true)
internal data class GeminiActionDto(
    val intent: String? = null,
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
    val tripTypeId: String? = null
)

@JsonClass(generateAdapter = true)
internal data class GeminiStructuredResponseDto(
    val actions: List<GeminiActionDto> = emptyList(),
    val replyIndonesian: String? = null,
    val isUnsupportedRequest: Boolean = false
)

sealed interface ConversationBrainResult {
    data class Success(
        val plan: ValidatedVoicePlan,
        val usedOfflineFallback: Boolean
    ) : ConversationBrainResult

    data class Error(val message: String) : ConversationBrainResult
}

/**
 * MONYET AI Conversation & NLU Engine backed by Firebase AI Logic (`Firebase.ai`)
 * using structured JSON output (`Schema.obj`) with multi-command support and compact context memory.
 */
class AIConversationEngine(
    private val wakeWordEngine: LocalWakeWordEngine,
    private val commandParser: CommandParser,
    private val commandValidator: CommandValidator
) {
    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val responseAdapter by lazy {
        moshi.adapter(GeminiStructuredResponseDto::class.java)
    }

    private val actionItemSchema = Schema.obj(
        properties = mapOf(
            "intent" to Schema.enumeration(
                values = RegisteredIntent.entries.map { it.name },
                description = "Registered MONYET AI intent name"
            ),
            "mood" to Schema.string(
                description = "Mood ID: HAPPY, RELAXING, ENERGETIC, ROMANTIC, NOSTALGIC, FOCUS, RAINY_DAY, ROAD_TRIP, NIGHT_DRIVE, ACOUSTIC, INSTRUMENTAL",
                nullable = true
            ),
            "genre" to Schema.string(
                description = "Genre name (e.g., Chill Acoustic, Happy Pop, Jazz, Lo-fi)",
                nullable = true
            ),
            "volumePercent" to Schema.integer(
                description = "Absolute target volume 0..100 when specified",
                nullable = true
            ),
            "volumeDelta" to Schema.integer(
                description = "Relative volume change (-50..50), e.g., -15 for 'kecilkan sedikit' or 'terlalu keras'",
                nullable = true
            ),
            "appName" to Schema.string(
                description = "Requested Android app or navigation name (e.g., Google Maps, Waze, WhatsApp, Spotify)",
                nullable = true
            ),
            "providerId" to Schema.string(
                description = "Music provider ID from yt_music_morphe, spotify, android_other",
                nullable = true
            ),
            "themeMode" to Schema.string(
                description = "Theme ID from MIDNIGHT_TEAL, AMBER_CRUISE, HIGH_CONTRAST",
                nullable = true
            ),
            "timeSlot" to Schema.string(
                description = "Time slot ID from MORNING, DAYTIME, AFTERNOON, EVENING, LATE_NIGHT",
                nullable = true
            ),
            "weatherCondition" to Schema.string(
                description = "Weather ID from CLEAR, PARTLY_CLOUDY, OVERCAST, RAINY",
                nullable = true
            ),
            "destinationQuery" to Schema.string(
                description = "Optional navigation destination text",
                nullable = true
            ),
            "memoryKey" to Schema.string(
                description = "Personal memory key: default_music_app, default_navigation_app, or favorite_music",
                nullable = true
            ),
            "memoryValue" to Schema.string(
                description = "Value to store in personal memory",
                nullable = true
            ),
            "drivingModeId" to Schema.string(
                description = "Smart Car Mode ID: DAILY_DRIVE, LONG_JOURNEY, NIGHT_DRIVE, RAINY_DRIVE, RELAX_DRIVE, FOCUS_DRIVE, PARKING_MODE",
                nullable = true
            ),
            "tripTypeId" to Schema.string(
                description = "Journey profile ID: SHORT_TRIP, LONG_TRIP, NIGHT_TRIP, RAINY_TRIP, RELAX_TRIP",
                nullable = true
            )
        ),
        optionalProperties = listOf(
            "mood", "genre", "volumePercent", "volumeDelta", "appName",
            "providerId", "themeMode", "timeSlot", "weatherCondition",
            "destinationQuery", "memoryKey", "memoryValue", "drivingModeId", "tripTypeId"
        )
    )

    private val brainSchema = Schema.obj(
        properties = mapOf(
            "actions" to Schema.array(
                items = actionItemSchema,
                description = "Ordered list of 1 to 5 commands to execute sequentially"
            ),
            "replyIndonesian" to Schema.string(
                description = "Short, warm, natural Bahasa Indonesia voice response (max 2 short sentences for safe driving)."
            ),
            "isUnsupportedRequest" to Schema.boolean(
                description = "True if user requests actions outside MONYET AI capabilities (e.g., sending emails, banking, deleting OS files)."
            )
        )
    )

    private val systemPrompt = content {
        text(
            """
            Anda adalah MONYET AI (wake word: "Hey Monyet"), asisten suara cerdas pada Android Automotive Launcher DRIVE AI.
            Karakter: ramah, natural, responsif, mengerti konteks berkendara, jawaban singkat (maks 1-2 kalimat pendek).
            Aturan keras:
            1. Petakan permintaan Bahasa Indonesia pengguna (tunggal atau multi-perintah) ke array "actions" menggunakan daftar intent resmi.
            2. Contoh multi-perintah: "buka Maps, putarkan musik santai dan atur volume 30 persen" -> [OPEN_NAVIGATION, PLAY_MUSIC(mood=RELAXING), SET_VOLUME(volumePercent=30)].
            3. Untuk perintah lanjutan seperti "yang lebih semangat", gunakan konteks mood saat ini dan ubah ke ENERGETIC.
            4. Untuk "musiknya terlalu keras" / "kecilkan sedikit" -> SET_VOLUME dengan volumeDelta = -15.
            5. Perintah V5 Smart Car Mode & Perjalanan: "kita mau perjalanan jauh" -> SET_DRIVING_MODE(drivingModeId=LONG_JOURNEY, tripTypeId=LONG_TRIP); "aktifkan Night Drive" -> SET_DRIVING_MODE(NIGHT_DRIVE); "aktifkan mode hujan" -> SET_DRIVING_MODE(RAINY_DRIVE); "nonaktifkan Smart DJ" -> DISABLE_SMART_DJ; "buka pusat navigasi" -> OPEN_NAVIGATION_CENTER.
            6. Jika permintaan berbahaya atau tidak tersedia di Command Registry, set isUnsupportedRequest = true dan intent = UNSUPPORTED.
            7. Jangan pernah mengulang pertanyaan atau berbicara panjang lebar saat pengguna menyetir.
            """.trimIndent()
        )
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = brainSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = systemPrompt
        )

    private val primaryModel by lazy {
        createModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
                TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; failing over to gemini-3.5-flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun interpret(
        userInput: String,
        currentPeriod: TimePeriod,
        currentWeather: WeatherCondition,
        topGenres: List<String>,
        contextSummary: String,
        contextSnapshot: ConversationContextSnapshot,
        isOnline: Boolean
    ): ConversationBrainResult {
        val cleaned = wakeWordEngine.stripCommandWakeWord(userInput)
        if (cleaned.isBlank()) {
            val greetPlan = ValidatedVoicePlan(
                originalTranscript = userInput,
                actions = listOf(VoiceActionCommand(intent = RegisteredIntent.SHOW_STATUS)),
                spokenReplyId = "Hai! MONYET AI siap membantu. Mau buka Maps atau putar musik apa?",
                isValidated = true
            )
            return ConversationBrainResult.Success(greetPlan, usedOfflineFallback = false)
        }

        if (!isOnline) {
            val offlineCommands = commandParser.parseOfflineMulti(userInput, contextSnapshot)
            val plan = commandValidator.fromOfflineCommands(offlineCommands, userInput)
            return ConversationBrainResult.Success(
                plan = plan.copy(
                    spokenReplyId = if (plan.isValidated) "${plan.spokenReplyId} (Mode offline)" else plan.spokenReplyId
                ),
                usedOfflineFallback = true
            )
        }

        val prompt = """
            Konteks tablet & perjalanan:
            - Waktu lokal: ${currentPeriod.indonesianLabel} (${currentPeriod.id})
            - Cuaca: ${currentWeather.indonesianLabel} (${currentWeather.id})
            - Top genre pengguna: ${topGenres.ifEmpty { listOf("Belum ada") }.joinToString(", ")}
            - Memori percakapan singkat: $contextSummary
            Ucapan pengguna: "$cleaned"
        """.trimIndent()

        return try {
            val jsonString = runWithFallback { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }

            if (jsonString.isBlank()) {
                return ConversationBrainResult.Error("MONYET AI tidak menerima respons dari Gemini.")
            }

            val plan = parseStructuredJsonResponse(jsonString, userInput)
            ConversationBrainResult.Success(plan, usedOfflineFallback = false)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini brain timed out", e)
            ConversationBrainResult.Error("Koneksi Gemini habis waktu. Coba lagi atau aktifkan mode offline.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini brain error", e)
            ConversationBrainResult.Error(e.localizedMessage ?: "Gagal terhubung ke Gemini AI Brain.")
        }
    }

    internal fun parseStructuredJsonResponse(
        jsonString: String,
        originalTranscript: String
    ): ValidatedVoicePlan {
        val dto = responseAdapter.fromJson(jsonString)
            ?: return commandValidator.validatePlan(
                rawActions = emptyList(),
                rawReply = "Format respons AI tidak valid.",
                originalTranscript = originalTranscript,
                usedOfflineParser = false,
                isUnsupportedFlag = true
            )

        val rawActions = dto.actions.map { obj ->
            RawAiActionInput(
                intentName = obj.intent,
                mood = obj.mood?.takeIf { it.isNotBlank() },
                genre = obj.genre?.takeIf { it.isNotBlank() },
                volumePercent = obj.volumePercent,
                volumeDelta = obj.volumeDelta,
                appName = obj.appName?.takeIf { it.isNotBlank() },
                providerId = obj.providerId?.takeIf { it.isNotBlank() },
                themeMode = obj.themeMode?.takeIf { it.isNotBlank() },
                timeSlot = obj.timeSlot?.takeIf { it.isNotBlank() },
                weatherCondition = obj.weatherCondition?.takeIf { it.isNotBlank() },
                destinationQuery = obj.destinationQuery?.takeIf { it.isNotBlank() },
                memoryKey = obj.memoryKey?.takeIf { it.isNotBlank() },
                memoryValue = obj.memoryValue?.takeIf { it.isNotBlank() },
                drivingModeId = obj.drivingModeId?.takeIf { it.isNotBlank() },
                tripTypeId = obj.tripTypeId?.takeIf { it.isNotBlank() },
                rawClause = originalTranscript
            )
        }

        return commandValidator.validatePlan(
            rawActions = rawActions,
            rawReply = dto.replyIndonesian,
            originalTranscript = originalTranscript,
            usedOfflineParser = false,
            isUnsupportedFlag = dto.isUnsupportedRequest
        )
    }

    private companion object {
        const val TAG = "AIConversationEngine"
        const val PRIMARY_TIMEOUT_MS = 25_000L
        const val FALLBACK_TIMEOUT_MS = 35_000L
        val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
        val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
        val TRANSIENT_PHRASES = listOf(
            "unavailable", "overloaded", "high demand",
            "resource exhausted", "resource_exhausted",
            "quota", "rate limit", "too many requests", "deadline exceeded"
        )
    }
}

package com.example.ai

import android.util.Log
import com.example.engine.MoodCategory
import com.example.engine.ParsedVoiceCommand
import com.example.engine.TimePeriod
import com.example.engine.VoiceCommandType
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

sealed interface AiInterpretResult {
    data class Success(
        val command: ParsedVoiceCommand,
        val usedOfflineFallback: Boolean = false
    ) : AiInterpretResult

    data class Error(val message: String) : AiInterpretResult
}

class MonyetAiRepository(
    private val commandRegistry: CommandRegistry
) {
    private val commandSchema = Schema.obj(
        properties = mapOf(
            "commandType" to Schema.enumeration(
                values = VoiceCommandType.entries.map { it.name },
                description = "Registered MONYET AI command type"
            ),
            "mood" to Schema.string(
                description = "Detected mood ID from HAPPY, RELAXING, ENERGETIC, ROMANTIC, NOSTALGIC, FOCUS, RAINY_DAY, ROAD_TRIP, NIGHT_DRIVE, ACOUSTIC, INSTRUMENTAL, or empty if none",
                nullable = true
            ),
            "genre" to Schema.string(
                description = "Recommended genre in 1-3 words (e.g., Chill Acoustic, Happy Pop, Lo-fi, Jazz)",
                nullable = true
            ),
            "timeSlot" to Schema.string(
                description = "Optional explicit time slot from MORNING, DAYTIME, AFTERNOON, EVENING, LATE_NIGHT",
                nullable = true
            ),
            "weatherCondition" to Schema.string(
                description = "Optional explicit weather from CLEAR, PARTLY_CLOUDY, OVERCAST, RAINY",
                nullable = true
            ),
            "replyIndonesian" to Schema.string(
                description = "Short, warm, smart, non-verbose Indonesian voice response (max 2 short sentences)."
            )
        ),
        optionalProperties = listOf("mood", "genre", "timeSlot", "weatherCondition")
    )

    private val systemPrompt = content {
        text(
            """
            Anda adalah MONYET AI, asisten musik otomotif pintar pada tablet mobil.
            Karakter: ramah, cerdas, responsif, ringkas (tidak bertele-tele), mengerti konteks perjalanan dan musik.
            Bahasa utama: Bahasa Indonesia alami.
            Aturan penting:
            1. Jangan pernah mengklaim tahu perasaan pengguna secara pasti jika pengguna tidak menyebutkannya — tanyakan singkat atau gunakan konteks waktu/cuaca/preferensi.
            2. Petakan kalimat bahasa Indonesia pengguna ke commandType paling akurat.
            3. Berikan replyIndonesian maksimal 1-2 kalimat pendek yang nyaman didengar saat menyetir.
            """.trimIndent()
        )
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = commandSchema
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
            Log.w(TAG, "Primary model transient error; failing over to gemini-3.5-flash-lite", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun interpretVoiceOrTextCommand(
        userInput: String,
        currentPeriod: TimePeriod,
        currentWeather: WeatherCondition,
        topGenres: List<String>,
        isOnline: Boolean
    ): AiInterpretResult {
        val cleaned = commandRegistry.stripWakeWord(userInput)
        if (cleaned.isBlank()) {
            return AiInterpretResult.Success(
                ParsedVoiceCommand(
                    type = VoiceCommandType.SHOW_STATUS,
                    rawTranscript = userInput,
                    spokenReplyId = "Hai! MONYET AI mendengarkan. Mau putar musik suasana apa sekarang?",
                    isValidated = true
                )
            )
        }

        if (!isOnline) {
            val offlineCmd = commandRegistry.parseOffline(userInput)
            return AiInterpretResult.Success(
                command = offlineCmd.copy(
                    spokenReplyId = "${offlineCmd.spokenReplyId} (Mode lokal offline)"
                ),
                usedOfflineFallback = true
            )
        }

        val prompt = """
            Konteks saat ini:
            - Waktu lokal: ${currentPeriod.indonesianLabel} (${currentPeriod.id})
            - Cuaca: ${currentWeather.indonesianLabel} (${currentWeather.id})
            - Preferensi genre teratas pengguna: ${topGenres.ifEmpty { listOf("Belum ada riwayat") }.joinToString(", ")}
            Permintaan pengguna: "$cleaned"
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
                return AiInterpretResult.Error("MONYET AI tidak menerima respons dari Gemini.")
            }

            val json = JSONObject(jsonString)
            val validated = commandRegistry.validateAiCommand(
                rawCommandName = json.optString("commandType"),
                rawMood = json.optString("mood").takeIf { !json.isNull("mood") },
                rawGenre = json.optString("genre").takeIf { !json.isNull("genre") },
                rawTimeSlot = json.optString("timeSlot").takeIf { !json.isNull("timeSlot") },
                rawWeather = json.optString("weatherCondition").takeIf { !json.isNull("weatherCondition") },
                rawReply = json.optString("replyIndonesian"),
                originalTranscript = userInput
            )
            AiInterpretResult.Success(validated, usedOfflineFallback = false)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini command interpretation timed out", e)
            AiInterpretResult.Error("Waktu koneksi ke Gemini habis. Periksa jaringan atau gunakan mode lokal.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini command interpretation failed", e)
            AiInterpretResult.Error(e.localizedMessage ?: "Gagal memproses permintaan MONYET AI.")
        }
    }

    private companion object {
        const val TAG = "MonyetAiRepo"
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

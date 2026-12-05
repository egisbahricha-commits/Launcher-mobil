package com.example.ai

import com.example.engine.MoodCategory
import com.example.engine.MoodEngine
import com.example.engine.ParsedVoiceCommand
import com.example.engine.TimePeriod
import com.example.engine.VoiceCommandType
import com.example.engine.WeatherCondition

/**
 * Validates and normalizes all natural-language intents into registered executable commands.
 * Also provides local offline command parsing when network/Gemini is unavailable.
 */
class CommandRegistry(
    private val moodEngine: MoodEngine
) {
    private val allowedCommands: Set<VoiceCommandType> = VoiceCommandType.entries.toSet()

    fun stripWakeWord(transcript: String): String {
        return transcript
            .replace(Regex("(?i)^\\s*(hey|hai|halo)?\\s*monyet[,.!?:\\s]*"), "")
            .trim()
    }

    fun containsWakeWord(transcript: String): Boolean {
        return Regex("(?i)\\b(hey|hai|halo)\\s+monyet\\b").containsMatchIn(transcript)
    }

    fun validateAiCommand(
        rawCommandName: String?,
        rawMood: String?,
        rawGenre: String?,
        rawTimeSlot: String?,
        rawWeather: String?,
        rawReply: String?,
        originalTranscript: String
    ): ParsedVoiceCommand {
        val commandType = VoiceCommandType.entries.firstOrNull {
            it.name.equals(rawCommandName?.trim(), ignoreCase = true)
        } ?: parseOffline(originalTranscript).type

        if (commandType !in allowedCommands) {
            return ParsedVoiceCommand(
                type = VoiceCommandType.UNKNOWN,
                rawTranscript = originalTranscript,
                spokenReplyId = "Maaf, perintah tersebut belum terdaftar di sistem MONYET AI.",
                isValidated = false
            )
        }

        val localInference = moodEngine.detectMoodAndContext(originalTranscript)
        val validatedMood = MoodCategory.fromId(rawMood) ?: localInference.mood
        val validatedTime = rawTimeSlot?.let { TimePeriod.fromId(it) } ?: localInference.requestedTimePeriod
        val validatedWeather = rawWeather?.let { WeatherCondition.fromId(it) } ?: localInference.requestedWeather
        val safeReply = rawReply?.takeIf { it.isNotBlank() } ?: defaultReplyFor(commandType, validatedMood)

        return ParsedVoiceCommand(
            type = commandType,
            rawTranscript = originalTranscript,
            detectedMood = validatedMood,
            detectedGenre = rawGenre?.takeIf { it.isNotBlank() },
            detectedTimePeriod = validatedTime,
            detectedWeather = validatedWeather,
            spokenReplyId = safeReply,
            isValidated = commandType != VoiceCommandType.UNKNOWN
        )
    }

    fun parseOffline(transcript: String): ParsedVoiceCommand {
        val cleaned = stripWakeWord(transcript).lowercase()
        val inference = moodEngine.detectMoodAndContext(cleaned)

        val type = when {
            "jangan ganti lagu" in cleaned || "tahan lagu" in cleaned || "matikan ganti otomatis" in cleaned ->
                VoiceCommandType.DISABLE_AUTO_SWITCH
            "aktifkan smart dj" in cleaned || "nyalakan smart dj" in cleaned ->
                VoiceCommandType.ENABLE_SMART_DJ
            "matikan smart dj" in cleaned || "nonaktifkan smart dj" in cleaned ->
                VoiceCommandType.DISABLE_SMART_DJ
            "car mode" in cleaned || "mode mobil" in cleaned ->
                VoiceCommandType.OPEN_CAR_MODE
            "lagu favorit" in cleaned || "favoritku" in cleaned || "playlist favorit" in cleaned ->
                VoiceCommandType.PLAY_FAVORITES
            "perjalanan jauh" in cleaned || "road trip" in cleaned ->
                VoiceCommandType.PLAY_ROAD_TRIP
            "musik apa yang cocok" in cleaned || "rekomendasi sekarang" in cleaned || "cocok sekarang" in cleaned ->
                VoiceCommandType.RECOMMEND_NOW
            "ganti ke" in cleaned && inference.mood != null ->
                VoiceCommandType.SWITCH_MOOD
            ("musik pagi" in cleaned || "musik siang" in cleaned || "musik sore" in cleaned || "musik malam" in cleaned) ->
                VoiceCommandType.PLAY_TIME_MUSIC
            inference.mood != null ->
                VoiceCommandType.SET_MOOD
            "status" in cleaned ->
                VoiceCommandType.SHOW_STATUS
            else -> VoiceCommandType.RECOMMEND_NOW
        }

        val resolvedMood = when (type) {
            VoiceCommandType.PLAY_ROAD_TRIP -> MoodCategory.ROAD_TRIP
            else -> inference.mood
        }

        return ParsedVoiceCommand(
            type = type,
            rawTranscript = transcript,
            detectedMood = resolvedMood,
            detectedTimePeriod = inference.requestedTimePeriod,
            detectedWeather = inference.requestedWeather,
            spokenReplyId = defaultReplyFor(type, resolvedMood),
            isValidated = type != VoiceCommandType.UNKNOWN
        )
    }

    private fun defaultReplyFor(type: VoiceCommandType, mood: MoodCategory?): String {
        return when (type) {
            VoiceCommandType.PLAY_TIME_MUSIC -> "Siap, menyiapkan musik yang pas untuk waktu sekarang."
            VoiceCommandType.RECOMMEND_NOW -> "Ini rekomendasi musik terbaik untuk kondisi perjalanan Anda sekarang."
            VoiceCommandType.PLAY_FAVORITES -> "Memilih playlist favorit Anda sekarang."
            VoiceCommandType.SET_MOOD, VoiceCommandType.SWITCH_MOOD ->
                if (mood != null) "Siap, menyesuaikan musik ke suasana ${mood.indonesianLabel}."
                else "Menyesuaikan suasana musik sesuai permintaan Anda."
            VoiceCommandType.PLAY_ROAD_TRIP -> "Mode Road Trip siap, memutar musik perjalanan jauh."
            VoiceCommandType.DISABLE_AUTO_SWITCH -> "Baik, pergantian lagu otomatis dinonaktifkan."
            VoiceCommandType.ENABLE_SMART_DJ -> "MONYET AI Smart DJ diaktifkan."
            VoiceCommandType.DISABLE_SMART_DJ -> "MONYET AI Smart DJ dijeda."
            VoiceCommandType.OPEN_CAR_MODE -> "Membuka tampilan Car Mode."
            VoiceCommandType.SHOW_STATUS -> "Semua sistem Smart DJ siap menemani perjalanan Anda."
            VoiceCommandType.UNKNOWN -> "Maaf, saya belum menangkap perintah musiknya. Bisa ulangi?"
        }
    }
}

package com.example.automation

import com.example.voice.RegisteredIntent
import com.example.voice.VoiceActionCommand
import com.example.voice.ValidatedVoicePlan

/**
 * MONYET AI V5 Domain Bridge:
 * Detects SmartCarMode & Journey commands from natural Indonesian phrases and checks
 * whether a command mutates critical settings requiring explicit user confirmation.
 */
class MonyetAIIntegration {

    fun detectSmartCarModeFromPhrase(text: String): SmartCarMode? {
        val lower = text.lowercase()
        return when {
            "night drive" in lower || "mode malam" in lower -> SmartCarMode.NIGHT_DRIVE
            "rainy drive" in lower || "mode hujan" in lower || "sedang hujan" in lower -> SmartCarMode.RAINY_DRIVE
            "long journey" in lower || "perjalanan jauh" in lower || "antar kota" in lower -> SmartCarMode.LONG_JOURNEY
            "relax drive" in lower || "mode santai" in lower -> SmartCarMode.RELAX_DRIVE
            "focus drive" in lower || "mode fokus" in lower -> SmartCarMode.FOCUS_DRIVE
            "parking mode" in lower || "mode parkir" in lower || "sudah parkir" in lower -> SmartCarMode.PARKING_MODE
            "daily drive" in lower || "mode harian" in lower -> SmartCarMode.DAILY_DRIVE
            else -> null
        }
    }

    fun detectJourneyTripTypeFromPhrase(text: String): JourneyTripType? {
        val lower = text.lowercase()
        return when {
            "perjalanan jauh" in lower || "antar kota" in lower || "long trip" in lower -> JourneyTripType.LONG_TRIP
            "perjalanan malam" in lower || "night trip" in lower -> JourneyTripType.NIGHT_TRIP
            "perjalanan hujan" in lower || "rainy trip" in lower -> JourneyTripType.RAINY_TRIP
            "perjalanan santai" in lower || "relax trip" in lower -> JourneyTripType.RELAX_TRIP
            "perjalanan singkat" in lower || "short trip" in lower -> JourneyTripType.SHORT_TRIP
            else -> null
        }
    }

    /**
     * Sensitive settings changes require explicit user confirmation before mutating automation/preferences.
     */
    fun requiresUserConfirmation(actions: List<VoiceActionCommand>): Boolean {
        return actions.any { cmd ->
            cmd.intent == RegisteredIntent.RESET_MUSIC_PREFERENCES ||
                cmd.intent == RegisteredIntent.DISABLE_AUTO_MUSIC ||
                cmd.intent == RegisteredIntent.DISABLE_CAR_MODE
        }
    }

    fun buildConfirmationDescription(plan: ValidatedVoicePlan): String {
        val labels = plan.actions.joinToString(", ") { it.intent.indonesianTitle }
        return "Konfirmasi MONYET AI V5 untuk menjalankan: $labels?"
    }
}

package com.example.voice

import com.example.engine.MoodCategory

data class ConversationTurn(
    val userQuery: String,
    val primaryIntent: RegisteredIntent,
    val aiReply: String,
    val timestampMs: Long = System.currentTimeMillis()
)

data class ConversationContextSnapshot(
    val currentMood: MoodCategory? = null,
    val currentGenre: String? = null,
    val currentProviderId: String = "yt_music_morphe",
    val currentNavigationApp: String = "Google Maps",
    val currentVolumePercent: Int = 65,
    val lastIntent: RegisteredIntent? = null,
    val recentTurns: List<ConversationTurn> = emptyList()
)

/**
 * Bounded short-term conversation context manager.
 * Keeps only compact structured state and the last [maxTurns] exchanges so prompts remain fast and token-efficient.
 */
class ConversationContextManager(
    private val maxTurns: Int = 6
) {
    private var snapshot = ConversationContextSnapshot()

    fun getSnapshot(): ConversationContextSnapshot = snapshot

    fun syncEnvironment(
        providerId: String,
        navigationAppLabel: String,
        volumePercent: Int,
        activeMood: MoodCategory? = null
    ) {
        snapshot = snapshot.copy(
            currentProviderId = providerId,
            currentNavigationApp = navigationAppLabel,
            currentVolumePercent = volumePercent.coerceIn(0, 100),
            currentMood = activeMood ?: snapshot.currentMood
        )
    }

    fun recordTurn(
        userQuery: String,
        actions: List<VoiceActionCommand>,
        aiReply: String
    ) {
        val lastMusicAction = actions.lastOrNull {
            it.intent in setOf(
                RegisteredIntent.PLAY_MUSIC,
                RegisteredIntent.CHANGE_MOOD,
                RegisteredIntent.ACTIVATE_SMART_DJ
            )
        }
        val lastVolAction = actions.lastOrNull { it.intent == RegisteredIntent.SET_VOLUME }
        val newVol = when {
            lastVolAction?.volumePercent != null -> lastVolAction.volumePercent.coerceIn(0, 100)
            lastVolAction?.volumeDelta != null -> (snapshot.currentVolumePercent + lastVolAction.volumeDelta).coerceIn(0, 100)
            else -> snapshot.currentVolumePercent
        }
        val lastProvider = actions.lastOrNull { !it.providerId.isNullOrBlank() }?.providerId ?: snapshot.currentProviderId
        val primary = actions.firstOrNull()?.intent ?: RegisteredIntent.SHOW_STATUS

        val updatedTurns = (snapshot.recentTurns + ConversationTurn(
            userQuery = userQuery.take(120),
            primaryIntent = primary,
            aiReply = aiReply.take(160)
        )).takeLast(maxTurns)

        snapshot = snapshot.copy(
            currentMood = lastMusicAction?.mood ?: snapshot.currentMood,
            currentGenre = lastMusicAction?.genre ?: snapshot.currentGenre,
            currentProviderId = lastProvider,
            currentVolumePercent = newVol,
            lastIntent = primary,
            recentTurns = updatedTurns
        )
    }

    fun buildCompactPromptSummary(): String {
        val lastTurn = snapshot.recentTurns.lastOrNull()
        return buildString {
            append("Mood aktif: ${snapshot.currentMood?.id ?: "AUTO"}")
            append(", Genre aktif: ${snapshot.currentGenre ?: "AUTO"}")
            append(", Provider: ${snapshot.currentProviderId}")
            append(", Navigasi default: ${snapshot.currentNavigationApp}")
            append(", Volume: ${snapshot.currentVolumePercent}%")
            if (lastTurn != null) {
                append(", Permintaan terakhir: \"${lastTurn.userQuery}\" -> ${lastTurn.primaryIntent.name}")
            }
        }
    }

    fun clear() {
        snapshot = ConversationContextSnapshot()
    }
}

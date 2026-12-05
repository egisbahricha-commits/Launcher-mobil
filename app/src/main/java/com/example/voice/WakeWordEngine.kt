package com.example.voice

import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Pluggable wake-word detection contract.
 * Combines:
 * 1) Local acoustic Voice Activity & two-syllable ("Hey Mon-yet") cadence detector for PCM frames
 *    without streaming background audio to Gemini.
 * 2) Local Indonesian transcript verifier & command splitter (`LocalWakeWordEngine`).
 *
 * Designed so dedicated native KWS models (e.g., Porcupine / Vosk / TFLite) can implement
 * [AcousticWakeWordBackend] cleanly without changing service or UI layers.
 */
interface WakeWordBackend {
    val backendName: String
    fun detectInTranscript(transcript: String, rmsNormalized: Float = 1.0f): WakeWordMatch
}

interface AcousticWakeWordBackend {
    val engineName: String
    fun updateSensitivity(sensitivity: Float)
    fun reset()
    fun processPcmFrame(samples: ShortArray, count: Int, timestampMs: Long = System.currentTimeMillis()): AcousticWakeWordTrigger
}

data class WakeWordMatch(
    val detected: Boolean,
    val matchedPhrase: String? = null,
    val commandRemainder: String = "",
    val confidence: Float = 0f
)

data class AcousticWakeWordTrigger(
    val triggered: Boolean,
    val frameRms: Float = 0f,
    val noiseFloorRms: Float = 0f,
    val confidence: Float = 0f
)

class LocalWakeWordEngine(
    private val sensitivity: Float = 0.7f
) : WakeWordBackend {

    override val backendName: String = "Local Hybrid DSP + Indonesian Matcher"

    private val wakePatterns = listOf(
        Regex("(?i)\\b(hey|hei|hai|he|ey|oke|halo|oi)\\s+monyet(?:\\s+ai)?\\b"),
        Regex("(?i)\\bmonyet\\s+ai\\b")
    )

    private val stripRegex = Regex(
        "(?i)^\\s*(?:(?:hey|hei|hai|he|ey|oke|halo|oi)\\s+)?monyet(?:\\s+ai)?[,.!?:\\s]*"
    )

    override fun detectInTranscript(transcript: String, rmsNormalized: Float): WakeWordMatch {
        val trimmed = transcript.trim()
        if (trimmed.isEmpty()) return WakeWordMatch(detected = false)

        val minEnergy = (1.0f - sensitivity.coerceIn(0.2f, 1.0f)) * 0.1f
        if (rmsNormalized < minEnergy) {
            return WakeWordMatch(detected = false)
        }

        val match = wakePatterns.firstNotNullOfOrNull { it.find(trimmed) }
            ?: return WakeWordMatch(detected = false)

        val remainder = stripCommandWakeWord(trimmed)
        return WakeWordMatch(
            detected = true,
            matchedPhrase = match.value,
            commandRemainder = remainder,
            confidence = sensitivity.coerceIn(0.5f, 1.0f)
        )
    }

    fun stripCommandWakeWord(transcript: String): String {
        return transcript.replace(stripRegex, "").trim()
    }
}

/**
 * Pure Kotlin on-device DSP Voice Activity + Two-Syllable Cadence Gate ("Hey ... Mon-yet").
 * Filters steady car cabin road/engine rumble via adaptive noise-floor tracking and Zero-Crossing Rate,
 * triggering SpeechRecognizer verification only when a speech-like dual-syllable cadence occurs.
 */
class LocalAcousticWakeWordDetector(
    initialSensitivity: Float = 0.7f
) : AcousticWakeWordBackend {

    override val engineName: String = "Local Android DSP VAD + Cadence Gate (Zero Cloud Audio)"

    @Volatile
    private var sensitivity: Float = initialSensitivity.coerceIn(0.25f, 0.98f)

    private var noiseFloor = 220f
    private var burstCount = 0
    private var inActiveBurst = false
    private var activeFrameStreak = 0
    private var silentFrameStreak = 0
    private var firstBurstTimestampMs = 0L
    private var lastTriggerTimestampMs = 0L

    override fun updateSensitivity(sensitivity: Float) {
        this.sensitivity = sensitivity.coerceIn(0.25f, 0.98f)
    }

    override fun reset() {
        burstCount = 0
        inActiveBurst = false
        activeFrameStreak = 0
        silentFrameStreak = 0
        firstBurstTimestampMs = 0L
    }

    override fun processPcmFrame(
        samples: ShortArray,
        count: Int,
        timestampMs: Long
    ): AcousticWakeWordTrigger {
        if (count <= 1) return AcousticWakeWordTrigger(triggered = false)

        // Enforce cooldown so a single utterance doesn't re-trigger immediately
        if (timestampMs - lastTriggerTimestampMs < COOLDOWN_MS) {
            return AcousticWakeWordTrigger(triggered = false, noiseFloorRms = noiseFloor)
        }

        var sumSq = 0.0
        var zeroCrossings = 0
        var prevSign = samples[0] >= 0
        for (i in 0 until count) {
            val s = samples[i].toDouble()
            sumSq += s * s
            if (i > 0) {
                val curSign = samples[i] >= 0
                if (curSign != prevSign) {
                    zeroCrossings++
                    prevSign = curSign
                }
            }
        }
        val rms = sqrt(sumSq / count).toFloat()
        val zcr = zeroCrossings.toFloat() / count.toFloat()

        // Sensitivity adjusts SNR multiplier (higher sensitivity -> lower threshold)
        val snrMultiplier = 4.2f - (sensitivity * 2.1f) // 0.95 -> ~2.2x, 0.7 -> ~2.73x, 0.3 -> ~3.57x
        val speechThreshold = maxOf(MIN_SPEECH_RMS, noiseFloor * snrMultiplier)
        val isVoiceBandZcr = zcr in 0.02f..0.42f
        val isVoicedSpeechFrame = rms >= speechThreshold && isVoiceBandZcr

        if (!isVoicedSpeechFrame) {
            // Slowly adapt cabin noise floor only on non-speech frames
            noiseFloor = (noiseFloor * 0.96f + rms * 0.04f).coerceIn(80f, 1800f)
        }

        if (isVoicedSpeechFrame) {
            silentFrameStreak = 0
            activeFrameStreak++
            if (!inActiveBurst && activeFrameStreak >= MIN_BURST_FRAMES) {
                inActiveBurst = true
                if (burstCount == 0 || (timestampMs - firstBurstTimestampMs) > MAX_PHRASE_WINDOW_MS) {
                    burstCount = 1
                    firstBurstTimestampMs = timestampMs
                } else {
                    burstCount++
                }
            }
        } else {
            activeFrameStreak = 0
            silentFrameStreak++
            if (inActiveBurst && silentFrameStreak >= MIN_GAP_FRAMES) {
                inActiveBurst = false
            }
            if (burstCount > 0 && (timestampMs - firstBurstTimestampMs) > MAX_PHRASE_WINDOW_MS) {
                reset()
            }
        }

        // Trigger once two speech bursts ("Hey" + "Monyet") occur within the phrase window
        if (burstCount >= 2 && (timestampMs - firstBurstTimestampMs) in MIN_PHRASE_WINDOW_MS..MAX_PHRASE_WINDOW_MS) {
            val confidence = ((rms / (speechThreshold + 1f)) * 0.4f + sensitivity * 0.5f).coerceIn(0.5f, 0.99f)
            lastTriggerTimestampMs = timestampMs
            reset()
            return AcousticWakeWordTrigger(
                triggered = true,
                frameRms = rms,
                noiseFloorRms = noiseFloor,
                confidence = confidence
            )
        }

        return AcousticWakeWordTrigger(
            triggered = false,
            frameRms = rms,
            noiseFloorRms = noiseFloor,
            confidence = abs(rms / (speechThreshold + 1f)).coerceIn(0f, 1f)
        )
    }

    private companion object {
        const val MIN_SPEECH_RMS = 420f
        const val MIN_BURST_FRAMES = 3      // ~60ms voiced burst
        const val MIN_GAP_FRAMES = 2        // ~40ms inter-word dip
        const val MIN_PHRASE_WINDOW_MS = 140L
        const val MAX_PHRASE_WINDOW_MS = 1_650L
        const val COOLDOWN_MS = 2_500L
    }
}

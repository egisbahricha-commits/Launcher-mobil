package com.example.voice

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

interface AudioFocusBridge {
    fun requestDuckingFocus(): Boolean
    fun abandonFocus()
}

interface TtsDriver {
    fun setSpeechRate(rate: Float)
    fun speakSegment(text: String, volumeNormalized: Float, utteranceId: String, flushQueue: Boolean)
    fun playPause(durationMs: Long, utteranceId: String)
    fun stop()
    fun shutdown()
}

data class TtsPlaybackState(
    val isReady: Boolean = false,
    val isSpeaking: Boolean = false,
    val hasAudioFocus: Boolean = false,
    val settings: TtsVoiceSettings = TtsVoiceSettings()
)

class AndroidAudioFocusBridge(context: Context) : AudioFocusBridge {
    private val audioManager = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private var focusRequest: AudioFocusRequest? = null
    private val legacyListener = AudioManager.OnAudioFocusChangeListener { }

    override fun requestDuckingFocus(): Boolean {
        val am = audioManager ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANT)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(attrs)
                .setWillPauseWhenDucked(false)
                .setOnAudioFocusChangeListener(legacyListener)
                .build()
            focusRequest = req
            am.requestAudioFocus(req) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        } else {
            @Suppress("DEPRECATION")
            am.requestAudioFocus(
                legacyListener,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
            ) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        }
    }

    override fun abandonFocus() {
        val am = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest?.let { am.abandonAudioFocusRequest(it) }
            focusRequest = null
        } else {
            @Suppress("DEPRECATION")
            am.abandonAudioFocus(legacyListener)
        }
    }
}

class AndroidTtsDriver(
    context: Context,
    private val onReadyChanged: (Boolean) -> Unit,
    private val onUtteranceStart: (String) -> Unit,
    private val onUtteranceFinish: (String) -> Unit
) : TtsDriver {
    private var tts: TextToSpeech? = null

    init {
        try {
            tts = TextToSpeech(context.applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    val indonesian = Locale.forLanguageTag("id-ID")
                    val res = tts?.setLanguage(indonesian)
                    if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                        tts?.setLanguage(Locale.getDefault())
                    }
                    tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            onUtteranceStart(utteranceId.orEmpty())
                        }

                        override fun onDone(utteranceId: String?) {
                            onUtteranceFinish(utteranceId.orEmpty())
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            onUtteranceFinish(utteranceId.orEmpty())
                        }
                    })
                    onReadyChanged(true)
                } else {
                    onReadyChanged(false)
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to initialize TextToSpeech", e)
            onReadyChanged(false)
        }
    }

    override fun setSpeechRate(rate: Float) {
        tts?.setSpeechRate(rate.coerceIn(0.6f, 1.6f))
    }

    override fun speakSegment(text: String, volumeNormalized: Float, utteranceId: String, flushQueue: Boolean) {
        val params = Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, volumeNormalized.coerceIn(0f, 1f))
        }
        val queueMode = if (flushQueue) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
        tts?.speak(text, queueMode, params, utteranceId)
    }

    override fun playPause(durationMs: Long, utteranceId: String) {
        if (durationMs > 0L) {
            tts?.playSilentUtterance(durationMs.coerceIn(50L, 1500L), TextToSpeech.QUEUE_ADD, utteranceId)
        }
    }

    override fun stop() {
        try {
            tts?.stop()
        } catch (_: Exception) {
        }
    }

    override fun shutdown() {
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Exception) {
        }
        tts = null
    }

    private companion object {
        const val TAG = "AndroidTtsDriver"
    }
}

/**
 * Indonesian driving-safe Text-to-Speech engine with configurable rate, volume, sentence pause,
 * and automatic Android Audio Focus ducking so music playback lowers smoothly during AI speech.
 */
class TextToSpeechEngine(
    private val audioFocusBridge: AudioFocusBridge,
    driverFactory: ((Boolean) -> Unit, (String) -> Unit, (String) -> Unit) -> TtsDriver
) {
    private val _state = MutableStateFlow(TtsPlaybackState())
    val state: StateFlow<TtsPlaybackState> = _state.asStateFlow()

    private var lastTerminalUtteranceId: String? = null

    private val driver: TtsDriver = driverFactory(
        { ready -> _state.value = _state.value.copy(isReady = ready) },
        { _ -> _state.value = _state.value.copy(isSpeaking = true) },
        { utteranceId ->
            if (utteranceId == lastTerminalUtteranceId || utteranceId.isEmpty()) {
                audioFocusBridge.abandonFocus()
                _state.value = _state.value.copy(isSpeaking = false, hasAudioFocus = false)
            }
        }
    )

    constructor(context: Context) : this(
        audioFocusBridge = AndroidAudioFocusBridge(context),
        driverFactory = { onReady, onStart, onDone ->
            AndroidTtsDriver(context, onReady, onStart, onDone)
        }
    )

    fun updateSettings(settings: TtsVoiceSettings) {
        val clamped = settings.copy(
            speechRate = settings.speechRate.coerceIn(0.6f, 1.6f),
            volumePercent = settings.volumePercent.coerceIn(0, 100),
            pauseMs = settings.pauseMs.coerceIn(0L, 1200L)
        )
        _state.value = _state.value.copy(settings = clamped)
        driver.setSpeechRate(clamped.speechRate)
        if (!clamped.enabled) {
            stop()
        }
    }

    fun speak(text: String) {
        val current = _state.value
        val cleaned = text.trim()
        if (!current.settings.enabled || !current.isReady || cleaned.isBlank()) return

        val focusGranted = audioFocusBridge.requestDuckingFocus()
        driver.setSpeechRate(current.settings.speechRate)

        val sentences = cleaned
            .split(Regex("(?<=[.!?])\\s+"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .ifEmpty { listOf(cleaned) }

        val volumeNorm = current.settings.volumePercent / 100f
        val batchPrefix = "monyet_${System.nanoTime()}"
        val terminalId = "${batchPrefix}_end"
        lastTerminalUtteranceId = terminalId

        _state.value = current.copy(isSpeaking = true, hasAudioFocus = focusGranted)

        sentences.forEachIndexed { idx, sentence ->
            val isFirst = idx == 0
            val isLast = idx == sentences.lastIndex
            val uttId = if (isLast && current.settings.pauseMs <= 0L) terminalId else "${batchPrefix}_s$idx"
            driver.speakSegment(
                text = sentence,
                volumeNormalized = volumeNorm,
                utteranceId = uttId,
                flushQueue = isFirst
            )
            if (!isLast && current.settings.pauseMs > 0L) {
                driver.playPause(current.settings.pauseMs, "${batchPrefix}_p$idx")
            } else if (isLast && current.settings.pauseMs > 0L) {
                driver.playPause(50L, terminalId)
            }
        }
    }

    fun stop() {
        driver.stop()
        audioFocusBridge.abandonFocus()
        _state.value = _state.value.copy(isSpeaking = false, hasAudioFocus = false)
    }

    fun release() {
        stop()
        driver.shutdown()
    }
}

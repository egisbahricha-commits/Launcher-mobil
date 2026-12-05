package com.example.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class SttState(
    val isListening: Boolean = false,
    val partialTranscript: String = "",
    val rmsNormalized: Float = 0f,
    val hasPermission: Boolean = false,
    val isRecognizerAvailable: Boolean = false,
    val errorMessage: String? = null
)

sealed class SttSessionOutcome {
    data class Transcript(val text: String, val triggeredByWakeWord: Boolean, val remainderCommand: String) : SttSessionOutcome()
    data class Error(val message: String, val recoverable: Boolean) : SttSessionOutcome()
    data object TimedOut : SttSessionOutcome()
}

/**
 * V4 Bahasa Indonesia ("id-ID") Speech-to-Text engine.
 * Works strictly on-demand (after WakeWordDetectionService trigger or Push-to-Talk),
 * enforces a configurable listening timeout watchdog, and coordinates exclusive mic access
 * through [MicrophoneManager] and [VoicePermissionManager].
 */
class SpeechToTextEngine(
    private val context: Context,
    private val wakeWordEngine: WakeWordBackend,
    private val permissionManager: VoicePermissionManager,
    private val microphoneManager: MicrophoneManager,
    private val onOutcome: (SttSessionOutcome) -> Unit
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var timeoutJob: Job? = null
    private var speechRecognizer: SpeechRecognizer? = null
    private var sessionActive = false

    private val _state = MutableStateFlow(
        SttState(
            hasPermission = permissionManager.hasRecordAudioPermission(),
            isRecognizerAvailable = permissionManager.isSpeechRecognitionAvailable()
        )
    )
    val state: StateFlow<SttState> = _state.asStateFlow()

    fun hasMicPermission(): Boolean = permissionManager.hasRecordAudioPermission()

    fun refreshCapabilities() {
        _state.value = _state.value.copy(
            hasPermission = permissionManager.hasRecordAudioPermission(),
            isRecognizerAvailable = permissionManager.isSpeechRecognitionAvailable()
        )
    }

    fun startCommandSession(
        languageTag: String = "id-ID",
        timeoutMs: Long = 7_000L,
        promptHint: String = "Silakan ucapkan perintah..."
    ): Boolean {
        refreshCapabilities()
        if (!permissionManager.hasRecordAudioPermission()) {
            val msg = "Izin mikrofon diperlukan untuk menggunakan suara MONYET AI."
            _state.value = _state.value.copy(isListening = false, errorMessage = msg)
            onOutcome(SttSessionOutcome.Error(msg, recoverable = false))
            return false
        }
        if (!permissionManager.isSpeechRecognitionAvailable()) {
            val msg = "Layanan SpeechRecognizer Google/sistem tidak tersedia di perangkat ini."
            _state.value = _state.value.copy(isListening = false, errorMessage = msg)
            onOutcome(SttSessionOutcome.Error(msg, recoverable = false))
            return false
        }
        if (!microphoneManager.acquireForStt()) {
            val msg = "Mikrofon sedang digunakan panggilan telepon atau aplikasi lain."
            _state.value = _state.value.copy(isListening = false, errorMessage = msg)
            onOutcome(SttSessionOutcome.Error(msg, recoverable = true))
            return false
        }

        destroyRecognizerOnly()
        cancelTimeoutWatchdog()
        sessionActive = true

        val clampedTimeoutMs = timeoutMs.coerceIn(3_500L, 15_000L)
        timeoutJob = scope.launch {
            delay(clampedTimeoutMs)
            if (sessionActive) {
                sessionActive = false
                destroyRecognizerOnly()
                microphoneManager.releaseFromStt()
                val msg = "Waktu tunggu habis (${clampedTimeoutMs / 1000} detik), tidak ada perintah terdengar."
                _state.value = _state.value.copy(
                    isListening = false,
                    rmsNormalized = 0f,
                    errorMessage = msg
                )
                onOutcome(SttSessionOutcome.TimedOut)
            }
        }

        try {
            val recognizer = SpeechRecognizer.createSpeechRecognizer(context.applicationContext).apply {
                setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        if (!sessionActive) return
                        _state.value = _state.value.copy(
                            isListening = true,
                            errorMessage = null,
                            partialTranscript = promptHint
                        )
                    }

                    override fun onBeginningOfSpeech() {}

                    override fun onRmsChanged(rmsdB: Float) {
                        if (!sessionActive) return
                        val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                        _state.value = _state.value.copy(rmsNormalized = normalized)
                    }

                    override fun onBufferReceived(buffer: ByteArray?) {}

                    override fun onEndOfSpeech() {
                        _state.value = _state.value.copy(isListening = false, rmsNormalized = 0f)
                    }

                    override fun onError(error: Int) {
                        if (!sessionActive) return
                        finishSession()
                        val msg = mapSpeechError(error)
                        val recoverable = error == SpeechRecognizer.ERROR_NO_MATCH ||
                            error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT ||
                            error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY
                        _state.value = _state.value.copy(
                            isListening = false,
                            rmsNormalized = 0f,
                            errorMessage = msg
                        )
                        if (error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
                            onOutcome(SttSessionOutcome.TimedOut)
                        } else {
                            onOutcome(SttSessionOutcome.Error(msg, recoverable = recoverable))
                        }
                    }

                    override fun onResults(results: Bundle?) {
                        if (!sessionActive) return
                        finishSession()
                        val best = results
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull()
                            .orEmpty()
                            .trim()
                        _state.value = _state.value.copy(
                            isListening = false,
                            rmsNormalized = 0f,
                            partialTranscript = best
                        )
                        if (best.isBlank()) {
                            onOutcome(SttSessionOutcome.TimedOut)
                            return
                        }
                        val wakeMatch = wakeWordEngine.detectInTranscript(best, 1.0f)
                        val remainder = if (wakeMatch.detected) wakeMatch.commandRemainder else best
                        onOutcome(
                            SttSessionOutcome.Transcript(
                                text = best,
                                triggeredByWakeWord = wakeMatch.detected,
                                remainderCommand = remainder
                            )
                        )
                    }

                    override fun onPartialResults(partialResults: Bundle?) {
                        if (!sessionActive) return
                        val partial = partialResults
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull()
                            .orEmpty()
                        if (partial.isNotBlank()) {
                            _state.value = _state.value.copy(partialTranscript = partial)
                        }
                    }

                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })
            }
            speechRecognizer = recognizer
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, languageTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1_800L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 600L)
            }
            recognizer.startListening(intent)
            return true
        } catch (e: Exception) {
            Log.e(TAG, "Failed starting SpeechRecognizer", e)
            finishSession()
            val msg = "Tidak dapat memulai mikrofon: ${e.localizedMessage ?: "kesalahan sistem"}"
            _state.value = _state.value.copy(
                isListening = false,
                rmsNormalized = 0f,
                errorMessage = msg
            )
            onOutcome(SttSessionOutcome.Error(msg, recoverable = false))
            return false
        }
    }

    fun clearError() {
        _state.value = _state.value.copy(errorMessage = null)
    }

    fun stop() {
        finishSession()
        _state.value = _state.value.copy(
            isListening = false,
            rmsNormalized = 0f
        )
    }

    private fun finishSession() {
        sessionActive = false
        cancelTimeoutWatchdog()
        destroyRecognizerOnly()
        microphoneManager.releaseFromStt()
    }

    private fun cancelTimeoutWatchdog() {
        timeoutJob?.cancel()
        timeoutJob = null
    }

    private fun destroyRecognizerOnly() {
        try {
            speechRecognizer?.stopListening()
            speechRecognizer?.destroy()
        } catch (_: Exception) {
        }
        speechRecognizer = null
    }

    fun release() {
        stop()
        scope.cancel()
    }

    fun mapSpeechError(code: Int): String = when (code) {
        SpeechRecognizer.ERROR_AUDIO -> "Gagal merekam audio dari mikrofon."
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Izin mikrofon belum aktif."
        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
            "Pengenalan suara jaringan gagal; cek koneksi atau paket bahasa offline Indonesia."
        SpeechRecognizer.ERROR_NO_MATCH ->
            "Suara tidak dikenali. Ucapkan dengan jelas, mis. 'putar musik santai'."
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
            "Tidak ada suara terdeteksi sebelum batas waktu berakhir."
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY ->
            "Pengenalan suara sedang sibuk, mencoba memulihkan."
        else -> "Pengenalan suara berhenti (kode $code)."
    }

    private companion object {
        const val TAG = "SpeechToTextEngine"
    }
}

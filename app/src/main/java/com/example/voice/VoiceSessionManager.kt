package com.example.voice

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

interface WakeServiceGateway {
    fun startStandby(sensitivity: Float): Boolean
    fun pauseForStt()
    fun resumeStandby(sensitivity: Float): Boolean
    fun updateSensitivity(sensitivity: Float)
    fun stop()
}

interface SttGateway {
    fun startCommandSession(languageTag: String, timeoutMs: Long, promptHint: String): Boolean
    fun stop()
}

interface TtsGateway {
    fun speak(text: String)
    fun stop()
    fun isCurrentlySpeaking(): Boolean
}

data class VoiceSessionState(
    val phase: AssistantInteractionState = AssistantInteractionState.IDLE,
    val config: VoiceSessionConfig = VoiceSessionConfig(),
    val statusDetail: String? = null,
    val lastHeardTranscript: String = "",
    val lastTriggerSource: String = ""
)

/**
 * V4 11-Step Voice Session Orchestrator:
 * Standby -> Wake Word Detected ("Hey Monyet") -> Short TTS Greeting ->
 * Listen with configurable timeout -> STT -> AI/Gemini -> Validate -> Execute ->
 * Speak response -> Return cleanly to Standby (if Always Ready) or Idle (Push-to-Talk).
 */
class VoiceSessionManager(
    private val scope: CoroutineScope,
    private val wakeService: WakeServiceGateway,
    private val sttGateway: SttGateway,
    private val ttsGateway: TtsGateway,
    private val onDispatchCommand: (transcript: String, fromWakeWord: Boolean) -> Unit
) {
    private val _state = MutableStateFlow(VoiceSessionState())
    val state: StateFlow<VoiceSessionState> = _state.asStateFlow()

    private var activeFlowJob: Job? = null
    private var lastTriggerAtMs: Long = 0L

    fun updateConfig(newConfig: VoiceSessionConfig, aiEnabled: Boolean, hasMicPermission: Boolean) {
        val clamped = newConfig.copy(
            sensitivity = newConfig.sensitivity.coerceIn(0.25f, 0.98f),
            listeningTimeoutMs = newConfig.listeningTimeoutMs.coerceIn(3_500L, 15_000L)
        )
        _state.value = _state.value.copy(config = clamped)
        wakeService.updateSensitivity(clamped.sensitivity)

        if (!aiEnabled) {
            activeFlowJob?.cancel()
            sttGateway.stop()
            ttsGateway.stop()
            wakeService.stop()
            _state.value = _state.value.copy(
                phase = AssistantInteractionState.DISABLED,
                statusDetail = "MONYET AI dinonaktifkan."
            )
            return
        }

        if (clamped.alwaysReadyEnabled && clamped.wakeWordEnabled && hasMicPermission) {
            val currentPhase = _state.value.phase
            if (currentPhase == AssistantInteractionState.IDLE ||
                currentPhase == AssistantInteractionState.DISABLED ||
                currentPhase == AssistantInteractionState.STANDBY ||
                currentPhase == AssistantInteractionState.ERROR
            ) {
                armStandbyIfEligible()
            }
        } else {
            wakeService.stop()
            if (_state.value.phase == AssistantInteractionState.STANDBY ||
                _state.value.phase == AssistantInteractionState.DISABLED
            ) {
                _state.value = _state.value.copy(
                    phase = AssistantInteractionState.IDLE,
                    statusDetail = if (!hasMicPermission && clamped.alwaysReadyEnabled) {
                        "Izin mikrofon diperlukan untuk Always Ready."
                    } else {
                        null
                    }
                )
            }
        }
    }

    fun onWakeWordTriggerDetected(confidence: Float, nowMs: Long = System.currentTimeMillis()) {
        val cfg = _state.value.config
        if (!cfg.alwaysReadyEnabled || !cfg.wakeWordEnabled) return
        if (_state.value.phase == AssistantInteractionState.DISABLED) return
        if (_state.value.phase == AssistantInteractionState.LISTENING ||
            _state.value.phase == AssistantInteractionState.WAKE_WORD_DETECTED ||
            _state.value.phase == AssistantInteractionState.PROCESSING ||
            _state.value.phase == AssistantInteractionState.EXECUTING
        ) {
            return
        }
        if (nowMs - lastTriggerAtMs < TRIGGER_DEBOUNCE_MS) return
        lastTriggerAtMs = nowMs

        activeFlowJob?.cancel()
        activeFlowJob = scope.launch {
            wakeService.pauseForStt()
            ttsGateway.stop()
            _state.value = _state.value.copy(
                phase = AssistantInteractionState.WAKE_WORD_DETECTED,
                statusDetail = "\"Hey Monyet\" terdeteksi (${(confidence * 100).toInt()}%)...",
                lastTriggerSource = "Wake Word"
            )

            if (cfg.voiceResponseEnabled) {
                ttsGateway.speak("Ya, ada yang bisa saya bantu?")
                // Give TTS a brief window to start and complete cleanly before acquiring mic
                delay(180L)
                var waitedMs = 0L
                while (ttsGateway.isCurrentlySpeaking() && waitedMs < MAX_GREETING_WAIT_MS) {
                    delay(100L)
                    waitedMs += 100L
                }
                ttsGateway.stop()
            }

            beginSttListening(fromWakeWord = true)
        }
    }

    fun startPushToTalk(): Boolean {
        val cfg = _state.value.config
        if (!cfg.pushToTalkEnabled || _state.value.phase == AssistantInteractionState.DISABLED) {
            return false
        }
        activeFlowJob?.cancel()
        wakeService.pauseForStt()
        ttsGateway.stop()
        _state.value = _state.value.copy(lastTriggerSource = "Push-to-Talk")
        return beginSttListening(fromWakeWord = false)
    }

    private fun beginSttListening(fromWakeWord: Boolean): Boolean {
        val cfg = _state.value.config
        _state.value = _state.value.copy(
            phase = AssistantInteractionState.LISTENING,
            statusDetail = if (fromWakeWord) "Silakan ucapkan perintah Anda..." else "Mendengarkan Push-to-Talk..."
        )
        val started = sttGateway.startCommandSession(
            languageTag = cfg.languageTag,
            timeoutMs = cfg.listeningTimeoutMs,
            promptHint = "Mendengarkan perintah Bahasa Indonesia..."
        )
        if (!started) {
            _state.value = _state.value.copy(
                phase = AssistantInteractionState.ERROR,
                statusDetail = "Tidak dapat membuka mikrofon untuk Speech-to-Text."
            )
            scheduleReturnToStandby(delayMs = 1_500L)
        }
        return started
    }

    fun handleSttOutcome(outcome: SttSessionOutcome) {
        when (outcome) {
            is SttSessionOutcome.Transcript -> {
                val cmd = outcome.remainderCommand.trim()
                if (outcome.triggeredByWakeWord && cmd.isBlank()) {
                    // User only spoke "Hey Monyet" without the follow-up command yet; prompt & listen once more
                    activeFlowJob?.cancel()
                    activeFlowJob = scope.launch {
                        if (_state.value.config.voiceResponseEnabled) {
                            ttsGateway.speak("Ya, silakan sebutkan perintahnya.")
                            delay(150L)
                            var waited = 0L
                            while (ttsGateway.isCurrentlySpeaking() && waited < MAX_GREETING_WAIT_MS) {
                                delay(100L)
                                waited += 100L
                            }
                            ttsGateway.stop()
                        }
                        beginSttListening(fromWakeWord = true)
                    }
                    return
                }

                val effectiveTranscript = cmd.ifBlank { outcome.text }
                _state.value = _state.value.copy(
                    phase = AssistantInteractionState.PROCESSING,
                    lastHeardTranscript = outcome.text,
                    statusDetail = "Memproses: \"$effectiveTranscript\""
                )
                onDispatchCommand(effectiveTranscript, outcome.triggeredByWakeWord)
            }

            is SttSessionOutcome.TimedOut -> {
                _state.value = _state.value.copy(
                    phase = AssistantInteractionState.ERROR,
                    statusDetail = "Batas waktu mendengarkan habis. Kembali ke mode siaga."
                )
                scheduleReturnToStandby(delayMs = 1_200L)
            }

            is SttSessionOutcome.Error -> {
                _state.value = _state.value.copy(
                    phase = AssistantInteractionState.ERROR,
                    statusDetail = outcome.message
                )
                scheduleReturnToStandby(delayMs = 1_500L)
            }
        }
    }

    fun markProcessing(detail: String = "Memahami konteks & perintah...") {
        if (_state.value.phase == AssistantInteractionState.DISABLED) return
        _state.value = _state.value.copy(
            phase = AssistantInteractionState.PROCESSING,
            statusDetail = detail
        )
    }

    fun markExecuting(detail: String = "Menjalankan perintah...") {
        if (_state.value.phase == AssistantInteractionState.DISABLED) return
        _state.value = _state.value.copy(
            phase = AssistantInteractionState.EXECUTING,
            statusDetail = detail
        )
    }

    fun markSpeakingAndComplete(spokenReply: String) {
        if (_state.value.phase == AssistantInteractionState.DISABLED) return
        activeFlowJob?.cancel()
        activeFlowJob = scope.launch {
            val cfg = _state.value.config
            if (cfg.voiceResponseEnabled && spokenReply.isNotBlank()) {
                _state.value = _state.value.copy(
                    phase = AssistantInteractionState.SPEAKING,
                    statusDetail = spokenReply
                )
                ttsGateway.speak(spokenReply)
                delay(180L)
                var waited = 0L
                while (ttsGateway.isCurrentlySpeaking() && waited < MAX_RESPONSE_SPEECH_WAIT_MS) {
                    delay(120L)
                    waited += 120L
                }
            }
            armStandbyIfEligible()
        }
    }

    fun markErrorAndRecover(message: String) {
        if (_state.value.phase == AssistantInteractionState.DISABLED) return
        _state.value = _state.value.copy(
            phase = AssistantInteractionState.ERROR,
            statusDetail = message
        )
        scheduleReturnToStandby(delayMs = 1_400L)
    }

    fun stopActiveInteraction() {
        activeFlowJob?.cancel()
        sttGateway.stop()
        ttsGateway.stop()
        armStandbyIfEligible()
    }

    fun onCarBluetoothConnected(hasMicPermission: Boolean) {
        val cfg = _state.value.config
        if (cfg.carBluetoothStandbyEnabled && cfg.wakeWordEnabled && hasMicPermission) {
            _state.value = _state.value.copy(
                config = cfg.copy(alwaysReadyEnabled = true)
            )
            armStandbyIfEligible()
        }
    }

    fun onCarBluetoothDisconnected() {
        val cfg = _state.value.config
        when (cfg.bluetoothDisconnectBehavior) {
            BluetoothDisconnectBehavior.PAUSE_WAKE_WORD -> {
                _state.value = _state.value.copy(
                    config = cfg.copy(alwaysReadyEnabled = false)
                )
                activeFlowJob?.cancel()
                sttGateway.stop()
                wakeService.stop()
                _state.value = _state.value.copy(
                    phase = AssistantInteractionState.IDLE,
                    statusDetail = "Bluetooth mobil terputus; Wake Word dinonaktifkan untuk hemat baterai."
                )
            }
            BluetoothDisconnectBehavior.KEEP_STANDBY -> {
                armStandbyIfEligible()
            }
        }
    }

    fun armStandbyIfEligible() {
        val cfg = _state.value.config
        if (_state.value.phase == AssistantInteractionState.DISABLED) return
        if (cfg.alwaysReadyEnabled && cfg.wakeWordEnabled) {
            val ok = wakeService.resumeStandby(cfg.sensitivity) || wakeService.startStandby(cfg.sensitivity)
            _state.value = if (ok) {
                _state.value.copy(
                    phase = AssistantInteractionState.STANDBY,
                    statusDetail = "Siap dipanggil \"Hey Monyet\""
                )
            } else {
                _state.value.copy(
                    phase = AssistantInteractionState.IDLE,
                    statusDetail = "Wake Word dibatasi sistem; ketuk mikrofon Push-to-Talk."
                )
            }
        } else {
            wakeService.stop()
            _state.value = _state.value.copy(
                phase = AssistantInteractionState.IDLE,
                statusDetail = null
            )
        }
    }

    private fun scheduleReturnToStandby(delayMs: Long) {
        activeFlowJob?.cancel()
        activeFlowJob = scope.launch {
            delay(delayMs)
            armStandbyIfEligible()
        }
    }

    private companion object {
        const val TRIGGER_DEBOUNCE_MS = 1_800L
        const val MAX_GREETING_WAIT_MS = 2_400L
        const val MAX_RESPONSE_SPEECH_WAIT_MS = 9_000L
    }
}

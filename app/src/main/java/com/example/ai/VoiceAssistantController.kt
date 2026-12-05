package com.example.ai

import android.content.Context
import com.example.voice.AssistantInteractionState
import com.example.voice.LocalWakeWordEngine
import com.example.voice.MicOwnership
import com.example.voice.SpeechToTextEngine
import com.example.voice.SttGateway
import com.example.voice.TextToSpeechEngine
import com.example.voice.TtsGateway
import com.example.voice.TtsVoiceSettings
import com.example.voice.VoiceHardwareCoordinator
import com.example.voice.VoicePermissionSnapshot
import com.example.voice.VoiceSessionConfig
import com.example.voice.VoiceSessionManager
import com.example.voice.WakeServiceGateway
import com.example.voice.WakeWordDetectionService
import com.example.voice.WakeWordServiceBus
import com.example.voice.WakeWordServiceEvent
import com.example.voice.WakeWordServiceHealth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class VoiceUiStatus(
    val interactionState: AssistantInteractionState = AssistantInteractionState.IDLE,
    val isListening: Boolean = false,
    val isSpeaking: Boolean = false,
    val isWakeWordLoopActive: Boolean = false,
    val serviceHealth: WakeWordServiceHealth = WakeWordServiceHealth.STOPPED,
    val serviceHealthDetail: String? = null,
    val micOwnership: MicOwnership = MicOwnership.NONE,
    val rmsNormalized: Float = 0f,
    val partialTranscript: String = "",
    val hasRecordAudioPermission: Boolean = false,
    val hasPostNotificationsPermission: Boolean = true,
    val speechRecognitionAvailable: Boolean = false,
    val isExternalMicBusy: Boolean = false,
    val permissionRestrictionReason: String? = null,
    val ttsReady: Boolean = false,
    val voiceOutputEnabled: Boolean = true,
    val hasAudioFocus: Boolean = false,
    val ttsSettings: TtsVoiceSettings = TtsVoiceSettings(),
    val sessionConfig: VoiceSessionConfig = VoiceSessionConfig(),
    val wakeWordBackendName: String = "Local DSP VAD + Cadence Gate (Zero Cloud Audio)",
    val statusDetail: String? = null,
    val errorNote: String? = null
)

/**
 * V4 Facade coordinating VoicePermissionManager, MicrophoneManager, WakeWordDetectionService,
 * SpeechToTextEngine, TextToSpeechEngine, and VoiceSessionManager.
 */
class VoiceAssistantController(
    private val context: Context,
    private val onTranscriptFinalized: (transcript: String, fromWakeWord: Boolean) -> Unit
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val permissionManager = VoiceHardwareCoordinator.permissionManager(context)
    val microphoneManager = VoiceHardwareCoordinator.microphoneManager(context)
    val wakeWordEngine = LocalWakeWordEngine()
    val ttsEngine = TextToSpeechEngine(context)

    private lateinit var sessionManager: VoiceSessionManager

    val sttEngine = SpeechToTextEngine(
        context = context,
        wakeWordEngine = wakeWordEngine,
        permissionManager = permissionManager,
        microphoneManager = microphoneManager,
        onOutcome = { outcome ->
            sessionManager.handleSttOutcome(outcome)
        }
    )

    private val _permissionSnapshot = MutableStateFlow(permissionManager.inspectCapabilities())

    init {
        sessionManager = VoiceSessionManager(
            scope = scope,
            wakeService = object : WakeServiceGateway {
                override fun startStandby(sensitivity: Float): Boolean {
                    return WakeWordDetectionService.startStandby(context, sensitivity)
                }

                override fun pauseForStt() {
                    WakeWordDetectionService.pauseForStt(context)
                }

                override fun resumeStandby(sensitivity: Float): Boolean {
                    return WakeWordDetectionService.resumeStandby(context, sensitivity)
                }

                override fun updateSensitivity(sensitivity: Float) {
                    WakeWordDetectionService.updateSensitivity(context, sensitivity)
                }

                override fun stop() {
                    WakeWordDetectionService.stop(context)
                }
            },
            sttGateway = object : SttGateway {
                override fun startCommandSession(languageTag: String, timeoutMs: Long, promptHint: String): Boolean {
                    return sttEngine.startCommandSession(languageTag, timeoutMs, promptHint)
                }

                override fun stop() {
                    sttEngine.stop()
                }
            },
            ttsGateway = object : TtsGateway {
                override fun speak(text: String) {
                    ttsEngine.speak(text)
                }

                override fun stop() {
                    ttsEngine.stop()
                }

                override fun isCurrentlySpeaking(): Boolean = ttsEngine.state.value.isSpeaking
            },
            onDispatchCommand = { transcript, fromWakeWord ->
                onTranscriptFinalized(transcript, fromWakeWord)
            }
        )

        scope.launch {
            WakeWordServiceBus.events.collect { event ->
                if (event is WakeWordServiceEvent.AcousticTriggerDetected) {
                    sessionManager.onWakeWordTriggerDetected(event.confidence, event.timestampMs)
                }
            }
        }
    }

    private val hardwareBundle = combine(
        sttEngine.state,
        ttsEngine.state,
        WakeWordServiceBus.snapshot,
        microphoneManager.ownership,
        microphoneManager.liveRmsNormalized
    ) { stt, tts, svc, micOwn, micRms ->
        HardwareBundle(stt, tts, svc, micOwn, micRms)
    }

    val status: StateFlow<VoiceUiStatus> = combine(
        sessionManager.state,
        hardwareBundle,
        _permissionSnapshot
    ) { session, hw, perms ->
        val stt = hw.stt
        val tts = hw.tts
        val svc = hw.svc
        val combinedRms = maxOf(stt.rmsNormalized, hw.micRms)

        val resolvedPhase = when {
            session.phase == AssistantInteractionState.DISABLED -> AssistantInteractionState.DISABLED
            stt.isListening -> AssistantInteractionState.LISTENING
            session.phase == AssistantInteractionState.WAKE_WORD_DETECTED ||
                session.phase == AssistantInteractionState.PROCESSING ||
                session.phase == AssistantInteractionState.EXECUTING ||
                session.phase == AssistantInteractionState.SPEAKING -> session.phase
            tts.isSpeaking -> AssistantInteractionState.SPEAKING
            svc.health == WakeWordServiceHealth.RUNNING -> AssistantInteractionState.STANDBY
            session.phase == AssistantInteractionState.ERROR || !stt.errorMessage.isNullOrBlank() ->
                AssistantInteractionState.ERROR
            else -> session.phase
        }

        val wakeActive = svc.isServiceRunning &&
            (svc.health == WakeWordServiceHealth.RUNNING || svc.health == WakeWordServiceHealth.PAUSED_FOR_STT)

        VoiceUiStatus(
            interactionState = resolvedPhase,
            isListening = stt.isListening,
            isSpeaking = tts.isSpeaking,
            isWakeWordLoopActive = wakeActive,
            serviceHealth = svc.health,
            serviceHealthDetail = svc.statusDetail,
            micOwnership = hw.micOwn,
            rmsNormalized = combinedRms,
            partialTranscript = stt.partialTranscript,
            hasRecordAudioPermission = perms.hasRecordAudio,
            hasPostNotificationsPermission = perms.hasPostNotifications,
            speechRecognitionAvailable = perms.isSpeechRecognizerAvailable,
            isExternalMicBusy = perms.isExternalMicBusy,
            permissionRestrictionReason = perms.restrictionReason,
            ttsReady = tts.isReady,
            voiceOutputEnabled = tts.settings.enabled,
            hasAudioFocus = tts.hasAudioFocus,
            ttsSettings = tts.settings,
            sessionConfig = session.config,
            wakeWordBackendName = wakeWordEngine.backendName,
            statusDetail = session.statusDetail ?: svc.statusDetail,
            errorNote = stt.errorMessage ?: if (svc.health == WakeWordServiceHealth.SYSTEM_RESTRICTED || svc.health == WakeWordServiceHealth.NEEDS_USER_RESUME) {
                svc.statusDetail
            } else {
                null
            }
        )
    }.stateIn(
        scope = scope,
        started = SharingStarted.Eagerly,
        initialValue = VoiceUiStatus(
            hasRecordAudioPermission = permissionManager.hasRecordAudioPermission(),
            hasPostNotificationsPermission = permissionManager.hasPostNotificationsPermission(),
            speechRecognitionAvailable = permissionManager.isSpeechRecognitionAvailable()
        )
    )

    fun applySessionConfig(config: VoiceSessionConfig, aiEnabled: Boolean) {
        val perms = refreshPermissionState()
        sessionManager.updateConfig(config, aiEnabled, perms.hasRecordAudio)
    }

    fun hasMicPermission(): Boolean = permissionManager.hasRecordAudioPermission()

    fun refreshPermissionState(): VoicePermissionSnapshot {
        sttEngine.refreshCapabilities()
        val snap = permissionManager.inspectCapabilities(
            ignoreOwnActiveMic = microphoneManager.ownership.value != MicOwnership.NONE &&
                microphoneManager.ownership.value != MicOwnership.EXTERNAL_CONFLICT
        )
        _permissionSnapshot.value = snap
        return snap
    }

    fun updateTtsSettings(settings: TtsVoiceSettings) {
        ttsEngine.updateSettings(settings)
    }

    fun setVoiceOutputEnabled(enabled: Boolean) {
        val current = ttsEngine.state.value.settings
        ttsEngine.updateSettings(current.copy(enabled = enabled))
    }

    fun speak(text: String) {
        sessionManager.markSpeakingAndComplete(text)
    }

    fun speakAnnouncement(text: String) {
        ttsEngine.speak(text)
    }

    fun stopSpeaking() {
        sessionManager.stopActiveInteraction()
    }

    fun startListening(): Boolean {
        refreshPermissionState()
        sttEngine.clearError()
        return sessionManager.startPushToTalk()
    }

    fun stopListening() {
        sessionManager.stopActiveInteraction()
    }

    fun markProcessing(detail: String = "Memahami perintah...") {
        sessionManager.markProcessing(detail)
    }

    fun markExecuting(detail: String = "Menjalankan perintah...") {
        sessionManager.markExecuting(detail)
    }

    fun markErrorAndRecover(message: String) {
        sessionManager.markErrorAndRecover(message)
    }

    fun resumeStandby() {
        refreshPermissionState()
        sessionManager.armStandbyIfEligible()
    }

    fun onCarBluetoothConnected() {
        val perms = refreshPermissionState()
        sessionManager.onCarBluetoothConnected(perms.hasRecordAudio)
    }

    fun onCarBluetoothDisconnected() {
        sessionManager.onCarBluetoothDisconnected()
    }

    fun setWakeWordMonitoringEnabled(enabled: Boolean) {
        val currentCfg = sessionManager.state.value.config
        val updated = currentCfg.copy(alwaysReadyEnabled = enabled)
        applySessionConfig(
            config = updated,
            aiEnabled = sessionManager.state.value.phase != AssistantInteractionState.DISABLED
        )
    }

    fun release() {
        WakeWordDetectionService.stop(context)
        microphoneManager.releaseAll()
        sttEngine.release()
        ttsEngine.release()
        scope.cancel()
    }

    private data class HardwareBundle(
        val stt: com.example.voice.SttState,
        val tts: com.example.voice.TtsPlaybackState,
        val svc: com.example.voice.WakeWordServiceSnapshot,
        val micOwn: MicOwnership,
        val micRms: Float
    )
}

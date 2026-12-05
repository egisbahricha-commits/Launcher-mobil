package com.example

import com.example.voice.AssistantInteractionState
import com.example.voice.BluetoothDisconnectBehavior
import com.example.voice.LocalAcousticWakeWordDetector
import com.example.voice.SttGateway
import com.example.voice.SttSessionOutcome
import com.example.voice.TtsGateway
import com.example.voice.VoiceSessionConfig
import com.example.voice.VoiceSessionManager
import com.example.voice.WakeServiceGateway
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

private class FakeWakeServiceGateway(
    var allowStart: Boolean = true
) : WakeServiceGateway {
    var running = false
    var paused = false
    var lastSensitivity = 0.7f
    var startCount = 0
    var pauseCount = 0
    var stopCount = 0

    override fun startStandby(sensitivity: Float): Boolean {
        lastSensitivity = sensitivity
        if (!allowStart) {
            running = false
            return false
        }
        startCount++
        running = true
        paused = false
        return true
    }

    override fun pauseForStt() {
        pauseCount++
        paused = true
    }

    override fun resumeStandby(sensitivity: Float): Boolean {
        lastSensitivity = sensitivity
        if (!allowStart) return false
        running = true
        paused = false
        return true
    }

    override fun updateSensitivity(sensitivity: Float) {
        lastSensitivity = sensitivity
    }

    override fun stop() {
        stopCount++
        running = false
        paused = false
    }
}

private class FakeSttGateway(
    var allowStart: Boolean = true
) : SttGateway {
    var active = false
    var lastTimeoutMs = 0L
    var lastLanguageTag = ""
    var startCount = 0

    override fun startCommandSession(languageTag: String, timeoutMs: Long, promptHint: String): Boolean {
        if (!allowStart) return false
        startCount++
        active = true
        lastTimeoutMs = timeoutMs
        lastLanguageTag = languageTag
        return true
    }

    override fun stop() {
        active = false
    }
}

private class FakeTtsGateway : TtsGateway {
    val spokenTexts = mutableListOf<String>()
    var speaking = false

    override fun speak(text: String) {
        spokenTexts.add(text)
        speaking = true
    }

    override fun stop() {
        speaking = false
    }

    override fun isCurrentlySpeaking(): Boolean = speaking
}

@OptIn(ExperimentalCoroutinesApi::class)
class MonyetVoiceV4UnitTest {

    private fun generateSineFrame(
        amplitude: Double,
        freqHz: Double,
        samplesCount: Int = 320,
        sampleRate: Int = 16_000
    ): ShortArray {
        return ShortArray(samplesCount) { i ->
            val t = i.toDouble() / sampleRate.toDouble()
            (amplitude * sin(2.0 * PI * freqHz * t)).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    @Test
    fun `local acoustic detector ignores silence and steady road rumble`() {
        val detector = LocalAcousticWakeWordDetector(initialSensitivity = 0.7f)
        val silence = ShortArray(320)
        val steadyRoadRumble = generateSineFrame(amplitude = 340.0, freqHz = 70.0)

        var timestamp = 1_000L
        repeat(60) {
            val sTrigger = detector.processPcmFrame(silence, silence.size, timestamp)
            assertFalse(sTrigger.triggered)
            timestamp += 20L
        }
        repeat(80) {
            val rTrigger = detector.processPcmFrame(steadyRoadRumble, steadyRoadRumble.size, timestamp)
            assertFalse("Steady low road rumble must not trigger wake detector", rTrigger.triggered)
            timestamp += 20L
        }
    }

    @Test
    fun `local acoustic detector triggers on two-syllable speech cadence hey monyet`() {
        val detector = LocalAcousticWakeWordDetector(initialSensitivity = 0.75f)
        val silence = ShortArray(320)
        // Voiced speech formants (~380Hz and ~520Hz well inside speech ZCR band)
        val syllableOne = generateSineFrame(amplitude = 3_600.0, freqHz = 420.0)
        val syllableTwo = generateSineFrame(amplitude = 4_100.0, freqHz = 560.0)

        var timestamp = 10_000L
        // Prime ambient noise floor briefly
        repeat(15) {
            detector.processPcmFrame(silence, silence.size, timestamp)
            timestamp += 20L
        }
        // Syllable 1 ("Hey"): 8 frames = 160ms
        repeat(8) {
            val trig = detector.processPcmFrame(syllableOne, syllableOne.size, timestamp)
            assertFalse("Single syllable alone should not trigger", trig.triggered)
            timestamp += 20L
        }
        // Short inter-word gap: 5 frames = 100ms
        repeat(5) {
            detector.processPcmFrame(silence, silence.size, timestamp)
            timestamp += 20L
        }
        // Syllable 2 ("Monyet"): triggers on cadence confirmation
        var triggered = false
        repeat(8) {
            if (detector.processPcmFrame(syllableTwo, syllableTwo.size, timestamp).triggered) {
                triggered = true
            }
            timestamp += 20L
        }
        assertTrue("Dual-syllable cadence should trigger local wake gate", triggered)
    }

    @Test
    fun `11 step always ready flow transitions from standby to command execution and returns to standby`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = TestScope(dispatcher)
        val wakeService = FakeWakeServiceGateway()
        val stt = FakeSttGateway()
        val tts = FakeTtsGateway()
        val dispatched = mutableListOf<Pair<String, Boolean>>()

        val manager = VoiceSessionManager(
            scope = scope,
            wakeService = wakeService,
            sttGateway = stt,
            ttsGateway = tts,
            onDispatchCommand = { transcript, fromWake ->
                dispatched.add(transcript to fromWake)
            }
        )

        manager.updateConfig(
            newConfig = VoiceSessionConfig(
                alwaysReadyEnabled = true,
                wakeWordEnabled = true,
                pushToTalkEnabled = true,
                sensitivity = 0.8f,
                listeningTimeoutMs = 8_000L,
                voiceResponseEnabled = true
            ),
            aiEnabled = true,
            hasMicPermission = true
        )
        assertEquals(AssistantInteractionState.STANDBY, manager.state.value.phase)
        assertTrue(wakeService.running)

        // Step 3-4: Acoustic trigger detected ("Hey Monyet")
        manager.onWakeWordTriggerDetected(confidence = 0.88f, nowMs = 5_000L)
        runCurrent()
        assertEquals(AssistantInteractionState.WAKE_WORD_DETECTED, manager.state.value.phase)
        assertTrue(wakeService.paused)
        assertEquals("Ya, ada yang bisa saya bantu?", tts.spokenTexts.firstOrNull())

        // Complete TTS greeting so mic is cleanly handed off to STT
        tts.speaking = false
        advanceTimeBy(400L)
        runCurrent()

        assertEquals(AssistantInteractionState.LISTENING, manager.state.value.phase)
        assertEquals("id-ID", stt.lastLanguageTag)
        assertEquals(8_000L, stt.lastTimeoutMs)

        // Step 6-8: STT delivers Indonesian command with wake phrase stripped
        manager.handleSttOutcome(
            SttSessionOutcome.Transcript(
                text = "Hey Monyet, putar musik santai",
                triggeredByWakeWord = true,
                remainderCommand = "putar musik santai"
            )
        )
        assertEquals(AssistantInteractionState.PROCESSING, manager.state.value.phase)
        assertEquals("putar musik santai" to true, dispatched.single())

        // Step 9-11: Execute -> Speak -> Return to Standby
        manager.markExecuting()
        assertEquals(AssistantInteractionState.EXECUTING, manager.state.value.phase)

        manager.markSpeakingAndComplete("Memutar musik santai di Spotify.")
        runCurrent()
        assertEquals(AssistantInteractionState.SPEAKING, manager.state.value.phase)
        tts.speaking = false
        advanceTimeBy(400L)
        runCurrent()

        assertEquals(AssistantInteractionState.STANDBY, manager.state.value.phase)
        assertFalse(wakeService.paused)
    }

    @Test
    fun `timeout and system restriction degrade safely to standby or push to talk`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = TestScope(dispatcher)
        val wakeService = FakeWakeServiceGateway(allowStart = true)
        val stt = FakeSttGateway()
        val tts = FakeTtsGateway()

        val manager = VoiceSessionManager(scope, wakeService, stt, tts) { _, _ -> }
        manager.updateConfig(
            newConfig = VoiceSessionConfig(alwaysReadyEnabled = true, wakeWordEnabled = true),
            aiEnabled = true,
            hasMicPermission = true
        )
        assertEquals(AssistantInteractionState.STANDBY, manager.state.value.phase)

        manager.handleSttOutcome(SttSessionOutcome.TimedOut)
        assertEquals(AssistantInteractionState.ERROR, manager.state.value.phase)
        advanceTimeBy(1_500L)
        runCurrent()
        assertEquals(AssistantInteractionState.STANDBY, manager.state.value.phase)

        // Simulate Android 14+ OS restricting foreground mic service start
        wakeService.allowStart = false
        manager.armStandbyIfEligible()
        assertEquals(AssistantInteractionState.IDLE, manager.state.value.phase)
        // Push-to-Talk must remain functional even when wake word is restricted
        assertTrue(manager.startPushToTalk())
        assertEquals(AssistantInteractionState.LISTENING, manager.state.value.phase)
    }

    @Test
    fun `bluetooth disconnect policy respects user configuration`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = TestScope(dispatcher)
        val wakeService = FakeWakeServiceGateway()
        val stt = FakeSttGateway()
        val tts = FakeTtsGateway()

        val manager = VoiceSessionManager(scope, wakeService, stt, tts) { _, _ -> }
        manager.updateConfig(
            newConfig = VoiceSessionConfig(
                alwaysReadyEnabled = false,
                wakeWordEnabled = true,
                carBluetoothStandbyEnabled = true,
                bluetoothDisconnectBehavior = BluetoothDisconnectBehavior.PAUSE_WAKE_WORD
            ),
            aiEnabled = true,
            hasMicPermission = true
        )

        manager.onCarBluetoothConnected(hasMicPermission = true)
        assertEquals(AssistantInteractionState.STANDBY, manager.state.value.phase)
        assertTrue(manager.state.value.config.alwaysReadyEnabled)

        // With PAUSE_WAKE_WORD: disconnect turns standby off to save battery
        manager.onCarBluetoothDisconnected()
        assertEquals(AssistantInteractionState.IDLE, manager.state.value.phase)
        assertFalse(manager.state.value.config.alwaysReadyEnabled)

        // With KEEP_STANDBY: disconnect keeps Always Ready active
        manager.updateConfig(
            newConfig = VoiceSessionConfig(
                alwaysReadyEnabled = true,
                wakeWordEnabled = true,
                carBluetoothStandbyEnabled = true,
                bluetoothDisconnectBehavior = BluetoothDisconnectBehavior.KEEP_STANDBY
            ),
            aiEnabled = true,
            hasMicPermission = true
        )
        manager.onCarBluetoothDisconnected()
        assertEquals(AssistantInteractionState.STANDBY, manager.state.value.phase)
        assertTrue(manager.state.value.config.alwaysReadyEnabled)
    }
}

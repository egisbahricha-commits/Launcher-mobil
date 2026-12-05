package com.example

import com.example.engine.MoodCategory
import com.example.engine.MoodEngine
import com.example.engine.TimePeriod
import com.example.voice.AIConversationEngine
import com.example.voice.ActionExecutionEnvironment
import com.example.voice.ActionExecutor
import com.example.voice.ActionStepResult
import com.example.voice.AudioFocusBridge
import com.example.voice.CommandParser
import com.example.voice.CommandValidator
import com.example.voice.ConversationContextManager
import com.example.voice.LocalWakeWordEngine
import com.example.voice.RawAiActionInput
import com.example.voice.RegisteredIntent
import com.example.voice.TextToSpeechEngine
import com.example.voice.TtsDriver
import com.example.voice.TtsVoiceSettings
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakeActionEnvironment(
    var failAppLookup: Boolean = false
) : ActionExecutionEnvironment {
    val executedLog = mutableListOf<String>()
    var currentVolume = 60
    var activeTheme = "MIDNIGHT_TEAL"
    var carModeActive = false
    var autoMusicActive = true
    val storedMemories = mutableMapOf<String, String>()

    override suspend fun playMusic(mood: MoodCategory?, genre: String?, timePeriod: TimePeriod?, providerId: String?): ActionStepResult {
        executedLog.add("PLAY_MUSIC:${mood?.id ?: "AUTO"}")
        return ActionStepResult(RegisteredIntent.PLAY_MUSIC, "Putar Musik", true, "Memutar musik ${mood?.indonesianLabel ?: "Smart DJ"}.")
    }

    override suspend fun pauseMusic(): ActionStepResult {
        executedLog.add("PAUSE_MUSIC")
        return ActionStepResult(RegisteredIntent.PAUSE_MUSIC, "Jeda Musik", true, "Musik dijeda.")
    }

    override suspend fun nextTrack(): ActionStepResult {
        executedLog.add("NEXT_TRACK")
        return ActionStepResult(RegisteredIntent.NEXT_TRACK, "Lagu Berikutnya", true, "Lagu diganti.")
    }

    override suspend fun previousTrack(): ActionStepResult {
        executedLog.add("PREVIOUS_TRACK")
        return ActionStepResult(RegisteredIntent.PREVIOUS_TRACK, "Lagu Sebelumnya", true, "Lagu sebelumnya.")
    }

    override suspend fun setVolume(absolutePercent: Int?, deltaPercent: Int?): ActionStepResult {
        currentVolume = when {
            absolutePercent != null -> absolutePercent.coerceIn(0, 100)
            deltaPercent != null -> (currentVolume + deltaPercent).coerceIn(0, 100)
            else -> currentVolume
        }
        executedLog.add("SET_VOLUME:$currentVolume")
        return ActionStepResult(RegisteredIntent.SET_VOLUME, "Atur Volume", true, "Volume $currentVolume%.")
    }

    override suspend fun changeMood(mood: MoodCategory?, genre: String?): ActionStepResult {
        executedLog.add("CHANGE_MOOD:${mood?.id}")
        return ActionStepResult(RegisteredIntent.CHANGE_MOOD, "Ubah Mood", true, "Mood ${mood?.indonesianLabel}.")
    }

    override suspend fun selectMusicProvider(providerId: String?): ActionStepResult {
        executedLog.add("SELECT_PROVIDER:$providerId")
        return ActionStepResult(RegisteredIntent.SELECT_MUSIC_PROVIDER, "Pilih Provider", true, "Provider $providerId.")
    }

    override suspend fun activateSmartDj(mood: MoodCategory?): ActionStepResult {
        executedLog.add("ACTIVATE_SMART_DJ")
        return ActionStepResult(RegisteredIntent.ACTIVATE_SMART_DJ, "Smart DJ", true, "Smart DJ aktif.")
    }

    override suspend fun openApp(appName: String?): ActionStepResult {
        executedLog.add("OPEN_APP:$appName")
        return if (failAppLookup) {
            ActionStepResult(RegisteredIntent.OPEN_APP, "Buka Aplikasi", false, "Aplikasi $appName tidak ditemukan.")
        } else {
            ActionStepResult(RegisteredIntent.OPEN_APP, "Buka Aplikasi", true, "Membuka $appName.")
        }
    }

    override suspend fun openNavigation(preferredAppName: String?, destinationQuery: String?): ActionStepResult {
        executedLog.add("OPEN_NAVIGATION:${preferredAppName ?: "DEFAULT"}")
        return ActionStepResult(RegisteredIntent.OPEN_NAVIGATION, "Buka Navigasi", true, "Navigasi dibuka.")
    }

    override suspend fun openMusicApp(providerId: String?): ActionStepResult {
        executedLog.add("OPEN_MUSIC_APP")
        return ActionStepResult(RegisteredIntent.OPEN_MUSIC_APP, "Buka Musik", true, "Aplikasi musik dibuka.")
    }

    override suspend fun openSettings(): ActionStepResult {
        executedLog.add("OPEN_SETTINGS")
        return ActionStepResult(RegisteredIntent.OPEN_SETTINGS, "Pengaturan", true, "Pengaturan dibuka.")
    }

    override suspend fun getTimeInfo(): ActionStepResult {
        executedLog.add("GET_TIME")
        return ActionStepResult(RegisteredIntent.GET_TIME, "Cek Waktu", true, "Sekarang pukul 14:30.")
    }

    override suspend fun getWeatherInfo(): ActionStepResult {
        executedLog.add("GET_WEATHER")
        return ActionStepResult(RegisteredIntent.GET_WEATHER, "Cek Cuaca", true, "Cuaca cerah 30°C.")
    }

    override suspend fun getBluetoothStatus(): ActionStepResult {
        executedLog.add("GET_BLUETOOTH")
        return ActionStepResult(RegisteredIntent.GET_BLUETOOTH_STATUS, "Status Bluetooth", true, "Bluetooth terhubung.")
    }

    override suspend fun getPlaybackStatus(): ActionStepResult {
        executedLog.add("GET_PLAYBACK")
        return ActionStepResult(RegisteredIntent.GET_PLAYBACK_STATUS, "Status Lagu", true, "Sedang memutar Pop.")
    }

    override suspend fun goHome(): ActionStepResult {
        executedLog.add("GO_HOME")
        return ActionStepResult(RegisteredIntent.GO_HOME, "Beranda", true, "Kembali ke beranda.")
    }

    override suspend fun changeTheme(themeMode: String?): ActionStepResult {
        activeTheme = themeMode ?: "MIDNIGHT_TEAL"
        executedLog.add("CHANGE_THEME:$activeTheme")
        return ActionStepResult(RegisteredIntent.CHANGE_THEME, "Ubah Tema", true, "Tema $activeTheme.")
    }

    override suspend fun showDashboard(): ActionStepResult {
        executedLog.add("SHOW_DASHBOARD")
        return ActionStepResult(RegisteredIntent.SHOW_DASHBOARD, "Dashboard", true, "Dashboard aktif.")
    }

    override suspend fun setCarMode(enabled: Boolean): ActionStepResult {
        carModeActive = enabled
        executedLog.add("CAR_MODE:$enabled")
        return ActionStepResult(
            if (enabled) RegisteredIntent.ENABLE_CAR_MODE else RegisteredIntent.DISABLE_CAR_MODE,
            "Car Mode",
            true,
            if (enabled) "Car Mode aktif." else "Car Mode mati."
        )
    }

    override suspend fun setAutoMusic(enabled: Boolean): ActionStepResult {
        autoMusicActive = enabled
        executedLog.add("AUTO_MUSIC:$enabled")
        return ActionStepResult(
            if (enabled) RegisteredIntent.ENABLE_AUTO_MUSIC else RegisteredIntent.DISABLE_AUTO_MUSIC,
            "Musik Otomatis",
            true,
            "Auto music $enabled."
        )
    }

    override suspend fun rememberPreference(key: String?, value: String?, providerId: String?, genre: String?, appName: String?): ActionStepResult {
        val k = key ?: "memory"
        val v = value ?: providerId ?: genre ?: appName ?: ""
        storedMemories[k] = v
        executedLog.add("REMEMBER:$k=$v")
        return ActionStepResult(RegisteredIntent.REMEMBER_PREFERENCE, "Memori", true, "Disimpan: $k = $v.")
    }

    override suspend fun resetMusicPreferences(): ActionStepResult {
        storedMemories.clear()
        executedLog.add("RESET_PREFS")
        return ActionStepResult(RegisteredIntent.RESET_MUSIC_PREFERENCES, "Reset", true, "Preferensi direset.")
    }

    override suspend fun getAssistantStatus(): ActionStepResult {
        executedLog.add("STATUS")
        return ActionStepResult(RegisteredIntent.SHOW_STATUS, "Status", true, "MONYET AI siap.")
    }
}

private class FakeAudioFocusBridge : AudioFocusBridge {
    var focusActive = false
    var requestCount = 0
    var abandonCount = 0

    override fun requestDuckingFocus(): Boolean {
        requestCount++
        focusActive = true
        return true
    }

    override fun abandonFocus() {
        abandonCount++
        focusActive = false
    }
}

private class FakeTtsDriver(
    private val onReady: (Boolean) -> Unit,
    private val onStart: (String) -> Unit,
    private val onDone: (String) -> Unit
) : TtsDriver {
    var rateSet: Float = 1.0f
    val spokenSegments = mutableListOf<String>()
    val spokenVolumes = mutableListOf<Float>()
    val pausesAdded = mutableListOf<Long>()
    val utteranceIds = mutableListOf<String>()

    init {
        onReady(true)
    }

    override fun setSpeechRate(rate: Float) {
        rateSet = rate
    }

    override fun speakSegment(text: String, volumeNormalized: Float, utteranceId: String, flushQueue: Boolean) {
        spokenSegments.add(text)
        spokenVolumes.add(volumeNormalized)
        utteranceIds.add(utteranceId)
        onStart(utteranceId)
    }

    override fun playPause(durationMs: Long, utteranceId: String) {
        pausesAdded.add(durationMs)
        utteranceIds.add(utteranceId)
    }

    fun simulateCompleteLast() {
        utteranceIds.lastOrNull()?.let { onDone(it) }
    }

    override fun stop() {}
    override fun shutdown() {}
}

class MonyetVoiceV3UnitTest {

    private val moodEngine = MoodEngine()
    private val wakeWordEngine = LocalWakeWordEngine(sensitivity = 0.7f)
    private val commandParser = CommandParser(moodEngine)
    private val commandValidator = CommandValidator(moodEngine)
    private val aiBrain = AIConversationEngine(wakeWordEngine, commandParser, commandValidator)

    @Test
    fun `wake word detection recognizes indonesian variations and strips wake phrase`() {
        val m1 = wakeWordEngine.detectInTranscript("Hey Monyet, putar musik santai")
        assertTrue(m1.detected)
        assertEquals("putar musik santai", m1.commandRemainder)

        val m2 = wakeWordEngine.detectInTranscript("Hei monyet buka Google Maps")
        assertTrue(m2.detected)
        assertEquals("buka Google Maps", m2.commandRemainder)

        val m3 = wakeWordEngine.detectInTranscript("putar lagu pop sekarang")
        assertFalse(m3.detected)

        val lowEnergy = wakeWordEngine.detectInTranscript("Hey Monyet", rmsNormalized = 0.0f)
        assertFalse(lowEnergy.detected)
    }

    @Test
    fun `indonesian NLU handles varied conversational expressions cleanly`() {
        val goodMusic = commandParser.parseOfflineMulti("Putarkan lagu yang enak").first()
        assertEquals(RegisteredIntent.PLAY_MUSIC, goodMusic.intent)

        val tooLoud = commandParser.parseOfflineMulti("Musiknya terlalu keras").first()
        assertEquals(RegisteredIntent.SET_VOLUME, tooLoud.intent)
        assertEquals(-15, tooLoud.volumeDelta)

        val softer = commandParser.parseOfflineMulti("Kecilkan sedikit").first()
        assertEquals(RegisteredIntent.SET_VOLUME, softer.intent)
        assertEquals(-15, softer.volumeDelta)

        val changeTrack = commandParser.parseOfflineMulti("Ganti lagu").first()
        assertEquals(RegisteredIntent.NEXT_TRACK, changeTrack.intent)

        val openMaps = commandParser.parseOfflineMulti("Buka Google Maps").first()
        assertEquals(RegisteredIntent.OPEN_NAVIGATION, openMaps.intent)

        val openApp = commandParser.parseOfflineMulti("Buka Spotify").first()
        assertEquals(RegisteredIntent.OPEN_MUSIC_APP, openApp.intent)
        assertEquals("spotify", openApp.providerId)

        val weather = commandParser.parseOfflineMulti("Bagaimana cuaca sekarang?").first()
        assertEquals(RegisteredIntent.GET_WEATHER, weather.intent)

        val memory = commandParser.parseOfflineMulti("Ingat aplikasi musik utamaku adalah YouTube Music").first()
        assertEquals(RegisteredIntent.REMEMBER_PREFERENCE, memory.intent)
        assertEquals("yt_music_morphe", memory.providerId)

        val yesterdayMusic = commandParser.parseOfflineMulti("Aku ingin musik seperti kemarin").first()
        assertEquals(RegisteredIntent.PLAY_MUSIC, yesterdayMusic.intent)
        assertEquals(MoodCategory.NOSTALGIC, yesterdayMusic.mood)

        val nostalgicMusic = commandParser.parseOfflineMulti("Aku ingin mendengarkan musik nostalgia").first()
        assertEquals(RegisteredIntent.PLAY_MUSIC, nostalgicMusic.intent)
        assertEquals(MoodCategory.NOSTALGIC, nostalgicMusic.mood)
    }

    @Test
    fun `multi command offline parsing extracts ordered sequential actions`() {
        val actions = commandParser.parseOfflineMulti(
            "Hey Monyet, buka Maps, putarkan musik santai dan atur volume 30 persen"
        )
        assertEquals(3, actions.size)
        assertEquals(RegisteredIntent.OPEN_NAVIGATION, actions[0].intent)
        assertEquals(RegisteredIntent.PLAY_MUSIC, actions[1].intent)
        assertEquals(MoodCategory.RELAXING, actions[1].mood)
        assertEquals(RegisteredIntent.SET_VOLUME, actions[2].intent)
        assertEquals(30, actions[2].volumePercent)
    }

    @Test
    fun `structured Gemini JSON parser validates multi-command schema cleanly`() {
        val json = """
            {
              "actions": [
                { "intent": "OPEN_NAVIGATION", "appName": "Google Maps" },
                { "intent": "PLAY_MUSIC", "mood": "RELAXING" },
                { "intent": "SET_VOLUME", "volumePercent": 135 }
              ],
              "replyIndonesian": "Siap, membuka Maps dan memutar musik santai.",
              "isUnsupportedRequest": false
            }
        """.trimIndent()

        val plan = aiBrain.parseStructuredJsonResponse(json, "Hey Monyet, buka Maps")
        assertTrue(plan.isValidated)
        assertEquals(3, plan.actions.size)
        assertEquals(RegisteredIntent.OPEN_NAVIGATION, plan.actions[0].intent)
        assertEquals(MoodCategory.RELAXING, plan.actions[1].mood)
        // Validator clamps volume to 0..100 safely
        assertEquals(100, plan.actions[2].volumePercent)
    }

    @Test
    fun `command validator blocks unregistered or unsafe arbitrary commands`() {
        val unsafePlan = commandValidator.validatePlan(
            rawActions = listOf(RawAiActionInput(intentName = "RUN_SHELL_COMMAND")),
            rawReply = null,
            originalTranscript = "jalankan kode shell",
            usedOfflineParser = false
        )
        assertFalse(unsafePlan.isValidated)
        assertEquals(RegisteredIntent.UNSUPPORTED, unsafePlan.actions.first().intent)

        val offlineUnsafe = commandParser.parseOfflineMulti("Hey Monyet, hapus sistem android sekarang")
        assertEquals(RegisteredIntent.UNSUPPORTED, offlineUnsafe.first().intent)
    }

    @Test
    fun `conversation context retains recent mood and supports follow up shift`() {
        val contextManager = ConversationContextManager(maxTurns = 3)

        val firstCmds = commandParser.parseOfflineMulti("Putarkan musik santai", contextManager.getSnapshot())
        assertEquals(MoodCategory.RELAXING, firstCmds.first().mood)
        contextManager.recordTurn("Putarkan musik santai", firstCmds, "Memutar musik santai.")
        assertEquals(MoodCategory.RELAXING, contextManager.getSnapshot().currentMood)

        val followUpCmds = commandParser.parseOfflineMulti("Yang lebih semangat", contextManager.getSnapshot())
        assertEquals(RegisteredIntent.CHANGE_MOOD, followUpCmds.first().intent)
        assertEquals(MoodCategory.ENERGETIC, followUpCmds.first().mood)
        contextManager.recordTurn("Yang lebih semangat", followUpCmds, "Mengubah ke berenergi.")

        assertEquals(MoodCategory.ENERGETIC, contextManager.getSnapshot().currentMood)
        assertTrue(contextManager.buildCompactPromptSummary().contains("ENERGETIC"))
    }

    @Test
    fun `action executor executes multi-commands sequentially and isolates partial failures`() = runBlocking {
        val env = FakeActionEnvironment(failAppLookup = true)
        val executor = ActionExecutor(env)

        val plan = commandValidator.validatePlan(
            rawActions = listOf(
                RawAiActionInput(intentName = "OPEN_APP", appName = "AppTidakAda"),
                RawAiActionInput(intentName = "PLAY_MUSIC", mood = "RELAXING"),
                RawAiActionInput(intentName = "SET_VOLUME", volumePercent = 30),
                RawAiActionInput(intentName = "CHANGE_THEME", themeMode = "AMBER_CRUISE")
            ),
            rawReply = "Siap menjalankan semua perintah.",
            originalTranscript = "multi test",
            usedOfflineParser = true
        )

        val report = executor.executePlan(plan)
        assertEquals(4, report.steps.size)
        assertFalse(report.overallSuccess)
        assertTrue(report.hasPartialFailure)
        assertFalse(report.steps[0].success)
        assertTrue(report.steps[1].success)
        assertTrue(report.steps[2].success)
        assertTrue(report.steps[3].success)
        assertEquals(30, env.currentVolume)
        assertEquals("AMBER_CRUISE", env.activeTheme)
        assertTrue(report.spokenSummary.contains("Berhasil"))
        assertTrue(report.spokenSummary.contains("gagal"))
    }

    @Test
    fun `text to speech engine requests audio focus with configured speed volume and pause`() {
        val focusBridge = FakeAudioFocusBridge()
        lateinit var fakeDriver: FakeTtsDriver
        val tts = TextToSpeechEngine(focusBridge) { onReady, onStart, onDone ->
            FakeTtsDriver(onReady, onStart, onDone).also { fakeDriver = it }
        }

        tts.updateSettings(
            TtsVoiceSettings(
                enabled = true,
                speechRate = 1.25f,
                volumePercent = 70,
                pauseMs = 400L
            )
        )

        tts.speak("Car Mode aktif. Memutar musik jazz.")
        assertEquals(1, focusBridge.requestCount)
        assertTrue(focusBridge.focusActive)
        assertTrue(tts.state.value.hasAudioFocus)
        assertEquals(1.25f, fakeDriver.rateSet, 0.01f)
        assertEquals(2, fakeDriver.spokenSegments.size)
        assertEquals(0.70f, fakeDriver.spokenVolumes.first(), 0.01f)
        assertTrue(fakeDriver.pausesAdded.contains(400L))

        fakeDriver.simulateCompleteLast()
        assertEquals(1, focusBridge.abandonCount)
        assertFalse(focusBridge.focusActive)
        assertFalse(tts.state.value.isSpeaking)

        // Disabled TTS should never request focus or speak
        tts.updateSettings(TtsVoiceSettings(enabled = false))
        tts.speak("Tes nonaktif")
        assertEquals(1, focusBridge.requestCount)
    }

    @Test
    fun `action executor handles automation and memory commands accurately`() = runBlocking {
        val env = FakeActionEnvironment()
        val executor = ActionExecutor(env)

        val cmds = commandParser.parseOfflineMulti(
            "Aktifkan Car Mode, ingat aplikasi musik utamaku adalah Spotify dan matikan musik otomatis"
        )
        val plan = commandValidator.fromOfflineCommands(cmds, "automation+memory")
        val report = executor.executePlan(plan)

        assertTrue(report.overallSuccess)
        assertTrue(env.carModeActive)
        assertFalse(env.autoMusicActive)
        assertEquals("spotify", env.storedMemories["default_music_app"])

        val resetPlan = commandValidator.fromOfflineCommands(
            commandParser.parseOfflineMulti("Reset preferensi musikku"),
            "reset"
        )
        val resetReport = executor.executePlan(resetPlan)
        assertTrue(resetReport.overallSuccess)
        assertNull(env.storedMemories["default_music_app"])
    }
}

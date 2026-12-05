package com.example

import com.example.automation.AutomationActionType
import com.example.automation.AutomationEvaluationContext
import com.example.automation.AutomationRuleEngine
import com.example.automation.AutomationTriggerType
import com.example.automation.BluetoothAutomationEngine
import com.example.automation.DashboardWidgetType
import com.example.automation.JourneyManager
import com.example.automation.JourneyTripType
import com.example.automation.MonyetAIIntegration
import com.example.automation.NavigationManager
import com.example.automation.NetworkConnectivityStatus
import com.example.automation.SmartCarMode
import com.example.automation.SmartCarModeManager
import com.example.automation.SmartDJManager
import com.example.automation.SmartDashboardManager
import com.example.data.local.AutomationDao
import com.example.data.local.AutomationHistoryEntity
import com.example.data.local.AutomationRuleEntity
import com.example.data.local.DrivingModeConfigEntity
import com.example.data.local.FavoriteDestinationEntity
import com.example.data.local.JourneyHistoryEntity
import com.example.data.local.JourneyMusicProfileEntity
import com.example.data.local.MusicPreferencesEntity
import com.example.data.local.VehicleProfileEntity
import com.example.engine.MoodCategory
import com.example.engine.MoodEngine
import com.example.engine.MusicDecisionEngine
import com.example.engine.TimeEngine
import com.example.engine.WeatherCondition
import com.example.engine.WeatherState
import com.example.voice.CommandParser
import com.example.voice.CommandValidator
import com.example.voice.RawAiActionInput
import com.example.voice.RegisteredIntent
import com.example.voice.VoiceActionCommand
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private class InMemoryAutomationDao : AutomationDao {
    private val vehiclesFlow = MutableStateFlow<List<VehicleProfileEntity>>(emptyList())
    private val modesFlow = MutableStateFlow<List<DrivingModeConfigEntity>>(emptyList())
    private val rulesFlow = MutableStateFlow<List<AutomationRuleEntity>>(emptyList())
    private val historyFlow = MutableStateFlow<List<AutomationHistoryEntity>>(emptyList())
    private val journeysFlow = MutableStateFlow<List<JourneyHistoryEntity>>(emptyList())
    private val destinationsFlow = MutableStateFlow<List<FavoriteDestinationEntity>>(emptyList())
    private val tripProfilesFlow = MutableStateFlow<List<JourneyMusicProfileEntity>>(emptyList())

    private var nextHistoryId = 1L
    private var nextJourneyId = 1L

    override fun observeVehicleProfiles(): Flow<List<VehicleProfileEntity>> = vehiclesFlow
    override suspend fun getVehicleProfilesOnce(): List<VehicleProfileEntity> = vehiclesFlow.value
    override suspend fun getVehicleProfileById(id: String): VehicleProfileEntity? =
        vehiclesFlow.value.firstOrNull { it.id == id }

    override suspend fun upsertVehicleProfile(profile: VehicleProfileEntity) {
        vehiclesFlow.value = vehiclesFlow.value.filterNot { it.id == profile.id } + profile
    }

    override suspend fun deleteVehicleProfile(id: String) {
        vehiclesFlow.value = vehiclesFlow.value.filterNot { it.id == id }
    }

    override fun observeDrivingModes(): Flow<List<DrivingModeConfigEntity>> = modesFlow
    override suspend fun getDrivingModesOnce(): List<DrivingModeConfigEntity> = modesFlow.value
    override suspend fun getDrivingModeById(modeId: String): DrivingModeConfigEntity? =
        modesFlow.value.firstOrNull { it.modeId == modeId }

    override suspend fun upsertDrivingMode(config: DrivingModeConfigEntity) {
        modesFlow.value = modesFlow.value.filterNot { it.modeId == config.modeId } + config
    }

    override suspend fun upsertDrivingModes(configs: List<DrivingModeConfigEntity>) {
        val map = modesFlow.value.associateBy { it.modeId }.toMutableMap()
        configs.forEach { map[it.modeId] = it }
        modesFlow.value = map.values.toList()
    }

    override fun observeAutomationRules(): Flow<List<AutomationRuleEntity>> = rulesFlow
    override suspend fun getAutomationRulesOnce(): List<AutomationRuleEntity> = rulesFlow.value
    override suspend fun upsertAutomationRule(rule: AutomationRuleEntity) {
        rulesFlow.value = rulesFlow.value.filterNot { it.id == rule.id } + rule
    }

    override suspend fun upsertAutomationRules(rules: List<AutomationRuleEntity>) {
        val map = rulesFlow.value.associateBy { it.id }.toMutableMap()
        rules.forEach { map[it.id] = it }
        rulesFlow.value = map.values.toList()
    }

    override suspend fun deleteAutomationRule(ruleId: String) {
        rulesFlow.value = rulesFlow.value.filterNot { it.id == ruleId }
    }

    override suspend fun clearAllAutomationRules() {
        rulesFlow.value = emptyList()
    }

    override fun observeAutomationHistory(): Flow<List<AutomationHistoryEntity>> = historyFlow
    override suspend fun getAutomationHistoryOnce(): List<AutomationHistoryEntity> = historyFlow.value
    override suspend fun insertAutomationHistory(entry: AutomationHistoryEntity): Long {
        val assigned = if (entry.id == 0L) nextHistoryId++ else entry.id
        historyFlow.value = listOf(entry.copy(id = assigned)) + historyFlow.value
        return assigned
    }

    override suspend fun clearAutomationHistory() {
        historyFlow.value = emptyList()
    }

    override fun observeJourneyHistory(): Flow<List<JourneyHistoryEntity>> =
        journeysFlow.map { list -> list.sortedWith(compareByDescending<JourneyHistoryEntity> { it.isActive }.thenByDescending { it.startedAtEpochMs }) }

    override suspend fun getActiveJourneyOnce(): JourneyHistoryEntity? =
        journeysFlow.value.firstOrNull { it.isActive }

    override suspend fun getJourneyHistoryOnce(): List<JourneyHistoryEntity> = journeysFlow.value
    override suspend fun upsertJourney(journey: JourneyHistoryEntity): Long {
        val assigned = if (journey.id == 0L) nextJourneyId++ else journey.id
        val saved = journey.copy(id = assigned)
        journeysFlow.value = journeysFlow.value.filterNot { it.id == assigned } + saved
        return assigned
    }

    override suspend fun deleteJourneyById(journeyId: Long) {
        journeysFlow.value = journeysFlow.value.filterNot { it.id == journeyId }
    }

    override suspend fun clearJourneyHistory() {
        journeysFlow.value = emptyList()
    }

    override fun observeFavoriteDestinations(): Flow<List<FavoriteDestinationEntity>> = destinationsFlow
    override suspend fun getFavoriteDestinationsOnce(): List<FavoriteDestinationEntity> = destinationsFlow.value
    override suspend fun upsertFavoriteDestination(dest: FavoriteDestinationEntity) {
        destinationsFlow.value = destinationsFlow.value.filterNot { it.id == dest.id } + dest
    }

    override suspend fun upsertFavoriteDestinations(dests: List<FavoriteDestinationEntity>) {
        val map = destinationsFlow.value.associateBy { it.id }.toMutableMap()
        dests.forEach { map[it.id] = it }
        destinationsFlow.value = map.values.toList()
    }

    override suspend fun deleteFavoriteDestination(destId: String) {
        destinationsFlow.value = destinationsFlow.value.filterNot { it.id == destId }
    }

    override fun observeJourneyMusicProfiles(): Flow<List<JourneyMusicProfileEntity>> = tripProfilesFlow
    override suspend fun getJourneyMusicProfilesOnce(): List<JourneyMusicProfileEntity> = tripProfilesFlow.value
    override suspend fun getJourneyMusicProfileByType(tripType: String): JourneyMusicProfileEntity? =
        tripProfilesFlow.value.firstOrNull { it.tripType == tripType }

    override suspend fun upsertJourneyMusicProfile(profile: JourneyMusicProfileEntity) {
        tripProfilesFlow.value = tripProfilesFlow.value.filterNot { it.tripType == profile.tripType } + profile
    }

    override suspend fun upsertJourneyMusicProfiles(profiles: List<JourneyMusicProfileEntity>) {
        val map = tripProfilesFlow.value.associateBy { it.tripType }.toMutableMap()
        profiles.forEach { map[it.tripType] = it }
        tripProfilesFlow.value = map.values.toList()
    }
}

class MonyetAutomationV5UnitTest {

    private val moodEngine = MoodEngine()
    private val decisionEngine = MusicDecisionEngine(TimeEngine(), moodEngine)

    @Test
    fun `1 bluetooth connected recognizes registered vehicle and runs 7-step checklist`() = runBlocking {
        val dao = InMemoryAutomationDao()
        val btEngine = BluetoothAutomationEngine()

        val savedVehicle = btEngine.registerOrUpdateVehicle(
            dao = dao,
            name = "Brio RS Audio",
            address = "AA:BB:CC:11:22:33",
            defaultMode = SmartCarMode.LONG_JOURNEY,
            autoActivateCarMode = true
        )
        assertEquals("AA:BB:CC:11:22:33", savedVehicle.bluetoothAddress)

        val check = btEngine.evaluateVehicleConnected(
            deviceName = "Brio RS Audio",
            deviceAddress = "AA:BB:CC:11:22:33",
            vehicleProfiles = dao.getVehicleProfilesOnce(),
            legacyRegisteredIdentifiers = emptySet(),
            autoActivateCarModeSetting = true,
            autoMusicEnabled = true,
            aiEnabled = true,
            isSimulated = false
        )

        assertNotNull(check.recognizedVehicle)
        assertEquals("Brio RS Audio", check.vehicleDisplayName)
        assertTrue(check.shouldActivateCarMode)
        assertEquals(SmartCarMode.LONG_JOURNEY, check.suggestedDrivingMode)
        assertEquals(7, check.checklistSteps.size)
        assertFalse(check.isSimulated)

        // Simulated mode explicitly marks [SIMULASI]
        val simCheck = btEngine.evaluateVehicleConnected(
            deviceName = "Mobil Simulasi",
            deviceAddress = "SIMULATED",
            vehicleProfiles = dao.getVehicleProfilesOnce(),
            legacyRegisteredIdentifiers = emptySet(),
            autoActivateCarModeSetting = true,
            autoMusicEnabled = true,
            aiEnabled = true,
            isSimulated = true
        )
        assertTrue(simCheck.isSimulated)
        assertTrue(simCheck.checklistSteps.first().contains("[SIMULASI]"))
    }

    @Test
    fun `2 bluetooth disconnect creates safe exit plan without force stopping`() {
        val btEngine = BluetoothAutomationEngine()
        val plan = btEngine.evaluateVehicleDisconnected(
            previousDeviceName = "Brio RS Audio",
            exitCarModeOnDisconnect = true,
            pauseMusicOnDisconnect = true,
            isSimulated = false
        )

        assertEquals("Brio RS Audio", plan.previousVehicleName)
        assertTrue(plan.shouldExitCarMode)
        assertTrue(plan.shouldPauseMusic)
        assertTrue(plan.summaryMessage.contains("Car Disconnected"))
        assertTrue(plan.summaryMessage.contains("Status terakhir tersimpan"))
    }

    @Test
    fun `3 all 7 smart car modes seed and persist user customizations`() = runBlocking {
        val dao = InMemoryAutomationDao()
        val modeManager = SmartCarModeManager()

        val seeded = modeManager.ensureSeeded(dao)
        assertEquals(7, seeded.size)
        SmartCarMode.entries.forEach { expected ->
            assertTrue(seeded.any { it.modeId == expected.id })
        }

        val nightConfig = modeManager.resolveConfig(SmartCarMode.NIGHT_DRIVE, seeded)
        val customized = nightConfig.copy(
            preferredGenre = "Jazz Malam",
            ttsVolumePercent = 65,
            preferredNavigationLabel = "Waze"
        )
        modeManager.saveModeConfig(dao, customized)

        val reloaded = modeManager.resolveConfig(SmartCarMode.NIGHT_DRIVE, dao.getDrivingModesOnce())
        assertEquals("Jazz Malam", reloaded.preferredGenre)
        assertEquals(65, reloaded.ttsVolumePercent)
        assertEquals("Waze", reloaded.preferredNavigationLabel)
    }

    @Test
    fun `4 automation rule engine respects priority time windows mode conditions cooldown and restore`() = runBlocking {
        val dao = InMemoryAutomationDao()
        val ruleEngine = AutomationRuleEngine(cooldownMs = 5_000L)

        val seeded = ruleEngine.ensureSeeded(dao)
        assertEquals(6, seeded.size)

        // Overnight time window (21..5) + condition mode
        val nightRule = AutomationRuleEntity(
            id = "rule_custom_night_focus",
            name = "Malam Larut + Night Drive",
            description = "Aturan jam malam",
            triggerType = AutomationTriggerType.DRIVING_MODE_CHANGED.id,
            triggerValue = SmartCarMode.NIGHT_DRIVE.id,
            conditionModeId = SmartCarMode.NIGHT_DRIVE.id,
            activeStartHour = 21,
            activeEndHour = 5,
            actionType = AutomationActionType.SET_TTS_VOLUME.id,
            actionParam = "65",
            priority = 200,
            isEnabled = true,
            isBuiltIn = false
        )
        dao.upsertAutomationRule(nightRule)

        val lateNightCtx = AutomationEvaluationContext(
            triggerType = AutomationTriggerType.DRIVING_MODE_CHANGED,
            triggerValue = SmartCarMode.NIGHT_DRIVE.id,
            activeMode = SmartCarMode.NIGHT_DRIVE,
            currentHour = 23,
            nowEpochMs = 10_000L
        )
        val matchedLate = ruleEngine.evaluate(dao.getAutomationRulesOnce(), lateNightCtx)
        assertEquals(2, matchedLate.size)
        // Highest priority executes first
        assertEquals("rule_custom_night_focus", matchedLate[0].rule.id)
        assertEquals("rule_night_drive_theme", matchedLate[1].rule.id)

        // Anti-loop cooldown blocks immediate re-fire within 5s
        val immediateRepeat = ruleEngine.evaluate(
            dao.getAutomationRulesOnce(),
            lateNightCtx.copy(nowEpochMs = 11_000L)
        )
        assertTrue(immediateRepeat.isEmpty())

        // After cooldown, midday (12) rejects overnight 21..5 rule but matches built-in theme rule
        val middayMatched = ruleEngine.evaluate(
            dao.getAutomationRulesOnce(),
            lateNightCtx.copy(currentHour = 12, nowEpochMs = 20_000L)
        )
        assertEquals(1, middayMatched.size)
        assertEquals("rule_night_drive_theme", middayMatched.single().rule.id)

        // Disabling a rule prevents firing
        dao.upsertAutomationRule(
            dao.getAutomationRulesOnce().first { it.id == "rule_night_drive_theme" }.copy(isEnabled = false)
        )
        val disabledCheck = ruleEngine.evaluate(
            dao.getAutomationRulesOnce(),
            lateNightCtx.copy(currentHour = 12, nowEpochMs = 30_000L)
        )
        assertTrue(disabledCheck.isEmpty())

        // Restore defaults wipes custom rules and re-enables built-ins
        val restored = ruleEngine.restoreDefaults(dao)
        assertEquals(6, restored.size)
        assertTrue(restored.all { it.isBuiltIn && it.isEnabled })
    }

    @Test
    fun `5 smart dj v5 resolves all 5 journey profiles and protects active music against unpermitted auto switch`() = runBlocking {
        val dao = InMemoryAutomationDao()
        val smartDjManager = SmartDJManager(decisionEngine)
        val profiles = smartDjManager.ensureSeeded(dao)
        assertEquals(5, profiles.size)
        assertEquals(JourneyTripType.LONG_TRIP, smartDjManager.tripTypeForMode(SmartCarMode.LONG_JOURNEY))
        assertEquals(JourneyTripType.RAINY_TRIP, smartDjManager.tripTypeForMode(SmartCarMode.RAINY_DRIVE))

        val weather = WeatherState(condition = WeatherCondition.RAINY, temperatureCelsius = 25.0, locationName = "Bandung")
        val prefsNoSwitch = MusicPreferencesEntity(allowAutoPlaylistSwitch = false, autoMusicEnabled = true)

        val autoWhilePlaying = smartDjManager.buildSmartDjV5Plan(
            activeMode = SmartCarMode.LONG_JOURNEY,
            tripType = JourneyTripType.LONG_TRIP,
            tripProfiles = profiles,
            preferences = prefsNoSwitch,
            currentHour = 10,
            weather = weather,
            genrePrefs = emptyList(),
            moodPrefs = emptyList(),
            timePrefs = emptyList(),
            playlists = emptyList(),
            history = emptyList(),
            providerDisplayName = "YouTube Music",
            isCurrentlyPlaying = true,
            fromAutoTrigger = true
        )
        assertTrue(autoWhilePlaying.shouldSuppressSwitchWhilePlaying)
        assertEquals(70, autoWhilePlaying.targetMediaVolumePercent)

        val manualCommand = smartDjManager.buildSmartDjV5Plan(
            activeMode = SmartCarMode.LONG_JOURNEY,
            tripType = JourneyTripType.LONG_TRIP,
            tripProfiles = profiles,
            preferences = prefsNoSwitch,
            currentHour = 10,
            weather = weather,
            genrePrefs = emptyList(),
            moodPrefs = emptyList(),
            timePrefs = emptyList(),
            playlists = emptyList(),
            history = emptyList(),
            providerDisplayName = "YouTube Music",
            isCurrentlyPlaying = true,
            fromAutoTrigger = false
        )
        assertFalse(manualCommand.shouldSuppressSwitchWhilePlaying)
    }

    @Test
    fun `6 navigation manager seeds default destinations and manages destination history`() = runBlocking {
        val dao = InMemoryAutomationDao()
        val navManager = NavigationManager()

        val seeded = navManager.ensureSeeded(dao)
        assertEquals(4, seeded.size)
        assertTrue(seeded.any { it.label == "SPBU Terdekat" })

        var csv = ""
        csv = navManager.appendDestinationHistoryCsv(csv, "Bandung", maxEntries = 3)
        csv = navManager.appendDestinationHistoryCsv(csv, "Jakarta", maxEntries = 3)
        csv = navManager.appendDestinationHistoryCsv(csv, "bandung", maxEntries = 3) // deduplicates case-insensitively
        val parsed = navManager.parseDestinationHistoryCsv(csv)
        assertEquals(listOf("bandung", "Jakarta"), parsed)
    }

    @Test
    fun `7 journey manager tracks lifecycle duration notes and permission-gated location snapshot`() = runBlocking {
        val dao = InMemoryAutomationDao()
        val journeyManager = JourneyManager()

        // Without opt-in & permission, locationCitySnapshot must stay null
        val noConsentJourney = journeyManager.startJourney(
            dao = dao,
            mode = SmartCarMode.LONG_JOURNEY,
            tripType = JourneyTripType.LONG_TRIP,
            title = "Tol Cipularang",
            destinationName = "Bandung",
            allowLocationSnapshot = false,
            hasLocationPermission = true,
            citySnapshot = "Jakarta",
            nowEpochMs = 100_000L
        )
        assertNull(noConsentJourney.locationCitySnapshot)
        assertTrue(noConsentJourney.isActive)

        // Elapsed duration updates accurately
        val elapsed = journeyManager.calculateElapsedSeconds(noConsentJourney, nowEpochMs = 225_000L)
        assertEquals(125L, elapsed)
        assertEquals("02:05", journeyManager.formatDuration(elapsed))
        assertEquals("01:01:05", journeyManager.formatDuration(3665L))

        journeyManager.updateActiveJourneyNotes(dao, "Isi BBM di Rest Area KM 57")
        val updated = dao.getActiveJourneyOnce()
        assertEquals("Isi BBM di Rest Area KM 57", updated?.notes)

        // Starting a new journey with consent closes previous journey and records city snapshot
        val consentedJourney = journeyManager.startJourney(
            dao = dao,
            mode = SmartCarMode.NIGHT_DRIVE,
            tripType = JourneyTripType.NIGHT_TRIP,
            title = "Pulang Malam",
            allowLocationSnapshot = true,
            hasLocationPermission = true,
            citySnapshot = "Bandung",
            nowEpochMs = 300_000L
        )
        assertEquals("Bandung", consentedJourney.locationCitySnapshot)

        val finished = journeyManager.endActiveJourney(dao, notesAppend = "Tiba selamat", nowEpochMs = 360_000L)
        assertNotNull(finished)
        assertFalse(finished!!.isActive)
        assertEquals(60L, finished.durationSeconds)
        assertEquals(2, dao.getJourneyHistoryOnce().size)
    }

    @Test
    fun `8 monyet ai v5 parses natural indonesian automation commands and gates sensitive actions`() {
        val parser = CommandParser(moodEngine)
        val validator = CommandValidator(moodEngine)
        val integration = MonyetAIIntegration()

        val longTrip = parser.parseOfflineMulti("Hey Monyet, kita mau perjalanan jauh").first()
        assertEquals(RegisteredIntent.SET_DRIVING_MODE, longTrip.intent)
        assertEquals("LONG_JOURNEY", longTrip.drivingModeId)

        val nightDrive = parser.parseOfflineMulti("aktifkan Night Drive").first()
        assertEquals(RegisteredIntent.SET_DRIVING_MODE, nightDrive.intent)
        assertEquals("NIGHT_DRIVE", nightDrive.drivingModeId)

        val rainyDrive = parser.parseOfflineMulti("aktifkan mode hujan").first()
        assertEquals(RegisteredIntent.SET_DRIVING_MODE, rainyDrive.intent)
        assertEquals("RAINY_DRIVE", rainyDrive.drivingModeId)

        val journeyMusic = parser.parseOfflineMulti("putar musik untuk perjalanan").first()
        assertEquals(RegisteredIntent.PLAY_MUSIC, journeyMusic.intent)
        assertEquals(MoodCategory.ROAD_TRIP, journeyMusic.mood)

        val disableSmartDj = parser.parseOfflineMulti("nonaktifkan Smart DJ").first()
        assertEquals(RegisteredIntent.DISABLE_SMART_DJ, disableSmartDj.intent)

        val navCenter = parser.parseOfflineMulti("buka pusat navigasi").first()
        assertEquals(RegisteredIntent.OPEN_NAVIGATION_CENTER, navCenter.intent)

        val endTrip = parser.parseOfflineMulti("akhiri perjalanan sekarang").first()
        assertEquals(RegisteredIntent.END_JOURNEY, endTrip.intent)

        // Validator normalizes VIOLET theme variants and validates V5 intents
        val validated = validator.validatePlan(
            rawActions = listOf(
                RawAiActionInput(intentName = "SET_DRIVING_MODE", drivingModeId = "FOCUS_DRIVE"),
                RawAiActionInput(intentName = "CHANGE_THEME", themeMode = "VIOLET")
            ),
            rawReply = "Siap.",
            originalTranscript = "tes v5",
            usedOfflineParser = false
        )
        assertTrue(validated.isValidated)
        assertEquals("FOCUS_DRIVE", validated.actions[0].drivingModeId)
        assertEquals("VIOLET_COCKPIT", validated.actions[1].themeMode)

        // Sensitive actions require explicit user confirmation
        assertTrue(integration.requiresUserConfirmation(listOf(VoiceActionCommand(intent = RegisteredIntent.RESET_MUSIC_PREFERENCES))))
        assertTrue(integration.requiresUserConfirmation(listOf(VoiceActionCommand(intent = RegisteredIntent.DISABLE_AUTO_MUSIC))))
        assertTrue(integration.requiresUserConfirmation(listOf(VoiceActionCommand(intent = RegisteredIntent.DISABLE_CAR_MODE))))
        assertFalse(integration.requiresUserConfirmation(listOf(VoiceActionCommand(intent = RegisteredIntent.SET_DRIVING_MODE, drivingModeId = "NIGHT_DRIVE"))))
    }

    @Test
    fun `9 smart dashboard manager adapts widgets and unlocks on parking mode`() {
        val modeManager = SmartCarModeManager()
        val dashManager = SmartDashboardManager()
        val defaults = modeManager.defaultModeConfigs()

        val focusConfig = modeManager.resolveConfig(SmartCarMode.FOCUS_DRIVE, defaults)
        val focusDash = dashManager.resolveDashboardState(
            activeMode = SmartCarMode.FOCUS_DRIVE,
            modeConfig = focusConfig,
            isCarModeActive = true,
            drivingMotionLock = false,
            networkStatus = NetworkConnectivityStatus.ONLINE_CELLULAR,
            activeJourney = JourneyHistoryEntity(
                id = 1L,
                modeId = SmartCarMode.FOCUS_DRIVE.id,
                tripType = JourneyTripType.SHORT_TRIP.id,
                title = "Menuju Kantor",
                startedAtEpochMs = 10_000L,
                isActive = true
            ),
            nowEpochMs = 70_000L
        )
        assertTrue(focusDash.isSafetySimplifiedUi)
        assertEquals(setOf(DashboardWidgetType.NAVIGATION, DashboardWidgetType.AI_STATUS, DashboardWidgetType.JOURNEY), focusDash.visibleWidgets)
        assertEquals(60L, focusDash.activeJourneyElapsedSeconds)
        assertEquals(NetworkConnectivityStatus.ONLINE_CELLULAR, focusDash.networkStatus)

        val parkingConfig = modeManager.resolveConfig(SmartCarMode.PARKING_MODE, defaults)
        val parkingDash = dashManager.resolveDashboardState(
            activeMode = SmartCarMode.PARKING_MODE,
            modeConfig = parkingConfig,
            isCarModeActive = true,
            drivingMotionLock = false,
            networkStatus = NetworkConnectivityStatus.ONLINE_WIFI,
            activeJourney = null
        )
        assertFalse(parkingDash.isSafetySimplifiedUi)
        assertNull(parkingDash.activeJourneyElapsedSeconds)
    }
}

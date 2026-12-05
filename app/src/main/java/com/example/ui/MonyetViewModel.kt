package com.example.ui

import android.Manifest
import android.app.Application
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.os.BatteryManager
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.VoiceAssistantController
import com.example.ai.VoiceUiStatus
import com.example.automation.AutomationActionType
import com.example.automation.AutomationEvaluationContext
import com.example.automation.AutomationRuleEngine
import com.example.automation.AutomationTriggerType
import com.example.automation.BluetoothAutomationEngine
import com.example.automation.JourneyManager
import com.example.automation.JourneyTripType
import com.example.automation.MatchedAutomationAction
import com.example.automation.MonyetAIIntegration
import com.example.automation.NavigationAppCandidate
import com.example.automation.NavigationManager
import com.example.automation.NetworkConnectivityStatus
import com.example.automation.SmartCarMode
import com.example.automation.SmartCarModeManager
import com.example.automation.SmartDJManager
import com.example.automation.SmartDashboardManager
import com.example.automation.SmartDashboardState
import com.example.data.local.AutomationHistoryEntity
import com.example.data.local.AutomationRuleEntity
import com.example.data.local.DrivingModeConfigEntity
import com.example.data.local.FavoriteDestinationEntity
import com.example.data.local.GenrePreferencesEntity
import com.example.data.local.JourneyHistoryEntity
import com.example.data.local.JourneyMusicProfileEntity
import com.example.data.local.ListeningHistoryEntity
import com.example.data.local.MonyetDatabase
import com.example.data.local.MoodPreferencesEntity
import com.example.data.local.MusicPreferencesEntity
import com.example.data.local.PlaylistPreferencesEntity
import com.example.data.local.TimePreferencesEntity
import com.example.data.local.UpdateDistributionPrefs
import com.example.data.local.V5AutomationPersistedPrefs
import com.example.data.local.VehicleProfileEntity
import com.example.data.local.VoiceMemoryEntity
import com.example.data.local.WeatherCacheStore
import com.example.update.ApkDownloadState
import com.example.update.GitHubUpdateManager
import com.example.update.GitHubUrlValidator
import com.example.update.InstallerLaunchResult
import com.example.update.ReleaseChannel
import com.example.update.UpdateCheckState
import com.example.engine.ManualCityPreset
import com.example.engine.MoodCategory
import com.example.engine.MoodEngine
import com.example.engine.MusicDecisionEngine
import com.example.engine.SmartDjRecommendation
import com.example.engine.TimeEngine
import com.example.engine.TimePeriod
import com.example.engine.UserPreferenceEngine
import com.example.engine.WeatherCondition
import com.example.engine.WeatherRepository
import com.example.engine.WeatherState
import com.example.launcher.InstalledAppInfo
import com.example.launcher.InstalledAppsRepository
import com.example.music.BluetoothCarController
import com.example.music.BluetoothCarStatus
import com.example.music.MediaPlaybackSnapshot
import com.example.music.MediaSessionBridge
import com.example.music.MusicExecutionResult
import com.example.music.MusicProviderRegistry
import com.example.music.MusicProviderStatus
import com.example.ui.theme.CockpitThemeMode
import com.example.voice.AIConversationEngine
import com.example.voice.ActionExecutor
import com.example.voice.ActionStepResult
import com.example.voice.AndroidActionEnvironment
import com.example.voice.BluetoothDisconnectBehavior
import com.example.voice.CommandParser
import com.example.voice.CommandValidator
import com.example.voice.ConversationBrainResult
import com.example.voice.ConversationContextManager
import com.example.voice.LocalWakeWordEngine
import com.example.voice.RegisteredIntent
import com.example.voice.TtsVoiceSettings
import com.example.voice.ValidatedVoicePlan
import com.example.voice.VoiceSessionConfig
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class DriveRoute(val label: String) {
    DASHBOARD("Dashboard"),
    NAVIGATION_CENTER("Navigasi"),
    MUSIC_CENTER("Music"),
    VOICE_AI("Hey Monyet"),
    AUTOMATION_CENTER("Otomasi"),
    CAR_MODE("Car Mode"),
    APPS("Apps"),
    SETTINGS("Settings")
}

data class VoiceLogItem(
    val id: Long = System.currentTimeMillis(),
    val userQuery: String,
    val aiReply: String,
    val commandLabel: String,
    val steps: List<ActionStepResult> = emptyList(),
    val isOffline: Boolean = false,
    val isError: Boolean = false
)

data class PendingVoicePlanConfirmation(
    val rawInput: String,
    val plan: ValidatedVoicePlan,
    val usedOfflineFallback: Boolean,
    val description: String
)

data class CockpitUiState(
    val currentTimeText: String = "--:--",
    val currentDateText: String = "",
    val currentHour: Int = 12,
    val preferences: MusicPreferencesEntity = MusicPreferencesEntity(),
    val weather: WeatherState = WeatherState(),
    val recommendation: SmartDjRecommendation? = null,
    val mediaSnapshot: MediaPlaybackSnapshot = MediaPlaybackSnapshot(),
    val bluetoothStatus: BluetoothCarStatus = BluetoothCarStatus(),
    val voiceStatus: VoiceUiStatus = VoiceUiStatus(),
    val providerStatuses: List<MusicProviderStatus> = emptyList(),
    val genrePreferences: List<GenrePreferencesEntity> = emptyList(),
    val moodPreferences: List<MoodPreferencesEntity> = emptyList(),
    val timePreferences: List<TimePreferencesEntity> = emptyList(),
    val playlists: List<PlaylistPreferencesEntity> = emptyList(),
    val listeningHistory: List<ListeningHistoryEntity> = emptyList(),
    val voiceMemories: List<VoiceMemoryEntity> = emptyList(),
    val installedApps: List<InstalledAppInfo> = emptyList(),
    val pinnedAppPackages: Set<String> = emptySet(),
    val registeredCarDevices: Set<String> = emptySet(),
    val isDefaultLauncher: Boolean = false,
    val drivingMotionLock: Boolean = false,
    val currentMediaVolumePercent: Int = 60,
    val batteryPercent: Int = 85,
    val isBatteryCharging: Boolean = false,
    val voiceLogs: List<VoiceLogItem> = emptyList(),
    val isAiThinking: Boolean = false,
    val lastExecutionMessage: String? = null,
    val autoPlayPipelineLog: List<String> = emptyList(),
    val citySearchResults: List<ManualCityPreset> = emptyList(),
    // V5 Smart Car Automation State
    val v5Prefs: V5AutomationPersistedPrefs = V5AutomationPersistedPrefs(),
    val smartDashboard: SmartDashboardState = SmartDashboardState(),
    val drivingModes: List<DrivingModeConfigEntity> = emptyList(),
    val vehicleProfiles: List<VehicleProfileEntity> = emptyList(),
    val automationRules: List<AutomationRuleEntity> = emptyList(),
    val automationHistory: List<AutomationHistoryEntity> = emptyList(),
    val journeyHistory: List<JourneyHistoryEntity> = emptyList(),
    val activeJourney: JourneyHistoryEntity? = null,
    val activeJourneyDurationFormatted: String = "00:00",
    val favoriteDestinations: List<FavoriteDestinationEntity> = emptyList(),
    val destinationHistory: List<String> = emptyList(),
    val journeyMusicProfiles: List<JourneyMusicProfileEntity> = emptyList(),
    val availableNavigationApps: List<NavigationAppCandidate> = emptyList(),
    val networkStatus: NetworkConnectivityStatus = NetworkConnectivityStatus.OFFLINE,
    val pendingVoiceConfirmation: PendingVoicePlanConfirmation? = null,
    val simulatedBluetoothVehicleName: String? = null,
    // GitHub Release Distribution State
    val installedVersionName: String = "1.0.0",
    val installedVersionCode: Int = 1,
    val githubRepoSlug: String = "",
    val releaseChannel: ReleaseChannel = ReleaseChannel.STABLE,
    val updateCheckState: UpdateCheckState = UpdateCheckState.Idle,
    val apkDownloadState: ApkDownloadState = ApkDownloadState.Idle,
    val canRequestPackageInstalls: Boolean = false
)

class MonyetViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val database = MonyetDatabase.getInstance(application)
    private val automationDao = database.automationDao()
    private val cacheStore = WeatherCacheStore(application)
    private val timeEngine = TimeEngine()
    private val moodEngine = MoodEngine()
    private val preferenceEngine = UserPreferenceEngine(database.musicDao(), timeEngine)
    private val decisionEngine = MusicDecisionEngine(timeEngine, moodEngine)
    private val weatherRepository = WeatherRepository(application, cacheStore)
    private val providerRegistry = MusicProviderRegistry(application)
    val appsRepository = InstalledAppsRepository(application)

    // V3 Modular Voice & AI Stack
    private val wakeWordEngine = LocalWakeWordEngine()
    private val commandParser = CommandParser(moodEngine)
    private val commandValidator = CommandValidator(moodEngine)
    private val conversationContext = ConversationContextManager()
    private val aiBrain = AIConversationEngine(wakeWordEngine, commandParser, commandValidator)

    // V5 Smart Car Automation Stack
    private val smartCarModeManager = SmartCarModeManager()
    private val automationRuleEngine = AutomationRuleEngine()
    private val bluetoothAutomationEngine = BluetoothAutomationEngine()
    private val smartDjManager = SmartDJManager(decisionEngine)
    private val navigationManager = NavigationManager()
    private val journeyManager = JourneyManager()
    private val smartDashboardManager = SmartDashboardManager()
    private val monyetAiV5Integration = MonyetAIIntegration()

    private val _currentRoute = MutableStateFlow(DriveRoute.DASHBOARD)
    val currentRoute: StateFlow<DriveRoute> = _currentRoute.asStateFlow()

    private val _weatherState = MutableStateFlow(WeatherState())
    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    private val _isDefaultLauncher = MutableStateFlow(false)
    private val _voiceLogs = MutableStateFlow<List<VoiceLogItem>>(emptyList())
    private val _isAiThinking = MutableStateFlow(false)
    private val _lastExecutionMessage = MutableStateFlow<String?>(null)
    private val _autoPlayPipelineLog = MutableStateFlow<List<String>>(emptyList())
    private val _citySearchResults = MutableStateFlow<List<ManualCityPreset>>(weatherRepository.presetCities)
    private val _clockTick = MutableStateFlow(System.currentTimeMillis())
    private val _mediaVolumePercent = MutableStateFlow(MediaSessionBridge.getMediaVolumePercent(application))
    private val _batteryStatus = MutableStateFlow(readBatteryTelemetry(application))
    private val _networkStatus = MutableStateFlow(smartDashboardManager.readRealConnectivityStatus(application))
    private val _availableNavApps = MutableStateFlow<List<NavigationAppCandidate>>(navigationManager.discoverNavigationApps(application))
    private val _pendingVoiceConfirmation = MutableStateFlow<PendingVoicePlanConfirmation?>(null)
    private val _simulatedVehicleName = MutableStateFlow<String?>(null)

    // GitHub Release & APK Distribution Stack
    private val updateManager = GitHubUpdateManager(application)
    private val _updateCheckState = MutableStateFlow<UpdateCheckState>(UpdateCheckState.Idle)
    private val _apkDownloadState = MutableStateFlow<ApkDownloadState>(ApkDownloadState.Idle)
    private val _canRequestPackageInstalls = MutableStateFlow(updateManager.canRequestPackageInstalls())

    private var connectivityCallback: ConnectivityManager.NetworkCallback? = null

    val bluetoothController = BluetoothCarController(
        context = application,
        onCarConnectedTrigger = { deviceName, deviceAddress ->
            viewModelScope.launch {
                handleCarBluetoothConnected(deviceName, deviceAddress)
            }
        },
        onCarDisconnectedTrigger = { previousDeviceName ->
            viewModelScope.launch {
                handleCarBluetoothDisconnected(previousDeviceName)
            }
        }
    )

    val voiceController = VoiceAssistantController(application) { transcript, fromWakeWord ->
        submitVoiceOrTextCommand(transcript, fromWakeWord)
    }

    private val actionEnvironment = AndroidActionEnvironment(
        context = application,
        stateProvider = { uiState.value },
        timeEngine = timeEngine,
        preferenceEngine = preferenceEngine,
        weatherRepository = weatherRepository,
        providerRegistry = providerRegistry,
        appsRepository = appsRepository,
        onPlayRecommended = { providerOverride, genreOverride, moodOverride ->
            val currentRec = uiState.value.recommendation
            val resolvedRec = if (currentRec != null) {
                val targetProvider = providerRegistry.getProvider(providerOverride ?: currentRec.providerId)
                currentRec.copy(
                    providerId = targetProvider.id,
                    providerDisplayName = targetProvider.displayName,
                    recommendedGenre = genreOverride ?: currentRec.recommendedGenre,
                    selectedMood = moodOverride ?: currentRec.selectedMood
                )
            } else {
                null
            }
            executeRecommendedPlayback(overrideRecommendation = resolvedRec, fromAutoTrigger = false)
        },
        onActivateCarMode = { activateCarModeAndRunPipeline("Perintah Suara Car Mode") },
        onExitCarMode = { exitCarMode() },
        onNavigateRoute = { route -> navigateTo(route) },
        onSetDrivingMode = { modeId, tripTypeId ->
            val mode = SmartCarMode.fromId(modeId)
            selectDrivingMode(mode, applyThemeAndVolume = true, triggerRules = true)
            if (!tripTypeId.isNullOrBlank() && uiState.value.activeJourney == null && mode != SmartCarMode.PARKING_MODE) {
                startJourney(JourneyTripType.fromId(tripTypeId), title = mode.displayName)
            }
            ActionStepResult(
                intent = RegisteredIntent.SET_DRIVING_MODE,
                label = RegisteredIntent.SET_DRIVING_MODE.indonesianTitle,
                success = true,
                detail = "Mode berkendara diubah ke ${mode.displayName}."
            )
        },
        onStartJourney = { tripTypeId, destinationName ->
            val trip = JourneyTripType.fromId(tripTypeId)
            val created = startJourneyInternal(tripType = trip, title = destinationName ?: trip.displayName, destinationName = destinationName.orEmpty())
            ActionStepResult(
                intent = RegisteredIntent.START_JOURNEY,
                label = RegisteredIntent.START_JOURNEY.indonesianTitle,
                success = true,
                detail = "Perjalanan '${created.title}' dimulai (${trip.displayName})."
            )
        },
        onEndJourney = {
            val finished = endActiveJourneyInternal()
            ActionStepResult(
                intent = RegisteredIntent.END_JOURNEY,
                label = RegisteredIntent.END_JOURNEY.indonesianTitle,
                success = finished != null,
                detail = if (finished != null) {
                    "Perjalanan '${finished.title}' diakhiri (${journeyManager.formatDuration(finished.durationSeconds)})."
                } else {
                    "Belum ada perjalanan aktif saat ini."
                }
            )
        },
        onDisableSmartDj = {
            preferenceEngine.updatePreferences {
                it.copy(autoMusicEnabled = false, allowAutoPlaylistSwitch = false)
            }
            ActionStepResult(
                intent = RegisteredIntent.DISABLE_SMART_DJ,
                label = RegisteredIntent.DISABLE_SMART_DJ.indonesianTitle,
                success = true,
                detail = "Smart DJ dinonaktifkan; musik tetap di kontrol manual Anda."
            )
        },
        onRecordDestination = { dest -> recordDestinationHistory(dest) }
    )

    private val actionExecutor = ActionExecutor(actionEnvironment)

    private val baseDataFlow = combine(
        preferenceEngine.preferencesFlow,
        _weatherState,
        preferenceEngine.genrePreferencesFlow,
        preferenceEngine.moodPreferencesFlow,
        preferenceEngine.timePreferencesFlow
    ) { prefs, weather, genres, moods, times ->
        BaseDataBundle(prefs, weather, genres, moods, times)
    }

    private val mediaAndLibraryFlow = combine(
        preferenceEngine.playlistPreferencesFlow,
        preferenceEngine.listeningHistoryFlow,
        MediaSessionBridge.snapshot,
        bluetoothController.status,
        voiceController.status
    ) { playlists, history, media, bt, voice ->
        MediaLibraryBundle(playlists, history, media, bt, voice)
    }

    private val uiExtrasFlow = combine(
        _installedApps,
        cacheStore.pinnedAppsFlow,
        cacheStore.registeredCarBluetoothDevicesFlow,
        cacheStore.drivingMotionLockFlow,
        _clockTick
    ) { apps, pinned, regBt, drivingLock, tick ->
        UiExtrasBundle(apps, pinned, regBt, drivingLock, tick)
    }

    private val voiceLogsAndVolumeFlow = combine(
        _voiceLogs,
        preferenceEngine.voiceMemoriesFlow,
        _mediaVolumePercent
    ) { logs, memories, volume ->
        Triple(logs, memories, volume)
    }

    private val v5DbFlowA = combine(
        automationDao.observeVehicleProfiles(),
        automationDao.observeDrivingModes(),
        automationDao.observeAutomationRules(),
        automationDao.observeAutomationHistory(),
        automationDao.observeJourneyHistory()
    ) { vehicles, modes, rules, autoHist, journeys ->
        V5DbBundleA(vehicles, modes, rules, autoHist, journeys)
    }

    private val v5DbFlowB = combine(
        automationDao.observeFavoriteDestinations(),
        automationDao.observeJourneyMusicProfiles(),
        cacheStore.v5AutomationPrefsFlow,
        _networkStatus,
        _availableNavApps
    ) { favDests, tripProfiles, v5Prefs, netStatus, navApps ->
        V5DbBundleB(favDests, tripProfiles, v5Prefs, netStatus, navApps)
    }

    private val v5CombinedFlow = combine(
        v5DbFlowA,
        v5DbFlowB,
        _pendingVoiceConfirmation,
        _simulatedVehicleName
    ) { a, b, pendingConfirm, simVehicle ->
        V5CombinedBundle(a, b, pendingConfirm, simVehicle)
    }

    private val coreAndStatusFlow = combine(
        baseDataFlow,
        mediaAndLibraryFlow,
        uiExtrasFlow,
        voiceLogsAndVolumeFlow,
        combine(_isAiThinking, _lastExecutionMessage, _autoPlayPipelineLog, _isDefaultLauncher, _citySearchResults) { a, b, c, d, e ->
            StatusBundle(a, b, c, d, e)
        }
    ) { base, mediaLib, extras, logsMemoriesVol, status ->
        CoreCombinedBundle(base, mediaLib, extras, logsMemoriesVol, status)
    }

    private val updateDistributionFlow = combine(
        cacheStore.updateDistributionPrefsFlow,
        _updateCheckState,
        _apkDownloadState,
        _canRequestPackageInstalls
    ) { prefs, checkState, downloadState, canInstall ->
        UpdateDistributionBundle(prefs, checkState, downloadState, canInstall)
    }

    val uiState: StateFlow<CockpitUiState> = combine(
        coreAndStatusFlow,
        v5CombinedFlow,
        updateDistributionFlow
    ) { core, v5, upd ->
        val base = core.base
        val mediaLib = core.mediaLib
        val extras = core.extras
        val logsMemoriesVol = core.logsMemoriesVol
        val status = core.status

        val hour = timeEngine.getCurrentHour(base.prefs.manualHourOverride)
        val activeMode = SmartCarMode.fromId(v5.b.v5Prefs.activeDrivingModeId)
        val modeConfig = smartCarModeManager.resolveConfig(activeMode, v5.a.modes)
        val tripType = smartDjManager.tripTypeForMode(activeMode)
        val selectedProvider = providerRegistry.getProvider(base.prefs.defaultProviderId)

        val djPlan = smartDjManager.buildSmartDjV5Plan(
            activeMode = activeMode,
            tripType = tripType,
            tripProfiles = v5.b.tripProfiles,
            preferences = base.prefs,
            currentHour = hour,
            weather = base.weather,
            genrePrefs = base.genres,
            moodPrefs = base.moods,
            timePrefs = base.times,
            playlists = mediaLib.playlists,
            history = mediaLib.history,
            providerDisplayName = selectedProvider.displayName,
            isCurrentlyPlaying = mediaLib.media.isPlaying,
            fromAutoTrigger = false
        )

        val activeJourney = v5.a.journeys.firstOrNull { it.isActive }
        val activeJourneySec = journeyManager.calculateElapsedSeconds(activeJourney, extras.tick)
        val smartDash = smartDashboardManager.resolveDashboardState(
            activeMode = activeMode,
            modeConfig = modeConfig,
            isCarModeActive = mediaLib.bt.isCarModeActive || v5.simulatedVehicleName != null,
            drivingMotionLock = extras.drivingLock,
            networkStatus = v5.b.netStatus,
            activeJourney = activeJourney,
            nowEpochMs = extras.tick
        )

        val timeFmt = SimpleDateFormat("HH:mm", Locale.getDefault())
        val dateFmt = SimpleDateFormat("EEE, d MMM yyyy", Locale.forLanguageTag("id-ID"))
        val now = Date(extras.tick)

        CockpitUiState(
            currentTimeText = if (base.prefs.manualHourOverride != null) {
                String.format("%02d:00 (Manual)", hour)
            } else {
                timeFmt.format(now)
            },
            currentDateText = dateFmt.format(now),
            currentHour = hour,
            preferences = base.prefs,
            weather = base.weather,
            recommendation = djPlan.recommendation,
            mediaSnapshot = mediaLib.media,
            bluetoothStatus = mediaLib.bt,
            voiceStatus = mediaLib.voice,
            providerStatuses = providerRegistry.getAllStatuses(mediaLib.media.activePackageName),
            genrePreferences = base.genres,
            moodPreferences = base.moods,
            timePreferences = base.times,
            playlists = mediaLib.playlists,
            listeningHistory = mediaLib.history,
            voiceMemories = logsMemoriesVol.second,
            installedApps = extras.apps,
            pinnedAppPackages = extras.pinned,
            registeredCarDevices = extras.regBt,
            isDefaultLauncher = status.isDefaultLauncher,
            drivingMotionLock = extras.drivingLock,
            currentMediaVolumePercent = logsMemoriesVol.third,
            batteryPercent = _batteryStatus.value.first,
            isBatteryCharging = _batteryStatus.value.second,
            voiceLogs = logsMemoriesVol.first,
            isAiThinking = status.isAiThinking,
            lastExecutionMessage = status.lastExecMessage,
            autoPlayPipelineLog = status.pipelineLog,
            citySearchResults = status.cityResults,
            v5Prefs = v5.b.v5Prefs,
            smartDashboard = smartDash,
            drivingModes = v5.a.modes,
            vehicleProfiles = v5.a.vehicles,
            automationRules = v5.a.rules,
            automationHistory = v5.a.autoHist,
            journeyHistory = v5.a.journeys,
            activeJourney = activeJourney,
            activeJourneyDurationFormatted = if (activeJourney != null) journeyManager.formatDuration(activeJourneySec) else "00:00",
            favoriteDestinations = v5.b.favDests,
            destinationHistory = navigationManager.parseDestinationHistoryCsv(v5.b.v5Prefs.destinationHistoryCsv),
            journeyMusicProfiles = v5.b.tripProfiles,
            availableNavigationApps = v5.b.navApps,
            networkStatus = v5.b.netStatus,
            pendingVoiceConfirmation = v5.pendingConfirm,
            simulatedBluetoothVehicleName = v5.simulatedVehicleName,
            installedVersionName = updateManager.installedVersionName(),
            installedVersionCode = updateManager.installedVersionCode(),
            githubRepoSlug = upd.prefs.githubRepoSlug.ifBlank { updateManager.defaultRepoSlug() },
            releaseChannel = ReleaseChannel.fromId(upd.prefs.releaseChannelId),
            updateCheckState = upd.checkState,
            apkDownloadState = upd.downloadState,
            canRequestPackageInstalls = upd.canInstall
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = CockpitUiState()
    )

    init {
        viewModelScope.launch {
            preferenceEngine.ensureInitialized()
            smartCarModeManager.ensureSeeded(automationDao)
            automationRuleEngine.ensureSeeded(automationDao)
            smartDjManager.ensureSeeded(automationDao)
            navigationManager.ensureSeeded(automationDao)
            _weatherState.value = weatherRepository.loadCachedWeather()
            _weatherState.value = weatherRepository.refreshCurrentWeather()
            refreshInstalledApps()
            refreshSystemBridges()
        }
        // Keep TTS, VoiceSessionConfig, DataStore recovery prefs & AI disabled state synchronized with Room
        viewModelScope.launch {
            preferenceEngine.preferencesFlow.collect { prefs ->
                voiceController.updateTtsSettings(
                    TtsVoiceSettings(
                        enabled = voiceController.status.value.voiceOutputEnabled && prefs.aiEnabled,
                        speechRate = prefs.ttsSpeechRate,
                        volumePercent = prefs.ttsVolumePercent,
                        pauseMs = prefs.ttsPauseMs
                    )
                )
                val sessionConfig = VoiceSessionConfig(
                    alwaysReadyEnabled = prefs.alwaysReadyEnabled,
                    wakeWordEnabled = prefs.wakeWordEnabled,
                    pushToTalkEnabled = prefs.pushToTalkEnabled,
                    sensitivity = prefs.wakeWordSensitivity,
                    languageTag = prefs.voiceLanguageTag,
                    voiceResponseEnabled = voiceController.status.value.voiceOutputEnabled,
                    listeningTimeoutMs = prefs.listeningTimeoutMs,
                    carBluetoothStandbyEnabled = prefs.autoWakeWordOnCarBluetooth,
                    bluetoothDisconnectBehavior = BluetoothDisconnectBehavior.fromId(prefs.bluetoothDisconnectBehavior)
                )
                voiceController.applySessionConfig(
                    config = sessionConfig,
                    aiEnabled = prefs.aiEnabled
                )
                cacheStore.saveWakeWordPrefs(
                    alwaysReadyEnabled = prefs.alwaysReadyEnabled && prefs.aiEnabled,
                    wakeWordEnabled = prefs.wakeWordEnabled,
                    sensitivity = prefs.wakeWordSensitivity
                )
                conversationContext.syncEnvironment(
                    providerId = prefs.defaultProviderId,
                    navigationAppLabel = prefs.defaultNavigationLabel,
                    volumePercent = MediaSessionBridge.getMediaVolumePercent(getApplication()),
                    activeMood = MoodCategory.fromId(prefs.selectedMoodOverride)
                )
            }
        }
        viewModelScope.launch {
            while (true) {
                val intervalMs = if (uiState.value.activeJourney != null) 1_000L else 15_000L
                delay(intervalMs)
                _clockTick.value = System.currentTimeMillis()
                _batteryStatus.value = readBatteryTelemetry(getApplication())
            }
        }
        registerNetworkCallback()
        bluetoothController.register()
    }

    private fun registerNetworkCallback() {
        val cm = getApplication<Application>().getSystemService(ConnectivityManager::class.java) ?: return
        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                _networkStatus.value = smartDashboardManager.readRealConnectivityStatus(getApplication())
            }

            override fun onLost(network: Network) {
                _networkStatus.value = smartDashboardManager.readRealConnectivityStatus(getApplication())
            }
        }
        connectivityCallback = cb
        try {
            cm.registerDefaultNetworkCallback(cb)
        } catch (_: Exception) {
        }
    }

    fun navigateTo(route: DriveRoute) {
        _currentRoute.value = route
    }

    fun refreshSystemBridges() {
        MediaSessionBridge.refresh(getApplication())
        _mediaVolumePercent.value = MediaSessionBridge.getMediaVolumePercent(getApplication())
        _batteryStatus.value = readBatteryTelemetry(getApplication())
        _networkStatus.value = smartDashboardManager.readRealConnectivityStatus(getApplication())
        _availableNavApps.value = navigationManager.discoverNavigationApps(getApplication())
        bluetoothController.refreshPairedDevices()
        voiceController.refreshPermissionState()
        _isDefaultLauncher.value = appsRepository.isDefaultLauncher()
        _canRequestPackageInstalls.value = updateManager.canRequestPackageInstalls()
    }

    // ---- GitHub Releases Update & Download Center ----

    fun saveGitHubUpdateSettings(repoSlug: String, channel: ReleaseChannel) {
        val normalized = GitHubUrlValidator.normalizeRepoSlug(repoSlug)
        viewModelScope.launch {
            cacheStore.saveUpdateDistributionPrefs(normalized, channel.id)
            _updateCheckState.value = if (normalized.isBlank()) {
                UpdateCheckState.Unconfigured
            } else {
                UpdateCheckState.Idle
            }
        }
    }

    fun checkForGitHubUpdates() {
        val state = uiState.value
        val slug = state.githubRepoSlug.ifBlank { updateManager.defaultRepoSlug() }
        val channel = state.releaseChannel
        viewModelScope.launch {
            _updateCheckState.value = UpdateCheckState.Checking
            _updateCheckState.value = updateManager.checkForUpdates(
                repoSlug = slug,
                channel = channel,
                installedVersion = updateManager.installedVersionName()
            )
        }
    }

    fun downloadLatestApk() {
        val release = when (val check = _updateCheckState.value) {
            is UpdateCheckState.UpdateAvailable -> check.latestRelease
            is UpdateCheckState.UpToDate -> check.latestRelease
            else -> null
        } ?: run {
            _apkDownloadState.value = ApkDownloadState.Failed("Silakan jalankan CHECK FOR UPDATES terlebih dahulu.")
            return
        }

        viewModelScope.launch {
            updateManager.downloadAndVerifyApk(release) { dlState ->
                _apkDownloadState.value = dlState
                if (dlState is ApkDownloadState.ReadyToInstall) {
                    _lastExecutionMessage.value = "APK ${dlState.fileName} terverifikasi SHA-256 & siap diinstal."
                }
            }
        }
    }

    fun installDownloadedApk() {
        val ready = _apkDownloadState.value as? ApkDownloadState.ReadyToInstall ?: return
        val result = updateManager.launchPackageInstaller(java.io.File(ready.filePath))
        _canRequestPackageInstalls.value = updateManager.canRequestPackageInstalls()
        _lastExecutionMessage.value = when (result) {
            InstallerLaunchResult.LAUNCHED -> "Membuka Android Package Installer..."
            InstallerLaunchResult.PERMISSION_REQUIRED -> "Izinkan 'Install unknown apps' untuk DRIVE AI lalu tekan Instal lagi."
            InstallerLaunchResult.FAILED -> "Gagal membuka Package Installer untuk file ${ready.fileName}."
        }
    }

    fun openGitHubReleasesInBrowser() {
        val slug = uiState.value.githubRepoSlug.ifBlank { updateManager.defaultRepoSlug() }
        val url = updateManager.buildOfficialReleasesPageUrl(slug)
        if (url == null) {
            _lastExecutionMessage.value = "Repository GitHub belum dikonfigurasi."
            return
        }
        try {
            val intent = Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            getApplication<Application>().startActivity(intent)
        } catch (_: Exception) {
            _lastExecutionMessage.value = "Tidak ada browser untuk membuka halaman rilis."
        }
    }

    private fun readBatteryTelemetry(app: Application): Pair<Int, Boolean> {
        val intent = app.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val pct = if (level >= 0 && scale > 0) ((level * 100f) / scale).toInt().coerceIn(0, 100) else 85
        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        return pct to charging
    }

    fun refreshInstalledApps() {
        viewModelScope.launch {
            _installedApps.value = appsRepository.loadLaunchableApps()
            _isDefaultLauncher.value = appsRepository.isDefaultLauncher()
        }
    }

    fun launchApp(packageName: String) {
        val ok = appsRepository.launchApp(packageName)
        if (!ok) {
            _lastExecutionMessage.value = "Tidak dapat membuka aplikasi $packageName."
        }
    }

    fun openDefaultNavigationApp() {
        val prefs = uiState.value.preferences
        val ok = appsRepository.launchNavigation(prefs.defaultNavigationPackage, null)
        _lastExecutionMessage.value = if (ok) {
            "Membuka ${prefs.defaultNavigationLabel}."
        } else {
            "Aplikasi navigasi ${prefs.defaultNavigationLabel} tidak ditemukan di perangkat."
        }
    }

    fun launchQuickPoiNavigation(query: String) {
        val prefs = uiState.value.preferences
        val ok = appsRepository.launchNavigation(prefs.defaultNavigationPackage, query)
        _lastExecutionMessage.value = if (ok) {
            "Mencari $query di ${prefs.defaultNavigationLabel}..."
        } else {
            "Tidak menemukan aplikasi peta untuk mencari $query."
        }
    }

    fun setMediaVolume(percent: Int) {
        val applied = MediaSessionBridge.setMediaVolumePercent(getApplication(), percent)
        _mediaVolumePercent.value = applied
    }

    fun adjustMediaVolume(deltaPercent: Int) {
        val applied = MediaSessionBridge.adjustMediaVolumePercent(getApplication(), deltaPercent)
        _mediaVolumePercent.value = applied
    }

    fun cycleCockpitTheme() {
        val current = CockpitThemeMode.fromId(uiState.value.preferences.cockpitThemeMode)
        val modes = CockpitThemeMode.entries
        val next = modes[(modes.indexOf(current) + 1) % modes.size]
        updateSettings { it.copy(cockpitThemeMode = next.id) }
        _lastExecutionMessage.value = "Tema kokpit diubah ke ${next.label}."
    }

    fun togglePinnedApp(packageName: String) {
        viewModelScope.launch {
            cacheStore.togglePinnedApp(packageName)
        }
    }

    fun selectMood(mood: MoodCategory?) {
        viewModelScope.launch {
            preferenceEngine.updatePreferences { it.copy(selectedMoodOverride = mood?.id) }
        }
    }

    fun selectDefaultProvider(providerId: String) {
        viewModelScope.launch {
            preferenceEngine.updatePreferences { it.copy(defaultProviderId = providerId) }
        }
    }

    fun updateSettings(transform: (MusicPreferencesEntity) -> MusicPreferencesEntity) {
        viewModelScope.launch {
            preferenceEngine.updatePreferences(transform)
        }
    }

    fun updateTimeSlotGenres(period: TimePeriod, csv: String) {
        viewModelScope.launch {
            preferenceEngine.updateTimeGenres(period, csv)
        }
    }

    fun togglePlaylistFavorite(playlistId: String) {
        viewModelScope.launch {
            preferenceEngine.togglePlaylistFavorite(playlistId)
        }
    }

    fun addPlaylist(title: String, providerId: String, deepLinkUri: String, genre: String, mood: MoodCategory) {
        if (title.isBlank() || genre.isBlank()) return
        viewModelScope.launch {
            preferenceEngine.addCustomPlaylist(title, providerId, deepLinkUri, genre, mood)
        }
    }

    fun refreshWeatherFromDeviceLocation() {
        viewModelScope.launch {
            _weatherState.value = weatherRepository.refreshWeatherUsingDeviceLocationIfPermitted()
        }
    }

    fun selectManualCity(preset: ManualCityPreset) {
        viewModelScope.launch {
            _weatherState.value = weatherRepository.refreshWeatherForManualLocation(preset)
        }
    }

    fun searchCities(query: String) {
        viewModelScope.launch {
            _citySearchResults.value = weatherRepository.searchManualCities(query)
        }
    }

    fun toggleRegisteredCarBluetooth(identifier: String) {
        viewModelScope.launch {
            cacheStore.toggleRegisteredCarBluetooth(identifier)
        }
    }

    fun setDrivingMotionLock(locked: Boolean) {
        viewModelScope.launch {
            cacheStore.setDrivingMotionLock(locked)
            if (locked && _currentRoute.value == DriveRoute.SETTINGS) {
                _currentRoute.value = DriveRoute.CAR_MODE
            }
        }
    }

    fun deleteVoiceMemory(memoryKey: String) {
        viewModelScope.launch {
            preferenceEngine.deleteVoiceMemory(memoryKey)
            _lastExecutionMessage.value = "Memori suara '$memoryKey' dihapus."
        }
    }

    fun toggleWakeWordMonitoring(enabled: Boolean) {
        val permitted = voiceController.hasMicPermission()
        val effective = enabled && permitted
        updateSettings {
            it.copy(
                alwaysReadyEnabled = effective,
                wakeWordContinuousEnabled = effective,
                wakeWordEnabled = if (effective) true else it.wakeWordEnabled
            )
        }
        if (!effective && enabled && !permitted) {
            _lastExecutionMessage.value = "Izin mikrofon diperlukan untuk mengaktifkan Always Ready \"Hey Monyet\"."
        }
    }

    fun resumeStandbyAfterRestriction() {
        voiceController.resumeStandby()
    }

    fun disableAiEmergency() {
        voiceController.stopListening()
        voiceController.stopSpeaking()
        voiceController.setWakeWordMonitoringEnabled(false)
        updateSettings {
            it.copy(
                aiEnabled = false,
                alwaysReadyEnabled = false,
                wakeWordContinuousEnabled = false
            )
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            preferenceEngine.clearHistory()
            _lastExecutionMessage.value = "Riwayat pemutaran lokal dihapus."
        }
    }

    fun resetProfile() {
        viewModelScope.launch {
            preferenceEngine.resetAllPreferences()
            conversationContext.clear()
            _lastExecutionMessage.value = "Profil musik & memori suara lokal direset ke default."
        }
    }

    fun executeRecommendedPlayback(
        overrideRecommendation: SmartDjRecommendation? = null,
        fromAutoTrigger: Boolean = false
    ): MusicExecutionResult? {
        val state = uiState.value
        val rec = overrideRecommendation ?: state.recommendation ?: return null
        val provider = providerRegistry.getProvider(rec.providerId)
        val allowSwitch = if (fromAutoTrigger) state.preferences.allowAutoPlaylistSwitch else true
        val result = provider.executeRecommendation(
            context = getApplication(),
            recommendation = rec,
            activeController = MediaSessionBridge.getActiveController(),
            allowAutoSwitchWhenPlaying = allowSwitch,
            isCurrentlyPlaying = state.mediaSnapshot.isPlaying
        )
        _lastExecutionMessage.value = result.message
        if (result.success) {
            viewModelScope.launch {
                val matchedPlaylist = state.playlists.firstOrNull { it.title == rec.targetPlaylistTitle }
                preferenceEngine.recordPlayback(
                    trackTitle = state.mediaSnapshot.trackTitle ?: rec.targetPlaylistTitle ?: "Mix ${rec.recommendedGenre}",
                    artist = state.mediaSnapshot.artist ?: rec.providerDisplayName,
                    genre = rec.recommendedGenre,
                    mood = rec.selectedMood,
                    timePeriod = rec.timePeriod,
                    weather = rec.weatherCondition,
                    providerId = rec.providerId,
                    playlistId = matchedPlaylist?.id
                )
            }
        }
        return result
    }

    fun openSelectedProviderApp() {
        val provider = providerRegistry.getProvider(uiState.value.preferences.defaultProviderId)
        val res = provider.openApp(getApplication())
        _lastExecutionMessage.value = res.message
    }

    fun playPlaylist(playlist: PlaylistPreferencesEntity) {
        val state = uiState.value
        val provider = providerRegistry.getProvider(playlist.providerId)
        val rec = (state.recommendation ?: return).copy(
            recommendedGenre = playlist.genre,
            selectedMood = MoodCategory.fromId(playlist.mood) ?: state.recommendation.selectedMood,
            targetPlaylistTitle = playlist.title,
            targetPlaylistUri = playlist.deepLinkUri,
            providerId = playlist.providerId,
            providerDisplayName = provider.displayName
        )
        executeRecommendedPlayback(overrideRecommendation = rec, fromAutoTrigger = false)
    }

    fun mediaPlayPause() {
        MediaSessionBridge.togglePlayPause(getApplication())
    }

    fun mediaNextAndLearnSkip() {
        MediaSessionBridge.next(getApplication())
        val state = uiState.value
        val rec = state.recommendation ?: return
        viewModelScope.launch {
            preferenceEngine.recordSkip(
                trackTitle = state.mediaSnapshot.trackTitle ?: "Lagu Dilewati",
                artist = state.mediaSnapshot.artist ?: rec.providerDisplayName,
                genre = rec.recommendedGenre,
                mood = rec.selectedMood,
                timePeriod = rec.timePeriod,
                weather = rec.weatherCondition,
                providerId = rec.providerId
            )
            _lastExecutionMessage.value = "Skip dicatat; prioritas ${rec.recommendedGenre} disesuaikan."
        }
    }

    fun mediaPrevious() {
        MediaSessionBridge.previous(getApplication())
    }

    fun activateCarModeAndRunPipeline(label: String = "Mobil Terdaftar") {
        bluetoothController.setManualCarMode(true, label)
    }

    fun exitCarMode() {
        bluetoothController.setManualCarMode(false)
        _currentRoute.value = DriveRoute.DASHBOARD
    }

    private suspend fun handleCarBluetoothConnected(
        deviceName: String,
        deviceAddress: String,
        isSimulated: Boolean = false
    ) {
        val state = uiState.value
        val evaluation = bluetoothAutomationEngine.evaluateVehicleConnected(
            deviceName = deviceName,
            deviceAddress = deviceAddress,
            vehicleProfiles = state.vehicleProfiles,
            legacyRegisteredIdentifiers = state.registeredCarDevices,
            autoActivateCarModeSetting = state.v5Prefs.autoActivateCarModeOnBt,
            autoMusicEnabled = state.preferences.autoMusicEnabled,
            aiEnabled = state.preferences.aiEnabled,
            isSimulated = isSimulated
        )

        if (!isSimulated && deviceAddress != "MANUAL" && !evaluation.shouldActivateCarMode &&
            state.registeredCarDevices.isNotEmpty()
        ) {
            return
        }

        if (deviceAddress != "MANUAL") {
            bluetoothAutomationEngine.registerOrUpdateVehicle(
                dao = automationDao,
                name = evaluation.vehicleDisplayName,
                address = deviceAddress.ifBlank { evaluation.vehicleDisplayName },
                defaultMode = evaluation.suggestedDrivingMode,
                autoActivateCarMode = evaluation.shouldActivateCarMode
            )
        }
        cacheStore.updateV5AutomationPrefs {
            it.copy(
                lastConnectedVehicleName = evaluation.vehicleDisplayName,
                lastConnectedVehicleAtMs = System.currentTimeMillis()
            )
        }

        val logs = evaluation.checklistSteps.toMutableList()
        if (evaluation.shouldActivateCarMode) {
            _currentRoute.value = DriveRoute.CAR_MODE
            selectDrivingModeInternal(
                mode = evaluation.suggestedDrivingMode,
                applyThemeAndVolume = true,
                triggerRules = false
            )
        }

        val prefs = state.preferences
        if (prefs.aiEnabled && prefs.autoWakeWordOnCarBluetooth && prefs.wakeWordEnabled && voiceController.hasMicPermission()) {
            preferenceEngine.updatePreferences {
                it.copy(alwaysReadyEnabled = true, wakeWordContinuousEnabled = true)
            }
            voiceController.onCarBluetoothConnected()
        }

        runAutomationTriggerInternal(
            triggerType = AutomationTriggerType.BLUETOOTH_CONNECTED,
            triggerValue = evaluation.vehicleDisplayName,
            isSimulated = isSimulated
        )
        if (evaluation.shouldActivateCarMode) {
            runAutomationTriggerInternal(
                triggerType = AutomationTriggerType.CAR_MODE_ACTIVATED,
                triggerValue = evaluation.suggestedDrivingMode.id,
                isSimulated = isSimulated
            )
        }

        if (prefs.autoMusicEnabled && prefs.bluetoothAutoPlay) {
            val refreshedWeather = weatherRepository.refreshCurrentWeather()
            _weatherState.value = refreshedWeather
            val period = timeEngine.getCurrentPeriod(prefs.manualHourOverride)
            logs.add("Waktu lokal: ${period.indonesianLabel} • Cuaca: ${refreshedWeather.condition.indonesianLabel}")
            val rec = uiState.value.recommendation
            if (rec != null) {
                val exec = executeRecommendedPlayback(overrideRecommendation = rec, fromAutoTrigger = true)
                logs.add("Smart DJ (${exec?.methodUsed ?: "-"}): ${exec?.message ?: "-"}")
            }
        }
        _autoPlayPipelineLog.value = logs
        _lastExecutionMessage.value = if (isSimulated) {
            "[SIMULASI] Car Connected (${evaluation.vehicleDisplayName})"
        } else {
            "Car Connected: ${evaluation.vehicleDisplayName}"
        }
    }

    private suspend fun handleCarBluetoothDisconnected(
        previousDeviceName: String?,
        isSimulated: Boolean = false
    ) {
        val state = uiState.value
        val prefs = state.preferences
        val plan = bluetoothAutomationEngine.evaluateVehicleDisconnected(
            previousDeviceName = previousDeviceName ?: state.v5Prefs.lastConnectedVehicleName,
            exitCarModeOnDisconnect = state.v5Prefs.exitCarModeOnBtDisconnect,
            pauseMusicOnDisconnect = state.v5Prefs.pauseMusicOnBtDisconnect,
            isSimulated = isSimulated
        )

        val behavior = BluetoothDisconnectBehavior.fromId(prefs.bluetoothDisconnectBehavior)
        when (behavior) {
            BluetoothDisconnectBehavior.PAUSE_WAKE_WORD -> {
                preferenceEngine.updatePreferences {
                    it.copy(alwaysReadyEnabled = false, wakeWordContinuousEnabled = false)
                }
                voiceController.onCarBluetoothDisconnected()
            }
            BluetoothDisconnectBehavior.KEEP_STANDBY -> {
                voiceController.onCarBluetoothDisconnected()
            }
        }

        if (plan.shouldPauseMusic) {
            MediaSessionBridge.pause(getApplication())
        }
        if (plan.shouldExitCarMode && _currentRoute.value == DriveRoute.CAR_MODE) {
            _currentRoute.value = DriveRoute.DASHBOARD
        }
        if (state.activeJourney != null) {
            endActiveJourneyInternal(notesAppend = "Kendaraan terputus")
        }

        runAutomationTriggerInternal(
            triggerType = AutomationTriggerType.BLUETOOTH_DISCONNECTED,
            triggerValue = plan.previousVehicleName,
            isSimulated = isSimulated
        )
        _lastExecutionMessage.value = plan.summaryMessage
    }

    // ---------- V5 Smart Car Mode, Rules, Journey, Navigation & Simulation ----------

    fun selectDrivingMode(
        mode: SmartCarMode,
        applyThemeAndVolume: Boolean = true,
        triggerRules: Boolean = true
    ) {
        viewModelScope.launch {
            selectDrivingModeInternal(mode, applyThemeAndVolume, triggerRules)
        }
    }

    private suspend fun selectDrivingModeInternal(
        mode: SmartCarMode,
        applyThemeAndVolume: Boolean,
        triggerRules: Boolean
    ) {
        val state = uiState.value
        val previous = state.smartDashboard.activeMode
        val prevNonParking = if (previous != SmartCarMode.PARKING_MODE) previous.id else state.v5Prefs.previousModeBeforeParkingId
        cacheStore.saveActiveDrivingMode(mode.id, prevNonParking)

        val config = smartCarModeManager.resolveConfig(mode, state.drivingModes)
        if (mode == SmartCarMode.PARKING_MODE) {
            cacheStore.setDrivingMotionLock(false)
        }

        if (applyThemeAndVolume) {
            preferenceEngine.updatePreferences { prefs ->
                prefs.copy(
                    cockpitThemeMode = config.cockpitThemeMode,
                    selectedMoodOverride = config.preferredMoodId,
                    defaultNavigationPackage = config.preferredNavigationPackage,
                    defaultNavigationLabel = config.preferredNavigationLabel,
                    ttsVolumePercent = config.ttsVolumePercent,
                    autoMusicEnabled = config.autoSmartDjEnabled,
                    alwaysReadyEnabled = if (prefs.aiEnabled && config.aiStandbyEnabled && voiceController.hasMicPermission()) true else prefs.alwaysReadyEnabled
                )
            }
            val appliedVol = MediaSessionBridge.setMediaVolumePercent(getApplication(), config.mediaVolumePercent)
            _mediaVolumePercent.value = appliedVol
        }

        if (triggerRules) {
            runAutomationTriggerInternal(
                triggerType = AutomationTriggerType.DRIVING_MODE_CHANGED,
                triggerValue = mode.id,
                isSimulated = false
            )
        }
        _lastExecutionMessage.value = "Mode berkendara: ${config.displayName}."
    }

    fun toggleParkingMode() {
        val state = uiState.value
        val target = if (state.smartDashboard.activeMode == SmartCarMode.PARKING_MODE) {
            SmartCarMode.fromId(state.v5Prefs.previousModeBeforeParkingId)
        } else {
            SmartCarMode.PARKING_MODE
        }
        selectDrivingMode(target)
    }

    fun updateDrivingModeConfig(config: DrivingModeConfigEntity) {
        viewModelScope.launch {
            smartCarModeManager.saveModeConfig(automationDao, config)
            if (uiState.value.smartDashboard.activeMode.id == config.modeId) {
                selectDrivingModeInternal(SmartCarMode.fromId(config.modeId), applyThemeAndVolume = true, triggerRules = false)
            }
            _lastExecutionMessage.value = "Konfigurasi ${config.displayName} disimpan."
        }
    }

    fun updateV5Prefs(transform: (V5AutomationPersistedPrefs) -> V5AutomationPersistedPrefs) {
        viewModelScope.launch {
            cacheStore.updateV5AutomationPrefs(transform)
        }
    }

    fun toggleAutomationRule(ruleId: String) {
        viewModelScope.launch {
            val rule = uiState.value.automationRules.firstOrNull { it.id == ruleId } ?: return@launch
            automationDao.upsertAutomationRule(rule.copy(isEnabled = !rule.isEnabled))
        }
    }

    fun addAutomationRule(
        name: String,
        triggerType: AutomationTriggerType,
        triggerValue: String,
        conditionModeId: String?,
        activeStartHour: Int?,
        activeEndHour: Int?,
        actionType: AutomationActionType,
        actionParam: String,
        priority: Int
    ) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val entity = AutomationRuleEntity(
                id = "custom_${System.currentTimeMillis()}",
                name = name.trim(),
                description = "IF ${triggerType.label} THEN ${actionType.label}",
                triggerType = triggerType.id,
                triggerValue = triggerValue.trim(),
                conditionModeId = conditionModeId?.takeIf { it.isNotBlank() },
                activeStartHour = activeStartHour,
                activeEndHour = activeEndHour,
                actionType = actionType.id,
                actionParam = actionParam.trim(),
                priority = priority.coerceIn(1, 100),
                isEnabled = true,
                isBuiltIn = false
            )
            automationDao.upsertAutomationRule(entity)
            _lastExecutionMessage.value = "Aturan '${entity.name}' ditambahkan."
        }
    }

    fun deleteAutomationRule(ruleId: String) {
        viewModelScope.launch {
            automationDao.deleteAutomationRule(ruleId)
            _lastExecutionMessage.value = "Aturan otomatisasi dihapus."
        }
    }

    fun restoreDefaultAutomationRules() {
        viewModelScope.launch {
            automationRuleEngine.restoreDefaults(automationDao)
            _lastExecutionMessage.value = "Aturan otomatisasi default dikembalikan."
        }
    }

    fun clearAutomationHistory() {
        viewModelScope.launch {
            automationDao.clearAutomationHistory()
            _lastExecutionMessage.value = "Riwayat otomatisasi dibersihkan."
        }
    }

    fun registerVehicleProfile(name: String, address: String, defaultMode: SmartCarMode) {
        if (name.isBlank()) return
        viewModelScope.launch {
            bluetoothAutomationEngine.registerOrUpdateVehicle(
                dao = automationDao,
                name = name,
                address = address,
                defaultMode = defaultMode
            )
            _lastExecutionMessage.value = "Profil kendaraan '$name' disimpan."
        }
    }

    fun updateVehicleDefaultMode(vehicle: VehicleProfileEntity, mode: SmartCarMode) {
        viewModelScope.launch {
            automationDao.upsertVehicleProfile(vehicle.copy(defaultDrivingModeId = mode.id))
        }
    }

    fun deleteVehicleProfile(id: String) {
        viewModelScope.launch {
            automationDao.deleteVehicleProfile(id)
        }
    }

    // ---------- Transparent Simulation Mode Controls ----------

    fun simulateCarBluetoothConnect(vehicleName: String = "Toyota Head Unit [Simulasi]") {
        viewModelScope.launch {
            _simulatedVehicleName.value = vehicleName
            cacheStore.updateV5AutomationPrefs { it.copy(simulationModeEnabled = true) }
            handleCarBluetoothConnected(
                deviceName = vehicleName,
                deviceAddress = "SIM:00:11:22:33",
                isSimulated = true
            )
        }
    }

    fun simulateCarBluetoothDisconnect() {
        viewModelScope.launch {
            val prev = _simulatedVehicleName.value ?: "Kendaraan Simulasi"
            _simulatedVehicleName.value = null
            handleCarBluetoothDisconnected(previousDeviceName = prev, isSimulated = true)
        }
    }

    fun simulateWeatherRule(condition: WeatherCondition) {
        viewModelScope.launch {
            cacheStore.updateV5AutomationPrefs { it.copy(simulationModeEnabled = true) }
            _weatherState.value = _weatherState.value.copy(
                condition = condition,
                isFromCache = true
            )
            runAutomationTriggerInternal(
                triggerType = AutomationTriggerType.WEATHER_CHANGED,
                triggerValue = condition.id,
                isSimulated = true
            )
            _lastExecutionMessage.value = "[SIMULASI] Cuaca diuji sebagai ${condition.indonesianLabel}."
        }
    }

    fun simulateTimeRule(hour: Int) {
        viewModelScope.launch {
            cacheStore.updateV5AutomationPrefs { it.copy(simulationModeEnabled = true) }
            preferenceEngine.updatePreferences { it.copy(manualHourOverride = hour) }
            runAutomationTriggerInternal(
                triggerType = AutomationTriggerType.TIME_WINDOW,
                triggerValue = hour.toString(),
                isSimulated = true,
                overrideHour = hour
            )
            _lastExecutionMessage.value = "[SIMULASI] Jam kokpit diatur ke ${String.format("%02d:00", hour)}."
        }
    }

    private suspend fun runAutomationTriggerInternal(
        triggerType: AutomationTriggerType,
        triggerValue: String,
        isSimulated: Boolean,
        overrideHour: Int? = null
    ) {
        val state = uiState.value
        val evalContext = AutomationEvaluationContext(
            triggerType = triggerType,
            triggerValue = triggerValue,
            activeMode = state.smartDashboard.activeMode,
            currentHour = overrideHour ?: state.currentHour,
            isCarModeActive = state.bluetoothStatus.isCarModeActive || _simulatedVehicleName.value != null,
            isAutoMusicOn = state.preferences.autoMusicEnabled,
            isSimulated = isSimulated
        )
        val matches = automationRuleEngine.evaluate(state.automationRules, evalContext)
        for (match in matches) {
            executeMatchedRuleAction(match, triggerSource = "$triggerType($triggerValue)", isSimulated = isSimulated)
        }
    }

    private suspend fun executeMatchedRuleAction(
        match: MatchedAutomationAction,
        triggerSource: String,
        isSimulated: Boolean
    ) {
        var success = true
        val summary = when (match.actionType) {
            AutomationActionType.ACTIVATE_CAR_MODE -> {
                val targetMode = SmartCarMode.fromId(match.actionParam.ifBlank { "DAILY_DRIVE" })
                selectDrivingModeInternal(targetMode, applyThemeAndVolume = true, triggerRules = false)
                "Mengaktifkan Car Mode (${targetMode.displayName})"
            }
            AutomationActionType.EXIT_CAR_MODE -> {
                if (_currentRoute.value == DriveRoute.CAR_MODE) {
                    _currentRoute.value = DriveRoute.DASHBOARD
                }
                "Keluar ke Dashboard dengan aman"
            }
            AutomationActionType.SET_DRIVING_MODE -> {
                val targetMode = SmartCarMode.fromId(match.actionParam)
                selectDrivingModeInternal(targetMode, applyThemeAndVolume = true, triggerRules = false)
                "Mengubah Smart Car Mode ke ${targetMode.displayName}"
            }
            AutomationActionType.START_SMART_DJ -> {
                val rec = uiState.value.recommendation
                if (rec != null) {
                    executeRecommendedPlayback(overrideRecommendation = rec, fromAutoTrigger = true)
                    "Menjalankan Smart DJ (${rec.recommendedGenre})"
                } else {
                    success = false
                    "Rekomendasi Smart DJ belum tersedia"
                }
            }
            AutomationActionType.PAUSE_MUSIC -> {
                MediaSessionBridge.pause(getApplication())
                "Menjeda pemutaran musik"
            }
            AutomationActionType.CHANGE_THEME -> {
                val theme = CockpitThemeMode.fromId(match.actionParam)
                preferenceEngine.updatePreferences { it.copy(cockpitThemeMode = theme.id) }
                "Tema kokpit diubah ke ${theme.label}"
            }
            AutomationActionType.OPEN_NAVIGATION -> {
                val prefs = uiState.value.preferences
                success = navigationManager.launchNavigation(appsRepository, prefs.defaultNavigationPackage, null)
                if (success) "Membuka ${prefs.defaultNavigationLabel}" else "Aplikasi navigasi tidak ditemukan"
            }
            AutomationActionType.SET_TTS_VOLUME -> {
                val vol = match.actionParam.toIntOrNull()?.coerceIn(20, 100) ?: 85
                preferenceEngine.updatePreferences { it.copy(ttsVolumePercent = vol) }
                "Volume respons suara AI diatur ke $vol%"
            }
        }

        automationDao.insertAutomationHistory(
            AutomationHistoryEntity(
                ruleId = match.rule.id,
                ruleName = match.rule.name,
                triggerSource = triggerSource,
                actionSummary = summary,
                success = success,
                isSimulated = isSimulated
            )
        )
    }

    // ---------- Journey Manager & Navigation Center ----------

    fun startJourney(
        tripType: JourneyTripType,
        title: String = "",
        destinationName: String = "",
        notes: String = ""
    ) {
        viewModelScope.launch {
            val created = startJourneyInternal(tripType, title, destinationName, notes)
            _lastExecutionMessage.value = "Perjalanan '${created.title}' dimulai."
        }
    }

    private suspend fun startJourneyInternal(
        tripType: JourneyTripType,
        title: String = "",
        destinationName: String = "",
        notes: String = ""
    ): JourneyHistoryEntity {
        val state = uiState.value
        val hasCoarseLoc = ContextCompat.checkSelfPermission(
            getApplication(),
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        return journeyManager.startJourney(
            dao = automationDao,
            mode = state.smartDashboard.activeMode,
            tripType = tripType,
            title = title,
            destinationName = destinationName,
            notes = notes,
            allowLocationSnapshot = state.v5Prefs.allowJourneyLocationSnapshot,
            hasLocationPermission = hasCoarseLoc,
            citySnapshot = state.weather.locationName
        )
    }

    fun endActiveJourney(notesAppend: String? = null) {
        viewModelScope.launch {
            val finished = endActiveJourneyInternal(notesAppend)
            _lastExecutionMessage.value = if (finished != null) {
                "Perjalanan '${finished.title}' selesai (${journeyManager.formatDuration(finished.durationSeconds)})."
            } else {
                "Tidak ada perjalanan aktif."
            }
        }
    }

    private suspend fun endActiveJourneyInternal(notesAppend: String? = null): JourneyHistoryEntity? {
        return journeyManager.endActiveJourney(automationDao, notesAppend)
    }

    fun updateActiveJourneyNotes(notes: String) {
        viewModelScope.launch {
            journeyManager.updateActiveJourneyNotes(automationDao, notes)
        }
    }

    fun deleteJourneyEntry(id: Long) {
        viewModelScope.launch {
            journeyManager.deleteJourney(automationDao, id)
        }
    }

    fun clearJourneyHistory() {
        viewModelScope.launch {
            journeyManager.clearAllHistory(automationDao)
            _lastExecutionMessage.value = "Riwayat perjalanan dihapus."
        }
    }

    fun setDefaultNavigationApp(packageName: String, label: String) {
        viewModelScope.launch {
            preferenceEngine.updatePreferences {
                it.copy(defaultNavigationPackage = packageName, defaultNavigationLabel = label)
            }
            _lastExecutionMessage.value = "Navigasi utama diubah ke $label."
        }
    }

    fun launchNavigationTo(query: String? = null, overridePackage: String? = null) {
        val state = uiState.value
        val targetPkg = overridePackage ?: state.preferences.defaultNavigationPackage
        val ok = navigationManager.launchNavigation(appsRepository, targetPkg, query)
        if (ok && !query.isNullOrBlank()) {
            viewModelScope.launch { recordDestinationHistory(query) }
        }
        _lastExecutionMessage.value = if (ok) {
            if (query.isNullOrBlank()) "Membuka ${state.preferences.defaultNavigationLabel}."
            else "Mencari rute ke '$query'..."
        } else {
            "Aplikasi navigasi belum terpasang di tablet ini."
        }
    }

    private suspend fun recordDestinationHistory(query: String) {
        val prefs = uiState.value.v5Prefs
        if (!prefs.saveDestinationHistory) return
        val updatedCsv = navigationManager.appendDestinationHistoryCsv(prefs.destinationHistoryCsv, query)
        cacheStore.updateV5AutomationPrefs { it.copy(destinationHistoryCsv = updatedCsv) }
    }

    fun addFavoriteDestination(label: String, queryOrAddress: String) {
        if (label.isBlank() || queryOrAddress.isBlank()) return
        viewModelScope.launch {
            automationDao.upsertFavoriteDestination(
                FavoriteDestinationEntity(
                    id = "dest_${System.currentTimeMillis()}",
                    label = label.trim(),
                    queryOrAddress = queryOrAddress.trim(),
                    preferredNavPackage = uiState.value.preferences.defaultNavigationPackage,
                    lastUsedAtEpochMs = System.currentTimeMillis()
                )
            )
            _lastExecutionMessage.value = "Tujuan favorit '$label' disimpan."
        }
    }

    fun deleteFavoriteDestination(id: String) {
        viewModelScope.launch {
            automationDao.deleteFavoriteDestination(id)
        }
    }

    fun clearDestinationHistory() {
        viewModelScope.launch {
            cacheStore.updateV5AutomationPrefs { it.copy(destinationHistoryCsv = "") }
            _lastExecutionMessage.value = "Riwayat tujuan navigasi dihapus."
        }
    }

    // ---------- Voice / AI Command Execution + Safety Confirmation Gate ----------

    fun submitVoiceOrTextCommand(rawInput: String, triggeredByWakeWord: Boolean = false) {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return
        val state = uiState.value
        if (!state.preferences.aiEnabled) {
            _voiceLogs.value = listOf(
                VoiceLogItem(
                    userQuery = trimmed,
                    aiReply = "MONYET AI sedang dinonaktifkan melalui tombol privasi.",
                    commandLabel = "AI_DISABLED",
                    isOffline = true
                )
            ) + _voiceLogs.value
            return
        }

        viewModelScope.launch {
            _isAiThinking.value = true
            voiceController.markProcessing(
                if (triggeredByWakeWord) "Memahami perintah \"Hey Monyet\"..." else "Memahami konteks & perintah..."
            )

            val topGenres = state.genrePreferences.take(3).map { it.genre }
            val result = aiBrain.interpret(
                userInput = trimmed,
                currentPeriod = state.recommendation?.timePeriod ?: timeEngine.getCurrentPeriod(state.preferences.manualHourOverride),
                currentWeather = state.weather.condition,
                topGenres = topGenres,
                contextSummary = conversationContext.buildCompactPromptSummary(),
                contextSnapshot = conversationContext.getSnapshot(),
                isOnline = weatherRepository.isNetworkAvailable()
            )
            _isAiThinking.value = false

            when (result) {
                is ConversationBrainResult.Success -> {
                    val plan = result.plan
                    if (monyetAiV5Integration.requiresUserConfirmation(plan.actions)) {
                        val confirmMsg = monyetAiV5Integration.buildConfirmationDescription(plan)
                        _pendingVoiceConfirmation.value = PendingVoicePlanConfirmation(
                            rawInput = trimmed,
                            plan = plan,
                            usedOfflineFallback = result.usedOfflineFallback,
                            description = confirmMsg
                        )
                        voiceController.speak("Mohon konfirmasi perubahan pengaturan penting di layar.")
                        return@launch
                    }
                    executeValidatedPlanAndLog(trimmed, plan, result.usedOfflineFallback)
                }

                is ConversationBrainResult.Error -> {
                    Log.w(TAG, "AI error: ${result.message}")
                    voiceController.markErrorAndRecover(result.message)
                    _voiceLogs.value = listOf(
                        VoiceLogItem(
                            userQuery = trimmed,
                            aiReply = result.message,
                            commandLabel = "GEMINI_ERROR",
                            isOffline = false,
                            isError = true
                        )
                    ) + _voiceLogs.value.take(20)
                }
            }
        }
    }

    fun confirmPendingVoiceAction() {
        val pending = _pendingVoiceConfirmation.value ?: return
        _pendingVoiceConfirmation.value = null
        viewModelScope.launch {
            executeValidatedPlanAndLog(pending.rawInput, pending.plan, pending.usedOfflineFallback)
        }
    }

    fun dismissPendingVoiceAction() {
        val pending = _pendingVoiceConfirmation.value ?: return
        _pendingVoiceConfirmation.value = null
        _voiceLogs.value = listOf(
            VoiceLogItem(
                userQuery = pending.rawInput,
                aiReply = "Perubahan penting dibatalkan sesuai permintaan Anda.",
                commandLabel = "CANCELLED_BY_USER",
                isOffline = true
            )
        ) + _voiceLogs.value.take(20)
        voiceController.speak("Baik, perubahan dibatalkan.")
    }

    private suspend fun executeValidatedPlanAndLog(
        rawInput: String,
        plan: ValidatedVoicePlan,
        usedOfflineFallback: Boolean
    ) {
        voiceController.markExecuting("Menjalankan ${plan.actions.size} aksi...")
        val report = actionExecutor.executePlan(plan)
        val finalReply = report.spokenSummary.ifBlank { plan.spokenReplyId }

        conversationContext.recordTurn(
            userQuery = rawInput,
            actions = plan.actions,
            aiReply = finalReply
        )

        runAutomationTriggerInternal(
            triggerType = AutomationTriggerType.VOICE_COMMAND,
            triggerValue = rawInput,
            isSimulated = false
        )

        val cmdLabel = plan.actions.joinToString(" + ") { it.intent.name }
        _voiceLogs.value = listOf(
            VoiceLogItem(
                userQuery = rawInput,
                aiReply = finalReply,
                commandLabel = cmdLabel,
                steps = report.steps,
                isOffline = usedOfflineFallback,
                isError = !report.overallSuccess && !report.hasPartialFailure
            )
        ) + _voiceLogs.value.take(20)

        voiceController.speak(finalReply)
    }

    override fun onCleared() {
        super.onCleared()
        connectivityCallback?.let { cb ->
            try {
                getApplication<Application>().getSystemService(ConnectivityManager::class.java)?.unregisterNetworkCallback(cb)
            } catch (_: Exception) {
            }
        }
        bluetoothController.unregister()
        voiceController.release()
    }

    private data class BaseDataBundle(
        val prefs: MusicPreferencesEntity,
        val weather: WeatherState,
        val genres: List<GenrePreferencesEntity>,
        val moods: List<MoodPreferencesEntity>,
        val times: List<TimePreferencesEntity>
    )

    private data class MediaLibraryBundle(
        val playlists: List<PlaylistPreferencesEntity>,
        val history: List<ListeningHistoryEntity>,
        val media: MediaPlaybackSnapshot,
        val bt: BluetoothCarStatus,
        val voice: VoiceUiStatus
    )

    private data class UiExtrasBundle(
        val apps: List<InstalledAppInfo>,
        val pinned: Set<String>,
        val regBt: Set<String>,
        val drivingLock: Boolean,
        val tick: Long
    )

    private data class StatusBundle(
        val isAiThinking: Boolean,
        val lastExecMessage: String?,
        val pipelineLog: List<String>,
        val isDefaultLauncher: Boolean,
        val cityResults: List<ManualCityPreset>
    )

    private data class V5DbBundleA(
        val vehicles: List<VehicleProfileEntity>,
        val modes: List<DrivingModeConfigEntity>,
        val rules: List<AutomationRuleEntity>,
        val autoHist: List<AutomationHistoryEntity>,
        val journeys: List<JourneyHistoryEntity>
    )

    private data class V5DbBundleB(
        val favDests: List<FavoriteDestinationEntity>,
        val tripProfiles: List<JourneyMusicProfileEntity>,
        val v5Prefs: V5AutomationPersistedPrefs,
        val netStatus: NetworkConnectivityStatus,
        val navApps: List<NavigationAppCandidate>
    )

    private data class V5CombinedBundle(
        val a: V5DbBundleA,
        val b: V5DbBundleB,
        val pendingConfirm: PendingVoicePlanConfirmation?,
        val simulatedVehicleName: String?
    )

    private data class CoreCombinedBundle(
        val base: BaseDataBundle,
        val mediaLib: MediaLibraryBundle,
        val extras: UiExtrasBundle,
        val logsMemoriesVol: Triple<List<VoiceLogItem>, List<VoiceMemoryEntity>, Int>,
        val status: StatusBundle
    )

    private data class UpdateDistributionBundle(
        val prefs: UpdateDistributionPrefs,
        val checkState: UpdateCheckState,
        val downloadState: ApkDownloadState,
        val canInstall: Boolean
    )

    private companion object {
        const val TAG = "MonyetViewModel"
    }
}

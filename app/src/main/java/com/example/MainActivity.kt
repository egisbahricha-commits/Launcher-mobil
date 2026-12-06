package com.example

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.configureAppCheck
import com.example.ui.DriveRoute
import com.example.ui.MonyetViewModel
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.TextButton
import com.example.ui.CockpitUiState
import com.example.ui.screens.AppManagerScreen
import com.example.ui.screens.AutomationCenterScreen
import com.example.ui.screens.CarModeScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.MusicCenterScreen
import com.example.ui.screens.NavigationCenterScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.VoiceAssistantScreen
import com.example.ui.theme.CockpitThemeMode
import com.example.ui.theme.EmeraldSafe
import com.example.ui.theme.MonyetDriveTheme
import com.example.ui.theme.RoseAlert
import com.example.voice.AssistantInteractionState

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI or Firebase operations
        configureAppCheck(this, intent)

        // STEP 2: Enable Edge-to-Edge cockpit layout
        enableEdgeToEdge()

        setContent {
            val viewModel: MonyetViewModel = viewModel()
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            MonyetDriveTheme(
                themeMode = CockpitThemeMode.fromId(state.preferences.cockpitThemeMode)
            ) {
                DriveAiCockpitApp(viewModel = viewModel)
            }
        }
    }
}

@Composable
fun DriveAiCockpitApp(
    viewModel: MonyetViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val currentRoute by viewModel.currentRoute.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.refreshSystemBridges()
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshSystemBridges()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.voiceController.refreshPermissionState()
        if (granted) {
            viewModel.voiceController.startListening()
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.refreshWeatherFromDeviceLocation()
        }
    }

    val bluetoothPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.bluetoothController.refreshPairedDevices()
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.voiceController.refreshPermissionState()
        viewModel.toggleWakeWordMonitoring(true)
    }

    // Handle Back cleanly from secondary screens back to Dashboard
    BackHandler(enabled = currentRoute != DriveRoute.DASHBOARD) {
        viewModel.navigateTo(DriveRoute.DASHBOARD)
    }

    val triggerMic = {
        if (viewModel.voiceController.hasMicPermission()) {
            viewModel.voiceController.startListening()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val triggerLocation = {
        locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
    }

    val triggerBluetooth = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            bluetoothPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            viewModel.bluetoothController.refreshPairedDevices()
        }
    }

    val toggleWakeWordWithPermissions: (Boolean) -> Unit = { enabled ->
        if (!enabled) {
            viewModel.toggleWakeWordMonitoring(false)
        } else if (!viewModel.voiceController.hasMicPermission()) {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !viewModel.voiceController.permissionManager.hasPostNotificationsPermission()
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            viewModel.toggleWakeWordMonitoring(true)
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideCockpit = maxWidth >= 600.dp || maxWidth > maxHeight
        val denseHeight = maxHeight < 520.dp

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                CockpitBottomNavigationDock(
                    state = state,
                    currentRoute = currentRoute,
                    isWideCockpit = isWideCockpit,
                    denseHeight = denseHeight,
                    onSelectRoute = { viewModel.navigateTo(it) },
                    onAdjustVolume = { delta -> viewModel.adjustMediaVolume(delta) },
                    onRefreshWeather = { triggerLocation() },
                    onStartVoiceMic = {
                        triggerMic()
                        viewModel.navigateTo(DriveRoute.VOICE_AI)
                    }
                )
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    when (currentRoute) {
                        DriveRoute.DASHBOARD -> DashboardScreen(
                            state = state,
                            onPlayRecommended = { viewModel.executeRecommendedPlayback() },
                            onPlayPause = { viewModel.mediaPlayPause() },
                            onNextTrack = { viewModel.mediaNextAndLearnSkip() },
                            onPrevTrack = { viewModel.mediaPrevious() },
                            onSelectMood = { mood -> viewModel.selectMood(mood) },
                            onRefreshWeather = { triggerLocation() },
                            onToggleAiEnabled = {
                                viewModel.updateSettings { it.copy(aiEnabled = !it.aiEnabled) }
                            },
                            onStartVoiceMic = {
                                triggerMic()
                                viewModel.navigateTo(DriveRoute.VOICE_AI)
                            },
                            onNavigate = { viewModel.navigateTo(it) },
                            onLaunchApp = { pkg -> viewModel.launchApp(pkg) },
                            onCycleTheme = { viewModel.cycleCockpitTheme() },
                            onOpenNavigation = { viewModel.openDefaultNavigationApp() },
                            onLaunchPoiNavigation = { query -> viewModel.launchQuickPoiNavigation(query) },
                            onAdjustVolume = { delta -> viewModel.adjustMediaVolume(delta) },
                            onSetVolume = { pct -> viewModel.setMediaVolume(pct) },
                            onToggleAutoMusic = {
                                viewModel.updateSettings { it.copy(autoMusicEnabled = !it.autoMusicEnabled) }
                            },
                            onToggleDrivingMotionLock = {
                                viewModel.setDrivingMotionLock(!state.drivingMotionLock)
                            },
                            onToggleParkingMode = {
                                viewModel.toggleParkingMode()
                            }
                        )

                        DriveRoute.NAVIGATION_CENTER -> NavigationCenterScreen(
                            state = state,
                            onSetDefaultNavApp = { pkg, label -> viewModel.setDefaultNavigationApp(pkg, label) },
                            onLaunchNavigation = { query, pkg -> viewModel.launchNavigationTo(query, pkg) },
                            onAddFavoriteDestination = { label, query -> viewModel.addFavoriteDestination(label, query) },
                            onDeleteFavoriteDestination = { id -> viewModel.deleteFavoriteDestination(id) },
                            onClearDestinationHistory = { viewModel.clearDestinationHistory() },
                            onUpdateV5Prefs = { transform -> viewModel.updateV5Prefs(transform) },
                            onStartJourney = { trip, title, dest, notes -> viewModel.startJourney(trip, title, dest, notes) },
                            onEndJourney = { viewModel.endActiveJourney() },
                            onUpdateJourneyNotes = { notes -> viewModel.updateActiveJourneyNotes(notes) },
                            onDeleteJourney = { id -> viewModel.deleteJourneyEntry(id) },
                            onClearJourneyHistory = { viewModel.clearJourneyHistory() },
                            onStartVoiceMic = {
                                triggerMic()
                                viewModel.navigateTo(DriveRoute.VOICE_AI)
                            }
                        )

                        DriveRoute.MUSIC_CENTER -> MusicCenterScreen(
                            state = state,
                            onSelectProvider = { id -> viewModel.selectDefaultProvider(id) },
                            onOpenSelectedProvider = { viewModel.openSelectedProviderApp() },
                            onPlayRecommended = { viewModel.executeRecommendedPlayback() },
                            onPlayPause = { viewModel.mediaPlayPause() },
                            onNextTrack = { viewModel.mediaNextAndLearnSkip() },
                            onPrevTrack = { viewModel.mediaPrevious() },
                            onPlayPlaylist = { pl -> viewModel.playPlaylist(pl) },
                            onToggleFavoritePlaylist = { id -> viewModel.togglePlaylistFavorite(id) },
                            onAddPlaylist = { title, prov, uri, genre, mood ->
                                viewModel.addPlaylist(title, prov, uri, genre, mood)
                            }
                        )

                        DriveRoute.VOICE_AI -> VoiceAssistantScreen(
                            state = state,
                            onStartListening = { triggerMic() },
                            onStopListening = { viewModel.voiceController.stopListening() },
                            onStopSpeaking = { viewModel.voiceController.stopSpeaking() },
                            onSubmitCommand = { text -> viewModel.submitVoiceOrTextCommand(text) },
                            onToggleVoiceOutput = { enabled ->
                                viewModel.voiceController.setVoiceOutputEnabled(enabled)
                            },
                            onToggleAiEnabled = { enabled ->
                                viewModel.updateSettings { it.copy(aiEnabled = enabled) }
                            },
                            onToggleWakeWordLoop = toggleWakeWordWithPermissions,
                            onResumeStandby = {
                                if (!viewModel.voiceController.hasMicPermission()) {
                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                } else {
                                    viewModel.resumeStandbyAfterRestriction()
                                }
                            },
                            onKillAi = { viewModel.disableAiEmergency() }
                        )

                        DriveRoute.AUTOMATION_CENTER -> AutomationCenterScreen(
                            state = state,
                            onSelectDrivingMode = { mode -> viewModel.selectDrivingMode(mode) },
                            onUpdateModeConfig = { cfg -> viewModel.updateDrivingModeConfig(cfg) },
                            onUpdateV5Prefs = { transform -> viewModel.updateV5Prefs(transform) },
                            onToggleRule = { id -> viewModel.toggleAutomationRule(id) },
                            onAddRule = { name, trig, trigVal, modeId, startH, endH, act, param, prio ->
                                viewModel.addAutomationRule(name, trig, trigVal, modeId, startH, endH, act, param, prio)
                            },
                            onDeleteRule = { id -> viewModel.deleteAutomationRule(id) },
                            onRestoreDefaultRules = { viewModel.restoreDefaultAutomationRules() },
                            onClearHistory = { viewModel.clearAutomationHistory() },
                            onRegisterVehicle = { name, addr, mode -> viewModel.registerVehicleProfile(name, addr, mode) },
                            onUpdateVehicleMode = { vehicle, mode -> viewModel.updateVehicleDefaultMode(vehicle, mode) },
                            onDeleteVehicle = { id -> viewModel.deleteVehicleProfile(id) },
                            onSimulateBtConnect = { name -> viewModel.simulateCarBluetoothConnect(name) },
                            onSimulateBtDisconnect = { viewModel.simulateCarBluetoothDisconnect() },
                            onSimulateWeather = { cond -> viewModel.simulateWeatherRule(cond) },
                            onSimulateTimeHour = { h -> viewModel.simulateTimeRule(h) },
                            onSwitchToParkingMode = { viewModel.toggleParkingMode() }
                        )

                        DriveRoute.CAR_MODE -> CarModeScreen(
                            state = state,
                            onRequestBluetoothPermission = { triggerBluetooth() },
                            onActivateCarMode = { viewModel.activateCarModeAndRunPipeline() },
                            onExitCarMode = { viewModel.exitCarMode() },
                            onToggleRegisteredDevice = { id -> viewModel.toggleRegisteredCarBluetooth(id) },
                            onToggleDrivingMotionLock = { locked -> viewModel.setDrivingMotionLock(locked) },
                            onSelectDrivingMode = { mode -> viewModel.selectDrivingMode(mode) },
                            onToggleParkingMode = { viewModel.toggleParkingMode() },
                            onPlayRecommended = { viewModel.executeRecommendedPlayback() },
                            onPlayPause = { viewModel.mediaPlayPause() },
                            onNextTrack = { viewModel.mediaNextAndLearnSkip() },
                            onPrevTrack = { viewModel.mediaPrevious() },
                            onStartVoiceMic = { triggerMic() }
                        )

                        DriveRoute.APPS -> AppManagerScreen(
                            state = state,
                            appsRepository = viewModel.appsRepository,
                            onLaunchApp = { pkg -> viewModel.launchApp(pkg) },
                            onTogglePin = { pkg -> viewModel.togglePinnedApp(pkg) },
                            onRefreshApps = { viewModel.refreshInstalledApps() }
                        )

                        DriveRoute.SETTINGS -> SettingsScreen(
                            state = state,
                            onUpdateSettings = { transform -> viewModel.updateSettings(transform) },
                            onUpdateTimeSlotGenres = { period, csv ->
                                viewModel.updateTimeSlotGenres(period, csv)
                            },
                            onRequestLocationWeather = { triggerLocation() },
                            onSelectManualCity = { city -> viewModel.selectManualCity(city) },
                            onSearchCities = { q -> viewModel.searchCities(q) },
                            onDeleteVoiceMemory = { key -> viewModel.deleteVoiceMemory(key) },
                            onToggleWakeWordLoop = toggleWakeWordWithPermissions,
                            onToggleVoiceOutput = { enabled ->
                                viewModel.voiceController.setVoiceOutputEnabled(enabled)
                            },
                            onClearHistory = { viewModel.clearHistory() },
                            onResetProfile = { viewModel.resetProfile() },
                            onSaveGitHubUpdateSettings = { slug, channel ->
                                viewModel.saveGitHubUpdateSettings(slug, channel)
                            },
                            onCheckForUpdates = { viewModel.checkForGitHubUpdates() },
                            onDownloadLatestApk = { viewModel.downloadLatestApk() },
                            onInstallDownloadedApk = { viewModel.installDownloadedApk() },
                            onOpenGitHubReleasesPage = { viewModel.openGitHubReleasesInBrowser() }
                        )
                    }

                    state.pendingVoiceConfirmation?.let { pending ->
                        AlertDialog(
                            onDismissRequest = { viewModel.dismissPendingVoiceAction() },
                            title = { Text("Konfirmasi Perubahan Penting") },
                            text = { Text(pending.description) },
                            confirmButton = {
                                Button(onClick = { viewModel.confirmPendingVoiceAction() }) {
                                    Text("Ya, Terapkan")
                                }
                            },
                            dismissButton = {
                                TextButton(onClick = { viewModel.dismissPendingVoiceAction() }) {
                                    Text("Batal")
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CockpitBottomNavigationDock(
    state: CockpitUiState,
    currentRoute: DriveRoute,
    isWideCockpit: Boolean,
    denseHeight: Boolean,
    onSelectRoute: (DriveRoute) -> Unit,
    onAdjustVolume: (Int) -> Unit,
    onRefreshWeather: () -> Unit,
    onStartVoiceMic: () -> Unit
) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val surface = MaterialTheme.colorScheme.surface
    val surfaceElevated = MaterialTheme.colorScheme.surfaceVariant
    val outline = MaterialTheme.colorScheme.outline

    val tileSize = if (denseHeight) 40.dp else 46.dp
    val tileShape = RoundedCornerShape(if (denseHeight) 11.dp else 13.dp)
    val isVoiceActive = state.voiceStatus.interactionState == AssistantInteractionState.LISTENING ||
        state.voiceStatus.interactionState == AssistantInteractionState.WAKE_WORD_DETECTED
    val isStandby = state.preferences.alwaysReadyEnabled && state.voiceStatus.isWakeWordLoopActive

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
            .padding(
                horizontal = if (isWideCockpit) 14.dp else 8.dp,
                vertical = if (denseHeight) 4.dp else 8.dp
            ),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(if (denseHeight) 16.dp else 20.dp),
            color = surface.copy(alpha = 0.96f),
            border = BorderStroke(1.dp, outline.copy(alpha = 0.8f)),
            tonalElevation = 6.dp,
            shadowElevation = 10.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (!isWideCockpit) Modifier.horizontalScroll(rememberScrollState()) else Modifier)
                    .padding(horizontal = if (denseHeight) 8.dp else 10.dp, vertical = if (denseHeight) 4.dp else 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (denseHeight) 6.dp else 8.dp)
            ) {
                // 1. App Grid (App Manager)
                DockSquareIconButton(
                    icon = Icons.Rounded.Apps,
                    contentDescription = "Semua Aplikasi",
                    selected = currentRoute == DriveRoute.APPS,
                    tileSize = tileSize,
                    shape = tileShape,
                    primary = primary,
                    secondary = secondary,
                    surfaceElevated = surfaceElevated,
                    outline = outline,
                    onClick = { onSelectRoute(DriveRoute.APPS) },
                    modifier = Modifier.testTag("nav_apps")
                )

                // 2. Weather / Temperature Stepper Pill (mirrors 20° ^ v in screenshot)
                Surface(
                    shape = tileShape,
                    color = surfaceElevated.copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, outline.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .height(tileSize)
                        .minimumInteractiveComponentSize()
                        .clickable(onClick = onRefreshWeather)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Thermostat,
                            contentDescription = "Perbarui cuaca",
                            tint = primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = state.weather.temperatureCelsius?.let { "${it.toInt()}°" } ?: "--°",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1
                        )
                        Column(verticalArrangement = Arrangement.Center) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowUp,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(12.dp)
                            )
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                }

                // 3. Home / Dashboard
                DockSquareIconButton(
                    icon = Icons.Rounded.Home,
                    contentDescription = "Dashboard Utama",
                    selected = currentRoute == DriveRoute.DASHBOARD,
                    tileSize = tileSize,
                    shape = tileShape,
                    primary = primary,
                    secondary = secondary,
                    surfaceElevated = surfaceElevated,
                    outline = outline,
                    onClick = { onSelectRoute(DriveRoute.DASHBOARD) },
                    modifier = Modifier.testTag("nav_dashboard")
                )

                // 4. Car Mode
                DockSquareIconButton(
                    icon = Icons.Rounded.DirectionsCar,
                    contentDescription = "Car Mode & Bluetooth",
                    selected = currentRoute == DriveRoute.CAR_MODE,
                    tileSize = tileSize,
                    shape = tileShape,
                    primary = primary,
                    secondary = secondary,
                    surfaceElevated = surfaceElevated,
                    outline = outline,
                    onClick = { onSelectRoute(DriveRoute.CAR_MODE) },
                    modifier = Modifier.testTag("nav_car_mode")
                )

                // 5. Navigation Center
                DockSquareIconButton(
                    icon = Icons.Rounded.Navigation,
                    contentDescription = "Pusat Navigasi",
                    selected = currentRoute == DriveRoute.NAVIGATION_CENTER,
                    tileSize = tileSize,
                    shape = tileShape,
                    primary = primary,
                    secondary = secondary,
                    surfaceElevated = surfaceElevated,
                    outline = outline,
                    onClick = { onSelectRoute(DriveRoute.NAVIGATION_CENTER) },
                    modifier = Modifier.testTag("nav_navigation_center")
                )

                // 6. Automation Center
                DockSquareIconButton(
                    icon = Icons.Rounded.AutoAwesome,
                    contentDescription = "Smart Car Automation",
                    selected = currentRoute == DriveRoute.AUTOMATION_CENTER,
                    tileSize = tileSize,
                    shape = tileShape,
                    primary = primary,
                    secondary = secondary,
                    surfaceElevated = surfaceElevated,
                    outline = outline,
                    onClick = { onSelectRoute(DriveRoute.AUTOMATION_CENTER) },
                    modifier = Modifier.testTag("nav_automation_center")
                )

                // 7. Music Center
                DockSquareIconButton(
                    icon = Icons.Rounded.MusicNote,
                    contentDescription = "Music Center & Smart DJ",
                    selected = currentRoute == DriveRoute.MUSIC_CENTER,
                    tileSize = tileSize,
                    shape = tileShape,
                    primary = primary,
                    secondary = secondary,
                    surfaceElevated = surfaceElevated,
                    outline = outline,
                    onClick = { onSelectRoute(DriveRoute.MUSIC_CENTER) },
                    modifier = Modifier.testTag("nav_music_center")
                )

                // 8. Media Volume Stepper Pill (mirrors Volume ^ v in screenshot)
                Surface(
                    shape = tileShape,
                    color = surfaceElevated.copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, outline.copy(alpha = 0.65f)),
                    modifier = Modifier.height(tileSize)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = "Volume ${state.currentMediaVolumePercent}%",
                            tint = primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "${state.currentMediaVolumePercent}%",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1
                        )
                        Column(verticalArrangement = Arrangement.Center) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowUp,
                                contentDescription = "Tambah volume",
                                tint = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier
                                    .size(18.dp)
                                    .clickable { onAdjustVolume(10) }
                                    .testTag("volume_up_button")
                            )
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Kurangi volume",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .size(18.dp)
                                    .clickable { onAdjustVolume(-10) }
                                    .testTag("volume_down_button")
                            )
                        }
                    }
                }

                // 9. Settings
                DockSquareIconButton(
                    icon = Icons.Rounded.Settings,
                    contentDescription = "Pengaturan",
                    selected = currentRoute == DriveRoute.SETTINGS,
                    tileSize = tileSize,
                    shape = tileShape,
                    primary = primary,
                    secondary = secondary,
                    surfaceElevated = surfaceElevated,
                    outline = outline,
                    onClick = { onSelectRoute(DriveRoute.SETTINGS) },
                    modifier = Modifier.testTag("nav_settings")
                )

                // 10. Right Wide Search / "Hey Monyet" Capsule with Mic Button
                val searchBorder = when {
                    isVoiceActive -> RoseAlert
                    currentRoute == DriveRoute.VOICE_AI -> primary
                    isStandby -> EmeraldSafe.copy(alpha = 0.7f)
                    else -> outline.copy(alpha = 0.75f)
                }
                val searchText = when (state.voiceStatus.interactionState) {
                    AssistantInteractionState.WAKE_WORD_DETECTED -> "\"Hey Monyet\" terdeteksi..."
                    AssistantInteractionState.LISTENING -> "Mendengarkan perintah..."
                    AssistantInteractionState.PROCESSING -> "Memahami perintah..."
                    AssistantInteractionState.EXECUTING -> "Menjalankan..."
                    AssistantInteractionState.SPEAKING -> "MONYET AI berbicara..."
                    AssistantInteractionState.STANDBY -> "Cari atau ucapkan \"Hey Monyet\""
                    else -> "Cari atau ucapkan \"Hey Monyet\""
                }
                Surface(
                    shape = tileShape,
                    color = surfaceElevated.copy(alpha = 0.9f),
                    border = BorderStroke(1.dp, searchBorder),
                    modifier = Modifier
                        .then(if (isWideCockpit) Modifier.weight(1f) else Modifier.width(210.dp))
                        .height(tileSize)
                        .minimumInteractiveComponentSize()
                        .clickable { onSelectRoute(DriveRoute.VOICE_AI) }
                        .testTag("nav_voice_ai")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Cari atau buka asisten",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = searchText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (isVoiceActive) RoseAlert else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        isVoiceActive -> RoseAlert.copy(alpha = 0.24f)
                                        isStandby -> EmeraldSafe.copy(alpha = 0.22f)
                                        else -> primary.copy(alpha = 0.2f)
                                    }
                                )
                                .clickable(onClick = onStartVoiceMic)
                                .testTag("dashboard_mic_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Mic,
                                contentDescription = stringResource(id = R.string.cd_mic_button),
                                tint = when {
                                    isVoiceActive -> RoseAlert
                                    isStandby -> EmeraldSafe
                                    else -> primary
                                },
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DockSquareIconButton(
    icon: ImageVector,
    contentDescription: String,
    selected: Boolean,
    tileSize: androidx.compose.ui.unit.Dp,
    shape: RoundedCornerShape,
    primary: Color,
    secondary: Color,
    surfaceElevated: Color,
    outline: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(tileSize)
            .minimumInteractiveComponentSize()
            .then(
                if (selected) {
                    Modifier.shadow(
                        elevation = 8.dp,
                        shape = shape,
                        ambientColor = primary,
                        spotColor = primary
                    )
                } else {
                    Modifier
                }
            )
            .clip(shape)
            .background(
                if (selected) {
                    Brush.linearGradient(colors = listOf(primary, secondary))
                } else {
                    Brush.linearGradient(colors = listOf(surfaceElevated.copy(alpha = 0.85f), surfaceElevated.copy(alpha = 0.85f)))
                }
            )
            .border(
                width = 1.dp,
                color = if (selected) primary else outline.copy(alpha = 0.65f),
                shape = shape
            )
            .clickable(onClick = onClick)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(21.dp)
        )
    }
}

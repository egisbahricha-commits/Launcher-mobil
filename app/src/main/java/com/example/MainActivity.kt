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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.TextButton
import com.example.ui.screens.AppManagerScreen
import com.example.ui.screens.AutomationCenterScreen
import com.example.ui.screens.CarModeScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.MusicCenterScreen
import com.example.ui.screens.NavigationCenterScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.VoiceAssistantScreen
import com.example.ui.theme.CockpitThemeMode
import com.example.ui.theme.MonyetDriveTheme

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
                    currentRoute = currentRoute,
                    isWideCockpit = isWideCockpit,
                    denseHeight = denseHeight,
                    isWakeWordStandby = state.preferences.alwaysReadyEnabled && state.voiceStatus.isWakeWordLoopActive,
                    onSelectRoute = { viewModel.navigateTo(it) }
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
    currentRoute: DriveRoute,
    isWideCockpit: Boolean,
    denseHeight: Boolean,
    isWakeWordStandby: Boolean,
    onSelectRoute: (DriveRoute) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
            .padding(
                horizontal = if (isWideCockpit) 20.dp else 10.dp,
                vertical = if (denseHeight) 3.dp else 6.dp
            ),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(if (denseHeight) 18.dp else 24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.85f)),
            tonalElevation = 8.dp,
            shadowElevation = 12.dp,
            modifier = Modifier
                .then(if (isWideCockpit) Modifier.widthIn(min = 560.dp, max = 900.dp) else Modifier.fillMaxWidth())
        ) {
            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(
                        horizontal = if (isWideCockpit) 12.dp else 8.dp,
                        vertical = if (denseHeight) 3.dp else 6.dp
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (isWideCockpit) Arrangement.spacedBy(8.dp) else Arrangement.spacedBy(6.dp)
            ) {
                if (isWideCockpit) {
                    val ringColor by animateColorAsState(
                        targetValue = if (isWakeWordStandby) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                        label = "dock_avatar_ring"
                    )
                    Box(
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .size(if (denseHeight) 30.dp else 36.dp)
                            .clip(CircleShape)
                            .border(2.dp, ringColor, CircleShape)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_monyet_avatar),
                            contentDescription = stringResource(id = R.string.cd_monyet_avatar),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                DriveRoute.entries.forEach { route ->
                    val isSelected = currentRoute == route
                    val pillModifier = Modifier
                        .heightIn(min = if (denseHeight) 40.dp else 48.dp)
                        .clip(RoundedCornerShape(if (denseHeight) 12.dp else 16.dp))
                        .minimumInteractiveComponentSize()
                        .selectable(
                            selected = isSelected,
                            role = Role.Tab,
                            onClick = { onSelectRoute(route) }
                        )
                        .animateContentSize()
                        .testTag("nav_${route.name.lowercase()}")

                    if (isSelected) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = pillModifier
                                .shadow(
                                    elevation = 10.dp,
                                    shape = RoundedCornerShape(if (denseHeight) 12.dp else 16.dp),
                                    ambientColor = MaterialTheme.colorScheme.primary,
                                    spotColor = MaterialTheme.colorScheme.primary
                                )
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            MaterialTheme.colorScheme.primary,
                                            MaterialTheme.colorScheme.secondary
                                        )
                                    ),
                                    RoundedCornerShape(if (denseHeight) 12.dp else 16.dp)
                                )
                                .padding(
                                    horizontal = if (isWideCockpit) 16.dp else 12.dp,
                                    vertical = if (denseHeight) 7.dp else 10.dp
                                )
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = routeIcon(route),
                                    contentDescription = route.label,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = routeDockLabel(route),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    } else {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = pillModifier
                                .background(Color.Transparent, RoundedCornerShape(16.dp))
                                .padding(horizontal = if (isWideCockpit) 14.dp else 8.dp, vertical = 10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = routeIcon(route),
                                    contentDescription = route.label,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun routeDockLabel(route: DriveRoute): String = when (route) {
    DriveRoute.DASHBOARD -> "Home"
    DriveRoute.NAVIGATION_CENTER -> "Navigasi"
    DriveRoute.MUSIC_CENTER -> "Musik"
    DriveRoute.VOICE_AI -> "Hey Monyet"
    DriveRoute.AUTOMATION_CENTER -> "Otomasi"
    DriveRoute.CAR_MODE -> "Car"
    DriveRoute.APPS -> "Apps"
    DriveRoute.SETTINGS -> "Setelan"
}

private fun routeIcon(route: DriveRoute): ImageVector = when (route) {
    DriveRoute.DASHBOARD -> Icons.Rounded.Home
    DriveRoute.NAVIGATION_CENTER -> Icons.Rounded.Navigation
    DriveRoute.MUSIC_CENTER -> Icons.Rounded.MusicNote
    DriveRoute.VOICE_AI -> Icons.Rounded.Mic
    DriveRoute.AUTOMATION_CENTER -> Icons.Rounded.AutoAwesome
    DriveRoute.CAR_MODE -> Icons.Rounded.DirectionsCar
    DriveRoute.APPS -> Icons.Rounded.Apps
    DriveRoute.SETTINGS -> Icons.Rounded.Settings
}

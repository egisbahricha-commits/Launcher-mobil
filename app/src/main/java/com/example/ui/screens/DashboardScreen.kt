package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.engine.MoodCategory
import com.example.ui.CockpitUiState
import com.example.ui.DriveRoute
import com.example.ui.theme.EmeraldSafe
import kotlinx.coroutines.delay

@Composable
fun DashboardScreen(
    state: CockpitUiState,
    onPlayRecommended: () -> Unit,
    onPlayPause: () -> Unit,
    onNextTrack: () -> Unit,
    onPrevTrack: () -> Unit,
    onSelectMood: (MoodCategory?) -> Unit,
    onRefreshWeather: () -> Unit,
    onToggleAiEnabled: () -> Unit,
    onStartVoiceMic: () -> Unit,
    onNavigate: (DriveRoute) -> Unit,
    onLaunchApp: (String) -> Unit,
    onCycleTheme: () -> Unit = {},
    onOpenNavigation: () -> Unit = {},
    onLaunchPoiNavigation: (String) -> Unit = {},
    onAdjustVolume: (Int) -> Unit = {},
    onSetVolume: (Int) -> Unit = {},
    onToggleAutoMusic: () -> Unit = {},
    onToggleDrivingMotionLock: () -> Unit = {},
    onToggleParkingMode: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val rec = state.recommendation
    var showExecToast by remember { mutableStateOf(false) }

    LaunchedEffect(state.lastExecutionMessage) {
        if (!state.lastExecutionMessage.isNullOrBlank()) {
            showExecToast = true
            delay(3500L)
            showExecToast = false
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isLandscapeCockpit = maxWidth >= 600.dp || maxWidth > maxHeight
            val denseHeight = maxHeight < 520.dp

            if (isLandscapeCockpit) {
                // Zero-Scroll 3-Column Automotive Cockpit matching reference layout with original colors
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            horizontal = if (denseHeight) 10.dp else 14.dp,
                            vertical = if (denseHeight) 4.dp else 8.dp
                        ),
                    verticalArrangement = Arrangement.spacedBy(if (denseHeight) 6.dp else 10.dp)
                ) {
                    CockpitTopHudBar(
                        state = state,
                        rec = rec,
                        isCompact = false,
                        denseHeight = denseHeight,
                        onStartVoiceMic = onStartVoiceMic,
                        onCycleTheme = onCycleTheme,
                        onNavigateCarMode = { onNavigate(DriveRoute.CAR_MODE) },
                        onNavigateAutomation = { onNavigate(DriveRoute.AUTOMATION_CENTER) },
                        onToggleParkingMode = onToggleParkingMode,
                        onToggleAiEnabled = onToggleAiEnabled
                    )

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(if (denseHeight) 8.dp else 12.dp)
                    ) {
                        // Left Column: Music Player (Top) + 3x3 POI & Parking Matrix (Bottom)
                        Column(
                            modifier = Modifier
                                .weight(0.98f)
                                .fillMaxHeight(),
                            verticalArrangement = Arrangement.spacedBy(if (denseHeight) 6.dp else 10.dp)
                        ) {
                            BentoNowPlayingHeroCard(
                                state = state,
                                compactInline = false,
                                denseHeight = denseHeight,
                                onPlayPause = onPlayPause,
                                onNextTrack = onNextTrack,
                                onPrevTrack = onPrevTrack,
                                onOpenMusicCenter = { onNavigate(DriveRoute.MUSIC_CENTER) },
                                modifier = Modifier.weight(0.32f)
                            )
                            QuickPoiTileGrid(
                                isParkingMode = state.smartDashboard.activeMode == com.example.automation.SmartCarMode.PARKING_MODE,
                                denseHeight = denseHeight,
                                onLaunchPoiNavigation = onLaunchPoiNavigation,
                                onToggleParkingMode = onToggleParkingMode,
                                modifier = Modifier.weight(0.68f)
                            )
                        }

                        // Center Column: Tall Live Navigation Map Card
                        NavigationHubCard(
                            state = state,
                            navAppLabel = state.preferences.defaultNavigationLabel,
                            compactStripOnly = false,
                            denseHeight = denseHeight,
                            onOpenNavigation = onOpenNavigation,
                            onOpenNavigationCenter = { onNavigate(DriveRoute.NAVIGATION_CENTER) },
                            onRefreshWeather = onRefreshWeather,
                            onStartVoiceMic = onStartVoiceMic,
                            modifier = Modifier
                                .weight(1.02f)
                                .fillMaxHeight()
                        )

                        // Right Column: Tall Car & Smart Drive Showcase Card
                        SmartDjVehicleHeroCard(
                            state = state,
                            rec = rec,
                            compactMode = false,
                            denseHeight = denseHeight,
                            onPlayRecommended = onPlayRecommended,
                            onSelectMood = onSelectMood,
                            onOpenVoice = { onNavigate(DriveRoute.VOICE_AI) },
                            onOpenCarMode = { onNavigate(DriveRoute.CAR_MODE) },
                            onToggleAutoMusic = onToggleAutoMusic,
                            onToggleParkingMode = onToggleParkingMode,
                            onCycleTheme = onCycleTheme,
                            onToggleDrivingMotionLock = onToggleDrivingMotionLock,
                            modifier = Modifier
                                .weight(1.02f)
                                .fillMaxHeight()
                        )
                    }
                }
            } else {
                // Zero-Scroll Portrait Mobile Cockpit Layout
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CockpitTopHudBar(
                        state = state,
                        rec = rec,
                        isCompact = true,
                        onStartVoiceMic = onStartVoiceMic,
                        onCycleTheme = onCycleTheme,
                        onNavigateCarMode = { onNavigate(DriveRoute.CAR_MODE) },
                        onNavigateAutomation = { onNavigate(DriveRoute.AUTOMATION_CENTER) },
                        onToggleParkingMode = onToggleParkingMode,
                        onToggleAiEnabled = onToggleAiEnabled
                    )

                    BentoNowPlayingHeroCard(
                        state = state,
                        compactInline = true,
                        onPlayPause = onPlayPause,
                        onNextTrack = onNextTrack,
                        onPrevTrack = onPrevTrack,
                        onOpenMusicCenter = { onNavigate(DriveRoute.MUSIC_CENTER) },
                        modifier = Modifier.weight(0.14f)
                    )

                    NavigationHubCard(
                        state = state,
                        navAppLabel = state.preferences.defaultNavigationLabel,
                        compactStripOnly = true,
                        onOpenNavigation = onOpenNavigation,
                        onOpenNavigationCenter = { onNavigate(DriveRoute.NAVIGATION_CENTER) },
                        onRefreshWeather = onRefreshWeather,
                        onStartVoiceMic = onStartVoiceMic,
                        modifier = Modifier.weight(0.14f)
                    )

                    SmartDjVehicleHeroCard(
                        state = state,
                        rec = rec,
                        compactMode = true,
                        onPlayRecommended = onPlayRecommended,
                        onSelectMood = onSelectMood,
                        onOpenVoice = { onNavigate(DriveRoute.VOICE_AI) },
                        onOpenCarMode = { onNavigate(DriveRoute.CAR_MODE) },
                        onToggleAutoMusic = onToggleAutoMusic,
                        onToggleParkingMode = onToggleParkingMode,
                        onCycleTheme = onCycleTheme,
                        onToggleDrivingMotionLock = onToggleDrivingMotionLock,
                        modifier = Modifier.weight(0.34f)
                    )

                    QuickPoiTileGrid(
                        isParkingMode = state.smartDashboard.activeMode == com.example.automation.SmartCarMode.PARKING_MODE,
                        denseHeight = true,
                        onLaunchPoiNavigation = onLaunchPoiNavigation,
                        onToggleParkingMode = onToggleParkingMode,
                        modifier = Modifier.weight(0.38f)
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = showExecToast && !state.lastExecutionMessage.isNullOrBlank(),
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, EmeraldSafe),
                tonalElevation = 6.dp,
                modifier = Modifier.clickable { showExecToast = false }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = EmeraldSafe,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = state.lastExecutionMessage.orEmpty(),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

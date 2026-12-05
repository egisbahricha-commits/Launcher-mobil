package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbCloudy
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.engine.MoodCategory
import com.example.engine.SmartDjRecommendation
import com.example.engine.WeatherCondition
import com.example.ui.CockpitUiState
import com.example.ui.DriveRoute
import com.example.ui.theme.CockpitThemeMode
import com.example.ui.theme.EmeraldSafe
import com.example.ui.theme.RoseAlert
import com.example.voice.AssistantInteractionState

import androidx.compose.material.icons.rounded.LocalParking
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import com.example.automation.SmartCarMode

@Composable
internal fun CockpitTopHudBar(
    state: CockpitUiState,
    rec: SmartDjRecommendation?,
    isCompact: Boolean,
    denseHeight: Boolean = false,
    onStartVoiceMic: () -> Unit,
    onCycleTheme: () -> Unit,
    onNavigateCarMode: () -> Unit,
    onNavigateAutomation: () -> Unit = {},
    onToggleParkingMode: () -> Unit = {},
    onToggleAiEnabled: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeTheme = CockpitThemeMode.fromId(state.preferences.cockpitThemeMode)
    val primary = MaterialTheme.colorScheme.primary
    val surfaceColor = MaterialTheme.colorScheme.surface
    val borderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)

    Surface(
        shape = RoundedCornerShape(if (denseHeight) 16.dp else 20.dp),
        color = surfaceColor.copy(alpha = 0.92f),
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 2.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                primary.copy(alpha = 0.08f),
                                surfaceColor.copy(alpha = 0.96f),
                                primary.copy(alpha = 0.12f)
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = if (denseHeight) 12.dp else 14.dp, vertical = if (denseHeight) 4.dp else 8.dp),
                verticalArrangement = Arrangement.spacedBy(if (denseHeight) 4.dp else 6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(modifier = Modifier.weight(if (isCompact) 1f else 0.72f)) {
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = state.currentTimeText,
                                style = if (isCompact || denseHeight) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1
                            )
                            Text(
                                text = rec?.timePeriod?.indonesianLabel ?: "Drive",
                                style = MaterialTheme.typography.labelSmall,
                                color = primary,
                                maxLines = 1,
                                modifier = Modifier.padding(bottom = 2.dp)
                            )
                        }
                        if (!denseHeight) {
                            Text(
                                text = state.currentDateText,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (!isCompact) {
                        VoiceCommandCapsule(
                            interactionState = state.voiceStatus.interactionState,
                            isAlwaysReady = state.preferences.alwaysReadyEnabled && state.voiceStatus.isWakeWordLoopActive,
                            onClick = onStartVoiceMic,
                            modifier = Modifier.weight(1.25f)
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Real Android ConnectivityManager Status + Active SmartCarMode Chip
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, borderColor),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable(onClick = onNavigateAutomation)
                                .testTag("hud_smart_mode_chip")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = if (state.networkStatus.isConnected) Icons.Rounded.Wifi else Icons.Rounded.WifiOff,
                                    contentDescription = state.networkStatus.indonesianLabel,
                                    tint = if (state.networkStatus.isConnected) EmeraldSafe else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = state.smartDashboard.activeMode.displayName,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = primary,
                                    maxLines = 1
                                )
                            }
                        }

                        if (!isCompact) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (state.smartDashboard.activeMode == SmartCarMode.PARKING_MODE) {
                                    EmeraldSafe.copy(alpha = 0.18f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (state.smartDashboard.activeMode == SmartCarMode.PARKING_MODE) EmeraldSafe else borderColor
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clickable(onClick = onToggleParkingMode)
                                    .testTag("hud_parking_mode_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.LocalParking,
                                        contentDescription = "Parking Mode",
                                        tint = if (state.smartDashboard.activeMode == SmartCarMode.PARKING_MODE) EmeraldSafe else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = if (state.smartDashboard.activeMode == SmartCarMode.PARKING_MODE) "Parkir ON" else "Parkir",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, borderColor),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable(onClick = onCycleTheme)
                                .testTag("theme_cycle_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Palette,
                                    contentDescription = "Ganti tema kokpit",
                                    tint = primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                if (!isCompact && !denseHeight) {
                                    Text(
                                        text = activeTheme.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        IconButton(
                            onClick = onToggleAiEnabled,
                            modifier = Modifier
                                .size(42.dp)
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .background(
                                    if (state.preferences.aiEnabled) {
                                        primary.copy(alpha = 0.16f)
                                    } else {
                                        RoseAlert.copy(alpha = 0.18f)
                                    }
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (state.preferences.aiEnabled) primary.copy(alpha = 0.55f) else RoseAlert.copy(alpha = 0.6f),
                                    shape = CircleShape
                                )
                                .testTag("ai_kill_switch_button")
                        ) {
                            Icon(
                                imageVector = if (state.preferences.aiEnabled) Icons.Rounded.NotificationsActive else Icons.Rounded.MicOff,
                                contentDescription = if (state.preferences.aiEnabled) {
                                    "AI Aktif (Ketuk untuk mematikan)"
                                } else {
                                    "AI Nonaktif"
                                },
                                tint = if (state.preferences.aiEnabled) primary else RoseAlert,
                                modifier = Modifier.size(19.dp)
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (state.bluetoothStatus.isCarModeActive) {
                                EmeraldSafe.copy(alpha = 0.16f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            border = BorderStroke(
                                1.dp,
                                if (state.bluetoothStatus.isCarModeActive) EmeraldSafe else borderColor
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable(onClick = onNavigateCarMode)
                                .testTag("dashboard_car_mode_badge")
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 5.dp, end = 10.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.img_monyet_avatar),
                                    contentDescription = stringResource(id = R.string.cd_monyet_avatar),
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .border(1.5.dp, primary, CircleShape)
                                )
                                Text(
                                    text = if (state.bluetoothStatus.isCarModeActive) "Car ON" else "MONYET",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (state.bluetoothStatus.isCarModeActive) {
                                        EmeraldSafe
                                    } else {
                                        MaterialTheme.colorScheme.onBackground
                                    },
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                if (isCompact) {
                    VoiceCommandCapsule(
                        interactionState = state.voiceStatus.interactionState,
                        isAlwaysReady = state.preferences.alwaysReadyEnabled && state.voiceStatus.isWakeWordLoopActive,
                        onClick = onStartVoiceMic,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun VoiceCommandCapsule(
    interactionState: AssistantInteractionState,
    isAlwaysReady: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val isActiveVoice = interactionState == AssistantInteractionState.LISTENING ||
        interactionState == AssistantInteractionState.WAKE_WORD_DETECTED
    val accent = when {
        isActiveVoice -> RoseAlert
        isAlwaysReady || interactionState == AssistantInteractionState.STANDBY -> EmeraldSafe
        else -> primary
    }
    val statusText = when (interactionState) {
        AssistantInteractionState.WAKE_WORD_DETECTED -> "\"Hey Monyet\" terdeteksi..."
        AssistantInteractionState.LISTENING -> "Mendengarkan perintah Anda..."
        AssistantInteractionState.PROCESSING -> "Memahami perintah..."
        AssistantInteractionState.EXECUTING -> "Menjalankan perintah..."
        AssistantInteractionState.SPEAKING -> "MONYET AI berbicara..."
        AssistantInteractionState.STANDBY -> "Always Ready \"Hey Monyet\" • Siaga"
        else -> "\"Hey Monyet\" • Ketuk atau panggil"
    }
    Surface(
        shape = RoundedCornerShape(50),
        color = if (isActiveVoice) RoseAlert.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .testTag("dashboard_mic_button")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.22f))
            ) {
                Icon(
                    imageVector = if (isActiveVoice) Icons.Rounded.GraphicEq else if (isAlwaysReady) Icons.Rounded.Hearing else Icons.Rounded.Mic,
                    contentDescription = stringResource(id = R.string.cd_mic_button),
                    tint = accent,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = statusText,
                style = MaterialTheme.typography.bodyMedium,
                color = if (isActiveVoice) RoseAlert else if (isAlwaysReady) EmeraldSafe else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
internal fun WeatherTelemetryCard(
    weatherCondition: WeatherCondition,
    tempCelsius: Double?,
    locationName: String,
    isFromCache: Boolean,
    timePeriodLabel: String,
    compactMode: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val surface = MaterialTheme.colorScheme.surface
    val outline = MaterialTheme.colorScheme.outline

    val icon = when (weatherCondition) {
        WeatherCondition.CLEAR -> Icons.Rounded.WbSunny
        WeatherCondition.RAINY -> Icons.Rounded.WaterDrop
        else -> Icons.Rounded.WbCloudy
    }
    val tint = when (weatherCondition) {
        WeatherCondition.CLEAR -> Color(0xFFFACC15)
        WeatherCondition.RAINY -> primary
        else -> secondary
    }

    Card(
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, outline.copy(alpha = 0.8f)),
        colors = CardDefaults.cardColors(containerColor = surface),
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable(onClick = onRefresh)
            .testTag("weather_refresh_pill")
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            primary.copy(alpha = 0.14f),
                            surface
                        )
                    )
                )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = if (compactMode) 10.dp else 14.dp, vertical = if (compactMode) 4.dp else 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (compactMode) 8.dp else 12.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(if (compactMode) 32.dp else 46.dp)
                        .clip(CircleShape)
                        .background(tint.copy(alpha = 0.18f))
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = "Perbarui cuaca",
                        tint = tint,
                        modifier = Modifier.size(if (compactMode) 18.dp else 26.dp)
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = tempCelsius?.let { "${it.toInt()}°C" } ?: "--°C",
                            style = if (compactMode) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1
                        )
                        Text(
                            text = weatherCondition.indonesianLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = primary,
                            maxLines = 1
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocationOn,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = if (isFromCache) "$locationName (Cache)" else locationName,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun BentoNowPlayingHeroCard(
    state: CockpitUiState,
    compactInline: Boolean,
    denseHeight: Boolean = false,
    onPlayPause: () -> Unit,
    onNextTrack: () -> Unit,
    onPrevTrack: () -> Unit,
    onOpenMusicCenter: () -> Unit,
    modifier: Modifier = Modifier
) {
    val media = state.mediaSnapshot
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val surface = MaterialTheme.colorScheme.surface
    val surfaceElevated = MaterialTheme.colorScheme.surfaceVariant
    val outline = MaterialTheme.colorScheme.outline

    Card(
        shape = RoundedCornerShape(if (denseHeight) 18.dp else 22.dp),
        border = BorderStroke(1.dp, if (media.isPlaying) primary.copy(alpha = 0.65f) else outline.copy(alpha = 0.8f)),
        colors = CardDefaults.cardColors(containerColor = surface),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenMusicCenter)
            .testTag("now_playing_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            primary.copy(alpha = if (media.isPlaying) 0.16f else 0.08f),
                            surface
                        )
                    )
                )
                .padding(horizontal = if (denseHeight) 10.dp else 14.dp, vertical = if (denseHeight) 6.dp else 10.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                val artSize = when {
                    compactInline -> 40.dp
                    denseHeight -> 36.dp
                    else -> 48.dp
                }
                if (media.artwork != null) {
                    Image(
                        bitmap = media.artwork.asImageBitmap(),
                        contentDescription = "Artwork lagu",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(artSize)
                            .clip(RoundedCornerShape(10.dp))
                            .border(1.dp, primary.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                    )
                } else {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(artSize)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(primary.copy(alpha = 0.3f), secondary.copy(alpha = 0.2f))
                                )
                            )
                            .border(1.dp, primary.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = primary,
                            modifier = Modifier.size(if (denseHeight) 18.dp else 24.dp)
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = media.trackTitle ?: state.recommendation?.targetPlaylistTitle ?: "Siap Memutar Musik",
                        style = if (denseHeight) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = media.artist ?: state.recommendation?.providerDisplayName ?: "Ketuk Music Center",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (compactInline) {
                    MediaTransportRow(
                        isPlaying = media.isPlaying,
                        primary = primary,
                        secondary = secondary,
                        surfaceElevated = surfaceElevated,
                        onPrevTrack = onPrevTrack,
                        onPlayPause = onPlayPause,
                        onNextTrack = onNextTrack,
                        compact = true
                    )
                }
            }

            if (!compactInline) {
                MediaTransportRow(
                    isPlaying = media.isPlaying,
                    primary = primary,
                    secondary = secondary,
                    surfaceElevated = surfaceElevated,
                    onPrevTrack = onPrevTrack,
                    onPlayPause = onPlayPause,
                    onNextTrack = onNextTrack,
                    compact = denseHeight
                )

                if (!denseHeight) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (media.isPlaying) "LIVE" else "READY",
                            style = MaterialTheme.typography.labelSmall,
                            color = primary
                        )
                        LinearProgressIndicator(
                            progress = { if (media.isPlaying) 0.62f else 0.16f },
                            color = primary,
                            trackColor = surfaceElevated,
                            modifier = Modifier
                                .weight(1f)
                                .height(5.dp)
                                .clip(RoundedCornerShape(3.dp))
                        )
                        Text(
                            text = state.recommendation?.recommendedGenre ?: "Mix",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MediaTransportRow(
    isPlaying: Boolean,
    primary: Color,
    secondary: Color,
    surfaceElevated: Color,
    onPrevTrack: () -> Unit,
    onPlayPause: () -> Unit,
    onNextTrack: () -> Unit,
    compact: Boolean
) {
    Row(
        modifier = if (compact) Modifier else Modifier.fillMaxWidth(),
        horizontalArrangement = if (compact) Arrangement.spacedBy(4.dp) else Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onPrevTrack,
            modifier = Modifier
                .size(if (compact) 40.dp else 44.dp)
                .minimumInteractiveComponentSize()
                .clip(CircleShape)
                .background(surfaceElevated)
                .testTag("mini_prev_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.SkipPrevious,
                contentDescription = stringResource(R.string.cd_prev_track),
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(20.dp)
            )
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(if (compact) 46.dp else 52.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(colors = listOf(primary, secondary)))
                .clickable(onClick = onPlayPause)
                .testTag("mini_play_pause_button")
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = stringResource(R.string.cd_play_pause),
                tint = Color.White,
                modifier = Modifier.size(if (compact) 24.dp else 28.dp)
            )
        }
        IconButton(
            onClick = onNextTrack,
            modifier = Modifier
                .size(if (compact) 40.dp else 44.dp)
                .minimumInteractiveComponentSize()
                .clip(CircleShape)
                .background(surfaceElevated)
                .testTag("mini_next_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.SkipNext,
                contentDescription = stringResource(R.string.cd_next_track),
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/**
 * Styled after the sleek left-bottom control card from the screenshot,
 * mapped 100% to real Android Media Volume (- [%] +) and real Drive AI toggles
 * (Auto DJ, Wake Word Standby, Driving Lock).
 */
@Composable
internal fun AudioVolumeDialCard(
    volumePercent: Int,
    autoDjEnabled: Boolean,
    alwaysReadyActive: Boolean,
    drivingMotionLock: Boolean,
    compactMode: Boolean,
    denseHeight: Boolean = false,
    onAdjustVolume: (Int) -> Unit,
    onSetVolume: (Int) -> Unit,
    onToggleAutoMusic: () -> Unit,
    onOpenVoiceScreen: () -> Unit,
    onToggleDrivingMotionLock: () -> Unit,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val surface = MaterialTheme.colorScheme.surface
    val surfaceElevated = MaterialTheme.colorScheme.surfaceVariant
    val outline = MaterialTheme.colorScheme.outline

    Card(
        shape = RoundedCornerShape(if (denseHeight) 18.dp else 22.dp),
        border = BorderStroke(1.dp, outline.copy(alpha = 0.8f)),
        colors = CardDefaults.cardColors(containerColor = surface),
        modifier = modifier
            .fillMaxWidth()
            .testTag("volume_dial_card")
    ) {
        if (compactMode) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = { onAdjustVolume(-10) },
                    modifier = Modifier
                        .size(42.dp)
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .background(surfaceElevated)
                        .testTag("volume_down_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.VolumeDown, contentDescription = "Kurangi volume")
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Brush.horizontalGradient(colors = listOf(primary, secondary)))
                        .clickable { onSetVolume(if (volumePercent >= 75) 45 else 75) }
                ) {
                    Text(
                        text = "Vol $volumePercent%",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
                IconButton(
                    onClick = { onAdjustVolume(10) },
                    modifier = Modifier
                        .size(42.dp)
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .background(surfaceElevated)
                        .testTag("volume_up_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = "Tambah volume", tint = primary)
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = if (denseHeight) 10.dp else 14.dp, vertical = if (denseHeight) 6.dp else 14.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                if (!denseHeight) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Kontrol Audio & AI",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                // Exact `-` [ Glowing Purple Pill % ] `+` control from the reference screenshot
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = surfaceElevated,
                        border = BorderStroke(1.dp, outline),
                        modifier = Modifier
                            .size(if (denseHeight) 36.dp else 44.dp)
                            .minimumInteractiveComponentSize()
                            .clickable { onAdjustVolume(-10) }
                            .testTag("volume_down_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "−",
                                style = if (denseHeight) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .height(if (denseHeight) 36.dp else 50.dp)
                            .clip(RoundedCornerShape(if (denseHeight) 12.dp else 16.dp))
                            .background(Brush.horizontalGradient(colors = listOf(primary, secondary)))
                            .clickable { onSetVolume(if (volumePercent >= 80) 40 else 75) }
                    ) {
                        Text(
                            text = "$volumePercent%",
                            style = if (denseHeight) MaterialTheme.typography.titleMedium else MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }

                    Surface(
                        shape = CircleShape,
                        color = surfaceElevated,
                        border = BorderStroke(1.dp, outline),
                        modifier = Modifier
                            .size(if (denseHeight) 36.dp else 44.dp)
                            .minimumInteractiveComponentSize()
                            .clickable { onAdjustVolume(10) }
                            .testTag("volume_up_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "+",
                                style = if (denseHeight) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineSmall,
                                color = primary
                            )
                        }
                    }
                }

                // 3 Bottom Circular Quick Toggles (Auto DJ / Hey Monyet / Lock UI)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BottomControlOrb(
                        icon = Icons.Rounded.AutoAwesome,
                        label = "Smart DJ",
                        status = if (autoDjEnabled) "Auto" else "Off",
                        active = autoDjEnabled,
                        activeColor = primary,
                        surfaceElevated = surfaceElevated,
                        denseHeight = denseHeight,
                        onClick = onToggleAutoMusic
                    )
                    BottomControlOrb(
                        icon = Icons.Rounded.Hearing,
                        label = "Siaga",
                        status = if (alwaysReadyActive) "Aktif" else "PTT",
                        active = alwaysReadyActive,
                        activeColor = EmeraldSafe,
                        surfaceElevated = surfaceElevated,
                        denseHeight = denseHeight,
                        onClick = onOpenVoiceScreen
                    )
                    BottomControlOrb(
                        icon = Icons.Rounded.Lock,
                        label = "Kunci",
                        status = if (drivingMotionLock) "On" else "Off",
                        active = drivingMotionLock,
                        activeColor = RoseAlert,
                        surfaceElevated = surfaceElevated,
                        denseHeight = denseHeight,
                        onClick = onToggleDrivingMotionLock
                    )
                }
            }
        }
    }
}

@Composable
private fun BottomControlOrb(
    icon: ImageVector,
    label: String,
    status: String,
    active: Boolean,
    activeColor: Color,
    surfaceElevated: Color,
    denseHeight: Boolean = false,
    onClick: () -> Unit
) {
    if (denseHeight) {
        Surface(
            shape = RoundedCornerShape(50),
            color = if (active) activeColor.copy(alpha = 0.22f) else surfaceElevated,
            border = BorderStroke(
                width = 1.dp,
                color = if (active) activeColor else Color.Transparent
            ),
            modifier = Modifier
                .clickable(onClick = onClick)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (active) activeColor else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (active) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    } else {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clickable(onClick = onClick)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(if (active) activeColor.copy(alpha = 0.24f) else surfaceElevated)
                    .border(
                        width = 1.dp,
                        color = if (active) activeColor else Color.Transparent,
                        shape = CircleShape
                    )
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (active) activeColor else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1
            )
            Text(
                text = status,
                style = MaterialTheme.typography.labelSmall,
                color = if (active) activeColor else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

/**
 * Center Hero Showcase Card modeled directly after the screenshot's central EV card:
 * - Stylized coupe silhouette + ambient purple glow
 * - 4 Mode selector pills (Santai | Semangat | Fokus | Smart DJ)
 * - Lime-green vertical Battery & Telemetry readout (real Android BatteryManager + Smart DJ context)
 * - Crisp bottom segmented strip (Idle / Standby / Car / Kunci)
 */
@Composable
internal fun SmartDjVehicleHeroCard(
    state: CockpitUiState,
    rec: SmartDjRecommendation?,
    compactMode: Boolean,
    denseHeight: Boolean = false,
    onPlayRecommended: () -> Unit,
    onSelectMood: (MoodCategory?) -> Unit,
    onOpenVoice: () -> Unit,
    onOpenCarMode: () -> Unit,
    onToggleDrivingMotionLock: () -> Unit,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val surface = MaterialTheme.colorScheme.surface
    val surfaceElevated = MaterialTheme.colorScheme.surfaceVariant
    val outline = MaterialTheme.colorScheme.outline
    val topScore = ((rec?.candidateScores?.firstOrNull()?.totalScore ?: 0.85) * 100).toInt()
    val batteryFraction by animateFloatAsState(
        targetValue = (state.batteryPercent.coerceIn(5, 100) / 100f),
        animationSpec = spring(),
        label = "battery_bar"
    )

    Card(
        shape = RoundedCornerShape(if (denseHeight) 20.dp else 24.dp),
        border = BorderStroke(1.dp, primary.copy(alpha = 0.45f)),
        colors = CardDefaults.cardColors(containerColor = surface),
        modifier = modifier
            .fillMaxWidth()
            .testTag("smart_dj_card")
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            primary.copy(alpha = 0.24f),
                            surface
                        )
                    )
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        horizontal = if (denseHeight) 10.dp else 14.dp,
                        vertical = if (compactMode || denseHeight) 8.dp else 14.dp
                    ),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Sleek Car Silhouette + Title
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(if (denseHeight) 1.dp else 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (!compactMode) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(if (denseHeight) 44.dp else 86.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CarCockpitSilhouetteCanvas(
                                primary = primary,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                    Text(
                        text = if (state.bluetoothStatus.isCarModeActive) {
                            state.bluetoothStatus.connectedDeviceName ?: "MONYET CAR MODE"
                        } else {
                            "MONYET DRIVE AI"
                        },
                        style = if (compactMode || denseHeight) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!denseHeight) {
                        Text(
                            text = "Smart DJ • ${rec?.recommendedGenre ?: "Menghitung..."} (${rec?.providerDisplayName ?: "Musik"})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // 4 Quick Mode Pills (mirrors Regular | Chill | Sports | Auto)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(if (denseHeight) 6.dp else 8.dp)
                ) {
                    val activeMood = state.preferences.selectedMoodOverride
                    HeroModeChip(
                        icon = Icons.Rounded.AutoAwesome,
                        label = "Santai",
                        selected = activeMood == MoodCategory.RELAXING.id,
                        primary = primary,
                        secondary = secondary,
                        surfaceElevated = surfaceElevated,
                        outline = outline,
                        denseHeight = denseHeight,
                        onClick = {
                            onSelectMood(if (activeMood == MoodCategory.RELAXING.id) null else MoodCategory.RELAXING)
                        },
                        modifier = Modifier.weight(1f)
                    )
                    HeroModeChip(
                        icon = Icons.Rounded.Speed,
                        label = "Semangat",
                        selected = activeMood == MoodCategory.ENERGETIC.id,
                        primary = primary,
                        secondary = secondary,
                        surfaceElevated = surfaceElevated,
                        outline = outline,
                        denseHeight = denseHeight,
                        onClick = {
                            onSelectMood(if (activeMood == MoodCategory.ENERGETIC.id) null else MoodCategory.ENERGETIC)
                        },
                        modifier = Modifier.weight(1f)
                    )
                    HeroModeChip(
                        icon = Icons.Rounded.Explore,
                        label = "Fokus",
                        selected = activeMood == MoodCategory.FOCUS.id,
                        primary = primary,
                        secondary = secondary,
                        surfaceElevated = surfaceElevated,
                        outline = outline,
                        denseHeight = denseHeight,
                        onClick = {
                            onSelectMood(if (activeMood == MoodCategory.FOCUS.id) null else MoodCategory.FOCUS)
                        },
                        modifier = Modifier.weight(1f)
                    )
                    HeroModeChip(
                        icon = Icons.Rounded.PlayArrow,
                        label = "Smart DJ",
                        selected = true,
                        primary = primary,
                        secondary = secondary,
                        surfaceElevated = surfaceElevated,
                        outline = outline,
                        denseHeight = denseHeight,
                        onClick = onPlayRecommended,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("smart_dj_play_button")
                    )
                }

                // Battery + Context Telemetry Sub-Card
                Surface(
                    shape = RoundedCornerShape(if (denseHeight) 14.dp else 18.dp),
                    color = surfaceElevated.copy(alpha = 0.78f),
                    border = BorderStroke(1.dp, outline.copy(alpha = 0.65f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                horizontal = if (denseHeight) 10.dp else 12.dp,
                                vertical = if (compactMode || denseHeight) 6.dp else 12.dp
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Glowing Lime-Green Vertical Battery Pill
                        Box(
                            modifier = Modifier
                                .width(if (compactMode || denseHeight) 34.dp else 44.dp)
                                .height(if (compactMode || denseHeight) 44.dp else 78.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.background)
                                .border(1.5.dp, EmeraldSafe.copy(alpha = 0.7f), RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .fillMaxHeight(batteryFraction)
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(EmeraldSafe, Color(0xFF4ADE80))
                                        )
                                    )
                            )
                            Icon(
                                imageVector = if (state.isBatteryCharging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.Bolt,
                                contentDescription = "Baterai ${state.batteryPercent}%",
                                tint = Color(0xFF071408),
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .size(if (denseHeight) 16.dp else 20.dp)
                            )
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(if (compactMode || denseHeight) 2.dp else 6.dp)
                        ) {
                            TelemetryStatRow(
                                label = if (state.activeJourney != null) "Perjalanan Aktif" else "Genre Smart DJ",
                                value = if (state.activeJourney != null) {
                                    "${state.activeJourneyDurationFormatted} • ${state.activeJourney.title}"
                                } else {
                                    rec?.recommendedGenre ?: "Pop Chill"
                                },
                                valueColor = if (state.activeJourney != null) EmeraldSafe else MaterialTheme.colorScheme.onBackground,
                                compact = denseHeight
                            )
                            TelemetryStatRow(
                                label = "Baterai & Internet",
                                value = "${state.batteryPercent}% • ${state.networkStatus.indonesianLabel}",
                                valueColor = EmeraldSafe,
                                compact = denseHeight
                            )
                            if (!denseHeight) {
                                TelemetryStatRow(
                                    label = "Smart Car Mode",
                                    value = "${state.smartDashboard.activeMode.displayName} • ${rec?.recommendedGenre ?: "Auto"}",
                                    valueColor = primary,
                                    compact = false
                                )
                            }
                        }
                    }
                }

                // Bottom Segmented State Strip (mirrors P | R | N | D)
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.background.copy(alpha = 0.75f),
                    border = BorderStroke(1.dp, outline.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val activeIdx = when {
                        state.drivingMotionLock -> 3
                        state.bluetoothStatus.isCarModeActive -> 2
                        state.preferences.alwaysReadyEnabled && state.voiceStatus.isWakeWordLoopActive -> 1
                        else -> 0
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val pills = listOf(
                            "Siap" to onOpenVoice,
                            "Monyet" to onOpenVoice,
                            "Car" to onOpenCarMode,
                            "Kunci" to onToggleDrivingMotionLock
                        )
                        pills.forEachIndexed { idx, (label, action) ->
                            val isSelected = idx == activeIdx
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.onBackground else Color.Transparent,
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable(onClick = action)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(vertical = if (denseHeight) 3.dp else 5.dp)
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroModeChip(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    primary: Color,
    secondary: Color,
    surfaceElevated: Color,
    outline: Color,
    denseHeight: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) Color.Transparent else surfaceElevated.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, if (selected) primary else outline.copy(alpha = 0.65f)),
        modifier = modifier
            .height(if (denseHeight) 40.dp else 54.dp)
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (selected) {
                        Modifier.background(Brush.verticalGradient(colors = listOf(primary, secondary)))
                    } else {
                        Modifier
                    }
                )
                .padding(horizontal = 4.dp, vertical = if (denseHeight) 3.dp else 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(if (denseHeight) 1.dp else 3.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(if (denseHeight) 14.dp else 17.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun TelemetryStatRow(
    label: String,
    value: String,
    valueColor: Color,
    compact: Boolean = false
) {
    Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
        Text(
            text = value,
            style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (!compact) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun CarCockpitSilhouetteCanvas(
    primary: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Ambient violet radial floor reflection
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(primary.copy(alpha = 0.45f), Color.Transparent),
                center = Offset(w * 0.5f, h * 0.78f),
                radius = w * 0.42f
            ),
            topLeft = Offset(w * 0.1f, h * 0.55f),
            size = Size(w * 0.8f, h * 0.36f)
        )

        // Sleek aerodynamic EV sedan body silhouette
        val bodyPath = Path().apply {
            moveTo(w * 0.14f, h * 0.68f)
            quadraticTo(w * 0.14f, h * 0.48f, w * 0.30f, h * 0.44f)
            quadraticTo(w * 0.45f, h * 0.18f, w * 0.65f, h * 0.22f)
            quadraticTo(w * 0.78f, h * 0.26f, w * 0.86f, h * 0.46f)
            quadraticTo(w * 0.90f, h * 0.58f, w * 0.86f, h * 0.68f)
            close()
        }
        drawPath(
            path = bodyPath,
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFFF8FAFC), Color(0xFFCBD5E1), Color(0xFF64748B))
            )
        )

        // Tinted panoramic glass roof & side windows
        val glassPath = Path().apply {
            moveTo(w * 0.33f, h * 0.42f)
            quadraticTo(w * 0.47f, h * 0.22f, w * 0.63f, h * 0.25f)
            lineTo(w * 0.74f, h * 0.42f)
            close()
        }
        drawPath(
            path = glassPath,
            color = Color(0xFF1E1B2E)
        )

        // Glowing orchid LED headlight accent
        drawRoundRect(
            color = primary,
            topLeft = Offset(w * 0.16f, h * 0.52f),
            size = Size(w * 0.07f, h * 0.05f),
            cornerRadius = CornerRadius(8f, 8f)
        )

        // Wheels
        val wheelRadius = h * 0.14f
        listOf(w * 0.29f, w * 0.72f).forEach { cx ->
            drawCircle(
                color = Color(0xFF090710),
                radius = wheelRadius,
                center = Offset(cx, h * 0.69f)
            )
            drawCircle(
                color = Color(0xFF94A3B8),
                radius = wheelRadius * 0.54f,
                center = Offset(cx, h * 0.69f),
                style = Stroke(width = 3f)
            )
        }
    }
}

@Composable
internal fun NavigationHubCard(
    navAppLabel: String,
    compactStripOnly: Boolean,
    denseHeight: Boolean = false,
    onOpenNavigation: () -> Unit,
    onStartVoiceMic: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val surface = MaterialTheme.colorScheme.surface
    val surfaceElevated = MaterialTheme.colorScheme.surfaceVariant
    val outline = MaterialTheme.colorScheme.outline

    Card(
        shape = RoundedCornerShape(if (denseHeight) 18.dp else 22.dp),
        border = BorderStroke(1.dp, outline.copy(alpha = 0.8f)),
        colors = CardDefaults.cardColors(containerColor = surface),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenNavigation)
            .testTag("navigation_hub_card")
    ) {
        if (compactStripOnly) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Brush.linearGradient(colors = listOf(primary, secondary)))
                    ) {
                        Icon(Icons.Rounded.Navigation, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                    Column {
                        Text(navAppLabel, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                        Text("Ketuk untuk membuka navigasi", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                    }
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = primary,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable(onClick = onOpenNavigation)
                        .testTag("open_navigation_button")
                ) {
                    Text(
                        text = "Buka Peta",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF12101D))
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val roadColor = Color(0xFF28233D)
                    val majorRoad = Color(0xFF362F54)

                    // Map block roads
                    drawLine(roadColor, Offset(0f, h * 0.22f), Offset(w, h * 0.36f), strokeWidth = 4f)
                    drawLine(roadColor, Offset(0f, h * 0.58f), Offset(w, h * 0.48f), strokeWidth = 5f)
                    drawLine(majorRoad, Offset(w * 0.16f, 0f), Offset(w * 0.30f, h), strokeWidth = 6f)
                    drawLine(roadColor, Offset(w * 0.62f, 0f), Offset(w * 0.80f, h), strokeWidth = 4f)
                    drawLine(majorRoad, Offset(w * 0.85f, h * 0.10f), Offset(w * 0.32f, h * 0.90f), strokeWidth = 5f)

                    // Highlighted Orchid-Purple Navigation Route
                    val routePath = Path().apply {
                        moveTo(w * 0.18f, h * 0.80f)
                        lineTo(w * 0.44f, h * 0.56f)
                        lineTo(w * 0.62f, h * 0.44f)
                        lineTo(w * 0.72f, h * 0.64f)
                        lineTo(w * 0.92f, h * 0.36f)
                    }
                    drawPath(
                        path = routePath,
                        color = primary.copy(alpha = 0.28f),
                        style = Stroke(width = 18f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                    drawPath(
                        path = routePath,
                        color = Color.White,
                        style = Stroke(width = 6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                    // Current vehicle dot with glowing violet halo
                    drawCircle(color = primary.copy(alpha = 0.35f), radius = 22f, center = Offset(w * 0.48f, h * 0.53f))
                    drawCircle(color = primary, radius = 10f, center = Offset(w * 0.48f, h * 0.53f))
                }

                // Top-left Turn-by-Turn HUD pill
                Surface(
                    shape = RoundedCornerShape(if (denseHeight) 10.dp else 14.dp),
                    color = surface.copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, primary.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(if (denseHeight) 6.dp else 10.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(
                            horizontal = if (denseHeight) 8.dp else 10.dp,
                            vertical = if (denseHeight) 4.dp else 6.dp
                        ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Navigation,
                            contentDescription = null,
                            tint = primary,
                            modifier = Modifier.size(if (denseHeight) 14.dp else 16.dp)
                        )
                        Column {
                            Text(
                                text = navAppLabel,
                                style = if (denseHeight) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1
                            )
                            if (!denseHeight) {
                                Text(
                                    text = "Navigasi Suara Siap",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                // Top-right Expand/Open Map button
                IconButton(
                    onClick = onOpenNavigation,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(38.dp)
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .background(surface.copy(alpha = 0.88f))
                        .testTag("open_navigation_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.OpenInFull,
                        contentDescription = "Buka aplikasi peta",
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(17.dp)
                    )
                }

                // Bottom floating dark overlay strip inside map (mirrors screenshot bottom bar)
                Surface(
                    shape = RoundedCornerShape(if (denseHeight) 12.dp else 16.dp),
                    color = surface.copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, outline.copy(alpha = 0.75f)),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(if (denseHeight) 6.dp else 10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = if (denseHeight) 10.dp else 12.dp, vertical = if (denseHeight) 5.dp else 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Ketuk Peta / Sebut Tujuan",
                                style = if (denseHeight) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (!denseHeight) {
                                Text(
                                    text = "\"Hey Monyet, arah ke SPBU\"",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(colors = listOf(primary, secondary)))
                                    .clickable(onClick = onStartVoiceMic)
                            ) {
                                Icon(Icons.Rounded.Mic, contentDescription = "Perintah suara peta", tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(surfaceElevated)
                                    .clickable(onClick = onOpenNavigation)
                            ) {
                                Icon(Icons.Rounded.Map, contentDescription = "Buka Maps", tint = primary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Exact 2x3 Quick Menu Bento Tile Grid matching the bottom-right 6-tile matrix in the screenshot:
 * Top Row: Cuaca | Smart DJ | Bluetooth
 * Bottom Row: Hey Monyet | Maps (glowing orchid highlight) | Aplikasi
 */
@Composable
internal fun QuickCockpitMenuGrid(
    state: CockpitUiState,
    rec: SmartDjRecommendation?,
    denseHeight: Boolean = false,
    onRefreshWeather: () -> Unit,
    onPlaySmartDj: () -> Unit,
    onOpenCarMode: () -> Unit,
    onStartVoiceMic: () -> Unit,
    onOpenNavigation: () -> Unit,
    onOpenAllApps: () -> Unit,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val surface = MaterialTheme.colorScheme.surface
    val outline = MaterialTheme.colorScheme.outline
    val gap = if (denseHeight) 6.dp else 10.dp

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(gap)
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(gap)
        ) {
            CockpitBentoMenuTile(
                icon = Icons.Rounded.WbCloudy,
                title = "Cuaca",
                subtitle = state.weather.condition.indonesianLabel,
                featuredGradient = false,
                activeAccent = null,
                primary = primary,
                secondary = secondary,
                surface = surface,
                outline = outline,
                denseHeight = denseHeight,
                onClick = onRefreshWeather,
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
            CockpitBentoMenuTile(
                icon = Icons.Rounded.AutoAwesome,
                title = "Smart DJ",
                subtitle = rec?.recommendedGenre ?: "Auto",
                featuredGradient = false,
                activeAccent = if (state.preferences.autoMusicEnabled) primary else null,
                primary = primary,
                secondary = secondary,
                surface = surface,
                outline = outline,
                denseHeight = denseHeight,
                onClick = onPlaySmartDj,
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
            CockpitBentoMenuTile(
                icon = if (state.bluetoothStatus.isCarModeActive) Icons.Rounded.BluetoothConnected else Icons.Rounded.Bluetooth,
                title = "Bluetooth",
                subtitle = if (state.bluetoothStatus.isCarModeActive) "Car ON" else "Standby",
                featuredGradient = false,
                activeAccent = if (state.bluetoothStatus.isCarModeActive) EmeraldSafe else null,
                primary = primary,
                secondary = secondary,
                surface = surface,
                outline = outline,
                denseHeight = denseHeight,
                onClick = onOpenCarMode,
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
        }
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(gap)
        ) {
            CockpitBentoMenuTile(
                icon = if (state.preferences.alwaysReadyEnabled && state.voiceStatus.isWakeWordLoopActive) Icons.Rounded.Hearing else Icons.Rounded.Mic,
                title = "Hey Monyet",
                subtitle = if (state.preferences.alwaysReadyEnabled) "Siaga" else "Bicara",
                featuredGradient = false,
                activeAccent = if (state.preferences.alwaysReadyEnabled) EmeraldSafe else null,
                primary = primary,
                secondary = secondary,
                surface = surface,
                outline = outline,
                denseHeight = denseHeight,
                onClick = onStartVoiceMic,
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
            CockpitBentoMenuTile(
                icon = Icons.Rounded.Map,
                title = "Maps",
                subtitle = state.preferences.defaultNavigationLabel,
                featuredGradient = true,
                activeAccent = primary,
                primary = primary,
                secondary = secondary,
                surface = surface,
                outline = outline,
                denseHeight = denseHeight,
                onClick = onOpenNavigation,
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
            CockpitBentoMenuTile(
                icon = Icons.Rounded.Tune,
                title = "Otomasi",
                subtitle = state.smartDashboard.activeMode.displayName,
                featuredGradient = false,
                activeAccent = primary,
                primary = primary,
                secondary = secondary,
                surface = surface,
                outline = outline,
                denseHeight = denseHeight,
                onClick = onOpenAllApps,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("open_app_manager_button")
            )
        }
    }
}

@Composable
private fun CockpitBentoMenuTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    featuredGradient: Boolean,
    activeAccent: Color?,
    primary: Color,
    secondary: Color,
    surface: Color,
    outline: Color,
    denseHeight: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(if (denseHeight) 14.dp else 18.dp),
        color = if (featuredGradient) Color.Transparent else surface,
        border = BorderStroke(
            width = 1.dp,
            color = when {
                featuredGradient -> primary
                activeAccent != null -> activeAccent.copy(alpha = 0.65f)
                else -> outline.copy(alpha = 0.8f)
            }
        ),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (featuredGradient) {
                        Modifier.background(Brush.verticalGradient(colors = listOf(primary, secondary)))
                    } else {
                        Modifier
                    }
                )
                .padding(horizontal = 4.dp, vertical = if (denseHeight) 4.dp else 8.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = when {
                        featuredGradient -> Color.White
                        activeAccent != null -> activeAccent
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(if (denseHeight) 18.dp else 22.dp)
                )
                Spacer(Modifier.height(if (denseHeight) 2.dp else 4.dp))
                Text(
                    text = title,
                    style = if (denseHeight) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = if (featuredGradient) Color.White else MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!denseHeight) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (featuredGradient) Color.White.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

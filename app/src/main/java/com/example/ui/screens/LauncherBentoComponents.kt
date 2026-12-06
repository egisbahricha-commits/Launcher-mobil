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
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Hotel
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.LocalParking
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Mosque
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.AirlineSeatReclineExtra
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.TurnRight
import androidx.compose.material.icons.rounded.WbCloudy
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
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
import com.example.automation.SmartCarMode
import com.example.engine.MoodCategory
import com.example.engine.SmartDjRecommendation
import com.example.engine.WeatherCondition
import com.example.ui.CockpitUiState
import com.example.ui.theme.CockpitThemeMode
import com.example.ui.theme.EmeraldSafe
import com.example.ui.theme.RoseAlert
import com.example.voice.AssistantInteractionState

/**
 * Minimal automotive top status strip inspired by the reference UI:
 * Left: DRIVE AI brand + active SmartCarMode badge + AI status
 * Right: Network, Bluetooth, Battery %, Theme cycle & Live Clock
 */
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
    val borderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
    val isParking = state.smartDashboard.activeMode == SmartCarMode.PARKING_MODE

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = if (denseHeight) 2.dp else 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // Left: Brand + Active Smart Mode + Quick Parking + AI toggle
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onNavigateCarMode)
                    .padding(horizontal = 4.dp, vertical = 2.dp)
                    .testTag("dashboard_car_mode_badge")
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_monyet_avatar),
                    contentDescription = stringResource(id = R.string.cd_monyet_avatar),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(if (denseHeight) 22.dp else 26.dp)
                        .clip(CircleShape)
                        .border(1.5.dp, if (state.bluetoothStatus.isCarModeActive) EmeraldSafe else primary, CircleShape)
                )
                Text(
                    text = "DRIVE AI.",
                    style = if (isCompact || denseHeight) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1
                )
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.78f),
                border = BorderStroke(1.dp, borderColor),
                modifier = Modifier
                    .clickable(onClick = onNavigateAutomation)
                    .testTag("hud_smart_mode_chip")
            ) {
                Text(
                    text = state.smartDashboard.activeMode.displayName,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = primary,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }

            if (!isCompact) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isParking) EmeraldSafe.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, if (isParking) EmeraldSafe else borderColor),
                    modifier = Modifier
                        .clickable(onClick = onToggleParkingMode)
                        .testTag("hud_parking_mode_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocalParking,
                            contentDescription = "Parking Mode",
                            tint = if (isParking) EmeraldSafe else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = if (isParking) "Parkir ON" else "Parkir",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Right: Connectivity, BT, AI switch, Theme, Battery %, Live Clock
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (!isCompact) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, borderColor),
                    modifier = Modifier
                        .clickable(onClick = onCycleTheme)
                        .testTag("theme_cycle_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Palette,
                            contentDescription = "Ganti tema kokpit",
                            tint = primary,
                            modifier = Modifier.size(13.dp)
                        )
                        if (!denseHeight) {
                            Text(
                                text = activeTheme.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(
                        if (state.preferences.aiEnabled) primary.copy(alpha = 0.16f) else RoseAlert.copy(alpha = 0.18f)
                    )
                    .clickable(onClick = onToggleAiEnabled)
                    .testTag("ai_kill_switch_button")
            ) {
                Icon(
                    imageVector = if (state.preferences.aiEnabled) Icons.Rounded.NotificationsActive else Icons.Rounded.MicOff,
                    contentDescription = if (state.preferences.aiEnabled) "AI Aktif" else "AI Nonaktif",
                    tint = if (state.preferences.aiEnabled) primary else RoseAlert,
                    modifier = Modifier.size(15.dp)
                )
            }

            Icon(
                imageVector = if (state.networkStatus.isConnected) Icons.Rounded.Wifi else Icons.Rounded.WifiOff,
                contentDescription = state.networkStatus.indonesianLabel,
                tint = if (state.networkStatus.isConnected) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(15.dp)
            )

            Icon(
                imageVector = if (state.bluetoothStatus.isCarModeActive) Icons.Rounded.BluetoothConnected else Icons.Rounded.Bluetooth,
                contentDescription = if (state.bluetoothStatus.isCarModeActive) "Bluetooth Terhubung" else "Bluetooth Siaga",
                tint = if (state.bluetoothStatus.isCarModeActive) EmeraldSafe else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(15.dp)
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Icon(
                    imageVector = if (state.isBatteryCharging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.Bolt,
                    contentDescription = "Baterai ${state.batteryPercent}%",
                    tint = EmeraldSafe,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "${state.batteryPercent}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }

            Text(
                text = state.currentTimeText,
                style = if (denseHeight) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1
            )
        }
    }
}

/**
 * Top-Left Music Player Card matching the sleek horizontal card in the reference UI,
 * styled in the existing Violet Obsidian / theme colors.
 */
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
        shape = RoundedCornerShape(if (denseHeight) 16.dp else 20.dp),
        border = BorderStroke(1.dp, if (media.isPlaying) primary.copy(alpha = 0.65f) else outline.copy(alpha = 0.78f)),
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
                            primary.copy(alpha = if (media.isPlaying) 0.14f else 0.06f),
                            surface
                        )
                    )
                )
                .padding(horizontal = if (denseHeight) 10.dp else 14.dp, vertical = if (denseHeight) 8.dp else 12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                val artSize = when {
                    compactInline -> 42.dp
                    denseHeight -> 40.dp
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
                            .border(1.dp, primary.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                    )
                } else {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(artSize)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(primary.copy(alpha = 0.28f), secondary.copy(alpha = 0.22f))
                                )
                            )
                            .border(1.dp, primary.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = primary,
                            modifier = Modifier.size(if (denseHeight) 20.dp else 24.dp)
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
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
                LinearProgressIndicator(
                    progress = { if (media.isPlaying) 0.58f else 0.18f },
                    color = primary,
                    trackColor = surfaceElevated,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                )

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
        horizontalArrangement = if (compact) Arrangement.spacedBy(6.dp) else Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onPrevTrack,
            modifier = Modifier
                .size(if (compact) 38.dp else 42.dp)
                .minimumInteractiveComponentSize()
                .clip(CircleShape)
                .background(surfaceElevated)
                .testTag("mini_prev_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.SkipPrevious,
                contentDescription = stringResource(R.string.cd_prev_track),
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(19.dp)
            )
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(if (compact) 42.dp else 46.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(colors = listOf(primary, secondary)))
                .clickable(onClick = onPlayPause)
                .testTag("mini_play_pause_button")
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = stringResource(R.string.cd_play_pause),
                tint = Color.White,
                modifier = Modifier.size(if (compact) 22.dp else 24.dp)
            )
        }
        IconButton(
            onClick = onNextTrack,
            modifier = Modifier
                .size(if (compact) 38.dp else 42.dp)
                .minimumInteractiveComponentSize()
                .clip(CircleShape)
                .background(surfaceElevated)
                .testTag("mini_next_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.SkipNext,
                contentDescription = stringResource(R.string.cd_next_track),
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

/**
 * Exact 3x3 Quick POI & Vehicle Tile Grid matching the bottom-left matrix in the reference UI:
 * Row 1: SPBU | Restoran | Masjid
 * Row 2: Kopi | Hotel | Parkir (Parking Mode Toggle)
 * Row 3: Belanja | Rest Area | Bengkel
 */
@Composable
internal fun QuickPoiTileGrid(
    isParkingMode: Boolean,
    denseHeight: Boolean = false,
    onLaunchPoiNavigation: (String) -> Unit,
    onToggleParkingMode: () -> Unit,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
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
            PoiMatrixTile(
                icon = Icons.Rounded.LocalGasStation,
                label = "SPBU",
                activeAccent = null,
                surface = surface,
                outline = outline,
                denseHeight = denseHeight,
                onClick = { onLaunchPoiNavigation("SPBU terdekat") },
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
            PoiMatrixTile(
                icon = Icons.Rounded.Restaurant,
                label = "Restoran",
                activeAccent = null,
                surface = surface,
                outline = outline,
                denseHeight = denseHeight,
                onClick = { onLaunchPoiNavigation("Restoran terdekat") },
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
            PoiMatrixTile(
                icon = Icons.Rounded.Mosque,
                label = "Masjid",
                activeAccent = null,
                surface = surface,
                outline = outline,
                denseHeight = denseHeight,
                onClick = { onLaunchPoiNavigation("Masjid terdekat") },
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
        }
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(gap)
        ) {
            PoiMatrixTile(
                icon = Icons.Rounded.Coffee,
                label = "Kopi",
                activeAccent = null,
                surface = surface,
                outline = outline,
                denseHeight = denseHeight,
                onClick = { onLaunchPoiNavigation("Kedai kopi terdekat") },
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
            PoiMatrixTile(
                icon = Icons.Rounded.Hotel,
                label = "Hotel",
                activeAccent = null,
                surface = surface,
                outline = outline,
                denseHeight = denseHeight,
                onClick = { onLaunchPoiNavigation("Hotel terdekat") },
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
            PoiMatrixTile(
                icon = Icons.Rounded.LocalParking,
                label = if (isParkingMode) "Parkir ON" else "Parkir",
                activeAccent = if (isParkingMode) EmeraldSafe else primary.copy(alpha = 0.85f),
                isHighlighted = isParkingMode,
                surface = surface,
                outline = outline,
                denseHeight = denseHeight,
                onClick = onToggleParkingMode,
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
        }
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(gap)
        ) {
            PoiMatrixTile(
                icon = Icons.Rounded.ShoppingCart,
                label = "Belanja",
                activeAccent = null,
                surface = surface,
                outline = outline,
                denseHeight = denseHeight,
                onClick = { onLaunchPoiNavigation("Minimarket terdekat") },
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
            PoiMatrixTile(
                icon = Icons.Rounded.AirlineSeatReclineExtra,
                label = "Rest Area",
                activeAccent = null,
                surface = surface,
                outline = outline,
                denseHeight = denseHeight,
                onClick = { onLaunchPoiNavigation("Rest area terdekat") },
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
            PoiMatrixTile(
                icon = Icons.Rounded.Build,
                label = "Bengkel",
                activeAccent = null,
                surface = surface,
                outline = outline,
                denseHeight = denseHeight,
                onClick = { onLaunchPoiNavigation("Bengkel mobil terdekat") },
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
        }
    }
}

@Composable
private fun PoiMatrixTile(
    icon: ImageVector,
    label: String,
    activeAccent: Color?,
    isHighlighted: Boolean = false,
    surface: Color,
    outline: Color,
    denseHeight: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(if (denseHeight) 14.dp else 18.dp),
        color = if (isHighlighted && activeAccent != null) activeAccent.copy(alpha = 0.16f) else surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (isHighlighted && activeAccent != null) activeAccent else outline.copy(alpha = 0.78f)
        ),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp, vertical = if (denseHeight) 4.dp else 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = activeAccent ?: MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.size(if (denseHeight) 20.dp else 24.dp)
            )
            Spacer(Modifier.height(if (denseHeight) 3.dp else 6.dp))
            Text(
                text = label,
                style = if (denseHeight) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                color = if (isHighlighted && activeAccent != null) activeAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Center Tall Navigation Map Card matching the middle column of the reference screenshot,
 * retaining the existing Violet Obsidian / theme color palette.
 */
@Composable
internal fun NavigationHubCard(
    state: CockpitUiState,
    navAppLabel: String,
    compactStripOnly: Boolean,
    denseHeight: Boolean = false,
    onOpenNavigation: () -> Unit,
    onOpenNavigationCenter: () -> Unit = onOpenNavigation,
    onRefreshWeather: () -> Unit = {},
    onStartVoiceMic: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val surface = MaterialTheme.colorScheme.surface
    val surfaceElevated = MaterialTheme.colorScheme.surfaceVariant
    val outline = MaterialTheme.colorScheme.outline

    val weatherIcon = when (state.weather.condition) {
        WeatherCondition.CLEAR -> Icons.Rounded.WbSunny
        WeatherCondition.RAINY -> Icons.Rounded.WaterDrop
        else -> Icons.Rounded.WbCloudy
    }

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
                        Text(
                            text = state.activeJourney?.destinationName?.takeIf { it.isNotBlank() } ?: "Ketuk untuk membuka navigasi",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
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
                    .background(MaterialTheme.colorScheme.background)
            ) {
                // Dark Violet Obsidian Stylized Navigation Map Canvas
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val roadColor = surfaceElevated.copy(alpha = 0.72f)
                    val majorRoad = outline.copy(alpha = 0.75f)

                    // Background street grid
                    drawLine(roadColor, Offset(0f, h * 0.28f), Offset(w, h * 0.38f), strokeWidth = 5f)
                    drawLine(roadColor, Offset(0f, h * 0.56f), Offset(w, h * 0.49f), strokeWidth = 6f)
                    drawLine(roadColor, Offset(0f, h * 0.76f), Offset(w, h * 0.69f), strokeWidth = 5f)
                    drawLine(majorRoad, Offset(w * 0.14f, h * 0.12f), Offset(w * 0.34f, h), strokeWidth = 7f)
                    drawLine(roadColor, Offset(w * 0.66f, h * 0.14f), Offset(w * 0.88f, h * 0.92f), strokeWidth = 5f)
                    drawLine(majorRoad, Offset(w * 0.88f, h * 0.26f), Offset(w * 0.20f, h * 0.92f), strokeWidth = 6f)

                    // Highlighted Primary Route Path (Violet / Theme Accent)
                    val routePath = Path().apply {
                        moveTo(w * 0.48f, h * 0.74f)
                        lineTo(w * 0.50f, h * 0.57f)
                        lineTo(w * 0.58f, h * 0.49f)
                        lineTo(w * 0.54f, h * 0.44f)
                        lineTo(w * 0.96f, h * 0.38f)
                    }
                    drawPath(
                        path = routePath,
                        color = primary.copy(alpha = 0.34f),
                        style = Stroke(width = 22f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                    drawPath(
                        path = routePath,
                        brush = Brush.linearGradient(colors = listOf(primary, tertiary)),
                        style = Stroke(width = 8f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )

                    // Vehicle Location Puck
                    val puckCenter = Offset(w * 0.49f, h * 0.72f)
                    drawCircle(color = primary.copy(alpha = 0.30f), radius = 34f, center = puckCenter)
                    drawCircle(color = primary, radius = 18f, center = puckCenter)
                    val arrowPath = Path().apply {
                        moveTo(puckCenter.x, puckCenter.y - 10f)
                        lineTo(puckCenter.x + 8f, puckCenter.y + 7f)
                        lineTo(puckCenter.x, puckCenter.y + 3f)
                        lineTo(puckCenter.x - 8f, puckCenter.y + 7f)
                        close()
                    }
                    drawPath(path = arrowPath, color = Color.White)
                }

                // Top Header + Turn-by-Turn Guidance Card (mirrors top section of center card)
                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(surface, surface.copy(alpha = 0.94f), Color.Transparent)
                            )
                        )
                        .padding(horizontal = if (denseHeight) 10.dp else 14.dp, vertical = if (denseHeight) 8.dp else 12.dp),
                    verticalArrangement = Arrangement.spacedBy(if (denseHeight) 4.dp else 8.dp)
                ) {
                    Text(
                        text = state.activeJourney?.destinationName?.takeIf { it.isNotBlank() }
                            ?: "Menuju ${state.weather.locationName} • $navAppLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(if (denseHeight) 32.dp else 38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(primary.copy(alpha = 0.16f))
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ArrowUpward,
                                contentDescription = null,
                                tint = primary,
                                modifier = Modifier.size(if (denseHeight) 18.dp else 22.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = state.activeJourney?.title ?: navAppLabel,
                                style = if (denseHeight) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (state.activeJourney != null) {
                                    "${state.activeJourneyDurationFormatted} • Perjalanan Aktif"
                                } else {
                                    "Ketuk untuk buka peta navigasi"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Suara",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Icon(
                            imageVector = Icons.Rounded.TurnRight,
                            contentDescription = null,
                            tint = primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "\"Hey Monyet, buka Maps\"",
                            style = MaterialTheme.typography.labelSmall,
                            color = primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Floating Left Weather / Speed-Style Telemetry Badge
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = surface.copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, outline.copy(alpha = 0.85f)),
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 10.dp, bottom = 12.dp)
                        .minimumInteractiveComponentSize()
                        .clickable(onClick = onRefreshWeather)
                        .testTag("weather_refresh_pill")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Icon(
                            imageVector = weatherIcon,
                            contentDescription = "Perbarui cuaca",
                            tint = primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = state.weather.temperatureCelsius?.let { "${it.toInt()}°" } ?: "--°",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1
                        )
                        Text(
                            text = state.weather.condition.indonesianLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }

                // Bottom Overlay Strip inside Map (Trip info + Mic + Open Map)
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, surface.copy(alpha = 0.92f), surface)
                            )
                        )
                        .padding(horizontal = if (denseHeight) 10.dp else 14.dp, vertical = if (denseHeight) 8.dp else 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable(onClick = onOpenNavigationCenter)
                    ) {
                        Text(
                            text = if (state.activeJourney != null) state.activeJourneyDurationFormatted else navAppLabel,
                            style = if (denseHeight) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1
                        )
                        Text(
                            text = "${state.weather.locationName} • ${state.smartDashboard.activeMode.displayName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IconButton(
                            onClick = onStartVoiceMic,
                            modifier = Modifier
                                .size(38.dp)
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .background(surfaceElevated)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Mic,
                                contentDescription = "Perintah suara navigasi",
                                tint = primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = onOpenNavigation,
                            modifier = Modifier
                                .size(38.dp)
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .background(Brush.linearGradient(colors = listOf(primary, secondary)))
                                .testTag("open_navigation_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.OpenInFull,
                                contentDescription = "Buka aplikasi peta",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Right Tall Car & Smart Drive Showcase Card matching the right column of the reference screenshot:
 * - Top bar: Device/Vehicle Name | P R N D S selector
 * - Center Hero Mode Title & Subtitle
 * - Sleek 3/4 Car visual with floating interactive action pills ("Auto DJ", "Car Mode", "Smart DJ")
 * - Bottom 3 utility icons (Mood, Battery %, Theme) + 3 pager dots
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
    onToggleAutoMusic: () -> Unit = {},
    onToggleParkingMode: () -> Unit = {},
    onCycleTheme: () -> Unit = {},
    onToggleDrivingMotionLock: () -> Unit,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val surface = MaterialTheme.colorScheme.surface
    val surfaceElevated = MaterialTheme.colorScheme.surfaceVariant
    val outline = MaterialTheme.colorScheme.outline

    val activeMode = state.smartDashboard.activeMode
    val isParking = activeMode == SmartCarMode.PARKING_MODE
    val activeMood = state.preferences.selectedMoodOverride
    val moodOrder = listOf(MoodCategory.RELAXING, MoodCategory.ENERGETIC, MoodCategory.FOCUS)
    val currentMoodIdx = moodOrder.indexOfFirst { it.id == activeMood }.coerceAtLeast(0)

    Card(
        shape = RoundedCornerShape(if (denseHeight) 18.dp else 22.dp),
        border = BorderStroke(1.dp, outline.copy(alpha = 0.8f)),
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
                            primary.copy(alpha = 0.16f),
                            surface
                        )
                    )
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = if (denseHeight) 10.dp else 14.dp, vertical = if (denseHeight) 8.dp else 12.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Top Header: Vehicle Name | P R N D S indicator
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (state.bluetoothStatus.isCarModeActive) {
                            state.bluetoothStatus.connectedDeviceName ?: "Car Connected"
                        } else {
                            "MONYET DRIVE"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        val activeGear = when {
                            isParking -> "P"
                            state.drivingMotionLock -> "S"
                            state.bluetoothStatus.isCarModeActive -> "D"
                            else -> "D"
                        }
                        listOf("P", "R", "N", "D", "S").forEach { gear ->
                            val selected = gear == activeGear
                            Text(
                                text = gear,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier.clickable {
                                    when (gear) {
                                        "P" -> onToggleParkingMode()
                                        "S" -> onToggleDrivingMotionLock()
                                        else -> onOpenCarMode()
                                    }
                                }
                            )
                        }
                    }
                }

                // Hero Title ("Drive" / Active Smart Car Mode + status subtitle)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = if (isParking) "Parkir" else activeMode.displayName,
                        style = if (denseHeight || compactMode) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1
                    )
                    Text(
                        text = if (state.bluetoothStatus.isCarModeActive) {
                            "Car Terhubung • ${rec?.recommendedGenre ?: "Smart DJ"}"
                        } else {
                            "Smart DJ • ${rec?.recommendedGenre ?: "Siap Berkendara"}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Hero Car Visual with Floating Interactive Pills ("Auto DJ", "Car Mode", "Smart DJ")
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(vertical = if (denseHeight) 2.dp else 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CarCockpitShowcaseCanvas(
                        primary = primary,
                        secondary = secondary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight()
                    )

                    // Top-left floating pill: Auto DJ toggle
                    FloatingCarPill(
                        label = if (state.preferences.autoMusicEnabled) "Auto DJ" else "Manual",
                        active = state.preferences.autoMusicEnabled,
                        accent = primary,
                        surfaceElevated = surfaceElevated,
                        onClick = onToggleAutoMusic,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(start = 6.dp, top = 4.dp)
                    )

                    // Mid-left floating pill: Car Mode / BT
                    FloatingCarPill(
                        label = if (state.bluetoothStatus.isCarModeActive) "Car ON" else "Car Mode",
                        active = state.bluetoothStatus.isCarModeActive,
                        accent = EmeraldSafe,
                        surfaceElevated = surfaceElevated,
                        onClick = onOpenCarMode,
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(start = 4.dp, top = 12.dp)
                    )

                    // Bottom-right floating pill: Play Smart DJ
                    FloatingCarPill(
                        label = "Smart DJ",
                        active = true,
                        accent = primary,
                        surfaceElevated = surfaceElevated,
                        onClick = onPlayRecommended,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 6.dp, bottom = 6.dp)
                            .testTag("smart_dj_play_button")
                    )
                }

                // Bottom 3 Minimal Icons (Mood / Telemetry / Theme) + 3 Pager Dots
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(if (denseHeight) 4.dp else 8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                val nextMood = moodOrder[(currentMoodIdx + 1) % moodOrder.size]
                                onSelectMood(nextMood)
                            },
                            modifier = Modifier
                                .size(38.dp)
                                .minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Speed,
                                contentDescription = "Ganti mood Smart DJ",
                                tint = if (activeMood != null) primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(
                            onClick = onOpenCarMode,
                            modifier = Modifier
                                .size(38.dp)
                                .minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = if (state.isBatteryCharging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.Bolt,
                                contentDescription = "Status daya & mode kendaraan",
                                tint = EmeraldSafe,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(
                            onClick = onCycleTheme,
                            modifier = Modifier
                                .size(38.dp)
                                .minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = "Ganti tema kokpit",
                                tint = primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        moodOrder.forEachIndexed { idx, mood ->
                            val isDotActive = if (activeMood == null) idx == 0 else idx == currentMoodIdx
                            Box(
                                modifier = Modifier
                                    .size(if (isDotActive) 7.dp else 5.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isDotActive) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                    )
                                    .clickable { onSelectMood(mood) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FloatingCarPill(
    label: String,
    active: Boolean,
    accent: Color,
    surfaceElevated: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (active) accent.copy(alpha = 0.24f) else surfaceElevated.copy(alpha = 0.90f),
        border = BorderStroke(1.dp, if (active) accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = if (active) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun CarCockpitShowcaseCanvas(
    primary: Color,
    secondary: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Soft floor ambient glow matching current theme color
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(primary.copy(alpha = 0.36f), Color.Transparent),
                center = Offset(w * 0.50f, h * 0.72f),
                radius = w * 0.44f
            ),
            topLeft = Offset(w * 0.08f, h * 0.48f),
            size = Size(w * 0.84f, h * 0.40f)
        )

        // Contact shadow beneath tires
        drawOval(
            color = Color.Black.copy(alpha = 0.55f),
            topLeft = Offset(w * 0.14f, h * 0.66f),
            size = Size(w * 0.72f, h * 0.15f)
        )

        // 3/4 Perspective Fastback Sedan Body
        val bodyPath = Path().apply {
            moveTo(w * 0.13f, h * 0.64f)
            quadraticTo(w * 0.12f, h * 0.49f, w * 0.28f, h * 0.44f)
            quadraticTo(w * 0.44f, h * 0.20f, w * 0.66f, h * 0.23f)
            quadraticTo(w * 0.80f, h * 0.26f, w * 0.88f, h * 0.46f)
            quadraticTo(w * 0.91f, h * 0.58f, w * 0.85f, h * 0.65f)
            close()
        }
        drawPath(
            path = bodyPath,
            brush = Brush.linearGradient(
                colors = listOf(
                    Color(0xFFE2E8F0),
                    Color(0xFF94A3B8),
                    Color(0xFF475569)
                ),
                start = Offset(w * 0.2f, h * 0.2f),
                end = Offset(w * 0.8f, h * 0.7f)
            )
        )

        // Hood crease & shoulder highlight
        drawLine(
            color = Color.White.copy(alpha = 0.45f),
            start = Offset(w * 0.22f, h * 0.49f),
            end = Offset(w * 0.78f, h * 0.46f),
            strokeWidth = 2.5f
        )

        // Panoramic glass cabin & windshield
        val cabinGlass = Path().apply {
            moveTo(w * 0.30f, h * 0.43f)
            quadraticTo(w * 0.46f, h * 0.23f, w * 0.66f, h * 0.26f)
            lineTo(w * 0.76f, h * 0.42f)
            quadraticTo(w * 0.52f, h * 0.44f, w * 0.30f, h * 0.43f)
            close()
        }
        drawPath(
            path = cabinGlass,
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFF0F172A), Color(0xFF1E1B2E))
            )
        )

        // Headlight LED signature in theme primary color
        drawRoundRect(
            brush = Brush.horizontalGradient(colors = listOf(Color.White, primary)),
            topLeft = Offset(w * 0.16f, h * 0.51f),
            size = Size(w * 0.10f, h * 0.045f),
            cornerRadius = CornerRadius(10f, 10f)
        )
        drawRoundRect(
            color = secondary.copy(alpha = 0.85f),
            topLeft = Offset(w * 0.80f, h * 0.49f),
            size = Size(w * 0.06f, h * 0.04f),
            cornerRadius = CornerRadius(8f, 8f)
        )

        // Wheels & alloy rims
        val wheelRadius = (h * 0.125f).coerceAtMost(w * 0.095f)
        listOf(w * 0.30f, w * 0.73f).forEach { cx ->
            val cy = h * 0.66f
            drawCircle(color = Color(0xFF090710), radius = wheelRadius, center = Offset(cx, cy))
            drawCircle(
                color = Color(0xFFCBD5E1),
                radius = wheelRadius * 0.62f,
                center = Offset(cx, cy),
                style = Stroke(width = 3f)
            )
            drawCircle(color = primary.copy(alpha = 0.7f), radius = wheelRadius * 0.22f, center = Offset(cx, cy))
        }
    }
}

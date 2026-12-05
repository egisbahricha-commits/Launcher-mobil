package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.CockpitUiState
import com.example.ui.theme.AmberDrive
import com.example.ui.theme.CockpitBg
import com.example.ui.theme.CockpitCardBorder
import com.example.ui.theme.CockpitSurface
import com.example.ui.theme.CockpitSurfaceElevated
import com.example.ui.theme.EmeraldSafe
import com.example.ui.theme.RoseAlert

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.icons.rounded.LocalParking
import androidx.compose.material3.FilterChip
import com.example.automation.SmartCarMode

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CarModeScreen(
    state: CockpitUiState,
    onRequestBluetoothPermission: () -> Unit,
    onActivateCarMode: () -> Unit,
    onExitCarMode: () -> Unit,
    onToggleRegisteredDevice: (String) -> Unit,
    onToggleDrivingMotionLock: (Boolean) -> Unit,
    onSelectDrivingMode: (SmartCarMode) -> Unit = {},
    onToggleParkingMode: () -> Unit = {},
    onPlayRecommended: () -> Unit,
    onPlayPause: () -> Unit,
    onNextTrack: () -> Unit,
    onPrevTrack: () -> Unit,
    onStartVoiceMic: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bt = state.bluetoothStatus
    val rec = state.recommendation

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(
                    1.5.dp,
                    if (bt.isCarModeActive) EmeraldSafe else AmberDrive
                ),
                colors = CardDefaults.cardColors(containerColor = CockpitSurface)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (bt.isCarModeActive) Icons.Rounded.BluetoothConnected else Icons.Rounded.DirectionsCar,
                                contentDescription = null,
                                tint = if (bt.isCarModeActive) EmeraldSafe else AmberDrive,
                                modifier = Modifier.size(32.dp)
                            )
                            Column {
                                Text(
                                    text = if (bt.isCarModeActive) "CAR MODE AKTIF" else "BLUETOOTH CAR MODE",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = if (bt.isCarModeActive) EmeraldSafe else MaterialTheme.colorScheme.onBackground
                                )
                                Text(
                                    text = bt.connectedDeviceName ?: "Menunggu koneksi Bluetooth mobil",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = onToggleParkingMode,
                                modifier = Modifier.testTag("car_parking_mode_button")
                            ) {
                                Icon(Icons.Rounded.LocalParking, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (state.smartDashboard.activeMode == SmartCarMode.PARKING_MODE) "Keluar Parkir" else "Parking Mode")
                            }
                            if (bt.isCarModeActive) {
                                OutlinedButton(
                                    onClick = onExitCarMode,
                                    modifier = Modifier.testTag("exit_car_mode_button")
                                ) {
                                    Text("Keluar")
                                }
                            } else {
                                Button(
                                    onClick = onActivateCarMode,
                                    colors = ButtonDefaults.buttonColors(containerColor = AmberDrive, contentColor = CockpitBg),
                                    modifier = Modifier.testTag("activate_car_mode_button")
                                ) {
                                    Text("Jalankan Car Mode")
                                }
                            }
                        }
                    }

                    // Quick Smart Car Mode selector (large touch targets for driver)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SmartCarMode.entries.forEach { mode ->
                            FilterChip(
                                selected = state.smartDashboard.activeMode == mode,
                                onClick = { onSelectDrivingMode(mode) },
                                label = { Text(mode.displayName) },
                                modifier = Modifier.testTag("car_mode_pill_${mode.id.lowercase()}")
                            )
                        }
                    }

                    // Large distraction-minimized driving controls
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = CockpitSurfaceElevated,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = state.mediaSnapshot.trackTitle ?: "${rec?.recommendedGenre ?: "Smart DJ"} (${rec?.selectedMood?.indonesianLabel ?: "-"})",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = state.mediaSnapshot.artist ?: rec?.explanation.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = onPrevTrack,
                                    modifier = Modifier.size(68.dp).clip(CircleShape).background(CockpitSurface)
                                ) {
                                    Icon(Icons.Rounded.SkipPrevious, contentDescription = stringResource(R.string.cd_prev_track), modifier = Modifier.size(36.dp))
                                }
                                IconButton(
                                    onClick = onPlayPause,
                                    modifier = Modifier
                                        .size(80.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary)
                                ) {
                                    Icon(
                                        imageVector = if (state.mediaSnapshot.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = stringResource(R.string.cd_play_pause),
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(44.dp)
                                    )
                                }
                                IconButton(
                                    onClick = onNextTrack,
                                    modifier = Modifier.size(68.dp).clip(CircleShape).background(CockpitSurface)
                                ) {
                                    Icon(Icons.Rounded.SkipNext, contentDescription = stringResource(R.string.cd_next_track), modifier = Modifier.size(36.dp))
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Button(
                                    onClick = onPlayRecommended,
                                    modifier = Modifier.weight(1f).height(56.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    )
                                ) {
                                    Text("Putar Smart DJ")
                                }
                                Button(
                                    onClick = onStartVoiceMic,
                                    modifier = Modifier.weight(1f).height(56.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = AmberDrive, contentColor = CockpitBg)
                                ) {
                                    Icon(Icons.Rounded.Mic, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Hey Monyet")
                                }
                            }
                        }
                    }

                    // Driving Motion Safety Lock
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = if (state.drivingMotionLock) RoseAlert else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Column {
                                Text("Mode Keselamatan Berkendara", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Kunci akses Pengaturan kompleks saat kendaraan bergerak.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = state.drivingMotionLock,
                            onCheckedChange = onToggleDrivingMotionLock,
                            modifier = Modifier.testTag("driving_motion_lock_switch")
                        )
                    }
                }
            }
        }

        // 10-step Auto-Play Execution Log
        if (state.autoPlayPipelineLog.isNotEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, CockpitCardBorder),
                    colors = CardDefaults.cardColors(containerColor = CockpitSurface)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Log Eksekusi Automatic Music Playback",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        state.autoPlayPipelineLog.forEach { step ->
                            Text(step, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
        }

        // Bluetooth Device Registration (hidden when drivingMotionLock is active for safety)
        if (!state.drivingMotionLock) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Perangkat Bluetooth Mobil Terdaftar",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    if (!bt.hasBluetoothPermission) {
                        Button(onClick = onRequestBluetoothPermission) {
                            Icon(Icons.Rounded.Bluetooth, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Izinkan Bluetooth")
                        }
                    }
                }
            }

            if (bt.hasBluetoothPermission && bt.pairedDevices.isEmpty()) {
                item {
                    Text(
                        text = "Belum ada perangkat Bluetooth terpasang (paired) di pengaturan Android.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(bt.pairedDevices, key = { it.address }) { dev ->
                    val checked = dev.address in state.registeredCarDevices || dev.name in state.registeredCarDevices
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = CockpitSurface,
                        border = BorderStroke(
                            1.dp,
                            if (checked) MaterialTheme.colorScheme.primary else CockpitCardBorder
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clickable { onToggleRegisteredDevice(dev.address.ifBlank { dev.name }) }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { onToggleRegisteredDevice(dev.address.ifBlank { dev.name }) }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(dev.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "${dev.address}${if (dev.isCarCandidate) " • Audio Mobil" else ""}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

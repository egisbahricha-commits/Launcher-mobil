package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.automation.JourneyTripType
import com.example.data.local.V5AutomationPersistedPrefs
import com.example.ui.CockpitUiState
import com.example.ui.theme.AmberDrive
import com.example.ui.theme.CockpitBg
import com.example.ui.theme.CockpitCardBorder
import com.example.ui.theme.CockpitSurface
import com.example.ui.theme.CockpitSurfaceElevated
import com.example.ui.theme.EmeraldSafe
import com.example.ui.theme.RoseAlert

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NavigationCenterScreen(
    state: CockpitUiState,
    onSetDefaultNavApp: (packageName: String, label: String) -> Unit,
    onLaunchNavigation: (query: String?, overridePackage: String?) -> Unit,
    onAddFavoriteDestination: (label: String, query: String) -> Unit,
    onDeleteFavoriteDestination: (String) -> Unit,
    onClearDestinationHistory: () -> Unit,
    onUpdateV5Prefs: ((V5AutomationPersistedPrefs) -> V5AutomationPersistedPrefs) -> Unit,
    onStartJourney: (tripType: JourneyTripType, title: String, destination: String, notes: String) -> Unit,
    onEndJourney: () -> Unit,
    onUpdateJourneyNotes: (String) -> Unit,
    onDeleteJourney: (Long) -> Unit,
    onClearJourneyHistory: () -> Unit,
    onStartVoiceMic: () -> Unit,
    modifier: Modifier = Modifier
) {
    var searchDestination by remember { mutableStateOf("") }
    var selectedTripType by remember { mutableStateOf(JourneyTripType.SHORT_TRIP) }
    var newJourneyTitle by remember { mutableStateOf("") }
    var activeNotesDraft by remember(state.activeJourney?.id) {
        mutableStateOf(state.activeJourney?.notes.orEmpty())
    }
    var showAddFavDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Navigation & Journey Center",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Peluncur Peta Resmi • Tujuan Favorit • Pencatat Perjalanan",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = onStartVoiceMic,
                    colors = ButtonDefaults.buttonColors(containerColor = AmberDrive, contentColor = CockpitBg),
                    modifier = Modifier.height(50.dp)
                ) {
                    Icon(Icons.Rounded.Mic, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Sebut Tujuan")
                }
            }
        }

        // 1. Installed Navigation Apps + Large Driver Launchers
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                colors = CardDefaults.cardColors(containerColor = CockpitSurface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Navigation, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = "Aplikasi Navigasi (${state.preferences.defaultNavigationLabel})",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        state.availableNavigationApps.forEach { app ->
                            val isDefault = state.preferences.defaultNavigationPackage == app.packageName
                            Button(
                                onClick = {
                                    onSetDefaultNavApp(app.packageName, app.label)
                                    onLaunchNavigation(null, app.packageName)
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isDefault) MaterialTheme.colorScheme.primary else CockpitSurfaceElevated,
                                    contentColor = if (isDefault) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onBackground
                                ),
                                modifier = Modifier
                                    .height(54.dp)
                                    .testTag("nav_app_button_${app.label.lowercase().replace(" ", "_")}")
                            ) {
                                Icon(Icons.Rounded.Map, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = buildString {
                                        append(app.label)
                                        if (isDefault) append(" • Utama")
                                        if (!app.isInstalled) append(" (Belum terpasang)")
                                    }
                                )
                            }
                        }
                    }

                    if (!state.drivingMotionLock) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = searchDestination,
                                onValueChange = { searchDestination = it },
                                label = { Text("Cari tujuan (buka di aplikasi peta)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = {
                                    if (searchDestination.isNotBlank()) {
                                        onLaunchNavigation(searchDestination.trim(), null)
                                    }
                                },
                                modifier = Modifier.height(54.dp).testTag("launch_search_nav_button")
                            ) {
                                Text("Buka Peta")
                            }
                        }
                    }
                }
            }
        }

        // 2. Favorite Destinations
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, CockpitCardBorder),
                colors = CardDefaults.cardColors(containerColor = CockpitSurface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = EmeraldSafe)
                            Text("Pintasan Tujuan Favorit", style = MaterialTheme.typography.titleMedium)
                        }
                        if (!state.drivingMotionLock) {
                            OutlinedButton(onClick = { showAddFavDialog = true }) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Tambah")
                            }
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        state.favoriteDestinations.forEach { dest ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = CockpitSurfaceElevated,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)
                                ) {
                                    TextButton(
                                        onClick = { onLaunchNavigation(dest.queryOrAddress, null) },
                                        modifier = Modifier.testTag("fav_dest_${dest.id}")
                                    ) {
                                        Icon(Icons.Rounded.Flag, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(dest.label, fontWeight = FontWeight.SemiBold)
                                    }
                                    if (!state.drivingMotionLock) {
                                        IconButton(onClick = { onDeleteFavoriteDestination(dest.id) }) {
                                            Icon(Icons.Rounded.Delete, contentDescription = "Hapus favorit", tint = RoseAlert, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (!state.drivingMotionLock) {
                        SettingToggleRow(
                            title = "Simpan Riwayat Pencarian Tujuan",
                            subtitle = "Catat alamat tujuan navigasi secara lokal (dapat dihapus kapan saja).",
                            checked = state.v5Prefs.saveDestinationHistory,
                            tag = "toggle_save_dest_history",
                            onCheckedChange = { enabled ->
                                onUpdateV5Prefs { it.copy(saveDestinationHistory = enabled) }
                            }
                        )
                    }

                    if (state.destinationHistory.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Riwayat Tujuan Terakhir:", style = MaterialTheme.typography.labelLarge)
                            TextButton(onClick = onClearDestinationHistory) {
                                Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Hapus Riwayat")
                            }
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            state.destinationHistory.forEach { query ->
                                FilterChip(
                                    selected = false,
                                    onClick = { onLaunchNavigation(query, null) },
                                    label = { Text(query) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Journey Manager (Active Trip & Start/End Controls)
        item {
            val active = state.activeJourney
            Card(
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.5.dp, if (active != null) EmeraldSafe else CockpitCardBorder),
                colors = CardDefaults.cardColors(containerColor = CockpitSurface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(
                                imageVector = if (active != null) Icons.Rounded.Timer else Icons.Rounded.DirectionsCar,
                                contentDescription = null,
                                tint = if (active != null) EmeraldSafe else MaterialTheme.colorScheme.primary
                            )
                            Column {
                                Text(
                                    text = if (active != null) "Perjalanan Aktif: ${active.title}" else "Journey Manager",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = if (active != null) {
                                        "Durasi nyata: ${state.activeJourneyDurationFormatted} • Mode ${state.smartDashboard.activeMode.displayName}"
                                    } else {
                                        "Mulai pencatatan durasi & profil musik perjalanan"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (active != null) EmeraldSafe else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (active != null) {
                            Button(
                                onClick = onEndJourney,
                                colors = ButtonDefaults.buttonColors(containerColor = RoseAlert, contentColor = CockpitBg),
                                modifier = Modifier.height(52.dp).testTag("end_journey_button")
                            ) {
                                Icon(Icons.Rounded.Stop, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Akhiri")
                            }
                        }
                    }

                    if (active != null) {
                        active.locationCitySnapshot?.let { city ->
                            Text("Catatan lokasi awal (atas izin Anda): $city", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        }
                        if (!state.drivingMotionLock) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = activeNotesDraft,
                                    onValueChange = { activeNotesDraft = it },
                                    label = { Text("Catatan perjalanan") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedButton(onClick = { onUpdateJourneyNotes(activeNotesDraft) }) {
                                    Text("Simpan Catatan")
                                }
                            }
                        }
                    } else {
                        Text("Pilih Jenis Perjalanan & Profil Musik:", style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            JourneyTripType.entries.forEach { trip ->
                                FilterChip(
                                    selected = selectedTripType == trip,
                                    onClick = { selectedTripType = trip },
                                    label = { Text("${trip.displayName} (${trip.defaultGenre})") },
                                    modifier = Modifier.testTag("trip_type_${trip.id.lowercase()}")
                                )
                            }
                        }
                        if (!state.drivingMotionLock) {
                            OutlinedTextField(
                                value = newJourneyTitle,
                                onValueChange = { newJourneyTitle = it },
                                label = { Text("Nama perjalanan opsional (mis: Mudik Tol)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            SettingToggleRow(
                                title = "Tag Kota pada Perjalanan (Butuh Izin Lokasi)",
                                subtitle = "Opsional; hanya mencatat nama kota saat Anda mengaktifkan opsi ini.",
                                checked = state.v5Prefs.allowJourneyLocationSnapshot,
                                tag = "toggle_journey_location_tag",
                                onCheckedChange = { enabled ->
                                    onUpdateV5Prefs { it.copy(allowJourneyLocationSnapshot = enabled) }
                                }
                            )
                        }
                        Button(
                            onClick = {
                                onStartJourney(selectedTripType, newJourneyTitle, searchDestination, "")
                                newJourneyTitle = ""
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldSafe, contentColor = CockpitBg),
                            modifier = Modifier.fillMaxWidth().height(54.dp).testTag("start_journey_button")
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Mulai Perjalanan (${selectedTripType.displayName})")
                        }
                    }
                }
            }
        }

        // 4. Journey History
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(
                        text = "Riwayat Perjalanan (${state.journeyHistory.size})",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                if (state.journeyHistory.isNotEmpty() && !state.drivingMotionLock) {
                    TextButton(onClick = onClearJourneyHistory) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Hapus Semua")
                    }
                }
            }
        }

        if (state.journeyHistory.isEmpty()) {
            item {
                Text(
                    text = "Belum ada riwayat perjalanan tersimpan.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(state.journeyHistory, key = { it.id }) { trip ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = CockpitSurfaceElevated,
                    border = BorderStroke(1.dp, if (trip.isActive) EmeraldSafe else CockpitCardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = trip.title + if (trip.isActive) " • AKTIF" else "",
                                style = MaterialTheme.typography.titleSmall,
                                color = if (trip.isActive) EmeraldSafe else MaterialTheme.colorScheme.onBackground
                            )
                            val dur = if (trip.isActive) state.activeJourneyDurationFormatted else "${trip.durationSeconds / 60}m ${trip.durationSeconds % 60}d"
                            Text(
                                text = "${JourneyTripType.fromId(trip.tripType).displayName} • Durasi $dur" +
                                    (trip.locationCitySnapshot?.let { " • $it" } ?: ""),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (trip.notes.isNotBlank()) {
                                Text("Catatan: ${trip.notes}", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        if (!trip.isActive && !state.drivingMotionLock) {
                            IconButton(onClick = { onDeleteJourney(trip.id) }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Hapus perjalanan", tint = RoseAlert)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddFavDialog) {
        var favLabel by remember { mutableStateOf("") }
        var favQuery by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddFavDialog = false },
            title = { Text("Tambah Tujuan Favorit") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = favLabel,
                        onValueChange = { favLabel = it },
                        label = { Text("Label singkat (mis: Rumah Orang Tua)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = favQuery,
                        onValueChange = { favQuery = it },
                        label = { Text("Nama tempat atau alamat") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (favLabel.isNotBlank() && favQuery.isNotBlank()) {
                        onAddFavoriteDestination(favLabel, favQuery)
                        showAddFavDialog = false
                    }
                }) {
                    Text("Simpan")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddFavDialog = false }) { Text("Batal") }
            }
        )
    }
}

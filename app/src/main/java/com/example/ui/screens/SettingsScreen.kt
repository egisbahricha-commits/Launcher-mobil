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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.AssistChip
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
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.MusicPreferencesEntity
import com.example.engine.ManualCityPreset
import com.example.engine.TimePeriod
import com.example.ui.CockpitUiState
import com.example.ui.theme.AmberDrive
import com.example.ui.theme.CockpitCardBorder
import com.example.ui.theme.CockpitSurface
import com.example.ui.theme.CockpitSurfaceElevated
import com.example.ui.theme.CockpitThemeMode
import com.example.ui.theme.RoseAlert
import com.example.update.ReleaseChannel
import com.example.voice.BluetoothDisconnectBehavior

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    state: CockpitUiState,
    onUpdateSettings: ((MusicPreferencesEntity) -> MusicPreferencesEntity) -> Unit,
    onUpdateTimeSlotGenres: (TimePeriod, String) -> Unit,
    onRequestLocationWeather: () -> Unit,
    onSelectManualCity: (ManualCityPreset) -> Unit,
    onSearchCities: (String) -> Unit,
    onDeleteVoiceMemory: (String) -> Unit,
    onToggleWakeWordLoop: (Boolean) -> Unit,
    onToggleVoiceOutput: (Boolean) -> Unit = {},
    onClearHistory: () -> Unit,
    onResetProfile: () -> Unit,
    onSaveGitHubUpdateSettings: (String, ReleaseChannel) -> Unit = { _, _ -> },
    onCheckForUpdates: () -> Unit = {},
    onDownloadLatestApk: () -> Unit = {},
    onInstallDownloadedApk: () -> Unit = {},
    onOpenGitHubReleasesPage: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val prefs = state.preferences
    var citySearchQuery by remember { mutableStateOf("") }

    if (state.drivingMotionLock) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(Icons.Rounded.Lock, contentDescription = null, tint = RoseAlert)
            Spacer(Modifier.padding(6.dp))
            Text(
                text = "Pengaturan Dikunci Saat Berkendara",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Untuk keselamatan, silakan nonaktifkan Mode Keselamatan Berkendara di layar Car Mode saat kendaraan berhenti.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                text = "Smart DJ, Voice AI & Launcher Settings",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        // 0. V4 Always Ready, Wake Word, Push-to-Talk, TTS, Navigation & Theme
        item {
            SettingsCard(title = "MONYET AI V4: Always Ready, Wake Word & Suara") {
                SettingToggleRow(
                    title = "Always Ready Mode",
                    subtitle = "Siaga memanggil \"Hey Monyet\" lewat foreground service lokal transparan.",
                    checked = prefs.alwaysReadyEnabled,
                    tag = "setting_always_ready",
                    onCheckedChange = onToggleWakeWordLoop
                )

                SettingToggleRow(
                    title = "Wake Word \"Hey Monyet\"",
                    subtitle = "Izinkan deteksi kata pemicu lokal saat Always Ready aktif.",
                    checked = prefs.wakeWordEnabled,
                    tag = "setting_wake_word_enabled",
                    onCheckedChange = { enabled ->
                        onUpdateSettings { it.copy(wakeWordEnabled = enabled) }
                    }
                )

                SettingToggleRow(
                    title = "Push-to-Talk (Tombol Mikrofon)",
                    subtitle = "Alternatif utama bila wake word tidak aktif atau dibatasi oleh sistem.",
                    checked = prefs.pushToTalkEnabled,
                    tag = "setting_ptt_enabled",
                    onCheckedChange = { enabled ->
                        onUpdateSettings { it.copy(pushToTalkEnabled = enabled) }
                    }
                )

                Text(
                    text = "Sensitivitas Deteksi Wake Word: ${(prefs.wakeWordSensitivity * 100).toInt()}%",
                    style = MaterialTheme.typography.titleMedium
                )
                Slider(
                    value = prefs.wakeWordSensitivity,
                    onValueChange = { s -> onUpdateSettings { it.copy(wakeWordSensitivity = s) } },
                    valueRange = 0.30f..0.95f
                )

                Text(
                    text = "Batas Waktu Mendengarkan (Timeout): ${prefs.listeningTimeoutMs / 1000} detik",
                    style = MaterialTheme.typography.titleMedium
                )
                Slider(
                    value = (prefs.listeningTimeoutMs / 1000f).coerceIn(4f, 15f),
                    onValueChange = { sec ->
                        onUpdateSettings { it.copy(listeningTimeoutMs = (sec.toLong().coerceIn(4L, 15L) * 1000L)) }
                    },
                    valueRange = 4f..15f,
                    steps = 10
                )

                Text("Bahasa Utama Suara:", style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("id-ID" to "Bahasa Indonesia", "en-US" to "English").forEach { (tag, label) ->
                        FilterChip(
                            selected = prefs.voiceLanguageTag == tag,
                            onClick = { onUpdateSettings { it.copy(voiceLanguageTag = tag) } },
                            label = { Text(label) }
                        )
                    }
                }

                SettingToggleRow(
                    title = "Respons Suara AI (TTS)",
                    subtitle = "MONYET AI menyapa & menjawab perintah dengan suara Bahasa Indonesia.",
                    checked = state.voiceStatus.voiceOutputEnabled,
                    tag = "setting_tts_output",
                    onCheckedChange = onToggleVoiceOutput
                )

                SettingToggleRow(
                    title = "Standby Otomatis saat Bluetooth Mobil Terhubung",
                    subtitle = "Mengaktifkan siaga \"Hey Monyet\" saat Car Mode Bluetooth tersambung.",
                    checked = prefs.autoWakeWordOnCarBluetooth,
                    tag = "setting_car_bt_standby",
                    onCheckedChange = { enabled ->
                        onUpdateSettings { it.copy(autoWakeWordOnCarBluetooth = enabled) }
                    }
                )

                Text("Perilaku Saat Bluetooth Mobil Terputus:", style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BluetoothDisconnectBehavior.entries.forEach { behavior ->
                        FilterChip(
                            selected = prefs.bluetoothDisconnectBehavior == behavior.id,
                            onClick = {
                                onUpdateSettings { it.copy(bluetoothDisconnectBehavior = behavior.id) }
                            },
                            label = { Text(behavior.indonesianLabel) }
                        )
                    }
                }

                Text(
                    text = "Kecepatan Bicara TTS: ${String.format("%.2fx", prefs.ttsSpeechRate)}",
                    style = MaterialTheme.typography.titleMedium
                )
                Slider(
                    value = prefs.ttsSpeechRate,
                    onValueChange = { rate -> onUpdateSettings { it.copy(ttsSpeechRate = rate) } },
                    valueRange = 0.6f..1.5f
                )

                Text(
                    text = "Volume Suara AI (Audio Focus Ducking): ${prefs.ttsVolumePercent}%",
                    style = MaterialTheme.typography.titleMedium
                )
                Slider(
                    value = prefs.ttsVolumePercent.toFloat(),
                    onValueChange = { v -> onUpdateSettings { it.copy(ttsVolumePercent = v.toInt()) } },
                    valueRange = 20f..100f
                )

                Text(
                    text = "Jeda Antar Kalimat TTS: ${prefs.ttsPauseMs} ms",
                    style = MaterialTheme.typography.titleMedium
                )
                Slider(
                    value = prefs.ttsPauseMs.toFloat(),
                    onValueChange = { ms -> onUpdateSettings { it.copy(ttsPauseMs = ms.toLong()) } },
                    valueRange = 0f..800f
                )

                Text("Aplikasi Navigasi Utama:", style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val navChoices = listOf(
                        "com.google.android.apps.maps" to "Google Maps",
                        "com.waze" to "Waze"
                    )
                    navChoices.forEach { (pkg, label) ->
                        FilterChip(
                            selected = prefs.defaultNavigationPackage == pkg,
                            onClick = {
                                onUpdateSettings {
                                    it.copy(defaultNavigationPackage = pkg, defaultNavigationLabel = label)
                                }
                            },
                            label = { Text(label) }
                        )
                    }
                }

                Text("Tema Kokpit DRIVE AI:", style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CockpitThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = prefs.cockpitThemeMode == mode.id,
                            onClick = { onUpdateSettings { it.copy(cockpitThemeMode = mode.id) } },
                            label = { Text(mode.label) }
                        )
                    }
                }
            }
        }

        // V3 Personal Voice Memory Inspector & Delete UI
        item {
            SettingsCard(title = "Memori Personal MONYET AI") {
                if (state.voiceMemories.isEmpty()) {
                    Text(
                        text = "Belum ada memori suara tersimpan. Coba ucapkan: \"Hey Monyet, ingat aplikasi musik utamaku adalah YouTube Music\".",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    state.voiceMemories.forEach { mem ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = CockpitSurfaceElevated,
                            border = BorderStroke(1.dp, CockpitCardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        mem.memoryLabel,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(mem.memoryValue, style = MaterialTheme.typography.bodyMedium)
                                }
                                IconButton(
                                    onClick = { onDeleteVoiceMemory(mem.memoryKey) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Hapus memori ${mem.memoryLabel}", tint = RoseAlert)
                                }
                            }
                        }
                    }
                }
            }
        }

        // 1. Core Smart DJ Toggles
        item {
            SettingsCard(title = "Otomatisasi & Kecerdasan Musik") {
                SettingToggleRow(
                    title = "Automatic Music Playback",
                    subtitle = "Aktif secara default untuk rekomendasi dan pemutaran cerdas.",
                    checked = prefs.autoMusicEnabled,
                    tag = "setting_auto_music"
                ) { v -> onUpdateSettings { it.copy(autoMusicEnabled = v) } }

                SettingToggleRow(
                    title = "Weather-Based Recommendation",
                    subtitle = "Pertimbangkan kondisi cuaca (cerah, hujan, mendung, berawan).",
                    checked = prefs.weatherRecEnabled,
                    tag = "setting_weather_rec"
                ) { v -> onUpdateSettings { it.copy(weatherRecEnabled = v) } }

                SettingToggleRow(
                    title = "Time-Based Recommendation",
                    subtitle = "Sesuaikan genre dengan waktu lokal (Morning hingga Late Night).",
                    checked = prefs.timeRecEnabled,
                    tag = "setting_time_rec"
                ) { v -> onUpdateSettings { it.copy(timeRecEnabled = v) } }

                SettingToggleRow(
                    title = "Mood Detection",
                    subtitle = "Deteksi suasana hati alami Bahasa Indonesia pada perintah.",
                    checked = prefs.moodDetectionEnabled,
                    tag = "setting_mood_detection"
                ) { v -> onUpdateSettings { it.copy(moodDetectionEnabled = v) } }

                SettingToggleRow(
                    title = "Learning Preferences",
                    subtitle = "Pelajari genre pilihan dan lagu yang sering di-skip secara lokal.",
                    checked = prefs.learningEnabled,
                    tag = "setting_learning"
                ) { v -> onUpdateSettings { it.copy(learningEnabled = v) } }

                SettingToggleRow(
                    title = "Personalisasi Rekomendasi",
                    subtitle = "Gunakan profil riwayat lokal dalam skor keputusan musik.",
                    checked = prefs.personalizationEnabled,
                    tag = "setting_personalization"
                ) { v -> onUpdateSettings { it.copy(personalizationEnabled = v) } }

                SettingToggleRow(
                    title = "Bluetooth Auto Play",
                    subtitle = "Jalankan Smart DJ otomatis saat Bluetooth mobil terhubung.",
                    checked = prefs.bluetoothAutoPlay,
                    tag = "setting_bt_autoplay"
                ) { v -> onUpdateSettings { it.copy(bluetoothAutoPlay = v) } }

                SettingToggleRow(
                    title = "Izinkan Pergantian Playlist Otomatis",
                    subtitle = "Jika OFF, MONYET AI tidak akan memotong lagu yang sedang diputar.",
                    checked = prefs.allowAutoPlaylistSwitch,
                    tag = "setting_auto_switch"
                ) { v -> onUpdateSettings { it.copy(allowAutoPlaylistSwitch = v) } }
            }
        }

        // 2. Default Music App & Initial Volume
        item {
            SettingsCard(title = "Aplikasi Musik & Volume Awal") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.providerStatuses.forEach { p ->
                        FilterChip(
                            selected = prefs.defaultProviderId == p.id,
                            onClick = { onUpdateSettings { it.copy(defaultProviderId = p.id) } },
                            label = { Text(p.displayName) }
                        )
                    }
                }
                Text(
                    text = "Volume Awal Car Mode: ${prefs.initialVolumePercent}%",
                    style = MaterialTheme.typography.titleMedium
                )
                Slider(
                    value = prefs.initialVolumePercent.toFloat(),
                    onValueChange = { v -> onUpdateSettings { it.copy(initialVolumePercent = v.toInt()) } },
                    valueRange = 10f..100f
                )
            }
        }

        // 3. Weather Location (Consented GPS/Coarse or Manual City)
        item {
            SettingsCard(title = "Lokasi Weather Engine (Open-Meteo)") {
                Text(
                    text = "Lokasi aktif: ${state.weather.locationName} (${state.weather.condition.indonesianLabel})",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Button(
                    onClick = onRequestLocationWeather,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.testTag("request_location_weather_button")
                ) {
                    Icon(Icons.Rounded.LocationOn, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Gunakan Lokasi Perangkat (Dengan Izin)")
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = citySearchQuery,
                        onValueChange = { citySearchQuery = it },
                        label = { Text("Cari kota manual") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(onClick = { onSearchCities(citySearchQuery) }) {
                        Text("Cari")
                    }
                }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.citySearchResults.take(6).forEach { city ->
                        AssistChip(
                            onClick = { onSelectManualCity(city) },
                            label = { Text(city.name) }
                        )
                    }
                }
            }
        }

        // 4. Time Engine Manual Configuration & Editable Genres per Period
        item {
            SettingsCard(title = "Konfigurasi Waktu & Genre per Periode") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (prefs.manualHourOverride == null) "Mode Waktu: Otomatis (Jam Tablet)" else "Override Manual: ${String.format("%02d:00", prefs.manualHourOverride)}",
                        style = MaterialTheme.typography.titleMedium
                    )
                    OutlinedButton(
                        onClick = {
                            onUpdateSettings {
                                it.copy(manualHourOverride = if (it.manualHourOverride == null) 16 else null)
                            }
                        }
                    ) {
                        Text(if (prefs.manualHourOverride == null) "Atur Manual" else "Gunakan Jam Tablet")
                    }
                }

                if (prefs.manualHourOverride != null) {
                    Slider(
                        value = prefs.manualHourOverride.toFloat(),
                        onValueChange = { h -> onUpdateSettings { it.copy(manualHourOverride = h.toInt()) } },
                        valueRange = 0f..23f,
                        steps = 22
                    )
                }

                TimePeriod.entries.forEach { period ->
                    val existingCsv = state.timePreferences
                        .firstOrNull { it.timeSlot == period.id }
                        ?.configuredGenresCsv
                        ?: period.defaultGenres.joinToString(", ")
                    TimePeriodGenreEditor(
                        period = period,
                        initialCsv = existingCsv,
                        onSave = { csv -> onUpdateTimeSlotGenres(period, csv) }
                    )
                }
            }
        }

        // 5. Decision Engine Weights
        item {
            SettingsCard(title = "Bobot Scoring Music Decision Engine") {
                WeightSliderRow("Preferensi Pengguna", prefs.weightPreference) { w ->
                    onUpdateSettings { it.copy(weightPreference = w) }
                }
                WeightSliderRow("Mood Pengguna", prefs.weightMood) { w ->
                    onUpdateSettings { it.copy(weightMood = w) }
                }
                WeightSliderRow("Waktu Lokal", prefs.weightTime) { w ->
                    onUpdateSettings { it.copy(weightTime = w) }
                }
                WeightSliderRow("Kondisi Cuaca", prefs.weightWeather) { w ->
                    onUpdateSettings { it.copy(weightWeather = w) }
                }
            }
        }

        // 6. Music Profile, Listening History & Privacy Reset
        item {
            SettingsCard(title = "Profil Musik Lokal & Riwayat Pemutaran") {
                if (state.genrePreferences.isEmpty()) {
                    Text(
                        text = "Belum ada data pembelajaran genre. Putar atau skip lagu agar MONYET AI mulai belajar.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Text(
                        "Top Genre Dipelajari:",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    state.genrePreferences.take(6).forEach { gp ->
                        Text(
                            text = "• ${gp.genre} (${gp.timeSlot}) — Skor ${gp.affinityScore.toInt()} | Putar ${gp.playCount}x, Skip ${gp.skipCount}x",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }

                if (state.listeningHistory.isNotEmpty()) {
                    Text("Riwayat Terbaru (${state.listeningHistory.size}):", style = MaterialTheme.typography.labelLarge, color = AmberDrive)
                    state.listeningHistory.take(5).forEach { h ->
                        Text(
                            text = "• ${h.trackTitle} (${h.genre}${if (h.wasSkipped) " • SKIPPED" else ""})",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (h.wasSkipped) RoseAlert else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = onClearHistory,
                        modifier = Modifier.weight(1f).testTag("clear_history_button")
                    ) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Hapus Riwayat")
                    }
                    OutlinedButton(
                        onClick = onResetProfile,
                        modifier = Modifier.weight(1f).testTag("reset_profile_button")
                    ) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Reset Profil")
                    }
                }
            }
        }

        // 7. About DRIVE AI -> Updates & Downloads (GitHub Releases)
        item {
            AboutDriveAiUpdatesSection(
                state = state,
                onSaveRepoAndChannel = onSaveGitHubUpdateSettings,
                onCheckForUpdates = onCheckForUpdates,
                onDownloadLatestApk = onDownloadLatestApk,
                onInstallDownloadedApk = onInstallDownloadedApk,
                onOpenGitHubReleasesPage = onOpenGitHubReleasesPage
            )
        }

        // 8. Optional Cloud Sync (Firestore + Credential Manager Google Sign-In)
        item {
            OptionalCloudSyncSection(cockpitState = state)
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, CockpitCardBorder),
        colors = CardDefaults.cardColors(containerColor = CockpitSurface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
            content()
        }
    }
}

@Composable
internal fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    tag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(tag)
        )
    }
}

@Composable
private fun WeightSliderRow(
    label: String,
    value: Int,
    onValueChange: (Int) -> Unit
) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text("$value%", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
        Slider(
            value = value.toFloat(),
            onValueChange = { onValueChange(it.toInt()) },
            valueRange = 0f..100f
        )
    }
}

@Composable
private fun TimePeriodGenreEditor(
    period: TimePeriod,
    initialCsv: String,
    onSave: (String) -> Unit
) {
    var text by remember(initialCsv) { mutableStateOf(initialCsv) }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            label = { Text("${period.indonesianLabel} (${period.startHour}:00-${period.endHour}:00)") },
            singleLine = true,
            modifier = Modifier.weight(1f)
        )
        OutlinedButton(onClick = { onSave(text) }) {
            Text("Simpan")
        }
    }
}

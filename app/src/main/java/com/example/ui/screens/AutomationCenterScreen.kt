package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LocalParking
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Tune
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
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.automation.AutomationActionType
import com.example.automation.AutomationTriggerType
import com.example.automation.DashboardWidgetType
import com.example.automation.SmartCarMode
import com.example.data.local.DrivingModeConfigEntity
import com.example.data.local.V5AutomationPersistedPrefs
import com.example.data.local.VehicleProfileEntity
import com.example.engine.MoodCategory
import com.example.engine.WeatherCondition
import com.example.ui.CockpitUiState
import com.example.ui.theme.AmberDrive
import com.example.ui.theme.CockpitBg
import com.example.ui.theme.CockpitCardBorder
import com.example.ui.theme.CockpitSurface
import com.example.ui.theme.CockpitSurfaceElevated
import com.example.ui.theme.CockpitThemeMode
import com.example.ui.theme.EmeraldSafe
import com.example.ui.theme.RoseAlert

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AutomationCenterScreen(
    state: CockpitUiState,
    onSelectDrivingMode: (SmartCarMode) -> Unit,
    onUpdateModeConfig: (DrivingModeConfigEntity) -> Unit,
    onUpdateV5Prefs: ((V5AutomationPersistedPrefs) -> V5AutomationPersistedPrefs) -> Unit,
    onToggleRule: (String) -> Unit,
    onAddRule: (
        name: String,
        triggerType: AutomationTriggerType,
        triggerValue: String,
        conditionModeId: String?,
        activeStartHour: Int?,
        activeEndHour: Int?,
        actionType: AutomationActionType,
        actionParam: String,
        priority: Int
    ) -> Unit,
    onDeleteRule: (String) -> Unit,
    onRestoreDefaultRules: () -> Unit,
    onClearHistory: () -> Unit,
    onRegisterVehicle: (String, String, SmartCarMode) -> Unit,
    onUpdateVehicleMode: (VehicleProfileEntity, SmartCarMode) -> Unit,
    onDeleteVehicle: (String) -> Unit,
    onSimulateBtConnect: (String) -> Unit,
    onSimulateBtDisconnect: () -> Unit,
    onSimulateWeather: (WeatherCondition) -> Unit,
    onSimulateTimeHour: (Int) -> Unit,
    onSwitchToParkingMode: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (state.drivingMotionLock) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(Icons.Rounded.Lock, contentDescription = null, tint = RoseAlert, modifier = Modifier.size(48.dp))
            Spacer(Modifier.height(12.dp))
            Text(
                text = "Automation Center Dikunci Saat Berkendara",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Demi keselamatan berkendara, konfigurasi aturan IF–THEN dan profil mode hanya dapat diubah saat kendaraan parkir.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = onSwitchToParkingMode,
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldSafe, contentColor = CockpitBg),
                modifier = Modifier.height(54.dp).testTag("automation_parking_unlock_button")
            ) {
                Icon(Icons.Rounded.LocalParking, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Kendaraan Berhenti • Parking Mode")
            }
        }
        return
    }

    var inspectedMode by remember(state.smartDashboard.activeMode) {
        mutableStateOf(state.smartDashboard.activeMode)
    }
    var showAddRuleDialog by remember { mutableStateOf(false) }
    var showAddVehicleDialog by remember { mutableStateOf(false) }

    val activeConfig = state.drivingModes.firstOrNull { it.modeId == inspectedMode.id }
        ?: DrivingModeConfigEntity(
            modeId = inspectedMode.id,
            displayName = inspectedMode.displayName,
            cockpitThemeMode = inspectedMode.defaultThemeId,
            preferredMoodId = inspectedMode.defaultMood.id,
            preferredGenre = inspectedMode.defaultGenre,
            preferredNavigationPackage = "com.google.android.apps.maps",
            preferredNavigationLabel = "Google Maps",
            ttsVolumePercent = inspectedMode.defaultTtsVolume,
            mediaVolumePercent = inspectedMode.defaultMediaVolume,
            autoSmartDjEnabled = inspectedMode.defaultAutoDj,
            aiStandbyEnabled = inspectedMode.defaultAiStandby,
            dashboardWidgetsCsv = inspectedMode.defaultWidgetsCsv
        )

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
                        text = "Automation Center (V5)",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Smart Car Mode • Aturan IF–THEN • Bluetooth Kendaraan • Simulasi",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onRestoreDefaultRules,
                        modifier = Modifier.testTag("restore_default_rules_button")
                    ) {
                        Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Reset Default")
                    }
                    Button(
                        onClick = { showAddRuleDialog = true },
                        modifier = Modifier.testTag("add_rule_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Aturan Baru")
                    }
                }
            }
        }

        // 1. 7 Smart Car Modes & Editor
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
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
                        Icon(Icons.Rounded.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = "7 Smart Car Mode & Kustomisasi",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SmartCarMode.entries.forEach { mode ->
                            val isActive = state.smartDashboard.activeMode == mode
                            val isSelectedForEdit = inspectedMode == mode
                            FilterChip(
                                selected = isSelectedForEdit,
                                onClick = {
                                    inspectedMode = mode
                                    onSelectDrivingMode(mode)
                                },
                                label = {
                                    Text(if (isActive) "${mode.displayName} • Aktif" else mode.displayName)
                                },
                                modifier = Modifier.testTag("mode_chip_${mode.id.lowercase()}")
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = CockpitSurfaceElevated,
                        border = BorderStroke(1.dp, CockpitCardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Konfigurasi Mode: ${activeConfig.displayName}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = inspectedMode.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Text("Tema Kokpit:", style = MaterialTheme.typography.labelLarge)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                CockpitThemeMode.entries.forEach { theme ->
                                    FilterChip(
                                        selected = activeConfig.cockpitThemeMode == theme.id,
                                        onClick = { onUpdateModeConfig(activeConfig.copy(cockpitThemeMode = theme.id)) },
                                        label = { Text(theme.label) }
                                    )
                                }
                            }

                            Text("Mood Smart DJ Pilihan:", style = MaterialTheme.typography.labelLarge)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(
                                    MoodCategory.HAPPY,
                                    MoodCategory.ROAD_TRIP,
                                    MoodCategory.NIGHT_DRIVE,
                                    MoodCategory.RAINY_DAY,
                                    MoodCategory.RELAXING,
                                    MoodCategory.FOCUS,
                                    MoodCategory.ACOUSTIC
                                ).forEach { mood ->
                                    FilterChip(
                                        selected = activeConfig.preferredMoodId == mood.id,
                                        onClick = { onUpdateModeConfig(activeConfig.copy(preferredMoodId = mood.id)) },
                                        label = { Text(mood.indonesianLabel) }
                                    )
                                }
                            }

                            Text("Navigasi Pilihan Mode:", style = MaterialTheme.typography.labelLarge)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(
                                    "com.google.android.apps.maps" to "Google Maps",
                                    "com.waze" to "Waze"
                                ).forEach { (pkg, label) ->
                                    FilterChip(
                                        selected = activeConfig.preferredNavigationPackage == pkg,
                                        onClick = {
                                            onUpdateModeConfig(
                                                activeConfig.copy(
                                                    preferredNavigationPackage = pkg,
                                                    preferredNavigationLabel = label
                                                )
                                            )
                                        },
                                        label = { Text(label) }
                                    )
                                }
                            }

                            Text("Volume Suara MONYET AI: ${activeConfig.ttsVolumePercent}%", style = MaterialTheme.typography.labelLarge)
                            Slider(
                                value = activeConfig.ttsVolumePercent.toFloat(),
                                onValueChange = { v ->
                                    onUpdateModeConfig(activeConfig.copy(ttsVolumePercent = v.toInt()))
                                },
                                valueRange = 20f..100f
                            )

                            Text("Volume Musik Awal: ${activeConfig.mediaVolumePercent}%", style = MaterialTheme.typography.labelLarge)
                            Slider(
                                value = activeConfig.mediaVolumePercent.toFloat(),
                                onValueChange = { v ->
                                    onUpdateModeConfig(activeConfig.copy(mediaVolumePercent = v.toInt()))
                                },
                                valueRange = 15f..100f
                            )

                            Text("Widget Dashboard Aktif:", style = MaterialTheme.typography.labelLarge)
                            val activeWidgets = DashboardWidgetType.parseCsv(activeConfig.dashboardWidgetsCsv)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                DashboardWidgetType.entries.forEach { widget ->
                                    val enabled = widget in activeWidgets
                                    FilterChip(
                                        selected = enabled,
                                        onClick = {
                                            val next = if (enabled) activeWidgets - widget else activeWidgets + widget
                                            onUpdateModeConfig(
                                                activeConfig.copy(
                                                    dashboardWidgetsCsv = next.joinToString(",") { it.id }
                                                )
                                            )
                                        },
                                        label = { Text(widget.label) }
                                    )
                                }
                            }

                            SettingToggleRow(
                                title = "Auto Smart DJ saat Mode Aktif",
                                subtitle = "Jalankan musik cerdas otomatis sesuai mode.",
                                checked = activeConfig.autoSmartDjEnabled,
                                tag = "mode_auto_dj_switch",
                                onCheckedChange = { checked ->
                                    onUpdateModeConfig(activeConfig.copy(autoSmartDjEnabled = checked))
                                }
                            )
                            SettingToggleRow(
                                title = "MONYET AI Always-Ready Siaga",
                                subtitle = "Aktifkan siaga suara \"Hey Monyet\" pada mode ini.",
                                checked = activeConfig.aiStandbyEnabled,
                                tag = "mode_ai_standby_switch",
                                onCheckedChange = { checked ->
                                    onUpdateModeConfig(activeConfig.copy(aiStandbyEnabled = checked))
                                }
                            )
                        }
                    }
                }
            }
        }

        // 2. Transparent Simulation Mode Sandbox
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.5.dp, AmberDrive.copy(alpha = 0.75f)),
                colors = CardDefaults.cardColors(containerColor = CockpitSurface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Science, contentDescription = null, tint = AmberDrive)
                        Text(
                            text = "Mode Simulasi Otomatisasi [SIMULASI]",
                            style = MaterialTheme.typography.titleMedium,
                            color = AmberDrive
                        )
                    }
                    Text(
                        text = "Gunakan panel simulasi ini untuk menguji pemicu Bluetooth kendaraan, cuaca hujan, atau jam malam tanpa perangkat mobil fisik. Semua kejadian dari sini ditandai jelas sebagai [SIMULASI].",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onSimulateBtConnect("Head Unit Mobil [Simulasi]") },
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldSafe, contentColor = CockpitBg),
                            modifier = Modifier.testTag("sim_bt_connect_button")
                        ) {
                            Text("Simulasi BT Terhubung")
                        }
                        OutlinedButton(
                            onClick = onSimulateBtDisconnect,
                            modifier = Modifier.testTag("sim_bt_disconnect_button")
                        ) {
                            Text("Simulasi BT Terputus")
                        }
                        OutlinedButton(
                            onClick = { onSimulateWeather(WeatherCondition.RAINY) },
                            modifier = Modifier.testTag("sim_weather_rainy_button")
                        ) {
                            Text("Uji Cuaca Hujan")
                        }
                        OutlinedButton(
                            onClick = { onSimulateTimeHour(22) },
                            modifier = Modifier.testTag("sim_time_night_button")
                        ) {
                            Text("Uji Jam 22:00")
                        }
                    }
                }
            }
        }

        // 3. Vehicle Profiles & Bluetooth Automation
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
                            Icon(Icons.Rounded.DirectionsCar, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Profil Kendaraan & Bluetooth", style = MaterialTheme.typography.titleMedium)
                        }
                        OutlinedButton(onClick = { showAddVehicleDialog = true }) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Tambah Mobil")
                        }
                    }

                    SettingToggleRow(
                        title = "Aktifkan Car Mode Saat BT Terhubung",
                        subtitle = "Otomatis beralih ke mode kendaraan saat Bluetooth terdaftar tersambung.",
                        checked = state.v5Prefs.autoActivateCarModeOnBt,
                        tag = "v5_auto_car_mode_bt",
                        onCheckedChange = { enabled ->
                            onUpdateV5Prefs { it.copy(autoActivateCarModeOnBt = enabled) }
                        }
                    )
                    SettingToggleRow(
                        title = "Keluar Car Mode Saat BT Terputus",
                        subtitle = "Kembali ke Dashboard dengan aman tanpa menutup paksa aplikasi.",
                        checked = state.v5Prefs.exitCarModeOnBtDisconnect,
                        tag = "v5_exit_car_mode_bt",
                        onCheckedChange = { enabled ->
                            onUpdateV5Prefs { it.copy(exitCarModeOnBtDisconnect = enabled) }
                        }
                    )
                    SettingToggleRow(
                        title = "Jeda Musik Saat BT Terputus",
                        subtitle = "Hentikan pemutaran musik dengan aman saat mesin/head-unit mati.",
                        checked = state.v5Prefs.pauseMusicOnBtDisconnect,
                        tag = "v5_pause_music_bt",
                        onCheckedChange = { enabled ->
                            onUpdateV5Prefs { it.copy(pauseMusicOnBtDisconnect = enabled) }
                        }
                    )

                    if (state.vehicleProfiles.isEmpty()) {
                        Text(
                            text = "Belum ada profil kendaraan tersimpan. Hubungkan Bluetooth mobil atau tambahkan manual di sini.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        state.vehicleProfiles.forEach { vehicle ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = CockpitSurfaceElevated,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(Icons.Rounded.BluetoothConnected, contentDescription = null, tint = EmeraldSafe)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(vehicle.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            text = "${vehicle.bluetoothAddress} • Mode default: ${SmartCarMode.fromId(vehicle.defaultDrivingModeId).displayName}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            listOf(
                                                SmartCarMode.DAILY_DRIVE,
                                                SmartCarMode.LONG_JOURNEY,
                                                SmartCarMode.NIGHT_DRIVE
                                            ).forEach { m ->
                                                FilterChip(
                                                    selected = vehicle.defaultDrivingModeId == m.id,
                                                    onClick = { onUpdateVehicleMode(vehicle, m) },
                                                    label = { Text(m.displayName) }
                                                )
                                            }
                                        }
                                    }
                                    IconButton(onClick = { onDeleteVehicle(vehicle.id) }) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "Hapus kendaraan", tint = RoseAlert)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. IF–THEN Rules List
        item {
            Text(
                text = "Aturan Otomatisasi IF–THEN (${state.automationRules.size})",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        items(state.automationRules, key = { it.id }) { rule ->
            Card(
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(
                    1.dp,
                    if (rule.isEnabled) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f) else CockpitCardBorder
                ),
                colors = CardDefaults.cardColors(containerColor = CockpitSurface)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = if (rule.isEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(rule.name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = rule.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val timeWindowText = if (rule.activeStartHour != null && rule.activeEndHour != null) {
                            " • Jam ${String.format("%02d:00", rule.activeStartHour)}–${String.format("%02d:00", rule.activeEndHour)}"
                        } else ""
                        val modeText = rule.conditionModeId?.let { " • Mode: ${SmartCarMode.fromId(it).displayName}" }.orEmpty()
                        Text(
                            text = "Prioritas ${rule.priority}$modeText$timeWindowText",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Switch(
                        checked = rule.isEnabled,
                        onCheckedChange = { onToggleRule(rule.id) },
                        modifier = Modifier.testTag("rule_switch_${rule.id}")
                    )
                    IconButton(onClick = { onDeleteRule(rule.id) }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Hapus aturan", tint = RoseAlert)
                    }
                }
            }
        }

        // 5. Automation History
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(
                        text = "Riwayat Eksekusi Otomatisasi (${state.automationHistory.size})",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                if (state.automationHistory.isNotEmpty()) {
                    TextButton(onClick = onClearHistory) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Bersihkan")
                    }
                }
            }
        }

        if (state.automationHistory.isEmpty()) {
            item {
                Text(
                    text = "Belum ada eksekusi aturan otomatisasi yang tercatat.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(state.automationHistory.take(25), key = { it.id }) { hist ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = CockpitSurfaceElevated,
                    border = BorderStroke(1.dp, if (hist.isSimulated) AmberDrive.copy(alpha = 0.6f) else CockpitCardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = (if (hist.isSimulated) "[SIMULASI] " else "") + hist.ruleName,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (hist.isSimulated) AmberDrive else MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "${hist.actionSummary} • Pemicu: ${hist.triggerSource}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    if (showAddRuleDialog) {
        AddAutomationRuleDialog(
            onDismiss = { showAddRuleDialog = false },
            onConfirm = { name, trigger, trigVal, modeId, startH, endH, action, param, prio ->
                onAddRule(name, trigger, trigVal, modeId, startH, endH, action, param, prio)
                showAddRuleDialog = false
            }
        )
    }

    if (showAddVehicleDialog) {
        AddVehicleDialog(
            onDismiss = { showAddVehicleDialog = false },
            onConfirm = { name, addr, mode ->
                onRegisterVehicle(name, addr, mode)
                showAddVehicleDialog = false
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddAutomationRuleDialog(
    onDismiss: () -> Unit,
    onConfirm: (
        name: String,
        triggerType: AutomationTriggerType,
        triggerValue: String,
        conditionModeId: String?,
        activeStartHour: Int?,
        activeEndHour: Int?,
        actionType: AutomationActionType,
        actionParam: String,
        priority: Int
    ) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var triggerType by remember { mutableStateOf(AutomationTriggerType.BLUETOOTH_CONNECTED) }
    var triggerValue by remember { mutableStateOf("") }
    var actionType by remember { mutableStateOf(AutomationActionType.SET_DRIVING_MODE) }
    var actionParam by remember { mutableStateOf(SmartCarMode.NIGHT_DRIVE.id) }
    var priority by remember { mutableIntStateOf(80) }
    var useNightHours by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Buat Aturan IF–THEN Baru") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama aturan (mis: Hujan Malam)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("IF (Pemicu):", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AutomationTriggerType.entries.forEach { trig ->
                        FilterChip(
                            selected = triggerType == trig,
                            onClick = { triggerType = trig },
                            label = { Text(trig.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = triggerValue,
                    onValueChange = { triggerValue = it },
                    label = { Text("Kata kunci pemicu opsional (mis: RAINY / NIGHT_DRIVE)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("THEN (Aksi):", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AutomationActionType.entries.forEach { act ->
                        FilterChip(
                            selected = actionType == act,
                            onClick = { actionType = act },
                            label = { Text(act.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = actionParam,
                    onValueChange = { actionParam = it },
                    label = { Text("Parameter aksi (mis: NIGHT_DRIVE / AMBER_CRUISE)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Batasi hanya malam (19:00–05:00)", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = useNightHours, onCheckedChange = { useNightHours = it })
                }
                Text("Prioritas Eksekusi: $priority", style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = priority.toFloat(),
                    onValueChange = { priority = it.toInt() },
                    valueRange = 10f..100f
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(
                        name.ifBlank { "${triggerType.label} -> ${actionType.label}" },
                        triggerType,
                        triggerValue,
                        null,
                        if (useNightHours) 19 else null,
                        if (useNightHours) 5 else null,
                        actionType,
                        actionParam,
                        priority
                    )
                }
            ) {
                Text("Simpan Aturan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddVehicleDialog(
    onDismiss: () -> Unit,
    onConfirm: (name: String, address: String, mode: SmartCarMode) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf(SmartCarMode.DAILY_DRIVE) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Daftarkan Profil Kendaraan") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama mobil / Bluetooth head unit") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("Alamat MAC Bluetooth (opsional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Smart Car Mode Default:", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SmartCarMode.entries.forEach { m ->
                        FilterChip(
                            selected = mode == m,
                            onClick = { mode = m },
                            label = { Text(m.displayName) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { if (name.isNotBlank()) onConfirm(name, address, mode) }) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

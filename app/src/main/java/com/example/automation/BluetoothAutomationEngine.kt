package com.example.automation

import com.example.data.local.AutomationDao
import com.example.data.local.VehicleProfileEntity

data class BluetoothConnectionCheckResult(
    val recognizedVehicle: VehicleProfileEntity?,
    val vehicleDisplayName: String,
    val shouldActivateCarMode: Boolean,
    val suggestedDrivingMode: SmartCarMode,
    val checklistSteps: List<String>,
    val isSimulated: Boolean
)

data class BluetoothDisconnectPlan(
    val previousVehicleName: String,
    val shouldExitCarMode: Boolean,
    val shouldPauseMusic: Boolean,
    val summaryMessage: String,
    val isSimulated: Boolean
)

/**
 * Coordinates registered VehicleProfiles with Bluetooth connections and disconnections,
 * plus an explicit, clearly labeled Simulation Mode for testing without physical vehicle hardware.
 */
class BluetoothAutomationEngine {

    fun evaluateVehicleConnected(
        deviceName: String,
        deviceAddress: String,
        vehicleProfiles: List<VehicleProfileEntity>,
        legacyRegisteredIdentifiers: Set<String>,
        autoActivateCarModeSetting: Boolean,
        autoMusicEnabled: Boolean,
        aiEnabled: Boolean,
        isSimulated: Boolean = false
    ): BluetoothConnectionCheckResult {
        val isManual = deviceAddress == "MANUAL" || isSimulated
        val matchedProfile = vehicleProfiles.firstOrNull { profile ->
            profile.bluetoothAddress.equals(deviceAddress, ignoreCase = true) ||
                profile.id.equals(deviceAddress, ignoreCase = true) ||
                profile.name.equals(deviceName, ignoreCase = true)
        }
        val legacyMatched = deviceAddress in legacyRegisteredIdentifiers || deviceName in legacyRegisteredIdentifiers
        val recognized = isManual || matchedProfile != null || legacyMatched ||
            (vehicleProfiles.isEmpty() && legacyRegisteredIdentifiers.isEmpty())

        val displayName = matchedProfile?.name ?: deviceName.ifBlank { "Kendaraan Bluetooth" }
        val allowCarMode = autoActivateCarModeSetting && (matchedProfile?.autoActivateCarMode ?: true) && recognized
        val mode = SmartCarMode.fromId(matchedProfile?.defaultDrivingModeId)

        val steps = listOf(
            "1. Identifikasi kendaraan: $displayName" + if (isSimulated) " [SIMULASI]" else "",
            "2. Status koneksi: Car Connected",
            "3. Car Mode: ${if (allowCarMode) "Diaktifkan otomatis (${mode.displayName})" else "Tidak diaktifkan otomatis"}",
            "4. Dashboard kendaraan disesuaikan ke ${mode.displayName}",
            "5. Status Smart DJ: ${if (autoMusicEnabled) "SIAP (Auto Music ON)" else "Manual (Auto Music OFF)"}",
            "6. Status MONYET AI: ${if (aiEnabled) "AKTIF & siap mendengarkan" else "NONAKTIF (Privasi)"}",
            "7. Menjalankan aturan otomatisasi IF–THEN yang aktif"
        )

        return BluetoothConnectionCheckResult(
            recognizedVehicle = matchedProfile,
            vehicleDisplayName = displayName,
            shouldActivateCarMode = allowCarMode,
            suggestedDrivingMode = mode,
            checklistSteps = steps,
            isSimulated = isSimulated
        )
    }

    fun evaluateVehicleDisconnected(
        previousDeviceName: String?,
        exitCarModeOnDisconnect: Boolean,
        pauseMusicOnDisconnect: Boolean,
        isSimulated: Boolean = false
    ): BluetoothDisconnectPlan {
        val name = previousDeviceName?.ifBlank { null } ?: "Kendaraan"
        val prefix = if (isSimulated) "[SIMULASI] " else ""
        val message = buildString {
            append("${prefix}Car Disconnected ($name). ")
            if (exitCarModeOnDisconnect) append("Beralih ke mode standar dengan aman. ")
            if (pauseMusicOnDisconnect) append("Pemutaran musik dijeda. ")
            append("Status terakhir tersimpan.")
        }
        return BluetoothDisconnectPlan(
            previousVehicleName = name,
            shouldExitCarMode = exitCarModeOnDisconnect,
            shouldPauseMusic = pauseMusicOnDisconnect,
            summaryMessage = message,
            isSimulated = isSimulated
        )
    }

    suspend fun registerOrUpdateVehicle(
        dao: AutomationDao,
        name: String,
        address: String,
        defaultMode: SmartCarMode = SmartCarMode.DAILY_DRIVE,
        autoActivateCarMode: Boolean = true,
        lastConnectedAtEpochMs: Long = System.currentTimeMillis()
    ): VehicleProfileEntity {
        val key = address.ifBlank { name.lowercase().replace(" ", "_") }
        val existing = dao.getVehicleProfileById(key)
        val entity = VehicleProfileEntity(
            id = key,
            name = name.trim().ifBlank { "Mobil Saya" },
            bluetoothAddress = address.ifBlank { key },
            defaultDrivingModeId = existing?.defaultDrivingModeId ?: defaultMode.id,
            autoActivateCarMode = existing?.autoActivateCarMode ?: autoActivateCarMode,
            isFavoriteVehicle = true,
            lastConnectedAtEpochMs = lastConnectedAtEpochMs
        )
        dao.upsertVehicleProfile(entity)
        return entity
    }
}

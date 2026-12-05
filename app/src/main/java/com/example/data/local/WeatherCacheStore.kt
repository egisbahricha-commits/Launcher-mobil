package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.monyetDataStore by preferencesDataStore(name = "monyet_cockpit_cache")

data class CachedWeatherRecord(
    val conditionName: String = "UNKNOWN",
    val temperatureCelsius: Double? = null,
    val locationName: String = "Lokasi Belum Dipilih",
    val latitude: Double = -6.2088,
    val longitude: Double = 106.8456,
    val isManualLocation: Boolean = true,
    val fetchedAtEpochMs: Long = 0L,
    val wmoCode: Int = -1
)

data class WakeWordPersistedPrefs(
    val alwaysReadyEnabled: Boolean = false,
    val wakeWordEnabled: Boolean = true,
    val sensitivity: Float = 0.7f
)

data class V5AutomationPersistedPrefs(
    val activeDrivingModeId: String = "DAILY_DRIVE",
    val autoActivateCarModeOnBt: Boolean = true,
    val exitCarModeOnBtDisconnect: Boolean = true,
    val pauseMusicOnBtDisconnect: Boolean = true,
    val saveDestinationHistory: Boolean = true,
    val allowJourneyLocationSnapshot: Boolean = false,
    val simulationModeEnabled: Boolean = false,
    val lastConnectedVehicleName: String? = null,
    val lastConnectedVehicleAtMs: Long = 0L,
    val destinationHistoryCsv: String = "",
    val previousModeBeforeParkingId: String = "DAILY_DRIVE"
)

data class UpdateDistributionPrefs(
    val githubRepoSlug: String = "",
    val releaseChannelId: String = "STABLE"
)

class WeatherCacheStore(private val context: Context) {

    private object Keys {
        val WEATHER_CONDITION = stringPreferencesKey("weather_condition")
        val WEATHER_TEMP = doublePreferencesKey("weather_temp")
        val WEATHER_LOCATION = stringPreferencesKey("weather_location")
        val WEATHER_LAT = doublePreferencesKey("weather_lat")
        val WEATHER_LON = doublePreferencesKey("weather_lon")
        val WEATHER_IS_MANUAL = booleanPreferencesKey("weather_is_manual")
        val WEATHER_FETCHED_AT = longPreferencesKey("weather_fetched_at")
        val WEATHER_WMO = stringPreferencesKey("weather_wmo")
        val PINNED_APP_PACKAGES = stringSetPreferencesKey("pinned_app_packages")
        val REGISTERED_CAR_BT_NAMES = stringSetPreferencesKey("registered_car_bt_names")
        val DRIVING_MOTION_LOCK = booleanPreferencesKey("driving_motion_lock")
        val ALWAYS_READY_ENABLED = booleanPreferencesKey("always_ready_enabled")
        val WAKE_WORD_ENABLED = booleanPreferencesKey("wake_word_enabled")
        val WAKE_WORD_SENSITIVITY = floatPreferencesKey("wake_word_sensitivity")
        // V5 Smart Car Automation Keys
        val V5_ACTIVE_DRIVING_MODE = stringPreferencesKey("v5_active_driving_mode")
        val V5_AUTO_CAR_MODE_BT = booleanPreferencesKey("v5_auto_car_mode_bt")
        val V5_EXIT_CAR_MODE_BT_DISC = booleanPreferencesKey("v5_exit_car_mode_bt_disc")
        val V5_PAUSE_MUSIC_BT_DISC = booleanPreferencesKey("v5_pause_music_bt_disc")
        val V5_SAVE_DEST_HISTORY = booleanPreferencesKey("v5_save_dest_history")
        val V5_ALLOW_JOURNEY_LOC = booleanPreferencesKey("v5_allow_journey_loc")
        val V5_SIMULATION_MODE = booleanPreferencesKey("v5_simulation_mode")
        val V5_LAST_VEHICLE_NAME = stringPreferencesKey("v5_last_vehicle_name")
        val V5_LAST_VEHICLE_TIME = longPreferencesKey("v5_last_vehicle_time")
        val V5_DEST_HISTORY_CSV = stringPreferencesKey("v5_dest_history_csv")
        val V5_PREV_MODE_BEFORE_PARKING = stringPreferencesKey("v5_prev_mode_parking")
        // GitHub Release Distribution Keys
        val UPDATE_GITHUB_REPO = stringPreferencesKey("update_github_repo")
        val UPDATE_RELEASE_CHANNEL = stringPreferencesKey("update_release_channel")
    }

    val cachedWeatherFlow: Flow<CachedWeatherRecord> = context.monyetDataStore.data.map { prefs ->
        CachedWeatherRecord(
            conditionName = prefs[Keys.WEATHER_CONDITION] ?: "UNKNOWN",
            temperatureCelsius = prefs[Keys.WEATHER_TEMP],
            locationName = prefs[Keys.WEATHER_LOCATION] ?: "Lokasi Belum Dipilih",
            latitude = prefs[Keys.WEATHER_LAT] ?: -6.2088,
            longitude = prefs[Keys.WEATHER_LON] ?: 106.8456,
            isManualLocation = prefs[Keys.WEATHER_IS_MANUAL] ?: true,
            fetchedAtEpochMs = prefs[Keys.WEATHER_FETCHED_AT] ?: 0L,
            wmoCode = prefs[Keys.WEATHER_WMO]?.toIntOrNull() ?: -1
        )
    }

    val pinnedAppsFlow: Flow<Set<String>> = context.monyetDataStore.data.map { prefs ->
        prefs[Keys.PINNED_APP_PACKAGES] ?: emptySet()
    }

    val registeredCarBluetoothDevicesFlow: Flow<Set<String>> = context.monyetDataStore.data.map { prefs ->
        prefs[Keys.REGISTERED_CAR_BT_NAMES] ?: emptySet()
    }

    val drivingMotionLockFlow: Flow<Boolean> = context.monyetDataStore.data.map { prefs ->
        prefs[Keys.DRIVING_MOTION_LOCK] ?: false
    }

    val wakeWordPrefsFlow: Flow<WakeWordPersistedPrefs> = context.monyetDataStore.data.map { prefs ->
        WakeWordPersistedPrefs(
            alwaysReadyEnabled = prefs[Keys.ALWAYS_READY_ENABLED] ?: false,
            wakeWordEnabled = prefs[Keys.WAKE_WORD_ENABLED] ?: true,
            sensitivity = prefs[Keys.WAKE_WORD_SENSITIVITY] ?: 0.7f
        )
    }

    val v5AutomationPrefsFlow: Flow<V5AutomationPersistedPrefs> = context.monyetDataStore.data.map { prefs ->
        V5AutomationPersistedPrefs(
            activeDrivingModeId = prefs[Keys.V5_ACTIVE_DRIVING_MODE] ?: "DAILY_DRIVE",
            autoActivateCarModeOnBt = prefs[Keys.V5_AUTO_CAR_MODE_BT] ?: true,
            exitCarModeOnBtDisconnect = prefs[Keys.V5_EXIT_CAR_MODE_BT_DISC] ?: true,
            pauseMusicOnBtDisconnect = prefs[Keys.V5_PAUSE_MUSIC_BT_DISC] ?: true,
            saveDestinationHistory = prefs[Keys.V5_SAVE_DEST_HISTORY] ?: true,
            allowJourneyLocationSnapshot = prefs[Keys.V5_ALLOW_JOURNEY_LOC] ?: false,
            simulationModeEnabled = prefs[Keys.V5_SIMULATION_MODE] ?: false,
            lastConnectedVehicleName = prefs[Keys.V5_LAST_VEHICLE_NAME],
            lastConnectedVehicleAtMs = prefs[Keys.V5_LAST_VEHICLE_TIME] ?: 0L,
            destinationHistoryCsv = prefs[Keys.V5_DEST_HISTORY_CSV] ?: "",
            previousModeBeforeParkingId = prefs[Keys.V5_PREV_MODE_BEFORE_PARKING] ?: "DAILY_DRIVE"
        )
    }

    val updateDistributionPrefsFlow: Flow<UpdateDistributionPrefs> = context.monyetDataStore.data.map { prefs ->
        UpdateDistributionPrefs(
            githubRepoSlug = prefs[Keys.UPDATE_GITHUB_REPO] ?: "",
            releaseChannelId = prefs[Keys.UPDATE_RELEASE_CHANNEL] ?: "STABLE"
        )
    }

    suspend fun saveWeather(record: CachedWeatherRecord) {
        context.monyetDataStore.edit { prefs ->
            prefs[Keys.WEATHER_CONDITION] = record.conditionName
            if (record.temperatureCelsius != null) {
                prefs[Keys.WEATHER_TEMP] = record.temperatureCelsius
            } else {
                prefs.remove(Keys.WEATHER_TEMP)
            }
            prefs[Keys.WEATHER_LOCATION] = record.locationName
            prefs[Keys.WEATHER_LAT] = record.latitude
            prefs[Keys.WEATHER_LON] = record.longitude
            prefs[Keys.WEATHER_IS_MANUAL] = record.isManualLocation
            prefs[Keys.WEATHER_FETCHED_AT] = record.fetchedAtEpochMs
            prefs[Keys.WEATHER_WMO] = record.wmoCode.toString()
        }
    }

    suspend fun getCachedWeatherOnce(): CachedWeatherRecord = cachedWeatherFlow.first()

    suspend fun getWakeWordPrefsOnce(): WakeWordPersistedPrefs = wakeWordPrefsFlow.first()

    suspend fun getV5AutomationPrefsOnce(): V5AutomationPersistedPrefs = v5AutomationPrefsFlow.first()

    suspend fun saveActiveDrivingMode(modeId: String, previousNonParkingModeId: String? = null) {
        context.monyetDataStore.edit { prefs ->
            prefs[Keys.V5_ACTIVE_DRIVING_MODE] = modeId
            if (!previousNonParkingModeId.isNullOrBlank()) {
                prefs[Keys.V5_PREV_MODE_BEFORE_PARKING] = previousNonParkingModeId
            }
        }
    }

    suspend fun updateV5AutomationPrefs(transform: (V5AutomationPersistedPrefs) -> V5AutomationPersistedPrefs) {
        context.monyetDataStore.edit { prefs ->
            val current = V5AutomationPersistedPrefs(
                activeDrivingModeId = prefs[Keys.V5_ACTIVE_DRIVING_MODE] ?: "DAILY_DRIVE",
                autoActivateCarModeOnBt = prefs[Keys.V5_AUTO_CAR_MODE_BT] ?: true,
                exitCarModeOnBtDisconnect = prefs[Keys.V5_EXIT_CAR_MODE_BT_DISC] ?: true,
                pauseMusicOnBtDisconnect = prefs[Keys.V5_PAUSE_MUSIC_BT_DISC] ?: true,
                saveDestinationHistory = prefs[Keys.V5_SAVE_DEST_HISTORY] ?: true,
                allowJourneyLocationSnapshot = prefs[Keys.V5_ALLOW_JOURNEY_LOC] ?: false,
                simulationModeEnabled = prefs[Keys.V5_SIMULATION_MODE] ?: false,
                lastConnectedVehicleName = prefs[Keys.V5_LAST_VEHICLE_NAME],
                lastConnectedVehicleAtMs = prefs[Keys.V5_LAST_VEHICLE_TIME] ?: 0L,
                destinationHistoryCsv = prefs[Keys.V5_DEST_HISTORY_CSV] ?: "",
                previousModeBeforeParkingId = prefs[Keys.V5_PREV_MODE_BEFORE_PARKING] ?: "DAILY_DRIVE"
            )
            val updated = transform(current)
            prefs[Keys.V5_ACTIVE_DRIVING_MODE] = updated.activeDrivingModeId
            prefs[Keys.V5_AUTO_CAR_MODE_BT] = updated.autoActivateCarModeOnBt
            prefs[Keys.V5_EXIT_CAR_MODE_BT_DISC] = updated.exitCarModeOnBtDisconnect
            prefs[Keys.V5_PAUSE_MUSIC_BT_DISC] = updated.pauseMusicOnBtDisconnect
            prefs[Keys.V5_SAVE_DEST_HISTORY] = updated.saveDestinationHistory
            prefs[Keys.V5_ALLOW_JOURNEY_LOC] = updated.allowJourneyLocationSnapshot
            prefs[Keys.V5_SIMULATION_MODE] = updated.simulationModeEnabled
            if (updated.lastConnectedVehicleName != null) {
                prefs[Keys.V5_LAST_VEHICLE_NAME] = updated.lastConnectedVehicleName
            } else {
                prefs.remove(Keys.V5_LAST_VEHICLE_NAME)
            }
            prefs[Keys.V5_LAST_VEHICLE_TIME] = updated.lastConnectedVehicleAtMs
            prefs[Keys.V5_DEST_HISTORY_CSV] = updated.destinationHistoryCsv
            prefs[Keys.V5_PREV_MODE_BEFORE_PARKING] = updated.previousModeBeforeParkingId
        }
    }

    suspend fun saveWakeWordPrefs(alwaysReadyEnabled: Boolean, wakeWordEnabled: Boolean, sensitivity: Float) {
        context.monyetDataStore.edit { prefs ->
            prefs[Keys.ALWAYS_READY_ENABLED] = alwaysReadyEnabled
            prefs[Keys.WAKE_WORD_ENABLED] = wakeWordEnabled
            prefs[Keys.WAKE_WORD_SENSITIVITY] = sensitivity.coerceIn(0.25f, 0.98f)
        }
    }

    suspend fun togglePinnedApp(packageName: String) {
        context.monyetDataStore.edit { prefs ->
            val current = prefs[Keys.PINNED_APP_PACKAGES] ?: emptySet()
            prefs[Keys.PINNED_APP_PACKAGES] = if (packageName in current) {
                current - packageName
            } else {
                current + packageName
            }
        }
    }

    suspend fun toggleRegisteredCarBluetooth(deviceIdentifier: String) {
        context.monyetDataStore.edit { prefs ->
            val current = prefs[Keys.REGISTERED_CAR_BT_NAMES] ?: emptySet()
            prefs[Keys.REGISTERED_CAR_BT_NAMES] = if (deviceIdentifier in current) {
                current - deviceIdentifier
            } else {
                current + deviceIdentifier
            }
        }
    }

    suspend fun setDrivingMotionLock(locked: Boolean) {
        context.monyetDataStore.edit { prefs ->
            prefs[Keys.DRIVING_MOTION_LOCK] = locked
        }
    }

    suspend fun saveUpdateDistributionPrefs(repoSlug: String, channelId: String) {
        context.monyetDataStore.edit { prefs ->
            prefs[Keys.UPDATE_GITHUB_REPO] = repoSlug.trim()
            prefs[Keys.UPDATE_RELEASE_CHANNEL] = channelId.trim().ifBlank { "STABLE" }
        }
    }
}

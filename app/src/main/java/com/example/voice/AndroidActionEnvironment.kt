package com.example.voice

import android.content.Context
import com.example.engine.MoodCategory
import com.example.engine.TimeEngine
import com.example.engine.TimePeriod
import com.example.engine.UserPreferenceEngine
import com.example.engine.WeatherRepository
import com.example.launcher.InstalledAppInfo
import com.example.launcher.InstalledAppsRepository
import com.example.music.MediaSessionBridge
import com.example.music.MusicExecutionResult
import com.example.music.MusicProviderRegistry
import com.example.ui.CockpitUiState
import com.example.ui.DriveRoute
import com.example.ui.theme.CockpitThemeMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Concrete Android implementation of [ActionExecutionEnvironment] connecting
 * MONYET AI voice commands directly to DRIVE AI V1/V2/V3 subsystems.
 */
class AndroidActionEnvironment(
    private val context: Context,
    private val stateProvider: () -> CockpitUiState,
    private val timeEngine: TimeEngine,
    private val preferenceEngine: UserPreferenceEngine,
    private val weatherRepository: WeatherRepository,
    private val providerRegistry: MusicProviderRegistry,
    private val appsRepository: InstalledAppsRepository,
    private val onPlayRecommended: suspend (providerOverride: String?, genreOverride: String?, moodOverride: MoodCategory?) -> MusicExecutionResult?,
    private val onActivateCarMode: suspend () -> Unit,
    private val onExitCarMode: () -> Unit,
    private val onNavigateRoute: (DriveRoute) -> Unit,
    private val onSetDrivingMode: suspend (modeId: String?, tripTypeId: String?) -> ActionStepResult = { modeId, _ ->
        ActionStepResult(RegisteredIntent.SET_DRIVING_MODE, "Ubah Mode Berkendara", true, "Mode ${modeId ?: "DAILY_DRIVE"} aktif.")
    },
    private val onStartJourney: suspend (tripTypeId: String?, destinationName: String?) -> ActionStepResult = { trip, _ ->
        ActionStepResult(RegisteredIntent.START_JOURNEY, "Mulai Perjalanan", true, "Perjalanan ${trip ?: "SHORT_TRIP"} dimulai.")
    },
    private val onEndJourney: suspend () -> ActionStepResult = {
        ActionStepResult(RegisteredIntent.END_JOURNEY, "Akhiri Perjalanan", true, "Perjalanan diakhiri.")
    },
    private val onDisableSmartDj: suspend () -> ActionStepResult = {
        ActionStepResult(RegisteredIntent.DISABLE_SMART_DJ, "Nonaktifkan Smart DJ", true, "Smart DJ dimatikan.")
    },
    private val onRecordDestination: suspend (String) -> Unit = {}
) : ActionExecutionEnvironment {

    override suspend fun playMusic(
        mood: MoodCategory?,
        genre: String?,
        timePeriod: TimePeriod?,
        providerId: String?
    ): ActionStepResult {
        val state = stateProvider()
        val targetPeriod = timePeriod ?: timeEngine.getCurrentPeriod(state.preferences.manualHourOverride)
        if (mood != null || timePeriod != null || providerId != null) {
            preferenceEngine.updatePreferences { prefs ->
                prefs.copy(
                    selectedMoodOverride = mood?.id ?: prefs.selectedMoodOverride,
                    manualHourOverride = timePeriod?.startHour ?: prefs.manualHourOverride,
                    defaultProviderId = providerId ?: prefs.defaultProviderId
                )
            }
        }
        if (!genre.isNullOrBlank()) {
            preferenceEngine.recordGenreSelection(genre, targetPeriod)
        }
        val exec = onPlayRecommended(providerId, genre, mood)
        return ActionStepResult(
            intent = RegisteredIntent.PLAY_MUSIC,
            label = RegisteredIntent.PLAY_MUSIC.indonesianTitle,
            success = exec?.success == true,
            detail = exec?.message ?: "Tidak dapat memicu pemutaran musik."
        )
    }

    override suspend fun pauseMusic(): ActionStepResult {
        val ok = MediaSessionBridge.pause(context)
        return ActionStepResult(
            intent = RegisteredIntent.PAUSE_MUSIC,
            label = RegisteredIntent.PAUSE_MUSIC.indonesianTitle,
            success = ok,
            detail = if (ok) "Pemutaran musik dijeda." else "Tidak ada MediaSession aktif untuk dijeda."
        )
    }

    override suspend fun nextTrack(): ActionStepResult {
        val ok = MediaSessionBridge.next(context)
        return ActionStepResult(
            intent = RegisteredIntent.NEXT_TRACK,
            label = RegisteredIntent.NEXT_TRACK.indonesianTitle,
            success = ok,
            detail = if (ok) "Beralih ke lagu berikutnya." else "Gagal melewati lagu; pastikan pemutar musik aktif."
        )
    }

    override suspend fun previousTrack(): ActionStepResult {
        val ok = MediaSessionBridge.previous(context)
        return ActionStepResult(
            intent = RegisteredIntent.PREVIOUS_TRACK,
            label = RegisteredIntent.PREVIOUS_TRACK.indonesianTitle,
            success = ok,
            detail = if (ok) "Kembali ke lagu sebelumnya." else "Tidak ada MediaSession aktif."
        )
    }

    override suspend fun setVolume(absolutePercent: Int?, deltaPercent: Int?): ActionStepResult {
        val resultingPercent = when {
            absolutePercent != null -> MediaSessionBridge.setMediaVolumePercent(context, absolutePercent)
            deltaPercent != null -> MediaSessionBridge.adjustMediaVolumePercent(context, deltaPercent)
            else -> MediaSessionBridge.getMediaVolumePercent(context)
        }
        return ActionStepResult(
            intent = RegisteredIntent.SET_VOLUME,
            label = RegisteredIntent.SET_VOLUME.indonesianTitle,
            success = true,
            detail = "Volume musik diatur ke $resultingPercent%."
        )
    }

    override suspend fun changeMood(mood: MoodCategory?, genre: String?): ActionStepResult {
        val targetMood = mood ?: MoodCategory.RELAXING
        val period = timeEngine.getCurrentPeriod(stateProvider().preferences.manualHourOverride)
        preferenceEngine.updatePreferences { it.copy(selectedMoodOverride = targetMood.id) }
        if (!genre.isNullOrBlank()) {
            preferenceEngine.recordGenreSelection(genre, period)
        }
        val exec = onPlayRecommended(null, genre, targetMood)
        return ActionStepResult(
            intent = RegisteredIntent.CHANGE_MOOD,
            label = RegisteredIntent.CHANGE_MOOD.indonesianTitle,
            success = true,
            detail = "Mood diubah ke ${targetMood.indonesianLabel}. ${exec?.message.orEmpty()}".trim()
        )
    }

    override suspend fun selectMusicProvider(providerId: String?): ActionStepResult {
        val targetId = providerId ?: return ActionStepResult(
            intent = RegisteredIntent.SELECT_MUSIC_PROVIDER,
            label = RegisteredIntent.SELECT_MUSIC_PROVIDER.indonesianTitle,
            success = false,
            detail = "Nama penyedia musik tidak dikenali. Pilih YouTube Music, Spotify, atau Pemutar Lainnya."
        )
        val provider = providerRegistry.getProvider(targetId)
        preferenceEngine.updatePreferences { it.copy(defaultProviderId = provider.id) }
        preferenceEngine.saveVoiceMemory("default_music_app", "Aplikasi Musik Utama", provider.displayName)
        return ActionStepResult(
            intent = RegisteredIntent.SELECT_MUSIC_PROVIDER,
            label = RegisteredIntent.SELECT_MUSIC_PROVIDER.indonesianTitle,
            success = true,
            detail = "Aplikasi musik utama disetel ke ${provider.displayName}."
        )
    }

    override suspend fun activateSmartDj(mood: MoodCategory?): ActionStepResult {
        preferenceEngine.updatePreferences {
            it.copy(
                autoMusicEnabled = true,
                selectedMoodOverride = mood?.id ?: it.selectedMoodOverride
            )
        }
        val exec = onPlayRecommended(null, null, mood)
        return ActionStepResult(
            intent = RegisteredIntent.ACTIVATE_SMART_DJ,
            label = RegisteredIntent.ACTIVATE_SMART_DJ.indonesianTitle,
            success = true,
            detail = "Smart DJ aktif. ${exec?.message ?: "Siap memutar musik cerdas."}"
        )
    }

    override suspend fun openApp(appName: String?): ActionStepResult {
        val query = appName.orEmpty().trim()
        if (query.isBlank()) {
            return ActionStepResult(
                intent = RegisteredIntent.OPEN_APP,
                label = RegisteredIntent.OPEN_APP.indonesianTitle,
                success = false,
                detail = "Sebutkan nama aplikasi yang ingin dibuka."
            )
        }
        val apps: List<InstalledAppInfo> = stateProvider().installedApps.ifEmpty {
            appsRepository.loadLaunchableApps()
        }
        val matched = appsRepository.findBestMatchingApp(query, apps)
            ?: return ActionStepResult(
                intent = RegisteredIntent.OPEN_APP,
                label = RegisteredIntent.OPEN_APP.indonesianTitle,
                success = false,
                detail = "Aplikasi '$query' tidak ditemukan terpasang di perangkat ini."
            )
        val launched = appsRepository.launchApp(matched.packageName)
        return ActionStepResult(
            intent = RegisteredIntent.OPEN_APP,
            label = RegisteredIntent.OPEN_APP.indonesianTitle,
            success = launched,
            detail = if (launched) "Membuka ${matched.label}." else "Gagal membuka ${matched.label}."
        )
    }

    override suspend fun openNavigation(preferredAppName: String?, destinationQuery: String?): ActionStepResult {
        val prefs = stateProvider().preferences
        val targetPackage = when {
            preferredAppName?.contains("waze", ignoreCase = true) == true -> "com.waze"
            preferredAppName?.contains("maps", ignoreCase = true) == true -> "com.google.android.apps.maps"
            else -> prefs.defaultNavigationPackage
        }
        val ok = appsRepository.launchNavigation(targetPackage, destinationQuery)
        if (ok && !destinationQuery.isNullOrBlank()) {
            onRecordDestination(destinationQuery)
        }
        return ActionStepResult(
            intent = RegisteredIntent.OPEN_NAVIGATION,
            label = RegisteredIntent.OPEN_NAVIGATION.indonesianTitle,
            success = ok,
            detail = if (ok) {
                if (destinationQuery.isNullOrBlank()) "Membuka navigasi (${preferredAppName ?: prefs.defaultNavigationLabel})."
                else "Membuka navigasi menuju $destinationQuery."
            } else {
                "Aplikasi navigasi (${preferredAppName ?: prefs.defaultNavigationLabel}) belum terpasang di tablet ini."
            }
        )
    }

    override suspend fun openNavigationCenter(): ActionStepResult {
        onNavigateRoute(DriveRoute.NAVIGATION_CENTER)
        return ActionStepResult(
            intent = RegisteredIntent.OPEN_NAVIGATION_CENTER,
            label = RegisteredIntent.OPEN_NAVIGATION_CENTER.indonesianTitle,
            success = true,
            detail = "Membuka Pusat Navigasi & Perjalanan."
        )
    }

    override suspend fun openMusicApp(providerId: String?): ActionStepResult {
        val targetId = providerId ?: stateProvider().preferences.defaultProviderId
        val provider = providerRegistry.getProvider(targetId)
        val res = provider.openApp(context)
        return ActionStepResult(
            intent = RegisteredIntent.OPEN_MUSIC_APP,
            label = RegisteredIntent.OPEN_MUSIC_APP.indonesianTitle,
            success = res.success,
            detail = res.message
        )
    }

    override suspend fun openSettings(): ActionStepResult {
        if (stateProvider().drivingMotionLock) {
            return ActionStepResult(
                intent = RegisteredIntent.OPEN_SETTINGS,
                label = RegisteredIntent.OPEN_SETTINGS.indonesianTitle,
                success = false,
                detail = "Pengaturan dikunci saat Mode Keselamatan Berkendara aktif."
            )
        }
        onNavigateRoute(DriveRoute.SETTINGS)
        return ActionStepResult(
            intent = RegisteredIntent.OPEN_SETTINGS,
            label = RegisteredIntent.OPEN_SETTINGS.indonesianTitle,
            success = true,
            detail = "Membuka halaman Pengaturan."
        )
    }

    override suspend fun getTimeInfo(): ActionStepResult {
        val prefs = stateProvider().preferences
        val hour = timeEngine.getCurrentHour(prefs.manualHourOverride)
        val period = timeEngine.classifyHour(hour)
        val formatted = if (prefs.manualHourOverride != null) {
            String.format("%02d:00 (Manual)", hour)
        } else {
            SimpleDateFormat("HH:mm", Locale.forLanguageTag("id-ID")).format(Date())
        }
        return ActionStepResult(
            intent = RegisteredIntent.GET_TIME,
            label = RegisteredIntent.GET_TIME.indonesianTitle,
            success = true,
            detail = "Sekarang pukul $formatted, masuk kategori ${period.indonesianLabel}."
        )
    }

    override suspend fun getWeatherInfo(): ActionStepResult {
        val refreshed = weatherRepository.refreshCurrentWeather()
        val temp = refreshed.temperatureCelsius?.let { "${it.toInt()} derajat Celsius" } ?: "suhu belum tersedia"
        val sourceNote = if (refreshed.isOffline) " (data cache offline)" else ""
        return ActionStepResult(
            intent = RegisteredIntent.GET_WEATHER,
            label = RegisteredIntent.GET_WEATHER.indonesianTitle,
            success = true,
            detail = "Cuaca di ${refreshed.locationName} saat ini ${refreshed.condition.indonesianLabel}, $temp$sourceNote."
        )
    }

    override suspend fun getBluetoothStatus(): ActionStepResult {
        val bt = stateProvider().bluetoothStatus
        val msg = when {
            !bt.hasBluetoothPermission -> "Izin Bluetooth belum diberikan."
            !bt.isBluetoothEnabled -> "Bluetooth tablet sedang mati."
            bt.connectedDeviceName != null -> "Bluetooth terhubung ke ${bt.connectedDeviceName}, Car Mode ${if (bt.isCarModeActive) "aktif" else "siaga"}."
            else -> "Bluetooth aktif dengan ${bt.pairedDevices.size} perangkat terdaftar, belum tersambung ke head-unit mobil."
        }
        return ActionStepResult(
            intent = RegisteredIntent.GET_BLUETOOTH_STATUS,
            label = RegisteredIntent.GET_BLUETOOTH_STATUS.indonesianTitle,
            success = true,
            detail = msg
        )
    }

    override suspend fun getPlaybackStatus(): ActionStepResult {
        val snap = stateProvider().mediaSnapshot
        val rec = stateProvider().recommendation
        val msg = when {
            !snap.trackTitle.isNullOrBlank() -> {
                val statusWord = if (snap.isPlaying) "Sedang memutar" else "Dijeda"
                "$statusWord: ${snap.trackTitle}${snap.artist?.let { " oleh $it" }.orEmpty()}."
            }
            snap.isAudioActiveFallback -> "Audio sedang aktif dari pemutar musik, aktifkan Akses Notifikasi untuk melihat judul lagu."
            rec != null -> "Belum ada lagu aktif. Rekomendasi Smart DJ saat ini adalah ${rec.recommendedGenre} (${rec.selectedMood.indonesianLabel})."
            else -> "Belum ada pemutaran musik yang aktif."
        }
        return ActionStepResult(
            intent = RegisteredIntent.GET_PLAYBACK_STATUS,
            label = RegisteredIntent.GET_PLAYBACK_STATUS.indonesianTitle,
            success = true,
            detail = msg
        )
    }

    override suspend fun goHome(): ActionStepResult {
        onNavigateRoute(DriveRoute.DASHBOARD)
        return ActionStepResult(
            intent = RegisteredIntent.GO_HOME,
            label = RegisteredIntent.GO_HOME.indonesianTitle,
            success = true,
            detail = "Kembali ke layar utama launcher."
        )
    }

    override suspend fun changeTheme(themeMode: String?): ActionStepResult {
        val resolved = CockpitThemeMode.fromId(themeMode)
        preferenceEngine.updatePreferences { it.copy(cockpitThemeMode = resolved.id) }
        return ActionStepResult(
            intent = RegisteredIntent.CHANGE_THEME,
            label = RegisteredIntent.CHANGE_THEME.indonesianTitle,
            success = true,
            detail = "Tema kokpit diubah ke ${resolved.label}."
        )
    }

    override suspend fun showDashboard(): ActionStepResult {
        onNavigateRoute(DriveRoute.DASHBOARD)
        return ActionStepResult(
            intent = RegisteredIntent.SHOW_DASHBOARD,
            label = RegisteredIntent.SHOW_DASHBOARD.indonesianTitle,
            success = true,
            detail = "Menampilkan Dashboard DRIVE AI."
        )
    }

    override suspend fun setCarMode(enabled: Boolean): ActionStepResult {
        if (enabled) {
            onActivateCarMode()
            return ActionStepResult(
                intent = RegisteredIntent.ENABLE_CAR_MODE,
                label = RegisteredIntent.ENABLE_CAR_MODE.indonesianTitle,
                success = true,
                detail = "Car Mode diaktifkan."
            )
        } else {
            onExitCarMode()
            return ActionStepResult(
                intent = RegisteredIntent.DISABLE_CAR_MODE,
                label = RegisteredIntent.DISABLE_CAR_MODE.indonesianTitle,
                success = true,
                detail = "Car Mode dimatikan dan kembali ke Dashboard."
            )
        }
    }

    override suspend fun setAutoMusic(enabled: Boolean): ActionStepResult {
        preferenceEngine.updatePreferences {
            it.copy(
                autoMusicEnabled = enabled,
                allowAutoPlaylistSwitch = if (!enabled) false else it.allowAutoPlaylistSwitch
            )
        }
        return ActionStepResult(
            intent = if (enabled) RegisteredIntent.ENABLE_AUTO_MUSIC else RegisteredIntent.DISABLE_AUTO_MUSIC,
            label = if (enabled) "Aktifkan Musik Otomatis" else "Matikan Musik Otomatis",
            success = true,
            detail = if (enabled) "Pemutaran musik otomatis diaktifkan." else "Musik otomatis dan pergantian playlist otomatis dimatikan."
        )
    }

    override suspend fun rememberPreference(
        key: String?,
        value: String?,
        providerId: String?,
        genre: String?,
        appName: String?
    ): ActionStepResult {
        val cleanKey = key?.trim()?.lowercase().orEmpty()
        if (cleanKey == "default_music_app" || !providerId.isNullOrBlank()) {
            val targetId = providerId ?: value ?: "yt_music_morphe"
            val provider = providerRegistry.getProvider(targetId)
            preferenceEngine.updatePreferences { it.copy(defaultProviderId = provider.id) }
            preferenceEngine.saveVoiceMemory("default_music_app", "Aplikasi Musik Utama", provider.displayName)
            return ActionStepResult(
                intent = RegisteredIntent.REMEMBER_PREFERENCE,
                label = RegisteredIntent.REMEMBER_PREFERENCE.indonesianTitle,
                success = true,
                detail = "Saya ingat aplikasi musik utama Anda adalah ${provider.displayName}."
            )
        }

        if (cleanKey == "default_navigation_app" || appName?.contains("waze", true) == true || appName?.contains("maps", true) == true) {
            val isWaze = (value ?: appName).orEmpty().contains("waze", ignoreCase = true)
            val pkg = if (isWaze) "com.waze" else "com.google.android.apps.maps"
            val label = if (isWaze) "Waze" else "Google Maps"
            preferenceEngine.updatePreferences {
                it.copy(defaultNavigationPackage = pkg, defaultNavigationLabel = label)
            }
            preferenceEngine.saveVoiceMemory("default_navigation_app", "Aplikasi Navigasi Utama", label)
            return ActionStepResult(
                intent = RegisteredIntent.REMEMBER_PREFERENCE,
                label = RegisteredIntent.REMEMBER_PREFERENCE.indonesianTitle,
                success = true,
                detail = "Aplikasi navigasi utama Anda disimpan ke $label."
            )
        }

        val finalValue = value ?: genre ?: "Musik Pilihan"
        val period = timeEngine.getCurrentPeriod(stateProvider().preferences.manualHourOverride)
        preferenceEngine.recordGenreSelection(finalValue, period)
        preferenceEngine.saveVoiceMemory("favorite_music", "Musik Favorit", finalValue)
        return ActionStepResult(
            intent = RegisteredIntent.REMEMBER_PREFERENCE,
            label = RegisteredIntent.REMEMBER_PREFERENCE.indonesianTitle,
            success = true,
            detail = "Preferensi musik favorit '$finalValue' sudah disimpan."
        )
    }

    override suspend fun resetMusicPreferences(): ActionStepResult {
        preferenceEngine.resetAllPreferences()
        return ActionStepResult(
            intent = RegisteredIntent.RESET_MUSIC_PREFERENCES,
            label = RegisteredIntent.RESET_MUSIC_PREFERENCES.indonesianTitle,
            success = true,
            detail = "Semua preferensi musik dan memori suara telah direset ke default."
        )
    }

    override suspend fun setDrivingMode(modeId: String?, tripTypeId: String?): ActionStepResult {
        return onSetDrivingMode(modeId, tripTypeId)
    }

    override suspend fun startJourney(tripTypeId: String?, destinationName: String?): ActionStepResult {
        return onStartJourney(tripTypeId, destinationName)
    }

    override suspend fun endJourney(): ActionStepResult {
        return onEndJourney()
    }

    override suspend fun openAutomationCenter(): ActionStepResult {
        if (stateProvider().drivingMotionLock) {
            return ActionStepResult(
                intent = RegisteredIntent.OPEN_AUTOMATION_CENTER,
                label = RegisteredIntent.OPEN_AUTOMATION_CENTER.indonesianTitle,
                success = false,
                detail = "Automation Center dikunci saat Mode Keselamatan Berkendara aktif."
            )
        }
        onNavigateRoute(DriveRoute.AUTOMATION_CENTER)
        return ActionStepResult(
            intent = RegisteredIntent.OPEN_AUTOMATION_CENTER,
            label = RegisteredIntent.OPEN_AUTOMATION_CENTER.indonesianTitle,
            success = true,
            detail = "Membuka Pusat Otomatisasi."
        )
    }

    override suspend fun disableSmartDj(): ActionStepResult {
        return onDisableSmartDj()
    }

    override suspend fun getAssistantStatus(): ActionStepResult {
        val state = stateProvider()
        val rec = state.recommendation
        val bt = state.bluetoothStatus
        val mode = state.smartDashboard.activeMode.displayName
        val msg = "MONYET AI siap ($mode). Rekomendasi ${rec?.recommendedGenre ?: "Pop"} (${rec?.selectedMood?.indonesianLabel ?: "Santai"}), Car Mode ${if (bt.isCarModeActive) "aktif" else "siaga"}."
        return ActionStepResult(
            intent = RegisteredIntent.SHOW_STATUS,
            label = RegisteredIntent.SHOW_STATUS.indonesianTitle,
            success = true,
            detail = msg
        )
    }
}

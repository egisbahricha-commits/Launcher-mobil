package com.example.automation

import com.example.engine.MoodCategory

enum class SmartCarMode(
    val id: String,
    val displayName: String,
    val subtitle: String,
    val defaultThemeId: String,
    val defaultMood: MoodCategory,
    val defaultGenre: String,
    val defaultTtsVolume: Int,
    val defaultMediaVolume: Int,
    val defaultAutoDj: Boolean,
    val defaultAiStandby: Boolean,
    val defaultWidgetsCsv: String
) {
    DAILY_DRIVE(
        id = "DAILY_DRIVE",
        displayName = "Daily Drive",
        subtitle = "Komuter harian seimbang",
        defaultThemeId = "VIOLET_COCKPIT",
        defaultMood = MoodCategory.HAPPY,
        defaultGenre = "Pop",
        defaultTtsVolume = 85,
        defaultMediaVolume = 65,
        defaultAutoDj = true,
        defaultAiStandby = true,
        defaultWidgetsCsv = "WEATHER,MUSIC,NAVIGATION,JOURNEY,AI_STATUS,SHORTCUTS"
    ),
    LONG_JOURNEY(
        id = "LONG_JOURNEY",
        displayName = "Long Journey",
        subtitle = "Perjalanan jauh & antar kota",
        defaultThemeId = "VIOLET_COCKPIT",
        defaultMood = MoodCategory.ROAD_TRIP,
        defaultGenre = "Road Trip",
        defaultTtsVolume = 90,
        defaultMediaVolume = 70,
        defaultAutoDj = true,
        defaultAiStandby = true,
        defaultWidgetsCsv = "NAVIGATION,JOURNEY,MUSIC,WEATHER,AI_STATUS,SHORTCUTS"
    ),
    NIGHT_DRIVE(
        id = "NIGHT_DRIVE",
        displayName = "Night Drive",
        subtitle = "Tema malam nyaman & suara lembut",
        defaultThemeId = "AMBER_CRUISE",
        defaultMood = MoodCategory.NIGHT_DRIVE,
        defaultGenre = "Chillwave",
        defaultTtsVolume = 75,
        defaultMediaVolume = 55,
        defaultAutoDj = true,
        defaultAiStandby = true,
        defaultWidgetsCsv = "WEATHER,MUSIC,NAVIGATION,JOURNEY,AI_STATUS"
    ),
    RAINY_DRIVE(
        id = "RAINY_DRIVE",
        displayName = "Rainy Drive",
        subtitle = "Kondisi hujan tenang & fokus",
        defaultThemeId = "MIDNIGHT_TEAL",
        defaultMood = MoodCategory.RAINY_DAY,
        defaultGenre = "Acoustic",
        defaultTtsVolume = 85,
        defaultMediaVolume = 60,
        defaultAutoDj = true,
        defaultAiStandby = true,
        defaultWidgetsCsv = "WEATHER,MUSIC,NAVIGATION,JOURNEY,AI_STATUS"
    ),
    RELAX_DRIVE(
        id = "RELAX_DRIVE",
        displayName = "Relax Drive",
        subtitle = "Santai menikmati perjalanan",
        defaultThemeId = "VIOLET_COCKPIT",
        defaultMood = MoodCategory.RELAXING,
        defaultGenre = "Lo-fi",
        defaultTtsVolume = 80,
        defaultMediaVolume = 55,
        defaultAutoDj = true,
        defaultAiStandby = true,
        defaultWidgetsCsv = "MUSIC,WEATHER,JOURNEY,NAVIGATION,AI_STATUS"
    ),
    FOCUS_DRIVE(
        id = "FOCUS_DRIVE",
        displayName = "Focus Drive",
        subtitle = "Minim gangguan & kontras tinggi",
        defaultThemeId = "HIGH_CONTRAST",
        defaultMood = MoodCategory.FOCUS,
        defaultGenre = "Instrumental",
        defaultTtsVolume = 70,
        defaultMediaVolume = 45,
        defaultAutoDj = false,
        defaultAiStandby = true,
        defaultWidgetsCsv = "NAVIGATION,AI_STATUS,JOURNEY"
    ),
    PARKING_MODE(
        id = "PARKING_MODE",
        displayName = "Parking Mode",
        subtitle = "Kendaraan berhenti • semua pengaturan terbuka",
        defaultThemeId = "VIOLET_COCKPIT",
        defaultMood = MoodCategory.ACOUSTIC,
        defaultGenre = "Acoustic",
        defaultTtsVolume = 85,
        defaultMediaVolume = 50,
        defaultAutoDj = false,
        defaultAiStandby = false,
        defaultWidgetsCsv = "WEATHER,MUSIC,NAVIGATION,JOURNEY,AI_STATUS,SHORTCUTS"
    );

    companion object {
        fun fromId(raw: String?): SmartCarMode {
            if (raw.isNullOrBlank()) return DAILY_DRIVE
            return entries.firstOrNull { it.id.equals(raw.trim(), ignoreCase = true) } ?: DAILY_DRIVE
        }
    }
}

enum class JourneyTripType(
    val id: String,
    val displayName: String,
    val defaultMood: MoodCategory,
    val defaultGenre: String,
    val targetVolumePercent: Int,
    val description: String
) {
    SHORT_TRIP(
        id = "SHORT_TRIP",
        displayName = "Perjalanan Singkat",
        defaultMood = MoodCategory.HAPPY,
        defaultGenre = "Pop",
        targetVolumePercent = 65,
        description = "Rute harian atau dalam kota 10–30 menit"
    ),
    LONG_TRIP(
        id = "LONG_TRIP",
        displayName = "Perjalanan Jauh",
        defaultMood = MoodCategory.ROAD_TRIP,
        defaultGenre = "Road Trip",
        targetVolumePercent = 70,
        description = "Tol dan perjalanan antar kota durasi panjang"
    ),
    NIGHT_TRIP(
        id = "NIGHT_TRIP",
        displayName = "Perjalanan Malam",
        defaultMood = MoodCategory.NIGHT_DRIVE,
        defaultGenre = "Lo-fi",
        targetVolumePercent = 55,
        description = "Berkendara malam hari dengan ritme lembut"
    ),
    RAINY_TRIP(
        id = "RAINY_TRIP",
        displayName = "Perjalanan Hujan",
        defaultMood = MoodCategory.RAINY_DAY,
        defaultGenre = "Acoustic",
        targetVolumePercent = 60,
        description = "Suasana hujan yang hangat dan fokus"
    ),
    RELAX_TRIP(
        id = "RELAX_TRIP",
        displayName = "Perjalanan Santai",
        defaultMood = MoodCategory.RELAXING,
        defaultGenre = "Jazz",
        targetVolumePercent = 55,
        description = "Berkendara santai akhir pekan"
    );

    companion object {
        fun fromId(raw: String?): JourneyTripType {
            if (raw.isNullOrBlank()) return SHORT_TRIP
            return entries.firstOrNull { it.id.equals(raw.trim(), ignoreCase = true) } ?: SHORT_TRIP
        }
    }
}

enum class DashboardWidgetType(val id: String, val label: String) {
    WEATHER("WEATHER", "Cuaca"),
    MUSIC("MUSIC", "Musik & Smart DJ"),
    NAVIGATION("NAVIGATION", "Navigasi"),
    JOURNEY("JOURNEY", "Perjalanan Aktif"),
    AI_STATUS("AI_STATUS", "MONYET AI"),
    SHORTCUTS("SHORTCUTS", "Pintasan Aplikasi");

    companion object {
        fun parseCsv(csv: String): Set<DashboardWidgetType> {
            return csv.split(",")
                .mapNotNull { token -> entries.firstOrNull { it.id.equals(token.trim(), ignoreCase = true) } }
                .toSet()
        }
    }
}

enum class AutomationTriggerType(val id: String, val label: String) {
    BLUETOOTH_CONNECTED("BLUETOOTH_CONNECTED", "Bluetooth Kendaraan Terhubung"),
    BLUETOOTH_DISCONNECTED("BLUETOOTH_DISCONNECTED", "Bluetooth Kendaraan Terputus"),
    CAR_MODE_ACTIVATED("CAR_MODE_ACTIVATED", "Car Mode Aktif"),
    DRIVING_MODE_CHANGED("DRIVING_MODE_CHANGED", "Mode Berkendara Berubah"),
    WEATHER_CHANGED("WEATHER_CHANGED", "Cuaca Berubah"),
    TIME_WINDOW("TIME_WINDOW", "Rentang Jam Aktif"),
    VOICE_COMMAND("VOICE_COMMAND", "Perintah Suara Hey Monyet");

    companion object {
        fun fromId(raw: String?): AutomationTriggerType =
            entries.firstOrNull { it.id.equals(raw?.trim(), ignoreCase = true) } ?: DRIVING_MODE_CHANGED
    }
}

enum class AutomationActionType(val id: String, val label: String) {
    ACTIVATE_CAR_MODE("ACTIVATE_CAR_MODE", "Aktifkan Car Mode"),
    EXIT_CAR_MODE("EXIT_CAR_MODE", "Keluar ke Mode Biasa"),
    SET_DRIVING_MODE("SET_DRIVING_MODE", "Ubah Smart Car Mode"),
    START_SMART_DJ("START_SMART_DJ", "Jalankan Smart DJ"),
    PAUSE_MUSIC("PAUSE_MUSIC", "Jeda Musik"),
    CHANGE_THEME("CHANGE_THEME", "Ubah Tema Kokpit"),
    OPEN_NAVIGATION("OPEN_NAVIGATION", "Buka Navigasi"),
    SET_TTS_VOLUME("SET_TTS_VOLUME", "Atur Volume Suara AI");

    companion object {
        fun fromId(raw: String?): AutomationActionType =
            entries.firstOrNull { it.id.equals(raw?.trim(), ignoreCase = true) } ?: SET_DRIVING_MODE
    }
}

enum class NetworkConnectivityStatus(val id: String, val indonesianLabel: String, val isConnected: Boolean) {
    ONLINE_WIFI("ONLINE_WIFI", "Wi-Fi Online", true),
    ONLINE_CELLULAR("ONLINE_CELLULAR", "Seluler Online", true),
    ONLINE_OTHER("ONLINE_OTHER", "Internet Aktif", true),
    OFFLINE("OFFLINE", "Offline", false)
}

data class NavigationAppCandidate(
    val packageName: String,
    val label: String,
    val isInstalled: Boolean
)

data class SmartDashboardState(
    val activeMode: SmartCarMode = SmartCarMode.DAILY_DRIVE,
    val visibleWidgets: Set<DashboardWidgetType> = DashboardWidgetType.entries.toSet(),
    val recommendedThemeId: String = SmartCarMode.DAILY_DRIVE.defaultThemeId,
    val modeBannerText: String = "Daily Drive",
    val isSafetySimplifiedUi: Boolean = false,
    val networkStatus: NetworkConnectivityStatus = NetworkConnectivityStatus.OFFLINE,
    val activeJourneyElapsedSeconds: Long? = null,
    val activeJourneyTitle: String? = null
)

data class PendingConfirmationRequest(
    val id: Long = System.currentTimeMillis(),
    val title: String,
    val message: String,
    val confirmActionLabel: String = "Ya, Terapkan",
    val onConfirmTag: String = ""
)

package com.example.voice

import com.example.engine.MoodCategory
import com.example.engine.TimePeriod
import com.example.engine.WeatherCondition

enum class AssistantInteractionState(val indonesianLabel: String) {
    IDLE("Non-Siaga (Push-to-Talk)"),
    STANDBY("Standby • Siap dipanggil \"Hey Monyet\""),
    WAKE_WORD_DETECTED("Wake Word \"Hey Monyet\" Terdeteksi!"),
    LISTENING("Listening • Mendengarkan perintah..."),
    PROCESSING("Processing • Memahami perintah..."),
    EXECUTING("Executing • Menjalankan tindakan..."),
    SPEAKING("Speaking • Memberikan respons..."),
    ERROR("Error • Gangguan mikrofon / suara"),
    DISABLED("AI Nonaktif")
}

enum class WakeWordServiceHealth(val indonesianLabel: String) {
    STOPPED("Layanan tidak aktif"),
    RUNNING("Siaga aktif di foreground"),
    PAUSED_FOR_STT("Dijeda untuk pengenalan perintah"),
    PAUSED_MIC_CONFLICT("Mikrofon dipakai aplikasi lain"),
    SYSTEM_RESTRICTED("Dibatasi Android (gunakan Push-to-Talk)"),
    NEEDS_USER_RESUME("Ketuk untuk mengaktifkan ulang Always Ready")
}

enum class MicOwnership {
    NONE,
    WAKE_WORD_AUDIO_RECORD,
    STT_SPEECH_RECOGNIZER,
    EXTERNAL_CONFLICT
}

enum class BluetoothDisconnectBehavior(val id: String, val indonesianLabel: String) {
    PAUSE_WAKE_WORD("PAUSE_WAKE_WORD", "Nonaktifkan Wake Word (Hemat Baterai)"),
    KEEP_STANDBY("KEEP_STANDBY", "Tetap Standby jika Always Ready Aktif")
    ;

    companion object {
        fun fromId(id: String?): BluetoothDisconnectBehavior {
            return entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: PAUSE_WAKE_WORD
        }
    }
}

data class VoiceSessionConfig(
    val alwaysReadyEnabled: Boolean = false,
    val wakeWordEnabled: Boolean = true,
    val pushToTalkEnabled: Boolean = true,
    val sensitivity: Float = 0.7f,
    val languageTag: String = "id-ID",
    val voiceResponseEnabled: Boolean = true,
    val listeningTimeoutMs: Long = 7_000L,
    val carBluetoothStandbyEnabled: Boolean = true,
    val bluetoothDisconnectBehavior: BluetoothDisconnectBehavior = BluetoothDisconnectBehavior.PAUSE_WAKE_WORD
)

enum class CommandCategory(val label: String) {
    MUSIC("Musik"),
    APPLICATION("Aplikasi"),
    INFORMATION("Informasi"),
    LAUNCHER("Launcher"),
    AUTOMATION("Otomatisasi"),
    MEMORY("Memori Personal"),
    SYSTEM("Sistem")
}

enum class RegisteredIntent(
    val category: CommandCategory,
    val indonesianTitle: String,
    val safeWhileDriving: Boolean = true
) {
    // MUSIC
    PLAY_MUSIC(CommandCategory.MUSIC, "Putar Musik"),
    PAUSE_MUSIC(CommandCategory.MUSIC, "Jeda Musik"),
    NEXT_TRACK(CommandCategory.MUSIC, "Lagu Berikutnya"),
    PREVIOUS_TRACK(CommandCategory.MUSIC, "Lagu Sebelumnya"),
    SET_VOLUME(CommandCategory.MUSIC, "Atur Volume"),
    CHANGE_MOOD(CommandCategory.MUSIC, "Ubah Mood Musik"),
    SELECT_MUSIC_PROVIDER(CommandCategory.MUSIC, "Pilih Aplikasi Musik"),
    ACTIVATE_SMART_DJ(CommandCategory.MUSIC, "Aktifkan Smart DJ"),
    DISABLE_SMART_DJ(CommandCategory.MUSIC, "Nonaktifkan Smart DJ"),

    // APPLICATION
    OPEN_APP(CommandCategory.APPLICATION, "Buka Aplikasi"),
    OPEN_NAVIGATION(CommandCategory.APPLICATION, "Buka Navigasi"),
    OPEN_NAVIGATION_CENTER(CommandCategory.APPLICATION, "Buka Pusat Navigasi"),
    OPEN_MUSIC_APP(CommandCategory.APPLICATION, "Buka Aplikasi Musik"),
    OPEN_SETTINGS(CommandCategory.APPLICATION, "Buka Pengaturan", safeWhileDriving = false),

    // INFORMATION
    GET_TIME(CommandCategory.INFORMATION, "Cek Waktu"),
    GET_WEATHER(CommandCategory.INFORMATION, "Cek Cuaca"),
    GET_BLUETOOTH_STATUS(CommandCategory.INFORMATION, "Status Bluetooth"),
    GET_PLAYBACK_STATUS(CommandCategory.INFORMATION, "Status Pemutaran"),

    // LAUNCHER
    GO_HOME(CommandCategory.LAUNCHER, "Kembali ke Beranda"),
    CHANGE_THEME(CommandCategory.LAUNCHER, "Ubah Tema"),
    SHOW_DASHBOARD(CommandCategory.LAUNCHER, "Tampilkan Dashboard"),

    // AUTOMATION
    ENABLE_CAR_MODE(CommandCategory.AUTOMATION, "Aktifkan Car Mode"),
    DISABLE_CAR_MODE(CommandCategory.AUTOMATION, "Matikan Car Mode"),
    ENABLE_AUTO_MUSIC(CommandCategory.AUTOMATION, "Aktifkan Musik Otomatis"),
    DISABLE_AUTO_MUSIC(CommandCategory.AUTOMATION, "Matikan Musik Otomatis"),
    SET_DRIVING_MODE(CommandCategory.AUTOMATION, "Ubah Mode Berkendara"),
    START_JOURNEY(CommandCategory.AUTOMATION, "Mulai Perjalanan"),
    END_JOURNEY(CommandCategory.AUTOMATION, "Akhiri Perjalanan"),
    OPEN_AUTOMATION_CENTER(CommandCategory.AUTOMATION, "Buka Pusat Otomatisasi", safeWhileDriving = false),

    // MEMORY
    REMEMBER_PREFERENCE(CommandCategory.MEMORY, "Simpan Memori Preferensi"),
    RESET_MUSIC_PREFERENCES(CommandCategory.MEMORY, "Reset Preferensi Musik"),

    // SYSTEM / FALLBACK
    SHOW_STATUS(CommandCategory.SYSTEM, "Status MONYET AI"),
    UNSUPPORTED(CommandCategory.SYSTEM, "Perintah Tidak Didukung");

    companion object {
        fun fromName(raw: String?): RegisteredIntent? {
            if (raw.isNullOrBlank()) return null
            return entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) }
        }
    }
}

data class VoiceActionCommand(
    val intent: RegisteredIntent,
    val mood: MoodCategory? = null,
    val genre: String? = null,
    val volumePercent: Int? = null,
    val volumeDelta: Int? = null,
    val appName: String? = null,
    val providerId: String? = null,
    val themeMode: String? = null,
    val timePeriod: TimePeriod? = null,
    val weatherCondition: WeatherCondition? = null,
    val destinationQuery: String? = null,
    val memoryKey: String? = null,
    val memoryValue: String? = null,
    val drivingModeId: String? = null,
    val tripTypeId: String? = null,
    val rawClause: String = ""
)

data class ValidatedVoicePlan(
    val originalTranscript: String,
    val actions: List<VoiceActionCommand>,
    val spokenReplyId: String,
    val isValidated: Boolean,
    val usedOfflineParser: Boolean = false,
    val usedContextFollowUp: Boolean = false,
    val rejectedReason: String? = null
)

data class ActionStepResult(
    val intent: RegisteredIntent,
    val label: String,
    val success: Boolean,
    val detail: String
)

data class ExecutionReport(
    val steps: List<ActionStepResult>,
    val overallSuccess: Boolean,
    val hasPartialFailure: Boolean,
    val spokenSummary: String
)

data class TtsVoiceSettings(
    val enabled: Boolean = true,
    val speechRate: Float = 1.0f,
    val volumePercent: Int = 85,
    val pauseMs: Long = 300L
)

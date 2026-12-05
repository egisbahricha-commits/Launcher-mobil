package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "MusicPreferences")
data class MusicPreferencesEntity(
    @PrimaryKey val id: Int = 1,
    val autoMusicEnabled: Boolean = true,
    val weatherRecEnabled: Boolean = true,
    val timeRecEnabled: Boolean = true,
    val moodDetectionEnabled: Boolean = true,
    val learningEnabled: Boolean = true,
    val personalizationEnabled: Boolean = true,
    val aiEnabled: Boolean = true,
    val bluetoothAutoPlay: Boolean = true,
    val allowAutoPlaylistSwitch: Boolean = false,
    val defaultProviderId: String = "yt_music_morphe",
    val initialVolumePercent: Int = 65,
    val weightPreference: Int = 35,
    val weightMood: Int = 30,
    val weightTime: Int = 20,
    val weightWeather: Int = 15,
    val manualHourOverride: Int? = null,
    val preferredCarBluetoothAddressesCsv: String = "",
    val selectedMoodOverride: String? = null,
    val updatedAtEpochMs: Long = System.currentTimeMillis(),
    // V3 Advanced Voice & Personalization Columns
    val defaultNavigationPackage: String = "com.google.android.apps.maps",
    val defaultNavigationLabel: String = "Google Maps",
    val ttsSpeechRate: Float = 1.0f,
    val ttsVolumePercent: Int = 85,
    val ttsPauseMs: Long = 300L,
    val wakeWordContinuousEnabled: Boolean = false,
    val wakeWordSensitivity: Float = 0.7f,
    val cockpitThemeMode: String = "VIOLET_COCKPIT",
    // V4 Always-Ready & Wake Word Columns
    val alwaysReadyEnabled: Boolean = false,
    val wakeWordEnabled: Boolean = true,
    val pushToTalkEnabled: Boolean = true,
    val voiceLanguageTag: String = "id-ID",
    val listeningTimeoutMs: Long = 7000L,
    val autoWakeWordOnCarBluetooth: Boolean = true,
    val bluetoothDisconnectBehavior: String = "PAUSE_WAKE_WORD"
)

@Entity(tableName = "VoiceMemory")
data class VoiceMemoryEntity(
    @PrimaryKey val memoryKey: String,
    val memoryLabel: String,
    val memoryValue: String,
    val updatedAtEpochMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "ListeningHistory")
data class ListeningHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val trackTitle: String,
    val artist: String,
    val genre: String,
    val mood: String,
    val timeSlot: String,
    val weatherCondition: String,
    val providerId: String,
    val wasSkipped: Boolean = false,
    val playedAtEpochMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "GenrePreferences")
data class GenrePreferencesEntity(
    @PrimaryKey val id: String,
    val genre: String,
    val timeSlot: String,
    val affinityScore: Double = 50.0,
    val playCount: Int = 0,
    val skipCount: Int = 0,
    val lastSelectedEpochMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "MoodPreferences")
data class MoodPreferencesEntity(
    @PrimaryKey val id: String,
    val mood: String,
    val preferredGenre: String,
    val affinityScore: Double = 50.0,
    val selectionCount: Int = 0,
    val lastSelectedEpochMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "TimePreferences")
data class TimePreferencesEntity(
    @PrimaryKey val timeSlot: String,
    val startHour: Int,
    val endHour: Int,
    val configuredGenresCsv: String,
    val autoPlayEnabled: Boolean = true
)

@Entity(tableName = "PlaylistPreferences")
data class PlaylistPreferencesEntity(
    @PrimaryKey val id: String,
    val title: String,
    val providerId: String,
    val deepLinkUri: String = "",
    val genre: String,
    val mood: String,
    val playCount: Int = 0,
    val isFavorite: Boolean = false,
    val lastPlayedEpochMs: Long = 0L
)

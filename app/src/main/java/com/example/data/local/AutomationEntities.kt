package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "VehicleProfiles")
data class VehicleProfileEntity(
    @PrimaryKey val id: String,
    val name: String,
    val bluetoothAddress: String,
    val defaultDrivingModeId: String = "DAILY_DRIVE",
    val autoActivateCarMode: Boolean = true,
    val isFavoriteVehicle: Boolean = true,
    val lastConnectedAtEpochMs: Long = 0L
)

@Entity(tableName = "DrivingModes")
data class DrivingModeConfigEntity(
    @PrimaryKey val modeId: String,
    val displayName: String,
    val cockpitThemeMode: String,
    val preferredMoodId: String,
    val preferredGenre: String,
    val preferredNavigationPackage: String,
    val preferredNavigationLabel: String,
    val ttsVolumePercent: Int,
    val mediaVolumePercent: Int,
    val autoSmartDjEnabled: Boolean,
    val aiStandbyEnabled: Boolean,
    val dashboardWidgetsCsv: String,
    val updatedAtEpochMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "AutomationRules")
data class AutomationRuleEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String,
    val triggerType: String,
    val triggerValue: String = "",
    val conditionModeId: String? = null,
    val activeStartHour: Int? = null,
    val activeEndHour: Int? = null,
    val requiresAutoMusicOn: Boolean = false,
    val actionType: String,
    val actionParam: String = "",
    val priority: Int = 50,
    val isEnabled: Boolean = true,
    val isBuiltIn: Boolean = true,
    val requiresConfirmation: Boolean = false
)

@Entity(tableName = "AutomationHistory")
data class AutomationHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val ruleId: String,
    val ruleName: String,
    val triggerSource: String,
    val actionSummary: String,
    val success: Boolean,
    val isSimulated: Boolean = false,
    val executedAtEpochMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "JourneyHistory")
data class JourneyHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val modeId: String,
    val tripType: String,
    val title: String,
    val destinationName: String = "",
    val notes: String = "",
    val startedAtEpochMs: Long,
    val endedAtEpochMs: Long? = null,
    val durationSeconds: Long = 0L,
    val locationCitySnapshot: String? = null,
    val isActive: Boolean = true
)

@Entity(tableName = "FavoriteDestinations")
data class FavoriteDestinationEntity(
    @PrimaryKey val id: String,
    val label: String,
    val queryOrAddress: String,
    val preferredNavPackage: String = "com.google.android.apps.maps",
    val category: String = "FAVORITE",
    val lastUsedAtEpochMs: Long = 0L
)

@Entity(tableName = "JourneyMusicProfiles")
data class JourneyMusicProfileEntity(
    @PrimaryKey val tripType: String,
    val displayName: String,
    val preferredMoodId: String,
    val preferredGenre: String,
    val preferredProviderId: String = "yt_music_morphe",
    val targetMediaVolumePercent: Int = 65,
    val description: String = ""
)

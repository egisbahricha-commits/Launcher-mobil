package com.example.automation

import com.example.data.local.AutomationDao
import com.example.data.local.DrivingModeConfigEntity

/**
 * Manages the 7 Smart Car Modes and per-mode user customization in Room.
 */
class SmartCarModeManager {

    fun defaultModeConfigs(): List<DrivingModeConfigEntity> {
        return SmartCarMode.entries.map { mode ->
            DrivingModeConfigEntity(
                modeId = mode.id,
                displayName = mode.displayName,
                cockpitThemeMode = mode.defaultThemeId,
                preferredMoodId = mode.defaultMood.id,
                preferredGenre = mode.defaultGenre,
                preferredNavigationPackage = "com.google.android.apps.maps",
                preferredNavigationLabel = "Google Maps",
                ttsVolumePercent = mode.defaultTtsVolume,
                mediaVolumePercent = mode.defaultMediaVolume,
                autoSmartDjEnabled = mode.defaultAutoDj,
                aiStandbyEnabled = mode.defaultAiStandby,
                dashboardWidgetsCsv = mode.defaultWidgetsCsv
            )
        }
    }

    suspend fun ensureSeeded(dao: AutomationDao): List<DrivingModeConfigEntity> {
        val existing = dao.getDrivingModesOnce()
        val existingIds = existing.map { it.modeId }.toSet()
        val missing = defaultModeConfigs().filter { it.modeId !in existingIds }
        if (missing.isNotEmpty()) {
            dao.upsertDrivingModes(missing)
            return dao.getDrivingModesOnce()
        }
        return existing
    }

    fun resolveConfig(
        mode: SmartCarMode,
        storedConfigs: List<DrivingModeConfigEntity>
    ): DrivingModeConfigEntity {
        return storedConfigs.firstOrNull { it.modeId == mode.id }
            ?: defaultModeConfigs().first { it.modeId == mode.id }
    }

    suspend fun saveModeConfig(dao: AutomationDao, config: DrivingModeConfigEntity) {
        dao.upsertDrivingMode(config.copy(updatedAtEpochMs = System.currentTimeMillis()))
    }
}

package com.example.automation

import com.example.data.local.AutomationDao
import com.example.data.local.JourneyHistoryEntity

/**
 * Manages active journeys, live elapsed duration, trip notes, optional consented location snapshot,
 * and deletable local JourneyHistory.
 */
class JourneyManager {

    suspend fun startJourney(
        dao: AutomationDao,
        mode: SmartCarMode,
        tripType: JourneyTripType,
        title: String,
        destinationName: String = "",
        notes: String = "",
        allowLocationSnapshot: Boolean = false,
        hasLocationPermission: Boolean = false,
        citySnapshot: String? = null,
        nowEpochMs: Long = System.currentTimeMillis()
    ): JourneyHistoryEntity {
        // Close any stale active journey gracefully before starting a new one
        dao.getActiveJourneyOnce()?.let { existing ->
            val durationSec = ((nowEpochMs - existing.startedAtEpochMs).coerceAtLeast(0L)) / 1000L
            dao.upsertJourney(
                existing.copy(
                    endedAtEpochMs = nowEpochMs,
                    durationSeconds = durationSec,
                    isActive = false
                )
            )
        }

        val resolvedTitle = title.trim().ifBlank {
            if (destinationName.isNotBlank()) "Menuju $destinationName" else tripType.displayName
        }
        val safeLocation = if (allowLocationSnapshot && hasLocationPermission) {
            citySnapshot?.trim()?.takeIf { it.isNotBlank() }
        } else {
            null
        }

        val created = JourneyHistoryEntity(
            modeId = mode.id,
            tripType = tripType.id,
            title = resolvedTitle,
            destinationName = destinationName.trim(),
            notes = notes.trim(),
            startedAtEpochMs = nowEpochMs,
            endedAtEpochMs = null,
            durationSeconds = 0L,
            locationCitySnapshot = safeLocation,
            isActive = true
        )
        val rowId = dao.upsertJourney(created)
        return created.copy(id = rowId)
    }

    suspend fun endActiveJourney(
        dao: AutomationDao,
        notesAppend: String? = null,
        nowEpochMs: Long = System.currentTimeMillis()
    ): JourneyHistoryEntity? {
        val active = dao.getActiveJourneyOnce() ?: return null
        val elapsedSec = ((nowEpochMs - active.startedAtEpochMs).coerceAtLeast(0L)) / 1000L
        val combinedNotes = when {
            notesAppend.isNullOrBlank() -> active.notes
            active.notes.isBlank() -> notesAppend.trim()
            else -> "${active.notes} • ${notesAppend.trim()}"
        }
        val finished = active.copy(
            endedAtEpochMs = nowEpochMs,
            durationSeconds = elapsedSec,
            notes = combinedNotes,
            isActive = false
        )
        dao.upsertJourney(finished)
        return finished
    }

    suspend fun updateActiveJourneyNotes(
        dao: AutomationDao,
        notes: String
    ): JourneyHistoryEntity? {
        val active = dao.getActiveJourneyOnce() ?: return null
        val updated = active.copy(notes = notes.trim())
        dao.upsertJourney(updated)
        return updated
    }

    suspend fun deleteJourney(dao: AutomationDao, journeyId: Long) {
        dao.deleteJourneyById(journeyId)
    }

    suspend fun clearAllHistory(dao: AutomationDao) {
        dao.clearJourneyHistory()
    }

    fun calculateElapsedSeconds(journey: JourneyHistoryEntity?, nowEpochMs: Long = System.currentTimeMillis()): Long {
        if (journey == null) return 0L
        return if (journey.isActive) {
            ((nowEpochMs - journey.startedAtEpochMs).coerceAtLeast(0L)) / 1000L
        } else {
            journey.durationSeconds
        }
    }

    fun formatDuration(seconds: Long): String {
        val safe = seconds.coerceAtLeast(0L)
        val hrs = safe / 3600L
        val mins = (safe % 3600L) / 60L
        val secs = safe % 60L
        return if (hrs > 0L) {
            String.format("%02d:%02d:%02d", hrs, mins, secs)
        } else {
            String.format("%02d:%02d", mins, secs)
        }
    }
}

package com.example.engine

import com.example.data.local.TimePreferencesEntity
import java.util.Calendar

class TimeEngine {

    fun classifyHour(hourOfDay: Int): TimePeriod {
        val normalized = ((hourOfDay % 24) + 24) % 24
        return when (normalized) {
            in 5..9 -> TimePeriod.MORNING      // 05:00 - 09:59
            in 10..14 -> TimePeriod.DAYTIME   // 10:00 - 14:59
            in 15..17 -> TimePeriod.AFTERNOON // 15:00 - 17:59
            in 18..21 -> TimePeriod.EVENING   // 18:00 - 21:59
            else -> TimePeriod.LATE_NIGHT     // 22:00 - 04:59
        }
    }

    fun getCurrentHour(manualHourOverride: Int? = null, calendar: Calendar = Calendar.getInstance()): Int {
        return manualHourOverride?.let { ((it % 24) + 24) % 24 }
            ?: calendar.get(Calendar.HOUR_OF_DAY)
    }

    fun getCurrentPeriod(
        manualHourOverride: Int? = null,
        calendar: Calendar = Calendar.getInstance()
    ): TimePeriod = classifyHour(getCurrentHour(manualHourOverride, calendar))

    fun getGenresForPeriod(
        period: TimePeriod,
        configuredTimePrefs: List<TimePreferencesEntity>
    ): List<String> {
        val custom = configuredTimePrefs.firstOrNull { it.timeSlot == period.id }
        val parsed = custom?.configuredGenresCsv
            ?.split(",")
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
        return if (!parsed.isNullOrEmpty()) parsed else period.defaultGenres
    }

    fun defaultTimePreferenceEntities(): List<TimePreferencesEntity> =
        TimePeriod.entries.map { period ->
            TimePreferencesEntity(
                timeSlot = period.id,
                startHour = period.startHour,
                endHour = period.endHour,
                configuredGenresCsv = period.defaultGenres.joinToString(", "),
                autoPlayEnabled = true
            )
        }
}

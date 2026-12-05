package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        MusicPreferencesEntity::class,
        VoiceMemoryEntity::class,
        ListeningHistoryEntity::class,
        GenrePreferencesEntity::class,
        MoodPreferencesEntity::class,
        TimePreferencesEntity::class,
        PlaylistPreferencesEntity::class,
        VehicleProfileEntity::class,
        DrivingModeConfigEntity::class,
        AutomationRuleEntity::class,
        AutomationHistoryEntity::class,
        JourneyHistoryEntity::class,
        FavoriteDestinationEntity::class,
        JourneyMusicProfileEntity::class
    ],
    version = 5,
    exportSchema = false
)
abstract class MonyetDatabase : RoomDatabase() {
    abstract fun musicDao(): MusicDao
    abstract fun automationDao(): AutomationDao

    companion object {
        @Volatile
        private var INSTANCE: MonyetDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE MusicPreferences ADD COLUMN defaultNavigationPackage TEXT NOT NULL DEFAULT 'com.google.android.apps.maps'")
                db.execSQL("ALTER TABLE MusicPreferences ADD COLUMN defaultNavigationLabel TEXT NOT NULL DEFAULT 'Google Maps'")
                db.execSQL("ALTER TABLE MusicPreferences ADD COLUMN ttsSpeechRate REAL NOT NULL DEFAULT 1.0")
                db.execSQL("ALTER TABLE MusicPreferences ADD COLUMN ttsVolumePercent INTEGER NOT NULL DEFAULT 85")
                db.execSQL("ALTER TABLE MusicPreferences ADD COLUMN ttsPauseMs INTEGER NOT NULL DEFAULT 300")
                db.execSQL("ALTER TABLE MusicPreferences ADD COLUMN wakeWordContinuousEnabled INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE MusicPreferences ADD COLUMN wakeWordSensitivity REAL NOT NULL DEFAULT 0.7")
                db.execSQL("ALTER TABLE MusicPreferences ADD COLUMN cockpitThemeMode TEXT NOT NULL DEFAULT 'MIDNIGHT_TEAL'")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS VoiceMemory (
                        memoryKey TEXT NOT NULL PRIMARY KEY,
                        memoryLabel TEXT NOT NULL,
                        memoryValue TEXT NOT NULL,
                        updatedAtEpochMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE MusicPreferences ADD COLUMN alwaysReadyEnabled INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE MusicPreferences ADD COLUMN wakeWordEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE MusicPreferences ADD COLUMN pushToTalkEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE MusicPreferences ADD COLUMN voiceLanguageTag TEXT NOT NULL DEFAULT 'id-ID'")
                db.execSQL("ALTER TABLE MusicPreferences ADD COLUMN listeningTimeoutMs INTEGER NOT NULL DEFAULT 7000")
                db.execSQL("ALTER TABLE MusicPreferences ADD COLUMN autoWakeWordOnCarBluetooth INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE MusicPreferences ADD COLUMN bluetoothDisconnectBehavior TEXT NOT NULL DEFAULT 'PAUSE_WAKE_WORD'")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("UPDATE MusicPreferences SET cockpitThemeMode = 'VIOLET_COCKPIT' WHERE cockpitThemeMode = 'MIDNIGHT_TEAL'")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS VehicleProfiles (
                        id TEXT NOT NULL PRIMARY KEY,
                        name TEXT NOT NULL,
                        bluetoothAddress TEXT NOT NULL,
                        defaultDrivingModeId TEXT NOT NULL DEFAULT 'DAILY_DRIVE',
                        autoActivateCarMode INTEGER NOT NULL DEFAULT 1,
                        isFavoriteVehicle INTEGER NOT NULL DEFAULT 1,
                        lastConnectedAtEpochMs INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS DrivingModes (
                        modeId TEXT NOT NULL PRIMARY KEY,
                        displayName TEXT NOT NULL,
                        cockpitThemeMode TEXT NOT NULL,
                        preferredMoodId TEXT NOT NULL,
                        preferredGenre TEXT NOT NULL,
                        preferredNavigationPackage TEXT NOT NULL,
                        preferredNavigationLabel TEXT NOT NULL,
                        ttsVolumePercent INTEGER NOT NULL,
                        mediaVolumePercent INTEGER NOT NULL,
                        autoSmartDjEnabled INTEGER NOT NULL,
                        aiStandbyEnabled INTEGER NOT NULL,
                        dashboardWidgetsCsv TEXT NOT NULL,
                        updatedAtEpochMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS AutomationRules (
                        id TEXT NOT NULL PRIMARY KEY,
                        name TEXT NOT NULL,
                        description TEXT NOT NULL,
                        triggerType TEXT NOT NULL,
                        triggerValue TEXT NOT NULL DEFAULT '',
                        conditionModeId TEXT,
                        activeStartHour INTEGER,
                        activeEndHour INTEGER,
                        requiresAutoMusicOn INTEGER NOT NULL DEFAULT 0,
                        actionType TEXT NOT NULL,
                        actionParam TEXT NOT NULL DEFAULT '',
                        priority INTEGER NOT NULL DEFAULT 50,
                        isEnabled INTEGER NOT NULL DEFAULT 1,
                        isBuiltIn INTEGER NOT NULL DEFAULT 1,
                        requiresConfirmation INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS AutomationHistory (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        ruleId TEXT NOT NULL,
                        ruleName TEXT NOT NULL,
                        triggerSource TEXT NOT NULL,
                        actionSummary TEXT NOT NULL,
                        success INTEGER NOT NULL,
                        isSimulated INTEGER NOT NULL DEFAULT 0,
                        executedAtEpochMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS JourneyHistory (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        modeId TEXT NOT NULL,
                        tripType TEXT NOT NULL,
                        title TEXT NOT NULL,
                        destinationName TEXT NOT NULL DEFAULT '',
                        notes TEXT NOT NULL DEFAULT '',
                        startedAtEpochMs INTEGER NOT NULL,
                        endedAtEpochMs INTEGER,
                        durationSeconds INTEGER NOT NULL DEFAULT 0,
                        locationCitySnapshot TEXT,
                        isActive INTEGER NOT NULL DEFAULT 1
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS FavoriteDestinations (
                        id TEXT NOT NULL PRIMARY KEY,
                        label TEXT NOT NULL,
                        queryOrAddress TEXT NOT NULL,
                        preferredNavPackage TEXT NOT NULL DEFAULT 'com.google.android.apps.maps',
                        category TEXT NOT NULL DEFAULT 'FAVORITE',
                        lastUsedAtEpochMs INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS JourneyMusicProfiles (
                        tripType TEXT NOT NULL PRIMARY KEY,
                        displayName TEXT NOT NULL,
                        preferredMoodId TEXT NOT NULL,
                        preferredGenre TEXT NOT NULL,
                        preferredProviderId TEXT NOT NULL DEFAULT 'yt_music_morphe',
                        targetMediaVolumePercent INTEGER NOT NULL DEFAULT 65,
                        description TEXT NOT NULL DEFAULT ''
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): MonyetDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MonyetDatabase::class.java,
                    "monyet_music_intelligence.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

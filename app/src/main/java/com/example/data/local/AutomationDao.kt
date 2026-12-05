package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface AutomationDao {

    // Vehicle Profiles
    @Query("SELECT * FROM VehicleProfiles ORDER BY isFavoriteVehicle DESC, lastConnectedAtEpochMs DESC, name ASC")
    fun observeVehicleProfiles(): Flow<List<VehicleProfileEntity>>

    @Query("SELECT * FROM VehicleProfiles ORDER BY isFavoriteVehicle DESC, lastConnectedAtEpochMs DESC")
    suspend fun getVehicleProfilesOnce(): List<VehicleProfileEntity>

    @Query("SELECT * FROM VehicleProfiles WHERE id = :id")
    suspend fun getVehicleProfileById(id: String): VehicleProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVehicleProfile(profile: VehicleProfileEntity)

    @Query("DELETE FROM VehicleProfiles WHERE id = :id")
    suspend fun deleteVehicleProfile(id: String)

    // Driving Modes
    @Query("SELECT * FROM DrivingModes")
    fun observeDrivingModes(): Flow<List<DrivingModeConfigEntity>>

    @Query("SELECT * FROM DrivingModes")
    suspend fun getDrivingModesOnce(): List<DrivingModeConfigEntity>

    @Query("SELECT * FROM DrivingModes WHERE modeId = :modeId")
    suspend fun getDrivingModeById(modeId: String): DrivingModeConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDrivingMode(config: DrivingModeConfigEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDrivingModes(configs: List<DrivingModeConfigEntity>)

    // Automation Rules
    @Query("SELECT * FROM AutomationRules ORDER BY priority DESC, name ASC")
    fun observeAutomationRules(): Flow<List<AutomationRuleEntity>>

    @Query("SELECT * FROM AutomationRules ORDER BY priority DESC, name ASC")
    suspend fun getAutomationRulesOnce(): List<AutomationRuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAutomationRule(rule: AutomationRuleEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAutomationRules(rules: List<AutomationRuleEntity>)

    @Query("DELETE FROM AutomationRules WHERE id = :ruleId")
    suspend fun deleteAutomationRule(ruleId: String)

    @Query("DELETE FROM AutomationRules")
    suspend fun clearAllAutomationRules()

    // Automation History
    @Query("SELECT * FROM AutomationHistory ORDER BY executedAtEpochMs DESC LIMIT 100")
    fun observeAutomationHistory(): Flow<List<AutomationHistoryEntity>>

    @Query("SELECT * FROM AutomationHistory ORDER BY executedAtEpochMs DESC LIMIT 100")
    suspend fun getAutomationHistoryOnce(): List<AutomationHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAutomationHistory(entry: AutomationHistoryEntity): Long

    @Query("DELETE FROM AutomationHistory")
    suspend fun clearAutomationHistory()

    // Journey History
    @Query("SELECT * FROM JourneyHistory ORDER BY isActive DESC, startedAtEpochMs DESC LIMIT 100")
    fun observeJourneyHistory(): Flow<List<JourneyHistoryEntity>>

    @Query("SELECT * FROM JourneyHistory WHERE isActive = 1 ORDER BY startedAtEpochMs DESC LIMIT 1")
    suspend fun getActiveJourneyOnce(): JourneyHistoryEntity?

    @Query("SELECT * FROM JourneyHistory ORDER BY startedAtEpochMs DESC LIMIT 100")
    suspend fun getJourneyHistoryOnce(): List<JourneyHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertJourney(journey: JourneyHistoryEntity): Long

    @Query("DELETE FROM JourneyHistory WHERE id = :journeyId")
    suspend fun deleteJourneyById(journeyId: Long)

    @Query("DELETE FROM JourneyHistory")
    suspend fun clearJourneyHistory()

    // Favorite Destinations
    @Query("SELECT * FROM FavoriteDestinations ORDER BY lastUsedAtEpochMs DESC, label ASC")
    fun observeFavoriteDestinations(): Flow<List<FavoriteDestinationEntity>>

    @Query("SELECT * FROM FavoriteDestinations ORDER BY lastUsedAtEpochMs DESC, label ASC")
    suspend fun getFavoriteDestinationsOnce(): List<FavoriteDestinationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFavoriteDestination(dest: FavoriteDestinationEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFavoriteDestinations(dests: List<FavoriteDestinationEntity>)

    @Query("DELETE FROM FavoriteDestinations WHERE id = :destId")
    suspend fun deleteFavoriteDestination(destId: String)

    // Journey Music Profiles
    @Query("SELECT * FROM JourneyMusicProfiles")
    fun observeJourneyMusicProfiles(): Flow<List<JourneyMusicProfileEntity>>

    @Query("SELECT * FROM JourneyMusicProfiles")
    suspend fun getJourneyMusicProfilesOnce(): List<JourneyMusicProfileEntity>

    @Query("SELECT * FROM JourneyMusicProfiles WHERE tripType = :tripType")
    suspend fun getJourneyMusicProfileByType(tripType: String): JourneyMusicProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertJourneyMusicProfile(profile: JourneyMusicProfileEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertJourneyMusicProfiles(profiles: List<JourneyMusicProfileEntity>)
}

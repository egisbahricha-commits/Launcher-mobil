package com.example.data.cloud

import android.content.Context
import androidx.annotation.Keep
import com.example.data.local.GenrePreferencesEntity
import com.example.data.local.ListeningHistoryEntity
import com.example.data.local.MusicPreferencesEntity
import com.example.data.local.PlaylistPreferencesEntity
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

@Keep
@IgnoreExtraProperties
data class SyncedMusicProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val defaultProviderId: String = "yt_music_morphe",
    val autoMusicEnabled: Boolean = true,
    val weatherRecEnabled: Boolean = true,
    val timeRecEnabled: Boolean = true,
    val moodDetectionEnabled: Boolean = true,
    val learningEnabled: Boolean = true,
    val personalizationEnabled: Boolean = true,
    val bluetoothAutoPlay: Boolean = true,
    val allowAutoPlaylistSwitch: Boolean = false,
    val initialVolumePercent: Long = 65L,
    val weightPreference: Long = 35L,
    val weightMood: Long = 30L,
    val weightTime: Long = 20L,
    val weightWeather: Long = 15L,
    val manualLocationName: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SyncedGenrePreference(
    @DocumentId val id: String = "",
    val userId: String = "",
    val genre: String = "",
    val timeSlot: String = "",
    val affinityScore: Double = 50.0,
    val playCount: Long = 0L,
    val skipCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SyncedPlaylistPreference(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val providerId: String = "",
    val deepLinkUri: String? = null,
    val genre: String = "",
    val mood: String = "",
    val playCount: Long = 0L,
    val favorite: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

class CloudSyncRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        resolveFirestore(context.applicationContext)
    )

    companion object {
        @Suppress("DiscouragedApi")
        private fun resolveFirestore(appContext: Context): FirebaseFirestore {
            val resId = appContext.resources.getIdentifier(
                "firestore_database_id",
                "string",
                appContext.packageName
            )
            val dbId = if (resId != 0) {
                runCatching { appContext.getString(resId) }.getOrNull()?.takeIf { it.isNotBlank() }
            } else {
                null
            }
            return if (dbId != null) {
                FirebaseFirestore.getInstance(dbId)
            } else {
                FirebaseFirestore.getInstance()
            }
        }
    }

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Pengguna harus masuk dengan Google sebelum menyinkronkan ke cloud.")
    }

    fun observeCloudProfile(userId: String): Flow<SyncedMusicProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Sesi akun berubah." }
        val docRef = db.collection("users").document(uid).collection("musicSync").document("profile")
        emitAll(
            docRef.snapshots()
                .map { snapshot ->
                    snapshot.toObject(
                        SyncedMusicProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, docRef.path)
                    }
                    throw error
                }
        )
    }

    fun observeCloudGenres(userId: String): Flow<List<SyncedGenrePreference>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Sesi akun berubah." }
        val colRef = db.collection("users").document(uid).collection("genrePrefs")
        emitAll(
            colRef.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SyncedGenrePreference::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, colRef.path)
                    }
                    throw error
                }
        )
    }

    suspend fun pushLocalProfileToCloud(
        userId: String,
        prefs: MusicPreferencesEntity,
        manualLocationName: String?,
        genrePrefs: List<GenrePreferencesEntity>,
        playlists: List<PlaylistPreferencesEntity>,
        recentHistory: List<ListeningHistoryEntity>
    ): Result<Unit> {
        val profilePath = "users/$userId/musicSync/profile"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "UID mismatch during cloud sync." }

            val profileRef = db.collection("users").document(uid)
                .collection("musicSync").document("profile")
            val existingProfile = profileRef.get().await()

            val safeProvider = prefs.defaultProviderId.ifBlank { "yt_music_morphe" }.take(64)
            val safeLocation = manualLocationName?.trim()?.take(120)?.takeIf { it.isNotEmpty() }

            if (existingProfile.exists()) {
                val updateMap = mutableMapOf<String, Any?>(
                    "defaultProviderId" to safeProvider,
                    "autoMusicEnabled" to prefs.autoMusicEnabled,
                    "weatherRecEnabled" to prefs.weatherRecEnabled,
                    "timeRecEnabled" to prefs.timeRecEnabled,
                    "moodDetectionEnabled" to prefs.moodDetectionEnabled,
                    "learningEnabled" to prefs.learningEnabled,
                    "personalizationEnabled" to prefs.personalizationEnabled,
                    "bluetoothAutoPlay" to prefs.bluetoothAutoPlay,
                    "allowAutoPlaylistSwitch" to prefs.allowAutoPlaylistSwitch,
                    "initialVolumePercent" to prefs.initialVolumePercent.coerceIn(0, 100),
                    "weightPreference" to prefs.weightPreference.coerceIn(0, 100),
                    "weightMood" to prefs.weightMood.coerceIn(0, 100),
                    "weightTime" to prefs.weightTime.coerceIn(0, 100),
                    "weightWeather" to prefs.weightWeather.coerceIn(0, 100),
                    "manualLocationName" to safeLocation,
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                profileRef.update(updateMap).await()
            } else {
                val createMap = mutableMapOf<String, Any?>(
                    "userId" to uid,
                    "defaultProviderId" to safeProvider,
                    "autoMusicEnabled" to prefs.autoMusicEnabled,
                    "weatherRecEnabled" to prefs.weatherRecEnabled,
                    "timeRecEnabled" to prefs.timeRecEnabled,
                    "moodDetectionEnabled" to prefs.moodDetectionEnabled,
                    "learningEnabled" to prefs.learningEnabled,
                    "personalizationEnabled" to prefs.personalizationEnabled,
                    "bluetoothAutoPlay" to prefs.bluetoothAutoPlay,
                    "allowAutoPlaylistSwitch" to prefs.allowAutoPlaylistSwitch,
                    "initialVolumePercent" to prefs.initialVolumePercent.coerceIn(0, 100),
                    "weightPreference" to prefs.weightPreference.coerceIn(0, 100),
                    "weightMood" to prefs.weightMood.coerceIn(0, 100),
                    "weightTime" to prefs.weightTime.coerceIn(0, 100),
                    "weightWeather" to prefs.weightWeather.coerceIn(0, 100),
                    "manualLocationName" to safeLocation,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                profileRef.set(createMap).await()
            }

            // Sync top genre preferences (up to 25 bounded items)
            genrePrefs.take(25).forEach { gp ->
                val docId = sanitizeFirestoreId(gp.id)
                val docRef = db.collection("users").document(uid)
                    .collection("genrePrefs").document(docId)
                val exists = docRef.get().await().exists()
                if (exists) {
                    docRef.update(
                        mapOf(
                            "genre" to gp.genre.take(64),
                            "timeSlot" to gp.timeSlot.take(32),
                            "affinityScore" to gp.affinityScore.coerceIn(0.0, 1000.0),
                            "playCount" to gp.playCount.coerceIn(0, 1_000_000),
                            "skipCount" to gp.skipCount.coerceIn(0, 1_000_000),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else {
                    docRef.set(
                        mapOf(
                            "userId" to uid,
                            "genre" to gp.genre.take(64),
                            "timeSlot" to gp.timeSlot.take(32),
                            "affinityScore" to gp.affinityScore.coerceIn(0.0, 1000.0),
                            "playCount" to gp.playCount.coerceIn(0, 1_000_000),
                            "skipCount" to gp.skipCount.coerceIn(0, 1_000_000),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }

            // Sync playlists (up to 20 bounded items)
            playlists.take(20).forEach { pl ->
                val docId = sanitizeFirestoreId(pl.id)
                val docRef = db.collection("users").document(uid)
                    .collection("playlistPrefs").document(docId)
                val exists = docRef.get().await().exists()
                val safeUri = pl.deepLinkUri.trim().take(512).takeIf { it.isNotEmpty() }
                if (exists) {
                    val map = mutableMapOf<String, Any?>(
                        "title" to pl.title.take(120).ifBlank { "Playlist" },
                        "providerId" to pl.providerId.take(64).ifBlank { "yt_music_morphe" },
                        "deepLinkUri" to safeUri,
                        "genre" to pl.genre.take(64).ifBlank { "Pop" },
                        "mood" to pl.mood.take(64).ifBlank { "RELAXING" },
                        "playCount" to pl.playCount.coerceIn(0, 1_000_000),
                        "favorite" to pl.isFavorite,
                        "updatedAt" to FieldValue.serverTimestamp()
                    ).filterValues { it != null }
                    docRef.update(map).await()
                } else {
                    val map = mutableMapOf<String, Any?>(
                        "userId" to uid,
                        "title" to pl.title.take(120).ifBlank { "Playlist" },
                        "providerId" to pl.providerId.take(64).ifBlank { "yt_music_morphe" },
                        "deepLinkUri" to safeUri,
                        "genre" to pl.genre.take(64).ifBlank { "Pop" },
                        "mood" to pl.mood.take(64).ifBlank { "RELAXING" },
                        "playCount" to pl.playCount.coerceIn(0, 1_000_000),
                        "favorite" to pl.isFavorite,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ).filterValues { it != null }
                    docRef.set(map).await()
                }
            }

            // Sync latest 10 listening history entries (create-only, immutable)
            recentHistory.take(10).forEach { item ->
                val docId = sanitizeFirestoreId("hist_${item.playedAtEpochMs}_${item.id}")
                val docRef = db.collection("users").document(uid)
                    .collection("listeningHistory").document(docId)
                if (!docRef.get().await().exists()) {
                    docRef.set(
                        mapOf(
                            "userId" to uid,
                            "trackTitle" to item.trackTitle.take(160).ifBlank { "Track" },
                            "artist" to item.artist.take(120).ifBlank { "Artist" },
                            "genre" to item.genre.take(64).ifBlank { "Pop" },
                            "mood" to item.mood.take(64).ifBlank { "RELAXING" },
                            "timeSlot" to item.timeSlot.take(32).ifBlank { "MORNING" },
                            "weatherCondition" to item.weatherCondition.take(32).ifBlank { "UNKNOWN" },
                            "providerId" to item.providerId.take(64).ifBlank { "yt_music_morphe" },
                            "skipped" to item.wasSkipped,
                            "playedAtEpochMs" to item.playedAtEpochMs.coerceAtLeast(1L),
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, profilePath)
            Result.failure(e)
        }
    }

    private fun sanitizeFirestoreId(raw: String): String {
        val cleaned = raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120)
        return cleaned.ifBlank { "item_${System.currentTimeMillis()}" }
    }
}

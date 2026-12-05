package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.cloud.CloudSyncRepository
import com.example.data.cloud.SyncedGenrePreference
import com.example.data.cloud.SyncedMusicProfile
import com.example.data.local.GenrePreferencesEntity
import com.example.data.local.ListeningHistoryEntity
import com.example.data.local.MusicPreferencesEntity
import com.example.data.local.PlaylistPreferencesEntity
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface CloudSyncUiState {
    data object Loading : CloudSyncUiState
    data class Ready(
        val profile: SyncedMusicProfile?,
        val syncedGenresCount: Int
    ) : CloudSyncUiState
    data class Error(val message: String) : CloudSyncUiState
}

class CloudSyncViewModel(
    private val repository: CloudSyncRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _syncMessage = MutableStateFlow<String?>(null)
    val syncMessage: StateFlow<String?> = _syncMessage.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    val cloudState: StateFlow<CloudSyncUiState> = combine(
        repository.observeCloudProfile(currentUserId),
        repository.observeCloudGenres(currentUserId)
    ) { profile: SyncedMusicProfile?, genres: List<SyncedGenrePreference> ->
        CloudSyncUiState.Ready(profile = profile, syncedGenresCount = genres.size) as CloudSyncUiState
    }.catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing cloud sync state", rootError)
        emit(CloudSyncUiState.Error(rootError.message ?: "Gagal membaca status sinkronisasi cloud."))
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = CloudSyncUiState.Loading
    )

    fun syncLocalToCloud(
        prefs: MusicPreferencesEntity,
        manualLocationName: String?,
        genrePrefs: List<GenrePreferencesEntity>,
        playlists: List<PlaylistPreferencesEntity>,
        recentHistory: List<ListeningHistoryEntity>
    ) {
        viewModelScope.launch {
            _isSyncing.value = true
            _syncMessage.value = null
            val result = repository.pushLocalProfileToCloud(
                userId = currentUserId,
                prefs = prefs,
                manualLocationName = manualLocationName,
                genrePrefs = genrePrefs,
                playlists = playlists,
                recentHistory = recentHistory
            )
            _isSyncing.value = false
            _syncMessage.value = result.fold(
                onSuccess = { "Preferensi musik berhasil disinkronkan ke cloud." },
                onFailure = { err -> err.localizedMessage ?: "Gagal menyinkronkan ke cloud." }
            )
        }
    }

    private companion object {
        const val TAG = "CloudSyncVM"
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}

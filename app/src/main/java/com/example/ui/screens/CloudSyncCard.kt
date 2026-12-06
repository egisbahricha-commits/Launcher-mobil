package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.data.cloud.CloudSyncRepository
import com.example.data.cloud.GoogleAuthHelper
import com.example.ui.CloudSyncUiState
import com.example.ui.CloudSyncViewModel
import com.example.ui.CockpitUiState
import com.example.ui.theme.AmberDrive
import com.example.ui.theme.CockpitCardBorder
import com.example.ui.theme.CockpitSurface
import com.example.ui.theme.EmeraldSafe
import com.example.ui.theme.RoseAlert
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

@Composable
fun OptionalCloudSyncSection(
    cockpitState: CockpitUiState,
    modifier: Modifier = Modifier
) {
    val currentUser by GoogleAuthHelper.authStateFlow()
        .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    Card(
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, CockpitCardBorder),
        colors = CardDefaults.cardColors(containerColor = CockpitSurface),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val user = currentUser
            if (user == null) {
                SignedOutCloudSyncContent()
            } else {
                key(user.uid) {
                    SignedInCloudSyncContent(
                        currentUserId = user.uid,
                        userEmail = user.email ?: user.displayName ?: "Akun Google",
                        cockpitState = cockpitState
                    )
                }
            }
        }
    }
}

@Composable
private fun SignedOutCloudSyncContent() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var isLoading by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(Icons.Rounded.CloudOff, contentDescription = null, tint = AmberDrive)
        Column {
            Text("Sinkronisasi Cloud (Opsional)", style = MaterialTheme.typography.titleMedium)
            Text(
                "Semua preferensi musik saat ini disimpan lokal di tablet. Masuk dengan Google jika ingin mencadangkan ke Firestore.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    if (!authError.isNullOrBlank()) {
        Text(authError.orEmpty(), style = MaterialTheme.typography.labelMedium, color = RoseAlert)
    }

    Button(
        onClick = {
            isLoading = true
            authError = null
            GoogleAuthHelper.onGoogleSignInClicked(
                context = context,
                credentialManager = credentialManager,
                scope = scope,
                onAuthSuccess = { isLoading = false },
                onAuthError = { msg ->
                    isLoading = false
                    authError = msg
                },
                onAuthCancelled = { isLoading = false }
            )
        },
        enabled = !isLoading,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        ),
        modifier = Modifier.testTag("google_sign_in_button")
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onPrimary
            )
        } else {
            Text(stringResource(id = R.string.sign_in_with_google))
        }
    }
}

@Composable
private fun SignedInCloudSyncContent(
    currentUserId: String,
    userEmail: String,
    cockpitState: CockpitUiState
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val cloudViewModel: CloudSyncViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                @Suppress("DiscouragedApi")
                val dbResId = app.resources.getIdentifier("firestore_database_id", "string", app.packageName)
                val dbId = if (dbResId != 0) app.getString(dbResId).takeIf { it.isNotBlank() } else null
                val db = if (dbId != null) FirebaseFirestore.getInstance(dbId) else FirebaseFirestore.getInstance()
                CloudSyncViewModel(CloudSyncRepository(db), currentUserId)
            }
        }
    )

    val cloudState by cloudViewModel.cloudState.collectAsStateWithLifecycle()
    val isSyncing by cloudViewModel.isSyncing.collectAsStateWithLifecycle()
    val syncMessage by cloudViewModel.syncMessage.collectAsStateWithLifecycle()

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(Icons.Rounded.CloudDone, contentDescription = null, tint = EmeraldSafe)
        Column(modifier = Modifier.weight(1f)) {
            Text("Sinkronisasi Cloud Aktif", style = MaterialTheme.typography.titleMedium, color = EmeraldSafe)
            Text(userEmail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        OutlinedButton(
            onClick = { GoogleAuthHelper.signOut(credentialManager, scope) },
            modifier = Modifier.testTag("google_sign_out_button")
        ) {
            Text("Keluar")
        }
    }

    when (val state = cloudState) {
        is CloudSyncUiState.Loading -> {
            Text("Memeriksa status cadangan cloud...", style = MaterialTheme.typography.labelMedium)
        }
        is CloudSyncUiState.Ready -> {
            val profileStatus = if (state.profile != null) {
                "Profil cloud tersimpan (${state.syncedGenresCount} preferensi genre)."
            } else {
                "Belum ada cadangan cloud untuk akun ini."
            }
            Text(profileStatus, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        }
        is CloudSyncUiState.Error -> {
            Text(state.message, style = MaterialTheme.typography.labelMedium, color = RoseAlert)
        }
    }

    if (!syncMessage.isNullOrBlank()) {
        Text(
            syncMessage.orEmpty(),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary
        )
    }

    Button(
        onClick = {
            cloudViewModel.syncLocalToCloud(
                prefs = cockpitState.preferences,
                manualLocationName = cockpitState.weather.locationName,
                genrePrefs = cockpitState.genrePreferences,
                playlists = cockpitState.playlists,
                recentHistory = cockpitState.listeningHistory
            )
        },
        enabled = !isSyncing,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        ),
        modifier = Modifier.testTag("sync_to_cloud_button")
    ) {
        if (isSyncing) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onPrimary
            )
        } else {
            Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(8.dp))
        Text(if (isSyncing) "Menyinkronkan..." else "Sinkronkan Preferensi ke Cloud")
    }
}

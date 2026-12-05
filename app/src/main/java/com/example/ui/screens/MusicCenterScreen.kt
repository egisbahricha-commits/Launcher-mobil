package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.PlaylistPreferencesEntity
import com.example.engine.MoodCategory
import com.example.music.MediaSessionBridge
import com.example.ui.CockpitUiState
import com.example.ui.theme.AmberDrive
import com.example.ui.theme.CockpitCardBorder
import com.example.ui.theme.CockpitSurface
import com.example.ui.theme.CockpitSurfaceElevated
import com.example.ui.theme.EmeraldSafe

@Composable
fun MusicCenterScreen(
    state: CockpitUiState,
    onSelectProvider: (String) -> Unit,
    onOpenSelectedProvider: () -> Unit,
    onPlayRecommended: () -> Unit,
    onPlayPause: () -> Unit,
    onNextTrack: () -> Unit,
    onPrevTrack: () -> Unit,
    onPlayPlaylist: (PlaylistPreferencesEntity) -> Unit,
    onToggleFavoritePlaylist: (String) -> Unit,
    onAddPlaylist: (title: String, providerId: String, uri: String, genre: String, mood: MoodCategory) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showAddDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                text = "Music Center & Universal Providers",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Integrasi resmi melalui MediaSession, MEDIA_PLAY_FROM_SEARCH, dan Deep Link.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (!state.mediaSnapshot.hasNotificationListenerAccess) {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, AmberDrive.copy(alpha = 0.5f)),
                    colors = CardDefaults.cardColors(containerColor = AmberDrive.copy(alpha = 0.1f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = AmberDrive)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Akses MediaSession Belum Aktif",
                                style = MaterialTheme.typography.titleMedium,
                                color = AmberDrive
                            )
                            Text(
                                text = "Aktifkan Notification Listener agar MONYET AI membaca judul lagu & artwork dari YouTube Music Morphe atau Spotify.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        OutlinedButton(
                            onClick = { MediaSessionBridge.openNotificationListenerSettings(context) },
                            modifier = Modifier.testTag("grant_media_listener_button")
                        ) {
                            Text("Izinkan")
                        }
                    }
                }
            }
        }

        // Active MediaSession Player
        item {
            val media = state.mediaSnapshot
            Card(
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, CockpitCardBorder),
                colors = CardDefaults.cardColors(containerColor = CockpitSurface)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        if (media.artwork != null) {
                            Image(
                                bitmap = media.artwork.asImageBitmap(),
                                contentDescription = "Artwork",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(RoundedCornerShape(16.dp))
                            )
                        } else {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
                            ) {
                                Icon(
                                    Icons.Rounded.MusicNote,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(34.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = media.trackTitle ?: "Tidak ada pemutaran aktif",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = listOfNotNull(media.artist, media.album).joinToString(" • ")
                                    .ifBlank { media.activePackageName ?: "Siap menjalankan Smart DJ" },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onPrevTrack, modifier = Modifier.size(56.dp).testTag("mc_prev_button")) {
                            Icon(Icons.Rounded.SkipPrevious, contentDescription = stringResource(R.string.cd_prev_track), modifier = Modifier.size(32.dp))
                        }
                        IconButton(
                            onClick = onPlayPause,
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                                .testTag("mc_play_pause_button")
                        ) {
                            Icon(
                                imageVector = if (media.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = stringResource(R.string.cd_play_pause),
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                        IconButton(onClick = onNextTrack, modifier = Modifier.size(56.dp).testTag("mc_next_button")) {
                            Icon(Icons.Rounded.SkipNext, contentDescription = stringResource(R.string.cd_next_track), modifier = Modifier.size(32.dp))
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onPlayRecommended,
                            modifier = Modifier.weight(1f).testTag("mc_play_smart_dj"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            Text("Putar ${state.recommendation?.recommendedGenre ?: "Smart DJ"}")
                        }
                        OutlinedButton(
                            onClick = onOpenSelectedProvider,
                            modifier = Modifier.testTag("mc_open_provider_app")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Buka App")
                        }
                    }
                }
            }
        }

        // Provider List
        item {
            Text(
                text = "Pilih Music Provider Default",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        items(state.providerStatuses, key = { it.id }) { provider ->
            val isSelected = state.preferences.defaultProviderId == provider.id
            Card(
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(
                    1.dp,
                    if (isSelected) MaterialTheme.colorScheme.primary else CockpitCardBorder
                ),
                colors = CardDefaults.cardColors(
                    containerColor = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.10f) else CockpitSurface
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelectProvider(provider.id) }
                    .testTag("provider_card_${provider.id}")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(provider.displayName, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (provider.installed) EmeraldSafe.copy(alpha = 0.16f) else CockpitSurfaceElevated
                            ) {
                                Text(
                                    text = if (provider.installed) "Terpasang" else "Belum Terpasang",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (provider.installed) EmeraldSafe else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                            if (isSelected) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = "Terpilih", tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                    Text(
                        text = provider.limitationsNote,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Favorite & Configured Playlists
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Playlist Favorit & Smart DJ",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                OutlinedButton(
                    onClick = { showAddDialog = true },
                    modifier = Modifier.testTag("add_playlist_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Tambah")
                }
            }
        }

        items(state.playlists, key = { it.id }) { pl ->
            Card(
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, CockpitCardBorder),
                colors = CardDefaults.cardColors(containerColor = CockpitSurface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    IconButton(
                        onClick = { onToggleFavoritePlaylist(pl.id) },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = if (pl.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = "Favorit",
                            tint = if (pl.isFavorite) AmberDrive else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(pl.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                        Text(
                            text = "${pl.genre} • Mood ${pl.mood} • Diputar ${pl.playCount}x",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = { onPlayPlaylist(pl) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Text("Putar")
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddPlaylistDialog(
            defaultProviderId = state.preferences.defaultProviderId,
            onDismiss = { showAddDialog = false },
            onSave = { title, uri, genre ->
                onAddPlaylist(title, state.preferences.defaultProviderId, uri, genre, MoodCategory.RELAXING)
                showAddDialog = false
            }
        )
    }
}

@Composable
private fun AddPlaylistDialog(
    defaultProviderId: String,
    onDismiss: () -> Unit,
    onSave: (title: String, uri: String, genre: String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var genre by remember { mutableStateOf("Acoustic") }
    var uri by remember {
        mutableStateOf(
            if (defaultProviderId == "spotify") "spotify:search:acoustic%20drive"
            else "https://music.youtube.com/search?q=acoustic+drive"
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tambah Playlist Smart DJ") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Nama Playlist") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = genre,
                    onValueChange = { genre = it },
                    label = { Text("Genre") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = uri,
                    onValueChange = { uri = it },
                    label = { Text("Deep Link / Search URI") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(onClick = { if (title.isNotBlank()) onSave(title, uri, genre) }) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}

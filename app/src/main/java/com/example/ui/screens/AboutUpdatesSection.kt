package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.CockpitUiState
import com.example.ui.theme.AmberDrive
import com.example.ui.theme.CockpitCardBorder
import com.example.ui.theme.CockpitSurface
import com.example.ui.theme.CockpitSurfaceElevated
import com.example.ui.theme.EmeraldSafe
import com.example.ui.theme.RoseAlert
import com.example.update.ApkDownloadState
import com.example.update.GitHubReleaseInfo
import com.example.update.GitHubUrlValidator
import com.example.update.ReleaseChannel
import com.example.update.UpdateCheckState

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AboutDriveAiUpdatesSection(
    state: CockpitUiState,
    onSaveRepoAndChannel: (repoSlug: String, channel: ReleaseChannel) -> Unit,
    onCheckForUpdates: () -> Unit,
    onDownloadLatestApk: () -> Unit,
    onInstallDownloadedApk: () -> Unit,
    onOpenGitHubReleasesPage: () -> Unit
) {
    var repoDraft by remember(state.githubRepoSlug) { mutableStateOf(state.githubRepoSlug) }
    var showReleaseNotesDialog by remember { mutableStateOf(false) }

    val latestRelease: GitHubReleaseInfo? = when (val u = state.updateCheckState) {
        is UpdateCheckState.UpdateAvailable -> u.latestRelease
        is UpdateCheckState.UpToDate -> u.latestRelease
        else -> null
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, CockpitCardBorder),
        colors = CardDefaults.cardColors(containerColor = CockpitSurface),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("about_updates_card")
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.SystemUpdate,
                    contentDescription = "About DRIVE AI Updates",
                    tint = MaterialTheme.colorScheme.primary
                )
                Column {
                    Text(
                        text = "About DRIVE AI → Updates & Downloads",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Distribusi APK resmi melalui GitHub Releases & verifikasi SHA-256",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Installed version card
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = CockpitSurfaceElevated,
                border = BorderStroke(1.dp, CockpitCardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Versi Terpasang: v${state.installedVersionName} (Version Code ${state.installedVersionCode})",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Kompatibilitas Android: Android 7.0+ (API 24 – API 36)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = if (state.canRequestPackageInstalls) {
                            "Izin instalasi paket APK dari DRIVE AI: Diizinkan"
                        } else {
                            "Izin 'Install unknown apps' akan diminta resmi oleh Android saat instalasi APK"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (state.canRequestPackageInstalls) EmeraldSafe else AmberDrive
                    )
                }
            }

            // GitHub Repository configuration
            Text(
                text = "Repository GitHub (owner/repository):",
                style = MaterialTheme.typography.titleMedium
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = repoDraft,
                    onValueChange = { repoDraft = it },
                    placeholder = { Text("contoh: username/drive-ai") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("github_repo_input")
                )
                OutlinedButton(
                    onClick = { onSaveRepoAndChannel(repoDraft, state.releaseChannel) },
                    modifier = Modifier.testTag("save_github_repo_button")
                ) {
                    Text("Simpan")
                }
            }

            // Release Channel Selector
            Text("Saluran Rilis (Release Channel):", style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ReleaseChannel.entries.forEach { channel ->
                    FilterChip(
                        selected = state.releaseChannel == channel,
                        onClick = { onSaveRepoAndChannel(repoDraft, channel) },
                        label = { Text(channel.label) },
                        modifier = Modifier.testTag("channel_${channel.id.lowercase()}")
                    )
                }
            }
            Text(
                text = state.releaseChannel.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Update Check Status Banner
            when (val status = state.updateCheckState) {
                UpdateCheckState.Unconfigured -> {
                    StatusInfoBox(
                        icon = Icons.Rounded.WarningAmber,
                        tint = AmberDrive,
                        title = "Repository GitHub Belum Terhubung",
                        body = "Masukkan alamat repository (owner/repository) Anda lalu tekan Simpan untuk terhubung dengan halaman GitHub Releases."
                    )
                }

                UpdateCheckState.Idle -> {
                    StatusInfoBox(
                        icon = Icons.Rounded.Security,
                        tint = MaterialTheme.colorScheme.primary,
                        title = "Siap Memeriksa Pembaruan (${state.releaseChannel.label})",
                        body = if (state.githubRepoSlug.isBlank()) {
                            "Isi repository GitHub Anda di atas lalu tekan CHECK FOR UPDATES."
                        } else {
                            "Terhubung ke https://github.com/${state.githubRepoSlug}/releases"
                        }
                    )
                }

                UpdateCheckState.Checking -> {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Memeriksa GitHub Releases API...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }

                is UpdateCheckState.UpToDate -> {
                    StatusInfoBox(
                        icon = Icons.Rounded.CheckCircle,
                        tint = EmeraldSafe,
                        title = "DRIVE AI Sudah Terbaru (${status.latestRelease.tagName})",
                        body = "Saluran ${state.releaseChannel.label} • Rilis: ${status.latestRelease.publishedAtFormatted}"
                    )
                }

                is UpdateCheckState.UpdateAvailable -> {
                    StatusInfoBox(
                        icon = Icons.Rounded.SystemUpdate,
                        tint = EmeraldSafe,
                        title = "Pembaruan Tersedia: ${status.latestRelease.releaseName}",
                        body = "Versi terpasang v${status.installedVersion} → Terbaru ${status.latestRelease.tagName}"
                    )
                }

                is UpdateCheckState.Error -> {
                    StatusInfoBox(
                        icon = Icons.Rounded.ErrorOutline,
                        tint = RoseAlert,
                        title = "Pemeriksaan Pembaruan Gagal",
                        body = status.message
                    )
                }
            }

            // Latest release metadata details
            if (latestRelease != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = CockpitSurfaceElevated,
                    border = BorderStroke(1.dp, CockpitCardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Versi Terbaru di GitHub: ${latestRelease.tagName} (${if (latestRelease.isPrerelease) "BETA" else "STABLE"})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Tanggal Rilis: ${latestRelease.publishedAtFormatted}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = "File APK: ${latestRelease.apkAssetName ?: "Belum terlampir"} • Ukuran: ${GitHubUrlValidator.formatBytes(latestRelease.apkSizeBytes)}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        val shaPreview = latestRelease.sha256Expected?.take(16)
                        Text(
                            text = when {
                                shaPreview != null -> "Checksum SHA-256: $shaPreview... (siap diverifikasi)"
                                latestRelease.sha256AssetUrl != null -> "Checksum SHA-256: Tersedia sebagai asset .sha256"
                                else -> "Checksum SHA-256: Tidak ditemukan pada rilis ini"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = latestRelease.bodyMarkdown.lines().take(3).joinToString("\n"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }

            // 3 Required Primary Buttons
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onCheckForUpdates,
                    enabled = state.updateCheckState !is UpdateCheckState.Checking &&
                        state.apkDownloadState !is ApkDownloadState.Downloading,
                    modifier = Modifier.testTag("check_updates_button")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("CHECK FOR UPDATES")
                }

                Button(
                    onClick = onDownloadLatestApk,
                    enabled = latestRelease?.apkDownloadUrl != null &&
                        state.apkDownloadState !is ApkDownloadState.Downloading &&
                        state.apkDownloadState !is ApkDownloadState.VerifyingChecksum,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                    modifier = Modifier.testTag("download_apk_button")
                ) {
                    Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("DOWNLOAD LATEST APK")
                }

                OutlinedButton(
                    onClick = { showReleaseNotesDialog = true },
                    enabled = latestRelease != null || GitHubUrlValidator.isValidRepoSlug(state.githubRepoSlug),
                    modifier = Modifier.testTag("view_release_notes_button")
                ) {
                    Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("VIEW RELEASE NOTES")
                }
            }

            // Download & Verification Flow Status
            when (val dl = state.apkDownloadState) {
                ApkDownloadState.Idle -> Unit

                is ApkDownloadState.Downloading -> {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = CockpitSurfaceElevated,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Mengunduh APK... ${dl.progressPercent}% (${GitHubUrlValidator.formatBytes(dl.downloadedBytes)} / ${GitHubUrlValidator.formatBytes(dl.totalBytes)})",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            LinearProgressIndicator(
                                progress = { (dl.progressPercent / 100f).coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                ApkDownloadState.VerifyingChecksum -> {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Memverifikasi integritas checksum SHA-256...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }

                is ApkDownloadState.ReadyToInstall -> {
                    StatusInfoBox(
                        icon = if (dl.signatureMatchesApp == false) Icons.Rounded.WarningAmber else Icons.Rounded.CheckCircle,
                        tint = if (dl.signatureMatchesApp == false) AmberDrive else EmeraldSafe,
                        title = "Unduhan & Verifikasi SHA-256 Berhasil (${dl.fileName})",
                        body = "SHA-256: ${dl.actualSha256.take(20)}...\n${dl.signatureNote}"
                    )
                    Button(
                        onClick = onInstallDownloadedApk,
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldSafe),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("install_apk_button")
                    ) {
                        Icon(Icons.Rounded.InstallMobile, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("INSTAL APK VIA ANDROID PACKAGE INSTALLER")
                    }
                }

                is ApkDownloadState.Failed -> {
                    StatusInfoBox(
                        icon = Icons.Rounded.ErrorOutline,
                        tint = RoseAlert,
                        title = "Unduhan / Verifikasi Gagal",
                        body = dl.message
                    )
                }
            }
        }
    }

    if (showReleaseNotesDialog) {
        AlertDialog(
            onDismissRequest = { showReleaseNotesDialog = false },
            title = {
                Text(latestRelease?.releaseName ?: "Release Notes GitHub")
            },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (latestRelease != null) {
                        Text(
                            text = "Versi: ${latestRelease.tagName} • Rilis: ${latestRelease.publishedAtFormatted}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Asset: ${latestRelease.apkAssetName ?: "-"} (${GitHubUrlValidator.formatBytes(latestRelease.apkSizeBytes)})",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = latestRelease.bodyMarkdown,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    } else {
                        Text(
                            text = "Belum ada data rilis yang dimuat. Anda dapat membuka halaman GitHub Releases resmi di browser atau tekan CHECK FOR UPDATES terlebih dahulu.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            },
            confirmButton = {
                if (GitHubUrlValidator.isValidRepoSlug(state.githubRepoSlug)) {
                    Button(
                        onClick = {
                            showReleaseNotesDialog = false
                            onOpenGitHubReleasesPage()
                        }
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Buka GitHub Releases")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showReleaseNotesDialog = false }) {
                    Text("Tutup")
                }
            }
        )
    }
}

@Composable
private fun StatusInfoBox(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: androidx.compose.ui.graphics.Color,
    title: String,
    body: String
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = tint.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onBackground)
                Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

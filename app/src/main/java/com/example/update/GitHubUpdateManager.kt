package com.example.update

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.BuildConfig
import com.example.R
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.Path
import retrofit2.http.Query
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

interface GitHubReleasesApi {
    @Headers(
        "Accept: application/vnd.github+json",
        "X-GitHub-Api-Version: 2022-11-28",
        "User-Agent: DRIVE-AI-Android-Updater"
    )
    @GET("repos/{owner}/{repo}/releases")
    suspend fun getReleases(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Query("per_page") perPage: Int = 15
    ): List<GitHubReleaseDto>
}

class GitHubUpdateManager(
    private val context: Context,
    private val okHttpClient: OkHttpClient = defaultOkHttpClient(),
    private val releasesApi: GitHubReleasesApi = defaultReleasesApi(okHttpClient),
    private val textDownloader: (String) -> String? = { url -> fetchTextOverHttps(okHttpClient, url) },
    private val updatesDirProvider: () -> File = { File(context.filesDir, "updates") },
    private val onNotifyComplete: ((File) -> Unit)? = null
) {

    fun installedVersionName(): String = BuildConfig.VERSION_NAME
    fun installedVersionCode(): Int = BuildConfig.VERSION_CODE

    fun defaultRepoSlug(): String = GitHubUrlValidator.normalizeRepoSlug(BuildConfig.DEFAULT_GITHUB_REPO)

    fun buildOfficialReleasesPageUrl(repoSlug: String): String? {
        val normalized = GitHubUrlValidator.normalizeRepoSlug(repoSlug)
        return if (GitHubUrlValidator.isValidRepoSlug(normalized)) {
            "https://github.com/$normalized/releases"
        } else {
            null
        }
    }

    suspend fun checkForUpdates(
        repoSlug: String,
        channel: ReleaseChannel,
        installedVersion: String = installedVersionName()
    ): UpdateCheckState = withContext(Dispatchers.IO) {
        val normalized = GitHubUrlValidator.normalizeRepoSlug(repoSlug)
        if (normalized.isBlank()) {
            return@withContext UpdateCheckState.Unconfigured
        }
        if (!GitHubUrlValidator.isValidRepoSlug(normalized)) {
            return@withContext UpdateCheckState.Error("Format repository GitHub tidak valid. Gunakan format owner/repository.")
        }

        val (owner, repo) = normalized.split("/", limit = 2)
        try {
            val releases = releasesApi.getReleases(owner = owner, repo = repo)
            val eligible = releases
                .filterNot { it.draft }
                .filter { dto ->
                    when (channel) {
                        ReleaseChannel.STABLE -> !dto.prerelease
                        ReleaseChannel.BETA -> true
                    }
                }

            val parsedCandidates = eligible.mapNotNull { dto ->
                val semver = SemanticVersion.parse(dto.tagName) ?: SemanticVersion.parse(dto.name)
                if (semver == null) null else semver to dto
            }.sortedByDescending { it.first }

            val bestPair = parsedCandidates.firstOrNull()
                ?: return@withContext UpdateCheckState.Error(
                    if (channel == ReleaseChannel.STABLE) {
                        "Belum ada rilis STABLE yang dipublikasikan di GitHub Releases untuk $normalized."
                    } else {
                        "Belum ada rilis di GitHub Releases untuk $normalized."
                    }
                )

            val (latestSemVer, dto) = bestPair
            val info = mapReleaseDto(dto, latestSemVer)

            val installedSemVer = SemanticVersion.parse(installedVersion) ?: SemanticVersion(1, 0, 0)
            val now = System.currentTimeMillis()
            if (latestSemVer.isNewerThan(installedSemVer)) {
                UpdateCheckState.UpdateAvailable(
                    installedVersion = installedSemVer.formatted(),
                    latestRelease = info,
                    checkedAtEpochMs = now
                )
            } else {
                UpdateCheckState.UpToDate(
                    installedVersion = installedSemVer.formatted(),
                    latestRelease = info,
                    checkedAtEpochMs = now
                )
            }
        } catch (http: HttpException) {
            val msg = when (http.code()) {
                404 -> "Repository $normalized atau GitHub Releases tidak ditemukan (404). Jika repository masih Private, ubah visibilitas ke Public agar rilis APK dapat diakses."
                403 -> "Batas permintaan GitHub API tercapai sementara (403). Coba lagi nanti."
                else -> "GitHub API mengembalikan status ${http.code()}."
            }
            UpdateCheckState.Error(msg)
        } catch (e: Exception) {
            UpdateCheckState.Error("Gagal memeriksa pembaruan dari GitHub: ${e.localizedMessage ?: "koneksi terputus"}")
        }
    }

    internal fun mapReleaseDto(dto: GitHubReleaseDto, semVer: SemanticVersion): GitHubReleaseInfo {
        val apkAsset = dto.assets.firstOrNull {
            it.name.endsWith(".apk", ignoreCase = true) && it.name.startsWith("DRIVE-AI", ignoreCase = true)
        } ?: dto.assets.firstOrNull {
            it.name.endsWith(".apk", ignoreCase = true)
        }

        val shaAsset = dto.assets.firstOrNull { asset ->
            val lower = asset.name.lowercase(Locale.ROOT)
            lower.endsWith(".sha256") || lower == "checksums.txt"
        }

        val safeApkUrl = apkAsset?.browserDownloadUrl?.takeIf { GitHubUrlValidator.isTrustedGitHubAssetUrl(it) }
        val safeShaUrl = shaAsset?.browserDownloadUrl?.takeIf { GitHubUrlValidator.isTrustedGitHubAssetUrl(it) }
        val safeHtmlUrl = dto.htmlUrl.takeIf { GitHubUrlValidator.isTrustedGitHubPageUrl(it) } ?: ""

        val inlineSha = GitHubUrlValidator.extractSha256FromText(dto.body)

        return GitHubReleaseInfo(
            tagName = dto.tagName.ifBlank { "v${semVer.formatted()}" },
            versionName = semVer.formatted(),
            releaseName = dto.name?.takeIf { it.isNotBlank() } ?: "DRIVE AI v${semVer.formatted()}",
            publishedAtIso = dto.publishedAt.orEmpty(),
            publishedAtFormatted = formatIsoDate(dto.publishedAt),
            isPrerelease = dto.prerelease,
            htmlUrl = safeHtmlUrl,
            bodyMarkdown = dto.body?.takeIf { it.isNotBlank() } ?: "Tidak ada catatan perubahan tambahan pada rilis ini.",
            apkAssetName = apkAsset?.name,
            apkDownloadUrl = safeApkUrl,
            apkSizeBytes = apkAsset?.size ?: 0L,
            sha256Expected = inlineSha,
            sha256AssetUrl = safeShaUrl
        )
    }

    suspend fun downloadAndVerifyApk(
        release: GitHubReleaseInfo,
        onStateChanged: (ApkDownloadState) -> Unit
    ): ApkDownloadState = withContext(Dispatchers.IO) {
        val downloadUrl = release.apkDownloadUrl
        val assetName = release.apkAssetName
        if (downloadUrl.isNullOrBlank() || assetName.isNullOrBlank()) {
            val err = ApkDownloadState.Failed("Asset file APK belum tersedia pada rilis ${release.tagName}.")
            onStateChanged(err)
            return@withContext err
        }

        if (!GitHubUrlValidator.isTrustedGitHubAssetUrl(downloadUrl)) {
            val err = ApkDownloadState.Failed("URL unduhan ditolak karena bukan domain HTTPS GitHub resmi.")
            onStateChanged(err)
            return@withContext err
        }

        val expectedSha256 = resolveExpectedSha256(release)
        if (expectedSha256.isNullOrBlank()) {
            val err = ApkDownloadState.Failed(
                "Checksum SHA-256 tidak ditemukan pada asset (.sha256) maupun catatan rilis. Unduhan dibatalkan demi keamanan."
            )
            onStateChanged(err)
            return@withContext err
        }

        val updatesDir = updatesDirProvider().apply { mkdirs() }
        // Keep only the latest file cleanly to avoid cluttering storage
        updatesDir.listFiles()?.forEach { old -> if (old.isFile) old.delete() }
        val safeFileName = assetName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val targetFile = File(updatesDir, safeFileName)

        try {
            onStateChanged(ApkDownloadState.Downloading(0, 0L, release.apkSizeBytes))
            val request = Request.Builder()
                .url(downloadUrl)
                .header("Accept", "application/octet-stream")
                .header("User-Agent", "DRIVE-AI-Android-Updater")
                .build()

            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val err = ApkDownloadState.Failed("Gagal mengunduh APK (HTTP ${response.code}).")
                    onStateChanged(err)
                    return@withContext err
                }
                val finalUrl = response.request.url.toString()
                if (!GitHubUrlValidator.isTrustedGitHubAssetUrl(finalUrl)) {
                    val err = ApkDownloadState.Failed("Redirect URL unduhan tidak berasal dari server GitHub tepercaya.")
                    onStateChanged(err)
                    return@withContext err
                }

                val body = response.body ?: run {
                    val err = ApkDownloadState.Failed("Respons unduhan dari server GitHub kosong.")
                    onStateChanged(err)
                    return@withContext err
                }
                val totalBytes = body.contentLength().takeIf { it > 0L } ?: release.apkSizeBytes
                val digest = MessageDigest.getInstance("SHA-256")
                var downloaded = 0L
                var lastPct = -1

                body.byteStream().use { input ->
                    FileOutputStream(targetFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            digest.update(buffer, 0, read)
                            downloaded += read
                            val pct = if (totalBytes > 0L) {
                                ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 100)
                            } else {
                                0
                            }
                            if (pct != lastPct) {
                                lastPct = pct
                                onStateChanged(ApkDownloadState.Downloading(pct, downloaded, totalBytes))
                            }
                        }
                        output.flush()
                    }
                }

                onStateChanged(ApkDownloadState.VerifyingChecksum)
                val actualSha256 = digest.digest().joinToString("") { "%02x".format(it) }
                if (!actualSha256.equals(expectedSha256, ignoreCase = true)) {
                    targetFile.delete()
                    val err = ApkDownloadState.Failed(
                        "Verifikasi SHA-256 gagal! File APK tidak cocok dengan checksum rilis dan telah dihapus."
                    )
                    onStateChanged(err)
                    return@withContext err
                }

                val (sigMatches, sigNote) = compareArchiveSignatureWithInstalled(targetFile)
                val ready = ApkDownloadState.ReadyToInstall(
                    filePath = targetFile.absolutePath,
                    fileName = safeFileName,
                    sha256Verified = true,
                    expectedSha256 = expectedSha256,
                    actualSha256 = actualSha256,
                    signatureMatchesApp = sigMatches,
                    signatureNote = sigNote
                )
                if (onNotifyComplete != null) {
                    onNotifyComplete.invoke(targetFile)
                } else {
                    postDownloadCompleteNotification(targetFile)
                }
                onStateChanged(ready)
                return@withContext ready
            }
        } catch (e: Exception) {
            if (targetFile.exists()) targetFile.delete()
            val err = ApkDownloadState.Failed("Unduhan gagal: ${e.localizedMessage ?: "kesalahan jaringan"}")
            onStateChanged(err)
            return@withContext err
        }
    }

    private fun resolveExpectedSha256(release: GitHubReleaseInfo): String? {
        release.sha256Expected?.takeIf { it.length == 64 }?.let { return it }
        val shaUrl = release.sha256AssetUrl ?: return null
        if (!GitHubUrlValidator.isTrustedGitHubAssetUrl(shaUrl)) return null
        val content = textDownloader(shaUrl) ?: return null
        return GitHubUrlValidator.extractSha256FromText(content)
    }

    fun canRequestPackageInstalls(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun buildUnknownSourcesSettingsIntent(): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun buildInstallApkIntent(apkFile: File): Intent {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun launchPackageInstaller(apkFile: File): InstallerLaunchResult {
        if (!apkFile.exists()) return InstallerLaunchResult.FAILED
        return try {
            if (!canRequestPackageInstalls()) {
                context.startActivity(buildUnknownSourcesSettingsIntent())
                InstallerLaunchResult.PERMISSION_REQUIRED
            } else {
                context.startActivity(buildInstallApkIntent(apkFile))
                InstallerLaunchResult.LAUNCHED
            }
        } catch (_: Exception) {
            InstallerLaunchResult.FAILED
        }
    }

    @Suppress("DEPRECATION")
    private fun compareArchiveSignatureWithInstalled(apkFile: File): Pair<Boolean?, String> {
        return try {
            val pm = context.packageManager
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                PackageManager.GET_SIGNING_CERTIFICATES
            } else {
                PackageManager.GET_SIGNATURES
            }
            val installedInfo = pm.getPackageInfo(context.packageName, flags)
            val archiveInfo = pm.getPackageArchiveInfo(apkFile.absolutePath, flags)
                ?: return null to "Metadata tanda tangan APK akan diperiksa oleh Android Package Installer."

            val installedDigests = extractSignatureSha256Set(installedInfo)
            val archiveDigests = extractSignatureSha256Set(archiveInfo)

            if (installedDigests.isEmpty() || archiveDigests.isEmpty()) {
                null to "Tanda tangan APK akan divalidasi oleh Android Package Installer saat pemasangan."
            } else if (installedDigests.intersect(archiveDigests).isNotEmpty()) {
                true to "Signature APK cocok dengan versi terpasang — pembaruan aman tanpa menghapus data pengguna."
            } else {
                false to "Peringatan: Signature APK berbeda dari versi yang terpasang (mis. debug vs release). Android dapat menolak pembaruan langsung; cadangkan data atau instal ulang jika ditolak."
            }
        } catch (_: Exception) {
            null to "Tanda tangan APK akan diperiksa langsung oleh Android Package Installer."
        }
    }

    @Suppress("DEPRECATION")
    private fun extractSignatureSha256Set(info: PackageInfo): Set<String> {
        val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.signingInfo?.apkContentsSigners
        } else {
            info.signatures
        } ?: return emptySet()

        val md = MessageDigest.getInstance("SHA-256")
        return signatures.map { sig ->
            md.digest(sig.toByteArray()).joinToString("") { "%02x".format(it) }
        }.toSet()
    }

    private fun postDownloadCompleteNotification(apkFile: File) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        try {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = NotificationChannel(
                    UPDATE_NOTIFICATION_CHANNEL_ID,
                    context.getString(R.string.update_channel_name),
                    NotificationManager.IMPORTANCE_DEFAULT
                )
                manager.createNotificationChannel(channel)
            }

            val installIntent = if (canRequestPackageInstalls()) {
                buildInstallApkIntent(apkFile)
            } else {
                buildUnknownSourcesSettingsIntent()
            }
            val pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            val pendingIntent = PendingIntent.getActivity(context, 505, installIntent, pendingFlags)

            val notification = NotificationCompat.Builder(context, UPDATE_NOTIFICATION_CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(context.getString(R.string.update_download_complete_title))
                .setContentText(context.getString(R.string.update_download_complete_body))
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .addAction(
                    android.R.drawable.stat_sys_download_done,
                    "Instal APK",
                    pendingIntent
                )
                .build()

            NotificationManagerCompat.from(context).notify(UPDATE_NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
            // Safely ignored if notification permission revoked mid-download
        }
    }

    private fun formatIsoDate(iso: String?): String {
        if (iso.isNullOrBlank()) return "-"
        return try {
            val parser = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            val date = parser.parse(iso.trim()) ?: return iso.take(10)
            SimpleDateFormat("d MMM yyyy • HH:mm", Locale.forLanguageTag("id-ID")).format(date)
        } catch (_: Exception) {
            iso.take(10)
        }
    }

    companion object {
        const val UPDATE_NOTIFICATION_CHANNEL_ID = "drive_ai_updates"
        private const val UPDATE_NOTIFICATION_ID = 7001

        fun defaultOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()

        fun defaultReleasesApi(client: OkHttpClient): GitHubReleasesApi {
            val moshi = Moshi.Builder()
                .addLast(KotlinJsonAdapterFactory())
                .build()
            return Retrofit.Builder()
                .baseUrl("https://api.github.com/")
                .client(client)
                .addConverterFactory(MoshiConverterFactory.create(moshi))
                .build()
                .create(GitHubReleasesApi::class.java)
        }

        private fun fetchTextOverHttps(client: OkHttpClient, url: String): String? {
            if (!GitHubUrlValidator.isTrustedGitHubAssetUrl(url)) return null
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "DRIVE-AI-Android-Updater")
                .build()
            return try {
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return null
                    if (!GitHubUrlValidator.isTrustedGitHubAssetUrl(resp.request.url.toString())) return null
                    resp.body?.string()
                }
            } catch (_: Exception) {
                null
            }
        }
    }
}

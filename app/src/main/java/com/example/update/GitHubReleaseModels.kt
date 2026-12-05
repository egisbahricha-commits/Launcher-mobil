package com.example.update

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import java.net.URI
import java.util.Locale

enum class ReleaseChannel(val id: String, val label: String, val description: String) {
    STABLE("STABLE", "STABLE", "Rilis teruji dan siap digunakan sehari-hari"),
    BETA("BETA", "BETA", "Rilis percobaan / pra-rilis untuk pengujian fitur baru");

    companion object {
        fun fromId(raw: String?): ReleaseChannel {
            return entries.firstOrNull { it.id.equals(raw?.trim(), ignoreCase = true) } ?: STABLE
        }
    }
}

data class SemanticVersion(
    val major: Int,
    val minor: Int,
    val patch: Int,
    val preRelease: String? = null
) : Comparable<SemanticVersion> {

    override fun compareTo(other: SemanticVersion): Int {
        if (major != other.major) return major.compareTo(other.major)
        if (minor != other.minor) return minor.compareTo(other.minor)
        if (patch != other.patch) return patch.compareTo(other.patch)

        // SemVer 2.0.0: normal version has higher precedence than a pre-release version
        if (preRelease == null && other.preRelease == null) return 0
        if (preRelease == null) return 1
        if (other.preRelease == null) return -1

        val aParts = preRelease.split(".")
        val bParts = other.preRelease.split(".")
        val max = maxOf(aParts.size, bParts.size)
        for (i in 0 until max) {
            val a = aParts.getOrNull(i) ?: return -1
            val b = bParts.getOrNull(i) ?: return 1
            val aNum = a.toIntOrNull()
            val bNum = b.toIntOrNull()
            val cmp = when {
                aNum != null && bNum != null -> aNum.compareTo(bNum)
                aNum != null -> -1
                bNum != null -> 1
                else -> a.compareTo(b, ignoreCase = true)
            }
            if (cmp != 0) return cmp
        }
        return 0
    }

    fun isNewerThan(installed: SemanticVersion): Boolean = this > installed

    fun formatted(): String {
        val base = "$major.$minor.$patch"
        return if (preRelease.isNullOrBlank()) base else "$base-$preRelease"
    }

    companion object {
        private val SEMVER_REGEX = Regex("^v?(\\d+)(?:\\.(\\d+))?(?:\\.(\\d+))?(?:-([0-9A-Za-z.-]+))?(?:\\+.*)?$")

        fun parse(raw: String?): SemanticVersion? {
            val cleaned = raw?.trim().orEmpty()
            if (cleaned.isEmpty()) return null
            val match = SEMVER_REGEX.matchEntire(cleaned) ?: return null
            val major = match.groupValues[1].toIntOrNull() ?: return null
            val minor = match.groupValues[2].toIntOrNull() ?: 0
            val patch = match.groupValues[3].toIntOrNull() ?: 0
            val pre = match.groupValues[4].takeIf { it.isNotBlank() }
            return SemanticVersion(major, minor, patch, pre)
        }
    }
}

@JsonClass(generateAdapter = true)
data class GitHubReleaseAssetDto(
    val name: String = "",
    val size: Long = 0L,
    @Json(name = "browser_download_url") val browserDownloadUrl: String = "",
    @Json(name = "content_type") val contentType: String = ""
)

@JsonClass(generateAdapter = true)
data class GitHubReleaseDto(
    @Json(name = "tag_name") val tagName: String = "",
    val name: String? = null,
    val body: String? = null,
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    @Json(name = "published_at") val publishedAt: String? = null,
    @Json(name = "html_url") val htmlUrl: String = "",
    val assets: List<GitHubReleaseAssetDto> = emptyList()
)

data class GitHubReleaseInfo(
    val tagName: String,
    val versionName: String,
    val releaseName: String,
    val publishedAtIso: String,
    val publishedAtFormatted: String,
    val isPrerelease: Boolean,
    val htmlUrl: String,
    val bodyMarkdown: String,
    val apkAssetName: String?,
    val apkDownloadUrl: String?,
    val apkSizeBytes: Long,
    val sha256Expected: String?,
    val sha256AssetUrl: String?
)

sealed interface UpdateCheckState {
    data object Unconfigured : UpdateCheckState
    data object Idle : UpdateCheckState
    data object Checking : UpdateCheckState
    data class UpToDate(
        val installedVersion: String,
        val latestRelease: GitHubReleaseInfo,
        val checkedAtEpochMs: Long
    ) : UpdateCheckState

    data class UpdateAvailable(
        val installedVersion: String,
        val latestRelease: GitHubReleaseInfo,
        val checkedAtEpochMs: Long
    ) : UpdateCheckState

    data class Error(val message: String) : UpdateCheckState
}

sealed interface ApkDownloadState {
    data object Idle : ApkDownloadState
    data class Downloading(
        val progressPercent: Int,
        val downloadedBytes: Long,
        val totalBytes: Long
    ) : ApkDownloadState

    data object VerifyingChecksum : ApkDownloadState

    data class ReadyToInstall(
        val filePath: String,
        val fileName: String,
        val sha256Verified: Boolean,
        val expectedSha256: String?,
        val actualSha256: String,
        val signatureMatchesApp: Boolean?,
        val signatureNote: String
    ) : ApkDownloadState

    data class Failed(val message: String) : ApkDownloadState
}

enum class InstallerLaunchResult {
    LAUNCHED,
    PERMISSION_REQUIRED,
    FAILED
}

object GitHubUrlValidator {
    private val REPO_SLUG_REGEX = Regex("^[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$")
    private val SHA256_REGEX = Regex("(?i)\\b([a-f0-9]{64})\\b")

    private val TRUSTED_ASSET_HOSTS = setOf(
        "github.com",
        "api.github.com",
        "objects.githubusercontent.com",
        "release-assets.githubusercontent.com",
        "github-releases.githubusercontent.com"
    )

    private val TRUSTED_PAGE_HOSTS = setOf(
        "github.com",
        "www.github.com"
    )

    fun normalizeRepoSlug(raw: String?): String {
        val trimmed = raw?.trim().orEmpty()
            .removePrefix("https://github.com/")
            .removePrefix("http://github.com/")
            .removeSuffix(".git")
            .trim('/')
        return trimmed
    }

    fun isValidRepoSlug(raw: String?): Boolean {
        val normalized = normalizeRepoSlug(raw)
        return REPO_SLUG_REGEX.matches(normalized)
    }

    fun isTrustedGitHubAssetUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        return try {
            val uri = URI(url.trim())
            val scheme = uri.scheme?.lowercase(Locale.ROOT)
            val host = uri.host?.lowercase(Locale.ROOT)
            scheme == "https" && host != null && host in TRUSTED_ASSET_HOSTS
        } catch (_: Exception) {
            false
        }
    }

    fun isTrustedGitHubPageUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        return try {
            val uri = URI(url.trim())
            val scheme = uri.scheme?.lowercase(Locale.ROOT)
            val host = uri.host?.lowercase(Locale.ROOT)
            scheme == "https" && host != null && host in TRUSTED_PAGE_HOSTS
        } catch (_: Exception) {
            false
        }
    }

    fun extractSha256FromText(text: String?): String? {
        if (text.isNullOrBlank()) return null
        return SHA256_REGEX.find(text)?.groupValues?.getOrNull(1)?.lowercase(Locale.ROOT)
    }

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "-"
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        return if (mb >= 1.0) {
            String.format(Locale.US, "%.2f MB", mb)
        } else {
            String.format(Locale.US, "%.0f KB", kb)
        }
    }
}

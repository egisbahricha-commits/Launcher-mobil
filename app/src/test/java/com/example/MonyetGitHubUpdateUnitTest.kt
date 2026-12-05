package com.example

import android.content.ContextWrapper
import com.example.update.ApkDownloadState
import com.example.update.GitHubReleaseAssetDto
import com.example.update.GitHubReleaseDto
import com.example.update.GitHubReleasesApi
import com.example.update.GitHubUpdateManager
import com.example.update.GitHubUrlValidator
import com.example.update.ReleaseChannel
import com.example.update.SemanticVersion
import com.example.update.UpdateCheckState
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import retrofit2.HttpException
import retrofit2.Response as RetrofitResponse
import java.io.File
import java.security.MessageDigest

private class FakeGitHubReleasesApi(
    var releasesToReturn: List<GitHubReleaseDto> = emptyList(),
    var httpErrorCode: Int? = null
) : GitHubReleasesApi {
    var lastOwner: String? = null
    var lastRepo: String? = null

    override suspend fun getReleases(owner: String, repo: String, perPage: Int): List<GitHubReleaseDto> {
        lastOwner = owner
        lastRepo = repo
        httpErrorCode?.let { code ->
            throw HttpException(RetrofitResponse.error<List<GitHubReleaseDto>>(code, "".toResponseBody(null)))
        }
        return releasesToReturn
    }
}

private class TestContextStub : ContextWrapper(null) {
    override fun getPackageName(): String = "com.aistudio.monyetmusic.kmpzqx"
}

class MonyetGitHubUpdateUnitTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `semantic version parser orders stable and prerelease versions accurately`() {
        val v100 = SemanticVersion.parse("v1.0.0")!!
        val v110Beta1 = SemanticVersion.parse("1.1.0-beta.1")!!
        val v110Beta2 = SemanticVersion.parse("v1.1.0-beta.2")!!
        val v110 = SemanticVersion.parse("1.1.0")!!
        val v200 = SemanticVersion.parse("v2.0.0")!!

        assertTrue(v110Beta1.isNewerThan(v100))
        assertTrue(v110Beta2.isNewerThan(v110Beta1))
        assertTrue(v110.isNewerThan(v110Beta2))
        assertTrue(v200.isNewerThan(v110))
        assertFalse(v100.isNewerThan(v100))
        assertNull(SemanticVersion.parse("invalid-version"))
    }

    @Test
    fun `github url validator enforces trusted https hosts and valid repo slugs`() {
        assertEquals("egisbahricha/drive-ai", GitHubUrlValidator.normalizeRepoSlug("https://github.com/egisbahricha/drive-ai.git"))
        assertTrue(GitHubUrlValidator.isValidRepoSlug("egisbahricha/drive-ai"))
        assertFalse(GitHubUrlValidator.isValidRepoSlug("only-owner"))
        assertFalse(GitHubUrlValidator.isValidRepoSlug("owner/repo/extra"))

        assertTrue(
            GitHubUrlValidator.isTrustedGitHubAssetUrl(
                "https://github.com/egisbahricha/drive-ai/releases/download/v1.1.0/DRIVE-AI-v1.1.0.apk"
            )
        )
        assertTrue(
            GitHubUrlValidator.isTrustedGitHubAssetUrl(
                "https://objects.githubusercontent.com/github-production-release-asset/123/DRIVE-AI-v1.1.0.apk"
            )
        )
        assertFalse(GitHubUrlValidator.isTrustedGitHubAssetUrl("http://github.com/owner/repo/releases/download/v1.0.0/app.apk"))
        assertFalse(GitHubUrlValidator.isTrustedGitHubAssetUrl("https://evil-mirror.example.com/DRIVE-AI-v1.0.0.apk"))

        val digest = GitHubUrlValidator.extractSha256FromText("SHA-256: a1b2c3d4e5f60718293a4b5c6d7e8f90123456789abcdef0123456789abcdef0")
        assertEquals("a1b2c3d4e5f60718293a4b5c6d7e8f90123456789abcdef0123456789abcdef0", digest)
    }

    @Test
    fun `update checker handles unconfigured repo channel filtering and version comparison`() = runBlocking {
        val fakeApi = FakeGitHubReleasesApi(
            releasesToReturn = listOf(
                GitHubReleaseDto(
                    tagName = "v1.3.0-draft",
                    name = "Draft",
                    draft = true,
                    prerelease = false
                ),
                GitHubReleaseDto(
                    tagName = "v1.2.0-beta.1",
                    name = "DRIVE AI v1.2.0 Beta 1",
                    body = "Uji coba fitur beta.\nSHA-256: 0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef",
                    draft = false,
                    prerelease = true,
                    publishedAt = "2026-12-05T03:00:00Z",
                    htmlUrl = "https://github.com/egis/drive-ai/releases/tag/v1.2.0-beta.1",
                    assets = listOf(
                        GitHubReleaseAssetDto(
                            name = "DRIVE-AI-v1.2.0-beta.1.apk",
                            size = 15_000_000L,
                            browserDownloadUrl = "https://github.com/egis/drive-ai/releases/download/v1.2.0-beta.1/DRIVE-AI-v1.2.0-beta.1.apk"
                        )
                    )
                ),
                GitHubReleaseDto(
                    tagName = "v1.1.0",
                    name = "DRIVE AI v1.1.0",
                    body = "Rilis stabil.\nSHA-256: abcdef0123456789abcdef0123456789abcdef0123456789abcdef0123456789",
                    draft = false,
                    prerelease = false,
                    publishedAt = "2026-12-04T10:00:00Z",
                    htmlUrl = "https://github.com/egis/drive-ai/releases/tag/v1.1.0",
                    assets = listOf(
                        GitHubReleaseAssetDto(
                            name = "DRIVE-AI-v1.1.0.apk",
                            size = 14_500_000L,
                            browserDownloadUrl = "https://github.com/egis/drive-ai/releases/download/v1.1.0/DRIVE-AI-v1.1.0.apk"
                        )
                    )
                )
            )
        )
        val manager = GitHubUpdateManager(
            context = TestContextStub(),
            releasesApi = fakeApi,
            updatesDirProvider = { tempFolder.root }
        )

        // Blank repo -> Unconfigured
        assertEquals(
            UpdateCheckState.Unconfigured,
            manager.checkForUpdates("", ReleaseChannel.STABLE, "1.0.0")
        )

        // Invalid slug -> Error
        assertTrue(manager.checkForUpdates("invalid_repo", ReleaseChannel.STABLE, "1.0.0") is UpdateCheckState.Error)

        // STABLE channel selects v1.1.0 and skips draft & prerelease
        val stableState = manager.checkForUpdates("egis/drive-ai", ReleaseChannel.STABLE, "1.0.0")
        assertTrue(stableState is UpdateCheckState.UpdateAvailable)
        val stableAvail = stableState as UpdateCheckState.UpdateAvailable
        assertEquals("v1.1.0", stableAvail.latestRelease.tagName)
        assertFalse(stableAvail.latestRelease.isPrerelease)
        assertEquals("egis", fakeApi.lastOwner)
        assertEquals("drive-ai", fakeApi.lastRepo)

        // BETA channel sees v1.2.0-beta.1 above v1.1.0
        val betaState = manager.checkForUpdates("egis/drive-ai", ReleaseChannel.BETA, "1.1.0")
        assertTrue(betaState is UpdateCheckState.UpdateAvailable)
        assertEquals("v1.2.0-beta.1", (betaState as UpdateCheckState.UpdateAvailable).latestRelease.tagName)

        // UpToDate when installed version matches latest STABLE
        val upToDate = manager.checkForUpdates("egis/drive-ai", ReleaseChannel.STABLE, "1.1.0")
        assertTrue(upToDate is UpdateCheckState.UpToDate)

        // HTTP 404 handled cleanly
        fakeApi.httpErrorCode = 404
        val notFound = manager.checkForUpdates("egis/drive-ai", ReleaseChannel.STABLE, "1.0.0")
        assertTrue(notFound is UpdateCheckState.Error)
        assertTrue((notFound as UpdateCheckState.Error).message.contains("404"))
    }

    @Test
    fun `apk download verifies sha256 integrity and deletes file on mismatch`() = runBlocking {
        val fakeApkBytes = "FAKE-APK-PAYLOAD-DRIVE-AI-V1.1.0".toByteArray()
        val expectedSha = MessageDigest.getInstance("SHA-256")
            .digest(fakeApkBytes)
            .joinToString("") { "%02x".format(it) }

        val mockInterceptor = Interceptor { chain ->
            Response.Builder()
                .request(chain.request())
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .body(fakeApkBytes.toResponseBody("application/vnd.android.package-archive".toMediaType()))
                .build()
        }
        val mockClient = OkHttpClient.Builder().addInterceptor(mockInterceptor).build()
        val updatesDir = File(tempFolder.root, "updates")
        var notificationFired = false

        val manager = GitHubUpdateManager(
            context = TestContextStub(),
            okHttpClient = mockClient,
            releasesApi = FakeGitHubReleasesApi(),
            textDownloader = { "$expectedSha  DRIVE-AI-v1.1.0.apk" },
            updatesDirProvider = { updatesDir },
            onNotifyComplete = { notificationFired = true }
        )

        val validRelease = manager.mapReleaseDto(
            GitHubReleaseDto(
                tagName = "v1.1.0",
                name = "DRIVE AI v1.1.0",
                body = "Pembaruan.",
                htmlUrl = "https://github.com/egis/drive-ai/releases/tag/v1.1.0",
                assets = listOf(
                    GitHubReleaseAssetDto(
                        name = "DRIVE-AI-v1.1.0.apk",
                        size = fakeApkBytes.size.toLong(),
                        browserDownloadUrl = "https://github.com/egis/drive-ai/releases/download/v1.1.0/DRIVE-AI-v1.1.0.apk"
                    ),
                    GitHubReleaseAssetDto(
                        name = "DRIVE-AI-v1.1.0.apk.sha256",
                        size = 80L,
                        browserDownloadUrl = "https://github.com/egis/drive-ai/releases/download/v1.1.0/DRIVE-AI-v1.1.0.apk.sha256"
                    )
                )
            ),
            SemanticVersion(1, 1, 0)
        )

        val observedStates = mutableListOf<ApkDownloadState>()
        val result = manager.downloadAndVerifyApk(validRelease) { observedStates.add(it) }

        assertTrue(result is ApkDownloadState.ReadyToInstall)
        val ready = result as ApkDownloadState.ReadyToInstall
        assertTrue(ready.sha256Verified)
        assertEquals(expectedSha, ready.actualSha256)
        assertTrue(File(ready.filePath).exists())
        assertTrue(notificationFired)
        assertTrue(observedStates.any { it is ApkDownloadState.Downloading })
        assertTrue(observedStates.any { it is ApkDownloadState.VerifyingChecksum })

        // Tampered checksum MUST fail and delete the unverified file
        val badShaRelease = validRelease.copy(
            sha256Expected = "0000000000000000000000000000000000000000000000000000000000000000",
            sha256AssetUrl = null
        )
        val failedChecksum = manager.downloadAndVerifyApk(badShaRelease) {}
        assertTrue(failedChecksum is ApkDownloadState.Failed)
        assertFalse(File(updatesDir, "DRIVE-AI-v1.1.0.apk").exists())

        // Untrusted URL MUST be rejected
        val untrustedUrlRelease = validRelease.copy(
            apkDownloadUrl = "https://untrusted.example.org/DRIVE-AI-v1.1.0.apk"
        )
        val failedUrl = manager.downloadAndVerifyApk(untrustedUrlRelease) {}
        assertTrue(failedUrl is ApkDownloadState.Failed)
    }
}

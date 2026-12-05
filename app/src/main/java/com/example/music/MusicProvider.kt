package com.example.music

import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.session.MediaController
import android.net.Uri
import android.provider.MediaStore
import android.util.Log
import com.example.engine.SmartDjRecommendation

data class MusicProviderStatus(
    val id: String,
    val displayName: String,
    val installed: Boolean,
    val resolvedPackageName: String?,
    val supportsMediaSession: Boolean,
    val supportsSearchIntent: Boolean,
    val supportsDeepLink: Boolean,
    val limitationsNote: String
)

data class MusicExecutionResult(
    val success: Boolean,
    val methodUsed: String,
    val message: String
)

interface MusicProvider {
    val id: String
    val displayName: String
    val packageCandidates: List<String>
    val limitationsNote: String

    fun resolveInstalledPackage(context: Context): String? {
        val pm = context.packageManager
        return packageCandidates.firstOrNull { pkg ->
            try {
                pm.getPackageInfo(pkg, 0)
                true
            } catch (_: PackageManager.NameNotFoundException) {
                false
            } catch (_: Exception) {
                false
            }
        }
    }

    fun getStatus(context: Context, activeMediaSessionPackage: String?): MusicProviderStatus

    fun openApp(context: Context): MusicExecutionResult

    fun executeRecommendation(
        context: Context,
        recommendation: SmartDjRecommendation,
        activeController: MediaController?,
        allowAutoSwitchWhenPlaying: Boolean,
        isCurrentlyPlaying: Boolean
    ): MusicExecutionResult
}

class YouTubeMusicMorpheProvider : MusicProvider {
    override val id: String = "yt_music_morphe"
    override val displayName: String = "YouTube Music Morphe"
    override val packageCandidates: List<String> = listOf(
        "com.morphe.android.apps.youtube.music",
        "app.revanced.android.apps.youtube.music",
        "com.google.android.apps.youtube.music"
    )
    override val limitationsNote: String =
        "Menggunakan MediaSession (jika izin akses notifikasi aktif), Intent MEDIA_PLAY_FROM_SEARCH, atau deep link music.youtube.com. Tidak mengasumsikan API pencarian playlist internal."

    override fun getStatus(context: Context, activeMediaSessionPackage: String?): MusicProviderStatus {
        val pkg = resolveInstalledPackage(context)
        return MusicProviderStatus(
            id = id,
            displayName = displayName,
            installed = pkg != null,
            resolvedPackageName = pkg,
            supportsMediaSession = activeMediaSessionPackage != null && activeMediaSessionPackage in packageCandidates,
            supportsSearchIntent = pkg != null,
            supportsDeepLink = true,
            limitationsNote = limitationsNote
        )
    }

    override fun openApp(context: Context): MusicExecutionResult {
        val pkg = resolveInstalledPackage(context)
        if (pkg != null) {
            val launchIntent = context.packageManager.getLaunchIntentForPackage(pkg)?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (launchIntent != null) {
                context.startActivity(launchIntent)
                return MusicExecutionResult(true, "App Launch", "Membuka $displayName ($pkg).")
            }
        }
        return launchWebFallback(context, "https://music.youtube.com")
    }

    override fun executeRecommendation(
        context: Context,
        recommendation: SmartDjRecommendation,
        activeController: MediaController?,
        allowAutoSwitchWhenPlaying: Boolean,
        isCurrentlyPlaying: Boolean
    ): MusicExecutionResult {
        if (isCurrentlyPlaying && !allowAutoSwitchWhenPlaying) {
            return MusicExecutionResult(
                success = false,
                methodUsed = "Protected Playback",
                message = "Musik sedang diputar dan pergantian otomatis dinonaktifkan oleh pengguna."
            )
        }

        val installedPkg = resolveInstalledPackage(context)
        val query = "${recommendation.recommendedGenre} ${recommendation.selectedMood.displayName}"

        // 1. If an active MediaController for this provider is paused and no explicit playlist override, resume or use search intent
        if (activeController != null && activeController.packageName in packageCandidates && recommendation.targetPlaylistUri.isNullOrBlank()) {
            return try {
                activeController.transportControls.play()
                MusicExecutionResult(true, "MediaSession", "Melanjutkan pemutaran di $displayName.")
            } catch (e: Exception) {
                Log.w(TAG, "MediaSession play failed", e)
                launchSearchOrDeepLink(context, installedPkg, recommendation, query)
            }
        }

        return launchSearchOrDeepLink(context, installedPkg, recommendation, query)
    }

    private fun launchSearchOrDeepLink(
        context: Context,
        installedPkg: String?,
        recommendation: SmartDjRecommendation,
        query: String
    ): MusicExecutionResult {
        // 2. Try official MEDIA_PLAY_FROM_SEARCH targeted at installed package
        if (installedPkg != null) {
            val searchIntent = Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).apply {
                setPackage(installedPkg)
                putExtra(MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/*")
                putExtra(SearchManager.QUERY, query)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (searchIntent.resolveActivity(context.packageManager) != null) {
                return try {
                    context.startActivity(searchIntent)
                    MusicExecutionResult(true, "MEDIA_PLAY_FROM_SEARCH", "Mengirim permintaan '$query' ke $displayName.")
                } catch (e: Exception) {
                    Log.w(TAG, "MEDIA_PLAY_FROM_SEARCH failed", e)
                    launchDeepLinkOrApp(context, installedPkg, recommendation, query)
                }
            }
        }
        return launchDeepLinkOrApp(context, installedPkg, recommendation, query)
    }

    private fun launchDeepLinkOrApp(
        context: Context,
        installedPkg: String?,
        recommendation: SmartDjRecommendation,
        query: String
    ): MusicExecutionResult {
        val uriString = recommendation.targetPlaylistUri?.takeIf {
            it.startsWith("https://music.youtube.com")
        } ?: "https://music.youtube.com/search?q=${Uri.encode(query)}"

        val deepLinkIntent = Intent(Intent.ACTION_VIEW, Uri.parse(uriString)).apply {
            if (installedPkg != null) setPackage(installedPkg)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(deepLinkIntent)
            MusicExecutionResult(
                true,
                "Deep Link",
                "Membuka rekomendasi '${recommendation.recommendedGenre}' di $displayName."
            )
        } catch (e: Exception) {
            Log.w(TAG, "Deep link launch failed", e)
            openApp(context)
        }
    }

    private fun launchWebFallback(context: Context, url: String): MusicExecutionResult {
        return try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            MusicExecutionResult(true, "Web Deep Link", "Aplikasi tidak terpasang; membuka YouTube Music di browser.")
        } catch (e: Exception) {
            MusicExecutionResult(false, "Unavailable", "YouTube Music Morphe belum terpasang dan browser tidak tersedia.")
        }
    }

    private companion object {
        const val TAG = "YTMorpheProvider"
    }
}

class SpotifyMusicProvider : MusicProvider {
    override val id: String = "spotify"
    override val displayName: String = "Spotify"
    override val packageCandidates: List<String> = listOf("com.spotify.music")
    override val limitationsNote: String =
        "Spotify di Android tanpa SDK App Remote resmi menggunakan Intent MEDIA_PLAY_FROM_SEARCH, deep link spotify:search:, atau kontrol MediaSession."

    override fun getStatus(context: Context, activeMediaSessionPackage: String?): MusicProviderStatus {
        val pkg = resolveInstalledPackage(context)
        return MusicProviderStatus(
            id = id,
            displayName = displayName,
            installed = pkg != null,
            resolvedPackageName = pkg,
            supportsMediaSession = activeMediaSessionPackage == "com.spotify.music",
            supportsSearchIntent = pkg != null,
            supportsDeepLink = pkg != null,
            limitationsNote = limitationsNote
        )
    }

    override fun openApp(context: Context): MusicExecutionResult {
        val pkg = resolveInstalledPackage(context) ?: return MusicExecutionResult(
            false,
            "Not Installed",
            "Aplikasi Spotify belum terpasang di tablet ini."
        )
        val intent = context.packageManager.getLaunchIntentForPackage(pkg)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return if (intent != null) {
            context.startActivity(intent)
            MusicExecutionResult(true, "App Launch", "Membuka Spotify.")
        } else {
            MusicExecutionResult(false, "Launch Error", "Tidak dapat membuka aktivitas utama Spotify.")
        }
    }

    override fun executeRecommendation(
        context: Context,
        recommendation: SmartDjRecommendation,
        activeController: MediaController?,
        allowAutoSwitchWhenPlaying: Boolean,
        isCurrentlyPlaying: Boolean
    ): MusicExecutionResult {
        if (isCurrentlyPlaying && !allowAutoSwitchWhenPlaying) {
            return MusicExecutionResult(
                false,
                "Protected Playback",
                "Musik sedang diputar dan pergantian otomatis dinonaktifkan oleh pengguna."
            )
        }
        val pkg = resolveInstalledPackage(context)
            ?: return MusicExecutionResult(false, "Not Installed", "Spotify tidak terpasang di perangkat ini.")

        val query = "${recommendation.recommendedGenre} ${recommendation.selectedMood.displayName}"
        val searchIntent = Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).apply {
            setPackage(pkg)
            putExtra(SearchManager.QUERY, query)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (searchIntent.resolveActivity(context.packageManager) != null) {
            return try {
                context.startActivity(searchIntent)
                MusicExecutionResult(true, "MEDIA_PLAY_FROM_SEARCH", "Mencari '$query' di Spotify.")
            } catch (_: Exception) {
                launchSpotifyDeepLink(context, pkg, recommendation, query)
            }
        }
        return launchSpotifyDeepLink(context, pkg, recommendation, query)
    }

    private fun launchSpotifyDeepLink(
        context: Context,
        pkg: String,
        recommendation: SmartDjRecommendation,
        query: String
    ): MusicExecutionResult {
        val uri = recommendation.targetPlaylistUri?.takeIf { it.startsWith("spotify:") }
            ?: "spotify:search:${Uri.encode(query)}"
        return try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(uri)).apply {
                setPackage(pkg)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            MusicExecutionResult(true, "Spotify Deep Link", "Membuka rekomendasi di Spotify.")
        } catch (_: Exception) {
            openApp(context)
        }
    }
}

class GenericAndroidMusicProvider : MusicProvider {
    override val id: String = "android_other"
    override val displayName: String = "Pemutar Musik Lainnya"
    override val packageCandidates: List<String> = emptyList()
    override val limitationsNote: String =
        "Mengandalkan pemutar musik Android default (CATEGORY_APP_MUSIC), MediaSession aktif, dan Intent MEDIA_PLAY_FROM_SEARCH sistem."

    override fun resolveInstalledPackage(context: Context): String? = null

    override fun getStatus(context: Context, activeMediaSessionPackage: String?): MusicProviderStatus {
        return MusicProviderStatus(
            id = id,
            displayName = displayName,
            installed = true,
            resolvedPackageName = activeMediaSessionPackage,
            supportsMediaSession = activeMediaSessionPackage != null,
            supportsSearchIntent = true,
            supportsDeepLink = false,
            limitationsNote = limitationsNote
        )
    }

    override fun openApp(context: Context): MusicExecutionResult {
        val intent = Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MUSIC).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            MusicExecutionResult(true, "CATEGORY_APP_MUSIC", "Membuka aplikasi musik Android default.")
        } catch (_: Exception) {
            MusicExecutionResult(false, "Unavailable", "Tidak ditemukan aplikasi musik default di perangkat.")
        }
    }

    override fun executeRecommendation(
        context: Context,
        recommendation: SmartDjRecommendation,
        activeController: MediaController?,
        allowAutoSwitchWhenPlaying: Boolean,
        isCurrentlyPlaying: Boolean
    ): MusicExecutionResult {
        if (isCurrentlyPlaying && !allowAutoSwitchWhenPlaying) {
            return MusicExecutionResult(
                false,
                "Protected Playback",
                "Musik sedang diputar dan pergantian otomatis dinonaktifkan oleh pengguna."
            )
        }
        if (activeController != null) {
            return try {
                activeController.transportControls.play()
                MusicExecutionResult(true, "Active MediaSession", "Memutar lewat MediaSession aktif (${activeController.packageName}).")
            } catch (_: Exception) {
                openApp(context)
            }
        }
        val query = "${recommendation.recommendedGenre} ${recommendation.selectedMood.displayName}"
        val searchIntent = Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).apply {
            putExtra(SearchManager.QUERY, query)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return if (searchIntent.resolveActivity(context.packageManager) != null) {
            context.startActivity(searchIntent)
            MusicExecutionResult(true, "System Search Intent", "Mengirim permintaan '$query' ke aplikasi musik sistem.")
        } else {
            openApp(context)
        }
    }
}

class MusicProviderRegistry(private val context: Context) {
    val providers: List<MusicProvider> = listOf(
        YouTubeMusicMorpheProvider(),
        SpotifyMusicProvider(),
        GenericAndroidMusicProvider()
    )

    fun getProvider(id: String): MusicProvider =
        providers.firstOrNull { it.id == id } ?: providers.first()

    fun getAllStatuses(activeMediaSessionPackage: String?): List<MusicProviderStatus> =
        providers.map { it.getStatus(context, activeMediaSessionPackage) }
}

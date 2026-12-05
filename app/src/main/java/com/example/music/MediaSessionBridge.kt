package com.example.music

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.util.Log
import android.view.KeyEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class MediaPlaybackSnapshot(
    val hasNotificationListenerAccess: Boolean = false,
    val activePackageName: String? = null,
    val trackTitle: String? = null,
    val artist: String? = null,
    val album: String? = null,
    val artwork: Bitmap? = null,
    val isPlaying: Boolean = false,
    val isAudioActiveFallback: Boolean = false
)

class MonyetMediaNotificationListenerService : NotificationListenerService() {
    override fun onListenerConnected() {
        super.onListenerConnected()
        MediaSessionBridge.onListenerConnected(applicationContext)
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        MediaSessionBridge.onListenerDisconnected()
    }
}

object MediaSessionBridge {
    private const val TAG = "MediaSessionBridge"

    private val _snapshot = MutableStateFlow(MediaPlaybackSnapshot())
    val snapshot: StateFlow<MediaPlaybackSnapshot> = _snapshot.asStateFlow()

    @Volatile
    private var activeController: MediaController? = null

    private var sessionManager: MediaSessionManager? = null
    private var listenerComponent: ComponentName? = null

    private val controllerCallback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) {
            updateFromController(activeController)
        }

        override fun onMetadataChanged(metadata: MediaMetadata?) {
            updateFromController(activeController)
        }
    }

    private val activeSessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
        bindPrimaryController(controllers.orEmpty())
    }

    fun isNotificationAccessGranted(context: Context): Boolean {
        val flat = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners").orEmpty()
        val target = ComponentName(context, MonyetMediaNotificationListenerService::class.java).flattenToString()
        return flat.split(":").any { it.equals(target, ignoreCase = true) }
    }

    fun openNotificationListenerSettings(context: Context) {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun refresh(context: Context) {
        val hasAccess = isNotificationAccessGranted(context)
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val audioActive = audioManager?.isMusicActive == true

        if (!hasAccess) {
            _snapshot.value = _snapshot.value.copy(
                hasNotificationListenerAccess = false,
                isAudioActiveFallback = audioActive,
                isPlaying = audioActive
            )
            return
        }

        try {
            val manager = context.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager
            val comp = ComponentName(context, MonyetMediaNotificationListenerService::class.java)
            sessionManager = manager
            listenerComponent = comp

            manager?.removeOnActiveSessionsChangedListener(activeSessionsListener)
            manager?.addOnActiveSessionsChangedListener(activeSessionsListener, comp)
            val controllers = manager?.getActiveSessions(comp).orEmpty()
            bindPrimaryController(controllers, audioActive)
        } catch (e: SecurityException) {
            Log.w(TAG, "Missing notification listener permission for MediaSessionManager", e)
            _snapshot.value = _snapshot.value.copy(
                hasNotificationListenerAccess = false,
                isAudioActiveFallback = audioActive,
                isPlaying = audioActive
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error refreshing MediaSessionBridge", e)
        }
    }

    internal fun onListenerConnected(context: Context) {
        refresh(context)
    }

    internal fun onListenerDisconnected() {
        activeController?.unregisterCallback(controllerCallback)
        activeController = null
        _snapshot.value = MediaPlaybackSnapshot(hasNotificationListenerAccess = false)
    }

    private fun bindPrimaryController(
        controllers: List<MediaController>,
        audioActiveFallback: Boolean = false
    ) {
        activeController?.unregisterCallback(controllerCallback)
        val chosen = controllers.firstOrNull {
            it.playbackState?.state == PlaybackState.STATE_PLAYING
        } ?: controllers.firstOrNull()

        activeController = chosen
        chosen?.registerCallback(controllerCallback)
        updateFromController(chosen, hasAccess = true, audioActiveFallback = audioActiveFallback)
    }

    private fun updateFromController(
        controller: MediaController?,
        hasAccess: Boolean = _snapshot.value.hasNotificationListenerAccess,
        audioActiveFallback: Boolean = false
    ) {
        if (controller == null) {
            _snapshot.value = MediaPlaybackSnapshot(
                hasNotificationListenerAccess = hasAccess,
                isAudioActiveFallback = audioActiveFallback,
                isPlaying = audioActiveFallback
            )
            return
        }
        val meta = controller.metadata
        val title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
        val artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
        val album = meta?.getString(MediaMetadata.METADATA_KEY_ALBUM)
        val art = meta?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_ART)
        val state = controller.playbackState?.state
        val playing = state == PlaybackState.STATE_PLAYING

        _snapshot.value = MediaPlaybackSnapshot(
            hasNotificationListenerAccess = true,
            activePackageName = controller.packageName,
            trackTitle = title,
            artist = artist,
            album = album,
            artwork = art,
            isPlaying = playing,
            isAudioActiveFallback = audioActiveFallback
        )
    }

    fun getActiveController(): MediaController? = activeController

    fun play(context: Context): Boolean {
        val controller = activeController
        if (controller != null) {
            controller.transportControls.play()
            return true
        }
        return dispatchMediaKey(context, KeyEvent.KEYCODE_MEDIA_PLAY)
    }

    fun pause(context: Context): Boolean {
        val controller = activeController
        if (controller != null) {
            controller.transportControls.pause()
            return true
        }
        return dispatchMediaKey(context, KeyEvent.KEYCODE_MEDIA_PAUSE)
    }

    fun togglePlayPause(context: Context): Boolean {
        val snap = _snapshot.value
        return if (snap.isPlaying) pause(context) else play(context)
    }

    fun next(context: Context): Boolean {
        val controller = activeController
        if (controller != null) {
            controller.transportControls.skipToNext()
            return true
        }
        return dispatchMediaKey(context, KeyEvent.KEYCODE_MEDIA_NEXT)
    }

    fun previous(context: Context): Boolean {
        val controller = activeController
        if (controller != null) {
            controller.transportControls.skipToPrevious()
            return true
        }
        return dispatchMediaKey(context, KeyEvent.KEYCODE_MEDIA_PREVIOUS)
    }

    fun getMediaVolumePercent(context: Context): Int {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return 50
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val current = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        return ((current.toFloat() / max.toFloat()) * 100f).toInt().coerceIn(0, 100)
    }

    fun setMediaVolumePercent(context: Context, percent: Int): Int {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return percent
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val clamped = percent.coerceIn(0, 100)
        val target = ((clamped / 100f) * max).toInt().coerceIn(0, max)
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
        return clamped
    }

    fun adjustMediaVolumePercent(context: Context, deltaPercent: Int): Int {
        val current = getMediaVolumePercent(context)
        return setMediaVolumePercent(context, current + deltaPercent)
    }

    private fun dispatchMediaKey(context: Context, keyCode: Int): Boolean {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false
        return try {
            audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
            audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
            true
        } catch (e: Exception) {
            Log.w(TAG, "Media key dispatch failed", e)
            false
        }
    }
}

package com.example.voice

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.Build
import android.speech.SpeechRecognizer
import androidx.core.content.ContextCompat

data class VoicePermissionSnapshot(
    val hasRecordAudio: Boolean = false,
    val hasPostNotifications: Boolean = true,
    val hasBluetoothConnect: Boolean = false,
    val isSpeechRecognizerAvailable: Boolean = false,
    val isExternalMicBusy: Boolean = false,
    val restrictionReason: String? = null
) {
    val canUsePushToTalk: Boolean
        get() = hasRecordAudio && isSpeechRecognizerAvailable

    val canRunWakeWordService: Boolean
        get() = hasRecordAudio && hasPostNotifications && !isExternalMicBusy
}

/**
 * Centralizes Android V4 voice permission checks, SpeechRecognizer availability,
 * and external microphone conflict detection without making unsafe assumptions.
 */
class VoicePermissionManager(private val context: Context) {

    fun hasRecordAudioPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun hasPostNotificationsPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun hasBluetoothPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    fun isSpeechRecognitionAvailable(): Boolean {
        return try {
            SpeechRecognizer.isRecognitionAvailable(context)
        } catch (_: Exception) {
            false
        }
    }

    fun isExternalMicrophoneBusy(ignoreOwnSession: Boolean = false): Boolean {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false
        val inCallMode = am.mode == AudioManager.MODE_IN_CALL ||
            am.mode == AudioManager.MODE_IN_COMMUNICATION ||
            am.mode == AudioManager.MODE_RINGTONE
        if (inCallMode) return true

        if (!ignoreOwnSession && Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            val activeConfigs = try {
                am.activeRecordingConfigurations
            } catch (_: SecurityException) {
                emptyList()
            }
            if (activeConfigs.isNotEmpty()) {
                return true
            }
        }
        return false
    }

    fun inspectCapabilities(ignoreOwnActiveMic: Boolean = false): VoicePermissionSnapshot {
        val mic = hasRecordAudioPermission()
        val notif = hasPostNotificationsPermission()
        val bt = hasBluetoothPermission()
        val stt = isSpeechRecognitionAvailable()
        val busy = isExternalMicrophoneBusy(ignoreOwnActiveMic)

        val reason = when {
            !mic -> "Izin mikrofon (RECORD_AUDIO) belum diberikan."
            !notif -> "Izin notifikasi diperlukan agar layanan foreground Always Ready terlihat transparan."
            !stt -> "Layanan SpeechRecognizer Google/sistem tidak tersedia; coba perbarui aplikasi Google."
            busy -> "Mikrofon sedang digunakan panggilan telepon atau aplikasi lain."
            else -> null
        }

        return VoicePermissionSnapshot(
            hasRecordAudio = mic,
            hasPostNotifications = notif,
            hasBluetoothConnect = bt,
            isSpeechRecognizerAvailable = stt,
            isExternalMicBusy = busy,
            restrictionReason = reason
        )
    }
}

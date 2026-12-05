package com.example.voice

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.local.WeatherCacheStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Attempts safe recovery of Always Ready standby mode after device reboot or app update.
 * On Android 14+, background start of foregroundServiceType="microphone" from BOOT_COMPLETED
 * can be denied by the OS; when denied, flags [WakeWordServiceHealth.NEEDS_USER_RESUME] cleanly
 * instead of crashing or assuming silent background access.
 */
class BootRecoveryReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) {
        val appCtx = context?.applicationContext ?: return
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) {
            return
        }

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val store = WeatherCacheStore(appCtx)
                val prefs = store.getWakeWordPrefsOnce()
                if (prefs.alwaysReadyEnabled && prefs.wakeWordEnabled) {
                    val perm = VoiceHardwareCoordinator.permissionManager(appCtx)
                    if (perm.hasRecordAudioPermission()) {
                        val started = WakeWordDetectionService.startStandby(appCtx, prefs.sensitivity)
                        if (!started) {
                            WakeWordServiceBus.updateHealth(
                                WakeWordServiceHealth.NEEDS_USER_RESUME,
                                isRunning = false,
                                detail = "Perangkat baru menyala: ketuk untuk melanjutkan Always Ready \"Hey Monyet\"."
                            )
                        }
                    } else {
                        WakeWordServiceBus.updateHealth(
                            WakeWordServiceHealth.NEEDS_USER_RESUME,
                            isRunning = false,
                            detail = "Izin mikrofon diperlukan untuk melanjutkan Always Ready."
                        )
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}

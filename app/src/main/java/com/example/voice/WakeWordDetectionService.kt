package com.example.voice

import android.app.ForegroundServiceStartNotAllowedException
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.WeatherCacheStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class WakeWordServiceSnapshot(
    val health: WakeWordServiceHealth = WakeWordServiceHealth.STOPPED,
    val isServiceRunning: Boolean = false,
    val statusDetail: String? = null,
    val lastConfidence: Float = 0f,
    val lastDetectedEpochMs: Long = 0L
)

sealed class WakeWordServiceEvent {
    data class AcousticTriggerDetected(val confidence: Float, val timestampMs: Long) : WakeWordServiceEvent()
    data class ServiceStatusChanged(val health: WakeWordServiceHealth, val detail: String?) : WakeWordServiceEvent()
}

/**
 * Process-wide singleton coordinator so WakeWordDetectionService and SpeechToTextEngine
 * always share the exact same MicrophoneManager lock and never open the mic concurrently.
 */
object VoiceHardwareCoordinator {
    @Volatile
    private var permissionManagerInstance: VoicePermissionManager? = null

    @Volatile
    private var microphoneManagerInstance: MicrophoneManager? = null

    fun permissionManager(context: Context): VoicePermissionManager {
        return permissionManagerInstance ?: synchronized(this) {
            permissionManagerInstance ?: VoicePermissionManager(context.applicationContext).also {
                permissionManagerInstance = it
            }
        }
    }

    fun microphoneManager(context: Context): MicrophoneManager {
        return microphoneManagerInstance ?: synchronized(this) {
            microphoneManagerInstance ?: MicrophoneManager(
                context = context.applicationContext,
                permissionManager = permissionManager(context)
            ).also {
                microphoneManagerInstance = it
            }
        }
    }
}

object WakeWordServiceBus {
    private val _snapshot = MutableStateFlow(WakeWordServiceSnapshot())
    val snapshot: StateFlow<WakeWordServiceSnapshot> = _snapshot.asStateFlow()

    private val _events = MutableSharedFlow<WakeWordServiceEvent>(extraBufferCapacity = 16)
    val events: SharedFlow<WakeWordServiceEvent> = _events.asSharedFlow()

    fun updateHealth(health: WakeWordServiceHealth, isRunning: Boolean, detail: String? = null) {
        _snapshot.value = _snapshot.value.copy(
            health = health,
            isServiceRunning = isRunning,
            statusDetail = detail
        )
        _events.tryEmit(WakeWordServiceEvent.ServiceStatusChanged(health, detail))
    }

    fun emitAcousticTrigger(confidence: Float) {
        val now = System.currentTimeMillis()
        _snapshot.value = _snapshot.value.copy(
            lastConfidence = confidence,
            lastDetectedEpochMs = now
        )
        _events.tryEmit(WakeWordServiceEvent.AcousticTriggerDetected(confidence, now))
    }
}

/**
 * V4 Transparent Foreground Service for "Hey Monyet" local acoustic wake-word detection.
 * Uses local DSP VAD + two-syllable cadence gating on 16kHz PCM frames without streaming
 * background audio to Gemini or cloud servers.
 */
class WakeWordDetectionService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var permissionManager: VoicePermissionManager
    private lateinit var microphoneManager: MicrophoneManager
    private lateinit var cacheStore: WeatherCacheStore
    private val acousticDetector = LocalAcousticWakeWordDetector(initialSensitivity = 0.7f)

    private var currentSensitivity = 0.7f
    private var isPausedForStt = false

    override fun onCreate() {
        super.onCreate()
        permissionManager = VoiceHardwareCoordinator.permissionManager(this)
        microphoneManager = VoiceHardwareCoordinator.microphoneManager(this)
        cacheStore = WeatherCacheStore(applicationContext)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action

        if (action == ACTION_STOP) {
            isPausedForStt = false
            microphoneManager.stopWakeWordCapture()
            WakeWordServiceBus.updateHealth(WakeWordServiceHealth.STOPPED, isRunning = false)
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        ensureChannel()
        val notificationStarted = promoteToForegroundSafe()
        if (!notificationStarted) {
            stopSelf()
            return START_NOT_STICKY
        }

        when (action) {
            ACTION_PAUSE_FOR_STT -> {
                isPausedForStt = true
                microphoneManager.stopWakeWordCapture()
                acousticDetector.reset()
                WakeWordServiceBus.updateHealth(
                    WakeWordServiceHealth.PAUSED_FOR_STT,
                    isRunning = true,
                    detail = "Menunggu perintah suara Anda..."
                )
            }

            ACTION_UPDATE_SENSITIVITY -> {
                val sens = intent.getFloatExtra(EXTRA_SENSITIVITY, currentSensitivity)
                currentSensitivity = sens.coerceIn(0.25f, 0.98f)
                acousticDetector.updateSensitivity(currentSensitivity)
            }

            ACTION_RESUME_STANDBY, ACTION_START_STANDBY -> {
                isPausedForStt = false
                val sens = intent.getFloatExtra(EXTRA_SENSITIVITY, currentSensitivity)
                currentSensitivity = sens.coerceIn(0.25f, 0.98f)
                acousticDetector.updateSensitivity(currentSensitivity)
                startLocalAcousticLoop()
            }

            null -> {
                // Sticky restart by system: verify persisted user opt-in preference first
                serviceScope.launch {
                    val persisted = cacheStore.getWakeWordPrefsOnce()
                    if (persisted.alwaysReadyEnabled && persisted.wakeWordEnabled) {
                        currentSensitivity = persisted.sensitivity
                        acousticDetector.updateSensitivity(currentSensitivity)
                        startLocalAcousticLoop()
                    } else {
                        WakeWordServiceBus.updateHealth(WakeWordServiceHealth.STOPPED, isRunning = false)
                        stopForeground(STOP_FOREGROUND_REMOVE)
                        stopSelf()
                    }
                }
            }
        }

        return START_STICKY
    }

    private fun promoteToForegroundSafe(): Boolean {
        val notification = buildNotification()
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                ServiceCompat.startForeground(
                    this,
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            true
        } catch (e: Exception) {
            val isRestricted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                e is ForegroundServiceStartNotAllowedException || e is SecurityException
            } else {
                e is SecurityException
            }
            Log.w(TAG, "Cannot promote WakeWordDetectionService to microphone foreground", e)
            WakeWordServiceBus.updateHealth(
                health = if (isRestricted) WakeWordServiceHealth.SYSTEM_RESTRICTED else WakeWordServiceHealth.NEEDS_USER_RESUME,
                isRunning = false,
                detail = "Android membatasi akses mikrofon di latar belakang; gunakan Push-to-Talk atau buka aplikasi."
            )
            false
        }
    }

    private fun startLocalAcousticLoop() {
        if (isPausedForStt) return
        if (!permissionManager.hasRecordAudioPermission()) {
            WakeWordServiceBus.updateHealth(
                WakeWordServiceHealth.SYSTEM_RESTRICTED,
                isRunning = false,
                detail = "Izin mikrofon belum aktif."
            )
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return
        }

        acousticDetector.reset()
        val started = microphoneManager.startWakeWordCapture(
            scope = serviceScope,
            onPcmFrame = { samples, count ->
                val trigger = acousticDetector.processPcmFrame(samples, count)
                if (trigger.triggered && !isPausedForStt) {
                    isPausedForStt = true
                    microphoneManager.stopWakeWordCapture()
                    WakeWordServiceBus.updateHealth(
                        WakeWordServiceHealth.PAUSED_FOR_STT,
                        isRunning = true,
                        detail = "Pemicu suara terdeteksi, membuka Speech-to-Text..."
                    )
                    WakeWordServiceBus.emitAcousticTrigger(trigger.confidence)
                }
            },
            onConflict = { reason ->
                WakeWordServiceBus.updateHealth(
                    WakeWordServiceHealth.PAUSED_MIC_CONFLICT,
                    isRunning = true,
                    detail = "$reason Gunakan Push-to-Talk setelah selesai."
                )
            },
            onError = { reason ->
                WakeWordServiceBus.updateHealth(
                    WakeWordServiceHealth.SYSTEM_RESTRICTED,
                    isRunning = false,
                    detail = reason
                )
            }
        )

        if (started) {
            WakeWordServiceBus.updateHealth(
                WakeWordServiceHealth.RUNNING,
                isRunning = true,
                detail = "Deteksi lokal aktif (${acousticDetector.engineName})"
            )
        }
    }

    override fun onDestroy() {
        microphoneManager.stopWakeWordCapture()
        serviceScope.cancel()
        if (WakeWordServiceBus.snapshot.value.health == WakeWordServiceHealth.RUNNING ||
            WakeWordServiceBus.snapshot.value.health == WakeWordServiceHealth.PAUSED_FOR_STT
        ) {
            WakeWordServiceBus.updateHealth(WakeWordServiceHealth.STOPPED, isRunning = false)
        }
        super.onDestroy()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java) ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.wake_word_service_channel),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.wake_word_service_body)
                setShowBadge(false)
            }
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            100,
            openIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val stopIntent = Intent(this, WakeWordDetectionService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this,
            101,
            stopIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(getString(R.string.wake_word_service_title))
            .setContentText(getString(R.string.wake_word_service_body))
            .setContentIntent(openPending)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(0, "Matikan", stopPending)
            .build()
    }

    companion object {
        private const val TAG = "WakeWordDetectionSvc"
        const val CHANNEL_ID = "monyet_wake_word_channel"
        const val NOTIFICATION_ID = 3301
        const val ACTION_START_STANDBY = "com.example.voice.ACTION_START_STANDBY"
        const val ACTION_PAUSE_FOR_STT = "com.example.voice.ACTION_PAUSE_FOR_STT"
        const val ACTION_RESUME_STANDBY = "com.example.voice.ACTION_RESUME_STANDBY"
        const val ACTION_UPDATE_SENSITIVITY = "com.example.voice.ACTION_UPDATE_SENSITIVITY"
        const val ACTION_STOP = "com.example.voice.ACTION_STOP_WAKE_WORD"
        const val EXTRA_SENSITIVITY = "extra_sensitivity"

        fun startStandby(context: Context, sensitivity: Float = 0.7f): Boolean {
            return dispatchForegroundAction(context, ACTION_START_STANDBY) {
                putExtra(EXTRA_SENSITIVITY, sensitivity)
            }
        }

        fun pauseForStt(context: Context) {
            if (!WakeWordServiceBus.snapshot.value.isServiceRunning) return
            dispatchForegroundAction(context, ACTION_PAUSE_FOR_STT)
        }

        fun resumeStandby(context: Context, sensitivity: Float = 0.7f): Boolean {
            return dispatchForegroundAction(context, ACTION_RESUME_STANDBY) {
                putExtra(EXTRA_SENSITIVITY, sensitivity)
            }
        }

        fun updateSensitivity(context: Context, sensitivity: Float) {
            if (!WakeWordServiceBus.snapshot.value.isServiceRunning) return
            dispatchForegroundAction(context, ACTION_UPDATE_SENSITIVITY) {
                putExtra(EXTRA_SENSITIVITY, sensitivity)
            }
        }

        fun stop(context: Context) {
            WakeWordServiceBus.updateHealth(WakeWordServiceHealth.STOPPED, isRunning = false)
            try {
                val intent = Intent(context.applicationContext, WakeWordDetectionService::class.java)
                context.applicationContext.stopService(intent)
            } catch (_: Exception) {
            }
        }

        private fun dispatchForegroundAction(
            context: Context,
            actionName: String,
            extras: Intent.() -> Unit = {}
        ): Boolean {
            val appCtx = context.applicationContext
            val perm = VoiceHardwareCoordinator.permissionManager(appCtx)
            if (!perm.hasRecordAudioPermission()) {
                WakeWordServiceBus.updateHealth(
                    WakeWordServiceHealth.SYSTEM_RESTRICTED,
                    isRunning = false,
                    detail = "Izin mikrofon belum diberikan."
                )
                return false
            }

            val intent = Intent(appCtx, WakeWordDetectionService::class.java).apply {
                action = actionName
                extras()
            }
            return try {
                ContextCompat.startForegroundService(appCtx, intent)
                true
            } catch (e: Exception) {
                Log.w(TAG, "System denied startForegroundService($actionName)", e)
                WakeWordServiceBus.updateHealth(
                    WakeWordServiceHealth.SYSTEM_RESTRICTED,
                    isRunning = false,
                    detail = "Android membatasi start layanan mikrofon dari latar belakang. Gunakan Push-to-Talk atau buka aplikasi."
                )
                false
            }
        }
    }
}

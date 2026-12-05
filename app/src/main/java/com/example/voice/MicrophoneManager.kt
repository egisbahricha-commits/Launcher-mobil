package com.example.voice

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Exclusive lifecycle coordinator ensuring WakeWord AudioRecord and SpeechRecognizer
 * never open the microphone simultaneously, and yielding cleanly when other apps record.
 */
class MicrophoneManager(
    private val context: Context,
    private val permissionManager: VoicePermissionManager
) {
    private val lock = Any()
    private val _ownership = MutableStateFlow(MicOwnership.NONE)
    val ownership: StateFlow<MicOwnership> = _ownership.asStateFlow()

    private val _liveRmsNormalized = MutableStateFlow(0f)
    val liveRmsNormalized: StateFlow<Float> = _liveRmsNormalized.asStateFlow()

    private var audioRecord: AudioRecord? = null
    private var captureJob: Job? = null

    fun acquireForStt(): Boolean {
        synchronized(lock) {
            stopWakeWordCaptureInternal()
            if (!permissionManager.hasRecordAudioPermission()) {
                _ownership.value = MicOwnership.NONE
                return false
            }
            if (permissionManager.isExternalMicrophoneBusy(ignoreOwnSession = true)) {
                _ownership.value = MicOwnership.EXTERNAL_CONFLICT
                return false
            }
            _ownership.value = MicOwnership.STT_SPEECH_RECOGNIZER
            return true
        }
    }

    fun releaseFromStt() {
        synchronized(lock) {
            if (_ownership.value == MicOwnership.STT_SPEECH_RECOGNIZER) {
                _ownership.value = MicOwnership.NONE
            }
            _liveRmsNormalized.value = 0f
        }
    }

    @SuppressLint("MissingPermission")
    fun startWakeWordCapture(
        scope: CoroutineScope,
        onPcmFrame: (samples: ShortArray, readCount: Int) -> Unit,
        onConflict: (reason: String) -> Unit,
        onError: (reason: String) -> Unit
    ): Boolean {
        synchronized(lock) {
            if (_ownership.value == MicOwnership.STT_SPEECH_RECOGNIZER) {
                return false
            }
            if (!permissionManager.hasRecordAudioPermission()) {
                _ownership.value = MicOwnership.NONE
                onError("Izin mikrofon dicabut atau belum diberikan.")
                return false
            }
            if (permissionManager.isExternalMicrophoneBusy(ignoreOwnSession = false)) {
                _ownership.value = MicOwnership.EXTERNAL_CONFLICT
                onConflict("Mikrofon sedang dipakai aplikasi lain.")
                return false
            }

            stopWakeWordCaptureInternal()

            val minBuf = AudioRecord.getMinBufferSize(
                SAMPLE_RATE_HZ,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            if (minBuf <= 0) {
                onError("Perangkat tidak mendukung konfigurasi AudioRecord 16kHz.")
                return false
            }

            val bufferBytes = maxOf(minBuf, FRAME_SAMPLES * 4)
            val record = try {
                AudioRecord(
                    MediaRecorder.AudioSource.VOICE_RECOGNITION,
                    SAMPLE_RATE_HZ,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufferBytes
                )
            } catch (e: SecurityException) {
                Log.w(TAG, "SecurityException creating AudioRecord", e)
                onError("Akses mikrofon ditolak oleh sistem Android.")
                return false
            } catch (e: Exception) {
                Log.e(TAG, "Error creating AudioRecord", e)
                onError("Gagal menginisialisasi mikrofon lokal.")
                return false
            }

            if (record.state != AudioRecord.STATE_INITIALIZED) {
                record.release()
                onError("AudioRecord gagal diinisialisasi di perangkat ini.")
                return false
            }

            try {
                record.startRecording()
            } catch (e: Exception) {
                record.release()
                onError("Gagal memulai perekaman lokal: ${e.localizedMessage ?: "error"}")
                return false
            }

            audioRecord = record
            _ownership.value = MicOwnership.WAKE_WORD_AUDIO_RECORD

            captureJob = scope.launch(Dispatchers.IO) {
                val frame = ShortArray(FRAME_SAMPLES)
                var conflictCheckCounter = 0
                while (isActive && _ownership.value == MicOwnership.WAKE_WORD_AUDIO_RECORD) {
                    val read = try {
                        record.read(frame, 0, frame.size)
                    } catch (_: Exception) {
                        -1
                    }
                    if (read > 0) {
                        val rms = computeRmsNormalized(frame, read)
                        _liveRmsNormalized.value = rms
                        onPcmFrame(frame, read)
                    } else if (read < 0) {
                        onError("Pembacaan mikrofon terhenti oleh sistem (kode $read).")
                        break
                    }

                    conflictCheckCounter++
                    if (conflictCheckCounter >= 50) { // ~1 second check interval for low CPU overhead
                        conflictCheckCounter = 0
                        if (permissionManager.isExternalMicrophoneBusy(ignoreOwnSession = true)) {
                            _ownership.value = MicOwnership.EXTERNAL_CONFLICT
                            onConflict("Panggilan atau aplikasi lain menggunakan mikrofon.")
                            break
                        }
                    }
                    // Tiny yield to keep CPU/battery consumption low
                    delay(4L)
                }
            }
            return true
        }
    }

    fun stopWakeWordCapture() {
        synchronized(lock) {
            stopWakeWordCaptureInternal()
        }
    }

    private fun stopWakeWordCaptureInternal() {
        captureJob?.cancel()
        captureJob = null
        try {
            audioRecord?.stop()
        } catch (_: Exception) {
        }
        try {
            audioRecord?.release()
        } catch (_: Exception) {
        }
        audioRecord = null
        if (_ownership.value == MicOwnership.WAKE_WORD_AUDIO_RECORD) {
            _ownership.value = MicOwnership.NONE
        }
        _liveRmsNormalized.value = 0f
    }

    fun releaseAll() {
        synchronized(lock) {
            stopWakeWordCaptureInternal()
            _ownership.value = MicOwnership.NONE
        }
    }

    private fun computeRmsNormalized(samples: ShortArray, count: Int): Float {
        if (count <= 0) return 0f
        var sumSq = 0.0
        for (i in 0 until count) {
            val v = samples[i].toDouble()
            sumSq += v * v
        }
        val rms = kotlin.math.sqrt(sumSq / count)
        return (rms / 6500.0).toFloat().coerceIn(0f, 1f)
    }

    companion object {
        const val SAMPLE_RATE_HZ = 16_000
        const val FRAME_SAMPLES = 320 // 20ms frames at 16kHz
        private const val TAG = "MicrophoneManager"
    }
}

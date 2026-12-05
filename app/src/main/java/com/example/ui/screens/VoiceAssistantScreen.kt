package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.CockpitUiState
import com.example.ui.VoiceLogItem
import com.example.ui.theme.AmberDrive
import com.example.ui.theme.CockpitCardBorder
import com.example.ui.theme.CockpitSurface
import com.example.ui.theme.CockpitSurfaceElevated
import com.example.ui.theme.EmeraldSafe
import com.example.ui.theme.RoseAlert
import com.example.voice.AssistantInteractionState
import com.example.voice.MicOwnership
import com.example.voice.WakeWordServiceHealth
import kotlin.math.sin

@Composable
fun VoiceAssistantScreen(
    state: CockpitUiState,
    onStartListening: () -> Unit,
    onStopListening: () -> Unit,
    onStopSpeaking: () -> Unit,
    onSubmitCommand: (String) -> Unit,
    onToggleVoiceOutput: (Boolean) -> Unit,
    onToggleAiEnabled: (Boolean) -> Unit,
    onToggleWakeWordLoop: (Boolean) -> Unit,
    onResumeStandby: () -> Unit = {},
    onKillAi: () -> Unit,
    modifier: Modifier = Modifier
) {
    val samplePrompts = remember {
        listOf(
            "Hey Monyet, buka Maps, putarkan musik santai dan atur volume 30 persen",
            "Hey Monyet, putarkan lagu yang enak",
            "Hey Monyet, yang lebih semangat",
            "Hey Monyet, musiknya terlalu keras",
            "Hey Monyet, ganti lagu",
            "Hey Monyet, bagaimana cuaca sekarang?",
            "Hey Monyet, ingat aplikasi musik utamaku adalah Spotify",
            "Hey Monyet, ubah tema ke amber"
        )
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isLandscapeCockpit = maxWidth >= 600.dp || maxWidth > maxHeight

        if (isLandscapeCockpit) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                VoiceCockpitControlStage(
                    state = state,
                    onStartListening = onStartListening,
                    onStopListening = onStopListening,
                    onStopSpeaking = onStopSpeaking,
                    onToggleVoiceOutput = onToggleVoiceOutput,
                    onToggleAiEnabled = onToggleAiEnabled,
                    onToggleWakeWordLoop = onToggleWakeWordLoop,
                    onResumeStandby = onResumeStandby,
                    onKillAi = onKillAi,
                    modifier = Modifier
                        .weight(1.05f)
                        .fillMaxHeight()
                )
                VoiceCommandStreamPane(
                    state = state,
                    samplePrompts = samplePrompts,
                    onSubmitCommand = onSubmitCommand,
                    modifier = Modifier
                        .weight(1.15f)
                        .fillMaxHeight()
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    VoiceCockpitControlStage(
                        state = state,
                        onStartListening = onStartListening,
                        onStopListening = onStopListening,
                        onStopSpeaking = onStopSpeaking,
                        onToggleVoiceOutput = onToggleVoiceOutput,
                        onToggleAiEnabled = onToggleAiEnabled,
                        onToggleWakeWordLoop = onToggleWakeWordLoop,
                        onResumeStandby = onResumeStandby,
                        onKillAi = onKillAi,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    VoiceInputAndPromptsCard(
                        state = state,
                        samplePrompts = samplePrompts,
                        onSubmitCommand = onSubmitCommand
                    )
                }
                item {
                    Text(
                        text = "Riwayat Eksekusi Perintah",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                items(state.voiceLogs, key = { it.id }) { log ->
                    VoiceLogCard(log = log)
                }
            }
        }
    }
}

@Composable
private fun VoiceCockpitControlStage(
    state: CockpitUiState,
    onStartListening: () -> Unit,
    onStopListening: () -> Unit,
    onStopSpeaking: () -> Unit,
    onToggleVoiceOutput: (Boolean) -> Unit,
    onToggleAiEnabled: (Boolean) -> Unit,
    onToggleWakeWordLoop: (Boolean) -> Unit,
    onResumeStandby: () -> Unit,
    onKillAi: () -> Unit,
    modifier: Modifier = Modifier
) {
    val voice = state.voiceStatus
    val phase = if (!state.preferences.aiEnabled) {
        AssistantInteractionState.DISABLED
    } else {
        voice.interactionState
    }

    val accentColor = when (phase) {
        AssistantInteractionState.WAKE_WORD_DETECTED -> MaterialTheme.colorScheme.primary
        AssistantInteractionState.LISTENING -> RoseAlert
        AssistantInteractionState.PROCESSING -> AmberDrive
        AssistantInteractionState.EXECUTING -> MaterialTheme.colorScheme.primary
        AssistantInteractionState.SPEAKING -> EmeraldSafe
        AssistantInteractionState.STANDBY -> EmeraldSafe
        AssistantInteractionState.ERROR -> RoseAlert
        AssistantInteractionState.DISABLED -> MaterialTheme.colorScheme.onSurfaceVariant
        AssistantInteractionState.IDLE -> MaterialTheme.colorScheme.primary
    }

    Card(
        shape = RoundedCornerShape(26.dp),
        border = BorderStroke(1.5.dp, accentColor.copy(alpha = 0.55f)),
        colors = CardDefaults.cardColors(containerColor = CockpitSurface),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Identity & Power Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_monyet_avatar),
                    contentDescription = stringResource(R.string.cd_monyet_avatar),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(58.dp)
                        .clip(CircleShape)
                        .border(2.dp, accentColor, CircleShape)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "MONYET AI V4",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "${phase.indonesianLabel}${if (voice.hasAudioFocus) " • Audio Focus" else ""}",
                        style = MaterialTheme.typography.labelLarge,
                        color = accentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("voice_status_label")
                    )
                }
                IconButton(
                    onClick = { onToggleVoiceOutput(!voice.voiceOutputEnabled) },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = if (voice.voiceOutputEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                        contentDescription = "Suara TTS MONYET AI",
                        tint = if (voice.voiceOutputEnabled) EmeraldSafe else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = state.preferences.aiEnabled,
                    onCheckedChange = onToggleAiEnabled,
                    modifier = Modifier.testTag("voice_ai_power_switch")
                )
            }

            // Animated Soundwave Canvas Visualizer
            SoundwaveVisualizerBox(
                phase = phase,
                rmsNormalized = voice.rmsNormalized,
                accentColor = accentColor,
                transcriptPreview = when {
                    !state.preferences.aiEnabled -> "AI dimatikan. Aktifkan saklar untuk memakai suara."
                    phase == AssistantInteractionState.WAKE_WORD_DETECTED -> "\"Hey Monyet\" terdeteksi! Menyiapkan Speech-to-Text..."
                    voice.isListening -> voice.partialTranscript.ifBlank { "Silakan bicara perintah Anda (Bahasa Indonesia)..." }
                    phase == AssistantInteractionState.PROCESSING || state.isAiThinking -> "Memahami konteks & menyusun perintah..."
                    phase == AssistantInteractionState.EXECUTING -> "Menjalankan langkah perintah..."
                    voice.isSpeaking -> state.voiceLogs.firstOrNull()?.aiReply ?: "MONYET AI sedang berbicara..."
                    phase == AssistantInteractionState.STANDBY -> "Always Ready aktif • Ucapkan \"Hey Monyet\" (Deteksi lokal DSP, 0 audio ke cloud)."
                    else -> state.voiceLogs.firstOrNull()?.aiReply ?: "Ketuk tombol mikrofon Push-to-Talk di bawah untuk bicara."
                }
            )

            AnimatedVisibility(visible = !voice.errorNote.isNullOrBlank() || !voice.permissionRestrictionReason.isNullOrBlank()) {
                val diagnosticText = voice.errorNote ?: voice.permissionRestrictionReason.orEmpty()
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = AmberDrive.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, AmberDrive.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = diagnosticText,
                            style = MaterialTheme.typography.labelMedium,
                            color = AmberDrive,
                            modifier = Modifier.weight(1f)
                        )
                        if (voice.serviceHealth == WakeWordServiceHealth.NEEDS_USER_RESUME ||
                            voice.serviceHealth == WakeWordServiceHealth.SYSTEM_RESTRICTED
                        ) {
                            OutlinedButton(
                                onClick = onResumeStandby,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text("Lanjutkan", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }

            // Large Driver-Friendly Push-to-Talk Microphone & Kill AI Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = {
                        when {
                            voice.isSpeaking -> onStopSpeaking()
                            voice.isListening -> onStopListening()
                            else -> onStartListening()
                        }
                    },
                    enabled = state.preferences.aiEnabled && state.preferences.pushToTalkEnabled,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (voice.isListening || voice.isSpeaking) RoseAlert else MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .weight(1.4f)
                        .height(64.dp)
                        .testTag("voice_mic_action_button")
                ) {
                    Icon(
                        imageVector = when {
                            voice.isSpeaking -> Icons.Rounded.Stop
                            voice.isListening -> Icons.Rounded.GraphicEq
                            else -> Icons.Rounded.Mic
                        },
                        contentDescription = null,
                        modifier = Modifier.size(26.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = when {
                            voice.isSpeaking -> "Hentikan Suara"
                            voice.isListening -> "Berhenti Dengar"
                            !state.preferences.pushToTalkEnabled -> "PTT Nonaktif"
                            else -> "Push-to-Talk: Hey Monyet"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                OutlinedButton(
                    onClick = onKillAi,
                    enabled = state.preferences.aiEnabled,
                    border = BorderStroke(1.5.dp, RoseAlert.copy(alpha = 0.8f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = RoseAlert),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .weight(0.9f)
                        .height(64.dp)
                        .testTag("voice_kill_ai_button")
                ) {
                    Icon(Icons.Rounded.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Matikan AI", fontWeight = FontWeight.Bold)
                }
            }

            // V4 Always Ready Mode + Hardware & Privacy Transparency Strip
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = CockpitSurfaceElevated,
                border = BorderStroke(1.dp, CockpitCardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Hearing,
                                contentDescription = null,
                                tint = if (state.preferences.alwaysReadyEnabled && voice.isWakeWordLoopActive) EmeraldSafe else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Column {
                                Text("Always Ready \"Hey Monyet\"", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "${voice.serviceHealth.indonesianLabel} • Mic: ${micOwnershipLabel(voice.micOwnership)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = state.preferences.alwaysReadyEnabled,
                            onCheckedChange = onToggleWakeWordLoop,
                            enabled = state.preferences.aiEnabled,
                            modifier = Modifier.testTag("wake_word_loop_switch")
                        )
                    }
                    Text(
                        text = "Privasi: Wake Word memakai DSP lokal di perangkat. Audio TIDAK dikirim ke Gemini sebelum perintah aktif.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

private fun micOwnershipLabel(ownership: MicOwnership): String = when (ownership) {
    MicOwnership.NONE -> "Bebas"
    MicOwnership.WAKE_WORD_AUDIO_RECORD -> "Wake Word Lokal"
    MicOwnership.STT_SPEECH_RECOGNIZER -> "Speech-to-Text"
    MicOwnership.EXTERNAL_CONFLICT -> "Dipakai App Lain"
}

@Composable
private fun SoundwaveVisualizerBox(
    phase: AssistantInteractionState,
    rmsNormalized: Float,
    accentColor: Color,
    transcriptPreview: String
) {
    val infiniteTransition = rememberInfiniteTransition(label = "voice_wave")
    val wavePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )

    val activeEnergy = when (phase) {
        AssistantInteractionState.LISTENING -> (0.45f + rmsNormalized * 0.55f).coerceIn(0.35f, 1f)
        AssistantInteractionState.WAKE_WORD_DETECTED -> 0.85f
        AssistantInteractionState.SPEAKING -> 0.72f
        AssistantInteractionState.PROCESSING, AssistantInteractionState.EXECUTING -> 0.50f
        AssistantInteractionState.STANDBY -> (0.22f + rmsNormalized * 0.45f).coerceIn(0.18f, 0.7f)
        else -> 0.12f
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = CockpitSurfaceElevated,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("voice_soundwave_canvas")
            ) {
                val barCount = 28
                val gap = size.width / (barCount * 2f)
                val barWidth = gap * 1.15f
                val midY = size.height / 2f

                for (i in 0 until barCount) {
                    val normX = i.toFloat() / barCount.toFloat()
                    val harmonic = (sin(wavePhase + normX * 7f) + 1f) * 0.5f
                    val envelope = 1f - kotlin.math.abs(normX - 0.5f) * 1.1f
                    val barHeight = (size.height * (0.14f + 0.78f * activeEnergy * harmonic * envelope.coerceAtLeast(0.25f)))
                        .coerceIn(6f, size.height)
                    val x = i * (size.width / barCount) + gap * 0.35f
                    drawRoundRect(
                        color = accentColor.copy(alpha = 0.45f + 0.5f * activeEnergy),
                        topLeft = Offset(x, midY - barHeight / 2f),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (phase == AssistantInteractionState.PROCESSING || phase == AssistantInteractionState.EXECUTING) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = accentColor
                    )
                }
                Text(
                    text = transcriptPreview,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun VoiceCommandStreamPane(
    state: CockpitUiState,
    samplePrompts: List<String>,
    onSubmitCommand: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            VoiceInputAndPromptsCard(
                state = state,
                samplePrompts = samplePrompts,
                onSubmitCommand = onSubmitCommand
            )
        }
        item {
            Text(
                text = "Hasil Eksekusi & Percakapan (${state.voiceLogs.size})",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }
        items(state.voiceLogs, key = { it.id }) { log ->
            VoiceLogCard(log = log)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VoiceInputAndPromptsCard(
    state: CockpitUiState,
    samplePrompts: List<String>,
    onSubmitCommand: (String) -> Unit
) {
    var inputText by remember { mutableStateOf("") }

    Card(
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, CockpitCardBorder),
        colors = CardDefaults.cardColors(containerColor = CockpitSurface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (state.drivingMotionLock) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = AmberDrive.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, AmberDrive),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("driving_voice_priority_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = AmberDrive)
                        Text(
                            text = "Mode Berkendara Aktif: Input ketik disembunyikan demi keselamatan. Gunakan suara \"Hey Monyet\" atau tombol cepat.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        placeholder = { Text("Uji perintah multi-langkah, mis. \"Hey Monyet, buka Maps dan putar musik santai\"") },
                        singleLine = true,
                        enabled = state.preferences.aiEnabled && !state.isAiThinking,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("voice_text_input")
                    )
                    Button(
                        onClick = {
                            if (inputText.isNotBlank()) {
                                onSubmitCommand(inputText)
                                inputText = ""
                            }
                        },
                        enabled = state.preferences.aiEnabled && inputText.isNotBlank() && !state.isAiThinking,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("voice_send_button")
                    ) {
                        if (state.isAiThinking) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Kirim perintah")
                        }
                    }
                }
            }

            Text(
                text = "Perintah Cepat Suara / Satu Ketukan",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                samplePrompts.forEach { sample ->
                    AssistChip(
                        onClick = { onSubmitCommand(sample) },
                        label = { Text(sample, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        enabled = state.preferences.aiEnabled && !state.isAiThinking
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VoiceLogCard(log: VoiceLogItem) {
    Card(
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(
            1.dp,
            if (log.isError) RoseAlert else CockpitCardBorder
        ),
        colors = CardDefaults.cardColors(containerColor = CockpitSurface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = log.userQuery,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = CockpitSurfaceElevated
                ) {
                    Text(
                        text = "${log.commandLabel}${if (log.isOffline) " • OFFLINE" else ""}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (log.isError) RoseAlert else AmberDrive,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            Text(
                text = log.aiReply,
                style = MaterialTheme.typography.bodyMedium,
                color = if (log.isError) RoseAlert else MaterialTheme.colorScheme.onSurface
            )
            if (log.steps.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    log.steps.forEach { step ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (step.success) EmeraldSafe.copy(alpha = 0.14f) else RoseAlert.copy(alpha = 0.14f),
                            border = BorderStroke(
                                1.dp,
                                if (step.success) EmeraldSafe.copy(alpha = 0.4f) else RoseAlert.copy(alpha = 0.4f)
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (step.success) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    tint = if (step.success) EmeraldSafe else RoseAlert,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "${step.label}: ${step.detail}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

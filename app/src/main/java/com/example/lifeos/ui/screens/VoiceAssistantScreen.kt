package com.example.lifeos.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MicOff
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.lifeos.domain.VoiceExecutionResult
import com.example.lifeos.ui.components.EmptyState
import com.example.lifeos.ui.components.Eyebrow
import com.example.lifeos.ui.components.FilterChipPill
import com.example.lifeos.ui.components.LifeosCard
import com.example.lifeos.ui.components.LifeosScrollScreen
import com.example.lifeos.ui.components.LifeosTextField
import com.example.lifeos.ui.components.LifeosTopBar
import com.example.lifeos.ui.components.ModuleIconBadge
import com.example.lifeos.ui.components.MutedText
import com.example.lifeos.ui.components.PrimaryBtn
import com.example.lifeos.ui.components.QuietBtn
import com.example.lifeos.ui.components.SecondaryBtn
import com.example.lifeos.ui.components.SectionHeader
import com.example.lifeos.ui.components.StatusPill
import com.example.lifeos.ui.theme.LocalLifeosColors
import com.example.lifeos.ui.viewmodel.LifeosViewModel
import kotlinx.coroutines.launch

@Composable
fun VoiceAssistantScreen(
    vm: LifeosViewModel,
    onNavigateKey: (String) -> Unit,
    onBack: () -> Unit,
) {
    val c = LocalLifeosColors.current
    val scope = rememberCoroutineScope()
    val history by vm.voiceHistory.collectAsStateWithLifecycle()
    val settings by vm.voiceSettings.collectAsStateWithLifecycle()
    val pendingConfirm by vm.voicePendingConfirmation.collectAsStateWithLifecycle()
    val isListening by vm.voiceEngine.isListening.collectAsStateWithLifecycle()
    val ttsReady by vm.voiceEngine.ttsReady.collectAsStateWithLifecycle()
    val speechError by vm.voiceEngine.speechError.collectAsStateWithLifecycle()
    val partialTranscript by vm.voiceEngine.partialTranscript.collectAsStateWithLifecycle()

    var commandText by remember { mutableStateOf("") }
    var lastResponse by remember { mutableStateOf<String?>(null) }

    val micPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            vm.startVoiceListening(onNavigateKey)
        } else {
            vm.showMessage("Microphone denied — type commands or journals below.")
        }
    }

    val quickExamples = listOf(
        "Give me my daily briefing",
        "Start a 45-minute focus session",
        "Create task Review architecture specs tomorrow high priority",
        "Create goal Ship Portfolio Release by 2026-12-20",
        "Journal Felt energized after morning focus block",
        "Search security",
        "Open Digital Twin",
    )

    fun submitTranscript(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        scope.launch {
            when (val res = vm.processVoiceTranscript(clean)) {
                is VoiceExecutionResult.Executed -> {
                    lastResponse = res.spokenMessage
                    commandText = ""
                    res.navigateTo?.let { onNavigateKey(it) }
                }
                is VoiceExecutionResult.NeedsConfirmation -> {
                    lastResponse = res.prompt
                    commandText = ""
                }
                is VoiceExecutionResult.Rejected -> {
                    lastResponse = res.reason
                }
            }
        }
    }

    Scaffold(
        containerColor = c.bg,
        topBar = {
            LifeosTopBar(
                title = "Voice Intelligence",
                subtitle = if (isListening) "Listening live…" else "${history.size} logged interaction${if (history.size == 1) "" else "s"}",
                onBack = onBack,
                actions = {
                    if (history.isNotEmpty()) {
                        IconButton(
                            onClick = { scope.launch { vm.clearVoiceHistory() } },
                            modifier = Modifier.testTag("voice_clear_history_btn"),
                        ) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Clear history", tint = c.muted)
                        }
                    }
                },
            )
        },
    ) { padding ->
        LifeosScrollScreen(modifier = Modifier.fillMaxSize().padding(padding), maxContentWidth = 840.dp) {
            LifeosCard(accentBorder = c.accentDim, backgroundColor = c.focusBg, stripeColor = c.accent, elevated = true) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    ModuleIconBadge(icon = if (isListening) Icons.Outlined.Mic else Icons.Outlined.MicOff)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Eyebrow("OFFLINE-CAPABLE VOICE ENGINE")
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            StatusPill(if (ttsReady) "TTS Ready" else "TTS Standby", if (ttsReady) "accent" else "warn")
                            StatusPill(if (vm.voiceEngine.isRecognitionAvailable()) "Mic Ready" else "Text Mode", "info")
                        }
                    }
                }
                if (partialTranscript.isNotBlank()) {
                    Text("Heard: \"$partialTranscript\"", style = MaterialTheme.typography.bodyMedium, color = c.accent)
                }
                if (!speechError.isNullOrBlank()) {
                    Text(speechError.orEmpty(), style = MaterialTheme.typography.bodySmall, color = c.warn)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrimaryBtn(
                        label = if (isListening) "Stop Mic" else "Speak Command",
                        icon = if (isListening) Icons.Outlined.MicOff else Icons.Outlined.Mic,
                        onClick = {
                            if (isListening) {
                                vm.stopVoiceListening()
                            } else if (vm.voiceEngine.hasRecordAudioPermission()) {
                                vm.startVoiceListening(onNavigateKey)
                            } else {
                                micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        },
                        testTag = "voice_mic_btn",
                    )
                    SecondaryBtn(
                        label = "Daily Briefing",
                        icon = Icons.AutoMirrored.Outlined.VolumeUp,
                        onClick = { submitTranscript("Give me my daily briefing") },
                        testTag = "voice_briefing_btn",
                    )
                    QuietBtn("Mute", icon = Icons.Outlined.Stop, onClick = { vm.stopSpeaking() }, testTag = "voice_stop_tts_btn")
                }
            }

            pendingConfirm?.let { (intent, prompt) ->
                LifeosCard(accentBorder = c.warn, backgroundColor = c.surface2, testTag = "voice_confirm_card") {
                    Eyebrow("CONFIRMATION REQUIRED", color = c.warn)
                    Text(prompt, style = MaterialTheme.typography.titleMedium, color = c.text)
                    MutedText("Action: ${intent.actionType.name} · Title: ${intent.title}")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PrimaryBtn(
                            label = "Confirm & Execute",
                            icon = Icons.Outlined.CheckCircle,
                            onClick = {
                                scope.launch {
                                    when (val res = vm.confirmPendingVoiceAction()) {
                                        is VoiceExecutionResult.Executed -> {
                                            lastResponse = res.spokenMessage
                                            res.navigateTo?.let { onNavigateKey(it) }
                                        }
                                        is VoiceExecutionResult.Rejected -> lastResponse = res.reason
                                        else -> Unit
                                    }
                                }
                            },
                            testTag = "voice_confirm_yes_btn",
                        )
                        SecondaryBtn(
                            label = "Cancel",
                            icon = Icons.Outlined.Close,
                            onClick = { vm.cancelPendingVoiceAction() },
                            testTag = "voice_confirm_no_btn",
                        )
                    }
                }
            }

            LifeosCard {
                Eyebrow("VOICE / TEXT COMMAND & JOURNAL")
                LifeosTextField(
                    value = commandText,
                    onValueChange = { commandText = it },
                    label = "Command, question, or journal dictation",
                    placeholder = "e.g. Start a 45-minute focus session",
                    singleLine = false,
                    minLines = 2,
                    testTag = "voice_command_input",
                )
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    quickExamples.forEachIndexed { idx, ex ->
                        FilterChipPill(
                            label = ex,
                            selected = false,
                            onClick = { commandText = ex },
                            testTag = "voice_quick_$idx",
                        )
                    }
                }
                PrimaryBtn(
                    label = "Execute Voice Intent",
                    icon = Icons.AutoMirrored.Outlined.Send,
                    enabled = commandText.isNotBlank(),
                    onClick = { submitTranscript(commandText) },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "voice_execute_btn",
                )
                if (!lastResponse.isNullOrBlank()) {
                    LifeosCard(backgroundColor = c.surface2) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Eyebrow("LAST RESPONSE")
                            QuietBtn("Speak", icon = Icons.AutoMirrored.Outlined.VolumeUp, onClick = { vm.speakText(lastResponse.orEmpty()) })
                        }
                        Text(lastResponse.orEmpty(), style = MaterialTheme.typography.bodyMedium, color = c.text)
                    }
                }
            }

            LifeosCard {
                Eyebrow("VOICE SETTINGS")
                VoiceToggleRow("Auto-speak responses (TTS)", settings.autoSpeakResponses) {
                    vm.updateVoiceSettings(settings.copy(autoSpeakResponses = it))
                }
                VoiceToggleRow("Prefer offline speech recognition", settings.preferOfflineSpeech) {
                    vm.updateVoiceSettings(settings.copy(preferOfflineSpeech = it))
                }
                VoiceToggleRow("Require confirmation for voice goals", settings.confirmGoalCreation) {
                    vm.updateVoiceSettings(settings.copy(confirmGoalCreation = it))
                }
                VoiceToggleRow("Mirror voice journals to Second Brain", settings.saveVoiceJournalsToSecondBrain) {
                    vm.updateVoiceSettings(settings.copy(saveVoiceJournalsToSecondBrain = it))
                }
                Text("Speech Rate: ${String.format("%.1f", settings.speechRate)}x", style = MaterialTheme.typography.labelMedium, color = c.sub)
                Slider(
                    value = settings.speechRate,
                    onValueChange = { vm.updateVoiceSettings(settings.copy(speechRate = it)) },
                    valueRange = 0.7f..1.6f,
                )
                Text("Speech Pitch: ${String.format("%.1f", settings.speechPitch)}x", style = MaterialTheme.typography.labelMedium, color = c.sub)
                Slider(
                    value = settings.speechPitch,
                    onValueChange = { vm.updateVoiceSettings(settings.copy(speechPitch = it)) },
                    valueRange = 0.7f..1.4f,
                )
            }

            Eyebrow("CONVERSATION & ACTION HISTORY (${history.size})")
            if (history.isEmpty()) {
                EmptyState("No voice commands yet", "Speak or submit a command above to test focus, tasks, goals, or briefings.")
            } else {
                history.take(20).forEach { entry ->
                    LifeosCard(testTag = "voice_history_${entry.id}") {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            StatusPill(entry.intentType, if (entry.executed) "accent" else "warn")
                            StatusPill(entry.actionName, "info")
                        }
                        Text("\"${entry.transcript}\"", style = MaterialTheme.typography.titleSmall, color = c.text)
                        MutedText(entry.responseText)
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun VoiceToggleRow(label: String, checked: Boolean, onToggle: (Boolean) -> Unit) {
    val c = LocalLifeosColors.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = c.text, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onToggle)
    }
}

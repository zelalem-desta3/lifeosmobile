package com.example.lifeos.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.EventNote
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.lifeos.domain.meetings.MeetingIntelligenceEngine
import com.example.lifeos.domain.todayDateKey
import com.example.lifeos.ui.components.EmptyState
import com.example.lifeos.ui.components.Eyebrow
import com.example.lifeos.ui.components.FilterChipPill
import com.example.lifeos.ui.components.LifeosCard
import com.example.lifeos.ui.components.LifeosScrollScreen
import com.example.lifeos.ui.components.LifeosTextField
import com.example.lifeos.ui.components.LifeosTopBar
import com.example.lifeos.ui.components.MetricTile
import com.example.lifeos.ui.components.MutedText
import com.example.lifeos.ui.components.PrimaryBtn
import com.example.lifeos.ui.components.SecondaryBtn
import com.example.lifeos.ui.components.StatusPill
import com.example.lifeos.ui.theme.LocalLifeosColors
import com.example.lifeos.ui.viewmodel.LifeosViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MeetingIntelligenceScreen(
    vm: LifeosViewModel,
    onBack: () -> Unit,
) {
    val c = LocalLifeosColors.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val meetings by vm.meetings.collectAsStateWithLifecycle()
    val voiceSettings by vm.voiceSettings.collectAsStateWithLifecycle()

    var title by remember { mutableStateOf("") }
    var dateKey by remember { mutableStateOf(todayDateKey()) }
    var startTime by remember { mutableStateOf("10:00") }
    var timeZoneId by remember { mutableStateOf(MeetingIntelligenceEngine.supportedTimeZones.first()) }
    var agendaText by remember { mutableStateOf("") }
    var activeMeetingId by remember { mutableStateOf<String?>(null) }
    var capturingAudioForId by remember { mutableStateOf<String?>(null) }

    val micPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val mId = capturingAudioForId
        val target = meetings.firstOrNull { it.id == mId }
        if (granted && target != null && target.transcriptConsentGranted) {
            vm.voiceEngine.startListening(voiceSettings) { spoken ->
                scope.launch { vm.appendMeetingTranscript(target, spoken) }
            }
        } else if (!granted) {
            vm.showMessage("Microphone permission denied; paste transcript or enter structured notes below.")
        }
    }

    val activeMeeting = meetings.firstOrNull { it.id == activeMeetingId } ?: meetings.firstOrNull()
    var notesDraft by remember(activeMeeting?.id) { mutableStateOf(activeMeeting?.notes.orEmpty()) }
    var transcriptDraft by remember(activeMeeting?.id) { mutableStateOf(activeMeeting?.transcript.orEmpty()) }

    Scaffold(
        containerColor = c.bg,
        topBar = {
            LifeosTopBar(
                title = "Meeting Intelligence",
                subtitle = "Agenda · Prep · Consent Transcripts · Action Extraction",
                onBack = onBack,
            )
        },
    ) { padding ->
        LifeosScrollScreen(modifier = Modifier.fillMaxSize().padding(padding), maxContentWidth = 860.dp) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile("Meetings", "${meetings.size}", icon = Icons.Outlined.EventNote, accentColor = c.accent, modifier = Modifier.weight(1f))
                MetricTile("Actions", "${meetings.sumOf { it.actionItems.size }}", icon = Icons.Outlined.TaskAlt, accentColor = c.info, modifier = Modifier.weight(1f))
                MetricTile("Decisions", "${meetings.sumOf { it.decisions.size }}", icon = Icons.Outlined.CheckCircle, accentColor = c.warn, modifier = Modifier.weight(1f))
            }

            LifeosCard(accentBorder = c.accentDim, stripeColor = c.accent, elevated = true) {
                Eyebrow("CREATE STRUCTURED MEETING")
                LifeosTextField(title, { title = it }, "Meeting title", placeholder = "Architecture Sync · Q4 Roadmap", testTag = "meeting_title_input")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LifeosTextField(dateKey, { dateKey = it }, "Date (YYYY-MM-DD)", modifier = Modifier.weight(1f))
                    LifeosTextField(startTime, { startTime = it }, "Start (HH:MM)", modifier = Modifier.weight(1f))
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    MeetingIntelligenceEngine.supportedTimeZones.forEach { tz ->
                        FilterChipPill(tz.substringAfterLast('/'), timeZoneId == tz, { timeZoneId = tz })
                    }
                }
                LifeosTextField(
                    agendaText,
                    { agendaText = it },
                    "Agenda topics (comma or line separated)",
                    singleLine = false,
                    minLines = 2,
                    testTag = "meeting_agenda_input",
                )
                PrimaryBtn(
                    label = "Create Meeting & Prep Checklist",
                    icon = Icons.Outlined.Add,
                    enabled = title.trim().isNotEmpty(),
                    onClick = {
                        scope.launch {
                            val agenda = agendaText.split(',', '\n').map { it.trim() }.filter { it.isNotBlank() }
                            val created = vm.createMeetingRecord(title, dateKey, startTime, timeZoneId, agenda)
                            activeMeetingId = created.id
                            title = ""
                            agendaText = ""
                        }
                    },
                    testTag = "meeting_create_btn",
                )
            }

            if (meetings.isEmpty()) {
                EmptyState("No meetings recorded yet", "Create a meeting above to track prep checklists, notes, decisions, and action items.")
            } else {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    meetings.forEach { m ->
                        FilterChipPill("${m.title} (${m.dateKey})", activeMeeting?.id == m.id, { activeMeetingId = m.id }, testTag = "meeting_chip_${m.id}")
                    }
                }

                activeMeeting?.let { m ->
                    LifeosCard(stripeColor = c.info, testTag = "meeting_detail_card") {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(m.title, style = MaterialTheme.typography.titleMedium, color = c.text)
                                MutedText("${m.dateKey} ${m.startTimeLabel} · ${m.timeZoneId}")
                            }
                            IconButton(onClick = { scope.launch { vm.deleteMeetingRecord(m.id) } }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete meeting", tint = c.muted)
                            }
                        }

                        if (m.agendaItems.isNotEmpty()) {
                            Eyebrow("AGENDA")
                            m.agendaItems.forEachIndexed { i, item -> Text("${i + 1}. $item", style = MaterialTheme.typography.bodyMedium, color = c.text) }
                        }

                        Eyebrow("PREP CHECKLIST")
                        m.prepChecklist.forEach { p ->
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = p.done, onCheckedChange = { scope.launch { vm.toggleMeetingPrepItem(m, p.id) } })
                                Text(p.text, style = MaterialTheme.typography.bodyMedium, color = c.text)
                            }
                        }

                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Participant recording & transcript consent", style = MaterialTheme.typography.labelLarge, color = c.text)
                                MutedText("Required before live speech-to-text microphone capture")
                            }
                            Switch(
                                checked = m.transcriptConsentGranted,
                                onCheckedChange = { ok -> scope.launch { vm.updateMeetingConsent(m, ok) } },
                                modifier = Modifier.testTag("meeting_consent_switch"),
                            )
                        }

                        LifeosTextField(
                            notesDraft,
                            { notesDraft = it },
                            "Structured notes (prefix DECISION: or ACTION: for auto-extraction)",
                            singleLine = false,
                            minLines = 3,
                            testTag = "meeting_notes_input",
                        )
                        LifeosTextField(
                            transcriptDraft,
                            { transcriptDraft = it },
                            "Live / pasted transcript",
                            singleLine = false,
                            minLines = 3,
                            testTag = "meeting_transcript_input",
                        )

                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            PrimaryBtn(
                                label = "Extract Actions & Decisions",
                                icon = Icons.Outlined.AutoAwesome,
                                onClick = { scope.launch { vm.saveAndExtractMeetingNotes(m, notesDraft, transcriptDraft) } },
                                testTag = "meeting_extract_btn",
                            )
                            SecondaryBtn(
                                label = "Live Speech Capture",
                                icon = Icons.Outlined.Mic,
                                enabled = m.transcriptConsentGranted,
                                onClick = {
                                    capturingAudioForId = m.id
                                    val granted = ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                                    if (granted) {
                                        vm.voiceEngine.startListening(voiceSettings) { spoken ->
                                            scope.launch { vm.appendMeetingTranscript(m, spoken) }
                                        }
                                    } else {
                                        micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                },
                                testTag = "meeting_mic_btn",
                            )
                        }
                    }

                    if (m.decisions.isNotEmpty() || m.actionItems.isNotEmpty()) {
                        LifeosCard(accentBorder = c.accent, testTag = "meeting_extracted_card") {
                            if (m.decisions.isNotEmpty()) {
                                Eyebrow("LOGGED DECISIONS (${m.decisions.size})")
                                m.decisions.forEach { d -> Text("✓ $d", style = MaterialTheme.typography.bodyMedium, color = c.text) }
                            }
                            if (m.actionItems.isNotEmpty()) {
                                Eyebrow("EXTRACTED ACTION ITEMS (${m.actionItems.size})")
                                m.actionItems.forEach { act ->
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f)) {
                                            Text(act.title, style = MaterialTheme.typography.bodyMedium, color = c.text)
                                            MutedText("Due ${act.dueDate.ifBlank { m.dateKey }}")
                                        }
                                        if (act.convertedTaskId != null) {
                                            StatusPill("Task Created", "accent")
                                        } else {
                                            SecondaryBtn(
                                                label = "→ Task",
                                                icon = Icons.Outlined.TaskAlt,
                                                onClick = { scope.launch { vm.convertMeetingActionToTask(m, act) } },
                                                testTag = "meeting_convert_action_${act.id}",
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

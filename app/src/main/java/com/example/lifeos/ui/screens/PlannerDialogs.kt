package com.example.lifeos.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.lifeos.domain.Goal
import com.example.lifeos.domain.SchedulePreferences
import com.example.lifeos.domain.SmartSchedulePlan
import com.example.lifeos.domain.SubTaskItem
import com.example.lifeos.domain.TaskItem
import com.example.lifeos.domain.action.ActionExecutionEngine
import com.example.lifeos.domain.action.ActionExecutionPlan
import com.example.lifeos.domain.isClosedTask
import com.example.lifeos.domain.parseNaturalDate
import com.example.lifeos.ui.components.Eyebrow
import com.example.lifeos.ui.components.FilterChipPill
import com.example.lifeos.ui.components.LifeosCard
import com.example.lifeos.ui.components.LifeosTextField
import com.example.lifeos.ui.components.MutedText
import com.example.lifeos.ui.components.PrimaryBtn
import com.example.lifeos.ui.components.StatusPill
import com.example.lifeos.ui.theme.LocalLifeosColors
import java.util.UUID

@Composable
internal fun EditTaskDialog(
    target: TaskItem,
    activeGoals: List<Goal>,
    allTasks: List<TaskItem>,
    onSave: (
        title: String,
        priority: String,
        dueAt: String?,
        goalId: String?,
        estMinutes: Int?,
        actualMinutes: Int?,
        scheduledHour: Int?,
        manualPin: Boolean,
        recurrence: String,
        contextTag: String,
        notes: String,
        subtasks: List<SubTaskItem>,
        dependsOnIds: List<String>,
    ) -> Unit,
    onDismiss: () -> Unit,
) {
    val c = LocalLifeosColors.current
    var editTitle by remember(target.id) { mutableStateOf(target.title) }
    var editDue by remember(target.id) { mutableStateOf(target.dueAt?.take(10).orEmpty()) }
    var editPriority by remember(target.id) { mutableStateOf(target.priority) }
    var editGoalId by remember(target.id) { mutableStateOf(target.goalId) }
    var editEst by remember(target.id) { mutableStateOf(target.estimatedMinutes) }
    var editActualText by remember(target.id) { mutableStateOf(target.actualMinutes?.toString().orEmpty()) }
    var editHourText by remember(target.id) { mutableStateOf(target.scheduledStartHour?.toString().orEmpty()) }
    var editManualPin by remember(target.id) { mutableStateOf(target.isManualSchedule) }
    var editRecurrence by remember(target.id) { mutableStateOf(target.recurrence.ifBlank { "none" }) }
    var editContextTag by remember(target.id) { mutableStateOf(target.contextTag) }
    var editNotes by remember(target.id) { mutableStateOf(target.notes) }
    var editSubtasks by remember(target.id) { mutableStateOf(target.subtasks) }
    var newSubTitle by remember(target.id) { mutableStateOf("") }
    var editDependsOn by remember(target.id) { mutableStateOf(target.dependsOnTaskIds.toSet()) }

    val candidateDeps = remember(allTasks, target.id) {
        allTasks.filter { it.id != target.id && !isClosedTask(it) }.take(8)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        title = { Text("Edit Action", color = c.text) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LifeosTextField(editTitle, { editTitle = it }, "Title", testTag = "edit_task_title")
                LifeosTextField(editDue, { editDue = it }, "Due date (YYYY-MM-DD or phrase)")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LifeosTextField(
                        value = editHourText,
                        onValueChange = { editHourText = it.filter { ch -> ch.isDigit() }.take(2) },
                        label = "Hour (0–23)",
                        keyboardType = KeyboardType.Number,
                        modifier = Modifier.weight(1f),
                    )
                    LifeosTextField(
                        value = editActualText,
                        onValueChange = { editActualText = it.filter { ch -> ch.isDigit() }.take(4) },
                        label = "Actual mins",
                        keyboardType = KeyboardType.Number,
                        modifier = Modifier.weight(1f),
                    )
                }

                Text("Priority", style = MaterialTheme.typography.labelSmall, color = c.muted)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("low", "medium", "high", "critical").forEach { p ->
                        FilterChipPill(p, editPriority == p, { editPriority = p })
                    }
                }

                Text("Estimate", style = MaterialTheme.typography.labelSmall, color = c.muted)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(15, 30, 45, 60, 90).forEach { m ->
                        FilterChipPill("${m}m", editEst == m, { editEst = if (editEst == m) null else m })
                    }
                }

                Text("Recurrence", style = MaterialTheme.typography.labelSmall, color = c.muted)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("none", "daily", "weekdays", "weekly", "monthly").forEach { rec ->
                        FilterChipPill(rec.replaceFirstChar { it.uppercase() }, editRecurrence == rec, { editRecurrence = rec })
                    }
                }

                Text("Context Tag", style = MaterialTheme.typography.labelSmall, color = c.muted)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChipPill("None", editContextTag.isBlank(), { editContextTag = "" })
                    ActionExecutionEngine.contextTags.forEach { tag ->
                        FilterChipPill(tag, editContextTag == tag, { editContextTag = tag })
                    }
                }

                FilterChipPill("Pin manual schedule (skip auto-move)", editManualPin, { editManualPin = !editManualPin }, testTag = "edit_task_manual_pin")

                if (activeGoals.isNotEmpty()) {
                    Text("Goal Link", style = MaterialTheme.typography.labelSmall, color = c.muted)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChipPill("No goal", editGoalId == null, { editGoalId = null })
                        activeGoals.forEach { g -> FilterChipPill(g.title.take(18), editGoalId == g.id, { editGoalId = g.id }) }
                    }
                }

                if (candidateDeps.isNotEmpty()) {
                    Text("Blocked by dependency", style = MaterialTheme.typography.labelSmall, color = c.muted)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        candidateDeps.forEach { dep ->
                            FilterChipPill(
                                label = dep.title.take(20),
                                selected = dep.id in editDependsOn,
                                onClick = {
                                    editDependsOn = if (dep.id in editDependsOn) editDependsOn - dep.id else editDependsOn + dep.id
                                },
                            )
                        }
                    }
                }

                Text("Checklist (${editSubtasks.size})", style = MaterialTheme.typography.labelSmall, color = c.muted)
                editSubtasks.forEach { sub ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Checkbox(
                            checked = sub.done,
                            onCheckedChange = { checked ->
                                editSubtasks = editSubtasks.map { if (it.id == sub.id) it.copy(done = checked) else it }
                            },
                        )
                        Text(sub.title, style = MaterialTheme.typography.bodySmall, color = c.text, modifier = Modifier.weight(1f))
                        IconButton(onClick = { editSubtasks = editSubtasks.filterNot { it.id == sub.id } }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Remove checklist item", tint = c.bad)
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    LifeosTextField(
                        value = newSubTitle,
                        onValueChange = { newSubTitle = it },
                        label = "New subtask step",
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = {
                            if (newSubTitle.isNotBlank()) {
                                editSubtasks = editSubtasks + SubTaskItem(UUID.randomUUID().toString(), newSubTitle.trim(), false)
                                newSubTitle = ""
                            }
                        },
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = "Add subtask", tint = c.accent)
                    }
                }

                LifeosTextField(editNotes, { editNotes = it }, "Action notes", singleLine = false)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val resolved = if (editDue.isBlank()) null else (parseNaturalDate(editDue) ?: editDue.trim())
                val hr = editHourText.toIntOrNull()?.takeIf { it in 0..23 }
                val actual = editActualText.toIntOrNull()?.takeIf { it in 1..1440 }
                onSave(
                    editTitle,
                    editPriority,
                    resolved,
                    editGoalId,
                    editEst,
                    actual,
                    hr,
                    editManualPin,
                    editRecurrence,
                    editContextTag,
                    editNotes,
                    editSubtasks,
                    editDependsOn.toList(),
                )
            }) { Text("Save", color = c.accent) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = c.muted) } },
    )
}

@Composable
internal fun ActionExecutionAssistantDialog(
    onCommitPlan: (ActionExecutionPlan) -> Unit,
    onDismiss: () -> Unit,
) {
    val c = LocalLifeosColors.current
    var prompt by remember { mutableStateOf("") }
    var preview by remember { mutableStateOf<ActionExecutionPlan?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = c.accent)
                Text("AI Action Execution Architect", color = c.text)
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MutedText("Describe any ambitious objective (e.g., \"I want to become a full-stack developer in 6 months\"). LIFEOS breaks it into a Goal, Milestones, Checklisted Tasks, Practice Projects & Resources.")
                LifeosTextField(
                    value = prompt,
                    onValueChange = { prompt = it },
                    label = "Objective or skill transformation goal",
                    placeholder = "Become a full-stack developer in 6 months",
                    singleLine = false,
                    testTag = "ai_execution_prompt_input",
                )
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        "Become a full-stack developer in 6 months",
                        "Master cybersecurity & network defense in 90 days",
                        "Build 6-month emergency fund & career leverage",
                    ).forEach { sample ->
                        FilterChipPill(sample.take(26) + "…", false, {
                            prompt = sample
                            preview = ActionExecutionEngine.generateExecutionPlan(sample)
                        })
                    }
                }
                PrimaryBtn(
                    label = "Generate Execution Blueprint",
                    enabled = prompt.trim().length >= 5,
                    onClick = { preview = ActionExecutionEngine.generateExecutionPlan(prompt) },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "ai_execution_generate_btn",
                )

                preview?.let { plan ->
                    LifeosCard(stripeColor = c.accent, elevated = true) {
                        Eyebrow("BLUEPRINT PREVIEW (${plan.horizonDays} DAYS)")
                        Text(plan.goalTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = c.text)
                        MutedText(plan.goalDescription)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            StatusPill("${plan.milestones.size} Milestones", "accent")
                            StatusPill("${plan.tasks.size} Tasks", "info")
                            StatusPill("${plan.practiceProjects.size} Projects", "warn")
                        }
                        Text("Milestones", style = MaterialTheme.typography.labelMedium, color = c.accent)
                        plan.milestones.forEach { m ->
                            MutedText("• W${m.weekOffset}: ${m.title}")
                        }
                        Text("Initial Tasks", style = MaterialTheme.typography.labelMedium, color = c.accent)
                        plan.tasks.take(4).forEach { t ->
                            MutedText("• [${t.contextTag}] ${t.title} (${t.estimatedMinutes}m)")
                        }
                        MutedText("Adaptive rule: ${plan.adaptiveRuleNote}")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = preview != null,
                onClick = { preview?.let(onCommitPlan) },
                modifier = Modifier.testTag("ai_execution_commit_btn"),
            ) {
                Text("Commit Plan", color = if (preview != null) c.accent else c.muted)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close", color = c.muted) } },
    )
}

@Composable
internal fun SmartSchedulePreviewDialog(
    plan: SmartSchedulePlan,
    onApply: () -> Unit,
    onDismiss: () -> Unit,
) {
    val c = LocalLifeosColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        title = { Text("Smart Schedule Preview", color = c.text) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MutedText(
                    "Today: ${plan.scheduledTodayMinutes}m scheduled · ${plan.availableTodayMinutes}m free · ${plan.changesToApply.size} update(s)",
                )
                if (plan.conflicts.isNotEmpty()) {
                    plan.conflicts.forEach { cf ->
                        StatusPill("${cf.dateKey}: ${cf.message}", "warn")
                    }
                }
                if (plan.changesToApply.isEmpty()) {
                    MutedText("All open tasks are already slotted cleanly within your working hours.")
                } else {
                    plan.changesToApply.take(10).forEach { upd ->
                        LifeosCard(stripeColor = c.accent) {
                            Text(upd.title, style = MaterialTheme.typography.titleSmall, color = c.text)
                            MutedText("${upd.newDueDate} · ${upd.newStartHour.toString().padStart(2, '0')}:00 · ${upd.reason}")
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = plan.changesToApply.isNotEmpty(),
                onClick = onApply,
                modifier = Modifier.testTag("smart_schedule_apply_btn"),
            ) {
                Text("Apply (${plan.changesToApply.size})", color = if (plan.changesToApply.isNotEmpty()) c.accent else c.muted)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = c.muted) } },
    )
}

@Composable
internal fun WorkingHoursSettingsDialog(
    initial: SchedulePreferences,
    onSave: (SchedulePreferences) -> Unit,
    onDismiss: () -> Unit,
) {
    val c = LocalLifeosColors.current
    var startHour by remember(initial) { mutableStateOf(initial.workStartHour.toString()) }
    var endHour by remember(initial) { mutableStateOf(initial.workEndHour.toString()) }
    var maxDaily by remember(initial) { mutableStateOf(initial.maxDailyMinutes.toString()) }
    var peakWindow by remember(initial) { mutableStateOf(initial.peakEnergyWindow) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        title = { Text("Working Hours & Energy", color = c.text) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LifeosTextField(
                        value = startHour,
                        onValueChange = { startHour = it.filter(Char::isDigit).take(2) },
                        label = "Start Hour (0-23)",
                        keyboardType = KeyboardType.Number,
                        modifier = Modifier.weight(1f),
                    )
                    LifeosTextField(
                        value = endHour,
                        onValueChange = { endHour = it.filter(Char::isDigit).take(2) },
                        label = "End Hour (1-23)",
                        keyboardType = KeyboardType.Number,
                        modifier = Modifier.weight(1f),
                    )
                }
                LifeosTextField(
                    value = maxDaily,
                    onValueChange = { maxDaily = it.filter(Char::isDigit).take(3) },
                    label = "Max Daily Minutes",
                    keyboardType = KeyboardType.Number,
                )
                Text("Peak Energy Window", style = MaterialTheme.typography.labelSmall, color = c.muted)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("morning", "afternoon", "evening").forEach { win ->
                        FilterChipPill(win.replaceFirstChar { it.uppercase() }, peakWindow == win, { peakWindow = win })
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val s = (startHour.toIntOrNull() ?: initial.workStartHour).coerceIn(0, 22)
                val e = (endHour.toIntOrNull() ?: initial.workEndHour).coerceIn(s + 1, 23)
                val cap = (maxDaily.toIntOrNull() ?: initial.maxDailyMinutes).coerceIn(60, 720)
                onSave(
                    initial.copy(
                        workStartHour = s,
                        workEndHour = e,
                        maxDailyMinutes = cap,
                        peakEnergyWindow = peakWindow,
                    ),
                )
            }) { Text("Save", color = c.accent) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = c.muted) } },
    )
}


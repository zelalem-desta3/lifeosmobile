package com.example.lifeos.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.lifeos.domain.SmartSchedulePlan
import com.example.lifeos.domain.TaskItem
import com.example.lifeos.domain.isClosedTask
import com.example.lifeos.domain.isHabitDueOnDate
import com.example.lifeos.domain.isOverdue
import com.example.lifeos.domain.parseNaturalDate
import com.example.lifeos.domain.rankOpenTasks
import com.example.lifeos.domain.todayDateKey
import com.example.lifeos.ui.components.EmptyState
import com.example.lifeos.ui.components.Eyebrow
import com.example.lifeos.ui.components.FilterChipPill
import com.example.lifeos.ui.components.LifeosCard
import com.example.lifeos.ui.components.LifeosScrollScreen
import com.example.lifeos.ui.components.LifeosTextField
import com.example.lifeos.ui.components.MetricTile
import com.example.lifeos.ui.components.MutedText
import com.example.lifeos.ui.components.PrimaryBtn
import com.example.lifeos.ui.components.ProgressBar
import com.example.lifeos.ui.components.QuietBtn
import com.example.lifeos.ui.components.SecondaryBtn
import com.example.lifeos.ui.components.SectionHeader
import com.example.lifeos.ui.components.StatusPill
import com.example.lifeos.ui.components.TitleText
import com.example.lifeos.ui.theme.JetBrainsMonoFamily
import com.example.lifeos.ui.theme.LocalLifeosColors
import com.example.lifeos.ui.theme.tabular
import com.example.lifeos.ui.viewmodel.LifeosViewModel
import kotlinx.coroutines.launch

@Composable
fun PlannerScreen(vm: LifeosViewModel) {
    val c = LocalLifeosColors.current
    val scope = rememberCoroutineScope()
    val tasks by vm.tasks.collectAsStateWithLifecycle()
    val goals by vm.goals.collectAsStateWithLifecycle()
    val milestones by vm.milestones.collectAsStateWithLifecycle()
    val habits by vm.habits.collectAsStateWithLifecycle()
    val habitLogs by vm.habitLogs.collectAsStateWithLifecycle()
    val reminders by vm.reminders.collectAsStateWithLifecycle()
    val schedulePrefs by vm.schedulePrefs.collectAsStateWithLifecycle()

    var viewMode by remember { mutableStateOf("Tasks") } // Tasks | Agenda
    var titleInput by remember { mutableStateOf("") }
    var dateInput by remember { mutableStateOf("today") }
    var priority by remember { mutableStateOf("medium") }
    var selectedGoalId by remember { mutableStateOf<String?>(null) }
    var selectedMilestoneId by remember { mutableStateOf<String?>(null) }
    var estimatedMins by remember { mutableStateOf<Int?>(30) }
    var showCompleted by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<TaskItem?>(null) }
    var smartPreviewPlan by remember { mutableStateOf<SmartSchedulePlan?>(null) }
    var showWorkHoursDialog by remember { mutableStateOf(false) }

    val parsedDate = remember(dateInput) { parseNaturalDate(dateInput) }
    val todayKey = remember { todayDateKey() }
    val activeGoals = remember(goals) { goals.filter { it.status == "active" } }
    val goalMilestones = remember(milestones, selectedGoalId) {
        milestones.filter { it.goalId == selectedGoalId && !it.completed }
    }

    val openRanked = remember(tasks) { rankOpenTasks(tasks) }
    val overdue = remember(openRanked) { openRanked.filter { isOverdue(it) } }
    val dueToday = remember(openRanked, todayKey) {
        openRanked.filter { !isOverdue(it) && it.dueAt?.take(10) == todayKey }
    }
    val upcoming = remember(openRanked, todayKey) {
        openRanked.filter { !isOverdue(it) && it.dueAt?.take(10) != todayKey }
    }
    val completed = remember(tasks) { tasks.filter { isClosedTask(it) }.take(20) }

    val dailyCap = schedulePrefs.capacityMinutesPerDay()
    val todayPlannedMinutes = remember(dueToday, overdue) {
        (dueToday + overdue).sumOf { it.estimatedMinutes ?: 25 }
    }

    LifeosScrollScreen(maxContentWidth = 840.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TitleText("Planner")
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChipPill("Tasks", viewMode == "Tasks", { viewMode = "Tasks" }, testTag = "planner_mode_tasks")
                FilterChipPill("Agenda", viewMode == "Agenda", { viewMode = "Agenda" }, testTag = "planner_mode_agenda")
            }
        }

        // Daily Time Budget & Bento Capacity Summary
        LifeosCard(
            accentBorder = if (todayPlannedMinutes > dailyCap) c.warn else c.line,
            stripeColor = if (todayPlannedMinutes > dailyCap) c.warn else c.accent,
            elevated = true,
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Eyebrow("CAPACITY (${schedulePrefs.workStartHour}:00–${schedulePrefs.workEndHour}:00)")
                StatusPill(
                    label = "${todayPlannedMinutes}m / ${dailyCap}m",
                    tone = if (todayPlannedMinutes > dailyCap) "warn" else "accent",
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile("Planned", "${todayPlannedMinutes}m", icon = Icons.Outlined.Schedule, accentColor = c.accent, modifier = Modifier.weight(1f))
                MetricTile("Due Today", "${dueToday.size}", icon = Icons.Outlined.EventAvailable, accentColor = c.info, modifier = Modifier.weight(1f))
                MetricTile("Overdue", "${overdue.size}", icon = Icons.Outlined.WarningAmber, accentColor = if (overdue.isNotEmpty()) c.bad else c.muted, modifier = Modifier.weight(1f))
            }
            ProgressBar(fraction = (todayPlannedMinutes / dailyCap.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f))
            MutedText("Peak window: ${schedulePrefs.peakEnergyWindow} · Daily cap ${dailyCap}m")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SecondaryBtn(
                    label = "Smart Schedule",
                    icon = Icons.Outlined.AutoAwesome,
                    onClick = { smartPreviewPlan = vm.previewSmartSchedule() },
                    modifier = Modifier.weight(1f),
                    testTag = "planner_smart_schedule_btn",
                )
                QuietBtn(
                    label = "Hours",
                    icon = Icons.Outlined.Schedule,
                    onClick = { showWorkHoursDialog = true },
                    testTag = "planner_work_hours_btn",
                )
            }
        }

        if (viewMode == "Agenda") {
            val doneHabitIds = remember(habitLogs, todayKey) {
                habitLogs.filter { it.dateKey == todayKey }.map { it.habitId }.toSet()
            }
            val dueHabits = remember(habits) { habits.filter { isHabitDueOnDate(it) } }
            val todayReminders = remember(reminders, todayKey) {
                reminders.filter { !it.cancelled && (it.repeat == "daily" || it.fireAt.startsWith(todayKey)) }
            }

            SectionHeader("Habits scheduled today", subtitle = "${dueHabits.size} due")
            if (dueHabits.isEmpty()) {
                MutedText("No active habits due today.")
            } else {
                dueHabits.forEach { h ->
                    val done = h.id in doneHabitIds
                    LifeosCard(accentBorder = if (done) c.accent else c.line, stripeColor = if (done) c.accent else c.info) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(h.title, style = MaterialTheme.typography.titleMedium, color = c.text)
                                MutedText((h.scheduledTime?.let { "Target $it · " } ?: "") + (h.minimumAction ?: h.cadence))
                            }
                            if (done) StatusPill("Done", "accent")
                            else PrimaryBtn("Check in", onClick = { scope.launch { vm.logHabitToday(h.id, h.target ?: 1.0) } })
                        }
                    }
                }
            }

            SectionHeader("Reminders today", subtitle = "${todayReminders.size} active")
            if (todayReminders.isEmpty()) {
                MutedText("No reminders for today.")
            } else {
                todayReminders.forEach { r ->
                    LifeosCard(stripeColor = c.info) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(r.title, style = MaterialTheme.typography.titleMedium, color = c.text)
                            StatusPill(r.fireAt.substringAfter('T').take(5), "info")
                        }
                        MutedText("Repeat: ${r.repeat}")
                    }
                }
            }

            SectionHeader("Due & Overdue Actions", subtitle = "${(overdue + dueToday).size} items")
            (overdue + dueToday).forEach { task ->
                PlannerTaskCard(
                    task = task,
                    goalTitle = goals.firstOrNull { it.id == task.goalId }?.title,
                    milestoneTitle = milestones.firstOrNull { it.id == task.milestoneId }?.title,
                    overdue = isOverdue(task),
                    onStart = { scope.launch { vm.startTask(task) } },
                    onDone = { scope.launch { vm.completeTask(task) } },
                    onReopen = { scope.launch { vm.reopenTask(task) } },
                    onEdit = { editingTask = task },
                    onDelete = { scope.launch { vm.deleteTask(task.id) } },
                )
            }
            Spacer(Modifier.height(16.dp))
            return@LifeosScrollScreen
        }

        LifeosCard {
            Eyebrow("Add task")
            LifeosTextField(titleInput, { titleInput = it }, "Action title", placeholder = "What needs to be done?", testTag = "planner_task_title_input")
            LifeosTextField(dateInput, { dateInput = it }, "Due date (natural or YYYY-MM-DD)", placeholder = "today, tomorrow, next week, 2026-12-01", testTag = "planner_task_date_input")
            MutedText(if (parsedDate != null) "Resolved date: $parsedDate" else if (dateInput.isBlank()) "No due date" else "Unrecognized date phrase")

            Text("Priority", style = MaterialTheme.typography.labelMedium, color = c.sub)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("low", "medium", "high", "critical").forEach { p ->
                    FilterChipPill(p.replaceFirstChar { it.uppercase() }, priority == p, { priority = p }, testTag = "planner_priority_$p")
                }
            }

            Text("Estimated time", style = MaterialTheme.typography.labelMedium, color = c.sub)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChipPill("None", estimatedMins == null, { estimatedMins = null }, testTag = "planner_est_none")
                listOf(15, 30, 45, 60, 90).forEach { m ->
                    FilterChipPill("${m}m", estimatedMins == m, { estimatedMins = m }, testTag = "planner_est_$m")
                }
            }

            if (activeGoals.isNotEmpty()) {
                Text("Link Goal (optional)", style = MaterialTheme.typography.labelMedium, color = c.sub)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChipPill("No goal", selectedGoalId == null, { selectedGoalId = null; selectedMilestoneId = null }, testTag = "planner_goal_none")
                    activeGoals.forEach { g ->
                        FilterChipPill(g.title.take(22), selectedGoalId == g.id, { selectedGoalId = g.id; selectedMilestoneId = null }, testTag = "planner_goal_${g.id}")
                    }
                }
            }

            if (goalMilestones.isNotEmpty()) {
                Text("Link Milestone (optional)", style = MaterialTheme.typography.labelMedium, color = c.sub)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChipPill("No milestone", selectedMilestoneId == null, { selectedMilestoneId = null })
                    goalMilestones.forEach { m -> FilterChipPill(m.title.take(22), selectedMilestoneId == m.id, { selectedMilestoneId = m.id }) }
                }
            }

            PrimaryBtn(
                label = "Add to planner",
                enabled = titleInput.trim().isNotEmpty(),
                onClick = {
                    scope.launch {
                        vm.addTask(titleInput.trim(), selectedGoalId, selectedMilestoneId, priority, parsedDate, estimatedMins)
                        titleInput = ""
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                testTag = "planner_add_button",
            )
        }

        if (openRanked.isEmpty()) {
            EmptyState("No open tasks", "Add an action above with natural dates like \"tomorrow\" or \"next week\".", Icons.Outlined.CheckBox)
        } else {
            val sections = listOf("Overdue (${overdue.size})" to overdue, "Due today (${dueToday.size})" to dueToday, "Later & unscheduled (${upcoming.size})" to upcoming)
            sections.forEach { (heading, list) ->
                if (list.isNotEmpty()) {
                    SectionHeader(heading)
                    list.forEach { task ->
                        PlannerTaskCard(
                            task = task,
                            goalTitle = goals.firstOrNull { it.id == task.goalId }?.title,
                            milestoneTitle = milestones.firstOrNull { it.id == task.milestoneId }?.title,
                            overdue = isOverdue(task),
                            onStart = { scope.launch { vm.startTask(task) } },
                            onDone = { scope.launch { vm.completeTask(task) } },
                            onReopen = { scope.launch { vm.reopenTask(task) } },
                            onEdit = { editingTask = task },
                            onDelete = { scope.launch { vm.deleteTask(task.id) } },
                        )
                    }
                }
            }
        }

        if (completed.isNotEmpty()) {
            FilterChipPill(if (showCompleted) "Hide completed (${completed.size})" else "Show completed (${completed.size})", showCompleted, { showCompleted = !showCompleted }, testTag = "planner_toggle_completed")
            if (showCompleted) {
                completed.forEach { task ->
                    PlannerTaskCard(task, goals.firstOrNull { it.id == task.goalId }?.title, milestones.firstOrNull { it.id == task.milestoneId }?.title, false, {}, {}, { scope.launch { vm.reopenTask(task) } }, { editingTask = task }, { scope.launch { vm.deleteTask(task.id) } })
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }

    smartPreviewPlan?.let { plan ->
        SmartSchedulePreviewDialog(
            plan = plan,
            onApply = {
                scope.launch {
                    val count = vm.applySmartSchedule(plan)
                    vm.showMessage("Smart Schedule updated $count task(s).")
                }
                smartPreviewPlan = null
            },
            onDismiss = { smartPreviewPlan = null },
        )
    }

    if (showWorkHoursDialog) {
        WorkingHoursSettingsDialog(
            initial = schedulePrefs,
            onSave = { updated ->
                vm.setSchedulePrefs(updated)
                vm.showMessage("Working hours updated (${updated.workStartHour}:00–${updated.workEndHour}:00).")
                showWorkHoursDialog = false
            },
            onDismiss = { showWorkHoursDialog = false },
        )
    }

    editingTask?.let { target ->
        var editTitle by remember(target.id) { mutableStateOf(target.title) }
        var editDue by remember(target.id) { mutableStateOf(target.dueAt?.take(10).orEmpty()) }
        var editPriority by remember(target.id) { mutableStateOf(target.priority) }
        var editGoalId by remember(target.id) { mutableStateOf(target.goalId) }
        var editEst by remember(target.id) { mutableStateOf(target.estimatedMinutes) }
        var editHourText by remember(target.id) { mutableStateOf(target.scheduledStartHour?.toString().orEmpty()) }
        var editManualPin by remember(target.id) { mutableStateOf(target.isManualSchedule) }

        AlertDialog(
            onDismissRequest = { editingTask = null },
            containerColor = c.surface,
            title = { Text("Edit task", color = c.text) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LifeosTextField(editTitle, { editTitle = it }, "Title")
                    LifeosTextField(editDue, { editDue = it }, "Due date (YYYY-MM-DD or phrase)")
                    LifeosTextField(editHourText, { editHourText = it.filter { ch -> ch.isDigit() }.take(2) }, "Scheduled hour (0–23, optional)", keyboardType = KeyboardType.Number)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("low", "medium", "high", "critical").forEach { p ->
                            FilterChipPill(p, editPriority == p, { editPriority = p })
                        }
                    }
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(15, 30, 45, 60, 90).forEach { m ->
                            FilterChipPill("${m}m", editEst == m, { editEst = if (editEst == m) null else m })
                        }
                    }
                    FilterChipPill("Pin manual schedule (skip auto-move)", editManualPin, { editManualPin = !editManualPin }, testTag = "edit_task_manual_pin")
                    if (activeGoals.isNotEmpty()) {
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChipPill("No goal", editGoalId == null, { editGoalId = null })
                            activeGoals.forEach { g -> FilterChipPill(g.title.take(18), editGoalId == g.id, { editGoalId = g.id }) }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val resolved = if (editDue.isBlank()) null else (parseNaturalDate(editDue) ?: editDue.trim())
                    val hr = editHourText.toIntOrNull()?.takeIf { it in 0..23 }
                    scope.launch {
                        vm.updateTask(target, editTitle, editPriority, resolved, goalId = editGoalId, estimatedMinutes = editEst, scheduledStartHour = hr, isManualSchedule = editManualPin)
                    }
                    editingTask = null
                }) { Text("Save", color = c.accent) }
            },
            dismissButton = { TextButton(onClick = { editingTask = null }) { Text("Cancel", color = c.muted) } },
        )
    }
}

@Composable
private fun PlannerTaskCard(
    task: TaskItem,
    goalTitle: String?,
    milestoneTitle: String?,
    overdue: Boolean,
    onStart: () -> Unit,
    onDone: () -> Unit,
    onReopen: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val c = LocalLifeosColors.current
    val closed = isClosedTask(task)
    val stripe = when {
        closed -> c.accent
        overdue || task.priority == "critical" -> c.bad
        task.priority == "high" -> c.warn
        else -> c.info
    }
    LifeosCard(accentBorder = if (overdue) c.bad else c.line, stripeColor = stripe) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (task.scheduledStartHour != null || task.estimatedMinutes != null) {
                    val slot = buildString {
                        task.scheduledStartHour?.let { append("${it.toString().padStart(2, '0')}:00") }
                        if (task.scheduledStartHour != null && task.estimatedMinutes != null) append(" · ")
                        task.estimatedMinutes?.let { append("${it}m") }
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(c.surface2)
                            .border(1.dp, c.line, RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = slot,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.SemiBold).tabular(),
                            color = c.text,
                        )
                    }
                }
                StatusPill(task.priority.uppercase(), tone = if (overdue) "bad" else if (task.priority == "high") "warn" else "neutral")
                if (task.isManualSchedule) StatusPill("Pinned", tone = "warn")
                if (task.status == "in_progress") StatusPill("In progress", tone = "info")
                if (closed) StatusPill(task.status, tone = "accent")
            }
            Row {
                IconButton(onClick = onEdit, modifier = Modifier.testTag("edit_task_${task.id}")) {
                    Icon(Icons.Outlined.Edit, contentDescription = "Edit task", tint = c.muted)
                }
                IconButton(onClick = onDelete, modifier = Modifier.testTag("delete_task_${task.id}")) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete task", tint = c.bad)
                }
            }
        }
        Text(task.title, style = MaterialTheme.typography.titleMedium, color = if (closed) c.muted else c.text)
        MutedText(
            listOfNotNull(
                goalTitle?.let { "Goal: $it" },
                milestoneTitle?.let { "Milestone: $it" },
                task.dueAt?.take(10)?.let { if (overdue) "Overdue ($it)" else "Due $it" },
            ).joinToString(" · ").ifEmpty { "No due date" },
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (closed) SecondaryBtn("Reopen", onReopen, testTag = "reopen_task_${task.id}")
            else {
                if (task.status == "not_started") SecondaryBtn("Start", onStart, testTag = "start_task_${task.id}")
                PrimaryBtn("Done", onDone, testTag = "done_task_${task.id}")
            }
        }
    }
}


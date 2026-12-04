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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.CheckCircleOutline
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Update
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.lifeos.domain.SmartSchedulePlan
import com.example.lifeos.domain.SubTaskItem
import com.example.lifeos.domain.TaskItem
import com.example.lifeos.domain.action.ActionExecutionEngine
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
import com.example.lifeos.ui.components.LifeosSearchBar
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
import java.util.UUID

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

    var viewMode by remember { mutableStateOf("Tasks") } // Tasks | Kanban | Timeline | Agenda
    var searchQuery by remember { mutableStateOf("") }
    var contextFilter by remember { mutableStateOf("All") }
    var bulkSelectionMode by remember { mutableStateOf(false) }
    var selectedBulkIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    var titleInput by remember { mutableStateOf("") }
    var dateInput by remember { mutableStateOf("today") }
    var priority by remember { mutableStateOf("medium") }
    var selectedGoalId by remember { mutableStateOf<String?>(null) }
    var selectedMilestoneId by remember { mutableStateOf<String?>(null) }
    var estimatedMins by remember { mutableStateOf<Int?>(30) }
    var selectedRecurrence by remember { mutableStateOf("none") }
    var selectedContextTag by remember { mutableStateOf("") }
    var firstSubtaskInput by remember { mutableStateOf("") }

    var showCompleted by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<TaskItem?>(null) }
    var smartPreviewPlan by remember { mutableStateOf<SmartSchedulePlan?>(null) }
    var showWorkHoursDialog by remember { mutableStateOf(false) }
    var showAiAssistantDialog by remember { mutableStateOf(false) }

    val parsedDate = remember(dateInput) { parseNaturalDate(dateInput) }
    val todayKey = remember { todayDateKey() }
    val activeGoals = remember(goals) { goals.filter { it.status == "active" } }
    val goalMilestones = remember(milestones, selectedGoalId) {
        milestones.filter { it.goalId == selectedGoalId && !it.completed }
    }

    val openRanked = remember(tasks, searchQuery, contextFilter) {
        val q = searchQuery.trim().lowercase()
        rankOpenTasks(tasks).filter { t ->
            val ctxMatch = contextFilter == "All" || t.contextTag.equals(contextFilter, ignoreCase = true)
            val qMatch = q.isEmpty() ||
                t.title.lowercase().contains(q) ||
                t.contextTag.lowercase().contains(q) ||
                t.notes.lowercase().contains(q)
            ctxMatch && qMatch
        }
    }
    val overdue = remember(openRanked) { openRanked.filter { isOverdue(it) } }
    val dueToday = remember(openRanked, todayKey) {
        openRanked.filter { !isOverdue(it) && it.dueAt?.take(10) == todayKey }
    }
    val upcoming = remember(openRanked, todayKey) {
        openRanked.filter { !isOverdue(it) && it.dueAt?.take(10) != todayKey }
    }
    val completed = remember(tasks, searchQuery) {
        val q = searchQuery.trim().lowercase()
        tasks.filter { isClosedTask(it) && (q.isEmpty() || it.title.lowercase().contains(q)) }.take(20)
    }

    val dailyCap = schedulePrefs.capacityMinutesPerDay()
    val todayPlannedMinutes = remember(dueToday, overdue) {
        (dueToday + overdue).sumOf { it.estimatedMinutes ?: 25 }
    }

    LifeosScrollScreen(maxContentWidth = 860.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TitleText("Planner")
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChipPill("Tasks", viewMode == "Tasks", { viewMode = "Tasks" }, testTag = "planner_mode_tasks")
                FilterChipPill("Kanban", viewMode == "Kanban", { viewMode = "Kanban" }, testTag = "planner_mode_kanban")
                FilterChipPill("Timeline", viewMode == "Timeline", { viewMode = "Timeline" }, testTag = "planner_mode_timeline")
                FilterChipPill("Agenda", viewMode == "Agenda", { viewMode = "Agenda" }, testTag = "planner_mode_agenda")
            }
        }

        // Daily Time Budget & Execution Toolbar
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
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SecondaryBtn(
                    label = "Smart Schedule",
                    icon = Icons.Outlined.AutoAwesome,
                    onClick = { smartPreviewPlan = vm.previewSmartSchedule() },
                    testTag = "planner_smart_schedule_btn",
                )
                SecondaryBtn(
                    label = "AI Goal Architect",
                    icon = Icons.Outlined.AutoAwesome,
                    onClick = { showAiAssistantDialog = true },
                    testTag = "planner_ai_assistant_btn",
                )
                if (overdue.isNotEmpty()) {
                    QuietBtn(
                        label = "Reschedule Overdue (${overdue.size})",
                        icon = Icons.Outlined.Update,
                        onClick = { scope.launch { vm.bulkRescheduleOverdueTasks(todayKey) } },
                        testTag = "planner_bulk_reschedule_btn",
                    )
                }
                QuietBtn(
                    label = if (bulkSelectionMode) "Done Select" else "Bulk Select",
                    icon = Icons.Outlined.DoneAll,
                    onClick = {
                        bulkSelectionMode = !bulkSelectionMode
                        if (!bulkSelectionMode) selectedBulkIds = emptySet()
                    },
                    testTag = "planner_bulk_mode_btn",
                )
                QuietBtn(
                    label = "Hours",
                    icon = Icons.Outlined.Schedule,
                    onClick = { showWorkHoursDialog = true },
                    testTag = "planner_work_hours_btn",
                )
            }
            if (bulkSelectionMode && selectedBulkIds.isNotEmpty()) {
                PrimaryBtn(
                    label = "Complete ${selectedBulkIds.size} Selected Task(s)",
                    icon = Icons.Outlined.CheckCircleOutline,
                    onClick = {
                        scope.launch {
                            val count = vm.bulkCompleteTasks(selectedBulkIds.toList())
                            selectedBulkIds = emptySet()
                            bulkSelectionMode = false
                            vm.showMessage("Completed $count task(s).")
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "planner_bulk_complete_btn",
                )
            }
        }

        LifeosSearchBar(
            query = searchQuery,
            onQueryChange = { searchQuery = it },
            placeholder = "Search actions, @context tags, or notes…",
            testTag = "planner_search_input",
        )

        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChipPill("All", contextFilter == "All", { contextFilter = "All" }, testTag = "planner_ctx_all")
            ActionExecutionEngine.contextTags.forEach { ctx ->
                FilterChipPill(ctx, contextFilter == ctx, { contextFilter = ctx }, testTag = "planner_ctx_${ctx.removePrefix("@")}")
            }
        }

        when (viewMode) {
            "Agenda" -> {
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
                        allTasks = tasks,
                        goalTitle = goals.firstOrNull { it.id == task.goalId }?.title,
                        milestoneTitle = milestones.firstOrNull { it.id == task.milestoneId }?.title,
                        overdue = isOverdue(task),
                        bulkSelectionMode = bulkSelectionMode,
                        bulkSelected = task.id in selectedBulkIds,
                        onToggleBulkSelect = {
                            selectedBulkIds = if (task.id in selectedBulkIds) selectedBulkIds - task.id else selectedBulkIds + task.id
                        },
                        onToggleSubtask = { subId -> scope.launch { vm.toggleTaskSubtask(task, subId) } },
                        onStart = { scope.launch { vm.startTask(task) } },
                        onDone = { scope.launch { vm.completeTask(task) } },
                        onReopen = { scope.launch { vm.reopenTask(task) } },
                        onEdit = { editingTask = task },
                        onDelete = { scope.launch { vm.deleteTask(task.id) } },
                    )
                }
            }

            "Kanban" -> {
                val notStarted = openRanked.filter { it.status == "not_started" }
                val inProgress = openRanked.filter { it.status == "in_progress" }
                val columns = listOf(
                    "Backlog / Ready (${notStarted.size})" to notStarted,
                    "In Progress (${inProgress.size})" to inProgress,
                    "Completed (${completed.size})" to completed.take(8),
                )
                columns.forEach { (colTitle, items) ->
                    SectionHeader(colTitle)
                    if (items.isEmpty()) {
                        MutedText("No items in this column.")
                    } else {
                        items.forEach { task ->
                            PlannerTaskCard(
                                task = task,
                                allTasks = tasks,
                                goalTitle = goals.firstOrNull { it.id == task.goalId }?.title,
                                milestoneTitle = milestones.firstOrNull { it.id == task.milestoneId }?.title,
                                overdue = !isClosedTask(task) && isOverdue(task),
                                bulkSelectionMode = bulkSelectionMode,
                                bulkSelected = task.id in selectedBulkIds,
                                onToggleBulkSelect = {
                                    selectedBulkIds = if (task.id in selectedBulkIds) selectedBulkIds - task.id else selectedBulkIds + task.id
                                },
                                onToggleSubtask = { subId -> scope.launch { vm.toggleTaskSubtask(task, subId) } },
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

            "Timeline" -> {
                val grouped = openRanked.groupBy { it.dueAt?.take(10) ?: "Unscheduled" }.toSortedMap()
                if (grouped.isEmpty()) {
                    EmptyState("Timeline clear", "Schedule actions with due dates to populate your execution timeline.", Icons.Outlined.Schedule)
                } else {
                    grouped.forEach { (dayLabel, dayTasks) ->
                        val totalMins = dayTasks.sumOf { it.estimatedMinutes ?: 25 }
                        SectionHeader(
                            title = if (dayLabel == todayKey) "Today ($dayLabel)" else dayLabel,
                            subtitle = "${dayTasks.size} tasks · ${totalMins}m planned",
                        )
                        dayTasks.sortedBy { it.scheduledStartHour ?: 99 }.forEach { task ->
                            PlannerTaskCard(
                                task = task,
                                allTasks = tasks,
                                goalTitle = goals.firstOrNull { it.id == task.goalId }?.title,
                                milestoneTitle = milestones.firstOrNull { it.id == task.milestoneId }?.title,
                                overdue = isOverdue(task),
                                bulkSelectionMode = bulkSelectionMode,
                                bulkSelected = task.id in selectedBulkIds,
                                onToggleBulkSelect = {
                                    selectedBulkIds = if (task.id in selectedBulkIds) selectedBulkIds - task.id else selectedBulkIds + task.id
                                },
                                onToggleSubtask = { subId -> scope.launch { vm.toggleTaskSubtask(task, subId) } },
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

            else -> {
                LifeosCard {
                    Eyebrow("Add task")
                    Text("Quick Templates", style = MaterialTheme.typography.labelSmall, color = c.muted)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ActionExecutionEngine.taskTemplates.forEach { tpl ->
                            FilterChipPill(
                                label = tpl.name,
                                selected = false,
                                onClick = {
                                    titleInput = tpl.defaultTitle
                                    priority = tpl.priority
                                    estimatedMins = tpl.estimatedMinutes
                                    selectedContextTag = tpl.contextTag
                                    selectedRecurrence = tpl.recurrence
                                    firstSubtaskInput = tpl.checklistTitles.firstOrNull().orEmpty()
                                },
                                testTag = "planner_${tpl.id}",
                            )
                        }
                    }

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

                    Text("Recurrence & Context", style = MaterialTheme.typography.labelMedium, color = c.sub)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("none", "daily", "weekdays", "weekly", "monthly").forEach { rec ->
                            FilterChipPill(
                                label = if (rec == "none") "Once" else rec.replaceFirstChar { it.uppercase() },
                                selected = selectedRecurrence == rec,
                                onClick = { selectedRecurrence = rec },
                            )
                        }
                    }
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChipPill("No tag", selectedContextTag.isBlank(), { selectedContextTag = "" })
                        ActionExecutionEngine.contextTags.forEach { tag ->
                            FilterChipPill(tag, selectedContextTag == tag, { selectedContextTag = tag })
                        }
                    }

                    LifeosTextField(firstSubtaskInput, { firstSubtaskInput = it }, "Initial checklist step (optional)")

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
                            val initialSubs = if (firstSubtaskInput.isNotBlank()) {
                                listOf(SubTaskItem(UUID.randomUUID().toString(), firstSubtaskInput.trim(), false))
                            } else emptyList()
                            scope.launch {
                                vm.addTask(
                                    title = titleInput.trim(),
                                    goalId = selectedGoalId,
                                    milestoneId = selectedMilestoneId,
                                    priority = priority,
                                    dueAt = parsedDate,
                                    estimatedMinutes = estimatedMins,
                                    recurrence = selectedRecurrence,
                                    contextTag = selectedContextTag,
                                    subtasks = initialSubs,
                                )
                                titleInput = ""
                                firstSubtaskInput = ""
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "planner_add_button",
                    )
                }

                if (openRanked.isEmpty()) {
                    EmptyState("No open tasks", "Add an action above or use the AI Goal Architect to break down a goal.", Icons.Outlined.CheckBox)
                } else {
                    val sections = listOf("Overdue (${overdue.size})" to overdue, "Due today (${dueToday.size})" to dueToday, "Later & unscheduled (${upcoming.size})" to upcoming)
                    sections.forEach { (heading, list) ->
                        if (list.isNotEmpty()) {
                            SectionHeader(heading)
                            list.forEach { task ->
                                PlannerTaskCard(
                                    task = task,
                                    allTasks = tasks,
                                    goalTitle = goals.firstOrNull { it.id == task.goalId }?.title,
                                    milestoneTitle = milestones.firstOrNull { it.id == task.milestoneId }?.title,
                                    overdue = isOverdue(task),
                                    bulkSelectionMode = bulkSelectionMode,
                                    bulkSelected = task.id in selectedBulkIds,
                                    onToggleBulkSelect = {
                                        selectedBulkIds = if (task.id in selectedBulkIds) selectedBulkIds - task.id else selectedBulkIds + task.id
                                    },
                                    onToggleSubtask = { subId -> scope.launch { vm.toggleTaskSubtask(task, subId) } },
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
                            PlannerTaskCard(
                                task = task,
                                allTasks = tasks,
                                goalTitle = goals.firstOrNull { it.id == task.goalId }?.title,
                                milestoneTitle = milestones.firstOrNull { it.id == task.milestoneId }?.title,
                                overdue = false,
                                bulkSelectionMode = false,
                                bulkSelected = false,
                                onToggleBulkSelect = {},
                                onToggleSubtask = { subId -> scope.launch { vm.toggleTaskSubtask(task, subId) } },
                                onStart = {},
                                onDone = {},
                                onReopen = { scope.launch { vm.reopenTask(task) } },
                                onEdit = { editingTask = task },
                                onDelete = { scope.launch { vm.deleteTask(task.id) } },
                            )
                        }
                    }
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

    if (showAiAssistantDialog) {
        ActionExecutionAssistantDialog(
            onCommitPlan = { plan ->
                scope.launch { vm.applyActionExecutionPlan(plan) }
                showAiAssistantDialog = false
            },
            onDismiss = { showAiAssistantDialog = false },
        )
    }

    editingTask?.let { target ->
        EditTaskDialog(
            target = target,
            activeGoals = activeGoals,
            allTasks = tasks,
            onSave = { title, prio, due, gId, est, actual, hr, manualPin, rec, ctx, notes, subs, deps ->
                scope.launch {
                    vm.updateTask(
                        task = target,
                        title = title,
                        priority = prio,
                        dueAt = due,
                        goalId = gId,
                        estimatedMinutes = est,
                        actualMinutes = actual,
                        scheduledStartHour = hr,
                        isManualSchedule = manualPin,
                        recurrence = rec,
                        contextTag = ctx,
                        notes = notes,
                        subtasks = subs,
                        dependsOnTaskIds = deps,
                    )
                }
                editingTask = null
            },
            onDismiss = { editingTask = null },
        )
    }
}

@Composable
private fun PlannerTaskCard(
    task: TaskItem,
    allTasks: List<TaskItem>,
    goalTitle: String?,
    milestoneTitle: String?,
    overdue: Boolean,
    bulkSelectionMode: Boolean,
    bulkSelected: Boolean,
    onToggleBulkSelect: () -> Unit,
    onToggleSubtask: (String) -> Unit,
    onStart: () -> Unit,
    onDone: () -> Unit,
    onReopen: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val c = LocalLifeosColors.current
    val closed = isClosedTask(task)
    val isBlocked = remember(task, allTasks) { !closed && ActionExecutionEngine.isTaskBlocked(task, allTasks) }
    val blockers = remember(task, allTasks) { if (isBlocked) ActionExecutionEngine.blockingTitles(task, allTasks) else emptyList() }
    val stripe = when {
        closed -> c.accent
        isBlocked -> c.warn
        overdue || task.priority == "critical" -> c.bad
        task.priority == "high" -> c.warn
        else -> c.info
    }
    LifeosCard(accentBorder = if (overdue) c.bad else c.line, stripeColor = stripe) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (bulkSelectionMode && !closed) {
                    Checkbox(
                        checked = bulkSelected,
                        onCheckedChange = { onToggleBulkSelect() },
                        modifier = Modifier.size(32.dp),
                    )
                }
                if (task.scheduledStartHour != null || task.estimatedMinutes != null || task.actualMinutes != null) {
                    val slot = buildString {
                        task.scheduledStartHour?.let { append("${it.toString().padStart(2, '0')}:00") }
                        if (task.scheduledStartHour != null && (task.estimatedMinutes != null || task.actualMinutes != null)) append(" · ")
                        task.estimatedMinutes?.let { append("Est ${it}m") }
                        task.actualMinutes?.let { append(" / Act ${it}m") }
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
                if (isBlocked) StatusPill("Blocked", tone = "warn")
                if (task.recurrence != "none" && task.recurrence.isNotBlank()) StatusPill(task.recurrence.replaceFirstChar { it.uppercase() }, tone = "info")
                if (task.contextTag.isNotBlank()) StatusPill(task.contextTag, tone = "neutral")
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
        if (blockers.isNotEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(Icons.Outlined.Lock, contentDescription = "Blocked", tint = c.warn, modifier = Modifier.size(14.dp))
                MutedText("Waiting on: ${blockers.joinToString(", ")}")
            }
        }
        if (task.notes.isNotBlank()) {
            MutedText(task.notes)
        }
        if (task.subtasks.isNotEmpty()) {
            val doneCount = task.subtasks.count { it.done }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Checklist ($doneCount/${task.subtasks.size})", style = MaterialTheme.typography.labelSmall, color = c.sub)
                task.subtasks.forEach { sub ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = sub.done,
                            onCheckedChange = { onToggleSubtask(sub.id) },
                            modifier = Modifier.size(30.dp),
                        )
                        Text(
                            text = sub.title,
                            style = MaterialTheme.typography.bodySmall.copy(
                                textDecoration = if (sub.done) TextDecoration.LineThrough else TextDecoration.None,
                            ),
                            color = if (sub.done) c.muted else c.text,
                        )
                    }
                }
            }
        }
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

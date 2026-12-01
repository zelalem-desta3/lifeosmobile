package com.example.lifeos.ui.screens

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
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckCircleOutline
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import com.example.lifeos.domain.isClosedTask
import com.example.lifeos.domain.isHabitDelayed
import com.example.lifeos.domain.todayDateKey
import com.example.lifeos.ui.components.DatePickerField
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
import com.example.lifeos.ui.components.SectionHeader
import com.example.lifeos.ui.components.StatusPill
import com.example.lifeos.ui.navigation.Route
import com.example.lifeos.ui.theme.LocalLifeosColors
import com.example.lifeos.ui.viewmodel.LifeosViewModel
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun LocalCalendarScreen(
    vm: LifeosViewModel,
    onNavigate: (Route) -> Unit,
    onBack: () -> Unit,
) {
    val c = LocalLifeosColors.current
    val scope = rememberCoroutineScope()
    val tasks by vm.tasks.collectAsStateWithLifecycle()
    val goals by vm.goals.collectAsStateWithLifecycle()
    val habits by vm.habits.collectAsStateWithLifecycle()
    val habitLogs by vm.habitLogs.collectAsStateWithLifecycle()
    val reminders by vm.reminders.collectAsStateWithLifecycle()
    val reflections by vm.dailyReflections.collectAsStateWithLifecycle()
    val sessionEmail by vm.sessionEmail.collectAsStateWithLifecycle()

    val todayKey = remember { todayDateKey() }
    var selectedDate by remember { mutableStateOf(todayKey) }
    var quickTaskTitle by remember { mutableStateOf("") }
    var cloudEvents by remember { mutableStateOf<List<JsonObject>>(emptyList()) }
    var loadingCloud by remember { mutableStateOf(false) }

    val weekDays = remember {
        val base = LocalDate.now()
        (0..6).map { offset ->
            val d = base.plusDays(offset.toLong())
            d.toString() to d.format(DateTimeFormatter.ofPattern("EEE d"))
        }
    }

    val dayTasks = remember(tasks, selectedDate) {
        tasks.filter { it.dueAt?.take(10) == selectedDate }
    }
    val dayHabits = remember(habits, selectedDate) {
        habits.filter { it.active && !isHabitDelayed(it, selectedDate) }
    }
    val doneHabitIds = remember(habitLogs, selectedDate) {
        habitLogs.filter { it.dateKey == selectedDate }.map { it.habitId }.toSet()
    }
    val dayReminders = remember(reminders, selectedDate) {
        reminders.filter { !it.cancelled && (it.repeat == "daily" || it.fireAt.startsWith(selectedDate)) }
    }
    val dayReflection = remember(reflections, selectedDate) {
        reflections.firstOrNull { it.dateKey == selectedDate }
    }

    Scaffold(
        containerColor = c.bg,
        topBar = {
            LifeosTopBar(
                title = "Calendar Agenda",
                subtitle = if (selectedDate == todayKey) "Today · $selectedDate" else selectedDate,
                onBack = onBack,
            )
        },
    ) { padding ->
        LifeosScrollScreen(modifier = Modifier.fillMaxSize().padding(padding), maxContentWidth = 840.dp) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile("Tasks", "${dayTasks.size}", icon = Icons.Outlined.TaskAlt, accentColor = c.info, modifier = Modifier.weight(1f))
                MetricTile("Habits Done", "${doneHabitIds.size}/${dayHabits.size}", icon = Icons.Outlined.CheckCircleOutline, accentColor = c.accent, modifier = Modifier.weight(1f))
                MetricTile("Reminders", "${dayReminders.size}", icon = Icons.Outlined.NotificationsActive, accentColor = c.warn, modifier = Modifier.weight(1f))
            }

            LifeosCard(accentBorder = c.accentDim, elevated = true) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Eyebrow("7-DAY SCHEDULE STRIP")
                    if (selectedDate == todayKey) StatusPill("Today", "accent")
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    weekDays.forEach { (iso, label) ->
                        val chipLabel = if (iso == todayKey) "Today · $label" else label
                        FilterChipPill(chipLabel, selectedDate == iso, { selectedDate = iso }, testTag = "cal_day_$iso")
                    }
                }
                DatePickerField(value = selectedDate, onChange = { selectedDate = it }, label = "Jump to any date")
                if (sessionEmail.isNotBlank()) {
                    SecondaryBtn(
                        label = if (loadingCloud) "Syncing Cloud Calendar…" else "Pull Cloud Calendar Events",
                        icon = Icons.Outlined.Refresh,
                        enabled = !loadingCloud,
                        onClick = {
                            loadingCloud = true
                            scope.launch {
                                vm.apiClient.requestJson("GET", "/calendar/events")
                                    .onSuccess { el ->
                                        val arr = when (el) {
                                            is JsonArray -> el.toList()
                                            is JsonObject -> (el["events"] as? JsonArray)?.toList() ?: (el["items"] as? JsonArray)?.toList() ?: emptyList()
                                            else -> emptyList()
                                        }
                                        cloudEvents = arr.mapNotNull { it as? JsonObject }
                                    }
                                    .onFailure { vm.showMessage(it.message ?: "Could not load cloud events") }
                                loadingCloud = false
                            }
                        },
                        testTag = "cal_pull_cloud_btn",
                    )
                }
            }

            if (dayReflection != null) {
                LifeosCard(backgroundColor = c.focusBg, accentBorder = c.accent, stripeColor = c.accent) {
                    Eyebrow("DAILY VICTORY ARCHIVE · ${dayReflection.score}%")
                    if (dayReflection.winsSummary.isNotBlank()) Text("Wins: ${dayReflection.winsSummary}", color = c.text)
                    if (dayReflection.gratitude.isNotBlank()) MutedText("Gratitude: ${dayReflection.gratitude}")
                    if (dayReflection.tomorrowTopOne.isNotBlank()) MutedText("Next priority: ${dayReflection.tomorrowTopOne}")
                }
            }

            SectionHeader("Tasks due $selectedDate", subtitle = "${dayTasks.size} scheduled item${if (dayTasks.size == 1) "" else "s"}")
            LifeosCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LifeosTextField(
                        value = quickTaskTitle,
                        onValueChange = { quickTaskTitle = it },
                        label = "Schedule task on $selectedDate",
                        modifier = Modifier.weight(1f),
                        testTag = "cal_quick_task_input",
                    )
                    SecondaryBtn(
                        label = "Schedule",
                        enabled = quickTaskTitle.trim().isNotEmpty(),
                        onClick = {
                            scope.launch {
                                vm.addTask(
                                    title = quickTaskTitle,
                                    dueAt = selectedDate,
                                    estimatedMinutes = 30,
                                    isManualSchedule = true,
                                )
                                quickTaskTitle = ""
                                vm.showMessage("Scheduled task for $selectedDate.")
                            }
                        },
                        testTag = "cal_quick_task_add_btn",
                    )
                }
            }

            if (dayTasks.isEmpty()) {
                MutedText("No tasks scheduled for $selectedDate.")
            } else {
                dayTasks.forEach { t ->
                    val closed = isClosedTask(t)
                    val goalTitle = goals.firstOrNull { it.id == t.goalId }?.title
                    LifeosCard(
                        accentBorder = if (closed) c.accent else c.line,
                        stripeColor = if (closed) c.accent else c.info,
                        testTag = "cal_task_${t.id}",
                    ) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(t.title, style = MaterialTheme.typography.titleMedium, color = if (closed) c.muted else c.text)
                                MutedText(
                                    listOfNotNull(
                                        t.scheduledStartHour?.let { "${it.toString().padStart(2, '0')}:00" },
                                        goalTitle?.let { "Goal: $it" },
                                        t.estimatedMinutes?.let { "~${it}m" },
                                    ).joinToString(" · ").ifEmpty { "Scheduled task" },
                                )
                            }
                            if (!closed) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    SecondaryBtn(
                                        label = "+1d",
                                        onClick = {
                                            val nextDay = runCatching { LocalDate.parse(selectedDate).plusDays(1).toString() }.getOrElse { selectedDate }
                                            scope.launch {
                                                vm.updateTask(
                                                    task = t,
                                                    title = t.title,
                                                    priority = t.priority,
                                                    dueAt = nextDay,
                                                    isManualSchedule = true,
                                                )
                                                vm.showMessage("Moved \"${t.title}\" to $nextDay.")
                                            }
                                        },
                                        testTag = "cal_reschedule_${t.id}",
                                    )
                                    PrimaryBtn(
                                        label = "Done",
                                        onClick = { scope.launch { vm.completeTask(t) } },
                                        testTag = "cal_task_done_${t.id}",
                                    )
                                }
                            } else {
                                StatusPill("Done", "accent")
                            }
                        }
                    }
                }
            }

            SectionHeader("Habits", subtitle = "${doneHabitIds.size}/${dayHabits.size} checked in")
            if (dayHabits.isEmpty()) {
                EmptyState("No active habits on this date", "Create habits or adjust paused delays.", icon = Icons.Outlined.CalendarMonth)
            } else {
                dayHabits.forEach { h ->
                    val done = h.id in doneHabitIds
                    LifeosCard(stripeColor = if (done) c.accent else c.lineSubtle, testTag = "cal_habit_${h.id}") {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(h.title, style = MaterialTheme.typography.titleMedium, color = c.text)
                                MutedText((h.scheduledTime?.let { "Target $it · " } ?: "") + h.cadence)
                            }
                            when {
                                selectedDate == todayKey && !done -> {
                                    PrimaryBtn(
                                        label = "Check in",
                                        onClick = { scope.launch { vm.logHabitToday(h.id) } },
                                        testTag = "cal_habit_toggle_${h.id}",
                                    )
                                }
                                selectedDate == todayKey && done -> {
                                    SecondaryBtn(
                                        label = "Undo",
                                        onClick = { scope.launch { vm.undoHabitToday(h.id) } },
                                        testTag = "cal_habit_toggle_${h.id}",
                                    )
                                }
                                selectedDate < todayKey && !done -> {
                                    SecondaryBtn(
                                        label = "Recover",
                                        onClick = { scope.launch { vm.recoverHabitMissedDay(h.id, selectedDate) } },
                                        testTag = "cal_habit_toggle_${h.id}",
                                    )
                                }
                                else -> {
                                    StatusPill(if (done) "Logged" else "Pending", if (done) "accent" else "neutral")
                                }
                            }
                        }
                    }
                }
            }

            if (dayReminders.isNotEmpty()) {
                SectionHeader(title = "Reminders", subtitle = "${dayReminders.size} scheduled")
                dayReminders.forEach { r ->
                    LifeosCard(stripeColor = c.info) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(r.title, style = MaterialTheme.typography.titleMedium, color = c.text)
                            StatusPill(r.fireAt.substringAfter('T').take(5), "info")
                        }
                    }
                }
            }

            if (cloudEvents.isNotEmpty()) {
                SectionHeader(title = "Cloud Events", subtitle = "${cloudEvents.size} synced")
                cloudEvents.forEach { ev ->
                    val t = (ev["title"] as? JsonPrimitive)?.content ?: "Event"
                    val at = (ev["start"] as? JsonPrimitive)?.content ?: (ev["date"] as? JsonPrimitive)?.content ?: ""
                    LifeosCard(stripeColor = c.info) {
                        Text(t, style = MaterialTheme.typography.titleMedium, color = c.text)
                        if (at.isNotBlank()) MutedText(at)
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

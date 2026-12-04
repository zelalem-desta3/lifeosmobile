package com.example.lifeos.ui.screens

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
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckCircleOutline
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.lifeos.domain.integrations.EmailIntelligenceEngine
import com.example.lifeos.domain.isClosedTask
import com.example.lifeos.domain.isHabitDelayed
import com.example.lifeos.domain.meetings.MeetingIntelligenceEngine
import com.example.lifeos.domain.todayDateKey
import com.example.lifeos.timer.FocusTimerManager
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
import com.example.lifeos.ui.components.QuietBtn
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
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LocalCalendarScreen(
    vm: LifeosViewModel,
    onNavigate: (Route) -> Unit,
    onBack: () -> Unit,
) {
    val c = LocalLifeosColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val tasks by vm.tasks.collectAsStateWithLifecycle()
    val goals by vm.goals.collectAsStateWithLifecycle()
    val habits by vm.habits.collectAsStateWithLifecycle()
    val habitLogs by vm.habitLogs.collectAsStateWithLifecycle()
    val reminders by vm.reminders.collectAsStateWithLifecycle()
    val reflections by vm.dailyReflections.collectAsStateWithLifecycle()
    val sessionEmail by vm.sessionEmail.collectAsStateWithLifecycle()
    val timeBlocks by vm.timeBlocks.collectAsStateWithLifecycle()
    val externalEvents by vm.externalCalendarEvents.collectAsStateWithLifecycle()

    val todayKey = remember { todayDateKey() }
    var selectedDate by remember { mutableStateOf(todayKey) }
    var viewMode by remember { mutableStateOf("Day") } // Day | Week | Month
    var quickTaskTitle by remember { mutableStateOf("") }
    var cloudEvents by remember { mutableStateOf<List<JsonObject>>(emptyList()) }
    var loadingCloud by remember { mutableStateOf(false) }

    // Time Block Builder State
    var showBlockBuilder by remember { mutableStateOf(false) }
    var blockTitle by remember { mutableStateOf("") }
    var blockStartHour by remember { mutableIntStateOf(9) }
    var blockDuration by remember { mutableIntStateOf(90) }
    var blockLinkedTaskId by remember { mutableStateOf<String?>(null) }

    // Multi-timezone & external calendar write-back state
    var selectedZoneId by remember { mutableStateOf(MeetingIntelligenceEngine.supportedTimeZones.first()) }
    val connectedAccounts by vm.connectedAccounts.collectAsStateWithLifecycle()
    val calendarAccounts = remember(connectedAccounts) {
        connectedAccounts.filter { it.status == "CONNECTED" && it.provider.supportsCalendar }
    }
    var showExtWriter by remember { mutableStateOf(false) }
    var extTitle by remember { mutableStateOf("") }
    var extHour by remember { mutableIntStateOf(14) }
    var extConfirmChecked by remember { mutableStateOf(false) }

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
    val dayBlocks = remember(timeBlocks, selectedDate) {
        timeBlocks.filter { it.dateKey == selectedDate }.sortedBy { it.startHour }
    }
    val dayExternalEvents = remember(externalEvents, selectedDate) {
        externalEvents.filter { it.dateKey == selectedDate }.sortedBy { it.startMillis }
    }
    val dayConflicts = remember(selectedDate, tasks, timeBlocks, externalEvents) {
        EmailIntelligenceEngine.detectScheduleConflicts(selectedDate, tasks, timeBlocks, externalEvents)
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

    val plannedMinutes = remember(dayTasks, dayBlocks) {
        dayTasks.sumOf { it.estimatedMinutes ?: 25 } + dayBlocks.sumOf { it.durationMinutes }
    }
    val actualMinutes = remember(dayTasks, dayBlocks) {
        dayTasks.sumOf { it.actualMinutes ?: 0 } + dayBlocks.sumOf { it.actualMinutes ?: 0 }
    }

    Scaffold(
        containerColor = c.bg,
        topBar = {
            LifeosTopBar(
                title = "Calendar & Time Blocks",
                subtitle = if (selectedDate == todayKey) "Today · $selectedDate" else selectedDate,
                onBack = onBack,
            )
        },
    ) { padding ->
        LifeosScrollScreen(modifier = Modifier.fillMaxSize().padding(padding), maxContentWidth = 840.dp) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile("Tasks", "${dayTasks.size}", icon = Icons.Outlined.TaskAlt, accentColor = c.info, modifier = Modifier.weight(1f))
                MetricTile("Blocks", "${dayBlocks.size}", icon = Icons.Outlined.Timer, accentColor = c.accent, modifier = Modifier.weight(1f))
                MetricTile("Events", "${dayExternalEvents.size}", icon = Icons.Outlined.CalendarMonth, accentColor = c.warn, modifier = Modifier.weight(1f))
                MetricTile("Habits", "${doneHabitIds.size}/${dayHabits.size}", icon = Icons.Outlined.CheckCircleOutline, accentColor = c.accent, modifier = Modifier.weight(1f))
            }

            LifeosCard(accentBorder = c.accentDim, elevated = true) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Day", "Week", "Month").forEach { mode ->
                            FilterChipPill(
                                label = mode,
                                selected = viewMode == mode,
                                onClick = { viewMode = mode },
                                testTag = "cal_view_${mode.lowercase()}",
                            )
                        }
                    }
                    if (selectedDate == todayKey) StatusPill("Today", "accent")
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    weekDays.forEach { (iso, label) ->
                        val chipLabel = if (iso == todayKey) "Today · $label" else label
                        FilterChipPill(chipLabel, selectedDate == iso, { selectedDate = iso }, testTag = "cal_day_$iso")
                    }
                }
                DatePickerField(value = selectedDate, onChange = { selectedDate = it }, label = "Jump to any date")
                MutedText("Timezone view ($selectedZoneId) · Planned vs Actual on $selectedDate: ${plannedMinutes}m planned · ${actualMinutes}m logged")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    MeetingIntelligenceEngine.supportedTimeZones.forEach { tz ->
                        FilterChipPill(
                            label = tz.substringAfterLast('/'),
                            selected = selectedZoneId == tz,
                            onClick = { selectedZoneId = tz },
                            testTag = "cal_tz_${tz.substringAfterLast('/')}",
                        )
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PrimaryBtn(
                        label = if (showBlockBuilder) "Hide Block Builder" else "+ 90m Time Block",
                        icon = Icons.Outlined.Add,
                        onClick = { showBlockBuilder = !showBlockBuilder },
                        testTag = "cal_toggle_block_builder",
                    )
                    SecondaryBtn(
                        label = "Meetings & Notes",
                        icon = Icons.Outlined.CalendarMonth,
                        onClick = { onNavigate(Route.MeetingIntelligence) },
                        testTag = "cal_open_meetings_btn",
                    )
                    SecondaryBtn(
                        label = "External Calendars",
                        icon = Icons.Outlined.CloudSync,
                        onClick = { onNavigate(Route.IntegrationsCenter) },
                        testTag = "cal_open_integrations_btn",
                    )
                    if (calendarAccounts.isNotEmpty()) {
                        SecondaryBtn(
                            label = if (showExtWriter) "Close Sync Write" else "Write External Event",
                            onClick = { showExtWriter = !showExtWriter },
                            testTag = "cal_toggle_ext_writer",
                        )
                    }
                    if (sessionEmail.isNotBlank()) {
                        SecondaryBtn(
                            label = if (loadingCloud) "Syncing Cloud…" else "Pull Cloud Events",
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
            }

            if (showExtWriter && calendarAccounts.isNotEmpty()) {
                val targetAcc = calendarAccounts.first()
                LifeosCard(accentBorder = c.warn, stripeColor = c.warn, testTag = "cal_ext_writer_card") {
                    Eyebrow("CONFIRMATION-GATED CALENDAR WRITE-BACK (${targetAcc.provider.label})")
                    LifeosTextField(extTitle, { extTitle = it }, "Event title", placeholder = "Architecture Sync", testTag = "cal_ext_title_input")
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        androidx.compose.material3.Checkbox(
                            checked = extConfirmChecked,
                            onCheckedChange = { extConfirmChecked = it },
                            modifier = Modifier.testTag("cal_ext_confirm_checkbox"),
                        )
                        MutedText("Confirm pushing event on $selectedDate (${extHour.toString().padStart(2, '0')}:00 $selectedZoneId) to ${targetAcc.email}")
                    }
                    PrimaryBtn(
                        label = "Push to ${targetAcc.provider.label}",
                        enabled = extTitle.trim().isNotEmpty() && extConfirmChecked,
                        onClick = {
                            scope.launch {
                                val zone = runCatching { ZoneId.of(selectedZoneId) }.getOrElse { ZoneId.systemDefault() }
                                val d = runCatching { LocalDate.parse(selectedDate) }.getOrElse { LocalDate.now() }
                                val startMs = d.atTime(extHour, 0).atZone(zone).toInstant().toEpochMilli()
                                val endMs = startMs + 3_600_000L
                                vm.integrations.createExternalCalendarEventWithConfirmation(
                                    account = targetAcc,
                                    title = extTitle,
                                    startMillis = startMs,
                                    endMillis = endMs,
                                    timeZoneId = selectedZoneId,
                                    explicitUserConfirmation = extConfirmChecked,
                                ).onSuccess {
                                    vm.showMessage("Synced '${it.title}' to ${targetAcc.provider.label}.")
                                    extTitle = ""
                                    extConfirmChecked = false
                                    showExtWriter = false
                                }.onFailure { vm.showMessage(it.message ?: "Calendar write failed") }
                            }
                        },
                        testTag = "cal_ext_push_btn",
                    )
                }
            }

            if (showBlockBuilder) {
                LifeosCard(stripeColor = c.accent, testTag = "cal_block_builder_card") {
                    Eyebrow("SCHEDULE ULTRADIAN / TIME BLOCK")
                    LifeosTextField(
                        value = blockTitle,
                        onValueChange = { blockTitle = it },
                        label = "Block intention",
                        placeholder = "90m Deep Architecture Sprint",
                        testTag = "cal_timeblock_title",
                    )
                    MutedText("Start hour (${blockStartHour.toString().padStart(2, '0')}:00)")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(6, 7, 8, 9, 10, 11, 13, 14, 15, 16, 17, 19, 20).forEach { hr ->
                            FilterChipPill("${hr.toString().padStart(2, '0')}:00", blockStartHour == hr, { blockStartHour = hr })
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(30, 45, 60, 90, 120).forEach { dur ->
                            FilterChipPill(
                                label = if (dur == 90) "90m Ultradian" else "${dur}m",
                                selected = blockDuration == dur,
                                onClick = { blockDuration = dur },
                            )
                        }
                    }
                    val openTasks = remember(tasks) { tasks.filter { !isClosedTask(it) }.take(8) }
                    if (openTasks.isNotEmpty()) {
                        MutedText("Link open task (optional):")
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChipPill("None", blockLinkedTaskId == null, { blockLinkedTaskId = null })
                            openTasks.forEach { t ->
                                FilterChipPill(t.title.take(20), blockLinkedTaskId == t.id, {
                                    blockLinkedTaskId = t.id
                                    if (blockTitle.isBlank()) blockTitle = t.title
                                })
                            }
                        }
                    }
                    PrimaryBtn(
                        label = "Save ${blockDuration}m Time Block",
                        icon = Icons.Outlined.Timer,
                        onClick = {
                            scope.launch {
                                vm.saveTimeBlock(
                                    title = blockTitle,
                                    dateKey = selectedDate,
                                    startHour = blockStartHour,
                                    durationMinutes = blockDuration,
                                    linkedTaskId = blockLinkedTaskId,
                                    isUltradian90m = blockDuration == 90,
                                )
                                blockTitle = ""
                                blockLinkedTaskId = null
                                showBlockBuilder = false
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "cal_timeblock_add_btn",
                    )
                }
            }

            if (viewMode == "Week") {
                SectionHeader("7-Day Schedule Overview", subtitle = "Tap any day to inspect full agenda")
                val anchor = runCatching { LocalDate.parse(selectedDate) }.getOrElse { LocalDate.now() }
                (0..6).forEach { off ->
                    val d = anchor.plusDays(off.toLong()).toString()
                    val tCount = tasks.count { it.dueAt?.take(10) == d && !isClosedTask(it) }
                    val bCount = timeBlocks.count { it.dateKey == d }
                    val eCount = externalEvents.count { it.dateKey == d }
                    LifeosCard(
                        onClick = { selectedDate = d; viewMode = "Day" },
                        stripeColor = if (d == selectedDate) c.accent else c.lineSubtle,
                    ) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column {
                                Text(d, style = MaterialTheme.typography.titleSmall, color = c.text)
                                MutedText("$tCount open tasks · $bCount time blocks · $eCount external events")
                            }
                            StatusPill(if (d == todayKey) "Today" else "Open", if (d == todayKey) "accent" else "info")
                        }
                    }
                }
            } else if (viewMode == "Month") {
                val ym = runCatching { YearMonth.from(LocalDate.parse(selectedDate)) }.getOrElse { YearMonth.now() }
                SectionHeader("Month Overview · ${ym.month} ${ym.year}", subtitle = "Dates with scheduled activity")
                LifeosCard {
                    val activeDates = (1..ym.lengthOfMonth()).map { day ->
                        ym.atDay(day).toString()
                    }
                    activeDates.chunked(4).forEach { rowDates ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            rowDates.forEach { dIso ->
                                val count = tasks.count { it.dueAt?.take(10) == dIso } +
                                    timeBlocks.count { it.dateKey == dIso } +
                                    externalEvents.count { it.dateKey == dIso }
                                FilterChipPill(
                                    label = "${dIso.takeLast(2)}${if (count > 0) " ($count)" else ""}",
                                    selected = dIso == selectedDate,
                                    onClick = { selectedDate = dIso; viewMode = "Day" },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            repeat(4 - rowDates.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }

            if (dayConflicts.isNotEmpty()) {
                LifeosCard(accentBorder = c.warn, stripeColor = c.warn, testTag = "cal_conflicts_card") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.WarningAmber, contentDescription = "Schedule conflict", tint = c.warn)
                        Eyebrow("SCHEDULE CONFLICT ALERTS (${dayConflicts.size})", color = c.warn)
                    }
                    dayConflicts.forEach { cf ->
                        MutedText("• ${cf.hourWindow} overlap: ${cf.itemA} ↔ ${cf.itemB}")
                    }
                }
            }

            if (dayBlocks.isNotEmpty()) {
                SectionHeader("Time Blocks & 90m Ultradian Sprints", subtitle = "${dayBlocks.size} block(s)")
                dayBlocks.forEach { block ->
                    LifeosCard(
                        stripeColor = if (block.completed) c.accent else if (block.isUltradian90m) c.accent else c.info,
                        testTag = "cal_block_${block.id}",
                    ) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(block.title, style = MaterialTheme.typography.titleMedium, color = c.text)
                                MutedText("${block.startHour.toString().padStart(2, '0')}:00 · ${block.durationMinutes}m${if (block.isUltradian90m) " · Ultradian 90m" else ""}")
                            }
                            if (block.completed) {
                                StatusPill("Done (${block.actualMinutes ?: block.durationMinutes}m)", "accent")
                            } else {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    SecondaryBtn("Focus", icon = Icons.Outlined.Timer, onClick = {
                                        FocusTimerManager.setDurationMinutes(context, block.durationMinutes)
                                        FocusTimerManager.updateMeta(context, block.title, "", block.linkedGoalId)
                                        onNavigate(Route.FocusTimer)
                                    })
                                    PrimaryBtn("Log", onClick = { scope.launch { vm.completeTimeBlock(block, block.durationMinutes) } })
                                    IconButton(onClick = { scope.launch { vm.deleteTimeBlock(block.id) } }) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete block", tint = c.muted)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (dayExternalEvents.isNotEmpty()) {
                SectionHeader("External Calendar Events", subtitle = "${dayExternalEvents.size} synced")
                dayExternalEvents.forEach { ev ->
                    val timeLabel = remember(ev.startMillis, selectedZoneId) {
                        MeetingIntelligenceEngine.formatInstantInZone(ev.startMillis, selectedZoneId)
                    }
                    LifeosCard(stripeColor = c.info, testTag = "cal_ext_event_${ev.id}") {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(ev.title, style = MaterialTheme.typography.titleSmall, color = c.text)
                                MutedText("${ev.provider.label} · $timeLabel${if (ev.location.isNotBlank()) " · ${ev.location}" else ""}")
                            }
                            StatusPill(timeLabel.substringAfter(' '), "info")
                        }
                    }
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

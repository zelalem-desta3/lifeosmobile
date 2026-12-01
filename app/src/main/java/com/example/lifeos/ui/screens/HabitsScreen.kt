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
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.PauseCircle
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.lifeos.domain.FIVE_MINUTE_ACTION_SECONDS
import com.example.lifeos.domain.FIVE_SECOND_START_COUNTDOWN_SECONDS
import com.example.lifeos.domain.Habit
import com.example.lifeos.domain.WEEKDAY_NAMES
import com.example.lifeos.domain.diagnoseHabits
import com.example.lifeos.domain.habitConsistencyPercent
import com.example.lifeos.domain.habitHeatmap
import com.example.lifeos.domain.habitJourneyProgress
import com.example.lifeos.domain.habitStreaks
import com.example.lifeos.domain.isHabitDelayed
import com.example.lifeos.domain.isHabitDueOnDate
import com.example.lifeos.domain.isValidHabitTitle
import com.example.lifeos.domain.missedDatesForHabit
import com.example.lifeos.domain.resolveHabitEntryValue
import com.example.lifeos.domain.todayDateKey
import com.example.lifeos.ui.components.DangerBtn
import com.example.lifeos.ui.components.EmptyState
import com.example.lifeos.ui.components.Eyebrow
import com.example.lifeos.ui.components.FilterChipPill
import com.example.lifeos.ui.components.HabitHeatmap
import com.example.lifeos.ui.components.LifeosCard
import com.example.lifeos.ui.components.LifeosScrollScreen
import com.example.lifeos.ui.components.LifeosTextField
import com.example.lifeos.ui.components.LifeosTopBar
import com.example.lifeos.ui.components.MetricTile
import com.example.lifeos.ui.components.MutedText
import com.example.lifeos.ui.components.PrimaryBtn
import com.example.lifeos.ui.components.ProgressBar
import com.example.lifeos.ui.components.QuietBtn
import com.example.lifeos.ui.components.SecondaryBtn
import com.example.lifeos.ui.components.StatusPill
import com.example.lifeos.ui.theme.JetBrainsMonoFamily
import com.example.lifeos.ui.theme.LocalLifeosColors
import com.example.lifeos.ui.theme.tabular
import com.example.lifeos.ui.viewmodel.LifeosViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun HabitsScreen(
    vm: LifeosViewModel,
    onBack: () -> Unit,
) {
    val c = LocalLifeosColors.current
    val scope = rememberCoroutineScope()
    val habits by vm.habits.collectAsStateWithLifecycle()
    val logs by vm.habitLogs.collectAsStateWithLifecycle()

    var showForm by remember { mutableStateOf(false) }
    var editingHabit by remember { mutableStateOf<Habit?>(null) }
    var title by remember { mutableStateOf("") }
    var why by remember { mutableStateOf("") }
    var minAction by remember { mutableStateOf("") }
    var scheduledTime by remember { mutableStateOf("") }
    var cadence by remember { mutableStateOf("daily") }
    var recurrenceDays by remember { mutableStateOf<List<Int>>(emptyList()) }
    var intervalDays by remember { mutableIntStateOf(2) }
    var preferredWindow by remember { mutableStateOf("any") }
    var dependsOnHabitId by remember { mutableStateOf<String?>(null) }
    var journeyDays by remember { mutableIntStateOf(21) }
    var method by remember { mutableStateOf("checkbox") }
    var targetStr by remember { mutableStateOf("") }
    var showArchived by remember { mutableStateOf(false) }
    var formError by remember { mutableStateOf<String?>(null) }

    var delayingHabit by remember { mutableStateOf<Habit?>(null) }
    var historyHabit by remember { mutableStateOf<Habit?>(null) }
    var fiveSecHabitId by remember { mutableStateOf<String?>(null) }
    var fiveSecLeft by remember { mutableIntStateOf(0) }
    var fiveMinHabitId by remember { mutableStateOf<String?>(null) }
    var fiveMinLeft by remember { mutableIntStateOf(0) }

    LaunchedEffect(fiveSecHabitId, fiveSecLeft) {
        if (fiveSecHabitId != null && fiveSecLeft > 0) {
            delay(1000L)
            fiveSecLeft -= 1
            if (fiveSecLeft == 0) {
                fiveMinHabitId = fiveSecHabitId
                fiveMinLeft = FIVE_MINUTE_ACTION_SECONDS
                fiveSecHabitId = null
            }
        }
    }

    LaunchedEffect(fiveMinHabitId, fiveMinLeft) {
        if (fiveMinHabitId != null && fiveMinLeft > 0) {
            delay(1000L)
            fiveMinLeft -= 1
            if (fiveMinLeft == 0) {
                val hid = fiveMinHabitId
                fiveMinHabitId = null
                if (hid != null) {
                    vm.logHabitToday(hid, 5.0, "Completed 5-minute action rule")
                    vm.showMessage("5-minute rule finished and logged!")
                }
            }
        }
    }

    fun openForm(h: Habit? = null) {
        editingHabit = h
        title = h?.title ?: ""
        why = h?.why ?: ""
        minAction = h?.minimumAction ?: ""
        scheduledTime = h?.scheduledTime ?: ""
        cadence = h?.cadence ?: "daily"
        recurrenceDays = h?.recurrenceDays ?: emptyList()
        intervalDays = h?.intervalDays ?: 2
        preferredWindow = h?.preferredWindow ?: "any"
        dependsOnHabitId = h?.dependsOnHabitId
        journeyDays = h?.journeyDays ?: 21
        method = h?.measurementMethod ?: "checkbox"
        targetStr = h?.target?.toString() ?: ""
        formError = null
        showForm = true
    }

    val today = remember { todayDateKey() }
    val now = remember { System.currentTimeMillis() }
    var entryValueDraft by remember { mutableStateOf("") }
    val diagnostics = remember(habits, logs, now) { diagnoseHabits(habits, logs, now) }
    val activeHabits = remember(habits) { habits.filter { it.active } }
    val doneTodayCount = remember(activeHabits, logs, today) {
        activeHabits.count { h -> logs.any { it.habitId == h.id && it.dateKey == today } }
    }
    val globalStreaks = remember(logs, now) { habitStreaks(logs, now) }
    val heatmap = remember(logs, activeHabits, now) {
        habitHeatmap(logs, activeHabits.size.coerceAtLeast(1), 14, now)
    }

    Scaffold(
        containerColor = c.bg,
        topBar = {
            LifeosTopBar(
                title = "Habits",
                subtitle = "${doneTodayCount}/${activeHabits.size} completed today",
                onBack = onBack,
                actions = {
                    IconButton(onClick = { openForm(null) }, modifier = Modifier.testTag("habit_add_icon")) {
                        Icon(Icons.Outlined.Add, contentDescription = "Create habit", tint = c.accent)
                    }
                },
            )
        },
    ) { padding ->
        LifeosScrollScreen(modifier = Modifier.fillMaxSize().padding(padding), maxContentWidth = 840.dp) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile("Active", "${activeHabits.size}", icon = Icons.Outlined.Repeat, accentColor = c.info, modifier = Modifier.weight(1f))
                MetricTile("Done Today", "$doneTodayCount/${activeHabits.size}", icon = Icons.Outlined.CheckCircle, accentColor = c.accent, modifier = Modifier.weight(1f))
                MetricTile("Best Streak", "${globalStreaks.longest}d", deltaText = "Now ${globalStreaks.current}d", deltaPositive = globalStreaks.current > 0, icon = Icons.Outlined.LocalFireDepartment, accentColor = c.warn, modifier = Modifier.weight(1f))
            }

            if (habits.isNotEmpty()) {
                LifeosCard(testTag = "habits_summary_heatmap") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Eyebrow("14-WEEK CONSISTENCY HEATMAP")
                        StatusPill("${globalStreaks.current}d streak", if (globalStreaks.current > 0) "accent" else "neutral")
                    }
                    HabitHeatmap(grid = heatmap)
                }
            }

            if (fiveSecHabitId != null || fiveMinHabitId != null) {
                val activeId = fiveSecHabitId ?: fiveMinHabitId
                val activeHabit = habits.firstOrNull { it.id == activeId }
                LifeosCard(accentBorder = c.accent, backgroundColor = c.focusBg, stripeColor = c.accent) {
                    Eyebrow(if (fiveSecHabitId != null) "5-SECOND START RULE" else "5-MINUTE ACTION SPRINT")
                    Text(activeHabit?.title ?: "Habit", style = MaterialTheme.typography.titleLarge, color = c.text)
                    val display = if (fiveSecHabitId != null) {
                        "Launch in ${fiveSecLeft}s — move now before hesitation kicks in"
                    } else {
                        val m = (fiveMinLeft / 60).toString().padStart(2, '0')
                        val s = (fiveMinLeft % 60).toString().padStart(2, '0')
                        "$m:$s remaining"
                    }
                    Text(display, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, fontSize = 24.sp, color = c.accent)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PrimaryBtn(
                            label = "Complete now",
                            icon = Icons.Outlined.CheckCircle,
                            onClick = {
                                val hid = activeId ?: return@PrimaryBtn
                                fiveSecHabitId = null; fiveMinHabitId = null
                                scope.launch { vm.logHabitToday(hid, 5.0, "5-minute rule"); vm.showMessage("Habit checked in!") }
                            },
                            testTag = "habit_rule_complete_btn",
                        )
                        SecondaryBtn("Cancel", { fiveSecHabitId = null; fiveMinHabitId = null }, testTag = "habit_rule_cancel_btn")
                    }
                }
            }

            if (showForm) {
                LifeosCard(accentBorder = c.accentDim) {
                    Eyebrow(if (editingHabit == null) "NEW HABIT JOURNEY" else "EDIT HABIT")
                    LifeosTextField(title, { title = it; formError = null }, "Habit title *", placeholder = "e.g. Morning mobility 10 min", testTag = "habit_title_input")
                    LifeosTextField(minAction, { minAction = it }, "Minimum 2-minute version", placeholder = "Smallest fallback on hard days", testTag = "habit_min_input")
                    LifeosTextField(why, { why = it }, "Identity / Why", placeholder = "Who does this build?", testTag = "habit_why_input")
                    LifeosTextField(scheduledTime, { scheduledTime = it }, "Target hour (HH:MM, optional for Early Win)", placeholder = "e.g. 08:30", testTag = "habit_time_input")

                    Text("Journey commitment", style = MaterialTheme.typography.labelMedium, color = c.sub)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(21, 42, 63).forEach { days ->
                            FilterChipPill("$days days", journeyDays == days, { journeyDays = days }, testTag = "habit_days_$days")
                        }
                    }

                    Text("Cadence & Preferred Window", style = MaterialTheme.typography.labelMedium, color = c.sub)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("daily", "weekly", "custom").forEach { cad ->
                            FilterChipPill(cad.replaceFirstChar { it.uppercase() }, cadence == cad, { cadence = cad }, testTag = "habit_cad_$cad")
                        }
                        listOf("any", "morning", "afternoon", "evening").forEach { win ->
                            FilterChipPill(win.replaceFirstChar { it.uppercase() }, preferredWindow == win, { preferredWindow = win }, testTag = "habit_win_$win")
                        }
                    }

                    if (cadence == "custom") {
                        Text("Custom days (pick weekdays or use interval)", style = MaterialTheme.typography.labelMedium, color = c.sub)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            WEEKDAY_NAMES.forEachIndexed { idx, name ->
                                val isoDay = idx + 1
                                val selected = isoDay in recurrenceDays
                                FilterChipPill(name, selected, {
                                    recurrenceDays = if (selected) recurrenceDays - isoDay else (recurrenceDays + isoDay).sorted()
                                }, testTag = "habit_day_$isoDay")
                            }
                        }
                        if (recurrenceDays.isEmpty()) {
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(2, 3, 4, 5, 7).forEach { n ->
                                    FilterChipPill("Every ${n}d", intervalDays == n, { intervalDays = n })
                                }
                            }
                        }
                    }

                    Text("Measurement", style = MaterialTheme.typography.labelMedium, color = c.sub)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("checkbox", "count", "minutes").forEach { m ->
                            FilterChipPill(m.replaceFirstChar { it.uppercase() }, method == m, { method = m }, testTag = "habit_method_$m")
                        }
                    }

                    val otherHabits = habits.filter { it.active && it.id != editingHabit?.id }
                    if (otherHabits.isNotEmpty()) {
                        Text("Anchor after habit (optional dependency)", style = MaterialTheme.typography.labelMedium, color = c.sub)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChipPill("None", dependsOnHabitId == null, { dependsOnHabitId = null })
                            otherHabits.take(6).forEach { oh ->
                                FilterChipPill(oh.title.take(18), dependsOnHabitId == oh.id, { dependsOnHabitId = oh.id })
                            }
                        }
                    }

                    if (method != "checkbox") {
                        LifeosTextField(targetStr, { targetStr = it }, "Daily target ($method)", keyboardType = KeyboardType.Decimal, testTag = "habit_target_input")
                    }
                    if (formError != null) Text(formError!!, color = c.badText, style = MaterialTheme.typography.bodyMedium)

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PrimaryBtn(
                            label = "Save habit",
                            onClick = {
                                if (!isValidHabitTitle(title)) {
                                    formError = "Title must be 2–120 characters."
                                    return@PrimaryBtn
                                }
                                val target = targetStr.trim().toDoubleOrNull()
                                scope.launch {
                                    val editing = editingHabit
                                    if (editing == null) {
                                        vm.createHabit(
                                            title, why, minAction, cadence, journeyDays, method, target, scheduledTime,
                                            recurrenceDays = recurrenceDays, intervalDays = intervalDays,
                                            dependsOnHabitId = dependsOnHabitId, preferredWindow = preferredWindow,
                                        )
                                    } else {
                                        vm.updateHabit(
                                            editing.copy(
                                                title = title.trim(),
                                                why = why.trim().takeIf { it.isNotEmpty() },
                                                minimumAction = minAction.trim().takeIf { it.isNotEmpty() },
                                                scheduledTime = scheduledTime.trim().takeIf { it.isNotEmpty() },
                                                cadence = cadence,
                                                journeyDays = journeyDays,
                                                measurementMethod = method,
                                                target = target,
                                                recurrenceDays = recurrenceDays,
                                                intervalDays = intervalDays,
                                                dependsOnHabitId = dependsOnHabitId,
                                                preferredWindow = preferredWindow,
                                            ),
                                        )
                                    }
                                    showForm = false
                                    editingHabit = null
                                }
                            },
                            modifier = Modifier.weight(1f),
                            testTag = "habit_save_btn",
                        )
                        SecondaryBtn("Cancel", { showForm = false; editingHabit = null }, testTag = "habit_cancel_btn")
                    }
                }
            }

            if (diagnostics.any { it.status != "strong" }) {
                LifeosCard(accentBorder = c.warn) {
                    Eyebrow("HABIT DIAGNOSTICS")
                    diagnostics.filter { it.status != "strong" }.take(3).forEach { d ->
                        Text("${d.title} (${d.consistencyPct}% · ${d.status})", style = MaterialTheme.typography.titleSmall, color = c.text)
                        MutedText(d.recommendation)
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChipPill("Active (${habits.count { it.active }})", !showArchived, { showArchived = false }, testTag = "habits_tab_active")
                FilterChipPill("Archived (${habits.count { !it.active }})", showArchived, { showArchived = true }, testTag = "habits_tab_archived")
            }

            val visible = remember(habits, showArchived) { habits.filter { it.active != showArchived } }
            if (visible.isEmpty()) {
                EmptyState(
                    title = if (showArchived) "No archived habits" else "No active habits yet",
                    hint = if (showArchived) "Paused or completed habits show up here." else "Start a 21, 42, or 63-day habit journey with custom recurrence & recovery.",
                    icon = Icons.Outlined.Repeat,
                    actionLabel = if (showArchived) null else "Create habit",
                    onAction = if (showArchived) null else { { openForm(null) } },
                )
            } else {
                visible.forEach { habit ->
                    val doneToday = logs.firstOrNull { it.habitId == habit.id && it.dateKey == today }
                    val delayed = isHabitDelayed(habit, today)
                    val dueToday = isHabitDueOnDate(habit)
                    val consistency = habitConsistencyPercent(habit, logs, 14)
                    val missedDates = missedDatesForHabit(habit, logs, 4)
                    val journey = habitJourneyProgress(habit.startedAt, habit.journeyDays)
                    val streak = habitStreaks(logs, now, habit.id)
                    val anchorTitle = habit.dependsOnHabitId?.let { aid -> habits.firstOrNull { it.id == aid }?.title }

                    LifeosCard(
                        accentBorder = when {
                            doneToday != null -> c.accent
                            delayed -> c.warn
                            else -> c.line
                        },
                        stripeColor = when {
                            doneToday != null -> c.accent
                            delayed -> c.warn
                            else -> c.info
                        },
                        testTag = "habit_card_${habit.id}",
                    ) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(habit.title, style = MaterialTheme.typography.titleMedium, color = c.text)
                                Text(
                                    text = "Day ${journey.day}/${journey.journeyDays} · Streak ${streak.current}d · 14d $consistency%" +
                                        (habit.scheduledTime?.let { " · $it" } ?: ""),
                                    style = MaterialTheme.typography.bodySmall.tabular(),
                                    color = c.muted,
                                )
                            }
                            when {
                                doneToday != null && doneToday.timingStatus == "early" -> StatusPill("⚡ Early Win", "accent")
                                doneToday != null -> StatusPill("Done today", "accent")
                                delayed -> StatusPill("Delayed", "warn")
                                !dueToday -> StatusPill("Rest day", "neutral")
                                else -> StatusPill(habit.cadence, "info")
                            }
                        }
                        ProgressBar(fraction = journey.percent / 100f)

                        if (anchorTitle != null) MutedText("Anchored after: $anchorTitle")
                        if (delayed) Text("Paused until ${habit.pausedUntilDate}" + (habit.delayReason?.let { " ($it)" } ?: ""), style = MaterialTheme.typography.bodyMedium, color = c.warn)
                        if (!habit.minimumAction.isNullOrBlank()) MutedText("2-min floor: ${habit.minimumAction}")

                        if (habit.active && missedDates.isNotEmpty()) {
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                missedDates.take(2).forEach { missedKey ->
                                    QuietBtn(
                                        label = "Recover $missedKey",
                                        onClick = { scope.launch { vm.recoverHabitMissedDay(habit.id, missedKey) } },
                                        testTag = "habit_recover_${habit.id}_$missedKey",
                                    )
                                }
                            }
                        }

                        if (habit.active && habit.measurementMethod != "checkbox" && doneToday == null) {
                            LifeosTextField(entryValueDraft, { entryValueDraft = it }, "Log ${habit.measurementMethod}", placeholder = habit.target?.toString() ?: "1", keyboardType = KeyboardType.Decimal, testTag = "habit_val_${habit.id}")
                        }

                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (habit.active) {
                                if (doneToday == null) {
                                    PrimaryBtn("Check in", icon = Icons.Outlined.CheckCircle, onClick = {
                                        val v = resolveHabitEntryValue(habit.measurementMethod, entryValueDraft.ifBlank { "1" }) ?: 1.0
                                        scope.launch { vm.logHabitToday(habit.id, v); entryValueDraft = "" }
                                    }, testTag = "habit_checkin_${habit.id}")
                                    SecondaryBtn("Done Early ⚡", onClick = {
                                        val v = resolveHabitEntryValue(habit.measurementMethod, entryValueDraft.ifBlank { "1" }) ?: 1.0
                                        scope.launch { vm.logHabitToday(habit.id, v, "Accomplished early", true); entryValueDraft = "" }
                                    }, testTag = "habit_early_${habit.id}")
                                    if (delayed) SecondaryBtn("Resume Plan", icon = Icons.Outlined.PlayArrow, onClick = { scope.launch { vm.clearHabitDelay(habit) } }, testTag = "habit_resume_${habit.id}")
                                    else SecondaryBtn("Delay Plan", icon = Icons.Outlined.PauseCircle, onClick = { delayingHabit = habit }, testTag = "habit_delay_${habit.id}")
                                    SecondaryBtn("5s Start", icon = Icons.Outlined.Bolt, onClick = { fiveMinHabitId = null; fiveSecHabitId = habit.id; fiveSecLeft = FIVE_SECOND_START_COUNTDOWN_SECONDS }, testTag = "habit_5sec_${habit.id}")
                                    SecondaryBtn("5m Rule", icon = Icons.Outlined.Timer, onClick = { fiveSecHabitId = null; fiveMinHabitId = habit.id; fiveMinLeft = FIVE_MINUTE_ACTION_SECONDS }, testTag = "habit_5min_${habit.id}")
                                } else {
                                    SecondaryBtn("Undo today", onClick = { scope.launch { vm.undoHabitToday(habit.id) } }, testTag = "habit_undo_${habit.id}")
                                }
                            }
                            QuietBtn("History", icon = Icons.Outlined.History, onClick = { historyHabit = habit }, testTag = "habit_history_${habit.id}")
                            QuietBtn("Edit", { openForm(habit) }, testTag = "habit_edit_${habit.id}")
                            QuietBtn(if (habit.active) "Archive" else "Restore", { scope.launch { vm.setHabitActive(habit, !habit.active) } }, testTag = "habit_archive_${habit.id}")
                            DangerBtn("Delete", { scope.launch { vm.deleteHabit(habit.id) } }, testTag = "habit_delete_${habit.id}")
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    delayingHabit?.let { targetHabit ->
        HabitDelayDialog(
            habit = targetHabit,
            onConfirm = { until, reason ->
                scope.launch { vm.delayHabit(targetHabit, until, reason); vm.showMessage("Habit paused until $until.") }
                delayingHabit = null
            },
            onDismiss = { delayingHabit = null },
        )
    }

    historyHabit?.let { targetHabit ->
        HabitHistoryDialog(habit = targetHabit, logs = logs, onDismiss = { historyHabit = null })
    }
}


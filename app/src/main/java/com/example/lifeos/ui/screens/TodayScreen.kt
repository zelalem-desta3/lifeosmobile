package com.example.lifeos.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Celebration
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.lifeos.R
import com.example.lifeos.domain.DailyReflection
import com.example.lifeos.domain.LifeXFeatureFlag
import com.example.lifeos.domain.TodayWidgetId
import com.example.lifeos.domain.computeDailyVictoryScore
import com.example.lifeos.domain.dateKeyFromMillis
import com.example.lifeos.domain.isHabitDelayed
import com.example.lifeos.domain.isOverdue
import com.example.lifeos.domain.nextBestAction
import com.example.lifeos.domain.outcomePercent
import com.example.lifeos.domain.todayDateKey
import com.example.lifeos.timer.FocusTimerManager
import com.example.lifeos.ui.components.EmptyState
import com.example.lifeos.ui.components.Eyebrow
import com.example.lifeos.ui.components.FilterChipPill
import com.example.lifeos.ui.components.LifeosCard
import com.example.lifeos.ui.components.LifeosScrollScreen
import com.example.lifeos.ui.components.LifeosTextField
import com.example.lifeos.ui.components.MutedText
import com.example.lifeos.ui.components.PrimaryBtn
import com.example.lifeos.ui.components.ProgressBar
import com.example.lifeos.ui.components.QuietBtn
import com.example.lifeos.ui.components.RadialScoreGauge
import com.example.lifeos.ui.components.SecondaryBtn
import com.example.lifeos.ui.components.SectionHeader
import com.example.lifeos.ui.components.StatusPill
import com.example.lifeos.ui.navigation.Route
import com.example.lifeos.ui.theme.LocalLifeosColors
import com.example.lifeos.ui.theme.tabular
import com.example.lifeos.ui.viewmodel.LifeosViewModel
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.UUID

@Composable
fun TodayScreen(
    vm: LifeosViewModel,
    onNavigate: (Route) -> Unit,
) {
    val c = LocalLifeosColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val goals by vm.goals.collectAsStateWithLifecycle()
    val tasks by vm.tasks.collectAsStateWithLifecycle()
    val habits by vm.habits.collectAsStateWithLifecycle()
    val habitLogs by vm.habitLogs.collectAsStateWithLifecycle()
    val focusSessions by vm.focusSessions.collectAsStateWithLifecycle()
    val reflections by vm.dailyReflections.collectAsStateWithLifecycle()
    val reminders by vm.reminders.collectAsStateWithLifecycle()
    val aiProposals by vm.aiProposals.collectAsStateWithLifecycle()
    val todayLayout by vm.todayLayout.collectAsStateWithLifecycle()
    val featureFlags by vm.featureFlagsX.collectAsStateWithLifecycle()
    val timerState by FocusTimerManager.state.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) { FocusTimerManager.syncFromDisk(context) }

    val now = remember { System.currentTimeMillis() }
    val todayKey = remember { todayDateKey() }
    val dateHeader = remember { LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, MMM d")) }
    val hour = remember { LocalTime.now().hour }
    val greeting = remember(hour) {
        when {
            hour < 12 -> "Good morning"
            hour < 17 -> "Good afternoon"
            else -> "Good evening"
        }
    }

    val activeGoals = remember(goals) { goals.filter { it.status == "active" } }
    val openTasksCount = remember(tasks) { tasks.count { it.status == "not_started" || it.status == "in_progress" } }
    val overdueCount = remember(tasks, now) { tasks.count { (it.status == "not_started" || it.status == "in_progress") && isOverdue(it, now) } }
    val pendingProposalsCount = remember(aiProposals) { aiProposals.count { it.status == "pending" } }
    val activeHabits = remember(habits) { habits.filter { it.active } }
    val logsToday = remember(habitLogs, todayKey) { habitLogs.filter { it.dateKey == todayKey } }
    val loggedTodayIds = remember(logsToday) { logsToday.map { it.habitId }.toSet() }
    val earlyWinsToday = remember(logsToday) { logsToday.count { it.timingStatus == "early" } }
    val tasksDoneToday = remember(tasks, todayKey) {
        tasks.count { it.status == "completed" && it.completedAt != null && dateKeyFromMillis(it.completedAt) == todayKey }
    }
    val focusMinsToday = remember(focusSessions, todayKey) {
        focusSessions.filter { (it.fields["date"]?.take(10) ?: dateKeyFromMillis(it.createdAt)) == todayKey }
            .sumOf { it.fields["minutes"]?.toIntOrNull() ?: 25 }
    }
    val dueHabitsCount = remember(activeHabits, todayKey) {
        activeHabits.count { !isHabitDelayed(it, todayKey) }
    }
    val victory = remember(tasksDoneToday, loggedTodayIds, dueHabitsCount, earlyWinsToday, focusMinsToday) {
        computeDailyVictoryScore(
            tasksDoneToday = tasksDoneToday,
            habitsDoneToday = loggedTodayIds.size,
            activeHabitsDueToday = dueHabitsCount,
            earlyHabitWins = earlyWinsToday,
            focusMinutesToday = focusMinsToday,
        )
    }

    val intelligenceReport = remember(goals, tasks, habits, habitLogs, focusSessions, reflections) {
        vm.computeIntelligenceReport(now)
    }
    val nextTask = remember(tasks) { nextBestAction(tasks) }
    LaunchedEffect(tasksDoneToday, loggedTodayIds.size, nextTask?.id) {
        vm.syncHomeWidgetSnapshot()
    }
    var quickTaskTitle by remember { mutableStateOf("") }
    var showCustomize by remember { mutableStateOf(false) }

    val existingTodayReflection = remember(reflections, todayKey) {
        reflections.firstOrNull { it.dateKey == todayKey }
    }
    val defaultPeriod = remember(hour) { if (hour >= 17) "night" else "morning" }
    var reflectionOpen by remember { mutableStateOf(false) }
    var reflectionPeriod by remember(existingTodayReflection?.id) {
        mutableStateOf(existingTodayReflection?.period ?: defaultPeriod)
    }
    var winsInput by remember(existingTodayReflection?.id) { mutableStateOf(existingTodayReflection?.winsSummary ?: "") }
    var gratitudeInput by remember(existingTodayReflection?.id) { mutableStateOf(existingTodayReflection?.gratitude ?: "") }
    var tomorrowTopInput by remember(existingTodayReflection?.id) { mutableStateOf(existingTodayReflection?.tomorrowTopOne ?: "") }

    val visibleWidgets = remember(todayLayout) { todayLayout.visibleOrderedWidgets() }

    LifeosScrollScreen(maxContentWidth = 840.dp) {
        // Executive Horizon Hero Banner with Customize & Search controls
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(156.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(c.surface),
        ) {
            Image(
                painter = painterResource(R.drawable.img_lifeos_horizon_1796045152358),
                contentDescription = "LIFEOS Horizon",
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Black.copy(alpha = 0.28f), Color.Black.copy(alpha = 0.82f)),
                        ),
                    ),
            )
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Surface(
                    color = Color.Black.copy(alpha = 0.42f),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    IconButton(
                        onClick = { onNavigate(Route.SecondBrainSearch) },
                        modifier = Modifier.size(48.dp).testTag("today_search_btn"),
                    ) {
                        Icon(Icons.Outlined.Search, contentDescription = "Global Search", tint = Color.White)
                    }
                }
                Surface(
                    color = Color.Black.copy(alpha = 0.42f),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    IconButton(
                        onClick = { showCustomize = !showCustomize },
                        modifier = Modifier.size(48.dp).testTag("today_customize_btn"),
                    ) {
                        Icon(Icons.Outlined.Tune, contentDescription = "Customize Today Widgets", tint = c.accent)
                    }
                }
            }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Eyebrow(text = "$dateHeader · LIFEOS", color = c.accent)
                Text(
                    text = "$greeting. Calm clarity, one step.",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                )
                Text(
                    text = "${activeGoals.size} active goals · ${(dueHabitsCount - loggedTodayIds.intersect(activeHabits.map { it.id }.toSet()).size).coerceAtLeast(0)} habits left · ${focusMinsToday}m focus",
                    style = MaterialTheme.typography.bodyMedium.tabular(),
                    color = Color.White.copy(alpha = 0.88f),
                )
            }
        }

        if (showCustomize) {
            TodayCustomizePanel(
                layoutConfig = todayLayout,
                onToggleWidget = { vm.toggleTodayWidget(it) },
                onMoveWidget = { id, up -> vm.moveTodayWidget(id, up) },
                onReset = { vm.resetTodayLayout() },
                onDone = { showCustomize = false },
            )
        }

        // Bento KPI Strip
        TodayBentoMetricsRow(
            tasksDoneToday = tasksDoneToday,
            openTasksCount = openTasksCount,
            habitsDoneToday = loggedTodayIds.size,
            dueHabitsCount = dueHabitsCount,
            focusMinutesToday = focusMinsToday,
            activeGoalsCount = activeGoals.size,
            onNavigate = onNavigate,
        )

        for (widgetId in visibleWidgets) {
            when (widgetId) {
                TodayWidgetId.HERO_SCORE -> {
                    LifeosCard(accentBorder = c.accentDim, elevated = true) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadialScoreGauge(
                                percent = victory.scorePercent,
                                label = victory.gradeLabel,
                                size = 104.dp,
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Eyebrow("DAILY VICTORY ENGINE")
                                Text(
                                    text = "$tasksDoneToday tasks · ${loggedTodayIds.size}/$dueHabitsCount habits · ${focusMinsToday}m focus",
                                    style = MaterialTheme.typography.titleMedium.tabular(),
                                    color = c.text,
                                )
                                if (earlyWinsToday > 0) {
                                    StatusPill("⚡ $earlyWinsToday early win${if (earlyWinsToday == 1) "" else "s"}", tone = "accent")
                                } else {
                                    MutedText("Log wins or celebrate tonight to keep momentum high.")
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            PrimaryBtn(
                                label = "Celebrate Today ✨",
                                icon = Icons.Outlined.Celebration,
                                onClick = {
                                    vm.triggerCelebration(
                                        title = "${victory.gradeLabel}!",
                                        subtitle = "Today: $tasksDoneToday tasks done, ${loggedTodayIds.size} habits logged, $focusMinsToday min deep work.",
                                        scorePercent = victory.scorePercent,
                                    )
                                },
                                testTag = "today_celebrate_btn",
                            )
                            SecondaryBtn(
                                label = if (reflectionOpen) "Hide Check-in" else if (defaultPeriod == "night") "Night Debrief" else "Morning Ritual",
                                onClick = { reflectionOpen = !reflectionOpen },
                                testTag = "today_reflection_toggle",
                            )
                            SecondaryBtn(
                                label = "AI Brief",
                                icon = Icons.Outlined.AutoAwesome,
                                onClick = {
                                    scope.launch {
                                        vm.askCoach("Give me a concise ${defaultPeriod} briefing based on my current tasks, habits, energy, and overdue backlog.")
                                        onNavigate(Route.Coach)
                                    }
                                },
                                testTag = "today_ai_brief_btn",
                            )
                        }

                        if (reflectionOpen) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChipPill("Morning Plan", reflectionPeriod == "morning", { reflectionPeriod = "morning" }, testTag = "today_ref_morning")
                                FilterChipPill("Night Celebration", reflectionPeriod == "night", { reflectionPeriod = "night" }, testTag = "today_ref_night")
                            }
                            LifeosTextField(
                                value = winsInput,
                                onValueChange = { winsInput = it },
                                label = if (reflectionPeriod == "night") "Today's top wins & breakthroughs" else "Today's #1 priority win",
                                placeholder = "What moved the needle today?",
                                singleLine = false,
                                minLines = 2,
                                testTag = "today_ref_wins",
                            )
                            LifeosTextField(
                                value = gratitudeInput,
                                onValueChange = { gratitudeInput = it },
                                label = "Gratitude or energy note",
                                placeholder = "One thing I appreciate right now",
                                testTag = "today_ref_gratitude",
                            )
                            LifeosTextField(
                                value = tomorrowTopInput,
                                onValueChange = { tomorrowTopInput = it },
                                label = "Tomorrow's #1 non-negotiable",
                                placeholder = "Single action to start tomorrow",
                                testTag = "today_ref_tomorrow",
                            )
                            PrimaryBtn(
                                label = if (reflectionPeriod == "night") "Save & Celebrate Night Win 🎉" else "Save Morning Intention",
                                onClick = {
                                    scope.launch {
                                        val rec = DailyReflection(
                                            id = existingTodayReflection?.id ?: UUID.randomUUID().toString(),
                                            createdAt = existingTodayReflection?.createdAt ?: 0L,
                                            dateKey = todayKey,
                                            period = reflectionPeriod,
                                            score = victory.scorePercent,
                                            winsSummary = winsInput.trim(),
                                            gratitude = gratitudeInput.trim(),
                                            tomorrowTopOne = tomorrowTopInput.trim(),
                                            celebratedAt = System.currentTimeMillis(),
                                        )
                                        vm.saveDailyReflection(rec)
                                        reflectionOpen = false
                                        vm.triggerCelebration(
                                            title = if (reflectionPeriod == "night") "Day Celebrated & Closed!" else "Morning Locked In!",
                                            subtitle = winsInput.trim().ifEmpty { "Reflection saved at ${victory.scorePercent}% daily victory score." },
                                            scorePercent = victory.scorePercent,
                                        )
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "today_ref_save_btn",
                            )
                        }
                    }
                }

                TodayWidgetId.LIVE_FOCUS -> {
                    TodayLiveFocusCard(
                        timerState = timerState,
                        onToggleRun = {
                            if (timerState.isRunning) FocusTimerManager.pause(context)
                            else FocusTimerManager.startOrResume(context)
                        },
                        onOpenTimer = { onNavigate(Route.FocusTimer) },
                    )
                }

                TodayWidgetId.ALERTS_STRIP -> {
                    TodayAlertsCard(
                        overdueCount = overdueCount,
                        pendingProposalsCount = pendingProposalsCount,
                        report = intelligenceReport,
                        onOpenPlanner = { onNavigate(Route.Planner) },
                        onOpenCoach = { onNavigate(Route.Coach) },
                    )
                }

                TodayWidgetId.NEXT_BEST_ACTION -> {
                    SectionHeader(title = "Next best action", subtitle = "Highest-leverage item right now")
                    if (nextTask != null) {
                        val overdue = isOverdue(nextTask)
                        val goalName = activeGoals.firstOrNull { it.id == nextTask.goalId }?.title
                        LifeosCard(
                            accentBorder = if (overdue) c.bad else c.accentDim,
                            stripeColor = if (overdue) c.bad else c.accent,
                            backgroundColor = c.focusBg,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Eyebrow(text = if (overdue) "OVERDUE PRIORITY" else "RECOMMENDED FIRST", color = if (overdue) c.badText else c.accent)
                                StatusPill(
                                    label = nextTask.priority.uppercase(),
                                    tone = if (overdue) "bad" else "accent",
                                )
                            }
                            Text(text = nextTask.title, style = MaterialTheme.typography.titleLarge, color = c.text)
                            if (goalName != null || nextTask.dueAt != null || nextTask.estimatedMinutes != null) {
                                MutedText(
                                    listOfNotNull(
                                        goalName?.let { "Goal: $it" },
                                        nextTask.dueAt?.take(10)?.let { "Due $it" },
                                        nextTask.estimatedMinutes?.let { "~${it}m" },
                                    ).joinToString(" · "),
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                PrimaryBtn(
                                    label = "Mark Done",
                                    onClick = { scope.launch { vm.completeTask(nextTask) } },
                                    modifier = Modifier.weight(1f),
                                    testTag = "today_complete_next_task",
                                )
                                if (nextTask.status == "not_started") {
                                    SecondaryBtn(
                                        label = "Start",
                                        onClick = { scope.launch { vm.startTask(nextTask) } },
                                        testTag = "today_start_next_task",
                                    )
                                }
                            }
                        }
                    } else {
                        EmptyState(
                            title = "All caught up",
                            hint = "Add a focused action below or ask the Coach what deserves today's attention.",
                            icon = Icons.Outlined.CheckCircle,
                        )
                    }
                }

                TodayWidgetId.QUICK_CAPTURE -> {
                    LifeosCard {
                        Eyebrow("Quick capture")
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            LifeosTextField(
                                value = quickTaskTitle,
                                onValueChange = { quickTaskTitle = it },
                                label = "New action",
                                placeholder = "Draft proposal, call mentor…",
                                modifier = Modifier.weight(1f),
                                testTag = "today_quick_task_input",
                            )
                            PrimaryBtn(
                                label = "Add",
                                enabled = quickTaskTitle.trim().isNotEmpty(),
                                onClick = {
                                    val title = quickTaskTitle.trim()
                                    if (title.isNotEmpty()) {
                                        scope.launch {
                                            vm.addTask(title = title, dueAt = todayKey)
                                            quickTaskTitle = ""
                                        }
                                    }
                                },
                                testTag = "today_quick_add_btn",
                            )
                        }
                    }
                }

                TodayWidgetId.DAILY_CHECKIN -> {
                    if (existingTodayReflection != null && !reflectionOpen) {
                        LifeosCard(stripeColor = c.accent, testTag = "today_saved_reflection_card") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Eyebrow("${existingTodayReflection.period.uppercase()} CHECK-IN SAVED")
                                QuietBtn("Edit", { reflectionOpen = true }, testTag = "today_checkin_open_btn")
                            }
                            if (existingTodayReflection.winsSummary.isNotBlank()) {
                                Text(existingTodayReflection.winsSummary, style = MaterialTheme.typography.bodyMedium, color = c.text)
                            }
                            if (existingTodayReflection.tomorrowTopOne.isNotBlank()) {
                                MutedText("Tomorrow #1: ${existingTodayReflection.tomorrowTopOne}")
                            }
                        }
                    }
                }

                TodayWidgetId.AI_BRIEFING -> {
                    TodayAiBriefCard(
                        report = intelligenceReport,
                        onOpenCoach = { onNavigate(Route.Coach) },
                        onOpenAgents = { onNavigate(Route.AgentOrchestrator) },
                    )
                }

                TodayWidgetId.UPCOMING_AGENDA -> {
                    TodayUpcomingAgendaCard(
                        todayKey = todayKey,
                        tasks = tasks,
                        goals = goals,
                        reminders = reminders,
                        onOpenCalendar = { onNavigate(Route.Calendar) },
                    )
                }

                TodayWidgetId.HABITS -> {
                    SectionHeader(
                        title = "Today's habits",
                        subtitle = "${loggedTodayIds.size} of $dueHabitsCount completed",
                        actionLabel = "Manage",
                        onAction = { onNavigate(Route.Habits) },
                        actionTestTag = "today_manage_habits",
                    )
                    if (activeHabits.isEmpty()) {
                        EmptyState(
                            title = "No daily habits yet",
                            hint = "Build consistency with a 21-, 42-, or 63-day habit journey.",
                            actionLabel = "Create habit",
                            onAction = { onNavigate(Route.Habits) },
                        )
                    } else {
                        LifeosCard {
                            activeHabits.take(6).forEach { habit ->
                                val log = logsToday.firstOrNull { it.habitId == habit.id }
                                val done = log != null
                                val delayed = !done && isHabitDelayed(habit, todayKey)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            scope.launch {
                                                if (done) vm.undoHabitToday(habit.id) else vm.logHabitToday(habit.id, habit.target ?: 1.0)
                                            }
                                        }
                                        .padding(vertical = 8.dp, horizontal = 4.dp)
                                        .testTag("today_habit_${habit.id}"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(
                                        imageVector = if (done) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                        contentDescription = if (done) "Completed ${habit.title}" else "Check in ${habit.title}",
                                        tint = if (done) c.accent else if (delayed) c.warn else c.muted,
                                        modifier = Modifier.size(24.dp),
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = habit.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = if (done || delayed) c.muted else c.text,
                                        )
                                        val sub = when {
                                            delayed -> "Delayed until ${habit.pausedUntilDate}" + (habit.delayReason?.let { " · $it" } ?: "")
                                            !habit.minimumAction.isNullOrBlank() -> "Min: ${habit.minimumAction}" + (habit.scheduledTime?.let { " · Target $it" } ?: "")
                                            else -> habit.scheduledTime?.let { "Target: $it" }
                                        }
                                        if (!sub.isNullOrBlank()) {
                                            Text(text = sub, style = MaterialTheme.typography.bodyMedium, color = c.muted)
                                        }
                                    }
                                    when {
                                        done && log?.timingStatus == "early" -> StatusPill("⚡ Early", tone = "accent")
                                        done -> StatusPill("Done", tone = "accent")
                                        delayed -> StatusPill("Paused", tone = "warn")
                                    }
                                }
                            }
                        }
                    }
                }

                TodayWidgetId.GOALS -> {
                    SectionHeader(
                        title = "Active goals",
                        subtitle = "${activeGoals.size} in motion",
                        actionLabel = "All goals",
                        onAction = { onNavigate(Route.Goals) },
                        actionTestTag = "today_all_goals",
                    )
                    if (activeGoals.isEmpty()) {
                        EmptyState(
                            title = "Set your first goal",
                            hint = "Define an outcome and target date to unlock milestones, pace charts, and coaching.",
                            icon = Icons.Outlined.Flag,
                            actionLabel = "New goal",
                            onAction = { onNavigate(Route.NewGoal) },
                        )
                    } else {
                        activeGoals.take(3).forEach { goal ->
                            val pct = outcomePercent(goal)
                            LifeosCard(
                                onClick = { onNavigate(Route.GoalDetail(goal.id)) },
                                stripeColor = if (goal.priority == "critical") c.bad else c.accent,
                                modifier = Modifier.testTag("today_goal_${goal.id}"),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Eyebrow(goal.category)
                                    StatusPill(goal.priority.uppercase(), tone = if (goal.priority == "critical") "bad" else "neutral")
                                }
                                Text(text = goal.title, style = MaterialTheme.typography.titleMedium, color = c.text)
                                if (pct != null) {
                                    ProgressBar((pct / 100.0).toFloat())
                                    MutedText("${pct.toInt()}% of outcome target")
                                } else if (!goal.targetDate.isNullOrBlank()) {
                                    MutedText("Target date: ${goal.targetDate.take(10)}")
                                }
                            }
                        }
                    }
                }

                TodayWidgetId.EXPLORE_MODULES -> {
                    SectionHeader(title = "Explore modules", subtitle = "Quick jump across LIFEOS")
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SecondaryBtn("Focus", onClick = { onNavigate(Route.FocusTimer) }, modifier = Modifier.weight(1f), icon = Icons.Outlined.Timer, testTag = "today_shortcut_focus")
                        SecondaryBtn("Agenda", onClick = { onNavigate(Route.Calendar) }, modifier = Modifier.weight(1f), icon = Icons.Outlined.CalendarMonth, testTag = "today_shortcut_calendar")
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SecondaryBtn("Decisions", onClick = { onNavigate(Route.Decisions) }, modifier = Modifier.weight(1f), icon = Icons.Outlined.Analytics, testTag = "today_shortcut_decisions")
                        SecondaryBtn("Insights", onClick = { onNavigate(Route.Insights) }, modifier = Modifier.weight(1f), icon = Icons.Outlined.Insights, testTag = "today_shortcut_insights")
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SecondaryBtn("Command", onClick = { onNavigate(Route.CommandCenter) }, modifier = Modifier.weight(1f), icon = Icons.Outlined.Explore, testTag = "today_shortcut_command")
                        SecondaryBtn("Library", onClick = { onNavigate(Route.LibraryList) }, modifier = Modifier.weight(1f), icon = Icons.Outlined.MenuBook, testTag = "today_shortcut_library")
                    }
                    val showUniverse = featureFlags.isEnabled(LifeXFeatureFlag.PERSONAL_UNIVERSE)
                    val showMissionControl = featureFlags.isEnabled(LifeXFeatureFlag.AI_MISSION_CONTROL)
                    val showSkillTree = featureFlags.isEnabled(LifeXFeatureFlag.SKILL_TREE)
                    val showRpg = featureFlags.isEnabled(LifeXFeatureFlag.LIFE_RPG)
                    val showTimeline = featureFlags.isEnabled(LifeXFeatureFlag.LIFE_TIMELINE)
                    val showDiscovery = featureFlags.isEnabled(LifeXFeatureFlag.DISCOVERY_ENGINE)
                    if (showUniverse || showMissionControl) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (showUniverse) {
                                SecondaryBtn("Universe", onClick = { onNavigate(Route.PersonalUniverse) }, modifier = Modifier.weight(1f), icon = Icons.Outlined.Public, testTag = "today_shortcut_universe")
                            }
                            if (showMissionControl) {
                                SecondaryBtn("AI HUD", onClick = { onNavigate(Route.AiMissionControl) }, modifier = Modifier.weight(1f), icon = Icons.Outlined.Terminal, testTag = "today_shortcut_mc")
                            }
                        }
                    }
                    if (showSkillTree || showRpg) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (showSkillTree) {
                                SecondaryBtn("Skill Tree", onClick = { onNavigate(Route.SkillTree) }, modifier = Modifier.weight(1f), icon = Icons.Outlined.School, testTag = "today_shortcut_skill_tree")
                            }
                            if (showRpg) {
                                SecondaryBtn("Life RPG", onClick = { onNavigate(Route.Achievements) }, modifier = Modifier.weight(1f), icon = Icons.Outlined.EmojiEvents, testTag = "today_shortcut_rpg")
                            }
                        }
                    }
                    if (showTimeline || showDiscovery) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (showTimeline) {
                                SecondaryBtn("Timeline", onClick = { onNavigate(Route.LifeTimeline) }, modifier = Modifier.weight(1f), icon = Icons.Outlined.History, testTag = "today_shortcut_timeline")
                            }
                            if (showDiscovery) {
                                SecondaryBtn("Discovery", onClick = { onNavigate(Route.DiscoveryEngine) }, modifier = Modifier.weight(1f), icon = Icons.Outlined.Hub, testTag = "today_shortcut_discovery")
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

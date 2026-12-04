package com.example.lifeos.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Celebration
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Email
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
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import com.example.lifeos.ui.components.ObsidianHudCard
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

@OptIn(ExperimentalLayoutApi::class)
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
    val milestones by vm.milestones.collectAsStateWithLifecycle()
    val unlockedAchievements by vm.unlockedAchievements.collectAsStateWithLifecycle()
    val skillProgress by vm.skillNodeProgress.collectAsStateWithLifecycle()
    val wellbeing by vm.wellbeingEntries.collectAsStateWithLifecycle()
    val emailMessages by vm.emailMessages.collectAsStateWithLifecycle()
    val timeBlocks by vm.timeBlocks.collectAsStateWithLifecycle()
    val externalEvents by vm.externalCalendarEvents.collectAsStateWithLifecycle()
    val bookProgressList by vm.bookProgressList.collectAsStateWithLifecycle()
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
    val pendingProposalsCount = remember(aiProposals) { aiProposals.count { it.status.equals("pending", ignoreCase = true) } }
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
    val habitsLeftCount = remember(activeHabits, loggedTodayIds, dueHabitsCount) {
        (dueHabitsCount - loggedTodayIds.intersect(activeHabits.map { it.id }.toSet()).size).coerceAtLeast(0)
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
    val rpgProfile = remember(goals, milestones, tasks, habitLogs, focusSessions, skillProgress, unlockedAchievements, wellbeing) {
        vm.computeLifeRpgProfile()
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

    LifeosScrollScreen(maxContentWidth = 860.dp) {
        // 1. OS Identity, Greeting & Date Command Header
        TodayOsCommandHeader(
            dateHeader = dateHeader,
            greeting = greeting,
            activeGoalsCount = activeGoals.size,
            habitsLeftCount = habitsLeftCount,
            focusMinutesToday = focusMinsToday,
            overdueCount = overdueCount,
            focusRunning = timerState.isRunning,
            rpgProfile = rpgProfile,
            onVoiceClick = { onNavigate(Route.VoiceAssistant) },
            onSearchClick = { onNavigate(Route.SecondBrainSearch) },
            onCustomizeClick = { showCustomize = !showCustomize },
            onRpgClick = { onNavigate(Route.Achievements) },
        )

        if (showCustomize) {
            TodayCustomizePanel(
                layoutConfig = todayLayout,
                onToggleWidget = { vm.toggleTodayWidget(it) },
                onMoveWidget = { id, up -> vm.moveTodayWidget(id, up) },
                onReset = { vm.resetTodayLayout() },
                onDone = { showCustomize = false },
            )
        }

        // 2. Telemetry KPI Matrix
        TodayBentoMetricsRow(
            tasksDoneToday = tasksDoneToday,
            openTasksCount = openTasksCount,
            habitsDoneToday = loggedTodayIds.size,
            dueHabitsCount = dueHabitsCount,
            focusMinutesToday = focusMinsToday,
            activeGoalsCount = activeGoals.size,
            onNavigate = onNavigate,
        )

        // 3. Modular Command Widgets
        for (widgetId in visibleWidgets) {
            when (widgetId) {
                TodayWidgetId.HERO_SCORE -> {
                    ObsidianHudCard(glowColor = c.accent, testTag = "today_progress_hud") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadialScoreGauge(
                                percent = victory.scorePercent,
                                label = victory.gradeLabel,
                                size = 104.dp,
                                accentColor = c.accent,
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Eyebrow("PERSONAL PROGRESS HUD", color = c.accent)
                                    StatusPill("LVL ${rpgProfile.level}", tone = "accent")
                                }
                                Text(
                                    text = "$tasksDoneToday tasks · ${loggedTodayIds.size}/$dueHabitsCount habits · ${focusMinsToday}m focus",
                                    style = MaterialTheme.typography.titleMedium.tabular(),
                                    color = if (c.isDark) Color.White else c.text,
                                )
                                val xpFraction = (rpgProfile.xpIntoLevel.toFloat() / rpgProfile.xpNeededForLevel.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                                ProgressBar(fraction = xpFraction, color = c.accent)
                                Text(
                                    text = "${rpgProfile.rankTitle} · ${rpgProfile.xpIntoLevel}/${rpgProfile.xpNeededForLevel} XP to Level ${rpgProfile.level + 1}",
                                    style = MaterialTheme.typography.bodySmall.tabular(),
                                    color = if (c.isDark) Color.White.copy(alpha = 0.72f) else c.muted,
                                )
                            }
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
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
                    SectionHeader(title = "Next best action", subtitle = "Highest-leverage mission right now")
                    if (nextTask != null) {
                        val overdue = isOverdue(nextTask)
                        val goalName = activeGoals.firstOrNull { it.id == nextTask.goalId }?.title
                        LifeosCard(
                            accentBorder = if (overdue) c.bad else c.accent.copy(alpha = 0.55f),
                            stripeColor = if (overdue) c.bad else c.accent,
                            backgroundColor = c.focusBg,
                            elevated = true,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Eyebrow(text = if (overdue) "OVERDUE MISSION" else "PRIORITY TARGET", color = if (overdue) c.badText else c.accent)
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
                                    label = "Complete Mission",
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
                            hint = "Add a focused mission below or open AI Core for today's strategic brief.",
                            icon = Icons.Outlined.CheckCircle,
                        )
                    }
                }

                TodayWidgetId.QUICK_CAPTURE -> {
                    LifeosCard {
                        Eyebrow("QUICK MISSION CAPTURE")
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            LifeosTextField(
                                value = quickTaskTitle,
                                onValueChange = { quickTaskTitle = it },
                                label = "New mission",
                                placeholder = "Draft architecture, ship lab…",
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
                        onOpenMissionControl = { onNavigate(Route.AiMissionControl) },
                    )
                    val unansweredEmails = remember(emailMessages) { emailMessages.count { !it.archived && it.unansweredNeedsReply } }
                    val todayBlocksCount = remember(timeBlocks, todayKey) { timeBlocks.count { it.dateKey == todayKey } }
                    val todayEventsCount = remember(externalEvents, todayKey) { externalEvents.count { it.dateKey == todayKey } }
                    val readMinsToday = remember(bookProgressList, todayKey) {
                        bookProgressList.filter { it.lastReadDateKey == todayKey }.sumOf { it.minutesReadToday }
                    }
                    if (unansweredEmails > 0 || todayBlocksCount > 0 || todayEventsCount > 0 || readMinsToday > 0) {
                        LifeosCard(stripeColor = c.info, testTag = "today_exec_comms_card") {
                            Eyebrow("DAILY COMMS · BLOCKS · READING")
                            MutedText(
                                listOfNotNull(
                                    if (unansweredEmails > 0) "$unansweredEmails email(s) awaiting reply" else null,
                                    if (todayBlocksCount > 0 || todayEventsCount > 0) "$todayBlocksCount time block(s) · $todayEventsCount ext. event(s)" else null,
                                    if (readMinsToday > 0) "${readMinsToday}m reading today" else null,
                                ).joinToString(" · "),
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                QuietBtn("Email Hub", icon = Icons.Outlined.Email, onClick = { onNavigate(Route.IntegrationsCenter) }, testTag = "today_open_integrations")
                                QuietBtn("Blocks", icon = Icons.Outlined.CalendarMonth, onClick = { onNavigate(Route.Calendar) }, testTag = "today_open_blocks")
                                QuietBtn("Library", icon = Icons.Outlined.MenuBook, onClick = { onNavigate(Route.LibraryList) }, testTag = "today_open_library")
                            }
                        }
                    }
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
                            hint = "Build consistency with a 21-, 42-, or 63-day habit protocol.",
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
                                            Text(text = sub, style = MaterialTheme.typography.bodySmall, color = c.muted)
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
                        title = "Goal progress",
                        subtitle = "${activeGoals.size} active objectives",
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
                                elevated = true,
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
                    SectionHeader(title = "OS Module Dock", subtitle = "Direct intelligence workspaces")
                    val showUniverse = featureFlags.isEnabled(LifeXFeatureFlag.PERSONAL_UNIVERSE)
                    val showMissionControl = featureFlags.isEnabled(LifeXFeatureFlag.AI_MISSION_CONTROL)
                    val showSkillTree = featureFlags.isEnabled(LifeXFeatureFlag.SKILL_TREE)
                    val showRpg = featureFlags.isEnabled(LifeXFeatureFlag.LIFE_RPG)
                    val showTimeline = featureFlags.isEnabled(LifeXFeatureFlag.LIFE_TIMELINE)
                    val showDiscovery = featureFlags.isEnabled(LifeXFeatureFlag.DISCOVERY_ENGINE)

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (showUniverse || showMissionControl) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (showUniverse) {
                                    TodayQuickModuleTile("Life Universe", "6-world map", Icons.Outlined.Public, c.accent, { onNavigate(Route.PersonalUniverse) }, "today_shortcut_universe", Modifier.weight(1f))
                                }
                                if (showMissionControl) {
                                    TodayQuickModuleTile("AI Mission", "Agent HUD", Icons.Outlined.Terminal, c.secondary, { onNavigate(Route.AiMissionControl) }, "today_shortcut_mc", Modifier.weight(1f))
                                }
                            }
                        }
                        if (showSkillTree || showRpg) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (showSkillTree) {
                                    TodayQuickModuleTile("Skill Tree", "Labs & quizzes", Icons.Outlined.School, c.info, { onNavigate(Route.SkillTree) }, "today_shortcut_skill_tree", Modifier.weight(1f))
                                }
                                if (showRpg) {
                                    TodayQuickModuleTile("Life RPG", "XP & Museum", Icons.Outlined.EmojiEvents, c.warn, { onNavigate(Route.Achievements) }, "today_shortcut_rpg", Modifier.weight(1f))
                                }
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TodayQuickModuleTile("Focus Rooms", "Timer & ambient", Icons.Outlined.Timer, c.accent, { onNavigate(Route.FocusTimer) }, "today_shortcut_focus", Modifier.weight(1f))
                            TodayQuickModuleTile("Agenda", "Local schedule", Icons.Outlined.CalendarMonth, c.info, { onNavigate(Route.Calendar) }, "today_shortcut_calendar", Modifier.weight(1f))
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TodayQuickModuleTile("Decisions", "Arena & biases", Icons.Outlined.Analytics, c.warn, { onNavigate(Route.Decisions) }, "today_shortcut_decisions", Modifier.weight(1f))
                            TodayQuickModuleTile("Insights", "Score & charts", Icons.Outlined.Insights, c.secondary, { onNavigate(Route.Insights) }, "today_shortcut_insights", Modifier.weight(1f))
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TodayQuickModuleTile("Command", "Full cockpit", Icons.Outlined.Explore, c.accent, { onNavigate(Route.CommandCenter) }, "today_shortcut_command", Modifier.weight(1f))
                            TodayQuickModuleTile("Library", "Book wisdom", Icons.Outlined.MenuBook, c.info, { onNavigate(Route.LibraryList) }, "today_shortcut_library", Modifier.weight(1f))
                        }
                        if (showTimeline || showDiscovery) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (showTimeline) {
                                    TodayQuickModuleTile("Timeline", "Replay history", Icons.Outlined.History, c.info, { onNavigate(Route.LifeTimeline) }, "today_shortcut_timeline", Modifier.weight(1f))
                                }
                                if (showDiscovery) {
                                    TodayQuickModuleTile("Discovery", "Idea synthesis", Icons.Outlined.Hub, c.accent, { onNavigate(Route.DiscoveryEngine) }, "today_shortcut_discovery", Modifier.weight(1f))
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

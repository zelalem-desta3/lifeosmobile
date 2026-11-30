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
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.lifeos.domain.AnalyticsTimeframe
import com.example.lifeos.domain.computeAnalyticsDashboard
import com.example.lifeos.domain.isHabitDueOnDate
import com.example.lifeos.domain.isOverdue
import com.example.lifeos.domain.outcomePercent
import com.example.lifeos.domain.rankOpenTasks
import com.example.lifeos.domain.todayDateKey
import com.example.lifeos.domain.weeklyTrend
import com.example.lifeos.timer.FocusTimerManager
import com.example.lifeos.ui.components.Eyebrow
import com.example.lifeos.ui.components.LifeosCard
import com.example.lifeos.ui.components.LifeosScrollScreen
import com.example.lifeos.ui.components.LifeosTopBar
import com.example.lifeos.ui.components.MutedText
import com.example.lifeos.ui.components.PrimaryBtn
import com.example.lifeos.ui.components.ProgressBar
import com.example.lifeos.ui.components.QuietBtn
import com.example.lifeos.ui.components.RadialScoreGauge
import com.example.lifeos.ui.components.SecondaryBtn
import com.example.lifeos.ui.components.SectionHeading
import com.example.lifeos.ui.components.StatusPill
import com.example.lifeos.ui.components.WeeklyTrendChart
import com.example.lifeos.ui.navigation.Route
import com.example.lifeos.ui.theme.LocalLifeosColors
import com.example.lifeos.ui.viewmodel.LifeosViewModel
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private data class AreaScorecard(
    val id: String,
    val title: String,
    val subtitle: String,
    val metric: String,
    val tone: String,
    val route: Route,
    val tag: String,
)

@Composable
fun CommandCenterScreen(
    vm: LifeosViewModel,
    onNavigate: (Route) -> Unit,
    onBack: () -> Unit,
) {
    val c = LocalLifeosColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val goals by vm.goals.collectAsStateWithLifecycle()
    val milestones by vm.milestones.collectAsStateWithLifecycle()
    val tasks by vm.tasks.collectAsStateWithLifecycle()
    val evidence by vm.evidence.collectAsStateWithLifecycle()
    val habits by vm.habits.collectAsStateWithLifecycle()
    val habitLogs by vm.habitLogs.collectAsStateWithLifecycle()
    val checkins by vm.checkins.collectAsStateWithLifecycle()
    val vaultIndex by vm.vaultIndex.collectAsStateWithLifecycle()
    val focusSessions by vm.focusSessions.collectAsStateWithLifecycle()
    val financeEntries by vm.financeEntries.collectAsStateWithLifecycle()
    val wellbeing by vm.wellbeingEntries.collectAsStateWithLifecycle()
    val questionnaireRuns by vm.questionnaireRuns.collectAsStateWithLifecycle()
    val knowledgeNotes by vm.knowledgeNotes.collectAsStateWithLifecycle()
    val reflections by vm.dailyReflections.collectAsStateWithLifecycle()
    val fearWorksheets by vm.fearWorksheets.collectAsStateWithLifecycle()
    val privacy by vm.intelligencePrivacy.collectAsStateWithLifecycle()
    val skillTracks by vm.observeFeatureRecords("skill_tracks").collectAsStateWithLifecycle(initialValue = emptyList())
    val projects by vm.observeFeatureRecords("execution_projects").collectAsStateWithLifecycle(initialValue = emptyList())
    val timerState by FocusTimerManager.state.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) { FocusTimerManager.syncFromDisk(context) }

    val now = remember { System.currentTimeMillis() }
    val today = remember { todayDateKey() }

    val activeGoals = remember(goals) { goals.filter { it.status == "active" } }
    val avgOutcomePct = remember(activeGoals) {
        val pcts = activeGoals.mapNotNull { outcomePercent(it) }
        if (pcts.isEmpty()) null else pcts.average().roundToInt()
    }
    val openTasks = remember(tasks) { tasks.filter { it.status == "not_started" || it.status == "in_progress" } }
    val rankedOpen = remember(openTasks) { rankOpenTasks(openTasks) }
    val overdueTasks = remember(openTasks, now) { openTasks.filter { isOverdue(it, now) } }
    val todayOrOverdueTasks = remember(rankedOpen, today) {
        rankedOpen.filter { isOverdue(it) || it.dueAt?.take(10) == today }.take(3)
    }

    val activeHabits = remember(habits) { habits.filter { it.active } }
    val dueHabitsToday = remember(activeHabits) { activeHabits.filter { isHabitDueOnDate(it) } }
    val doneHabitIdsToday = remember(habitLogs, today) { habitLogs.filter { it.dateKey == today }.map { it.habitId }.toSet() }
    val checkedInToday = remember(checkins, today) { checkins.filter { it.dateKey == today }.map { it.goalId }.toSet().size }

    val dashboard = remember(goals, tasks, evidence, habits, habitLogs, focusSessions, financeEntries, wellbeing, now) {
        computeAnalyticsDashboard(
            AnalyticsTimeframe.WEEKLY, goals, tasks, evidence, habits, habitLogs, focusSessions, financeEntries, wellbeing, now,
        )
    }
    val intelligence = remember(
        goals, milestones, tasks, habits, habitLogs, focusSessions, financeEntries, wellbeing, questionnaireRuns, knowledgeNotes, reflections, fearWorksheets, privacy,
    ) { vm.computeIntelligenceReport(now) }
    val trend = remember(tasks, habitLogs, checkins, now) { weeklyTrend(tasks, habitLogs, checkins, 6, now) }

    val focusMinutesTotal = focusSessions.sumOf { it.fields["minutes"]?.toIntOrNull() ?: 0 }
    val avgEnergy = wellbeing.mapNotNull { it.fields["energy"]?.toDoubleOrNull() }.takeIf { it.isNotEmpty() }?.average()
    val nextAction = rankedOpen.firstOrNull()

    val scorecards = listOf(
        AreaScorecard("goals", "Goals & Outcomes", if (avgOutcomePct != null) "Avg outcome attainment $avgOutcomePct%" else "${activeGoals.size} active goals", "$checkedInToday/${activeGoals.size} checked in", if (activeGoals.isNotEmpty() && checkedInToday == activeGoals.size) "accent" else "info", Route.Goals, "cc_goals"),
        AreaScorecard("planner", "Execution & Planner", "${openTasks.size} open tasks across portfolio", if (overdueTasks.isNotEmpty()) "${overdueTasks.size} overdue" else "No overdue", if (overdueTasks.isNotEmpty()) "bad" else "accent", Route.Planner, "cc_planner"),
        AreaScorecard("habits", "Habits & Consistency", "${activeHabits.size} active rituals", "${doneHabitIdsToday.size}/${dueHabitsToday.size} today", if (dueHabitsToday.isNotEmpty() && dueHabitsToday.all { it.id in doneHabitIdsToday }) "accent" else "neutral", Route.Habits, "cc_habits"),
        AreaScorecard("focus", "Time & Deep Work", "${focusSessions.size} logged focus sprints", "$focusMinutesTotal min", "info", Route.FocusTimer, "cc_focus"),
        AreaScorecard("projects", "Project Execution", "${projects.count { it.status != "Completed" }} active projects", "${projects.size} total", "neutral", Route.FeatureModule("projects"), "cc_projects"),
        AreaScorecard("skills", "Skill Development", "Deliberate practice & competence proof", "${skillTracks.size} tracks", "neutral", Route.FeatureModule("skills"), "cc_skills"),
        AreaScorecard("finance", "Finance Intelligence", "Local cash-flow ledger entries", "${financeEntries.size} entries", "neutral", Route.FeatureModule("finance"), "cc_finance"),
        AreaScorecard("wellbeing", "Life Balance", if (avgEnergy != null) "Avg energy ${String.format("%.1f", avgEnergy)}/5" else "Energy & stress check-ins", "${wellbeing.size} logs", "neutral", Route.FeatureModule("wellbeing"), "cc_wellbeing"),
        AreaScorecard("vault", "Secure Vault", "Hardware-encrypted credentials & recovery notes", "${vaultIndex.size} locked", "accent", Route.Vault, "cc_vault"),
    )

    Scaffold(
        containerColor = c.bg,
        topBar = { LifeosTopBar(title = "Command Center", onBack = onBack) },
    ) { padding ->
        LifeosScrollScreen(modifier = Modifier.fillMaxSize().padding(padding)) {
            LifeosCard(accentBorder = c.accentDim) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadialScoreGauge(percent = dashboard.operatingScore, label = "OS Score", size = 96.dp)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Eyebrow("PERSONAL OPERATING SYSTEM")
                        Text(
                            text = "${activeGoals.size} goals · ${openTasks.size} open tasks · ${doneHabitIdsToday.size}/${dueHabitsToday.size} habits",
                            style = MaterialTheme.typography.titleMedium,
                            color = c.text,
                        )
                        MutedText("Exec ${dashboard.dailyExecutionPct}% today · Habit ${dashboard.habitConsistencyPct}% · Focus ${dashboard.actualFocusMinutes}m")
                    }
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    QuietBtn("AI Briefing", icon = Icons.Outlined.AutoAwesome, onClick = {
                        scope.launch {
                            vm.generateOfflineDiagnosticProposals()
                            onNavigate(Route.Coach)
                        }
                    }, testTag = "cc_ai_briefing_btn")
                    QuietBtn("Search", icon = Icons.Outlined.Search, onClick = { onNavigate(Route.SecondBrainSearch) }, testTag = "cc_search_btn")
                    QuietBtn("Sound Center", icon = Icons.Outlined.NotificationsActive, onClick = { onNavigate(Route.NotificationCenter) }, testTag = "cc_sound_center_btn")
                    QuietBtn("Insights", onClick = { onNavigate(Route.Insights) }, testTag = "cc_insights_btn")
                    QuietBtn("Workspaces", onClick = { onNavigate(Route.WorkspacesList) }, testTag = "cc_workspaces_btn")
                }
            }

            if (nextAction != null) {
                LifeosCard(accentBorder = c.accent, backgroundColor = c.focusBg) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Eyebrow("NEXT BEST ACTION")
                        StatusPill(nextAction.priority.uppercase(), if (isOverdue(nextAction, now)) "bad" else "accent")
                    }
                    Text(nextAction.title, style = MaterialTheme.typography.titleMedium, color = c.text)
                    MutedText("${nextAction.estimatedMinutes ?: 25}m · ${nextAction.dueAt?.take(10) ?: "Unscheduled"}")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PrimaryBtn("Done", icon = Icons.Outlined.CheckCircle, onClick = { scope.launch { vm.completeTask(nextAction) } }, testTag = "cc_next_done_btn")
                        if (nextAction.status == "not_started") {
                            SecondaryBtn("Start", onClick = { scope.launch { vm.startTask(nextAction) } }, testTag = "cc_next_start_btn")
                        }
                    }
                }
            }

            // Live Focus Timer Bar
            LifeosCard(backgroundColor = c.surface2) {
                val hrs = timerState.remainingSeconds / 3600
                val mins = (timerState.remainingSeconds % 3600) / 60
                val secs = timerState.remainingSeconds % 60
                val clock = if (hrs > 0) "$hrs:${mins.toString().padStart(2, '0')}:${secs.toString().padStart(2, '0')}"
                else "${mins.toString().padStart(2, '0')}:${secs.toString().padStart(2, '0')}"
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Eyebrow("FOCUS TIMER")
                        Text("$clock · ${timerState.intention.ifBlank { "${timerState.totalMinutes}m Deep Work" }}", style = MaterialTheme.typography.titleMedium, color = c.text)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SecondaryBtn(
                            label = if (timerState.isRunning) "Pause" else "Start",
                            icon = if (timerState.isRunning) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                            onClick = { if (timerState.isRunning) FocusTimerManager.pause(context) else FocusTimerManager.startOrResume(context) },
                            testTag = "cc_timer_toggle_btn",
                        )
                        QuietBtn("Timer", icon = Icons.Outlined.Timer, onClick = { onNavigate(Route.FocusTimer) }, testTag = "cc_timer_open_btn")
                    }
                }
            }

            // Intelligence Alerts
            LifeosCard(accentBorder = if (intelligence.alerts.any { it.severity == "bad" }) c.bad else c.line) {
                Eyebrow("INTELLIGENCE DIAGNOSTICS")
                Text(intelligence.headline, style = MaterialTheme.typography.titleMedium, color = c.text)
                intelligence.alerts.take(2).forEach { alert ->
                    MutedText("• ${alert.title}: ${alert.recommendedAction}")
                }
                if (intelligence.alerts.isEmpty()) {
                    MutedText(intelligence.recommendations.firstOrNull() ?: "All systems nominal.")
                }
            }

            if (todayOrOverdueTasks.isNotEmpty()) {
                SectionHeading("Today's Priority Tasks")
                todayOrOverdueTasks.forEach { t ->
                    LifeosCard(accentBorder = if (isOverdue(t, now)) c.bad else c.line) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(t.title, style = MaterialTheme.typography.titleMedium, color = c.text)
                                MutedText("${t.priority} · ${t.dueAt?.take(10) ?: "today"}")
                            }
                            SecondaryBtn("Done", onClick = { scope.launch { vm.completeTask(t) } }, testTag = "cc_task_done_${t.id}")
                        }
                    }
                }
            }

            if (dueHabitsToday.isNotEmpty()) {
                SectionHeading("Today's Habits")
                dueHabitsToday.take(3).forEach { h ->
                    val done = h.id in doneHabitIdsToday
                    LifeosCard(accentBorder = if (done) c.accent else c.line) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(h.title, style = MaterialTheme.typography.titleMedium, color = c.text)
                                MutedText(h.minimumAction ?: h.cadence)
                            }
                            if (done) StatusPill("Done ✓", "accent")
                            else PrimaryBtn("Check in", onClick = { scope.launch { vm.logHabitToday(h.id, h.target ?: 1.0) } }, testTag = "cc_habit_done_${h.id}")
                        }
                    }
                }
            }

            if (activeGoals.isNotEmpty()) {
                SectionHeading("Goal Progress")
                activeGoals.take(3).forEach { g ->
                    val pct = outcomePercent(g)?.toInt() ?: 0
                    LifeosCard(onClick = { onNavigate(Route.GoalDetail(g.id)) }) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(g.title, style = MaterialTheme.typography.titleMedium, color = c.text, modifier = Modifier.weight(1f))
                            StatusPill("$pct%", if (pct >= 70) "accent" else "info")
                        }
                        ProgressBar(fraction = pct / 100f)
                    }
                }
            }

            LifeosCard {
                Eyebrow("6-WEEK EXECUTION TREND")
                WeeklyTrendChart(stats = trend)
            }

            Eyebrow("SYSTEM SCORECARDS")
            scorecards.forEach { card ->
                LifeosCard(
                    onClick = { onNavigate(card.route) },
                    modifier = Modifier.testTag(card.tag),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = card.title, style = MaterialTheme.typography.titleMedium, color = c.text)
                            MutedText(card.subtitle)
                        }
                        StatusPill(label = card.metric, tone = card.tone)
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}


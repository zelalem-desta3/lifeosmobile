package com.example.lifeos.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.lifeos.domain.AnalyticsTimeframe
import com.example.lifeos.domain.CommandCenterWidgetId
import com.example.lifeos.domain.LifeXFeatureFlag
import com.example.lifeos.domain.computeAnalyticsDashboard
import com.example.lifeos.domain.integrations.EmailIntelligenceEngine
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
import com.example.lifeos.ui.components.MetricTile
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
import com.example.lifeos.ui.theme.JetBrainsMonoFamily
import com.example.lifeos.ui.theme.LocalLifeosColors
import com.example.lifeos.ui.theme.tabular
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

    val layoutConfig by vm.commandCenterLayout.collectAsStateWithLifecycle()
    val featureFlags by vm.featureFlagsX.collectAsStateWithLifecycle()
    val workflows by vm.automationWorkflows.collectAsStateWithLifecycle()
    val emergencyKilled by vm.automationEmergencyDisabled.collectAsStateWithLifecycle()
    val autonomyState by vm.autonomyState.collectAsStateWithLifecycle()
    val executionOutcomes by vm.executionOutcomes.collectAsStateWithLifecycle()
    val emailMessages by vm.emailMessages.collectAsStateWithLifecycle()
    val timeBlocks by vm.timeBlocks.collectAsStateWithLifecycle()
    val externalEvents by vm.externalCalendarEvents.collectAsStateWithLifecycle()
    val outcomeSummary = remember(executionOutcomes) { vm.summarizeOutcomeLearning() }
    var showCustomize by remember { mutableStateOf(false) }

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
        rankedOpen.filter { isOverdue(it, now) || it.dueAt?.take(10) == today }.take(3)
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

    val orderedVisibleWidgets = remember(layoutConfig) { layoutConfig.visibleOrderedWidgets() }
    val allWidgetsInOrder = remember(layoutConfig) {
        layoutConfig.orderedWidgets + CommandCenterWidgetId.entries.filter { it !in layoutConfig.orderedWidgets }
    }

    Scaffold(
        containerColor = c.bg,
        topBar = {
            LifeosTopBar(
                title = "Command Center",
                onBack = onBack,
                actions = {
                    IconButton(
                        onClick = { showCustomize = !showCustomize },
                        modifier = Modifier.testTag("cc_customize_btn"),
                    ) {
                        Icon(Icons.Outlined.Tune, contentDescription = "Customize Dashboard", tint = c.accent)
                    }
                },
            )
        },
    ) { padding ->
        LifeosScrollScreen(modifier = Modifier.fillMaxSize().padding(padding), maxContentWidth = 840.dp) {
            if (showCustomize) {
                LifeosCard(accentBorder = c.accent, testTag = "cc_customize_panel") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Eyebrow("DASHBOARD LAYOUT CUSTOMIZATION")
                        QuietBtn("Done", { showCustomize = false })
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Show Measured vs Model Estimate badges", style = MaterialTheme.typography.bodyMedium, color = c.text, modifier = Modifier.weight(1f))
                        Switch(
                            checked = layoutConfig.showMeasuredVsEstimateBadges,
                            onCheckedChange = { vm.setMeasuredBadgesVisible(it) },
                            modifier = Modifier.testTag("cc_measured_badges_switch"),
                        )
                    }
                    allWidgetsInOrder.forEachIndexed { idx, w ->
                        val visible = w !in layoutConfig.hiddenWidgets
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    checked = visible,
                                    onCheckedChange = { vm.toggleCommandCenterWidget(w) },
                                    modifier = Modifier.testTag("cc_vis_${w.name}"),
                                )
                                Text(w.title, style = MaterialTheme.typography.bodyMedium, color = c.text)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                QuietBtn("Up", { vm.moveCommandCenterWidget(w, up = true) }, testTag = "cc_up_${w.name}")
                                QuietBtn("Dn", { vm.moveCommandCenterWidget(w, up = false) }, testTag = "cc_down_${w.name}")
                            }
                        }
                    }
                }
            }

            orderedVisibleWidgets.forEach { widgetId ->
                when (widgetId) {
                    CommandCenterWidgetId.OS_HERO -> {
                        LifeosCard(accentBorder = c.accentDim, elevated = true, testTag = "cc_widget_OS_HERO") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadialScoreGauge(percent = dashboard.operatingScore, label = "OS Score", size = 96.dp)
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Eyebrow("PERSONAL OPERATING SYSTEM")
                                        if (layoutConfig.showMeasuredVsEstimateBadges) StatusPill("Measured Data", "accent")
                                    }
                                    Text(
                                        text = "${activeGoals.size} goals · ${openTasks.size} open tasks · ${doneHabitIdsToday.size}/${dueHabitsToday.size} habits",
                                        style = MaterialTheme.typography.titleMedium.tabular(),
                                        color = c.text,
                                    )
                                    MutedText("Exec ${dashboard.dailyExecutionPct}% today · Habit ${dashboard.habitConsistencyPct}% · Focus ${dashboard.actualFocusMinutes}m")
                                }
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                MetricTile("Execution", "${dashboard.dailyExecutionPct}%", accentColor = c.accent, modifier = Modifier.weight(1f))
                                MetricTile("Consistency", "${dashboard.habitConsistencyPct}%", accentColor = c.info, modifier = Modifier.weight(1f))
                                MetricTile("Focus", "${dashboard.actualFocusMinutes}m", accentColor = c.warn, modifier = Modifier.weight(1f))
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
                                QuietBtn("Voice", onClick = { onNavigate(Route.VoiceAssistant) }, testTag = "cc_voice_btn")
                                QuietBtn("Agents", onClick = { onNavigate(Route.AgentOrchestrator) }, testTag = "cc_agents_btn")
                                QuietBtn("Predictions", onClick = { onNavigate(Route.Predictions) }, testTag = "cc_predictions_btn")
                                QuietBtn("Health", onClick = { onNavigate(Route.SystemHealth) }, testTag = "cc_health_btn")
                                QuietBtn("Search", icon = Icons.Outlined.Search, onClick = { onNavigate(Route.SecondBrainSearch) }, testTag = "cc_search_btn")
                                QuietBtn("Sound Center", icon = Icons.Outlined.NotificationsActive, onClick = { onNavigate(Route.NotificationCenter) }, testTag = "cc_sound_center_btn")
                                QuietBtn("Insights", onClick = { onNavigate(Route.Insights) }, testTag = "cc_insights_btn")
                                QuietBtn("Workspaces", onClick = { onNavigate(Route.WorkspacesList) }, testTag = "cc_workspaces_btn")
                                QuietBtn("DevOps", onClick = { onNavigate(Route.DevOpsCenter) }, testTag = "cc_devops_btn")
                                QuietBtn("Docs Studio", onClick = { onNavigate(Route.DocumentStudio) }, testTag = "cc_docs_btn")
                                QuietBtn("Opportunities", onClick = { onNavigate(Route.OpportunityHub) }, testTag = "cc_opportunities_btn")
                                QuietBtn("Experiments", onClick = { onNavigate(Route.ExperimentsLab) }, testTag = "cc_experiments_btn")
                                QuietBtn("Meetings", onClick = { onNavigate(Route.MeetingIntelligence) }, testTag = "cc_meetings_btn")
                                if (featureFlags.isEnabled(LifeXFeatureFlag.PERSONAL_UNIVERSE)) {
                                    QuietBtn("Universe", onClick = { onNavigate(Route.PersonalUniverse) }, testTag = "cc_universe_btn")
                                }
                                if (featureFlags.isEnabled(LifeXFeatureFlag.AI_MISSION_CONTROL)) {
                                    QuietBtn("Mission Control", onClick = { onNavigate(Route.AiMissionControl) }, testTag = "cc_mission_control_btn")
                                }
                                if (featureFlags.isEnabled(LifeXFeatureFlag.SKILL_TREE)) {
                                    QuietBtn("Skill Tree", onClick = { onNavigate(Route.SkillTree) }, testTag = "cc_skill_tree_btn")
                                }
                                if (featureFlags.isEnabled(LifeXFeatureFlag.LIFE_RPG)) {
                                    QuietBtn("Life RPG", onClick = { onNavigate(Route.Achievements) }, testTag = "cc_rpg_btn")
                                }
                                if (featureFlags.isEnabled(LifeXFeatureFlag.LIFE_TIMELINE)) {
                                    QuietBtn("Timeline", onClick = { onNavigate(Route.LifeTimeline) }, testTag = "cc_timeline_btn")
                                }
                                if (featureFlags.isEnabled(LifeXFeatureFlag.DISCOVERY_ENGINE)) {
                                    QuietBtn("Discovery", onClick = { onNavigate(Route.DiscoveryEngine) }, testTag = "cc_discovery_btn")
                                }
                                if (featureFlags.isEnabled(LifeXFeatureFlag.RESEARCH_RADAR)) {
                                    QuietBtn("Research", onClick = { onNavigate(Route.ResearchRadar) }, testTag = "cc_research_btn")
                                }
                            }
                            LifeosCard(backgroundColor = c.surface2, testTag = "cc_autonomy_card") {
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Eyebrow("AUTONOMY & OUTCOME LEARNING")
                                        Text(autonomyState.level.label, style = MaterialTheme.typography.titleSmall, color = c.text)
                                        MutedText(
                                            if (outcomeSummary.totalOutcomes > 0) {
                                                "Outcome calibration: ${outcomeSummary.avgAdherencePct}% adherence across ${outcomeSummary.totalOutcomes} logged actions"
                                            } else {
                                                "Complete tasks or workflows to calibrate personal outcome adherence."
                                            },
                                        )
                                    }
                                    StatusPill(
                                        label = when {
                                            autonomyState.emergencyStopped -> "STOPPED"
                                            autonomyState.globalPaused -> "PAUSED"
                                            else -> "L${autonomyState.level.levelIndex}"
                                        },
                                        tone = when {
                                            autonomyState.emergencyStopped -> "bad"
                                            autonomyState.globalPaused -> "warn"
                                            else -> "accent"
                                        },
                                    )
                                }
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text("Global Pause", style = MaterialTheme.typography.bodySmall, color = c.sub)
                                    Switch(
                                        checked = autonomyState.globalPaused,
                                        onCheckedChange = { vm.setAutonomyGlobalPause(it) },
                                        modifier = Modifier.testTag("cc_autonomy_pause_switch"),
                                    )
                                    Text("Emergency Stop", style = MaterialTheme.typography.bodySmall, color = c.badText)
                                    Switch(
                                        checked = autonomyState.emergencyStopped,
                                        onCheckedChange = { stopped ->
                                            vm.setAutonomyEmergencyStop(stopped)
                                            scope.launch { vm.setAutomationEmergencyDisabled(stopped) }
                                        },
                                        modifier = Modifier.testTag("cc_autonomy_stop_switch"),
                                    )
                                }
                            }
                        }
                    }

                    CommandCenterWidgetId.NEXT_BEST_ACTION -> {
                        if (nextAction != null) {
                            LifeosCard(accentBorder = c.accent, backgroundColor = c.focusBg, testTag = "cc_widget_NEXT_BEST_ACTION") {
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
                    }

                    CommandCenterWidgetId.FOCUS_TIMER -> {
                        LifeosCard(
                            backgroundColor = c.surface2,
                            stripeColor = if (timerState.isRunning) c.accent else c.info,
                            testTag = "cc_widget_FOCUS_TIMER",
                        ) {
                            val hrs = timerState.remainingSeconds / 3600
                            val mins = (timerState.remainingSeconds % 3600) / 60
                            val secs = timerState.remainingSeconds % 60
                            val clock = if (hrs > 0) "$hrs:${mins.toString().padStart(2, '0')}:${secs.toString().padStart(2, '0')}"
                            else "${mins.toString().padStart(2, '0')}:${secs.toString().padStart(2, '0')}"
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Eyebrow("FOCUS TIMER")
                                    Text(
                                        text = "$clock · ${timerState.intention.ifBlank { "${timerState.totalMinutes}m Deep Work" }}",
                                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily).tabular(),
                                        color = c.text,
                                    )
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
                    }

                    CommandCenterWidgetId.EMAIL_TRIAGE -> {
                        val activeEmails = remember(emailMessages) { emailMessages.filter { !it.archived } }
                        val importantEmails = remember(activeEmails) { activeEmails.filter { it.isImportant } }
                        val unansweredCount = remember(activeEmails) { activeEmails.count { it.unansweredNeedsReply } }
                        LifeosCard(
                            accentBorder = if (unansweredCount > 0) c.warn else c.line,
                            stripeColor = if (importantEmails.isNotEmpty()) c.warn else c.info,
                            testTag = "cc_widget_EMAIL_TRIAGE",
                        ) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Outlined.Email, contentDescription = "Email Triage", tint = c.accent)
                                    Eyebrow("EMAIL INTELLIGENCE & BRIEFINGS")
                                }
                                StatusPill(
                                    label = if (unansweredCount > 0) "$unansweredCount need reply" else "${importantEmails.size} important",
                                    tone = if (unansweredCount > 0) "warn" else "info",
                                )
                            }
                            if (importantEmails.isNotEmpty()) {
                                val topEmail = importantEmails.first()
                                Text(topEmail.subject, style = MaterialTheme.typography.titleSmall, color = c.text)
                                MutedText("From ${topEmail.senderName.ifBlank { topEmail.senderEmail }} · Score ${topEmail.importanceScore}")
                            } else {
                                MutedText("No urgent triaged emails right now. Connect Gmail/Outlook or paste email text to extract deadlines & tasks.")
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                SecondaryBtn("Open Email Hub", icon = Icons.Outlined.Email, onClick = { onNavigate(Route.IntegrationsCenter) }, testTag = "cc_open_integrations_btn")
                            }
                        }
                    }

                    CommandCenterWidgetId.TIME_BLOCKS -> {
                        val todayBlocks = remember(timeBlocks, today) { timeBlocks.filter { it.dateKey == today } }
                        val todayEvents = remember(externalEvents, today) { externalEvents.filter { it.dateKey == today } }
                        val conflicts = remember(today, tasks, timeBlocks, externalEvents) {
                            EmailIntelligenceEngine.detectScheduleConflicts(today, tasks, timeBlocks, externalEvents)
                        }
                        LifeosCard(
                            accentBorder = if (conflicts.isNotEmpty()) c.warn else c.line,
                            stripeColor = if (conflicts.isNotEmpty()) c.warn else c.accent,
                            testTag = "cc_widget_TIME_BLOCKS",
                        ) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Outlined.CalendarMonth, contentDescription = "Time Blocks", tint = c.accent)
                                    Eyebrow("CALENDAR EVENTS & 90M BLOCKS")
                                }
                                StatusPill(
                                    label = if (conflicts.isNotEmpty()) "${conflicts.size} conflict(s)" else "${todayBlocks.size} blocks · ${todayEvents.size} events",
                                    tone = if (conflicts.isNotEmpty()) "warn" else "accent",
                                )
                            }
                            if (todayBlocks.isNotEmpty()) {
                                todayBlocks.take(2).forEach { blk ->
                                    MutedText("• ${blk.startHour.toString().padStart(2, '0')}:00 ${blk.title} (${blk.durationMinutes}m)")
                                }
                            } else {
                                MutedText("No 90m Ultradian blocks scheduled for today yet.")
                            }
                            if (conflicts.isNotEmpty()) {
                                Text("Conflict: ${conflicts.first().itemA} ↔ ${conflicts.first().itemB}", style = MaterialTheme.typography.bodySmall, color = c.warn)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                SecondaryBtn("Calendar & Blocks", icon = Icons.Outlined.CalendarMonth, onClick = { onNavigate(Route.Calendar) }, testTag = "cc_open_calendar_blocks_btn")
                            }
                        }
                    }

                    CommandCenterWidgetId.PREDICTIVE_PULSE -> {
                        LifeosCard(accentBorder = if (intelligence.alerts.any { it.severity == "bad" }) c.bad else c.line, testTag = "cc_widget_PREDICTIVE_PULSE") {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Eyebrow("INTELLIGENCE DIAGNOSTICS")
                                if (layoutConfig.showMeasuredVsEstimateBadges) StatusPill("Model Estimate", "info")
                            }
                            Text(intelligence.headline, style = MaterialTheme.typography.titleMedium, color = c.text)
                            intelligence.alerts.take(2).forEach { alert ->
                                MutedText("• ${alert.title}: ${alert.recommendedAction}")
                            }
                            if (intelligence.alerts.isEmpty()) {
                                MutedText(intelligence.recommendations.firstOrNull() ?: "All systems nominal.")
                            }
                        }
                    }

                    CommandCenterWidgetId.AUTOMATION_GUARD -> {
                        val armedCount = workflows.count { it.enabled && it.userPermitted }
                        LifeosCard(
                            accentBorder = if (emergencyKilled) c.bad else c.line,
                            backgroundColor = if (emergencyKilled) c.badBg else c.surface,
                            testTag = "cc_widget_AUTOMATION_GUARD",
                        ) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Eyebrow("AUTOMATION GUARD", color = if (emergencyKilled) c.badText else c.accent)
                                    Text(
                                        if (emergencyKilled) "Emergency Kill Switch ON (halted)" else "$armedCount armed workflow(s) · ready",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = c.text,
                                    )
                                }
                                StatusPill(if (emergencyKilled) "HALTED" else "ARMED", if (emergencyKilled) "bad" else "accent")
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                SecondaryBtn(
                                    label = if (emergencyKilled) "Re-Arm Automations" else "Emergency Kill Switch",
                                    onClick = { scope.launch { vm.setAutomationEmergencyDisabled(!emergencyKilled) } },
                                    testTag = "cc_kill_switch_btn",
                                )
                                QuietBtn("Studio", onClick = { onNavigate(Route.AutomationStudio) }, testTag = "cc_open_automation_btn")
                            }
                        }
                    }

                    CommandCenterWidgetId.TODAY_TASKS -> {
                        if (todayOrOverdueTasks.isNotEmpty()) {
                            SectionHeading("Today's Priority Tasks")
                            todayOrOverdueTasks.forEach { t ->
                                LifeosCard(accentBorder = if (isOverdue(t, now)) c.bad else c.line, testTag = "cc_widget_TODAY_TASKS_${t.id}") {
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
                    }

                    CommandCenterWidgetId.TODAY_HABITS -> {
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
                    }

                    CommandCenterWidgetId.GOAL_PROGRESS -> {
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
                    }

                    CommandCenterWidgetId.WEEKLY_TREND -> {
                        LifeosCard(testTag = "cc_widget_WEEKLY_TREND") {
                            Eyebrow("6-WEEK EXECUTION TREND")
                            WeeklyTrendChart(stats = trend)
                        }
                    }

                    CommandCenterWidgetId.SYSTEM_SCORECARDS -> {
                        Eyebrow("SYSTEM SCORECARDS")
                        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                            val twoCol = maxWidth >= 600.dp
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (twoCol) {
                                    scorecards.chunked(2).forEach { pair ->
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            pair.forEach { card ->
                                                LifeosCard(
                                                    onClick = { onNavigate(card.route) },
                                                    stripeColor = when (card.tone) {
                                                        "accent" -> c.accent
                                                        "bad" -> c.bad
                                                        "info" -> c.info
                                                        else -> c.line
                                                    },
                                                    modifier = Modifier.weight(1f).testTag(card.tag),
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
                                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                                        }
                                    }
                                } else {
                                    scorecards.forEach { card ->
                                        LifeosCard(
                                            onClick = { onNavigate(card.route) },
                                            stripeColor = when (card.tone) {
                                                "accent" -> c.accent
                                                "bad" -> c.bad
                                                "info" -> c.info
                                                else -> c.line
                                            },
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


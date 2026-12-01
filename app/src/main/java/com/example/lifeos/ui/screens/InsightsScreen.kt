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
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Share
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.lifeos.domain.AnalyticsTimeframe
import com.example.lifeos.domain.PaceStatus
import com.example.lifeos.domain.WEEKDAY_NAMES
import com.example.lifeos.domain.bestCompletionHour
import com.example.lifeos.domain.bestWeekdays
import com.example.lifeos.domain.buildMomentumSeries
import com.example.lifeos.domain.computeAnalyticsDashboard
import com.example.lifeos.domain.forecastGoal
import com.example.lifeos.domain.goalBurnUp
import com.example.lifeos.domain.habitHeatmap
import com.example.lifeos.domain.habitStreaks
import com.example.lifeos.domain.overallProgress
import com.example.lifeos.domain.weeklyDigest
import com.example.lifeos.domain.weeklyTrend
import com.example.lifeos.ui.components.BurnUpChart
import com.example.lifeos.ui.components.DonutBreakdownChart
import com.example.lifeos.ui.components.DonutSlice
import com.example.lifeos.ui.components.EmptyState
import com.example.lifeos.ui.components.Eyebrow
import com.example.lifeos.ui.components.FilterChipPill
import com.example.lifeos.ui.components.HabitHeatmap
import com.example.lifeos.ui.components.LifeosCard
import com.example.lifeos.ui.components.LifeosScrollScreen
import com.example.lifeos.ui.components.LifeosTopBar
import com.example.lifeos.ui.components.MetricTile
import com.example.lifeos.ui.components.MultiSeriesMomentumChart
import com.example.lifeos.ui.components.MutedText
import com.example.lifeos.ui.components.PrimaryBtn
import com.example.lifeos.ui.components.RadialScoreGauge
import com.example.lifeos.ui.components.SecondaryBtn
import com.example.lifeos.ui.components.SectionHeader
import com.example.lifeos.ui.components.StatusPill
import com.example.lifeos.ui.components.WeekdayBars
import com.example.lifeos.ui.components.WeeklyTrendChart
import com.example.lifeos.ui.navigation.Route
import com.example.lifeos.ui.theme.LocalLifeosColors
import com.example.lifeos.ui.theme.tabular
import com.example.lifeos.ui.viewmodel.LifeosViewModel
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun InsightsScreen(
    vm: LifeosViewModel,
    onNavigate: (Route) -> Unit,
    onBack: () -> Unit,
) {
    val c = LocalLifeosColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val goals by vm.goals.collectAsStateWithLifecycle()
    val tasks by vm.tasks.collectAsStateWithLifecycle()
    val evidence by vm.evidence.collectAsStateWithLifecycle()
    val checkins by vm.checkins.collectAsStateWithLifecycle()
    val habits by vm.habits.collectAsStateWithLifecycle()
    val habitLogs by vm.habitLogs.collectAsStateWithLifecycle()
    val focusSessions by vm.focusSessions.collectAsStateWithLifecycle()
    val financeEntries by vm.financeEntries.collectAsStateWithLifecycle()
    val wellbeingEntries by vm.wellbeingEntries.collectAsStateWithLifecycle()

    var timeframe by remember { mutableStateOf(AnalyticsTimeframe.WEEKLY) }
    val now = remember { System.currentTimeMillis() }
    val dashboard = remember(timeframe, goals, tasks, evidence, habits, habitLogs, focusSessions, financeEntries, wellbeingEntries, now) {
        computeAnalyticsDashboard(
            timeframe = timeframe, goals = goals, tasks = tasks, evidence = evidence,
            habits = habits, habitLogs = habitLogs, focusSessions = focusSessions,
            financeEntries = financeEntries, wellbeingEntries = wellbeingEntries, nowMillis = now,
        )
    }

    val activeGoals = remember(goals) { goals.filter { it.status == "active" } }
    val burns = remember(activeGoals, evidence, tasks, now) {
        activeGoals.map { it to goalBurnUp(it, evidence, tasks, now) }
    }
    val summary = remember(burns) { overallProgress(burns.map { it.second }) }
    val digest = remember(goals, tasks, evidence, checkins, habits, habitLogs, now) {
        weeklyDigest(goals, tasks, evidence, checkins, habits, habitLogs, now)
    }
    val momentum = remember(tasks, habitLogs, focusSessions, wellbeingEntries, now) {
        buildMomentumSeries(14, tasks, habitLogs, focusSessions, wellbeingEntries, now)
    }
    val heatmap = remember(habitLogs, habits, now) {
        habitHeatmap(habitLogs, habits.count { it.active }.coerceAtLeast(1), 14, now)
    }
    val streaks = remember(habitLogs, now) { habitStreaks(habitLogs, now) }
    val weekdays = remember(habitLogs, now) { bestWeekdays(habitLogs, now, 12) }
    val trend = remember(tasks, habitLogs, checkins, now) { weeklyTrend(tasks, habitLogs, checkins, 8, now) }
    val bestHour = remember(tasks, habitLogs) { bestCompletionHour(tasks, habitLogs) }

    val activitySlices = remember(tasks, habitLogs, focusSessions, checkins, wellbeingEntries) {
        listOf(
            DonutSlice("Tasks Done", tasks.count { it.status == "completed" }.toDouble(), c.accent),
            DonutSlice("Habit Logs", habitLogs.size.toDouble(), c.info),
            DonutSlice("Focus Sprints", focusSessions.size.toDouble(), c.warn),
            DonutSlice("Goal Check-ins", checkins.size.toDouble(), c.chartPalette.getOrElse(3) { c.accentDim }),
            DonutSlice("Wellbeing", wellbeingEntries.size.toDouble(), c.chartPalette.getOrElse(4) { c.bad }),
        )
    }
    val totalActions = activitySlices.sumOf { it.value.toInt() }

    Scaffold(
        containerColor = c.bg,
        topBar = { LifeosTopBar(title = "Insights & Analytics", subtitle = "Database-backed OS telemetry", onBack = onBack) },
    ) { padding ->
        LifeosScrollScreen(modifier = Modifier.fillMaxSize().padding(padding), maxContentWidth = 840.dp) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AnalyticsTimeframe.entries.forEach { tf ->
                    FilterChipPill(
                        label = tf.label,
                        selected = timeframe == tf,
                        onClick = { timeframe = tf },
                        testTag = "insights_tf_${tf.name.lowercase()}",
                    )
                }
            }

            // Database-backed Operating Score & Bento KPI Metrics
            LifeosCard(accentBorder = c.accent, elevated = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadialScoreGauge(percent = dashboard.operatingScore, label = "OS Score", size = 104.dp)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Eyebrow("${timeframe.label.uppercase()} OPERATING ANALYTICS")
                        Text(dashboard.periodLabel, style = MaterialTheme.typography.titleMedium, color = c.text)
                        MutedText("Goal Velocity: ${dashboard.goalVelocityPct}% · Focus ${dashboard.actualFocusMinutes}m / ${dashboard.plannedMinutes}m plan")
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricTile("Daily Exec", "${dashboard.dailyExecutionPct}%", accentColor = c.accent, modifier = Modifier.weight(1f))
                    MetricTile("Completion", "${dashboard.completionRatePct}%", accentColor = c.info, modifier = Modifier.weight(1f))
                    MetricTile("Habits", "${dashboard.habitConsistencyPct}%", accentColor = c.warn, modifier = Modifier.weight(1f))
                }
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    StatusPill("${dashboard.completedTasksInPeriod} done", "accent")
                    StatusPill("${dashboard.overdueTasksCount} overdue", if (dashboard.overdueTasksCount > 0) "bad" else "neutral")
                    val deltaSign = if (dashboard.productivityDeltaPct >= 0) "+" else ""
                    StatusPill("Trend $deltaSign${dashboard.productivityDeltaPct}%", if (dashboard.productivityDeltaPct >= 0) "accent" else "warn")
                }
                val fin = dashboard.financeSummary
                MutedText(
                    "Period finance (${fin.currency}): Net ${fin.netCashFlow.roundToInt()} · Income ${fin.totalIncome.roundToInt()} · Expenses ${fin.totalExpenses.roundToInt()} · Savings ${fin.savingsRatePct}%",
                )
                if (!dashboard.hasSufficientData) {
                    MutedText("Not enough historical data yet. Complete tasks, habits, or focus sprints to populate trends.")
                }
            }

            // Activity Distribution Donut
            LifeosCard {
                Eyebrow("ACTIVITY MIX ACROSS MODULES")
                DonutBreakdownChart(
                    slices = activitySlices,
                    centerTitle = "Actions",
                    centerValue = "$totalActions",
                    testTag = "insights_donut_chart",
                )
            }

            LifeosCard(accentBorder = c.accentDim) {
                Eyebrow("WEEKLY DIGEST")
                Text(digest.headline, style = MaterialTheme.typography.titleLarge, color = c.text)
                MutedText(
                    "Tasks finished: ${digest.tasksDone} (prev ${digest.tasksDonePrev}) · Habit check-ins: ${digest.habitCheckins} (prev ${digest.habitCheckinsPrev}) · Consistency: ${digest.consistencyPct}%",
                )
                digest.wins.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium, color = c.accent) }
                digest.risks.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium, color = c.warn) }
                if (digest.actions.isNotEmpty()) {
                    Eyebrow("SUGGESTED NEXT MOVES")
                    digest.actions.forEach { act ->
                        LifeosCard(
                            backgroundColor = c.surface2,
                            onClick = {
                                when {
                                    act.goalId != null -> onNavigate(Route.GoalDetail(act.goalId))
                                    act.habitId != null -> onNavigate(Route.Habits)
                                    else -> onNavigate(Route.Planner)
                                }
                            },
                        ) {
                            Text(act.text, style = MaterialTheme.typography.bodyMedium, color = c.text)
                        }
                    }
                }
            }

            LifeosCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadialScoreGauge(percent = summary.actualPct, label = "Avg Pace", size = 104.dp)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Eyebrow("PORTFOLIO PACE")
                        Text("${summary.actualPct}% actual vs ${summary.expectedPct}% expected", style = MaterialTheme.typography.titleMedium.tabular(), color = c.text)
                        MutedText("${summary.measured}/${summary.goals} active goals measured")
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            StatusPill("${summary.ahead} ahead", "accent")
                            StatusPill("${summary.behind} behind", "bad")
                            StatusPill("${summary.done} done", "info")
                        }
                    }
                }
            }

            LifeosCard(accentBorder = c.accentDim) {
                Eyebrow("14-DAY MOMENTUM & ENERGY CORRELATION")
                MultiSeriesMomentumChart(points = momentum)
            }

            SectionHeader("Goal burn-up & forecasts", subtitle = "${burns.size} active goal${if (burns.size == 1) "" else "s"}")
            if (burns.isEmpty()) {
                EmptyState("No active goals", "Create an active goal with a target date to view burn-up trajectories.")
            } else {
                burns.forEach { (goal, burn) ->
                    val forecast = forecastGoal(burn, now)
                    val tone = when (burn.status) {
                        PaceStatus.AHEAD, PaceStatus.DONE -> "accent"
                        PaceStatus.ON_TRACK -> "info"
                        PaceStatus.BEHIND -> "bad"
                        PaceStatus.NO_DATA -> "neutral"
                    }
                    LifeosCard(onClick = { onNavigate(Route.GoalDetail(goal.id)) }, testTag = "insight_goal_${goal.id}") {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(goal.title, style = MaterialTheme.typography.titleMedium, color = c.text, modifier = Modifier.weight(1f))
                            StatusPill(label = burn.label, tone = tone)
                        }
                        BurnUpChart(burn = burn)
                        MutedText(forecast.message)
                    }
                }
            }

            LifeosCard {
                Eyebrow("HABIT CONSISTENCY (14 WEEKS)")
                MutedText("Current streak: ${streaks.current} days · Longest streak: ${streaks.longest} days")
                HabitHeatmap(grid = heatmap)
            }

            LifeosCard {
                Eyebrow("STRONGEST WEEKDAYS (LAST 12 WEEKS)")
                WeekdayBars(counts = weekdays.counts, bestIndex = weekdays.bestIndex)
                val bestName = weekdays.bestIndex?.let { WEEKDAY_NAMES.getOrNull(it) }
                if (bestName != null) MutedText("Peak check-in day: $bestName")
            }

            LifeosCard {
                Eyebrow("8-WEEK STACKED EXECUTION TREND")
                WeeklyTrendChart(stats = trend)
            }

            if (bestHour != null) {
                LifeosCard {
                    Eyebrow("SMART REMINDER SUGGESTION")
                    Text(
                        "You complete most work around ${bestHour.hour.toString().padStart(2, '0')}:00 (${bestHour.samples} recent completions).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.text,
                    )
                    PrimaryBtn(
                        label = "Schedule daily ${bestHour.hour.toString().padStart(2, '0')}:00 nudge",
                        icon = Icons.Outlined.NotificationsActive,
                        onClick = {
                            scope.launch {
                                vm.addReminder("LIFEOS Peak Hour Check-in", null, bestHour.hour, 0, "daily")
                                vm.showMessage("Daily ${bestHour.hour}:00 reminder scheduled.")
                            }
                        },
                        testTag = "insight_schedule_best_hour",
                    )
                }
            }

            LifeosCard {
                Eyebrow("EXPORT DATA")
                MutedText("Share an RFC 4180 CSV spreadsheet of all goals, tasks, evidence, and habit check-ins.")
                SecondaryBtn(
                    label = "Share CSV report",
                    icon = Icons.Outlined.Share,
                    onClick = {
                        vm.shareCsvExport()?.let { intent ->
                            context.startActivity(android.content.Intent.createChooser(intent, "Export LIFEOS CSV"))
                        }
                    },
                    testTag = "insight_export_csv_btn",
                )
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

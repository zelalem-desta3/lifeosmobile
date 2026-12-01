package com.example.lifeos.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.lifeos.domain.Goal
import com.example.lifeos.domain.IntelligenceReport
import com.example.lifeos.domain.LifeRpgProfile
import com.example.lifeos.domain.Reminder
import com.example.lifeos.domain.TaskItem
import com.example.lifeos.domain.TodayLayoutConfig
import com.example.lifeos.domain.TodayWidgetId
import com.example.lifeos.timer.FocusTimerState
import com.example.lifeos.ui.components.Eyebrow
import com.example.lifeos.ui.components.LifeosCard
import com.example.lifeos.ui.components.MetricTile
import com.example.lifeos.ui.components.ModuleIconBadge
import com.example.lifeos.ui.components.MutedText
import com.example.lifeos.ui.components.ProgressBar
import com.example.lifeos.ui.components.QuietBtn
import com.example.lifeos.ui.components.SecondaryBtn
import com.example.lifeos.ui.components.StatusPill
import com.example.lifeos.ui.navigation.Route
import com.example.lifeos.ui.theme.JetBrainsMonoFamily
import com.example.lifeos.ui.theme.LocalLifeosColors
import com.example.lifeos.ui.theme.tabular

/**
 * Top Obsidian Command Header for Home Screen:
 * LIFEOS X brand identity, live OS status, RPG level pill, greeting, date & quick OS controls.
 */
@Composable
internal fun TodayOsCommandHeader(
    dateHeader: String,
    greeting: String,
    activeGoalsCount: Int,
    habitsLeftCount: Int,
    focusMinutesToday: Int,
    overdueCount: Int,
    focusRunning: Boolean,
    rpgProfile: LifeRpgProfile,
    onVoiceClick: () -> Unit,
    onSearchClick: () -> Unit,
    onCustomizeClick: () -> Unit,
    onRpgClick: () -> Unit,
) {
    val c = LocalLifeosColors.current
    val statusText = when {
        focusRunning -> "FOCUS ACTIVE"
        overdueCount > 0 -> "TRIAGE NEEDED"
        else -> "CORE OPTIMAL"
    }
    val statusTone = when {
        focusRunning -> "accent"
        overdueCount > 0 -> "warn"
        else -> "accent"
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("today_os_hero_header"),
        shape = RoundedCornerShape(18.dp),
        color = c.heroStart,
        border = BorderStroke(1.dp, c.accent.copy(alpha = if (c.isDark) 0.34f else 0.25f)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(c.heroStart, c.heroEnd),
                    ),
                )
                .drawBehind {
                    // Subtle telemetry orbital lines & electric cyan corner luminescence
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(c.accent.copy(alpha = 0.20f), Color.Transparent),
                            center = Offset(size.width * 0.92f, size.height * 0.14f),
                            radius = size.width * 0.55f,
                        ),
                        center = Offset(size.width * 0.92f, size.height * 0.14f),
                        radius = size.width * 0.55f,
                    )
                    drawCircle(
                        color = c.accent.copy(alpha = 0.08f),
                        radius = size.width * 0.34f,
                        center = Offset(size.width * 0.92f, size.height * 0.14f),
                        style = Stroke(width = 1.dp.toPx()),
                    )
                    drawCircle(
                        color = c.secondary.copy(alpha = 0.07f),
                        radius = size.width * 0.22f,
                        center = Offset(size.width * 0.92f, size.height * 0.14f),
                        style = Stroke(width = 1.dp.toPx()),
                    )
                }
                .padding(16.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Row 1: OS Brand Identity & Action Controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(c.accent.copy(alpha = 0.16f))
                                .clickable { onRpgClick() },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "LX",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = c.accent,
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(if (overdueCount > 0 && !focusRunning) c.warn else c.accent),
                                )
                                Text(
                                    text = "LIFEOS X",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                )
                                StatusPill(label = statusText, tone = statusTone)
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = Color.White.copy(alpha = 0.07f),
                                border = BorderStroke(0.8.dp, c.accent.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable(onClick = onRpgClick)
                                    .testTag("today_rpg_hud"),
                            ) {
                                Text(
                                    text = "LVL ${rpgProfile.level} · ${rpgProfile.totalXp} XP · ${rpgProfile.rankTitle}",
                                    style = MaterialTheme.typography.labelSmall.tabular(),
                                    color = c.accent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onVoiceClick,
                            modifier = Modifier.size(48.dp).testTag("today_voice_btn"),
                        ) {
                            Icon(Icons.Outlined.Mic, contentDescription = "Voice Command", tint = c.accent)
                        }
                        IconButton(
                            onClick = onSearchClick,
                            modifier = Modifier.size(48.dp).testTag("today_search_btn"),
                        ) {
                            Icon(Icons.Outlined.Search, contentDescription = "Global Search", tint = Color.White.copy(alpha = 0.90f))
                        }
                        IconButton(
                            onClick = onCustomizeClick,
                            modifier = Modifier.size(48.dp).testTag("today_customize_btn"),
                        ) {
                            Icon(Icons.Outlined.Tune, contentDescription = "Customize Today Widgets", tint = Color.White.copy(alpha = 0.90f))
                        }
                    }
                }

                // Row 2: Personalized Greeting, Date & Context Telemetry
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Eyebrow(
                        text = "$dateHeader · PERSONAL COMMAND",
                        color = c.accent,
                    )
                    Text(
                        text = "$greeting.",
                        style = MaterialTheme.typography.displaySmall,
                        color = Color.White,
                    )
                    Text(
                        text = "$activeGoalsCount active goals · $habitsLeftCount habits left · ${focusMinutesToday}m deep work",
                        style = MaterialTheme.typography.bodyMedium.tabular(),
                        color = Color.White.copy(alpha = 0.78f),
                    )
                }
            }
        }
    }
}

@Composable
internal fun TodayBentoMetricsRow(
    tasksDoneToday: Int,
    openTasksCount: Int,
    habitsDoneToday: Int,
    dueHabitsCount: Int,
    focusMinutesToday: Int,
    activeGoalsCount: Int,
    onNavigate: (Route) -> Unit,
) {
    val c = LocalLifeosColors.current
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val wide = maxWidth >= 600.dp
        if (wide) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricTile("Missions", "$tasksDoneToday", deltaText = "$openTasksCount open", icon = Icons.Outlined.CheckCircle, accentColor = c.accent, onClick = { onNavigate(Route.Planner) }, modifier = Modifier.weight(1f), testTag = "today_kpi_tasks")
                MetricTile("Habits", "$habitsDoneToday/$dueHabitsCount", deltaText = if (dueHabitsCount > 0 && habitsDoneToday >= dueHabitsCount) "All clear" else "Due today", deltaPositive = dueHabitsCount > 0 && habitsDoneToday >= dueHabitsCount, icon = Icons.Outlined.Repeat, accentColor = c.secondary, onClick = { onNavigate(Route.Habits) }, modifier = Modifier.weight(1f), testTag = "today_kpi_habits")
                MetricTile("Focus", "${focusMinutesToday}m", deltaText = "Deep work", icon = Icons.Outlined.Timer, accentColor = c.info, onClick = { onNavigate(Route.FocusTimer) }, modifier = Modifier.weight(1f), testTag = "today_kpi_focus")
                MetricTile("Goals", "$activeGoalsCount", deltaText = "Active", icon = Icons.Outlined.Flag, accentColor = c.warn, onClick = { onNavigate(Route.Goals) }, modifier = Modifier.weight(1f), testTag = "today_kpi_goals")
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricTile("Missions", "$tasksDoneToday", deltaText = "$openTasksCount open", icon = Icons.Outlined.CheckCircle, accentColor = c.accent, onClick = { onNavigate(Route.Planner) }, modifier = Modifier.weight(1f), testTag = "today_kpi_tasks")
                    MetricTile("Habits", "$habitsDoneToday/$dueHabitsCount", deltaText = if (dueHabitsCount > 0 && habitsDoneToday >= dueHabitsCount) "All clear" else "Due today", deltaPositive = dueHabitsCount > 0 && habitsDoneToday >= dueHabitsCount, icon = Icons.Outlined.Repeat, accentColor = c.secondary, onClick = { onNavigate(Route.Habits) }, modifier = Modifier.weight(1f), testTag = "today_kpi_habits")
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricTile("Focus", "${focusMinutesToday}m", deltaText = "Deep work", icon = Icons.Outlined.Timer, accentColor = c.info, onClick = { onNavigate(Route.FocusTimer) }, modifier = Modifier.weight(1f), testTag = "today_kpi_focus")
                    MetricTile("Goals", "$activeGoalsCount", deltaText = "Active", icon = Icons.Outlined.Flag, accentColor = c.warn, onClick = { onNavigate(Route.Goals) }, modifier = Modifier.weight(1f), testTag = "today_kpi_goals")
                }
            }
        }
    }
}

@Composable
internal fun TodayQuickModuleTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    val c = LocalLifeosColors.current
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(13.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(13.dp),
        color = c.surfaceElevated,
        border = BorderStroke(1.dp, tint.copy(alpha = if (c.isDark) 0.25f else 0.18f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ModuleIconBadge(icon = icon, tint = tint, size = 36.dp)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = c.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = c.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
internal fun TodayCustomizePanel(
    layoutConfig: TodayLayoutConfig,
    onToggleWidget: (TodayWidgetId) -> Unit,
    onMoveWidget: (TodayWidgetId, Boolean) -> Unit,
    onReset: () -> Unit,
    onDone: () -> Unit,
) {
    val c = LocalLifeosColors.current
    val allInOrder = layoutConfig.orderedWidgets + TodayWidgetId.entries.filter { it !in layoutConfig.orderedWidgets }
    LifeosCard(accentBorder = c.accent, elevated = true, testTag = "today_customize_panel") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Eyebrow("CUSTOMIZE COMMAND DECK")
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                QuietBtn("Reset", onReset, testTag = "today_customize_reset")
                QuietBtn("Done", onDone, testTag = "today_customize_done")
            }
        }
        allInOrder.forEach { widget ->
            val visible = widget !in layoutConfig.hiddenWidgets
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = visible,
                        onCheckedChange = { onToggleWidget(widget) },
                        modifier = Modifier.testTag("today_vis_${widget.name}"),
                    )
                    Text(
                        text = widget.title,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (visible) c.text else c.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    QuietBtn("Up", { onMoveWidget(widget, true) }, testTag = "today_up_${widget.name}")
                    QuietBtn("Dn", { onMoveWidget(widget, false) }, testTag = "today_down_${widget.name}")
                }
            }
        }
    }
}

@Composable
internal fun TodayLiveFocusCard(
    timerState: FocusTimerState,
    onToggleRun: () -> Unit,
    onOpenTimer: () -> Unit,
) {
    val c = LocalLifeosColors.current
    val hrs = timerState.remainingSeconds / 3600
    val mins = (timerState.remainingSeconds % 3600) / 60
    val secs = timerState.remainingSeconds % 60
    val clock = if (hrs > 0) "$hrs:${mins.toString().padStart(2, '0')}:${secs.toString().padStart(2, '0')}"
    else "${mins.toString().padStart(2, '0')}:${secs.toString().padStart(2, '0')}"
    val totalSecs = (timerState.totalMinutes * 60).coerceAtLeast(1)
    val elapsedFrac = ((totalSecs - timerState.remainingSeconds).toFloat() / totalSecs.toFloat()).coerceIn(0f, 1f)

    LifeosCard(
        stripeColor = if (timerState.isRunning) c.accent else c.info,
        elevated = timerState.isRunning,
        contentPadding = PaddingValues(14.dp),
        testTag = "today_live_focus_card",
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ModuleIconBadge(
                    icon = Icons.Outlined.Timer,
                    tint = if (timerState.isRunning) c.accent else c.info,
                    containerColor = if (timerState.isRunning) c.accentSoft else c.infoBg,
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Eyebrow(if (timerState.isRunning) "FOCUS REACTOR ACTIVE" else "FOCUS TIMER READY", color = if (timerState.isRunning) c.accent else c.info)
                    Text(
                        text = clock,
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                        ).tabular(),
                        color = c.text,
                    )
                    MutedText(timerState.intention.ifBlank { "${timerState.totalMinutes}m Deep Work Sprint" })
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                SecondaryBtn(
                    label = if (timerState.isRunning) "Pause" else "Start",
                    icon = if (timerState.isRunning) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                    onClick = onToggleRun,
                    testTag = "today_focus_toggle_btn",
                )
                QuietBtn("Rooms", onClick = onOpenTimer, testTag = "today_focus_open_btn")
            }
        }
        ProgressBar(
            fraction = elapsedFrac,
            color = if (timerState.isRunning) c.accent else c.info,
        )
    }
}

@Composable
internal fun TodayAlertsCard(
    overdueCount: Int,
    pendingProposalsCount: Int,
    report: IntelligenceReport,
    onOpenPlanner: () -> Unit,
    onOpenCoach: () -> Unit,
) {
    val c = LocalLifeosColors.current
    val primaryAlert = report.alerts.firstOrNull()
    if (overdueCount == 0 && pendingProposalsCount == 0 && primaryAlert == null) return

    val urgent = overdueCount > 0 || primaryAlert?.severity == "bad"
    LifeosCard(
        stripeColor = if (urgent) c.bad else c.warn,
        backgroundColor = if (urgent) c.badBg else c.warnBg,
        testTag = "today_alerts_card",
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.WarningAmber,
                    contentDescription = "Attention required",
                    tint = if (urgent) c.badText else c.warn,
                    modifier = Modifier.size(18.dp),
                )
                Eyebrow("SYSTEM ALERTS", color = if (urgent) c.badText else c.warn)
            }
            StatusPill(
                label = "${overdueCount + pendingProposalsCount + report.alerts.size} active",
                tone = if (urgent) "bad" else "warn",
            )
        }
        if (overdueCount > 0) {
            Text(
                text = "$overdueCount overdue task${if (overdueCount == 1) "" else "s"} need triage or rescheduling.",
                style = MaterialTheme.typography.bodyMedium,
                color = c.text,
            )
        }
        if (pendingProposalsCount > 0) {
            Text(
                text = "$pendingProposalsCount pending AI Coach action proposal${if (pendingProposalsCount == 1) "" else "s"} awaiting approval.",
                style = MaterialTheme.typography.bodyMedium,
                color = c.text,
            )
        }
        primaryAlert?.let { alert ->
            MutedText("${alert.title}: ${alert.recommendedAction}")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (overdueCount > 0) QuietBtn("Review Planner", onClick = onOpenPlanner, testTag = "today_alerts_planner_btn")
            if (pendingProposalsCount > 0 || primaryAlert != null) QuietBtn("Open AI Core", onClick = onOpenCoach, testTag = "today_alerts_coach_btn")
        }
    }
}

@Composable
internal fun TodayAiBriefCard(
    report: IntelligenceReport,
    onOpenCoach: () -> Unit,
    onOpenAgents: () -> Unit,
    onOpenMissionControl: () -> Unit = {},
) {
    val c = LocalLifeosColors.current
    LifeosCard(
        stripeColor = c.info,
        elevated = true,
        testTag = "today_ai_brief_summary_card",
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = c.info, modifier = Modifier.size(18.dp))
                Eyebrow("AI INTELLIGENCE BRIEFING", color = c.info)
            }
            StatusPill("Live Context", tone = "info")
        }
        Text(text = report.headline, style = MaterialTheme.typography.titleMedium, color = c.text)
        MutedText(report.recommendations.firstOrNull() ?: "Execute your top priority mission before mid-afternoon.")
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            QuietBtn("AI Coach", onClick = onOpenCoach, testTag = "today_brief_coach_btn")
            QuietBtn("Council", onClick = onOpenAgents, testTag = "today_brief_agents_btn")
            QuietBtn("Mission HUD", onClick = onOpenMissionControl, testTag = "today_brief_mc_btn")
        }
    }
}

@Composable
internal fun TodayUpcomingAgendaCard(
    todayKey: String,
    tasks: List<TaskItem>,
    goals: List<Goal>,
    reminders: List<Reminder>,
    onOpenCalendar: () -> Unit,
) {
    val c = LocalLifeosColors.current
    val upcomingTasks = tasks
        .filter { (it.status == "not_started" || it.status == "in_progress") && !it.dueAt.isNullOrBlank() }
        .sortedBy { it.dueAt }
        .take(3)
    val upcomingGoals = goals
        .filter { it.status == "active" && !it.targetDate.isNullOrBlank() && it.targetDate >= todayKey }
        .sortedBy { it.targetDate }
        .take(2)
    val activeReminders = reminders.filter { !it.cancelled }.take(2)

    LifeosCard(testTag = "today_agenda_card") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.CalendarMonth, contentDescription = null, tint = c.accent, modifier = Modifier.size(18.dp))
                Eyebrow("UPCOMING ACTIVITIES & DEADLINES")
            }
            QuietBtn("Calendar", onClick = onOpenCalendar, testTag = "today_agenda_calendar_btn")
        }
        if (upcomingTasks.isEmpty() && upcomingGoals.isEmpty() && activeReminders.isEmpty()) {
            MutedText("No scheduled deadlines on the horizon. Open Calendar to block time.")
        } else {
            upcomingTasks.forEach { task ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(if ((task.dueAt ?: "") < todayKey) c.bad else c.accent),
                        )
                        Text(
                            text = task.title,
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.size(8.dp))
                    StatusPill(task.dueAt?.take(10) ?: "Soon", tone = if ((task.dueAt ?: "") < todayKey) "bad" else "neutral")
                }
            }
            upcomingGoals.forEach { goal ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Goal target: ${goal.title}",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.sub,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    StatusPill(goal.targetDate?.take(10) ?: "", tone = "info")
                }
            }
            activeReminders.forEach { rem ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Outlined.NotificationsActive, contentDescription = null, tint = c.warn, modifier = Modifier.size(14.dp))
                        Text(rem.title, style = MaterialTheme.typography.bodySmall, color = c.sub, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    StatusPill(rem.fireAt.take(16), tone = "warn")
                }
            }
        }
    }
}

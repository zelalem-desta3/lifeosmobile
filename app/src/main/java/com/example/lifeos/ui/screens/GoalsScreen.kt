package com.example.lifeos.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.lifeos.domain.diagnoseGoal
import com.example.lifeos.domain.outcomePercent
import com.example.lifeos.ui.components.EmptyState
import com.example.lifeos.ui.components.Eyebrow
import com.example.lifeos.ui.components.FilterChipPill
import com.example.lifeos.ui.components.LifeosCard
import com.example.lifeos.ui.components.LifeosScrollScreen
import com.example.lifeos.ui.components.LifeosSearchBar
import com.example.lifeos.ui.components.MetricTile
import com.example.lifeos.ui.components.MutedText
import com.example.lifeos.ui.components.PrimaryBtn
import com.example.lifeos.ui.components.ProgressBar
import com.example.lifeos.ui.components.StatusPill
import com.example.lifeos.ui.components.TitleText
import com.example.lifeos.ui.navigation.Route
import com.example.lifeos.ui.theme.JetBrainsMonoFamily
import com.example.lifeos.ui.theme.LocalLifeosColors
import com.example.lifeos.ui.theme.tabular
import com.example.lifeos.ui.viewmodel.LifeosViewModel

@Composable
fun GoalsScreen(
    vm: LifeosViewModel,
    onNavigate: (Route) -> Unit,
) {
    val c = LocalLifeosColors.current
    val goals by vm.goals.collectAsStateWithLifecycle()
    val tasks by vm.tasks.collectAsStateWithLifecycle()
    val checkins by vm.checkins.collectAsStateWithLifecycle()

    var filter by remember { mutableStateOf("active") }
    var search by remember { mutableStateOf("") }

    val activeCount = remember(goals) { goals.count { it.status == "active" } }
    val completedCount = remember(goals) { goals.count { it.status == "completed" } }
    val healthyCount = remember(goals, tasks, checkins) {
        goals.count { g ->
            g.status == "active" && diagnoseGoal(g, tasks.filter { it.goalId == g.id }, checkins.filter { it.goalId == g.id }).healthy
        }
    }

    val filtered = remember(goals, filter, search) {
        goals.filter { g ->
            val matchStatus = when (filter) {
                "all" -> true
                "active" -> g.status == "active" || g.status == "paused"
                else -> g.status == filter
            }
            val matchText = search.isBlank() ||
                g.title.contains(search, ignoreCase = true) ||
                g.category.contains(search, ignoreCase = true)
            matchStatus && matchText
        }
    }

    LifeosScrollScreen(maxContentWidth = 840.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TitleText("Goals")
            PrimaryBtn(
                label = "New goal",
                icon = Icons.Outlined.Add,
                onClick = { onNavigate(Route.NewGoal) },
                testTag = "goals_new_button",
            )
        }

        // Portfolio Bento KPI Summary
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MetricTile("Active", "$activeCount", icon = Icons.Outlined.Flag, accentColor = c.accent, modifier = Modifier.weight(1f))
            MetricTile("Healthy", "$healthyCount/$activeCount", icon = Icons.Outlined.TrendingUp, accentColor = c.info, modifier = Modifier.weight(1f))
            MetricTile("Completed", "$completedCount", icon = Icons.Outlined.CheckCircle, accentColor = c.accent, modifier = Modifier.weight(1f))
        }

        LifeosSearchBar(
            query = search,
            onQueryChange = { search = it },
            placeholder = "Filter goals by title or category…",
            testTag = "goals_search_input",
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf("active" to "Active", "completed" to "Completed", "archived" to "Archived", "all" to "All")
                .forEach { (key, label) ->
                    FilterChipPill(
                        label = label,
                        selected = filter == key,
                        onClick = { filter = key },
                        testTag = "goals_filter_$key",
                    )
                }
        }

        if (filtered.isEmpty()) {
            EmptyState(
                title = "No $filter goals",
                hint = "Create a goal with a clear outcome, milestones, and measurable evidence.",
                icon = Icons.Outlined.Flag,
                actionLabel = "Create goal",
                onAction = { onNavigate(Route.NewGoal) },
            )
        } else {
            filtered.forEach { goal ->
                val ownTasks = tasks.filter { it.goalId == goal.id }
                val ownCheckins = checkins.filter { it.goalId == goal.id }
                val diag = diagnoseGoal(goal, ownTasks, ownCheckins)
                val pct = outcomePercent(goal)
                val stripe = when {
                    goal.status == "completed" -> c.accent
                    !diag.healthy -> c.warn
                    goal.priority == "critical" -> c.bad
                    else -> c.info
                }
                LifeosCard(
                    onClick = { onNavigate(Route.GoalDetail(goal.id)) },
                    stripeColor = stripe,
                    modifier = Modifier.testTag("goal_card_${goal.id}"),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Eyebrow(goal.category)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (!diag.healthy) StatusPill("Attention", tone = "warn")
                            StatusPill(
                                label = goal.status.replaceFirstChar { it.uppercase() },
                                tone = if (goal.status == "completed") "accent" else "neutral",
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = goal.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = c.text,
                            modifier = Modifier.weight(1f),
                        )
                        if (pct != null) {
                            Text(
                                text = "${pct.toInt()}%",
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily).tabular(),
                                color = c.accent,
                            )
                        }
                    }
                    goal.description?.takeIf { it.isNotBlank() }?.let {
                        MutedText(it.take(140))
                    }
                    if (pct != null) {
                        ProgressBar((pct / 100.0).toFloat())
                        MutedText(
                            "${goal.outcome?.currentValue ?: 0} / ${goal.outcome?.targetValue} ${goal.outcome?.unit.orEmpty()} (${pct.toInt()}%)",
                        )
                    } else {
                        val doneCount = ownTasks.count { it.status == "completed" }
                        MutedText(
                            listOfNotNull(
                                if (ownTasks.isNotEmpty()) "$doneCount/${ownTasks.size} tasks" else null,
                                goal.targetDate?.take(10)?.let { "Target $it" },
                            ).joinToString(" · ").ifEmpty { "Tap to add milestones & tasks" },
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

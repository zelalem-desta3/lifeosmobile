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
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.lifeos.domain.TwinAssumptions
import com.example.lifeos.domain.TwinScenarioDomain
import com.example.lifeos.domain.TwinScenarioTier
import com.example.lifeos.domain.TwinSimulationResult
import com.example.lifeos.ui.components.ProgressBar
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
import com.example.lifeos.ui.components.StatusPill
import com.example.lifeos.ui.theme.LocalLifeosColors
import com.example.lifeos.ui.viewmodel.LifeosViewModel
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlin.math.roundToInt

@Composable
fun DigitalTwinScreen(
    vm: LifeosViewModel,
    onBack: () -> Unit,
) {
    val c = LocalLifeosColors.current
    val scope = rememberCoroutineScope()
    val savedScenarios by vm.digitalTwinScenarios.collectAsStateWithLifecycle()
    val goals by vm.goals.collectAsStateWithLifecycle()
    val tasks by vm.tasks.collectAsStateWithLifecycle()
    val habits by vm.habits.collectAsStateWithLifecycle()
    val habitLogs by vm.habitLogs.collectAsStateWithLifecycle()
    val focus by vm.focusSessions.collectAsStateWithLifecycle()
    val finance by vm.financeEntries.collectAsStateWithLifecycle()
    val wellbeing by vm.wellbeingEntries.collectAsStateWithLifecycle()
    val skills by vm.skillsInventory.collectAsStateWithLifecycle()

    val baseline = remember(goals, tasks, habits, habitLogs, focus, finance, wellbeing, skills) {
        vm.computeTwinBaseline()
    }

    var domain by remember { mutableStateOf(TwinScenarioDomain.DAILY_TIME_ALLOCATION) }
    var alt by remember(baseline) { mutableStateOf(baseline.copy(dailyDeepWorkHours = baseline.dailyDeepWorkHours + 1.0, learningHoursPerWeek = baseline.learningHoursPerWeek + 3.0)) }
    var scenarioName by remember { mutableStateOf("") }
    var compareIds by remember { mutableStateOf<List<String>>(emptyList()) }
    val json = remember { Json { ignoreUnknownKeys = true } }

    val simulation = remember(domain, baseline, alt, goals, tasks) {
        vm.simulateTwinScenario(domain, baseline, alt)
    }
    val scenarioPack = remember(domain, baseline, alt, goals, tasks) {
        vm.simulateTwinScenarioPack(domain, baseline, alt)
    }

    Scaffold(
        containerColor = c.bg,
        topBar = { LifeosTopBar(title = "Personal Digital Twin", subtitle = "Non-destructive life sandbox", onBack = onBack) },
    ) { padding ->
        LifeosScrollScreen(modifier = Modifier.fillMaxSize().padding(padding), maxContentWidth = 840.dp) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile("Deep Work", "${alt.dailyDeepWorkHours}h/d", icon = Icons.Outlined.Schedule, accentColor = c.accent, modifier = Modifier.weight(1f))
                MetricTile("Sleep", "${alt.sleepHours}h", icon = Icons.Outlined.Bedtime, accentColor = c.info, modifier = Modifier.weight(1f))
                MetricTile("Habits", "${alt.habitAdherencePct.roundToInt()}%", icon = Icons.Outlined.Repeat, accentColor = c.warn, modifier = Modifier.weight(1f))
            }

            LifeosCard(accentBorder = c.accentDim, backgroundColor = c.accentSoft, stripeColor = c.accent) {
                Eyebrow("NON-DESTRUCTIVE SCENARIO SANDBOX")
                Text(
                    "Simulate alternative futures using baseline records without altering your real goals, tasks, habits, or finances.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.text,
                )
            }

            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TwinScenarioDomain.entries.forEach { d ->
                    FilterChipPill(d.label, domain == d, { domain = d }, testTag = "twin_domain_${d.name}")
                }
            }

            LifeosCard {
                Eyebrow("EDIT ASSUMPTIONS (${domain.label})")
                TwinSlider("Daily Deep Work", alt.dailyDeepWorkHours.toFloat(), 0.5f..8f, "h") {
                    alt = alt.copy(dailyDeepWorkHours = (it * 10).roundToInt() / 10.0)
                }
                TwinSlider("Sleep Hours / Night", alt.sleepHours.toFloat(), 5f..10f, "h") {
                    alt = alt.copy(sleepHours = (it * 10).roundToInt() / 10.0)
                }
                TwinSlider("Weekly Tasks Capacity", alt.weeklyTasksCapacity.toFloat(), 4f..35f, "") {
                    alt = alt.copy(weeklyTasksCapacity = it.roundToInt())
                }
                TwinSlider("Monthly Savings Contribution", alt.monthlyContribution.toFloat(), 0f..5000f, "$") {
                    alt = alt.copy(monthlyContribution = (it / 50f).roundToInt() * 50.0)
                }
                TwinSlider("Learning Hours / Week", alt.learningHoursPerWeek.toFloat(), 1f..25f, "h") {
                    alt = alt.copy(learningHoursPerWeek = (it * 10).roundToInt() / 10.0)
                }
                TwinSlider("Habit Consistency Target", alt.habitAdherencePct.toFloat(), 30f..100f, "%") {
                    alt = alt.copy(habitAdherencePct = it.roundToInt().toDouble())
                }
                if (domain == TwinScenarioDomain.ALTERNATIVE_CAREER_PATH) {
                    TwinSlider("Career Salary Delta", alt.careerSalaryDeltaPct.toFloat(), -20f..80f, "%") {
                        alt = alt.copy(careerSalaryDeltaPct = it.roundToInt().toDouble())
                    }
                    TwinSlider("Transition Ramp (Months)", alt.careerTransitionMonths.toFloat(), 1f..24f, "mo") {
                        alt = alt.copy(careerTransitionMonths = it.roundToInt())
                    }
                }
                TwinSlider("Monthly Income", alt.monthlyIncome.toFloat(), 500f..25000f, "$") {
                    alt = alt.copy(monthlyIncome = (it / 100f).roundToInt() * 100.0)
                }
                TwinSlider("Monthly Fixed Expenses", alt.monthlyFixedExpenses.toFloat(), 200f..15000f, "$") {
                    alt = alt.copy(monthlyFixedExpenses = (it / 100f).roundToInt() * 100.0)
                }
                TwinSlider("Debt Balance", alt.debtBalance.toFloat(), 0f..50000f, "$") {
                    alt = alt.copy(debtBalance = (it / 250f).roundToInt() * 250.0)
                }
                if (alt.debtBalance > 0.0) {
                    TwinSlider("Debt APR %", alt.debtAprPct.toFloat(), 0f..35f, "%") {
                        alt = alt.copy(debtAprPct = (it * 10).roundToInt() / 10.0)
                    }
                }
                TwinSlider("Goal Priority Weight", alt.goalPriorityWeight.toFloat(), 0.5f..2.0f, "x") {
                    alt = alt.copy(goalPriorityWeight = (it * 10).roundToInt() / 10.0)
                }
                LifeosTextField(
                    value = alt.horizonDays.toString(),
                    onValueChange = { txt ->
                        txt.filter { it.isDigit() }.toIntOrNull()?.let { d -> alt = alt.copy(horizonDays = d.coerceIn(7, 3650)) }
                    },
                    label = "Simulation horizon (days)",
                    keyboardType = KeyboardType.Number,
                    testTag = "twin_horizon_input",
                )
            }

            LifeosCard(accentBorder = c.accent, testTag = "twin_result_card") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Eyebrow("BASELINE VS ALTERNATIVE")
                    StatusPill(simulation.uncertaintyRange, "info")
                }
                Text(simulation.summary, style = MaterialTheme.typography.titleMedium, color = c.text)
                simulation.comparisons.forEach { comp ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(comp.metricName, style = MaterialTheme.typography.bodyMedium, color = c.text, modifier = Modifier.weight(1f))
                        Text("${comp.baselineValue} -> ${comp.alternativeValue} (${comp.deltaLabel})", style = MaterialTheme.typography.labelLarge, color = c.accent)
                    }
                }
                Eyebrow("EXPECTED OUTCOMES")
                simulation.expectedOutcomes.forEach { o -> Text("• $o", style = MaterialTheme.typography.bodySmall, color = c.text) }
                Eyebrow("RISKS & TRADEOFFS")
                simulation.risks.forEach { r -> Text("• $r", style = MaterialTheme.typography.bodySmall, color = c.warn) }

                LifeosTextField(
                    value = scenarioName,
                    onValueChange = { scenarioName = it },
                    label = "Scenario name to save",
                    placeholder = "e.g. +1h Deep Work Plan",
                    testTag = "twin_save_name_input",
                )
                PrimaryBtn(
                    label = "Save Scenario Snapshot",
                    icon = Icons.Outlined.BookmarkAdd,
                    onClick = {
                        scope.launch {
                            vm.saveTwinScenario(scenarioName.ifBlank { "${domain.label} Scenario" }, domain, alt, simulation)
                            scenarioName = ""
                            vm.showMessage("Digital Twin scenario saved.")
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "twin_save_btn",
                )
            }

            LifeosCard(accentBorder = c.info, testTag = "twin_scenario_pack_card") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Eyebrow("SCENARIO PACK & SENSITIVITY DRIVERS")
                    StatusPill("Net ${scenarioPack.netMonthlyCashFlow.roundToInt()}/mo", if (scenarioPack.netMonthlyCashFlow >= 0) "accent" else "bad")
                }
                if (alt.debtBalance > 0.0) {
                    MutedText("Projected debt payoff horizon: ${scenarioPack.projectedDebtPayoffMonths} months at current contribution.")
                }
                scenarioPack.tiers.forEach { tierItem ->
                    val tierTone = when (tierItem.tier) {
                        TwinScenarioTier.CONSERVATIVE -> "neutral"
                        TwinScenarioTier.EXPECTED -> "info"
                        TwinScenarioTier.AMBITIOUS -> "accent"
                        TwinScenarioTier.USER_DEFINED -> "warn"
                    }
                    LifeosCard(backgroundColor = c.surface2, testTag = "twin_tier_${tierItem.tier.name}") {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(tierItem.tier.label, style = MaterialTheme.typography.titleSmall, color = c.text)
                            StatusPill(tierItem.headlineMetric, tierTone)
                        }
                        MutedText(tierItem.riskSummary)
                    }
                }
                Eyebrow("TOP SENSITIVITY DRIVERS")
                scenarioPack.sensitivityDrivers.forEach { drv ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(drv.parameter, style = MaterialTheme.typography.bodySmall, color = c.text)
                            MutedText("${(drv.impactScore * 100).roundToInt()}% impact")
                        }
                        ProgressBar(fraction = drv.impactScore.toFloat().coerceIn(0f, 1f))
                        MutedText(drv.directionNote)
                    }
                }
            }

            val fourResource = remember(baseline, alt, goals, tasks) {
                com.example.lifeos.domain.twin.DigitalTwinEngine.analyzeFourResourcesAndTradeoffs(
                    baseline = baseline,
                    alternative = alt,
                    activeGoalsCount = goals.count { it.status == "active" },
                    openTasksCount = tasks.count { it.status != "completed" },
                )
            }
            LifeosCard(accentBorder = if (fourResource.workloadFeasible) c.accent else c.warn, testTag = "twin_four_resource_card") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Eyebrow("4-RESOURCE ALLOCATION & TRADE-OFFS")
                    StatusPill("${fourResource.longTermAlignmentPct}% aligned", if (fourResource.workloadFeasible) "accent" else "warn")
                }
                Text(fourResource.feasibilityVerdict, style = MaterialTheme.typography.bodyMedium, color = c.text)
                MutedText("Opportunity Cost: ${fourResource.opportunityCostSummary}")
                fourResource.slices.forEach { s ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${s.resource}: ${s.projectedLoad}", style = MaterialTheme.typography.bodySmall, color = c.text)
                            MutedText("${s.utilizationPct}% · ${s.feasibilityNote}")
                        }
                        ProgressBar(fraction = (s.utilizationPct / 100f).coerceIn(0f, 1f))
                    }
                }
                Eyebrow("LEARNING PATH COMPARISON")
                fourResource.learningPaths.forEach { lp ->
                    MutedText("${lp.pathName}: ~${lp.weeksToTarget}w @ ${lp.weeklyHours}h/wk — ${lp.opportunityCostNote}")
                }
            }

            val selectedForCompare = savedScenarios.filter { it.id in compareIds }
            if (selectedForCompare.isNotEmpty()) {
                val leftEntity = selectedForCompare.first()
                val leftRes = runCatching { json.decodeFromString<TwinSimulationResult>(leftEntity.simulationResultJson) }.getOrNull()
                val rightEntity = selectedForCompare.getOrNull(1)
                val rightRes = rightEntity?.let {
                    runCatching { json.decodeFromString<TwinSimulationResult>(it.simulationResultJson) }.getOrNull()
                } ?: simulation
                val rightLabel = rightEntity?.name ?: "Active Sandbox (${domain.label})"
                LifeosCard(accentBorder = c.accent, backgroundColor = c.surface2, testTag = "twin_compare_card") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Eyebrow("SIDE-BY-SIDE SCENARIO COMPARISON")
                        QuietBtn("Clear", onClick = { compareIds = emptyList() }, testTag = "twin_compare_clear_btn")
                    }
                    Text(
                        "${leftEntity.name} (${leftEntity.horizonDays}d) vs $rightLabel",
                        style = MaterialTheme.typography.titleMedium,
                        color = c.text,
                    )
                    if (leftRes != null) {
                        MutedText("A: ${leftRes.summary}")
                        MutedText("B: ${rightRes.summary}")
                        val rightByMetric = rightRes.comparisons.associateBy { it.metricName }
                        leftRes.comparisons.forEach { leftComp ->
                            val rightComp = rightByMetric[leftComp.metricName]
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(leftComp.metricName, style = MaterialTheme.typography.bodySmall, color = c.sub, modifier = Modifier.weight(1f))
                                Text(
                                    "${leftComp.alternativeValue} | ${rightComp?.alternativeValue ?: "n/a"}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = c.accent,
                                )
                            }
                        }
                        MutedText("Uncertainty: ${leftRes.uncertaintyRange} vs ${rightRes.uncertaintyRange}")
                    }
                }
            }

            Eyebrow("SAVED SCENARIOS (${savedScenarios.size})")
            if (savedScenarios.isEmpty()) {
                EmptyState("No saved scenarios", "Save simulations above to compare multiple life strategies side-by-side.")
            } else {
                savedScenarios.forEach { sc ->
                    val decoded = runCatching { json.decodeFromString<TwinSimulationResult>(sc.simulationResultJson) }.getOrNull()
                    val decodedAssumptions = runCatching { json.decodeFromString<TwinAssumptions>(sc.assumptionsJson) }.getOrNull()
                    val isSelected = sc.id in compareIds
                    LifeosCard(accentBorder = if (isSelected) c.accent else c.line, testTag = "twin_saved_${sc.id}") {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(sc.name, style = MaterialTheme.typography.titleMedium, color = c.text)
                                StatusPill("${sc.domain.replace('_', ' ')} · ${sc.horizonDays}d", "info")
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                FilterChipPill(
                                    label = if (isSelected) "Comparing" else "Compare",
                                    selected = isSelected,
                                    onClick = {
                                        compareIds = if (isSelected) compareIds - sc.id
                                        else (compareIds + sc.id).takeLast(2)
                                    },
                                    testTag = "twin_compare_${sc.id}",
                                )
                                if (decodedAssumptions != null) {
                                    QuietBtn(
                                        label = "Load",
                                        onClick = {
                                            runCatching { TwinScenarioDomain.valueOf(sc.domain) }.getOrNull()?.let { domain = it }
                                            alt = decodedAssumptions
                                            vm.showMessage("Loaded \"${sc.name}\" into sandbox.")
                                        },
                                        testTag = "twin_load_${sc.id}",
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        compareIds = compareIds - sc.id
                                        scope.launch { vm.deleteTwinScenario(sc.id) }
                                    },
                                    modifier = Modifier.testTag("twin_del_${sc.id}"),
                                ) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete scenario", tint = c.muted)
                                }
                            }
                        }
                        if (decoded != null) {
                            Text(decoded.summary, style = MaterialTheme.typography.bodySmall, color = c.text)
                            decoded.comparisons.forEach { comp ->
                                MutedText("${comp.metricName}: ${comp.baselineValue} vs ${comp.alternativeValue}")
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun TwinSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, unit: String, onChange: (Float) -> Unit) {
    val c = LocalLifeosColors.current
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = c.sub)
            Text("${String.format("%.1f", value)}$unit", style = MaterialTheme.typography.labelMedium, color = c.accent)
        }
        Slider(value = value.coerceIn(range.start, range.endInclusive), onValueChange = onChange, valueRange = range)
    }
}

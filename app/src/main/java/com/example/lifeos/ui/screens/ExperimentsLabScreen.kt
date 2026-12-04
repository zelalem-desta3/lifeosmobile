package com.example.lifeos.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.lifeos.domain.experiments.ExperimentDomain
import com.example.lifeos.domain.experiments.LifeExperiment
import com.example.lifeos.domain.experiments.LifeExperimentsEngine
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
import com.example.lifeos.ui.components.StatusPill
import com.example.lifeos.ui.theme.LocalLifeosColors
import com.example.lifeos.ui.viewmodel.LifeosViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExperimentsLabScreen(
    vm: LifeosViewModel,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }
    val c = LocalLifeosColors.current
    val scope = rememberCoroutineScope()
    val experiments by vm.lifeExperiments.collectAsStateWithLifecycle()

    var title by remember { mutableStateOf("") }
    var domain by remember { mutableStateOf(ExperimentDomain.FOCUS) }
    var hypothesis by remember { mutableStateOf("") }
    var independentVar by remember { mutableStateOf("No phone before 10:00 AM") }
    var dependentVar by remember { mutableStateOf("Deep focus minutes/day") }
    var baselineStr by remember { mutableStateOf("60") }
    var targetStr by remember { mutableStateOf("120") }
    var unit by remember { mutableStateOf("min") }

    var logValues by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var logNotes by remember { mutableStateOf<Map<String, String>>(emptyMap()) }

    LifeosScrollScreen(maxContentWidth = 900.dp) {
        LifeosTopBar(
            title = "Life Experiments Lab",
            subtitle = "Scientific self-trials · baseline vs observed results",
            onBack = onBack,
        )

        LifeosCard(stripeColor = c.accent, elevated = true) {
            Eyebrow("EXPERIMENT TELEMETRY")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile("Experiments", "${experiments.size}", icon = Icons.Outlined.Science, accentColor = c.accent, modifier = Modifier.weight(1f))
                MetricTile("Active", "${experiments.count { it.status == "ACTIVE" }}", accentColor = c.info, modifier = Modifier.weight(1f))
                MetricTile("Observations", "${experiments.sumOf { it.observations.size }}", accentColor = c.warn, modifier = Modifier.weight(1f))
            }
        }

        LifeosCard(stripeColor = c.info) {
            Eyebrow("DESIGN NEW PERSONAL EXPERIMENT")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ExperimentDomain.entries.forEach { d ->
                    FilterChipPill(d.label, domain == d, { domain = d }, testTag = "exp_domain_${d.name.lowercase()}")
                }
            }
            LifeosTextField(title, { title = it }, "Experiment Title", placeholder = "e.g., Morning Phone-Free Deep Block", testTag = "exp_title_input")
            LifeosTextField(hypothesis, { hypothesis = it }, "Hypothesis (If X -> Then Y)", testTag = "exp_hypothesis_input")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LifeosTextField(independentVar, { independentVar = it }, "Variable Changed", modifier = Modifier.weight(1f))
                LifeosTextField(dependentVar, { dependentVar = it }, "Outcome Measured", modifier = Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LifeosTextField(baselineStr, { baselineStr = it }, "Baseline", modifier = Modifier.weight(1f), testTag = "exp_baseline_input")
                LifeosTextField(targetStr, { targetStr = it }, "Target", modifier = Modifier.weight(1f), testTag = "exp_target_input")
                LifeosTextField(unit, { unit = it }, "Unit", modifier = Modifier.weight(0.8f))
            }
            PrimaryBtn(
                label = "Launch Experiment",
                icon = Icons.Outlined.Add,
                enabled = title.isNotBlank() && hypothesis.isNotBlank(),
                onClick = {
                    scope.launch {
                        vm.createLifeExperiment(
                            title = title,
                            domain = domain,
                            hypothesis = hypothesis,
                            independentVar = independentVar,
                            dependentVar = dependentVar,
                            baselineValue = baselineStr.toDoubleOrNull() ?: 0.0,
                            targetValue = targetStr.toDoubleOrNull() ?: 1.0,
                            unit = unit.ifBlank { "units" },
                        )
                        title = ""; hypothesis = ""
                    }
                },
                testTag = "exp_create_btn",
            )
        }

        if (experiments.isEmpty()) {
            EmptyState("No experiments yet", "Launch a 7–14 day hypothesis above to track measurable habit, focus, sleep, or finance improvements.")
        } else {
            experiments.forEach { exp ->
                val analysis = remember(exp) { LifeExperimentsEngine.analyze(exp) }
                LifeosCard(stripeColor = if (analysis.recommendedDecision == "ADOPT_PROTOCOL") c.accent else c.info, testTag = "exp_card_${exp.id}") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(exp.title, style = MaterialTheme.typography.titleSmall, color = c.text)
                            MutedText("${exp.domain.label} · ${exp.status} · Outcome: ${exp.decisionOutcome}")
                        }
                        StatusPill(analysis.recommendedDecision, tone = if (analysis.recommendedDecision == "ADOPT_PROTOCOL") "accent" else "info")
                    }
                    Text("Hypothesis: ${exp.hypothesis}", style = MaterialTheme.typography.bodySmall, color = c.sub)
                    Text(analysis.summary, style = MaterialTheme.typography.bodyMedium, color = c.text)

                    if (exp.observations.isNotEmpty()) {
                        ExperimentComparisonChart(exp = exp)
                    }

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LifeosTextField(
                            value = logValues[exp.id].orEmpty(),
                            onValueChange = { v -> logValues = logValues + (exp.id to v) },
                            label = "Measured (${exp.unit})",
                            modifier = Modifier.weight(1f),
                            testTag = "exp_obs_val_${exp.id}",
                        )
                        LifeosTextField(
                            value = logNotes[exp.id].orEmpty(),
                            onValueChange = { n -> logNotes = logNotes + (exp.id to n) },
                            label = "Note",
                            modifier = Modifier.weight(1.2f),
                        )
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        PrimaryBtn("Log Measurement", enabled = logValues[exp.id]?.toDoubleOrNull() != null, onClick = {
                            val num = logValues[exp.id]?.toDoubleOrNull() ?: return@PrimaryBtn
                            scope.launch {
                                vm.logExperimentObservation(exp, num, logNotes[exp.id].orEmpty())
                                logValues = logValues - exp.id
                                logNotes = logNotes - exp.id
                            }
                        }, testTag = "exp_obs_add_${exp.id}")
                        SecondaryBtn("Adopt Conclusion", onClick = {
                            scope.launch { vm.concludeExperiment(exp, "ADOPTED", analysis.summary) }
                        }, testTag = "exp_adopt_${exp.id}")
                        QuietBtn("Delete", icon = Icons.Outlined.DeleteOutline, onClick = {
                            scope.launch { vm.deleteExperiment(exp.id) }
                        })
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun ExperimentComparisonChart(exp: LifeExperiment) {
    val c = LocalLifeosColors.current
    val allVals = exp.observations.map { it.measuredValue } + exp.baselineValue + exp.targetValue
    val minV = (allVals.minOrNull() ?: 0.0) * 0.9
    val maxV = ((allVals.maxOrNull() ?: 1.0) * 1.1).coerceAtLeast(minV + 1.0)
    val accentColor = c.accent
    val warnColor = c.warn

    Column {
        MutedText("Chart: solid line = observed (${exp.unit}), dashed baseline = ${exp.baselineValue}")
        Canvas(modifier = Modifier.fillMaxWidth().height(90.dp)) {
            fun yFor(v: Double): Float {
                val ratio = ((v - minV) / (maxV - minV)).toFloat().coerceIn(0f, 1f)
                return size.height - (ratio * (size.height - 16f)) - 8f
            }
            val baseY = yFor(exp.baselineValue)
            drawLine(
                color = warnColor,
                start = Offset(0f, baseY),
                end = Offset(size.width, baseY),
                strokeWidth = 3f,
            )
            val obs = exp.observations
            if (obs.size == 1) {
                drawCircle(color = accentColor, radius = 8f, center = Offset(size.width / 2f, yFor(obs[0].measuredValue)))
            } else if (obs.size > 1) {
                val path = Path()
                obs.forEachIndexed { idx, item ->
                    val x = (idx.toFloat() / (obs.size - 1)) * (size.width - 16f) + 8f
                    val y = yFor(item.measuredValue)
                    if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    drawCircle(color = accentColor, radius = 6f, center = Offset(x, y))
                }
                drawPath(path = path, color = accentColor, style = Stroke(width = 4f, cap = StrokeCap.Round))
            }
        }
    }
}

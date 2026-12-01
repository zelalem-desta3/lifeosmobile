package com.example.lifeos.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.lifeos.domain.PredictionDomain
import com.example.lifeos.domain.RiskLevel
import com.example.lifeos.ui.components.Eyebrow
import com.example.lifeos.ui.components.FilterChipPill
import com.example.lifeos.ui.components.LifeosCard
import com.example.lifeos.ui.components.LifeosScrollScreen
import com.example.lifeos.ui.components.LifeosTopBar
import com.example.lifeos.ui.components.MetricTile
import com.example.lifeos.ui.components.MutedText
import com.example.lifeos.ui.components.ProgressBar
import com.example.lifeos.ui.components.SecondaryBtn
import com.example.lifeos.ui.components.StatusPill
import com.example.lifeos.ui.theme.LocalLifeosColors
import com.example.lifeos.ui.viewmodel.LifeosViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun PredictiveScreen(
    vm: LifeosViewModel,
    onBack: () -> Unit,
) {
    val c = LocalLifeosColors.current
    val goals by vm.goals.collectAsStateWithLifecycle()
    val milestones by vm.milestones.collectAsStateWithLifecycle()
    val tasks by vm.tasks.collectAsStateWithLifecycle()
    val checkins by vm.checkins.collectAsStateWithLifecycle()
    val habits by vm.habits.collectAsStateWithLifecycle()
    val habitLogs by vm.habitLogs.collectAsStateWithLifecycle()
    val focus by vm.focusSessions.collectAsStateWithLifecycle()
    val finance by vm.financeEntries.collectAsStateWithLifecycle()
    val wellbeing by vm.wellbeingEntries.collectAsStateWithLifecycle()
    val reflections by vm.dailyReflections.collectAsStateWithLifecycle()
    val skills by vm.skillsInventory.collectAsStateWithLifecycle()
    val roadmaps by vm.learningRoadmaps.collectAsStateWithLifecycle()
    val career by vm.careerObjectives.collectAsStateWithLifecycle()
    val schedulePrefs by vm.schedulePrefs.collectAsStateWithLifecycle()

    var refreshTick by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var reportDays by remember { mutableIntStateOf(7) }
    val report = remember(
        goals, milestones, tasks, checkins, habits, habitLogs, focus, finance, wellbeing, skills, roadmaps, career, schedulePrefs, refreshTick,
    ) {
        vm.computePredictiveReport(refreshTick)
    }
    val perfReport = remember(
        goals, milestones, tasks, checkins, habits, habitLogs, focus, finance, wellbeing, reflections, skills, roadmaps, career, schedulePrefs, reportDays, refreshTick,
    ) {
        vm.computePersonalPerformanceReport(reportDays, refreshTick)
    }
    val fmt = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }

    val modelCount = PredictionDomain.entries.size
    Scaffold(
        containerColor = c.bg,
        topBar = { LifeosTopBar(title = "Predictive Intelligence", subtitle = "$modelCount statistical risk & trajectory models", onBack = onBack) },
    ) { padding ->
        LifeosScrollScreen(modifier = Modifier.fillMaxSize().padding(padding), maxContentWidth = 840.dp) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile("High Risk", "${report.highRiskCount}", icon = Icons.Outlined.WarningAmber, accentColor = if (report.highRiskCount > 0) c.bad else c.accent, modifier = Modifier.weight(1f))
                MetricTile("Confidence", "${(report.averageConfidence * 100).roundToInt()}%", icon = Icons.Outlined.Insights, accentColor = c.info, modifier = Modifier.weight(1f))
                MetricTile("Balance", "${perfReport.timeBalanceScore}%", icon = Icons.Outlined.Analytics, accentColor = c.accent, modifier = Modifier.weight(1f))
            }

            LifeosCard(
                accentBorder = if (report.highRiskCount > 0) c.warnLine else c.accentDim,
                stripeColor = if (report.highRiskCount > 0) c.warn else c.accent,
                elevated = true,
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Eyebrow("STATISTICAL FORECASTING ENGINE")
                    StatusPill("${report.highRiskCount} high risk", if (report.highRiskCount > 0) "warn" else "accent")
                }
                Text(
                    "$modelCount statistical models calculated from actual historical records (${(report.averageConfidence * 100).roundToInt()}% avg confidence).",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.text,
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    MutedText("Calculated: ${fmt.format(Date(report.calculatedAt))}")
                    SecondaryBtn("Recalculate", onClick = { refreshTick = System.currentTimeMillis() }, testTag = "predictive_recalculate_btn")
                }
            }

            // LIFEOS 10.0 Measured vs. Model Performance Report
            LifeosCard(accentBorder = c.accentDim, stripeColor = c.info, testTag = "predictive_performance_card") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Eyebrow("${perfReport.periodLabel.uppercase()} PERFORMANCE REPORT")
                    StatusPill("Time Balance ${perfReport.timeBalanceScore}%", if (perfReport.timeBalanceScore >= 65) "accent" else "warn")
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChipPill("Weekly (7d)", reportDays == 7, { reportDays = 7 }, testTag = "predictive_perf_weekly")
                    FilterChipPill("Monthly (30d)", reportDays == 30, { reportDays = 30 }, testTag = "predictive_perf_monthly")
                }
                Text(
                    "Exec ${perfReport.executionRatePct}% · Habits ${perfReport.habitConsistencyPct}% · Focus ${perfReport.focusMinutesTotal}m · Reflections ${perfReport.reflectionCount}",
                    style = MaterialTheme.typography.titleMedium,
                    color = c.text,
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Eyebrow("MEASURED HIGHLIGHTS")
                    perfReport.measuredHighlights.forEach { h ->
                        Text("• $h", style = MaterialTheme.typography.bodySmall, color = c.text)
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Eyebrow("MODEL FORECASTS (ESTIMATE)")
                    perfReport.modelForecasts.take(4).forEach { f ->
                        MutedText("• $f")
                    }
                }
                LifeosCard(backgroundColor = c.surface2) {
                    Eyebrow("RECOMMENDED FOCUS")
                    Text(perfReport.recommendedFocus, style = MaterialTheme.typography.bodyMedium, color = c.text)
                }
            }

            report.predictions.forEach { pred ->
                val tone = when (pred.riskLevel) {
                    RiskLevel.CRITICAL, RiskLevel.HIGH -> "bad"
                    RiskLevel.MODERATE -> "warn"
                    RiskLevel.LOW -> "accent"
                }
                val stripe = when (pred.riskLevel) {
                    RiskLevel.CRITICAL, RiskLevel.HIGH -> c.bad
                    RiskLevel.MODERATE -> c.warn
                    RiskLevel.LOW -> c.accent
                }
                LifeosCard(
                    accentBorder = if (pred.riskLevel >= RiskLevel.HIGH) c.warnLine else c.line,
                    stripeColor = stripe,
                    testTag = "prediction_${pred.domain.name}",
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Eyebrow(pred.domain.label)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            StatusPill("${pred.basisType.label} · ±${pred.uncertaintyMarginPct}%", "info")
                            StatusPill(pred.riskLevel.name, tone)
                        }
                    }
                    Text("${pred.subjectTitle}: ${pred.predictedValue}", style = MaterialTheme.typography.titleMedium, color = c.text)
                    ProgressBar(fraction = pred.probabilityScore.toFloat())
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        MutedText("Confidence: ${pred.confidenceLabel}")
                        StatusPill(pred.timePeriod, "neutral")
                    }
                    if (pred.measuredBasis.isNotBlank()) {
                        MutedText("Measured Basis: ${pred.measuredBasis}")
                    }
                    Eyebrow("SUPPORTING EVIDENCE")
                    pred.supportingEvidence.forEach { ev -> Text("• $ev", style = MaterialTheme.typography.bodySmall, color = c.text) }
                    Eyebrow("ASSUMPTIONS")
                    pred.assumptions.forEach { a -> MutedText("• $a") }
                    LifeosCard(backgroundColor = c.surface2) {
                        Eyebrow("RECOMMENDED INTERVENTION")
                        Text(pred.recommendedIntervention, style = MaterialTheme.typography.bodyMedium, color = c.text)
                    }
                    MutedText("Limitations: ${pred.limitations}")
                    MutedText("Last calculated: ${fmt.format(Date(pred.calculatedAt))}")
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

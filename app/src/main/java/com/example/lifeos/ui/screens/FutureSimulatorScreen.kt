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
import androidx.compose.material.icons.outlined.AutoGraph
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.Timeline
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.lifeos.domain.FeatureRecord
import com.example.lifeos.domain.calculateFutureValue
import com.example.lifeos.domain.validateScenario
import com.example.lifeos.ui.components.AreaLineChart
import com.example.lifeos.ui.components.AreaSeries
import com.example.lifeos.ui.components.EmptyState
import com.example.lifeos.ui.components.Eyebrow
import com.example.lifeos.ui.components.LifeosCard
import com.example.lifeos.ui.components.LifeosScrollScreen
import com.example.lifeos.ui.components.LifeosTextField
import com.example.lifeos.ui.components.LifeosTopBar
import com.example.lifeos.ui.components.MetricTile
import com.example.lifeos.ui.components.MutedText
import com.example.lifeos.ui.components.PrimaryBtn
import com.example.lifeos.ui.components.StatusPill
import com.example.lifeos.ui.theme.JetBrainsMonoFamily
import com.example.lifeos.ui.theme.LocalLifeosColors
import com.example.lifeos.ui.theme.tabular
import com.example.lifeos.ui.viewmodel.LifeosViewModel
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt

@Composable
fun FutureSimulatorScreen(
    vm: LifeosViewModel,
    onBack: () -> Unit,
) {
    val c = LocalLifeosColors.current
    val scope = rememberCoroutineScope()
    val scenarios by vm.observeFeatureRecords("future_scenarios").collectAsStateWithLifecycle(initialValue = emptyList())
    val prefillMonthly by vm.simulatorMonthlyPrefill.collectAsStateWithLifecycle()

    var name by remember { mutableStateOf("Long-term freedom fund") }
    var currentStr by remember { mutableStateOf("5000") }
    var monthlyStr by remember { mutableStateOf("400") }
    var rateStr by remember { mutableStateOf("7") }
    var years by remember { mutableStateOf(10) }

    androidx.compose.runtime.LaunchedEffect(prefillMonthly) {
        if (!prefillMonthly.isNullOrBlank()) {
            monthlyStr = prefillMonthly!!
            name = "Finance Cash-Flow Projection"
            vm.clearSimulatorMonthlyPrefill()
        }
    }

    val currentVal = currentStr.toDoubleOrNull() ?: Double.NaN
    val monthlyVal = monthlyStr.toDoubleOrNull() ?: Double.NaN
    val rateVal = rateStr.toDoubleOrNull() ?: Double.NaN
    val validationError = validateScenario(currentVal, monthlyVal, rateVal, years)

    val futureValue = if (validationError == null) calculateFutureValue(currentVal, monthlyVal, rateVal, years) else null
    val totalContributed = if (validationError == null) currentVal + monthlyVal * years * 12 else null
    val compoundGain = if (futureValue != null && totalContributed != null) futureValue - totalContributed else null
    val fmt = remember { NumberFormat.getCurrencyInstance(Locale.US).apply { maximumFractionDigits = 0 } }
    val chartSeries = remember(currentVal, monthlyVal, rateVal, years, validationError, c) {
        if (validationError != null) emptyList()
        else {
            val projectedPts = (0..years).map { yr ->
                "Y$yr" to calculateFutureValue(currentVal, monthlyVal, rateVal, yr)
            }
            val contribPts = (0..years).map { yr ->
                "Y$yr" to (currentVal + monthlyVal * yr * 12)
            }
            listOf(
                AreaSeries("Projected Value", projectedPts, c.accent, dashed = false),
                AreaSeries("Total Contributed", contribPts, c.info, dashed = true),
            )
        }
    }

    Scaffold(
        containerColor = c.bg,
        topBar = { LifeosTopBar(title = "Future Simulator", subtitle = "Compound trajectory modeler", onBack = onBack) },
    ) { padding ->
        LifeosScrollScreen(modifier = Modifier.fillMaxSize().padding(padding), maxContentWidth = 840.dp) {
            LifeosCard(accentBorder = c.accentDim, stripeColor = c.accent, elevated = true) {
                Eyebrow("COMPOUND PROJECTION")
                Text(
                    text = if (futureValue != null) fmt.format(futureValue) else "Check inputs",
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 32.sp,
                    style = MaterialTheme.typography.displayMedium.tabular(),
                    color = c.accent,
                )
                if (futureValue != null && totalContributed != null && compoundGain != null) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetricTile("Contributed", fmt.format(totalContributed), icon = Icons.Outlined.Savings, accentColor = c.info, modifier = Modifier.weight(1f))
                        MetricTile("Compound Gain", fmt.format(compoundGain), icon = Icons.Outlined.AutoGraph, accentColor = c.accent, modifier = Modifier.weight(1f))
                        MetricTile("Horizon", "${years}y", deltaText = "$rateStr%/yr", icon = Icons.Outlined.TrendingUp, accentColor = c.warn, modifier = Modifier.weight(1f))
                    }
                }
                if (chartSeries.isNotEmpty()) {
                    AreaLineChart(
                        series = chartSeries,
                        valueFormatter = { fmt.format(it) },
                        testTag = "sim_projection_chart",
                    )
                }
                MutedText("Planning math model only, not personalized financial or investment advice.")
            }

            LifeosCard {
                Eyebrow("SCENARIO ASSUMPTIONS")
                LifeosTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = "Scenario label",
                    testTag = "sim_name_input",
                )
                LifeosTextField(
                    value = currentStr,
                    onValueChange = { currentStr = it },
                    label = "Starting savings",
                    keyboardType = KeyboardType.Decimal,
                    testTag = "sim_current_input",
                )
                LifeosTextField(
                    value = monthlyStr,
                    onValueChange = { monthlyStr = it },
                    label = "Monthly contribution",
                    keyboardType = KeyboardType.Decimal,
                    testTag = "sim_monthly_input",
                )
                LifeosTextField(
                    value = rateStr,
                    onValueChange = { rateStr = it },
                    label = "Annual return assumption (0–30%)",
                    keyboardType = KeyboardType.Decimal,
                    testTag = "sim_rate_input",
                )

                Text("Time horizon: $years year${if (years == 1) "" else "s"}", style = MaterialTheme.typography.labelLarge, color = c.text)
                Slider(
                    value = years.toFloat(),
                    onValueChange = { years = it.roundToInt().coerceIn(1, 50) },
                    valueRange = 1f..50f,
                    colors = SliderDefaults.colors(thumbColor = c.accent, activeTrackColor = c.accent),
                )

                if (validationError != null) {
                    Text(validationError, color = c.badText, style = MaterialTheme.typography.bodyMedium)
                }

                PrimaryBtn(
                    label = "Save scenario",
                    enabled = validationError == null && name.isNotBlank(),
                    onClick = {
                        val fv = futureValue ?: return@PrimaryBtn
                        scope.launch {
                            vm.saveFeatureRecord(
                                "future_scenarios",
                                FeatureRecord(
                                    id = UUID.randomUUID().toString(),
                                    fields = mapOf(
                                        "title" to name.trim(),
                                        "current" to currentStr.trim(),
                                        "monthly" to monthlyStr.trim(),
                                        "rate" to rateStr.trim(),
                                        "years" to years.toString(),
                                        "projected" to fmt.format(fv),
                                    ),
                                    status = "$years yr @ $rateStr%",
                                ),
                            )
                            vm.showMessage("Scenario saved.")
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "sim_save_btn",
                )
            }

            Eyebrow("SAVED SCENARIOS (${scenarios.size})")
            if (scenarios.isEmpty()) {
                EmptyState(
                    title = "No saved projections",
                    hint = "Tune contributions, return, and horizon above and save scenarios to compare.",
                    icon = Icons.Outlined.Timeline,
                )
            } else {
                scenarios.sortedByDescending { it.createdAt }.forEach { sc ->
                    LifeosCard(testTag = "sim_card_${sc.id}") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(sc.fields["title"] ?: "Scenario", style = MaterialTheme.typography.titleMedium, color = c.text)
                                MutedText(
                                    "Start ${sc.fields["current"] ?: "0"} · +${sc.fields["monthly"] ?: "0"}/mo · ${sc.fields["years"] ?: "10"}y @ ${sc.fields["rate"] ?: "0"}%",
                                )
                            }
                            StatusPill(label = sc.fields["projected"] ?: "", tone = "accent")
                            IconButton(
                                onClick = { scope.launch { vm.deleteFeatureRecord(sc.id) } },
                                modifier = Modifier.testTag("sim_delete_${sc.id}"),
                            ) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete scenario", tint = c.muted)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

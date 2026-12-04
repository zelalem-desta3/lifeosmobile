package com.example.lifeos.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.RocketLaunch
import androidx.compose.material.icons.outlined.WorkOutline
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.lifeos.domain.opportunities.OpportunityCategory
import com.example.lifeos.domain.opportunities.OpportunityIntelligenceEngine
import com.example.lifeos.domain.opportunities.OpportunityStage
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
fun OpportunityHubScreen(
    vm: LifeosViewModel,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }
    val c = LocalLifeosColors.current
    val scope = rememberCoroutineScope()

    val opportunities by vm.opportunities.collectAsStateWithLifecycle()
    val analytics = remember(opportunities) { OpportunityIntelligenceEngine.computeAnalytics(opportunities) }

    var liveQuery by remember { mutableStateOf("") }
    var syncing by remember { mutableStateOf(false) }
    var stageFilter by remember { mutableStateOf<OpportunityStage?>(null) }

    var manualTitle by remember { mutableStateOf("") }
    var manualOrg by remember { mutableStateOf("") }
    var manualCategory by remember { mutableStateOf(OpportunityCategory.SCHOLARSHIP) }
    var manualDeadline by remember { mutableStateOf("") }
    var manualSkills by remember { mutableStateOf("") }

    val shown = remember(opportunities, stageFilter) {
        if (stageFilter == null) opportunities else opportunities.filter { it.stage == stageFilter }
    }

    LifeosScrollScreen(maxContentWidth = 900.dp) {
        LifeosTopBar(
            title = "Opportunity Intelligence",
            subtitle = "Live feeds, skill fit scoring, deadlines & application funnel",
            onBack = onBack,
        )

        LifeosCard(stripeColor = c.accent, elevated = true) {
            Eyebrow("PORTFOLIO FUNNEL ANALYTICS")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile("Tracked", "${analytics.totalCount}", icon = Icons.Outlined.WorkOutline, accentColor = c.accent, modifier = Modifier.weight(1f))
                MetricTile("Avg Fit", "${analytics.avgFitScore}%", icon = Icons.Outlined.RocketLaunch, accentColor = c.info, modifier = Modifier.weight(1f))
                MetricTile("Win Rate", "${analytics.conversionRatePct}%", icon = Icons.Outlined.CheckCircle, accentColor = c.warn, modifier = Modifier.weight(1f))
            }
            if (analytics.urgentWithin14Days.isNotEmpty()) {
                MutedText("Urgent deadlines (<=14d): ${analytics.urgentWithin14Days.take(3).joinToString { "${it.title} (${it.deadlineDate})" }}")
            }
        }

        LifeosCard(stripeColor = c.info) {
            Eyebrow("LIVE DISCOVERY CONNECTORS (ARBEITNOW, REMOTEOK, OPENALEX)")
            LifeosTextField(liveQuery, { liveQuery = it }, "Role, grant, fellowship, or skill query", placeholder = "e.g. Kotlin, distributed systems, AI safety", testTag = "opp_live_query")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PrimaryBtn(
                    label = if (syncing) "Discovering…" else "Fetch Verified Opportunities",
                    icon = Icons.Outlined.CloudDownload,
                    enabled = !syncing,
                    onClick = {
                        scope.launch {
                            syncing = true
                            vm.syncLiveOpportunities(liveQuery)
                            syncing = false
                        }
                    },
                    testTag = "opp_fetch_btn",
                )
                SecondaryBtn("Re-Score Fit", enabled = opportunities.isNotEmpty(), onClick = {
                    scope.launch { vm.rescoreAllOpportunities() }
                })
            }
        }

        LifeosCard(stripeColor = c.accent) {
            Eyebrow("ADD OPPORTUNITY MANUALLY")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OpportunityCategory.entries.forEach { cat ->
                    FilterChipPill(cat.label, manualCategory == cat, { manualCategory = cat }, testTag = "opp_cat_${cat.name.lowercase()}")
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LifeosTextField(manualTitle, { manualTitle = it }, "Title", modifier = Modifier.weight(1f), testTag = "opp_manual_title")
                LifeosTextField(manualOrg, { manualOrg = it }, "Organization", modifier = Modifier.weight(1f), testTag = "opp_manual_org")
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LifeosTextField(manualDeadline, { manualDeadline = it }, "Deadline (YYYY-MM-DD)", modifier = Modifier.weight(1f), testTag = "opp_manual_deadline")
                LifeosTextField(manualSkills, { manualSkills = it }, "Required Skills (comma-separated)", modifier = Modifier.weight(1f), testTag = "opp_manual_skills")
            }
            PrimaryBtn(
                label = "Add & Score Fit",
                icon = Icons.Outlined.Add,
                enabled = manualTitle.isNotBlank(),
                onClick = {
                    scope.launch {
                        vm.addManualOpportunity(
                            title = manualTitle,
                            organization = manualOrg,
                            category = manualCategory,
                            deadlineDate = manualDeadline.ifBlank { null },
                            requiredSkills = manualSkills.split(",").map { it.trim() }.filter { it.isNotBlank() },
                        )
                        manualTitle = ""; manualOrg = ""; manualDeadline = ""; manualSkills = ""
                    }
                },
                testTag = "opp_manual_add_btn",
            )
        }

        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChipPill("All (${opportunities.size})", stageFilter == null, { stageFilter = null })
            OpportunityStage.entries.forEach { st ->
                FilterChipPill("${st.label} (${analytics.byStage[st] ?: 0})", stageFilter == st, { stageFilter = st }, testTag = "opp_stage_${st.name.lowercase()}")
            }
        }

        if (shown.isEmpty()) {
            EmptyState("No opportunities in this stage", "Fetch live verified feeds or add an opportunity above.")
        } else {
            shown.forEach { opp ->
                LifeosCard(stripeColor = if (opp.fitScore >= 70) c.accent else c.info, testTag = "opp_card_${opp.id}") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(opp.title, style = MaterialTheme.typography.titleSmall, color = c.text)
                            MutedText("${opp.organization.ifBlank { opp.sourceName }} · ${opp.category.label} · ${opp.stage.label}")
                        }
                        StatusPill("${opp.fitScore}% Fit", tone = if (opp.fitScore >= 70) "accent" else "info")
                    }
                    if (opp.matchedSkills.isNotEmpty() || opp.missingSkills.isNotEmpty()) {
                        MutedText("Matched: ${opp.matchedSkills.joinToString().ifBlank { "none" }} | Gaps: ${opp.missingSkills.joinToString().ifBlank { "none" }}")
                    }
                    if (!opp.deadlineDate.isNullOrBlank()) {
                        MutedText("Deadline: ${opp.deadlineDate} · Source: ${opp.sourceUrl.ifBlank { opp.sourceName }}")
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        val nextStage = OpportunityStage.entries.getOrNull(opp.stage.ordinal + 1)
                        if (nextStage != null) {
                            SecondaryBtn("Advance -> ${nextStage.label}", onClick = {
                                scope.launch { vm.advanceOpportunityStage(opp, nextStage) }
                            }, testTag = "opp_advance_${opp.id}")
                        }
                        SecondaryBtn("Create Goal & Prep Tasks", onClick = {
                            scope.launch { vm.convertOpportunityToGoalAndTasks(opp) }
                        }, testTag = "opp_goal_${opp.id}")
                        QuietBtn("Remove", icon = Icons.Outlined.DeleteOutline, onClick = {
                            scope.launch { vm.deleteOpportunity(opp.id) }
                        })
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

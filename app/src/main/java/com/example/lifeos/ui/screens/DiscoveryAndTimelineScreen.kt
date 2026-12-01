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
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Hub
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.lifeos.domain.LifeXFeatureFlag
import com.example.lifeos.domain.TimelineHorizon
import com.example.lifeos.ui.components.EmptyState
import com.example.lifeos.ui.components.Eyebrow
import com.example.lifeos.ui.components.FeatureFlagGuard
import com.example.lifeos.ui.components.FilterChipPill
import com.example.lifeos.ui.components.LifeosCard
import com.example.lifeos.ui.components.LifeosScrollScreen
import com.example.lifeos.ui.components.LifeosTopBar
import com.example.lifeos.ui.components.MetricTile
import com.example.lifeos.ui.components.MutedText
import com.example.lifeos.ui.components.PrimaryBtn
import com.example.lifeos.ui.components.SecondaryBtn
import com.example.lifeos.ui.components.StatusPill
import com.example.lifeos.ui.navigation.Route
import com.example.lifeos.ui.theme.LocalLifeosColors
import com.example.lifeos.ui.viewmodel.LifeosViewModel
import kotlinx.coroutines.launch

@Composable
fun DiscoveryEngineScreen(
    vm: LifeosViewModel,
    onNavigate: (Route) -> Unit,
    onBack: () -> Unit,
) {
    FeatureFlagGuard(
        vm = vm,
        flag = LifeXFeatureFlag.DISCOVERY_ENGINE,
        title = "Discovery Engine",
        onBack = onBack,
    ) {
        val c = LocalLifeosColors.current
        val scope = rememberCoroutineScope()
        val goals by vm.goals.collectAsStateWithLifecycle()
        val tasks by vm.tasks.collectAsStateWithLifecycle()
        val notes by vm.knowledgeNotes.collectAsStateWithLifecycle()
        val decisions by vm.decisions.collectAsStateWithLifecycle()
        val topics by vm.researchTopics.collectAsStateWithLifecycle()
        val discoveries by vm.researchDiscoveries.collectAsStateWithLifecycle()
        val edges by vm.knowledgeEdges.collectAsStateWithLifecycle()

        val connections = remember(goals, tasks, notes, decisions, topics, discoveries, edges) {
            vm.discoverCrossRecordInsights()
        }

        Scaffold(
            containerColor = c.bg,
            topBar = {
                LifeosTopBar(
                    title = "Discovery Engine",
                    subtitle = "${connections.size} cross-record insight connection(s)",
                    onBack = onBack,
                )
            },
        ) { padding ->
            LifeosScrollScreen(modifier = Modifier.fillMaxSize().padding(padding), maxContentWidth = 840.dp) {
                LifeosCard(accentBorder = c.accentDim, stripeColor = c.accent) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Eyebrow("SYNTHETIC KNOWLEDGE DISCOVERY")
                        StatusPill("${connections.size} Found", "accent")
                    }
                    Text(
                        "Surfaces real thematic relationships across your Goals, Second Brain notes, Research Radar findings, Decisions, and curated Library books.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.text,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SecondaryBtn("Knowledge Graph", icon = Icons.Outlined.Hub, onClick = { onNavigate(Route.KnowledgeGraph) }, testTag = "disc_open_graph")
                        SecondaryBtn("Research Radar", onClick = { onNavigate(Route.ResearchRadar) }, testTag = "disc_open_radar")
                    }
                }

                if (connections.isEmpty()) {
                    EmptyState(
                        title = "Add notes, goals, or research topics",
                        hint = "Once at least two records share overlapping concepts, Discovery Engine reveals actionable cross-links here.",
                        icon = Icons.Outlined.AutoAwesome,
                    )
                } else {
                    connections.forEach { conn ->
                        LifeosCard(accentBorder = c.info, stripeColor = c.info, testTag = "discovery_card_${conn.id}") {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("${conn.sourceType} ↔ ${conn.targetType}", style = MaterialTheme.typography.labelMedium, color = c.info)
                                StatusPill("${conn.confidencePct}% match", "accent")
                            }
                            Text("${conn.sourceTitle} + ${conn.targetTitle}", style = MaterialTheme.typography.titleMedium, color = c.text)
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                conn.sharedConcepts.forEach { term -> StatusPill("#$term", "neutral") }
                            }
                            Text(conn.explanation, style = MaterialTheme.typography.bodySmall, color = c.sub)
                            PrimaryBtn(
                                label = conn.suggestedActionLabel,
                                icon = Icons.Outlined.AutoAwesome,
                                onClick = {
                                    scope.launch {
                                        val msg = vm.convertSecondBrainToItem(
                                            title = "Connect: ${conn.sourceTitle.take(40)} & ${conn.targetTitle.take(40)}",
                                            snippet = conn.explanation,
                                            kind = conn.suggestedActionKind,
                                        )
                                        vm.showMessage(msg)
                                    }
                                },
                                testTag = "disc_act_${conn.id}",
                            )
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
fun LifeTimelineScreen(
    vm: LifeosViewModel,
    onBack: () -> Unit,
) {
    FeatureFlagGuard(
        vm = vm,
        flag = LifeXFeatureFlag.LIFE_TIMELINE,
        title = "Life Timeline & Replay",
        onBack = onBack,
    ) {
        val c = LocalLifeosColors.current
        val goals by vm.goals.collectAsStateWithLifecycle()
        val milestones by vm.milestones.collectAsStateWithLifecycle()
        val tasks by vm.tasks.collectAsStateWithLifecycle()
        val habits by vm.habits.collectAsStateWithLifecycle()
        val habitLogs by vm.habitLogs.collectAsStateWithLifecycle()
        val focus by vm.focusSessions.collectAsStateWithLifecycle()
        val finance by vm.financeEntries.collectAsStateWithLifecycle()
        val decisions by vm.decisions.collectAsStateWithLifecycle()
        val skillProg by vm.skillNodeProgress.collectAsStateWithLifecycle()
        val achievements by vm.unlockedAchievements.collectAsStateWithLifecycle()

        var horizon by remember { mutableStateOf(TimelineHorizon.WEEK) }
        val events = remember(horizon, goals, milestones, tasks, habits, habitLogs, focus, finance, decisions, skillProg, achievements) {
            vm.buildLifeTimeline(horizon)
        }
        val totalImpactXp = remember(events) { events.sumOf { it.impactXp } }

        Scaffold(
            containerColor = c.bg,
            topBar = {
                LifeosTopBar(
                    title = "Life Timeline & Replay",
                    subtitle = "${events.size} milestone(s) in ${horizon.label} window",
                    onBack = onBack,
                )
            },
        ) { padding ->
            LifeosScrollScreen(modifier = Modifier.fillMaxSize().padding(padding), maxContentWidth = 840.dp) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricTile("Events", "${events.size}", icon = Icons.Outlined.History, accentColor = c.info, modifier = Modifier.weight(1f))
                    MetricTile("Impact XP", "+$totalImpactXp", accentColor = c.accent, modifier = Modifier.weight(1f))
                    MetricTile("Window", horizon.label, accentColor = c.warn, modifier = Modifier.weight(1f))
                }

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TimelineHorizon.entries.forEach { h ->
                        FilterChipPill(
                            label = h.label,
                            selected = horizon == h,
                            onClick = { horizon = h },
                            testTag = "timeline_horizon_${h.key}",
                        )
                    }
                }

                if (events.isEmpty()) {
                    EmptyState(
                        title = "No recorded events in this ${horizon.label.lowercase()} window",
                        hint = "Complete tasks, habits, focus sprints, skill labs, or switch horizon to Month / Year.",
                        icon = Icons.Outlined.History,
                    )
                } else {
                    events.forEach { ev ->
                        val stripe = when (ev.tone) {
                            "accent" -> c.accent
                            "info" -> c.info
                            "warn" -> c.warn
                            else -> c.line
                        }
                        LifeosCard(stripeColor = stripe, testTag = "timeline_event_${ev.id}") {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                StatusPill("${ev.category} · ${ev.dateKey}", ev.tone)
                                StatusPill("+${ev.impactXp} XP", "accent")
                            }
                            Text(ev.title, style = MaterialTheme.typography.titleSmall, color = c.text)
                            if (ev.detail.isNotBlank()) MutedText(ev.detail)
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

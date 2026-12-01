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
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import com.example.lifeos.ui.components.EmptyState
import com.example.lifeos.ui.components.Eyebrow
import com.example.lifeos.ui.components.FeatureFlagGuard
import com.example.lifeos.ui.components.FilterChipPill
import com.example.lifeos.ui.components.LifeosCard
import com.example.lifeos.ui.components.LifeosScrollScreen
import com.example.lifeos.ui.components.LifeosTextField
import com.example.lifeos.ui.components.LifeosTopBar
import com.example.lifeos.ui.components.MutedText
import com.example.lifeos.ui.components.PrimaryBtn
import com.example.lifeos.ui.components.SecondaryBtn
import com.example.lifeos.ui.components.SectionHeader
import com.example.lifeos.ui.components.StatusPill
import com.example.lifeos.ui.navigation.Route
import com.example.lifeos.ui.theme.LocalLifeosColors
import com.example.lifeos.ui.viewmodel.LifeosViewModel
import kotlinx.coroutines.launch

@Composable
fun ResearchRadarScreen(
    vm: LifeosViewModel,
    onNavigate: (Route) -> Unit,
    onBack: () -> Unit,
) {
    FeatureFlagGuard(
        vm = vm,
        flag = LifeXFeatureFlag.RESEARCH_RADAR,
        title = "Personal Research Radar",
        onBack = onBack,
    ) {
        val c = LocalLifeosColors.current
        val scope = rememberCoroutineScope()
        val topics by vm.researchTopics.collectAsStateWithLifecycle()
        val discoveries by vm.researchDiscoveries.collectAsStateWithLifecycle()
        val goals by vm.goals.collectAsStateWithLifecycle()

        var topicTitle by remember { mutableStateOf("") }
        var domainName by remember { mutableStateOf("Systems & AI") }
        var linkedGoalId by remember { mutableStateOf<String?>(null) }

        var selectedTopicId by remember(topics) { mutableStateOf(topics.firstOrNull()?.id) }
        var findingTitle by remember { mutableStateOf("") }
        var findingTakeaway by remember { mutableStateOf("") }

        val activeGoals = remember(goals) { goals.filter { it.status == "active" } }

        Scaffold(
            containerColor = c.bg,
            topBar = {
                LifeosTopBar(
                    title = "Personal Research Radar",
                    subtitle = "${topics.size} tracked topic(s) · ${discoveries.size} findings",
                    onBack = onBack,
                )
            },
        ) { padding ->
            LifeosScrollScreen(modifier = Modifier.fillMaxSize().padding(padding), maxContentWidth = 840.dp) {
                LifeosCard(accentBorder = c.accentDim, stripeColor = c.accent) {
                    Eyebrow("TRACK A RESEARCH SUBJECT")
                    LifeosTextField(topicTitle, { topicTitle = it }, "Research topic *", placeholder = "e.g. Zero-Trust Android Storage", testTag = "radar_topic_input")
                    LifeosTextField(domainName, { domainName = it }, "Domain", testTag = "radar_domain_input")
                    if (activeGoals.isNotEmpty()) {
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChipPill("No linked goal", linkedGoalId == null, { linkedGoalId = null })
                            activeGoals.take(6).forEach { g ->
                                FilterChipPill(g.title.take(20), linkedGoalId == g.id, { linkedGoalId = g.id })
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PrimaryBtn(
                            label = "Track Subject",
                            icon = Icons.Outlined.Add,
                            enabled = topicTitle.trim().length >= 3,
                            onClick = {
                                scope.launch {
                                    val newId = vm.saveResearchTopic(topicTitle, domainName, linkedGoalId)
                                    topicTitle = ""
                                    selectedTopicId = newId
                                }
                            },
                            testTag = "radar_add_topic_btn",
                        )
                        SecondaryBtn("Discovery Engine", onClick = { onNavigate(Route.DiscoveryEngine) }, testTag = "radar_open_discovery")
                    }
                }

                if (topics.isNotEmpty()) {
                    LifeosCard(accentBorder = c.info, stripeColor = c.info) {
                        Eyebrow("LOG RESEARCH DISCOVERY")
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            topics.forEach { t ->
                                FilterChipPill(
                                    label = t.topic.take(22),
                                    selected = selectedTopicId == t.id,
                                    onClick = { selectedTopicId = t.id },
                                    testTag = "radar_select_${t.id}",
                                )
                            }
                        }
                        LifeosTextField(findingTitle, { findingTitle = it }, "Discovery / Paper / Insight *", testTag = "radar_finding_title_input")
                        LifeosTextField(findingTakeaway, { findingTakeaway = it }, "Actionable takeaway *", singleLine = false, minLines = 2, testTag = "radar_finding_takeaway_input")
                        SecondaryBtn(
                            label = "Save Finding & Update Digest",
                            enabled = selectedTopicId != null && findingTitle.isNotBlank() && findingTakeaway.isNotBlank(),
                            onClick = {
                                val tid = selectedTopicId ?: return@SecondaryBtn
                                scope.launch {
                                    vm.addResearchDiscovery(tid, findingTitle, findingTakeaway)
                                    findingTitle = ""
                                    findingTakeaway = ""
                                }
                            },
                            testTag = "radar_save_finding_btn",
                        )
                    }
                }

                SectionHeader("Tracked Topics", subtitle = "${topics.size} active")
                if (topics.isEmpty()) {
                    EmptyState("No research topics tracked", "Add a technical, career, or strategic subject above to accumulate structured findings.", Icons.Outlined.Radar)
                } else {
                    topics.forEach { t ->
                        val goalName = t.linkedGoalId?.let { gid -> goals.firstOrNull { it.id == gid }?.title }
                        val count = discoveries.count { it.topicId == t.id }
                        LifeosCard(testTag = "radar_topic_card_${t.id}") {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        StatusPill(t.domain, "info")
                                        StatusPill("$count finding(s)", "accent")
                                    }
                                    Text(t.topic, style = MaterialTheme.typography.titleMedium, color = c.text)
                                }
                                IconButton(onClick = { scope.launch { vm.deleteResearchTopic(t.id) } }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete topic", tint = c.muted)
                                }
                            }
                            if (goalName != null) MutedText("Linked Goal: $goalName")
                            if (t.summaryDigest.isNotBlank()) {
                                Text(t.summaryDigest, style = MaterialTheme.typography.bodySmall, color = c.sub)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

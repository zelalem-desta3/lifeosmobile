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
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.TaskAlt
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.lifeos.domain.SearchResultItem
import com.example.lifeos.domain.SecondBrainEngine
import com.example.lifeos.ui.components.EmptyState
import com.example.lifeos.ui.components.Eyebrow
import com.example.lifeos.ui.components.FilterChipPill
import com.example.lifeos.ui.components.LifeosCard
import com.example.lifeos.ui.components.LifeosScrollScreen
import com.example.lifeos.ui.components.LifeosSearchBar
import com.example.lifeos.ui.components.LifeosTopBar
import com.example.lifeos.ui.components.MetricTile
import com.example.lifeos.ui.components.MutedText
import com.example.lifeos.ui.components.QuietBtn
import com.example.lifeos.ui.components.SecondaryBtn
import com.example.lifeos.ui.components.StatusPill
import com.example.lifeos.ui.navigation.Route
import com.example.lifeos.ui.theme.LocalLifeosColors
import com.example.lifeos.ui.viewmodel.LifeosViewModel
import kotlinx.coroutines.launch

@Composable
fun SecondBrainSearchScreen(
    vm: LifeosViewModel,
    onNavigate: (Route) -> Unit,
    onBack: () -> Unit,
) {
    val c = LocalLifeosColors.current
    val scope = rememberCoroutineScope()
    val privacy by vm.intelligencePrivacy.collectAsStateWithLifecycle()
    val notes by vm.knowledgeNotes.collectAsStateWithLifecycle()
    val goals by vm.goals.collectAsStateWithLifecycle()
    val milestones by vm.milestones.collectAsStateWithLifecycle()
    val tasks by vm.tasks.collectAsStateWithLifecycle()
    val habits by vm.habits.collectAsStateWithLifecycle()
    val decisions by vm.decisions.collectAsStateWithLifecycle()
    val reflections by vm.dailyReflections.collectAsStateWithLifecycle()

    var query by remember { mutableStateOf("") }
    var selectedTag by remember { mutableStateOf<String?>(null) }
    var sourceFilter by remember { mutableStateOf("all") }
    var expandedItemId by remember { mutableStateOf<String?>(null) }
    var summaryTextById by remember { mutableStateOf<Map<String, String>>(emptyMap()) }

    val tags = remember(notes) { SecondBrainEngine.allTags(notes) }
    val allResults = remember(query, selectedTag, privacy, notes, goals, milestones, tasks, habits, decisions, reflections) {
        SecondBrainEngine.searchAll(
            query = query,
            selectedTag = selectedTag,
            privacy = privacy,
            notes = notes,
            goals = goals,
            milestones = milestones,
            tasks = tasks,
            habits = habits,
            decisions = decisions,
            reflections = reflections,
            books = vm.books,
        )
    }
    val filtered = remember(allResults, sourceFilter) {
        if (sourceFilter == "all") allResults else allResults.filter { it.sourceType == sourceFilter }
    }

    Scaffold(
        containerColor = c.bg,
        topBar = { LifeosTopBar(title = "Second Brain & Search", subtitle = "Offline semantic personal index", onBack = onBack) },
    ) { padding ->
        LifeosScrollScreen(modifier = Modifier.fillMaxSize().padding(padding), maxContentWidth = 840.dp) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile("Matches", "${filtered.size}", icon = Icons.Outlined.Search, accentColor = c.accent, modifier = Modifier.weight(1f))
                MetricTile("Notes", "${notes.size}", icon = Icons.Outlined.Hub, accentColor = c.info, modifier = Modifier.weight(1f))
                MetricTile("Tags", "${tags.size}", icon = Icons.Outlined.MenuBook, accentColor = c.warn, modifier = Modifier.weight(1f))
            }

            LifeosCard(accentBorder = c.accentDim, stripeColor = c.accent, elevated = true) {
                Eyebrow("GLOBAL OFFLINE + SEMANTIC SEARCH")
                LifeosSearchBar(
                    query = query,
                    onQueryChange = { query = it },
                    placeholder = "Search notes, goals, tasks, habits, books…",
                    testTag = "sb_search_input",
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf("all" to "All", "note" to "Notes", "goal" to "Goals", "task" to "Tasks", "habit" to "Habits", "decision" to "Decisions", "book" to "Library").forEach { (k, lbl) ->
                        FilterChipPill(
                            label = lbl,
                            selected = sourceFilter == k,
                            onClick = { sourceFilter = k },
                            testTag = "sb_filter_$k",
                        )
                    }
                }
                if (tags.isNotEmpty()) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        FilterChipPill("All tags", selectedTag == null, { selectedTag = null }, testTag = "sb_tag_all")
                        tags.forEach { tag ->
                            FilterChipPill("#$tag", selectedTag == tag, { selectedTag = if (selectedTag == tag) null else tag }, testTag = "sb_tag_$tag")
                        }
                    }
                }
                MutedText("${filtered.size} matching record${if (filtered.size == 1) "" else "s"} (filtered by your Privacy Settings)")
            }

            if (filtered.isEmpty()) {
                EmptyState(
                    title = "No matching records",
                    hint = "Try a different keyword or add notes inside Second Brain.",
                    icon = Icons.Outlined.Search,
                    actionLabel = "Add Note",
                    onAction = { onNavigate(Route.FeatureModule("knowledge")) },
                )
            } else {
                filtered.take(35).forEach { item ->
                    SearchResultCard(
                        item = item,
                        expanded = expandedItemId == item.id,
                        related = remember(item.id, allResults) { SecondBrainEngine.findRelated(item, allResults, 3) },
                        summaryText = summaryTextById[item.id],
                        onToggleExpand = { expandedItemId = if (expandedItemId == item.id) null else item.id },
                        onSummarize = {
                            val noteRec = notes.firstOrNull { it.id == item.id }
                            val body = noteRec?.fields?.get("body") ?: item.snippet
                            val next = noteRec?.fields?.get("nextAction")
                            summaryTextById = summaryTextById + (item.id to SecondBrainEngine.offlineSummarizeNote(item.title, body, next))
                        },
                        onConvert = { kind ->
                            scope.launch {
                                val msg = vm.convertSecondBrainToItem(item.title, item.snippet, kind)
                                vm.showMessage(msg)
                            }
                        },
                        onOpenTarget = {
                            when (item.sourceType) {
                                "goal" -> onNavigate(Route.GoalDetail(item.id))
                                "task" -> onNavigate(Route.Planner)
                                "habit" -> onNavigate(Route.Habits)
                                "book" -> onNavigate(Route.BookReader(item.id))
                                "note" -> onNavigate(Route.FeatureModule("knowledge"))
                                else -> onNavigate(Route.Decisions)
                            }
                        },
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun SearchResultCard(
    item: SearchResultItem,
    expanded: Boolean,
    related: List<SearchResultItem>,
    summaryText: String?,
    onToggleExpand: () -> Unit,
    onSummarize: () -> Unit,
    onConvert: (String) -> Unit,
    onOpenTarget: () -> Unit,
) {
    val c = LocalLifeosColors.current
    val stripe = when (item.sourceType) {
        "goal", "habit" -> c.accent
        "decision" -> c.warn
        else -> c.info
    }
    LifeosCard(onClick = onToggleExpand, stripeColor = stripe, testTag = "sb_result_${item.id}") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StatusPill(item.sourceType.uppercase(), "info")
            if (item.tags.isNotEmpty()) {
                MutedText(item.tags.take(3).joinToString(" · "))
            }
        }
        Text(item.title, style = MaterialTheme.typography.titleMedium, color = c.text)
        if (item.snippet.isNotBlank()) MutedText(item.snippet)

        if (summaryText != null) {
            LifeosCard(backgroundColor = c.surface2) {
                Eyebrow("OFFLINE SUMMARY")
                Text(summaryText, style = MaterialTheme.typography.bodyMedium, color = c.text)
            }
        }

        if (expanded) {
            if (related.isNotEmpty()) {
                Eyebrow("RELATED CONNECTIONS")
                related.forEach { rel ->
                    MutedText("• [${rel.sourceType}] ${rel.title}")
                }
            }
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SecondaryBtn("Summarize", icon = Icons.Outlined.AutoAwesome, onClick = onSummarize, testTag = "sb_summarize_${item.id}")
                SecondaryBtn("+ Task", icon = Icons.Outlined.TaskAlt, onClick = { onConvert("task") }, testTag = "sb_to_task_${item.id}")
                SecondaryBtn("+ Habit", icon = Icons.Outlined.Repeat, onClick = { onConvert("habit") }, testTag = "sb_to_habit_${item.id}")
                SecondaryBtn("+ Goal", icon = Icons.Outlined.Flag, onClick = { onConvert("goal") }, testTag = "sb_to_goal_${item.id}")
                QuietBtn("Open", onOpenTarget, testTag = "sb_open_${item.id}")
            }
        }
    }
}

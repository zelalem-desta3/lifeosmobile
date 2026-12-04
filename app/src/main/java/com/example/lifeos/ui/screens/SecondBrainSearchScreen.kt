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
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.TaskAlt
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
import com.example.lifeos.domain.SearchResultItem
import com.example.lifeos.domain.SecondBrainEngine
import com.example.lifeos.domain.library.CuratedLibraryCatalog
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
    val emailMessages by vm.emailMessages.collectAsStateWithLifecycle()
    val bookProgressList by vm.bookProgressList.collectAsStateWithLifecycle()
    val customBooks by vm.customBooks.collectAsStateWithLifecycle()
    val knowledgeEdges by vm.knowledgeEdges.collectAsStateWithLifecycle()
    val savedSearches by vm.savedSearches.collectAsStateWithLifecycle()
    val documents by vm.documents.collectAsStateWithLifecycle()
    val opportunities by vm.opportunities.collectAsStateWithLifecycle()
    val experiments by vm.lifeExperiments.collectAsStateWithLifecycle()
    val meetings by vm.meetings.collectAsStateWithLifecycle()
    val githubRepos by vm.devopsGithubRepos.collectAsStateWithLifecycle()
    val apiRequests by vm.devopsApiRequests.collectAsStateWithLifecycle()
    val mergedBooks = remember(vm.books, customBooks) { CuratedLibraryCatalog.mergedBooks(vm.books, customBooks) }

    var query by remember { mutableStateOf("") }
    var selectedTag by remember { mutableStateOf<String?>(null) }
    var sourceFilter by remember { mutableStateOf("all") }
    var expandedItemId by remember { mutableStateOf<String?>(null) }
    var summaryTextById by remember { mutableStateOf<Map<String, String>>(emptyMap()) }

    val tags = remember(notes) { SecondBrainEngine.allTags(notes) }
    val allResults = remember(
        query, selectedTag, privacy, notes, goals, milestones, tasks, habits, decisions, reflections,
        mergedBooks, emailMessages, bookProgressList, documents, opportunities, experiments, meetings, githubRepos, apiRequests,
    ) {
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
            books = mergedBooks,
            emails = emailMessages,
            bookProgressList = bookProgressList,
            documents = documents,
            opportunities = opportunities,
            experiments = experiments,
            meetings = meetings,
            githubRepos = githubRepos,
            apiRequests = apiRequests,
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
                MetricTile("Backlinks", "${knowledgeEdges.size}", icon = Icons.Outlined.MenuBook, accentColor = c.warn, modifier = Modifier.weight(1f))
            }

            LifeosCard(accentBorder = c.accentDim, stripeColor = c.accent, elevated = true) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Eyebrow("GLOBAL OFFLINE + SEMANTIC SEARCH")
                    QuietBtn("Knowledge Graph", icon = Icons.Outlined.Hub, onClick = { onNavigate(Route.KnowledgeGraph) }, testTag = "sb_open_knowledge_graph")
                }
                LifeosSearchBar(
                    query = query,
                    onQueryChange = { query = it },
                    placeholder = "Search notes, goals, tasks, emails, highlights, books…",
                    testTag = "sb_search_input",
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(
                        "all" to "All",
                        "note" to "Notes",
                        "document" to "Docs",
                        "goal" to "Goals",
                        "task" to "Tasks",
                        "meeting" to "Meetings",
                        "opportunity" to "Opportunities",
                        "experiment" to "Experiments",
                        "devops" to "DevOps",
                        "habit" to "Habits",
                        "decision" to "Decisions",
                        "book" to "Library",
                        "highlight" to "Highlights",
                        "email" to "Emails",
                    ).forEach { (k, lbl) ->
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MutedText("${filtered.size} matching record${if (filtered.size == 1) "" else "s"} (${tags.size} tags · Privacy active)")
                    SecondaryBtn(
                        label = "Save Search",
                        icon = Icons.Outlined.BookmarkAdd,
                        enabled = query.isNotBlank() || sourceFilter != "all" || selectedTag != null,
                        onClick = {
                            scope.launch {
                                val lbl = listOfNotNull(
                                    query.trim().takeIf { it.isNotBlank() },
                                    sourceFilter.takeIf { it != "all" }?.uppercase(),
                                    selectedTag?.let { "#$it" },
                                ).joinToString(" · ").ifBlank { "Saved Query" }
                                vm.saveSavedSearch(lbl, query, sourceFilter, selectedTag)
                            }
                        },
                        testTag = "sb_save_search_btn",
                    )
                }
                if (savedSearches.isNotEmpty()) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        savedSearches.forEach { ss ->
                            val q = ss.fields["query"].orEmpty()
                            val src = ss.fields["source"] ?: "all"
                            val tg = ss.fields["tag"]
                            val lbl = ss.fields["label"] ?: "Saved"
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                FilterChipPill(
                                    label = lbl,
                                    selected = query == q && sourceFilter == src && selectedTag == tg,
                                    onClick = {
                                        query = q
                                        sourceFilter = src
                                        selectedTag = tg
                                    },
                                    testTag = "sb_saved_search_${ss.id}",
                                )
                                IconButton(
                                    onClick = { scope.launch { vm.deleteSavedSearch(ss.id) } },
                                    modifier = Modifier.testTag("sb_delete_saved_${ss.id}"),
                                ) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete saved search", tint = c.muted)
                                }
                            }
                        }
                    }
                }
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
                                "highlight" -> onNavigate(Route.LibraryList)
                                "email" -> onNavigate(Route.IntegrationsCenter)
                                "note" -> onNavigate(Route.FeatureModule("knowledge"))
                                "document" -> onNavigate(Route.DocumentStudio)
                                "opportunity" -> onNavigate(Route.OpportunityHub)
                                "experiment" -> onNavigate(Route.ExperimentsLab)
                                "meeting" -> onNavigate(Route.MeetingIntelligence)
                                "devops" -> onNavigate(Route.DevOpsCenter)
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

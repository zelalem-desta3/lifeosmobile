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
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.lifeos.domain.DecisionCriterion
import com.example.lifeos.domain.DecisionOption
import com.example.lifeos.domain.DecisionRecord
import com.example.lifeos.domain.todayDateKey
import com.example.lifeos.ui.components.CategoryBreakdownBars
import com.example.lifeos.ui.components.EmptyState
import com.example.lifeos.ui.components.Eyebrow
import com.example.lifeos.ui.components.FilterChipPill
import com.example.lifeos.ui.components.LifeosCard
import com.example.lifeos.ui.components.LifeosScrollScreen
import com.example.lifeos.ui.components.LifeosTextField
import com.example.lifeos.ui.components.LifeosTopBar
import com.example.lifeos.ui.components.MetricTile
import com.example.lifeos.ui.components.ModuleIconBadge
import com.example.lifeos.ui.components.MutedText
import com.example.lifeos.ui.components.PrimaryBtn
import com.example.lifeos.ui.components.QuietBtn
import com.example.lifeos.ui.components.SecondaryBtn
import com.example.lifeos.ui.components.SectionHeading
import com.example.lifeos.ui.components.StatusPill
import com.example.lifeos.ui.navigation.Route
import com.example.lifeos.ui.theme.LocalLifeosColors
import com.example.lifeos.ui.viewmodel.LifeosViewModel
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

@Composable
fun DecisionLabScreen(
    vm: LifeosViewModel,
    onNavigate: (Route) -> Unit,
    onBack: () -> Unit,
) {
    val c = LocalLifeosColors.current
    val scope = rememberCoroutineScope()
    val decisions by vm.decisions.collectAsStateWithLifecycle()
    val sessionEmail by vm.sessionEmail.collectAsStateWithLifecycle()
    val featureFlags by vm.featureFlagsX.collectAsStateWithLifecycle()

    var showEditor by remember { mutableStateOf(false) }
    var editingId by remember { mutableStateOf<String?>(null) }
    var title by remember { mutableStateOf("") }
    var contextText by remember { mutableStateOf("") }
    val criteria = remember { mutableStateListOf<DecisionCriterion>() }
    val options = remember { mutableStateListOf<DecisionOption>() }
    var newCriterionName by remember { mutableStateOf("") }
    var newCriterionWeight by remember { mutableIntStateOf(5) }
    var newOptionName by remember { mutableStateOf("") }
    val scoreDrafts = remember { mutableStateMapOf<String, Int>() } // "$optId::$critId" -> 1..10

    fun resetEditor(existing: DecisionRecord? = null) {
        editingId = existing?.id
        title = existing?.title ?: ""
        contextText = existing?.context ?: ""
        criteria.clear()
        options.clear()
        scoreDrafts.clear()
        if (existing != null) {
            criteria.addAll(existing.criteria)
            options.addAll(existing.options)
            existing.options.forEach { opt ->
                opt.scores.forEach { (cid, sc) -> scoreDrafts["${opt.id}::$cid"] = sc }
            }
        } else {
            val c1 = DecisionCriterion(UUID.randomUUID().toString(), "Long-term upside", 8)
            val c2 = DecisionCriterion(UUID.randomUUID().toString(), "Reversibility / risk", 6)
            criteria.addAll(listOf(c1, c2))
            val o1 = DecisionOption(UUID.randomUUID().toString(), "Option A")
            val o2 = DecisionOption(UUID.randomUUID().toString(), "Option B")
            options.addAll(listOf(o1, o2))
            listOf(o1, o2).forEach { o -> listOf(c1, c2).forEach { cr -> scoreDrafts["${o.id}::${cr.id}"] = 6 } }
        }
        showEditor = true
    }

    fun computeWeightedTotals(opts: List<DecisionOption>, crits: List<DecisionCriterion>): List<Pair<DecisionOption, Double>> {
        val totalWeight = crits.sumOf { it.weight }.coerceAtLeast(1)
        return opts.map { opt ->
            val sum = crits.sumOf { cr ->
                val sc = scoreDrafts["${opt.id}::${cr.id}"] ?: opt.scores[cr.id] ?: 5
                sc * cr.weight
            }
            opt to (sum.toDouble() / totalWeight)
        }.sortedByDescending { it.second }
    }

    Scaffold(
        containerColor = c.bg,
        topBar = {
            LifeosTopBar(
                title = "Decision Lab",
                subtitle = "${decisions.size} weighted decision${if (decisions.size == 1) "" else "s"}",
                onBack = onBack,
                actions = {
                    IconButton(onClick = { resetEditor(null) }, modifier = Modifier.testTag("decision_add_btn")) {
                        Icon(Icons.Outlined.Add, contentDescription = "New decision", tint = c.accent)
                    }
                },
            )
        },
    ) { padding ->
        LifeosScrollScreen(modifier = Modifier.fillMaxSize().padding(padding), maxContentWidth = 840.dp) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile("Total", "${decisions.size}", icon = Icons.Outlined.Analytics, accentColor = c.info, modifier = Modifier.weight(1f))
                MetricTile("Decided", "${decisions.count { it.status == "Decided" }}", accentColor = c.accent, modifier = Modifier.weight(1f))
                MetricTile("Evaluating", "${decisions.count { it.status != "Decided" }}", accentColor = c.warn, modifier = Modifier.weight(1f))
            }

            LifeosCard(stripeColor = c.accent, elevated = true) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    ModuleIconBadge(icon = Icons.Outlined.Analytics)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Eyebrow("WEIGHTED DECISION MATRIX")
                        MutedText("Score options against weighted criteria offline, run an AI Bias Check, and convert winning choices directly into Goals.")
                    }
                }
                PrimaryBtn(
                    label = if (showEditor) "Close Matrix" else "New Weighted Decision",
                    onClick = { if (showEditor) showEditor = false else resetEditor(null) },
                    testTag = "decision_toggle_editor",
                )
            }

            if (showEditor) {
                LifeosCard(accentBorder = c.accentDim) {
                    Eyebrow(if (editingId == null) "NEW DECISION MATRIX" else "EDIT DECISION")
                    LifeosTextField(title, { title = it }, "Decision question *", placeholder = "e.g. Accept Staff Engineer offer vs. stay", testTag = "dec_title_input")
                    LifeosTextField(contextText, { contextText = it }, "Stakes & constraints", singleLine = false, minLines = 2, testTag = "dec_ctx_input")

                    SectionHeading("1. Weighted Criteria (${criteria.size})")
                    criteria.forEachIndexed { idx, cr ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("${cr.name} (wt ${cr.weight}/10)", style = MaterialTheme.typography.bodyMedium, color = c.text, modifier = Modifier.weight(1f))
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                QuietBtn("-", { if (cr.weight > 1) criteria[idx] = cr.copy(weight = cr.weight - 1) })
                                QuietBtn("+", { if (cr.weight < 10) criteria[idx] = cr.copy(weight = cr.weight + 1) })
                                IconButton(onClick = { criteria.removeAt(idx) }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove criterion", tint = c.muted)
                                }
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        LifeosTextField(newCriterionName, { newCriterionName = it }, "Add criterion", modifier = Modifier.weight(1f), testTag = "dec_new_crit_input")
                        QuietBtn("-", { if (newCriterionWeight > 1) newCriterionWeight-- }, testTag = "dec_new_crit_minus")
                        StatusPill("wt $newCriterionWeight", "info")
                        QuietBtn("+", { if (newCriterionWeight < 10) newCriterionWeight++ }, testTag = "dec_new_crit_plus")
                    }
                    SecondaryBtn("Add Criterion (wt $newCriterionWeight/10)", enabled = newCriterionName.isNotBlank(), onClick = {
                        criteria.add(DecisionCriterion(UUID.randomUUID().toString(), newCriterionName.trim(), newCriterionWeight))
                        newCriterionName = ""
                    }, modifier = Modifier.fillMaxWidth(), testTag = "dec_add_crit_btn")

                    SectionHeading("2. Options & Scores (${options.size})")
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        LifeosTextField(newOptionName, { newOptionName = it }, "Add option", modifier = Modifier.weight(1f), testTag = "dec_new_opt_input")
                        SecondaryBtn("Add Option", enabled = newOptionName.isNotBlank(), onClick = {
                            options.add(DecisionOption(UUID.randomUUID().toString(), newOptionName.trim()))
                            newOptionName = ""
                        })
                    }

                    options.forEachIndexed { oIdx, opt ->
                        LifeosCard(backgroundColor = c.surface2) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(opt.name, style = MaterialTheme.typography.titleMedium, color = c.text)
                                IconButton(onClick = { options.removeAt(oIdx) }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove option", tint = c.bad)
                                }
                            }
                            criteria.forEach { cr ->
                                val key = "${opt.id}::${cr.id}"
                                val curScore = scoreDrafts[key] ?: 5
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("${cr.name} (x${cr.weight})", style = MaterialTheme.typography.bodyMedium, color = c.sub, modifier = Modifier.weight(1f))
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                        FilterChipPill("-1", false, { scoreDrafts[key] = (curScore - 1).coerceAtLeast(1) })
                                        StatusPill("$curScore/10", "accent")
                                        FilterChipPill("+1", false, { scoreDrafts[key] = (curScore + 1).coerceAtMost(10) })
                                    }
                                }
                            }
                        }
                    }

                    val liveRanked = computeWeightedTotals(options, criteria)
                    if (liveRanked.isNotEmpty() && criteria.isNotEmpty()) {
                        Eyebrow("LIVE RANKING")
                        CategoryBreakdownBars(
                            items = liveRanked.map { it.first.name to it.second },
                            valueFormatter = { "${String.format("%.1f", it)}/10" },
                        )
                    }

                    PrimaryBtn(
                        label = "Save Decision",
                        enabled = title.trim().isNotEmpty() && options.isNotEmpty(),
                        onClick = {
                            val builtOptions = options.map { opt ->
                                val sc = criteria.associate { cr -> cr.id to (scoreDrafts["${opt.id}::${cr.id}"] ?: 5) }
                                opt.copy(scores = sc)
                            }
                            val existing = decisions.firstOrNull { it.id == editingId }
                            val winnerId = computeWeightedTotals(builtOptions, criteria).firstOrNull()?.first?.id
                            val rec = DecisionRecord(
                                id = editingId ?: UUID.randomUUID().toString(),
                                createdAt = existing?.createdAt ?: 0L,
                                title = title.trim(),
                                context = contextText.trim(),
                                status = "Evaluating",
                                criteria = criteria.toList(),
                                options = builtOptions,
                                chosenOptionId = winnerId,
                            )
                            scope.launch {
                                vm.saveDecision(rec)
                                showEditor = false
                                editingId = null
                                vm.showMessage("Decision saved.")
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "dec_save_btn",
                    )
                }
            }

            SectionHeading("Saved Decisions (${decisions.size})")
            if (decisions.isEmpty()) {
                EmptyState(
                    title = "No decisions yet",
                    hint = "Create a weighted matrix to remove guesswork from high-stakes choices.",
                    icon = Icons.Outlined.Analytics,
                    actionLabel = "Create decision",
                    onAction = { resetEditor(null) },
                )
            } else {
                decisions.sortedByDescending { it.updatedAt }.forEach { dec ->
                    val ranked = remember(dec) {
                        val totalW = dec.criteria.sumOf { it.weight }.coerceAtLeast(1)
                        dec.options.map { opt ->
                            val sum = dec.criteria.sumOf { cr -> (opt.scores[cr.id] ?: 5) * cr.weight }
                            opt to (sum.toDouble() / totalW)
                        }.sortedByDescending { it.second }
                    }
                    val winner = ranked.firstOrNull()?.first
                    LifeosCard(accentBorder = c.line, testTag = "dec_card_${dec.id}") {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(dec.title, style = MaterialTheme.typography.titleMedium, color = c.text, modifier = Modifier.weight(1f))
                            StatusPill(dec.status, if (dec.status == "Decided") "accent" else "info")
                        }
                        if (dec.context.isNotBlank()) MutedText(dec.context)
                        if (ranked.isNotEmpty()) {
                            CategoryBreakdownBars(
                                items = ranked.map { it.first.name to it.second },
                                valueFormatter = { "${String.format("%.1f", it)}/10" },
                            )
                        }
                        if (featureFlags.isEnabled(com.example.lifeos.domain.LifeXFeatureFlag.DECISION_ARENA) && dec.options.isNotEmpty()) {
                            val arena = remember(dec) { vm.evaluateDecisionArena(dec) }
                            LifeosCard(backgroundColor = c.surface2, testTag = "dec_arena_${dec.id}") {
                                Eyebrow("DECISION ARENA SCENARIO MATRIX")
                                arena.forEach { outcome ->
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(outcome.optionTitle, style = MaterialTheme.typography.labelLarge, color = c.text)
                                            StatusPill("${outcome.confidencePct}% conf · ${outcome.reversibility.substringBefore(" ")}", "info")
                                        }
                                        MutedText("Upside: ${outcome.bestCase}")
                                        MutedText("Downside: ${outcome.worstCase}")
                                        MutedText("Opportunity Cost: ${outcome.opportunityCost}")
                                    }
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            SecondaryBtn("Edit", { resetEditor(dec) }, testTag = "dec_edit_${dec.id}")
                            if (winner != null) {
                                SecondaryBtn("→ Goal from Winner", onClick = {
                                    scope.launch {
                                        val gid = vm.createGoal("${dec.title}: ${winner.name}", dec.context, "career", "high", null, null, null)
                                        vm.saveDecision(dec.copy(status = "Decided", chosenOptionId = winner.id))
                                        vm.showMessage("Winner promoted to Goal!")
                                        onNavigate(Route.GoalDetail(gid))
                                    }
                                }, testTag = "dec_promote_${dec.id}")
                                QuietBtn("→ Task", onClick = {
                                    scope.launch {
                                        vm.addTask("Execute decision: ${winner.name}", priority = "high", dueAt = todayDateKey())
                                        vm.showMessage("Added action to Planner.")
                                    }
                                })
                            }
                            QuietBtn("AI Bias Check", onClick = {
                                scope.launch {
                                    val summary = ranked.joinToString(", ") { "${it.first.name} (${String.format("%.1f", it.second)}/10)" }
                                    vm.askCoach("Check my weighted decision '${dec.title}' for cognitive biases or blind spots. Context: ${dec.context}. Rankings: $summary.")
                                    onNavigate(Route.Coach)
                                }
                            })
                            if (sessionEmail.isNotBlank()) {
                                QuietBtn("Push Cloud", onClick = {
                                    scope.launch {
                                        val body = Json.encodeToString(dec)
                                        vm.apiClient.requestJson("POST", "/decisions", body)
                                            .onSuccess { vm.showMessage("Pushed decision to server.") }
                                            .onFailure { vm.showMessage(it.message ?: "Cloud push failed.") }
                                    }
                                })
                            }
                            IconButton(onClick = { scope.launch { vm.deleteDecision(dec.id) } }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete decision", tint = c.bad)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

package com.example.lifeos.ui.screens

import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.outlined.Assignment
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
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
import com.example.lifeos.domain.QuestionnaireEngine
import com.example.lifeos.domain.QuestionnaireRun
import com.example.lifeos.domain.TemplateQuestion
import com.example.lifeos.domain.dateKeyFromMillis
import com.example.lifeos.ui.components.EmptyState
import com.example.lifeos.ui.components.Eyebrow
import com.example.lifeos.ui.components.FilterChipPill
import com.example.lifeos.ui.components.LifeosCard
import com.example.lifeos.ui.components.LifeosScrollScreen
import com.example.lifeos.ui.components.LifeosSearchBar
import com.example.lifeos.ui.components.LifeosTextField
import com.example.lifeos.ui.components.LifeosTopBar
import com.example.lifeos.ui.components.MutedText
import com.example.lifeos.ui.components.PrimaryBtn
import com.example.lifeos.ui.components.ProgressBar
import com.example.lifeos.ui.components.SecondaryBtn
import com.example.lifeos.ui.components.SectionHeader
import com.example.lifeos.ui.components.StatusPill
import com.example.lifeos.ui.navigation.Route
import com.example.lifeos.ui.theme.LocalLifeosColors
import com.example.lifeos.ui.viewmodel.LifeosViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.util.UUID

@Composable
fun QuestionnairesListScreen(
    vm: LifeosViewModel,
    onNavigate: (Route) -> Unit,
    onBack: () -> Unit,
) {
    val c = LocalLifeosColors.current
    val scope = rememberCoroutineScope()
    val templates = vm.templates
    val runs by vm.questionnaireRuns.collectAsStateWithLifecycle()

    var search by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }

    val categories = remember(templates) {
        listOf("All") + templates.map { it.category }.distinct().sorted()
    }
    val filtered = remember(templates, search, selectedCategory) {
        templates.filter { t ->
            (selectedCategory == "All" || t.category == selectedCategory) &&
                (search.isBlank() || t.name.contains(search, ignoreCase = true) || t.description.contains(search, ignoreCase = true))
        }
    }

    Scaffold(
        containerColor = c.bg,
        topBar = {
            LifeosTopBar(
                title = "Questionnaires",
                subtitle = "${templates.size} domain assessments · ${runs.size} saved",
                onBack = onBack,
            )
        },
    ) { padding ->
        LifeosScrollScreen(modifier = Modifier.fillMaxSize().padding(padding), maxContentWidth = 840.dp) {
            LifeosSearchBar(
                query = search,
                onQueryChange = { search = it },
                placeholder = "Search 22 assessments (Career, Sleep, Finance…)",
                testTag = "q_search_input",
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                categories.forEach { cat ->
                    FilterChipPill(cat, selectedCategory == cat, { selectedCategory = cat }, testTag = "q_cat_$cat")
                }
            }

            if (runs.isNotEmpty()) {
                SectionHeader(title = "Recent Submissions & Drafts", subtitle = "${runs.size} total")
                runs.sortedByDescending { it.updatedAt }.take(5).forEach { run ->
                    val tpl = templates.firstOrNull { it.familyId == run.familyId }
                    LifeosCard(
                        onClick = { onNavigate(Route.QuestionnaireWizard(run.familyId, run.goalId)) },
                        stripeColor = if (run.status == "completed") c.accent else c.warn,
                        testTag = "q_run_${run.id}",
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(tpl?.name ?: run.familyId, style = MaterialTheme.typography.titleMedium, color = c.text)
                                MutedText("Updated ${dateKeyFromMillis(run.updatedAt)}")
                            }
                            StatusPill(
                                label = run.status.replaceFirstChar { it.uppercase() },
                                tone = if (run.status == "completed") "accent" else "warn",
                            )
                            IconButton(onClick = { scope.launch { vm.deleteQuestionnaireRun(run.id) } }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete submission", tint = c.muted)
                            }
                        }
                        if (run.status == "completed" && tpl != null) {
                            SecondaryBtn(
                                label = "AI Diagnosis & Action Plan ✨",
                                onClick = {
                                    scope.launch {
                                        val summary = QuestionnaireEngine.summarize(tpl, run.answers)
                                        vm.askCoach(
                                            prompt = "Interpret my completed '${tpl.name}' assessment and propose 1 concrete Goal and 2 starter tasks:\n$summary",
                                            goalId = run.goalId,
                                        )
                                        onNavigate(Route.Coach)
                                    }
                                },
                                testTag = "q_run_ai_${run.id}",
                            )
                        }
                    }
                }
            }

            SectionHeader(title = "Templates", subtitle = "${filtered.size} matching")
            if (filtered.isEmpty()) {
                EmptyState("No matching templates", "Try clearing your search or category filter.", Icons.Outlined.Assignment)
            } else {
                filtered.forEach { tpl ->
                    val activeDraft = runs.firstOrNull { it.familyId == tpl.familyId && it.status == "draft" }
                    LifeosCard(
                        onClick = { onNavigate(Route.QuestionnaireWizard(tpl.familyId, null)) },
                        stripeColor = if (activeDraft != null) c.warn else c.info,
                        testTag = "q_tpl_${tpl.familyId}",
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(tpl.name, style = MaterialTheme.typography.titleMedium, color = c.text, modifier = Modifier.weight(1f))
                            StatusPill(label = tpl.category, tone = if (activeDraft != null) "warn" else "info")
                        }
                        MutedText(tpl.description)
                        MutedText("${tpl.questions.size} questions · ${tpl.sections.size} sections" + if (activeDraft != null) " · Draft saved" else "")
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
fun QuestionnaireWizardScreen(
    vm: LifeosViewModel,
    familyId: String,
    goalId: String?,
    onBack: () -> Unit,
) {
    val c = LocalLifeosColors.current
    val scope = rememberCoroutineScope()
    val tpl = remember(familyId) { vm.templates.firstOrNull { it.familyId == familyId } }
    val runs by vm.questionnaireRuns.collectAsStateWithLifecycle()
    val goals by vm.goals.collectAsStateWithLifecycle()

    if (tpl == null) {
        Scaffold(containerColor = c.bg, topBar = { LifeosTopBar(title = "Questionnaire", onBack = onBack) }) { p ->
            LifeosScrollScreen(Modifier.padding(p)) { EmptyState("Template not found", "Return to pick a questionnaire.") }
        }
        return
    }

    val existingDraft = remember(runs, familyId) {
        runs.filter { it.familyId == familyId }.maxByOrNull { it.updatedAt }
    }
    var runId by remember(familyId) { mutableStateOf(existingDraft?.id ?: UUID.randomUUID().toString()) }
    var selectedGoalId by remember(familyId) { mutableStateOf(goalId ?: existingDraft?.goalId) }
    val answers = remember(familyId) {
        mutableStateMapOf<String, JsonElement>().apply {
            existingDraft?.answers?.let { putAll(it) }
        }
    }
    var sectionIndex by remember { mutableIntStateOf(0) }
    var submitError by remember { mutableStateOf<String?>(null) }
    var hydrated by remember(familyId) { mutableStateOf(false) }

    LaunchedEffect(existingDraft?.id) {
        if (!hydrated && existingDraft != null && answers.isEmpty()) {
            answers.putAll(existingDraft.answers)
            runId = existingDraft.id
            if (selectedGoalId == null) selectedGoalId = existingDraft.goalId
            hydrated = true
        }
    }

    val answerSnapshot = answers.toMap()
    val sections = remember(tpl, answerSnapshot) { QuestionnaireEngine.sectionsWithQuestions(tpl, answerSnapshot) }
    val prog = remember(tpl, answerSnapshot) { QuestionnaireEngine.progress(tpl, answerSnapshot) }

    // Debounced draft autosave when answers change
    LaunchedEffect(answerSnapshot, selectedGoalId) {
        if (answerSnapshot.isNotEmpty()) {
            delay(800L)
            vm.saveQuestionnaireRun(
                QuestionnaireRun(
                    id = runId,
                    familyId = familyId,
                    goalId = selectedGoalId,
                    answers = answerSnapshot,
                    status = existingDraft?.status?.takeIf { it == "completed" } ?: "draft",
                ),
            )
        }
    }

    val safeIndex = sectionIndex.coerceIn(0, (sections.size - 1).coerceAtLeast(0))
    val currentSection = sections.getOrNull(safeIndex)

    Scaffold(
        containerColor = c.bg,
        topBar = {
            LifeosTopBar(
                title = tpl.name,
                subtitle = "${tpl.category} · ${prog.percent}% complete",
                onBack = onBack,
            )
        },
    ) { padding ->
        LifeosScrollScreen(modifier = Modifier.fillMaxSize().padding(padding), maxContentWidth = 840.dp) {
            LifeosCard(accentBorder = c.accentDim) {
                Eyebrow("${tpl.category} · ${prog.percent}% COMPLETE")
                ProgressBar(fraction = prog.percent / 100f)
                MutedText("${prog.answered}/${prog.total} answered · ${prog.missing} required remaining")

                val activeGoals = goals.filter { it.status == "active" }
                if (activeGoals.isNotEmpty()) {
                    Text("Attach evidence to goal (optional):", style = MaterialTheme.typography.labelMedium, color = c.sub)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChipPill("None", selectedGoalId == null, { selectedGoalId = null }, testTag = "qw_goal_none")
                        activeGoals.forEach { g ->
                            FilterChipPill(
                                label = g.title.take(24),
                                selected = selectedGoalId == g.id,
                                onClick = { selectedGoalId = g.id },
                                testTag = "qw_goal_${g.id}",
                            )
                        }
                    }
                }
            }

            if (sections.size > 1) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    sections.forEachIndexed { idx, sw ->
                        FilterChipPill(
                            label = "${idx + 1}. ${sw.section.title}",
                            selected = idx == safeIndex,
                            onClick = { sectionIndex = idx },
                            testTag = "qw_sec_$idx",
                        )
                    }
                }
            }

            if (currentSection != null) {
                Eyebrow(currentSection.section.title)
                currentSection.questions.forEach { q ->
                    QuestionInputCard(
                        q = q,
                        value = answers[q.id],
                        onChange = { next ->
                            if (next == null) answers.remove(q.id) else answers[q.id] = next
                            submitError = null
                        },
                    )
                }
            }

            if (submitError != null) {
                Text(submitError!!, color = c.badText, style = MaterialTheme.typography.bodyMedium)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (safeIndex > 0) {
                    SecondaryBtn(
                        label = "Previous",
                        onClick = { sectionIndex = safeIndex - 1 },
                        testTag = "qw_prev_btn",
                    )
                }
                if (safeIndex < sections.lastIndex) {
                    PrimaryBtn(
                        label = "Next section",
                        onClick = { sectionIndex = safeIndex + 1 },
                        modifier = Modifier.weight(1f),
                        testTag = "qw_next_btn",
                    )
                } else {
                    PrimaryBtn(
                        label = "Complete & Save",
                        icon = Icons.Outlined.CheckCircle,
                        onClick = {
                            val missing = QuestionnaireEngine.missingRequired(tpl, answers.toMap())
                            if (missing.isNotEmpty()) {
                                submitError = "Missing required: ${missing.first().label}"
                                return@PrimaryBtn
                            }
                            scope.launch {
                                val map = answers.toMap()
                                vm.saveQuestionnaireRun(
                                    QuestionnaireRun(
                                        id = runId,
                                        familyId = familyId,
                                        goalId = selectedGoalId,
                                        answers = map,
                                        status = "completed",
                                    ),
                                )
                                selectedGoalId?.let { gid ->
                                    val summary = QuestionnaireEngine.summarize(tpl, map)
                                    vm.addEvidence(
                                        goalId = gid,
                                        note = "[${tpl.name}]\n$summary",
                                        value = null,
                                    )
                                }
                                vm.showMessage("Questionnaire completed and saved.")
                                onBack()
                            }
                        },
                        modifier = Modifier.weight(1f),
                        testTag = "qw_submit_btn",
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun QuestionInputCard(
    q: TemplateQuestion,
    value: JsonElement?,
    onChange: (JsonElement?) -> Unit,
) {
    val c = LocalLifeosColors.current
    val err = QuestionnaireEngine.validateAnswer(q, value)
    LifeosCard {
        Text(
            text = if (q.required) "${q.label} *" else q.label,
            style = MaterialTheme.typography.titleMedium,
            color = c.text,
        )
        if (!q.description.isNullOrBlank()) MutedText(q.description)

        when (q.type) {
            "info" -> Unit
            "boolean" -> {
                val cur = (value as? JsonPrimitive)?.booleanOrNull
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChipPill("Yes", cur == true, { onChange(JsonPrimitive(true)) }, testTag = "q_bool_yes_${q.id}")
                    FilterChipPill("No", cur == false, { onChange(JsonPrimitive(false)) }, testTag = "q_bool_no_${q.id}")
                }
            }
            "select", "radio" -> {
                val cur = (value as? JsonPrimitive)?.contentOrNull
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    q.options.forEach { opt ->
                        FilterChipPill(
                            label = opt.label,
                            selected = cur == opt.value,
                            onClick = { onChange(JsonPrimitive(opt.value)) },
                            testTag = "q_opt_${q.id}_${opt.value}",
                        )
                    }
                }
            }
            "multiselect" -> {
                val curList = (value as? JsonArray)?.mapNotNull { it.jsonPrimitive.contentOrNull }?.toSet() ?: emptySet()
                Column {
                    q.options.forEach { opt ->
                        val checked = opt.value in curList
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val next = if (checked) curList - opt.value else curList + opt.value
                                    onChange(if (next.isEmpty()) null else JsonArray(next.map { JsonPrimitive(it) }))
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = null,
                                colors = CheckboxDefaults.colors(checkedColor = c.accent, uncheckedColor = c.muted),
                            )
                            Text(opt.label, style = MaterialTheme.typography.bodyMedium, color = c.text)
                        }
                    }
                }
            }
            "rating" -> {
                val min = q.validation?.min?.toInt() ?: 1
                val max = q.validation?.max?.toInt() ?: 5
                val cur = (value as? JsonPrimitive)?.contentOrNull?.toDoubleOrNull()?.toInt()
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    (min..max).forEach { n ->
                        FilterChipPill(n.toString(), cur == n, { onChange(JsonPrimitive(n)) }, testTag = "q_rate_${q.id}_$n")
                    }
                }
            }
            "number", "currency" -> {
                val raw = (value as? JsonPrimitive)?.contentOrNull ?: ""
                LifeosTextField(
                    value = raw,
                    onValueChange = { s -> onChange(if (s.isBlank()) null else JsonPrimitive(s)) },
                    label = if (q.type == "currency") "Amount" else "Number",
                    keyboardType = KeyboardType.Decimal,
                    testTag = "q_num_${q.id}",
                )
            }
            else -> {
                val raw = (value as? JsonPrimitive)?.contentOrNull ?: ""
                val isLong = q.type == "textarea"
                LifeosTextField(
                    value = raw,
                    onValueChange = { s -> onChange(if (s.isBlank()) null else JsonPrimitive(s)) },
                    label = "Answer",
                    singleLine = !isLong,
                    minLines = if (isLong) 3 else 1,
                    testTag = "q_txt_${q.id}",
                )
            }
        }
        if (err != null && !QuestionnaireEngine.isBlankAnswer(value)) {
            Text(err, color = c.badText, style = MaterialTheme.typography.labelMedium)
        }
    }
}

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
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.CheckBoxOutlineBlank
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.lifeos.domain.FeatureCatalog
import com.example.lifeos.domain.FeatureRecord
import com.example.lifeos.domain.SubTaskItem
import com.example.lifeos.domain.todayDateKey
import com.example.lifeos.ui.components.DangerBtn
import com.example.lifeos.ui.components.EmptyState
import com.example.lifeos.ui.components.Eyebrow
import com.example.lifeos.ui.components.FilterChipPill
import com.example.lifeos.ui.components.LifeosCard
import com.example.lifeos.ui.components.LifeosScrollScreen
import com.example.lifeos.ui.components.LifeosSearchBar
import com.example.lifeos.ui.components.LifeosTextField
import com.example.lifeos.ui.components.LifeosTopBar
import com.example.lifeos.ui.components.ModuleIconBadge
import com.example.lifeos.ui.components.MutedText
import com.example.lifeos.ui.components.PrimaryBtn
import com.example.lifeos.ui.components.ProgressBar
import com.example.lifeos.ui.components.QuietBtn
import com.example.lifeos.ui.components.SecondaryBtn
import com.example.lifeos.ui.components.StatusPill
import com.example.lifeos.ui.navigation.Route
import com.example.lifeos.ui.theme.LocalLifeosColors
import com.example.lifeos.ui.viewmodel.LifeosViewModel
import kotlinx.coroutines.launch
import java.util.UUID

@Composable
fun FeatureModuleScreen(
    vm: LifeosViewModel,
    featureId: String,
    onNavigate: (Route) -> Unit,
    onBack: () -> Unit,
) {
    val c = LocalLifeosColors.current
    val scope = rememberCoroutineScope()
    val spec = FeatureCatalog.modules[featureId]

    if (spec == null) {
        Scaffold(
            containerColor = c.bg,
            topBar = { LifeosTopBar(title = "Module", onBack = onBack) },
        ) { padding ->
            LifeosScrollScreen(Modifier.padding(padding)) {
                EmptyState("Module not found", "Return to More to pick another LifeOS tool.")
            }
        }
        return
    }

    val records by vm.observeFeatureRecords(spec.collection).collectAsStateWithLifecycle(initialValue = emptyList())
    val featureFlags by vm.featureFlagsX.collectAsStateWithLifecycle()
    val tasksState by vm.tasks.collectAsStateWithLifecycle()
    val focusState by vm.focusSessions.collectAsStateWithLifecycle()
    val reflectionsState by vm.dailyReflections.collectAsStateWithLifecycle()
    var showForm by remember { mutableStateOf(false) }
    var editingId by remember { mutableStateOf<String?>(null) }
    var status by remember(spec) { mutableStateOf(spec.statusLabels.firstOrNull() ?: "Active") }
    val fieldValues = remember(spec) { mutableStateMapOf<String, String>() }
    var formError by remember { mutableStateOf<String?>(null) }
    var filterStatus by remember { mutableStateOf("All") }
    var searchQuery by remember(spec) { mutableStateOf("") }
    var selectedTag by remember(spec) { mutableStateOf<String?>(null) }
    var newSubtaskDraft by remember { mutableStateOf("") }
    var activeProjectForSubtask by remember { mutableStateOf<String?>(null) }

    val availableTags = remember(records, featureId) {
        if (featureId != "knowledge") emptyList()
        else records.flatMap { rec ->
            (rec.fields["tags"] ?: "").split(",", " ").map { it.trim().removePrefix("#") }.filter { it.isNotEmpty() }
        }.distinct().sorted().take(12)
    }

    fun openNew() {
        editingId = null
        fieldValues.clear()
        status = spec.statusLabels.firstOrNull() ?: "Active"
        formError = null
        showForm = true
    }

    fun openEdit(rec: FeatureRecord) {
        editingId = rec.id
        fieldValues.clear()
        fieldValues.putAll(rec.fields)
        status = rec.status.ifBlank { spec.statusLabels.firstOrNull() ?: "Active" }
        formError = null
        showForm = true
    }

    val headerIcon = when (featureId) {
        "finance" -> Icons.Outlined.AccountBalanceWallet
        "wellbeing" -> Icons.Outlined.SelfImprovement
        "projects" -> Icons.Outlined.FolderCopy
        "knowledge" -> Icons.Outlined.Psychology
        "skills" -> Icons.Outlined.WorkOutline
        else -> Icons.Outlined.AutoAwesome
    }

    Scaffold(
        containerColor = c.bg,
        topBar = {
            LifeosTopBar(
                title = spec.title,
                subtitle = "${records.size} record${if (records.size == 1) "" else "s"}",
                onBack = onBack,
                actions = {
                    IconButton(onClick = { if (showForm) showForm = false else openNew() }, modifier = Modifier.testTag("module_add_btn")) {
                        Icon(Icons.Outlined.Add, contentDescription = "Add entry", tint = c.accent)
                    }
                },
            )
        },
    ) { padding ->
        LifeosScrollScreen(modifier = Modifier.fillMaxSize().padding(padding), maxContentWidth = 840.dp) {
            LifeosCard(stripeColor = c.accent) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ModuleIconBadge(icon = headerIcon)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Eyebrow(spec.eyebrow)
                        MutedText(spec.description)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrimaryBtn(
                        label = if (showForm) "Close editor" else "New entry",
                        onClick = { if (showForm) showForm = false else openNew() },
                        testTag = "module_toggle_form_btn",
                    )
                }
            }

            if (featureId == "finance") {
                if (records.isNotEmpty()) {
                    FinanceOverviewCard(
                        records = records,
                        onSimulate = { prefill ->
                            vm.setSimulatorMonthlyPrefill(prefill)
                            onNavigate(Route.FutureSimulator)
                        },
                    )
                }
                FinanceIntelligenceSection(vm = vm, entries = records)
            } else if (featureId == "wellbeing") {
                if (records.isNotEmpty()) {
                    WellbeingOverviewCard(
                        records = records,
                        onAskCoach = { eTxt, sTxt, slTxt ->
                            scope.launch {
                                vm.askCoach("Review my 7-day energy ($eTxt), stress ($sTxt), and sleep ($slTxt) alongside my open tasks and suggest a balanced recovery adjustment.")
                                onNavigate(Route.Coach)
                            }
                        },
                    )
                }
                if (featureFlags.isEnabled(com.example.lifeos.domain.LifeXFeatureFlag.ENERGY_RECOVERY)) {
                    val recovery = remember(records, tasksState, focusState, reflectionsState) {
                        vm.analyzeEnergyRecovery()
                    }
                    val recTone = when {
                        recovery.overworkGuardActive -> "warn"
                        recovery.recoveryReadinessPct >= 70 -> "accent"
                        else -> "info"
                    }
                    LifeosCard(
                        accentBorder = if (recovery.overworkGuardActive) c.warn else c.accentDim,
                        stripeColor = if (recovery.overworkGuardActive) c.warn else c.accent,
                        testTag = "energy_recovery_card",
                    ) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Eyebrow("ENERGY & RECOVERY INTELLIGENCE")
                            StatusPill("Readiness ${recovery.recoveryReadinessPct}% · Risk ${recovery.burnoutRiskLabel}", recTone)
                        }
                        ProgressBar(fraction = recovery.recoveryReadinessPct / 100f)
                        MutedText("Cognitive Load ${recovery.cognitiveLoadScore}% · Sleep Avg ${String.format("%.1f", recovery.sleepAvgHours)}h · Overwork Guard: ${if (recovery.overworkGuardActive) "Active (XP pacing capped)" else "Normal"}")
                        recovery.recommendations.forEach { rec ->
                            Text("• $rec", style = MaterialTheme.typography.bodySmall, color = c.text)
                        }
                    }
                }
                val hcStatus by vm.healthConnectStatus.collectAsStateWithLifecycle()
                LifeosCard(testTag = "wellbeing_health_connect_summary") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Eyebrow("HEALTH CONNECT & LOCAL LOGS")
                        StatusPill(if (hcStatus.privacyAiOptIn) "AI Opt-In" else "Local Only", if (hcStatus.privacyAiOptIn) "warn" else "accent")
                    }
                    MutedText(hcStatus.summary)
                }
            }

            if (featureId == "knowledge") {
                LifeosSearchBar(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholder = "Filter notes by title, content, or tag…",
                    testTag = "knowledge_search_input",
                )
                if (availableTags.isNotEmpty()) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        FilterChipPill("All tags", selectedTag == null, { selectedTag = null })
                        availableTags.forEach { t ->
                            FilterChipPill("#$t", selectedTag == t, { selectedTag = if (selectedTag == t) null else t })
                        }
                    }
                }
            }

            if (showForm) {
                LifeosCard(accentBorder = c.accentDim) {
                    Eyebrow(if (editingId == null) "NEW ENTRY" else "EDIT ENTRY")
                    Text("Status / Type", style = MaterialTheme.typography.labelMedium, color = c.sub)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        spec.statusLabels.forEach { st ->
                            FilterChipPill(label = st, selected = status == st, onClick = { status = st }, testTag = "status_chip_$st")
                        }
                    }

                    spec.fields.forEach { f ->
                        val kb = when {
                            f.decimal -> KeyboardType.Decimal
                            f.numeric -> KeyboardType.Number
                            else -> KeyboardType.Text
                        }
                        LifeosTextField(
                            value = fieldValues[f.key] ?: "",
                            onValueChange = { raw ->
                                fieldValues[f.key] = raw.take(f.maxLength)
                                formError = null
                            },
                            label = if (f.required) "${f.label} *" else f.label,
                            placeholder = f.placeholder,
                            singleLine = !f.multiline,
                            minLines = if (f.multiline) 3 else 1,
                            keyboardType = kb,
                            testTag = "module_field_${f.key}",
                        )
                    }

                    if (formError != null) {
                        Text(formError!!, color = c.badText, style = MaterialTheme.typography.bodyMedium)
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PrimaryBtn(
                            label = "Save",
                            onClick = {
                                val missing = spec.fields.firstOrNull { it.required && (fieldValues[it.key] ?: "").trim().isEmpty() }
                                if (missing != null) {
                                    formError = "${missing.label} is required."
                                    return@PrimaryBtn
                                }
                                val existing = records.firstOrNull { it.id == editingId }
                                val rec = FeatureRecord(
                                    id = editingId ?: UUID.randomUUID().toString(),
                                    createdAt = existing?.createdAt ?: 0L,
                                    fields = fieldValues.toMap().mapValues { it.value.trim() }.filterValues { it.isNotEmpty() },
                                    status = status,
                                    subtasks = existing?.subtasks ?: emptyList(),
                                )
                                scope.launch {
                                    vm.saveFeatureRecord(spec.collection, rec)
                                    showForm = false
                                    editingId = null
                                }
                            },
                            modifier = Modifier.weight(1f),
                            testTag = "module_save_btn",
                        )
                        if (editingId != null) {
                            DangerBtn(
                                label = "Delete",
                                onClick = {
                                    val id = editingId ?: return@DangerBtn
                                    scope.launch {
                                        vm.deleteFeatureRecord(id)
                                        showForm = false
                                        editingId = null
                                    }
                                },
                                testTag = "module_delete_btn",
                            )
                        }
                    }
                }
            }

            if (spec.statusLabels.size > 1) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChipPill("All (${records.size})", filterStatus == "All", { filterStatus = "All" }, testTag = "filter_all")
                    spec.statusLabels.forEach { st ->
                        val count = records.count { it.status == st }
                        FilterChipPill("$st ($count)", filterStatus == st, { filterStatus = st }, testTag = "filter_$st")
                    }
                }
            }

            val visible = remember(records, filterStatus, searchQuery, selectedTag, featureId) {
                val q = searchQuery.trim().lowercase()
                records.filter { rec ->
                    val statusMatch = filterStatus == "All" || rec.status == filterStatus
                    val queryMatch = q.isEmpty() || rec.fields.values.any { it.lowercase().contains(q) }
                    val tagMatch = selectedTag == null || featureId != "knowledge" ||
                        (rec.fields["tags"] ?: "").lowercase().contains(selectedTag!!.lowercase())
                    statusMatch && queryMatch && tagMatch
                }.sortedByDescending { it.updatedAt }
            }

            if (visible.isEmpty()) {
                EmptyState(
                    title = spec.emptyTitle,
                    hint = spec.emptyHint,
                    actionLabel = "Add first entry",
                    onAction = { openNew() },
                )
            } else {
                visible.forEach { rec ->
                    val statusLower = rec.status.lowercase()
                    val tone = when (statusLower) {
                        "completed", "demonstrated", "income", "applied" -> "accent"
                        "blocked", "needs attention", "expense" -> "bad"
                        else -> "info"
                    }
                    val stripe = when (tone) {
                        "accent" -> c.accent
                        "bad" -> c.bad
                        else -> c.info
                    }
                    LifeosCard(onClick = { openEdit(rec) }, stripeColor = stripe, testTag = "module_card_${rec.id}") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = rec.fields["title"] ?: spec.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = c.text,
                                modifier = Modifier.weight(1f),
                            )
                            if (rec.status.isNotBlank()) {
                                StatusPill(label = rec.status, tone = tone)
                            }
                        }

                        spec.fields.filter { it.key != "title" }.forEach { f ->
                            val v = rec.fields[f.key]
                            if (!v.isNullOrBlank()) {
                                Text(
                                    text = "${f.label}: $v",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = c.sub,
                                )
                            }
                        }

                        if (featureId == "projects") {
                            Spacer(Modifier.height(4.dp))
                            val doneSubs = rec.subtasks.count { it.done }
                            val totalSubs = rec.subtasks.size
                            Eyebrow("SUBTASKS ($doneSubs/$totalSubs)")
                            if (totalSubs > 0) {
                                ProgressBar(fraction = doneSubs.toFloat() / totalSubs.toFloat())
                            }
                            rec.subtasks.forEach { sub ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            scope.launch { vm.toggleProjectSubtask(spec.collection, rec, sub.id) }
                                        }
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = if (sub.done) Icons.Outlined.CheckBox else Icons.Outlined.CheckBoxOutlineBlank,
                                        contentDescription = if (sub.done) "Completed" else "Pending",
                                        tint = if (sub.done) c.accent else c.muted,
                                    )
                                    Text(
                                        text = sub.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (sub.done) c.muted else c.text,
                                        modifier = Modifier.weight(1f),
                                    )
                                    IconButton(
                                        onClick = {
                                            val updated = rec.copy(subtasks = rec.subtasks.filterNot { it.id == sub.id })
                                            scope.launch { vm.saveFeatureRecord(spec.collection, updated) }
                                        },
                                    ) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove subtask", tint = c.muted)
                                    }
                                }
                            }
                            if (activeProjectForSubtask == rec.id) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    LifeosTextField(
                                        value = newSubtaskDraft,
                                        onValueChange = { newSubtaskDraft = it },
                                        label = "New subtask",
                                        modifier = Modifier.weight(1f),
                                        testTag = "subtask_input_${rec.id}",
                                    )
                                    SecondaryBtn(
                                        label = "Add",
                                        onClick = {
                                            val clean = newSubtaskDraft.trim()
                                            if (clean.isNotEmpty()) {
                                                val sub = SubTaskItem(id = UUID.randomUUID().toString(), title = clean, done = false)
                                                scope.launch {
                                                    vm.saveFeatureRecord(spec.collection, rec.copy(subtasks = rec.subtasks + sub))
                                                    newSubtaskDraft = ""
                                                    activeProjectForSubtask = null
                                                }
                                            }
                                        },
                                        testTag = "subtask_add_btn_${rec.id}",
                                    )
                                }
                            } else {
                                QuietBtn("Add subtask", onClick = { activeProjectForSubtask = rec.id }, testTag = "open_subtask_${rec.id}")
                            }
                        }

                        if (featureId in listOf("strategist", "knowledge", "projects", "skills")) {
                            val promoTitle = rec.fields["nextAction"]?.takeIf { it.isNotBlank() } ?: rec.fields["title"]
                            if (!promoTitle.isNullOrBlank()) {
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    QuietBtn(
                                        label = "→ Add to Planner",
                                        onClick = {
                                            scope.launch {
                                                vm.addTask(title = promoTitle.take(120), dueAt = todayDateKey(), priority = "high")
                                                vm.showMessage("Added \"$promoTitle\" to Planner.")
                                            }
                                        },
                                        testTag = "promote_task_${rec.id}",
                                    )
                                    QuietBtn(
                                        label = "→ Create Goal",
                                        onClick = {
                                            scope.launch {
                                                val goalTitle = rec.fields["title"] ?: promoTitle
                                                val gid = vm.createGoal(goalTitle, rec.fields["why"] ?: rec.fields["objective"], "personal", "high", null, null, null)
                                                vm.showMessage("Promoted to Goal.")
                                                onNavigate(Route.GoalDetail(gid))
                                            }
                                        },
                                        testTag = "promote_goal_${rec.id}",
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

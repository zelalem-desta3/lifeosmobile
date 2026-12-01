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
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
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
import com.example.lifeos.domain.WorkspaceRecord
import com.example.lifeos.ui.components.DangerBtn
import com.example.lifeos.ui.components.DatePickerField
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
import com.example.lifeos.ui.components.SectionHeader
import com.example.lifeos.ui.components.StatusPill
import com.example.lifeos.ui.navigation.Route
import com.example.lifeos.ui.theme.LocalLifeosColors
import com.example.lifeos.ui.viewmodel.LifeosViewModel
import kotlinx.coroutines.launch
import java.util.UUID

@Composable
fun WorkspacesListScreen(
    vm: LifeosViewModel,
    onNavigate: (Route) -> Unit,
    onBack: () -> Unit,
) {
    val c = LocalLifeosColors.current
    var search by remember { mutableStateOf("") }
    val filtered = remember(vm.workspaces, search) {
        vm.workspaces.filter {
            search.isBlank() || it.title.contains(search, true) || it.description.contains(search, true)
        }
    }

    Scaffold(
        containerColor = c.bg,
        topBar = {
            LifeosTopBar(
                title = "34 Workspaces",
                subtitle = "${filtered.size} specialized structured databases",
                onBack = onBack,
            )
        },
    ) { padding ->
        LifeosScrollScreen(modifier = Modifier.fillMaxSize().padding(padding), maxContentWidth = 840.dp) {
            LifeosSearchBar(
                query = search,
                onQueryChange = { search = it },
                placeholder = "Search workspaces (Scholarships, Jobs, Debts, Travel…)",
                testTag = "ws_search_input",
            )
            if (filtered.isEmpty()) {
                EmptyState("No matching workspace", "Clear your search filter to see all 34 workspaces.", Icons.Outlined.FolderCopy)
            } else {
                filtered.forEach { ws ->
                    LifeosCard(
                        onClick = { onNavigate(Route.WorkspaceDetail(ws.slug)) },
                        stripeColor = c.info,
                        testTag = "ws_card_${ws.slug}",
                    ) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(ws.title, style = MaterialTheme.typography.titleMedium, color = c.text, modifier = Modifier.weight(1f))
                            StatusPill("${ws.fields.size} fields", "info")
                        }
                        MutedText(ws.description)
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
fun WorkspaceDetailScreen(
    vm: LifeosViewModel,
    slug: String,
    onBack: () -> Unit,
) {
    val c = LocalLifeosColors.current
    val scope = rememberCoroutineScope()
    val def = remember(slug) { vm.workspaces.firstOrNull { it.slug == slug } }

    if (def == null) {
        Scaffold(containerColor = c.bg, topBar = { LifeosTopBar("Workspace", onBack) }) { p ->
            LifeosScrollScreen(Modifier.padding(p)) { EmptyState("Workspace not found", "Return to browse all 34 workspaces.") }
        }
        return
    }

    val records by vm.observeWorkspaceRecords(slug).collectAsStateWithLifecycle(initialValue = emptyList())
    var showForm by remember { mutableStateOf(false) }
    var editingId by remember { mutableStateOf<String?>(null) }
    val values = remember(slug) { mutableStateMapOf<String, String>() }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    fun openNew() {
        editingId = null
        values.clear()
        def.fields.forEach { f ->
            if (f.type == "select" && f.options.isNotEmpty()) values[f.key] = f.options.first()
        }
        errorMsg = null
        showForm = true
    }

    fun openEdit(rec: WorkspaceRecord) {
        editingId = rec.id
        values.clear()
        values.putAll(rec.values)
        errorMsg = null
        showForm = true
    }

    Scaffold(
        containerColor = c.bg,
        topBar = {
            LifeosTopBar(
                title = def.title,
                subtitle = "${records.size} entries · ${def.fields.size} structured fields",
                onBack = onBack,
                actions = {
                    IconButton(onClick = { if (showForm) showForm = false else openNew() }, modifier = Modifier.testTag("ws_add_btn")) {
                        Icon(Icons.Outlined.Add, contentDescription = "Add workspace item", tint = c.accent)
                    }
                },
            )
        },
    ) { padding ->
        LifeosScrollScreen(modifier = Modifier.fillMaxSize().padding(padding), maxContentWidth = 840.dp) {
            LifeosCard(accentBorder = c.accentDim, stripeColor = c.accent) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ModuleIconBadge(icon = Icons.Outlined.FolderCopy)
                    Column(Modifier.weight(1f)) {
                        Eyebrow("WORKSPACE")
                        MutedText(def.description)
                    }
                }
                PrimaryBtn(
                    label = if (showForm) "Close editor" else "Add entry",
                    onClick = { if (showForm) showForm = false else openNew() },
                    testTag = "ws_toggle_form",
                )
            }

            if (showForm) {
                LifeosCard(accentBorder = c.accentDim) {
                    Eyebrow(if (editingId == null) "NEW RECORD" else "EDIT RECORD")
                    def.fields.forEach { f ->
                        val cur = values[f.key] ?: ""
                        when (f.type) {
                            "date" -> DatePickerField(
                                label = if (f.required) "${f.label} *" else f.label,
                                value = cur,
                                onChange = { values[f.key] = it; errorMsg = null },
                                testTag = "ws_field_${f.key}",
                            )
                            "select" -> {
                                Text(if (f.required) "${f.label} *" else f.label, style = MaterialTheme.typography.labelMedium, color = c.sub)
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    f.options.forEach { opt ->
                                        FilterChipPill(opt, cur == opt, { values[f.key] = opt; errorMsg = null }, testTag = "ws_opt_${f.key}_$opt")
                                    }
                                }
                            }
                            "checkbox" -> {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(
                                        checked = cur == "true",
                                        onCheckedChange = { values[f.key] = it.toString() },
                                        colors = CheckboxDefaults.colors(checkedColor = c.accent),
                                    )
                                    Text(f.label, style = MaterialTheme.typography.bodyMedium, color = c.text)
                                }
                            }
                            else -> LifeosTextField(
                                value = cur,
                                onValueChange = { values[f.key] = it; errorMsg = null },
                                label = if (f.required) "${f.label} *" else f.label,
                                singleLine = f.type != "textarea",
                                minLines = if (f.type == "textarea") 3 else 1,
                                keyboardType = if (f.type == "number") KeyboardType.Decimal else KeyboardType.Text,
                                testTag = "ws_field_${f.key}",
                            )
                        }
                    }

                    if (errorMsg != null) Text(errorMsg!!, color = c.badText, style = MaterialTheme.typography.bodyMedium)

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PrimaryBtn(
                            label = "Save",
                            onClick = {
                                val missing = def.fields.firstOrNull { it.required && (values[it.key] ?: "").trim().isEmpty() }
                                if (missing != null) {
                                    errorMsg = "${missing.label} is required."
                                    return@PrimaryBtn
                                }
                                val existing = records.firstOrNull { it.id == editingId }
                                val rec = WorkspaceRecord(
                                    id = editingId ?: UUID.randomUUID().toString(),
                                    createdAt = existing?.createdAt ?: 0L,
                                    slug = slug,
                                    values = values.toMap().mapValues { it.value.trim() }.filterValues { it.isNotEmpty() },
                                )
                                scope.launch {
                                    vm.saveWorkspaceRecord(slug, rec)
                                    showForm = false
                                    editingId = null
                                }
                            },
                            modifier = Modifier.weight(1f),
                            testTag = "ws_save_btn",
                        )
                        if (editingId != null) {
                            DangerBtn("Delete", {
                                val id = editingId ?: return@DangerBtn
                                scope.launch {
                                    vm.deleteWorkspaceRecord(id)
                                    showForm = false
                                    editingId = null
                                }
                            }, testTag = "ws_delete_btn")
                        }
                    }
                }
            }

            SectionHeader(title = "Entries", subtitle = "${records.size} saved")
            if (records.isEmpty()) {
                EmptyState("No records in ${def.title}", "Tap Add entry to start organizing.", Icons.Outlined.FolderCopy)
            } else {
                records.sortedByDescending { it.updatedAt }.forEach { rec ->
                    val firstKey = def.fields.firstOrNull()?.key
                    LifeosCard(onClick = { openEdit(rec) }, stripeColor = c.accent, testTag = "ws_rec_${rec.id}") {
                        Text(
                            text = rec.values[firstKey] ?: def.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = c.text,
                        )
                        def.fields.drop(1).forEach { f ->
                            val v = rec.values[f.key]
                            if (!v.isNullOrBlank()) {
                                MutedText("${f.label}: $v")
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

package com.example.lifeos.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.outlined.AddLink
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.ManageSearch
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.example.lifeos.data.db.KnowledgeEdgeEntity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.lifeos.domain.DuplicateCandidate
import com.example.lifeos.domain.KnowledgeNode
import com.example.lifeos.domain.KnowledgeNodeType
import com.example.lifeos.domain.KnowledgeRelationType
import com.example.lifeos.domain.knowledge.KnowledgeGraphEngine
import kotlin.math.roundToInt
import com.example.lifeos.ui.components.EmptyState
import com.example.lifeos.ui.components.Eyebrow
import com.example.lifeos.ui.components.FilterChipPill
import com.example.lifeos.ui.components.LifeosCard
import com.example.lifeos.ui.components.LifeosScrollScreen
import com.example.lifeos.ui.components.LifeosSearchBar
import com.example.lifeos.ui.components.LifeosTextField
import com.example.lifeos.ui.components.LifeosTopBar
import com.example.lifeos.ui.components.MetricTile
import com.example.lifeos.ui.components.ModuleIconBadge
import com.example.lifeos.ui.components.MutedText
import com.example.lifeos.ui.components.PrimaryBtn
import com.example.lifeos.ui.components.QuietBtn
import com.example.lifeos.ui.components.SecondaryBtn
import com.example.lifeos.ui.components.SectionHeader
import com.example.lifeos.ui.components.StatusPill
import com.example.lifeos.ui.theme.LocalLifeosColors
import com.example.lifeos.ui.viewmodel.LifeosViewModel
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun KnowledgeGraphScreen(
    vm: LifeosViewModel,
    onBack: () -> Unit,
) {
    val c = LocalLifeosColors.current
    val scope = rememberCoroutineScope()

    val goals by vm.goals.collectAsStateWithLifecycle()
    val milestones by vm.milestones.collectAsStateWithLifecycle()
    val tasks by vm.tasks.collectAsStateWithLifecycle()
    val projects by vm.executionProjects.collectAsStateWithLifecycle()
    val habits by vm.habits.collectAsStateWithLifecycle()
    val notes by vm.knowledgeNotes.collectAsStateWithLifecycle()
    val decisions by vm.decisions.collectAsStateWithLifecycle()
    val runs by vm.questionnaireRuns.collectAsStateWithLifecycle()
    val skills by vm.skillsInventory.collectAsStateWithLifecycle()
    val roadmaps by vm.learningRoadmaps.collectAsStateWithLifecycle()
    val career by vm.careerObjectives.collectAsStateWithLifecycle()
    val privacy by vm.intelligencePrivacy.collectAsStateWithLifecycle()
    val edgesRaw by vm.knowledgeEdges.collectAsStateWithLifecycle()

    val allNodes = remember(
        goals, milestones, tasks, projects, habits, notes, decisions, runs, skills, roadmaps, career, privacy,
    ) { vm.buildKnowledgeNodes() }
    val resolvedEdges = remember(allNodes, edgesRaw) { vm.resolveKnowledgeEdges(allNodes) }

    var searchQuery by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf<KnowledgeNodeType?>(null) }
    var selectedNode by remember { mutableStateOf<KnowledgeNode?>(allNodes.firstOrNull()) }
    var summaryText by remember { mutableStateOf<String?>(null) }
    var showCreateLink by remember { mutableStateOf(false) }
    var editingEdge by remember { mutableStateOf<KnowledgeEdgeEntity?>(null) }
    var duplicateReport by remember { mutableStateOf<List<DuplicateCandidate>?>(null) }

    val matchingNodes = remember(searchQuery, selectedType, allNodes) {
        KnowledgeGraphEngine.searchNodes(searchQuery, selectedType, allNodes).take(30)
    }
    val focusNode = selectedNode ?: matchingNodes.firstOrNull()
    val relatedNodes = remember(focusNode, allNodes, resolvedEdges) {
        focusNode?.let { KnowledgeGraphEngine.discoverRelated(it, allNodes, resolvedEdges, limit = 6) } ?: emptyList()
    }
    val nodeEdges = remember(focusNode, resolvedEdges) {
        if (focusNode == null) emptyList()
        else resolvedEdges.filter { it.from.id == focusNode.id || it.to.id == focusNode.id }
    }

    Scaffold(
        containerColor = c.bg,
        topBar = {
            LifeosTopBar(
                title = "Personal Knowledge Graph",
                subtitle = "${allNodes.size} indexed records · ${resolvedEdges.size} links",
                onBack = onBack,
            )
        },
    ) { padding ->
        LifeosScrollScreen(modifier = Modifier.fillMaxSize().padding(padding), maxContentWidth = 840.dp) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile(
                    label = "Nodes",
                    value = "${allNodes.size}",
                    icon = Icons.Outlined.Hub,
                    accentColor = c.accent,
                    modifier = Modifier.weight(1f),
                )
                MetricTile(
                    label = "Links",
                    value = "${resolvedEdges.size}",
                    icon = Icons.Outlined.Link,
                    accentColor = c.info,
                    modifier = Modifier.weight(1f),
                )
                MetricTile(
                    label = "Matches",
                    value = "${matchingNodes.size}",
                    icon = Icons.Outlined.ManageSearch,
                    accentColor = c.accent,
                    modifier = Modifier.weight(1f),
                )
            }

            LifeosCard(accentBorder = c.accentDim) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ModuleIconBadge(icon = Icons.Outlined.Hub)
                    Column(Modifier.weight(1f)) {
                        Eyebrow("LOCAL-FIRST ROOM KNOWLEDGE GRAPH")
                        Text("Semantic index across 11 modules", style = MaterialTheme.typography.titleSmall, color = c.text)
                    }
                    StatusPill("${allNodes.size} · ${resolvedEdges.size}", "accent")
                }
                LifeosSearchBar(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholder = "Search goals, milestones, tasks, books, notes, skills…",
                    testTag = "kg_search_input",
                )
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChipPill("All", selectedType == null, { selectedType = null }, testTag = "kg_type_all")
                    KnowledgeNodeType.entries.forEach { t ->
                        FilterChipPill(
                            label = t.label,
                            selected = selectedType == t,
                            onClick = { selectedType = t },
                            testTag = "kg_type_${t.key}",
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SecondaryBtn(
                        label = "Scan Duplicates",
                        icon = Icons.Outlined.AutoAwesome,
                        onClick = { duplicateReport = vm.detectKnowledgeDuplicates(allNodes) },
                        testTag = "kg_scan_duplicates_btn",
                    )
                }
            }

            duplicateReport?.let { dupes ->
                LifeosCard(accentBorder = if (dupes.isNotEmpty()) c.warnLine else c.accentDim, testTag = "kg_duplicates_card") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Eyebrow("CROSS-MODULE DUPLICATE DETECTION (${dupes.size})")
                        QuietBtn("Dismiss", { duplicateReport = null })
                    }
                    if (dupes.isEmpty()) {
                        MutedText("No duplicate or near-duplicate entities detected across records.")
                    } else {
                        dupes.take(8).forEach { d ->
                            Text(
                                "[${d.collection}] \"${d.titleA}\" <-> \"${d.titleB}\" (${(d.similarityScore * 100).roundToInt()}% match)",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.text,
                            )
                        }
                    }
                }
            }

            if (focusNode != null) {
                LifeosCard(accentBorder = c.accent, stripeColor = c.accent, elevated = true, testTag = "kg_selected_card") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        StatusPill(focusNode.type.label, "accent")
                        PrimaryBtn(
                            label = "Link Node",
                            icon = Icons.Outlined.AddLink,
                            onClick = { showCreateLink = true },
                            testTag = "kg_link_btn",
                        )
                    }
                    Text(focusNode.title, style = MaterialTheme.typography.titleLarge, color = c.text)
                    MutedText(focusNode.snippet)

                    // Interactive visual graph explorer canvas for 1-hop neighborhood
                    val neighbors = (nodeEdges.map { if (it.from.id == focusNode.id) it.to else it.from } + relatedNodes)
                        .distinctBy { it.id }.take(6)
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(170.dp),
                    ) {
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val r = (minOf(size.width, size.height) * 0.36f)
                        neighbors.forEachIndexed { idx, n ->
                            val angle = (2.0 * PI * idx / maxOf(1, neighbors.size)) - PI / 2
                            val nx = cx + (r * cos(angle)).toFloat()
                            val ny = cy + (r * sin(angle)).toFloat()
                            val isExplicit = nodeEdges.any { it.from.id == n.id || it.to.id == n.id }
                            drawLine(
                                color = if (isExplicit) c.accent else c.line,
                                start = Offset(cx, cy),
                                end = Offset(nx, ny),
                                strokeWidth = if (isExplicit) 5f else 2f,
                            )
                            drawCircle(color = c.surface2, radius = 22f, center = Offset(nx, ny))
                            drawCircle(color = if (isExplicit) c.accent else c.sub, radius = 22f, center = Offset(nx, ny), style = Stroke(width = 3f))
                        }
                        drawCircle(color = c.accentSoft, radius = 30f, center = Offset(cx, cy))
                        drawCircle(color = c.accent, radius = 30f, center = Offset(cx, cy), style = Stroke(width = 4f))
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SecondaryBtn(
                            label = "Summarize Subgraph",
                            icon = Icons.Outlined.AutoAwesome,
                            onClick = {
                                scope.launch {
                                    summaryText = vm.summarizeKnowledgeNode(focusNode, relatedNodes, nodeEdges)
                                }
                            },
                            testTag = "kg_summarize_btn",
                        )
                    }
                    if (!summaryText.isNullOrBlank()) {
                        LifeosCard(backgroundColor = c.surface2) {
                            Eyebrow("KNOWLEDGE SUMMARY")
                            Text(summaryText.orEmpty(), style = MaterialTheme.typography.bodyMedium, color = c.text)
                        }
                    }

                    if (nodeEdges.isNotEmpty()) {
                        Eyebrow("EXPLICIT RELATIONSHIPS (${nodeEdges.size})")
                        nodeEdges.forEach { e ->
                            val target = if (e.from.id == focusNode.id) e.to else e.from
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("${e.relationType.label} -> [${target.type.label}] ${target.title}", style = MaterialTheme.typography.bodyMedium, color = c.text)
                                    val strengthPct = (e.strength * 100).roundToInt()
                                    val metaLine = buildString {
                                        if (e.label.isNotBlank() && e.label != e.relationType.label) append("${e.label} · ")
                                        append("Strength ${strengthPct}%")
                                        if (e.notes.isNotBlank()) append(" · ${e.notes}")
                                    }
                                    MutedText(metaLine)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = {
                                            editingEdge = edgesRaw.firstOrNull { it.id == e.id }
                                        },
                                        modifier = Modifier.testTag("kg_edit_edge_${e.id}"),
                                    ) {
                                        Icon(Icons.Outlined.Edit, contentDescription = "Edit relationship", tint = c.accent)
                                    }
                                    IconButton(
                                        onClick = { scope.launch { vm.deleteKnowledgeEdge(e.id) } },
                                        modifier = Modifier.testTag("kg_del_edge_${e.id}"),
                                    ) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete relationship", tint = c.muted)
                                    }
                                }
                            }
                        }
                    }

                    if (relatedNodes.isNotEmpty()) {
                        Eyebrow("DISCOVERED RELATED RECORDS")
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            relatedNodes.forEach { rel ->
                                FilterChipPill("${rel.type.label}: ${rel.title.take(24)}", false, {
                                    selectedNode = rel
                                    summaryText = null
                                })
                            }
                        }
                    }
                }
            }

            SectionHeader(title = "Explore Nodes", subtitle = "${matchingNodes.size} matching record(s)")
            if (matchingNodes.isEmpty()) {
                EmptyState("No matching nodes", "Try another keyword or clear the node-type filter.")
            } else {
                matchingNodes.forEach { node ->
                    val isSelected = focusNode?.id == node.id
                    LifeosCard(
                        onClick = {
                            selectedNode = node
                            summaryText = null
                        },
                        accentBorder = if (isSelected) c.accent else c.line,
                        stripeColor = if (isSelected) c.accent else null,
                        testTag = "kg_node_${node.id}",
                    ) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            StatusPill(node.type.label, "info")
                            QuietBtn("Inspect", onClick = { selectedNode = node; summaryText = null })
                        }
                        Text(node.title, style = MaterialTheme.typography.titleMedium, color = c.text)
                        MutedText(node.snippet)
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    if (showCreateLink && focusNode != null) {
        val candidates = remember(allNodes, focusNode) { allNodes.filter { it.id != focusNode.id }.take(25) }
        var targetNode by remember { mutableStateOf(candidates.firstOrNull()) }
        var relation by remember { mutableStateOf(KnowledgeRelationType.SUPPORTS) }
        var notes by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showCreateLink = false },
            containerColor = c.surface,
            title = { Text("Create Relationship", color = c.text) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    MutedText("From: [${focusNode.type.label}] ${focusNode.title}")
                    Eyebrow("RELATIONSHIP TYPE")
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        KnowledgeRelationType.entries.forEach { r ->
                            FilterChipPill(r.label, relation == r, { relation = r })
                        }
                    }
                    Eyebrow("TARGET NODE")
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        candidates.forEach { cand ->
                            FilterChipPill("[${cand.type.label}] ${cand.title.take(20)}", targetNode?.id == cand.id, { targetNode = cand })
                        }
                    }
                    LifeosTextField(notes, { notes = it }, "Relationship notes (optional)")
                }
            },
            confirmButton = {
                TextButton(
                    enabled = targetNode != null,
                    onClick = {
                        val target = targetNode ?: return@TextButton
                        scope.launch {
                            vm.createKnowledgeEdge(focusNode, target, relation, relation.label, notes)
                        }
                        showCreateLink = false
                    },
                ) { Text("Create Link", color = c.accent) }
            },
            dismissButton = { TextButton(onClick = { showCreateLink = false }) { Text("Cancel", color = c.muted) } },
        )
    }

    editingEdge?.let { edgeToEdit ->
        var editRel by remember(edgeToEdit.id) {
            mutableStateOf(KnowledgeRelationType.entries.firstOrNull { it.key == edgeToEdit.relationType } ?: KnowledgeRelationType.SUPPORTS)
        }
        var editLabel by remember(edgeToEdit.id) { mutableStateOf(edgeToEdit.label) }
        var editStrength by remember(edgeToEdit.id) { mutableStateOf(edgeToEdit.strength.toFloat().coerceIn(0.2f, 1.0f)) }
        var editNotes by remember(edgeToEdit.id) { mutableStateOf(edgeToEdit.notes) }

        AlertDialog(
            onDismissRequest = { editingEdge = null },
            containerColor = c.surface,
            title = { Text("Edit Relationship", color = c.text) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Eyebrow("RELATIONSHIP TYPE")
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        KnowledgeRelationType.entries.forEach { r ->
                            FilterChipPill(
                                label = r.label,
                                selected = editRel == r,
                                onClick = {
                                    editRel = r
                                    if (editLabel.isBlank() || KnowledgeRelationType.entries.any { it.label == editLabel }) {
                                        editLabel = r.label
                                    }
                                },
                                testTag = "kg_edit_rel_${r.key}",
                            )
                        }
                    }
                    LifeosTextField(
                        value = editLabel,
                        onValueChange = { editLabel = it },
                        label = "Edge label",
                        testTag = "kg_edit_edge_label_input",
                    )
                    Text(
                        "Strength: ${(editStrength * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = c.sub,
                    )
                    Slider(
                        value = editStrength,
                        onValueChange = { editStrength = it },
                        valueRange = 0.2f..1.0f,
                    )
                    LifeosTextField(
                        value = editNotes,
                        onValueChange = { editNotes = it },
                        label = "Relationship notes",
                        testTag = "kg_edit_edge_notes_input",
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        scope.launch {
                            vm.updateKnowledgeEdge(
                                edgeToEdit.copy(
                                    relationType = editRel.key,
                                    label = editLabel.trim().ifBlank { editRel.label },
                                    strength = editStrength.toDouble(),
                                    notes = editNotes.trim(),
                                ),
                            )
                            vm.showMessage("Relationship updated.")
                        }
                        editingEdge = null
                    },
                    modifier = Modifier.testTag("kg_edit_edge_save_btn"),
                ) { Text("Save Changes", color = c.accent) }
            },
            dismissButton = { TextButton(onClick = { editingEdge = null }) { Text("Cancel", color = c.muted) } },
        )
    }
}

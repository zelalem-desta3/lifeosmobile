package com.example.lifeos.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CompareArrows
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.Checkbox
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.lifeos.domain.docs.DiffKind
import com.example.lifeos.domain.docs.DocumentIntelligenceEngine
import com.example.lifeos.domain.docs.DocumentRecord
import com.example.lifeos.domain.docs.WritingTemplateType
import com.example.lifeos.ui.components.EmptyState
import com.example.lifeos.ui.components.Eyebrow
import com.example.lifeos.ui.components.FilterChipPill
import com.example.lifeos.ui.components.LifeosCard
import com.example.lifeos.ui.components.LifeosScrollScreen
import com.example.lifeos.ui.components.LifeosSearchBar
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
fun DocumentStudioScreen(
    vm: LifeosViewModel,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }
    val c = LocalLifeosColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val docs by vm.documents.collectAsStateWithLifecycle()
    val goals by vm.goals.collectAsStateWithLifecycle()

    var activeTab by remember { mutableStateOf("Library") }
    var searchQuery by remember { mutableStateOf("") }
    var includeConfidential by remember { mutableStateOf(false) }
    var selectedDocId by remember { mutableStateOf<String?>(null) }

    // Writing Studio state
    var draftTitle by remember { mutableStateOf("") }
    var selectedTemplate by remember { mutableStateOf(WritingTemplateType.REPORT) }
    var draftBody by remember { mutableStateOf("") }
    var draftConfidential by remember { mutableStateOf(false) }

    val openDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = vm.importDocumentFromUri(uri, isConfidential = false)
                res.onSuccess { imported ->
                    selectedDocId = imported.id
                    activeTab = "Reader & Diff"
                }
            }
        }
    }

    val filteredDocs = remember(docs, searchQuery, includeConfidential) {
        DocumentIntelligenceEngine.searchDocuments(docs, searchQuery, includeConfidential)
    }
    val selectedDoc = remember(docs, selectedDocId) {
        docs.firstOrNull { it.id == selectedDocId } ?: docs.firstOrNull()
    }

    LifeosScrollScreen(maxContentWidth = 900.dp) {
        LifeosTopBar(
            title = "Document Studio",
            subtitle = "Intake, extract, diff versions & draft structured docs",
            onBack = onBack,
        )

        LifeosCard(stripeColor = c.accent, elevated = true) {
            Eyebrow("DOCUMENT INTELLIGENCE")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile("Total Docs", "${docs.size}", icon = Icons.Outlined.Description, accentColor = c.accent, modifier = Modifier.weight(1f))
                MetricTile("Confidential", "${docs.count { it.isConfidential }}", icon = Icons.Outlined.Lock, accentColor = c.warn, modifier = Modifier.weight(1f))
                MetricTile("Versions", "${docs.sumOf { it.versions.size }}", icon = Icons.Outlined.CompareArrows, accentColor = c.info, modifier = Modifier.weight(1f))
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PrimaryBtn(
                    label = "Upload File (SAF)",
                    icon = Icons.Outlined.UploadFile,
                    onClick = {
                        openDocLauncher.launch(
                            arrayOf(
                                "application/pdf",
                                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                "application/vnd.openxmlformats-officedocument.presentationml.presentation",
                                "text/plain",
                                "text/markdown",
                                "image/*",
                            ),
                        )
                    },
                    testTag = "docs_upload_btn",
                )
                SecondaryBtn(
                    label = "New from Template",
                    icon = Icons.Outlined.EditNote,
                    onClick = { activeTab = "Writing Studio" },
                    testTag = "docs_new_studio_btn",
                )
            }
        }

        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Library", "Reader & Diff", "Writing Studio").forEach { tab ->
                FilterChipPill(
                    label = tab,
                    selected = activeTab == tab,
                    onClick = { activeTab = tab },
                    testTag = "docs_tab_${tab.lowercase().replace(" & ", "_").replace(" ", "_")}",
                )
            }
        }

        when (activeTab) {
            "Library" -> {
                LifeosSearchBar(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholder = "Search extracted text, tags, summaries…",
                    testTag = "docs_search_input",
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = includeConfidential,
                            onCheckedChange = { includeConfidential = it },
                            modifier = Modifier.testTag("docs_include_confidential_cb"),
                        )
                        Text("Include confidential docs in search", style = MaterialTheme.typography.bodySmall, color = c.sub)
                    }
                    MutedText("${filteredDocs.size} visible")
                }

                if (filteredDocs.isEmpty()) {
                    EmptyState(
                        title = "No matching documents",
                        hint = "Upload a PDF/DOCX/XLSX/PPTX/MD/TXT via zero-permission picker or create one in Writing Studio.",
                        actionLabel = "Open Writing Studio",
                        onAction = { activeTab = "Writing Studio" },
                    )
                } else {
                    filteredDocs.forEach { d ->
                        LifeosCard(
                            stripeColor = if (d.isConfidential) c.warn else c.info,
                            onClick = {
                                selectedDocId = d.id
                                activeTab = "Reader & Diff"
                            },
                        ) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(d.title, style = MaterialTheme.typography.titleSmall, color = c.text)
                                    MutedText("${d.format.label} · v${d.versions.size} · ${d.sizeBytes / 1024.coerceAtLeast(1)} KB")
                                }
                                if (d.isConfidential) StatusPill("Confidential", tone = "warn")
                                else StatusPill(d.format.label, tone = "info")
                            }
                            if (d.summary.isNotBlank()) Text(d.summary, style = MaterialTheme.typography.bodySmall, color = c.sub, maxLines = 2)
                            if (d.extractionNote.isNotBlank()) MutedText(d.extractionNote)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                SecondaryBtn("Inspect / Edit", onClick = {
                                    selectedDocId = d.id
                                    activeTab = "Reader & Diff"
                                })
                                QuietBtn("Delete", icon = Icons.Outlined.DeleteOutline, onClick = { scope.launch { vm.deleteDocument(d.id) } })
                            }
                        }
                    }
                }
            }

            "Reader & Diff" -> {
                if (selectedDoc == null) {
                    EmptyState("No document selected", "Import or create a document first to inspect versions and diffs.")
                } else {
                    DocumentReaderAndDiffPane(
                        vm = vm,
                        doc = selectedDoc,
                        goalsCount = goals.size,
                        onExportShare = { md ->
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/markdown"
                                putExtra(Intent.EXTRA_SUBJECT, selectedDoc.title)
                                putExtra(Intent.EXTRA_TEXT, md)
                            }
                            runCatching { context.startActivity(Intent.createChooser(sendIntent, "Export Document")) }
                        },
                    )
                }
            }

            "Writing Studio" -> {
                LifeosCard(stripeColor = c.accent) {
                    Eyebrow("STRUCTURED WRITING STUDIO (7 TEMPLATES)")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        WritingTemplateType.entries.forEach { tpl ->
                            FilterChipPill(
                                label = tpl.label,
                                selected = selectedTemplate == tpl,
                                onClick = {
                                    selectedTemplate = tpl
                                    if (draftBody.isBlank() || draftBody.startsWith("# ")) {
                                        draftBody = DocumentIntelligenceEngine.buildTemplateDraft(tpl, draftTitle)
                                    }
                                },
                                testTag = "docs_tpl_${tpl.name.lowercase()}",
                            )
                        }
                    }
                    LifeosTextField(draftTitle, { draftTitle = it }, "Document Title", placeholder = "e.g., Principal Architecture RFC", testTag = "docs_studio_title")
                    SecondaryBtn(
                        label = "Load ${selectedTemplate.label} Structure",
                        icon = Icons.Outlined.AutoAwesome,
                        onClick = { draftBody = DocumentIntelligenceEngine.buildTemplateDraft(selectedTemplate, draftTitle) },
                        testTag = "docs_studio_apply_tpl",
                    )
                    LifeosTextField(draftBody, { draftBody = it }, "Markdown / Document Body", singleLine = false, testTag = "docs_studio_body")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = draftConfidential, onCheckedChange = { draftConfidential = it })
                        Text("Mark as Confidential (excluded from AI prompts & default search)", style = MaterialTheme.typography.bodySmall, color = c.sub)
                    }
                    PrimaryBtn(
                        label = "Save Document",
                        enabled = draftTitle.isNotBlank() || draftBody.isNotBlank(),
                        onClick = {
                            scope.launch {
                                val created = vm.createWrittenDocument(
                                    title = draftTitle.ifBlank { selectedTemplate.label },
                                    template = selectedTemplate,
                                    initialContent = draftBody.ifBlank { null },
                                    isConfidential = draftConfidential,
                                )
                                selectedDocId = created.id
                                draftTitle = ""
                                draftBody = ""
                                activeTab = "Reader & Diff"
                            }
                        },
                        testTag = "docs_studio_save_btn",
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DocumentReaderAndDiffPane(
    vm: LifeosViewModel,
    doc: DocumentRecord,
    goalsCount: Int,
    onExportShare: (String) -> Unit,
) {
    val c = LocalLifeosColors.current
    val scope = rememberCoroutineScope()
    var editTitle by remember(doc.id, doc.title) { mutableStateOf(doc.title) }
    var editContent by remember(doc.id, doc.updatedAt) { mutableStateOf(doc.content) }
    var changeNote by remember(doc.id, doc.updatedAt) { mutableStateOf("") }
    var confidentialFlag by remember(doc.id, doc.isConfidential) { mutableStateOf(doc.isConfidential) }
    var compareVerNum by remember(doc.id, doc.versions.size) {
        mutableStateOf(doc.versions.dropLast(1).lastOrNull()?.versionNumber)
    }

    val diffReport = remember(compareVerNum, editContent, doc.versions) {
        val base = doc.versions.firstOrNull { it.versionNumber == compareVerNum }?.content
        if (base != null) DocumentIntelligenceEngine.computeLineDiff(base, editContent) else null
    }

    LifeosCard(stripeColor = if (doc.isConfidential) c.warn else c.accent) {
        Eyebrow("READER & VERSION EDITOR · ${doc.format.label}")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(doc.fileName.ifBlank { doc.title }, style = MaterialTheme.typography.titleSmall, color = c.text)
            StatusPill("${doc.versions.size} version(s)", tone = "info")
        }
        if (doc.summary.isNotBlank()) {
            MutedText("Summary: ${doc.summary}")
        }
        if (doc.keyPoints.isNotEmpty()) {
            MutedText("Key Points: ${doc.keyPoints.joinToString(" · ")}")
        }
        LifeosTextField(editTitle, { editTitle = it }, "Title", testTag = "doc_edit_title")
        LifeosTextField(editContent, { editContent = it }, "Content", singleLine = false, testTag = "doc_edit_content")
        LifeosTextField(changeNote, { changeNote = it }, "Revision Summary", placeholder = "e.g., Added security verification section", testTag = "doc_edit_note")
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = confidentialFlag, onCheckedChange = { confidentialFlag = it }, modifier = Modifier.testTag("doc_confidential_toggle"))
            Text("Confidential (AI & default search excluded)", style = MaterialTheme.typography.bodySmall, color = c.sub)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PrimaryBtn("Save New Version", onClick = {
                scope.launch {
                    vm.saveDocumentRevision(doc, editTitle, editContent, changeNote, confidentialFlag)
                    changeNote = ""
                }
            }, testTag = "doc_save_version_btn")
            SecondaryBtn("Export Markdown", icon = Icons.Outlined.Share, onClick = {
                onExportShare(DocumentIntelligenceEngine.exportAsMarkdown(doc.copy(title = editTitle, content = editContent, isConfidential = confidentialFlag)))
            })
            if (!confidentialFlag) {
                SecondaryBtn("Send to Second Brain", onClick = { scope.launch { vm.saveDocumentToSecondBrain(doc) } })
            }
        }
        MutedText("Linked Context: $goalsCount active goal(s) available for cross-reference.")
    }

    if (doc.versions.size >= 2) {
        LifeosCard(stripeColor = c.info) {
            Eyebrow("VERSION HISTORY & LINE DIFF")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                doc.versions.dropLast(1).forEach { ver ->
                    FilterChipPill(
                        label = "Compare vs v${ver.versionNumber}",
                        selected = compareVerNum == ver.versionNumber,
                        onClick = { compareVerNum = ver.versionNumber },
                        testTag = "doc_diff_v${ver.versionNumber}",
                    )
                }
            }
            diffReport?.let { diff ->
                Text("+${diff.addedCount} added · -${diff.removedCount} removed · ${diff.unchangedCount} unchanged", style = MaterialTheme.typography.labelMedium, color = c.accent)
                diff.lines.filter { it.kind != DiffKind.UNCHANGED }.take(30).forEach { line ->
                    val prefix = if (line.kind == DiffKind.ADDED) "+ " else "- "
                    val tint = if (line.kind == DiffKind.ADDED) c.accent else c.bad
                    Text("$prefix${line.text}", style = MaterialTheme.typography.bodySmall, color = tint)
                }
            }
        }
    }
}

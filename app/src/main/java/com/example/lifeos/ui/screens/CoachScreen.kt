package com.example.lifeos.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.lifeos.data.remote.GeminiClient
import com.example.lifeos.domain.AiProposal
import com.example.lifeos.domain.AiProviderConfig
import com.example.lifeos.domain.AiProviderType
import com.example.lifeos.domain.CoachFormat
import com.example.lifeos.domain.CoachSectionKind
import com.example.lifeos.domain.todayDateKey
import com.example.lifeos.ui.components.Eyebrow
import com.example.lifeos.ui.components.FilterChipPill
import com.example.lifeos.ui.components.LifeosCard
import com.example.lifeos.ui.components.LifeosScrollScreen
import com.example.lifeos.ui.components.LifeosTextField
import com.example.lifeos.ui.components.MutedText
import com.example.lifeos.ui.components.PrimaryBtn
import com.example.lifeos.ui.components.QuietBtn
import com.example.lifeos.ui.components.SecondaryBtn
import com.example.lifeos.ui.components.StatusPill
import com.example.lifeos.ui.components.TitleText
import com.example.lifeos.ui.navigation.Route
import com.example.lifeos.ui.theme.LocalLifeosColors
import com.example.lifeos.ui.viewmodel.LifeosViewModel
import kotlinx.coroutines.launch

@Composable
fun CoachScreen(
    vm: LifeosViewModel,
    onNavigate: (Route) -> Unit,
) {
    val c = LocalLifeosColors.current
    val scope = rememberCoroutineScope()
    val messages by vm.coachMessages.collectAsStateWithLifecycle()
    val proposals by vm.aiProposals.collectAsStateWithLifecycle()
    val hasKey by vm.hasGeminiKey.collectAsStateWithLifecycle()
    val consentAccepted by vm.aiConsent.collectAsStateWithLifecycle()
    val sending by vm.coachSending.collectAsStateWithLifecycle()

    val aiPrefs by vm.aiPlatformPrefs.collectAsStateWithLifecycle()
    val aiMemories by vm.aiMemories.collectAsStateWithLifecycle()
    val aiUsageLogs by vm.aiUsageLogs.collectAsStateWithLifecycle()
    val toolExecutions by vm.universalToolExecutions.collectAsStateWithLifecycle()
    val lastAiMeta by vm.lastAiResponseMeta.collectAsStateWithLifecycle()

    var prompt by remember { mutableStateOf("") }
    var statusBanner by remember { mutableStateOf<String?>(null) }
    var previewProposal by remember { mutableStateOf<AiProposal?>(null) }
    var editingProposal by remember { mutableStateOf<AiProposal?>(null) }
    var showProviderDialog by remember { mutableStateOf(false) }
    var showMemoryConsole by remember { mutableStateOf(false) }
    var newMemoryText by remember { mutableStateOf("") }
    var newMemorySensitive by remember { mutableStateOf(false) }
    val executedLegacy = remember { mutableStateMapOf<String, Boolean>() }

    val quickPrompts = listOf(
        "What should I do in the next 30 minutes? Propose actionable tasks.",
        "Build today's realistic schedule from my open tasks and habits.",
        "Generate a weekly plan aligned with my top active goal.",
        "Diagnose my energy, stress, sleep, and goal conflicts.",
    )

    fun sendPrompt(text: String) {
        statusBanner = null
        scope.launch {
            val result = vm.askCoach(text)
            if (result is GeminiClient.AskResult.Failure) statusBanner = result.message else prompt = ""
        }
    }

    LifeosScrollScreen {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TitleText("AI Coach")
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                QuietBtn("Council", onClick = { onNavigate(Route.AgentOrchestrator) }, testTag = "coach_council_btn")
                QuietBtn("Memory (${aiMemories.size})", icon = Icons.Outlined.Memory, onClick = { showMemoryConsole = !showMemoryConsole }, testTag = "coach_memory_btn")
                SecondaryBtn(
                    label = "Run Diagnostic",
                    icon = Icons.Outlined.AutoAwesome,
                    onClick = {
                        scope.launch {
                            val n = vm.generateOfflineDiagnosticProposals()
                            vm.showMessage("Diagnostic generated ($n proposal${if (n == 1) "" else "s"} ready).")
                        }
                    },
                    testTag = "coach_run_diagnostic_btn",
                )
                if (messages.isNotEmpty() || proposals.isNotEmpty()) {
                    IconButton(
                        onClick = { scope.launch { vm.clearCoachHistory() } },
                        modifier = Modifier.testTag("coach_clear_button"),
                    ) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Clear history", tint = c.muted)
                    }
                }
            }
        }

        // LIFEOS 10.0 Unified Multi-Provider AI Platform Hub
        val activeProv = aiPrefs.providers.firstOrNull { it.id == aiPrefs.activeProviderId } ?: aiPrefs.providers.firstOrNull()
        LifeosCard(accentBorder = c.accentDim, testTag = "coach_provider_card") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Eyebrow("AI PLATFORM HUB")
                QuietBtn("Configure", icon = Icons.Outlined.Settings, onClick = { showProviderDialog = true }, testTag = "coach_provider_config_btn")
            }
            MutedText("Active: ${activeProv?.displayName ?: "Local"} (${activeProv?.model ?: ""}) · Fallback chain: ${if (aiPrefs.enableFallbackChain) "ON" else "OFF"}")
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                aiPrefs.providers.forEach { p ->
                    FilterChipPill(
                        label = p.displayName,
                        selected = aiPrefs.activeProviderId == p.id,
                        onClick = { scope.launch { vm.setActiveAiProvider(p.id) } },
                        testTag = "coach_provider_${p.id}",
                    )
                }
            }
            lastAiMeta?.let { meta ->
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusPill("${meta.usedProviderType.label}: ${meta.usedModel}", "accent")
                    if (meta.fallbackTriggered) StatusPill("Fallback Used", "warn")
                    StatusPill("${meta.promptTokens + meta.completionTokens} tok · $${String.format("%.4f", meta.estimatedCostUsd)}", "info")
                    if (meta.recalledMemoryCount > 0) StatusPill("${meta.recalledMemoryCount} mem", "info")
                }
                if (meta.toolTraces.isNotEmpty()) {
                    meta.toolTraces.forEach { tr ->
                        MutedText("Tool [${tr.toolId}] -> ${tr.status}: ${tr.outputSummary}")
                    }
                }
            }
        }

        if (showMemoryConsole) {
            LifeosCard(accentBorder = c.accent, testTag = "coach_memory_console") {
                Eyebrow("PERSONAL AI MEMORY & USAGE CONSOLE")
                LifeosTextField(newMemoryText, { newMemoryText = it }, "Remember a personal preference or constraint", testTag = "coach_memory_input")
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Mark sensitive (local-only privacy)", style = MaterialTheme.typography.bodySmall, color = c.sub)
                    Switch(checked = newMemorySensitive, onCheckedChange = { newMemorySensitive = it }, modifier = Modifier.testTag("coach_memory_sensitive_switch"))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrimaryBtn(
                        label = "Save Memory",
                        enabled = newMemoryText.isNotBlank(),
                        onClick = {
                            val txt = newMemoryText.trim()
                            newMemoryText = ""
                            scope.launch { vm.addAiMemory(txt, category = "preference", importance = 4, privacySensitive = newMemorySensitive) }
                        },
                        testTag = "coach_memory_save_btn",
                    )
                    if (aiUsageLogs.isNotEmpty()) {
                        QuietBtn("Clear Usage (${aiUsageLogs.size})", onClick = { scope.launch { vm.clearAiUsageLogs() } })
                    }
                }
                if (aiMemories.isEmpty()) {
                    MutedText("No saved AI memories yet.")
                } else {
                    aiMemories.take(6).forEach { m ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(m.content, style = MaterialTheme.typography.bodySmall, color = c.text)
                                MutedText("${m.category}${if (m.privacySensitive) " · Local-only" else ""}")
                            }
                            IconButton(onClick = { scope.launch { vm.deleteAiMemory(m.id) } }, modifier = Modifier.testTag("coach_del_mem_${m.id}")) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete memory", tint = c.muted)
                            }
                        }
                    }
                }
                if (aiUsageLogs.isNotEmpty()) {
                    val totalTokens = aiUsageLogs.sumOf { it.promptTokens + it.completionTokens }
                    val totalCost = aiUsageLogs.sumOf { it.estimatedCostUsd }
                    MutedText("Usage Ledger: ${aiUsageLogs.size} call(s) · $totalTokens tokens · $${String.format("%.4f", totalCost)}")
                }
                if (toolExecutions.isNotEmpty()) {
                    Eyebrow("RECENT TOOL EXECUTIONS (${toolExecutions.size})")
                    toolExecutions.take(4).forEach { ex ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("${ex.toolId} (${ex.callerType}) -> ${ex.status}", style = MaterialTheme.typography.bodySmall, color = c.text, modifier = Modifier.weight(1f))
                            if (ex.status == "RUNNING") {
                                QuietBtn("Cancel", color = c.badText, onClick = { scope.launch { vm.cancelUniversalTool(ex.id) } }, testTag = "coach_tool_cancel_${ex.id}")
                            }
                        }
                    }
                }
            }
        }

        if (!consentAccepted) {
            LifeosCard(accentBorder = c.warnLine) {
                Eyebrow("AI Data Notice", color = c.warn)
                Text(
                    text = "When you send a message, LIFEOS sends only authorized module summaries (configurable in Settings) to your configured AI provider (or runs offline).",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.text,
                )
                PrimaryBtn("I understand, continue", { vm.acceptAiConsent() }, testTag = "coach_accept_consent")
            }
        }

        if (!hasKey && activeProv?.type == AiProviderType.GEMINI) {
            LifeosCard(accentBorder = c.accentDim, backgroundColor = c.accentSoft) {
                Eyebrow("Gemini Key Optional (Fallback Ready)")
                Text(
                    text = "Add your Gemini API key in Settings, configure an OpenAI-compatible/local LLM above, or ask Coach directly to use the built-in Offline Intelligence fallback.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.text,
                )
                SecondaryBtn("Open Settings", { onNavigate(Route.Settings) }, testTag = "coach_open_settings")
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            quickPrompts.forEachIndexed { idx, qp ->
                FilterChipPill(
                    label = qp,
                    selected = false,
                    onClick = { if (consentAccepted && !sending) sendPrompt(qp) else prompt = qp },
                    testTag = "coach_quick_$idx",
                )
            }
        }

        if (statusBanner != null) {
            LifeosCard(backgroundColor = c.badBg, accentBorder = c.bad) {
                Text(text = statusBanner ?: "", color = c.badText, style = MaterialTheme.typography.bodyMedium)
            }
        }

        // Structured AI Proposals Inbox (Preview, Edit, Approve, Reject)
        if (proposals.isNotEmpty()) {
            LifeosCard(accentBorder = c.accent, backgroundColor = c.accentSoft) {
                Eyebrow("STRUCTURED AI PROPOSALS (${proposals.count { it.status == "PENDING" }} pending · ${proposals.size} total)")
                proposals.take(10).forEach { prop ->
                    val statusTone = when (prop.status) {
                        "APPROVED" -> "accent"
                        "REJECTED" -> "bad"
                        else -> if (prop.isValid) "info" else "warn"
                    }
                    LifeosCard(backgroundColor = c.surface, testTag = "proposal_card_${prop.id}") {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            StatusPill(prop.actionType.replace("_", " "), "accent")
                            StatusPill(prop.status, statusTone)
                        }
                        Text(prop.title.ifBlank { prop.actionType }, style = MaterialTheme.typography.titleMedium, color = c.text)
                        if (prop.explanation.isNotBlank()) MutedText(prop.explanation)
                        MutedText("Source: ${prop.sourceContext}")
                        if (!prop.isValid && prop.validationErrors.isNotEmpty()) {
                            Text("Validation: ${prop.validationErrors.joinToString("; ")}", color = c.badText, style = MaterialTheme.typography.bodySmall)
                        }
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            QuietBtn("Preview", icon = Icons.Outlined.Visibility, onClick = { previewProposal = prop }, testTag = "proposal_preview_${prop.id}")
                            if (prop.status == "PENDING") {
                                QuietBtn("Edit", icon = Icons.Outlined.Edit, onClick = { editingProposal = prop }, testTag = "proposal_edit_${prop.id}")
                                PrimaryBtn(
                                    label = "Approve",
                                    icon = Icons.Outlined.CheckCircle,
                                    enabled = prop.isValid,
                                    onClick = {
                                        scope.launch {
                                            vm.approveAndExecuteAiProposal(prop)
                                                .onSuccess { msg -> vm.showMessage(msg) }
                                                .onFailure { err -> statusBanner = err.message }
                                        }
                                    },
                                    testTag = "proposal_approve_${prop.id}",
                                )
                                SecondaryBtn(
                                    label = "Reject",
                                    icon = Icons.Outlined.Close,
                                    onClick = { scope.launch { vm.rejectAiProposal(prop) } },
                                    testTag = "proposal_reject_${prop.id}",
                                )
                            }
                        }
                    }
                }
            }
        }

        if (messages.isEmpty()) {
            LifeosCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = c.accent)
                    Column {
                        Text("Full-Context AI Coach", style = MaterialTheme.typography.titleMedium, color = c.text)
                        MutedText("Generates validated, editable proposals for goals, milestones, tasks, habits, schedules, and weekly plans.")
                    }
                }
            }
        } else {
            messages.forEach { msg ->
                if (msg.role == "user") {
                    LifeosCard(backgroundColor = c.surface2) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Eyebrow("You", color = c.sub)
                            if (msg.status == "failed") {
                                QuietBtn("Retry", { if (consentAccepted && !sending) sendPrompt(msg.content) }, testTag = "coach_retry_${msg.id}")
                            }
                        }
                        Text(text = msg.content, style = MaterialTheme.typography.bodyLarge, color = c.text)
                    }
                } else {
                    val (cleanContent, inlineProps) = remember(msg.content) { CoachFormat.parseActionProposals(msg.content) }
                    val parsed = remember(cleanContent) { CoachFormat.parseCoachReply(cleanContent) }
                    val hasInboxForMsg = remember(proposals, msg.id) { proposals.any { it.messageId == msg.id } }

                    if (parsed.sections.isEmpty()) {
                        LifeosCard {
                            Eyebrow("LIFEOS Coach")
                            Text(text = parsed.intro, style = MaterialTheme.typography.bodyLarge, color = c.text)
                        }
                    } else {
                        if (parsed.intro.isNotEmpty()) Text(parsed.intro, style = MaterialTheme.typography.bodyMedium, color = c.sub)
                        parsed.sections.forEach { sec ->
                            val isNext = sec.kind == CoachSectionKind.NEXT
                            LifeosCard(
                                accentBorder = if (isNext) c.accentDim else c.line,
                                backgroundColor = if (isNext) c.focusBg else c.surface,
                            ) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Eyebrow(sec.kind.title, color = if (isNext) c.accent else c.sub)
                                    if (isNext && parsed.effort != null) StatusPill(parsed.effort, tone = "accent")
                                }
                                Text(text = sec.body, style = MaterialTheme.typography.bodyLarge, color = c.text)
                                if (isNext && inlineProps.isEmpty() && !hasInboxForMsg) {
                                    val actionTitle = CoachFormat.nextActionTitle(sec.body)
                                    SecondaryBtn(
                                        label = "+ Save to Planner",
                                        onClick = {
                                            scope.launch {
                                                vm.addTask(title = actionTitle, dueAt = todayDateKey())
                                                statusBanner = "Saved \"$actionTitle\" to Planner."
                                            }
                                        },
                                        testTag = "coach_save_task_${msg.id}",
                                    )
                                }
                            }
                        }
                    }

                    if (!hasInboxForMsg && inlineProps.isNotEmpty()) {
                        inlineProps.forEachIndexed { idx, prop ->
                            val propKey = "${msg.id}_$idx"
                            val done = executedLegacy[propKey] == true
                            LifeosCard(backgroundColor = c.surface2) {
                                Text("${prop.type}: ${prop.title}", style = MaterialTheme.typography.titleMedium, color = c.text)
                                if (done) StatusPill("Executed ✓", "accent")
                                else PrimaryBtn("Approve & Create", onClick = {
                                    scope.launch {
                                        val res = vm.executeCoachProposal(prop)
                                        executedLegacy[propKey] = true
                                        vm.showMessage(res)
                                    }
                                }, testTag = "coach_exec_${msg.id}_$idx")
                            }
                        }
                    }
                }
            }
        }

        LifeosCard {
            LifeosTextField(
                value = prompt,
                onValueChange = { prompt = it },
                label = "Ask your coach",
                placeholder = "What feels stuck or unclear right now?",
                singleLine = false,
                minLines = 2,
                testTag = "coach_prompt_input",
            )
            PrimaryBtn(
                label = if (sending) "Thinking…" else "Ask Coach",
                enabled = consentAccepted && !sending && prompt.trim().isNotEmpty(),
                onClick = { sendPrompt(prompt) },
                modifier = Modifier.fillMaxWidth(),
                testTag = "coach_send_button",
            )
            if (sending) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                    CircularProgressIndicator(color = c.accent)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }

    previewProposal?.let { p ->
        AlertDialog(
            onDismissRequest = { previewProposal = null },
            containerColor = c.surface,
            title = { Text("Proposal Preview", color = c.text) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Action: ${p.actionType}", color = c.accent, style = MaterialTheme.typography.labelMedium)
                    Text("Title: ${p.title}", color = c.text, style = MaterialTheme.typography.titleMedium)
                    if (p.explanation.isNotBlank()) MutedText("Why: ${p.explanation}")
                    MutedText("Priority: ${p.priority} · Due/Target: ${p.dueDate ?: p.targetDate ?: "Default"} · Est: ${p.estimatedMinutes ?: 25}m")
                    MutedText("Source: ${p.sourceContext}")
                    MutedText("Validation: ${if (p.isValid) "Valid" else p.validationErrors.joinToString()}")
                    if (p.tasksBatch.isNotEmpty()) {
                        Eyebrow("BATCH TASKS (${p.tasksBatch.size})")
                        p.tasksBatch.forEach { t -> MutedText("• ${t.title} (${t.priority}, ${t.estimatedMinutes ?: 25}m)") }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { previewProposal = null }) { Text("Close", color = c.accent) } },
        )
    }

    editingProposal?.let { target ->
        var editTitle by remember(target.id) { mutableStateOf(target.title) }
        var editExplanation by remember(target.id) { mutableStateOf(target.explanation) }
        var editPriority by remember(target.id) { mutableStateOf(target.priority) }
        var editDate by remember(target.id) { mutableStateOf(target.dueDate ?: target.targetDate.orEmpty()) }
        var editMinutes by remember(target.id) { mutableStateOf((target.estimatedMinutes ?: 25).toString()) }

        AlertDialog(
            onDismissRequest = { editingProposal = null },
            containerColor = c.surface,
            title = { Text("Edit AI Proposal", color = c.text) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LifeosTextField(editTitle, { editTitle = it }, "Title", testTag = "proposal_edit_title")
                    LifeosTextField(editExplanation, { editExplanation = it }, "Explanation", singleLine = false, minLines = 2)
                    LifeosTextField(editDate, { editDate = it }, "Due / Target date (YYYY-MM-DD)")
                    LifeosTextField(editMinutes, { editMinutes = it.filter { ch -> ch.isDigit() }.take(4) }, "Estimated minutes", keyboardType = KeyboardType.Number)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("low", "medium", "high", "critical").forEach { pr ->
                            FilterChipPill(pr, editPriority == pr, { editPriority = pr })
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val mins = editMinutes.toIntOrNull()?.coerceIn(5, 480)
                    val cleanDate = editDate.trim().takeIf { it.isNotEmpty() }
                    scope.launch {
                        vm.updateAiProposal(
                            target.copy(
                                title = editTitle.trim(),
                                explanation = editExplanation.trim(),
                                priority = editPriority,
                                dueDate = cleanDate,
                                targetDate = cleanDate,
                                estimatedMinutes = mins,
                            ),
                        )
                    }
                    editingProposal = null
                }) { Text("Save", color = c.accent) }
            },
            dismissButton = { TextButton(onClick = { editingProposal = null }) { Text("Cancel", color = c.muted) } },
        )
    }

    if (showProviderDialog) {
        val customProv = aiPrefs.providers.firstOrNull { it.id == "openai_custom" } ?: AiProviderConfig(
            id = "openai_custom",
            type = AiProviderType.OPENAI_COMPATIBLE,
            displayName = "OpenAI-Compatible / Local LLM",
            baseUrl = "https://api.openai.com/v1",
            model = "gpt-4o-mini",
        )
        var baseUrlInput by remember(showProviderDialog) { mutableStateOf(customProv.baseUrl) }
        var modelInput by remember(showProviderDialog) { mutableStateOf(customProv.model) }
        var apiKeyInput by remember(showProviderDialog) { mutableStateOf("") }
        var fallbackEnabled by remember(showProviderDialog) { mutableStateOf(aiPrefs.enableFallbackChain) }
        var toolCallingEnabled by remember(showProviderDialog) { mutableStateOf(aiPrefs.enableStructuredToolCalling) }
        var testStatus by remember(showProviderDialog) { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showProviderDialog = false },
            containerColor = c.surface,
            title = { Text("Configure AI Platform & OpenAI Endpoint", color = c.text) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LifeosTextField(baseUrlInput, { baseUrlInput = it }, "OpenAI-Compatible Base URL", testTag = "coach_provider_baseurl_input")
                    LifeosTextField(modelInput, { modelInput = it }, "Model Name", testTag = "coach_provider_model_input")
                    LifeosTextField(apiKeyInput, { apiKeyInput = it }, "Provider API Key (optional for local Ollama)", isPassword = true, testTag = "coach_provider_apikey_input")
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Automatic fallback chain", style = MaterialTheme.typography.bodySmall, color = c.text)
                        Switch(checked = fallbackEnabled, onCheckedChange = { fallbackEnabled = it }, modifier = Modifier.testTag("coach_provider_fallback_switch"))
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Structured Universal Tool Calling", style = MaterialTheme.typography.bodySmall, color = c.text)
                        Switch(checked = toolCallingEnabled, onCheckedChange = { toolCallingEnabled = it }, modifier = Modifier.testTag("coach_provider_tools_switch"))
                    }
                    if (testStatus != null) MutedText(testStatus!!)
                    SecondaryBtn(
                        label = "Test Connection",
                        onClick = {
                            scope.launch {
                                if (apiKeyInput.isNotBlank()) vm.saveCustomProviderApiKey(customProv.id, apiKeyInput)
                                val res = vm.testAiProvider(customProv.copy(baseUrl = baseUrlInput.trim(), model = modelInput.trim(), enabled = true))
                                testStatus = "${if (res.reachable) "OK" else "FAIL"} (${res.latencyMs}ms): ${res.message}"
                            }
                        },
                        testTag = "coach_provider_test_btn",
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        scope.launch {
                            if (apiKeyInput.isNotBlank()) vm.saveCustomProviderApiKey(customProv.id, apiKeyInput)
                            val updatedList = aiPrefs.providers.map { p ->
                                if (p.id == customProv.id) p.copy(baseUrl = baseUrlInput.trim(), model = modelInput.trim(), enabled = true) else p
                            }
                            vm.saveAiPlatformPrefs(
                                aiPrefs.copy(
                                    enableFallbackChain = fallbackEnabled,
                                    enableStructuredToolCalling = toolCallingEnabled,
                                    providers = updatedList,
                                ),
                            )
                        }
                        showProviderDialog = false
                    },
                    modifier = Modifier.testTag("coach_provider_save_btn"),
                ) { Text("Save", color = c.accent) }
            },
            dismissButton = { TextButton(onClick = { showProviderDialog = false }) { Text("Cancel", color = c.muted) } },
        )
    }
}


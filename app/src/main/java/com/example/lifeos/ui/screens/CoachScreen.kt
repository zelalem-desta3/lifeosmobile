package com.example.lifeos.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Send
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.lifeos.data.db.AiMemoryEntity
import com.example.lifeos.data.remote.GeminiClient
import com.example.lifeos.domain.AiProposal
import com.example.lifeos.domain.AiProviderType
import com.example.lifeos.domain.CoachFormat
import com.example.lifeos.domain.CoachSectionKind
import com.example.lifeos.domain.MemoryTier
import com.example.lifeos.domain.todayDateKey
import kotlin.math.roundToInt
import com.example.lifeos.ui.components.Eyebrow
import com.example.lifeos.ui.components.FilterChipPill
import com.example.lifeos.ui.components.LifeosCard
import com.example.lifeos.ui.components.LifeosScrollScreen
import com.example.lifeos.ui.components.LifeosTextField
import com.example.lifeos.ui.components.ModuleIconBadge
import com.example.lifeos.ui.components.MutedText
import com.example.lifeos.ui.components.PrimaryBtn
import com.example.lifeos.ui.components.QuietBtn
import com.example.lifeos.ui.components.SecondaryBtn
import com.example.lifeos.ui.components.StatusPill
import com.example.lifeos.ui.components.TitleText
import com.example.lifeos.ui.navigation.Route
import com.example.lifeos.ui.theme.LocalLifeosColors
import com.example.lifeos.ui.theme.tabular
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
    val lastReasoning by vm.lastReasoningTrace.collectAsStateWithLifecycle()
    val executionOutcomes by vm.executionOutcomes.collectAsStateWithLifecycle()
    val outcomeSummary = remember(executionOutcomes) { vm.summarizeOutcomeLearning() }

    var prompt by remember { mutableStateOf("") }
    var statusBanner by remember { mutableStateOf<String?>(null) }
    var previewProposal by remember { mutableStateOf<AiProposal?>(null) }
    var editingProposal by remember { mutableStateOf<AiProposal?>(null) }
    var showProviderDialog by remember { mutableStateOf(false) }
    var showMemoryConsole by remember { mutableStateOf(false) }
    var showReasoningPanel by remember { mutableStateOf(false) }
    var newMemoryText by remember { mutableStateOf("") }
    var newMemoryTier by remember { mutableStateOf(MemoryTier.PREFERENCE) }
    var newMemorySensitive by remember { mutableStateOf(false) }
    var editingMemory by remember { mutableStateOf<AiMemoryEntity?>(null) }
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

    val activeProv = aiPrefs.providers.firstOrNull { it.id == aiPrefs.activeProviderId } ?: aiPrefs.providers.firstOrNull()

    LifeosScrollScreen(maxContentWidth = 840.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                TitleText("AI Coach")
                MutedText("${activeProv?.displayName ?: "Offline"} · ${aiMemories.size} memories")
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = { onNavigate(Route.VoiceAssistant) },
                    modifier = Modifier.size(48.dp).testTag("coach_voice_btn"),
                ) {
                    Icon(Icons.Outlined.Mic, contentDescription = "Voice Assistant", tint = c.accent)
                }
                if (messages.isNotEmpty() || proposals.isNotEmpty()) {
                    IconButton(
                        onClick = { scope.launch { vm.clearCoachHistory() } },
                        modifier = Modifier.size(48.dp).testTag("coach_clear_button"),
                    ) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Clear history", tint = c.muted)
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            QuietBtn("Council", onClick = { onNavigate(Route.AgentOrchestrator) }, testTag = "coach_council_btn")
            QuietBtn("Memory (${aiMemories.size})", icon = Icons.Outlined.Memory, onClick = { showMemoryConsole = !showMemoryConsole }, testTag = "coach_memory_btn")
            QuietBtn(
                label = "Reasoning",
                icon = Icons.Outlined.Psychology,
                onClick = {
                    if (!showReasoningPanel) vm.refreshReasoningTrace(prompt.ifBlank { "Personal Operating Plan" })
                    showReasoningPanel = !showReasoningPanel
                },
                testTag = "coach_reasoning_toggle_btn",
            )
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
        }

        // Unified Multi-Provider AI Platform Hub
        LifeosCard(accentBorder = c.accentDim, testTag = "coach_provider_card") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Eyebrow("AI PLATFORM HUB")
                QuietBtn("Configure", icon = Icons.Outlined.Settings, onClick = { showProviderDialog = true }, testTag = "coach_provider_config_btn")
            }
            MutedText("Active: ${activeProv?.displayName ?: "Local"} (${activeProv?.model ?: ""}) · Fallback: ${if (aiPrefs.enableFallbackChain) "ON" else "OFF"}")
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

        if (showReasoningPanel) {
            val trace = lastReasoning ?: vm.refreshReasoningTrace(prompt.ifBlank { "Personal Operating Plan" })
            LifeosCard(accentBorder = c.info, testTag = "coach_reasoning_panel") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Eyebrow("REASONING TRACE & OUTCOME CALIBRATION")
                    StatusPill("${trace.confidencePct}% confidence", "info")
                }
                Text(trace.chosenStrategy, style = MaterialTheme.typography.titleSmall, color = c.text)
                if (trace.constraintWarnings.isNotEmpty()) {
                    trace.constraintWarnings.forEach { w ->
                        Text("Constraint: $w", style = MaterialTheme.typography.bodySmall, color = c.warn)
                    }
                }
                trace.steps.forEach { st ->
                    MutedText("[${st.phase}] ${st.title}: ${st.detail}")
                }
                if (trace.comparedOptions.isNotEmpty()) {
                    Eyebrow("TRADEOFF COMPARISON")
                    trace.comparedOptions.forEach { opt ->
                        MutedText("• ${opt.label} (${opt.score}/100): ${opt.tradeoff}")
                    }
                }
                LifeosCard(backgroundColor = c.surface2) {
                    Eyebrow("OUTCOME LEARNING (${outcomeSummary.totalOutcomes} EVENTS)")
                    Text(outcomeSummary.adaptationAdvice, style = MaterialTheme.typography.bodySmall, color = c.text)
                }
            }
        }

        if (showMemoryConsole) {
            LifeosCard(accentBorder = c.accent, testTag = "coach_memory_console") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Eyebrow("5-TIER AI MEMORY & USAGE CONSOLE")
                    QuietBtn(
                        label = "Consolidate",
                        onClick = { scope.launch { vm.consolidateAiMemories() } },
                        testTag = "coach_memory_consolidate_btn",
                    )
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MemoryTier.entries.forEach { tier ->
                        FilterChipPill(
                            label = tier.label,
                            selected = newMemoryTier == tier,
                            onClick = { newMemoryTier = tier },
                            testTag = "coach_memory_tier_${tier.name}",
                        )
                    }
                }
                MutedText(newMemoryTier.description)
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
                            scope.launch {
                                vm.addTieredAiMemory(
                                    content = txt,
                                    category = newMemoryTier.name.lowercase(),
                                    tier = newMemoryTier,
                                    importance = 4,
                                    privacySensitive = newMemorySensitive,
                                )
                            }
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
                    aiMemories.take(10).forEach { m ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(m.content, style = MaterialTheme.typography.bodySmall, color = c.text)
                                MutedText("${m.memoryTier} · ${(m.confidence * 100).roundToInt()}% conf${if (m.privacySensitive) " · Local-only" else ""}")
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { editingMemory = m }, modifier = Modifier.testTag("coach_edit_mem_${m.id}")) {
                                    Icon(Icons.Outlined.Edit, contentDescription = "Correct memory", tint = c.accent)
                                }
                                IconButton(onClick = { scope.launch { vm.deleteAiMemory(m.id) } }, modifier = Modifier.testTag("coach_del_mem_${m.id}")) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete memory", tint = c.muted)
                                }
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
            LifeosCard(accentBorder = c.warnLine, stripeColor = c.warn) {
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

        // Structured AI Proposals Inbox
        if (proposals.isNotEmpty()) {
            LifeosCard(accentBorder = c.accent, backgroundColor = c.accentSoft) {
                Eyebrow("STRUCTURED AI PROPOSALS (${proposals.count { it.status == "PENDING" }} pending · ${proposals.size} total)")
                proposals.take(10).forEach { prop ->
                    val statusTone = when (prop.status) {
                        "APPROVED" -> "accent"
                        "REJECTED" -> "bad"
                        else -> if (prop.isValid) "info" else "warn"
                    }
                    LifeosCard(
                        backgroundColor = c.surface,
                        stripeColor = if (prop.status == "APPROVED") c.accent else if (prop.status == "REJECTED") c.bad else c.info,
                        testTag = "proposal_card_${prop.id}",
                    ) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            StatusPill(prop.actionType.replace("_", " "), "accent")
                            StatusPill(prop.status, statusTone)
                        }
                        Text(prop.title.ifBlank { prop.actionType }, style = MaterialTheme.typography.titleMedium, color = c.text)
                        if (prop.explanation.isNotBlank()) MutedText(prop.explanation)
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            StatusPill("Priority: ${prop.priority}", "neutral")
                            StatusPill("${prop.estimatedMinutes ?: 25}m", "info")
                            prop.dueDate?.let { StatusPill(it.take(10), "neutral") }
                        }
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

        // Conversational Chat Bubbles
        if (messages.isEmpty()) {
            LifeosCard(elevated = true) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ModuleIconBadge(Icons.Outlined.AutoAwesome, tint = c.accent, containerColor = c.accentSoft)
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Full-Context AI Coach", style = MaterialTheme.typography.titleMedium, color = c.text)
                        MutedText("Generates validated, editable proposals for goals, milestones, tasks, habits, schedules, and weekly plans.")
                    }
                }
            }
        } else {
            messages.forEach { msg ->
                if (msg.role == "user") {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                        Surface(
                            modifier = Modifier.widthIn(max = 520.dp),
                            shape = RoundedCornerShape(topStart = 18.dp, topEnd = 4.dp, bottomStart = 18.dp, bottomEnd = 18.dp),
                            color = c.accentSoft,
                            border = BorderStroke(1.dp, c.accentDim.copy(alpha = 0.5f)),
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Eyebrow("You", color = c.accent)
                                    if (msg.status == "failed") {
                                        QuietBtn("Retry", { if (consentAccepted && !sending) sendPrompt(msg.content) }, testTag = "coach_retry_${msg.id}")
                                    }
                                }
                                Text(text = msg.content, style = MaterialTheme.typography.bodyLarge, color = c.text)
                            }
                        }
                    }
                } else {
                    val (cleanContent, inlineProps) = remember(msg.content) { CoachFormat.parseActionProposals(msg.content) }
                    val parsed = remember(cleanContent) { CoachFormat.parseCoachReply(cleanContent) }
                    val hasInboxForMsg = remember(proposals, msg.id) { proposals.any { it.messageId == msg.id } }

                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                        Column(modifier = Modifier.widthIn(max = 560.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (parsed.sections.isEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(topStart = 4.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 18.dp),
                                    color = c.surface,
                                    border = BorderStroke(1.dp, c.line),
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Eyebrow("LIFEOS Coach")
                                        Text(text = parsed.intro, style = MaterialTheme.typography.bodyLarge, color = c.text)
                                    }
                                }
                            } else {
                                if (parsed.intro.isNotEmpty()) Text(parsed.intro, style = MaterialTheme.typography.bodyMedium, color = c.sub)
                                parsed.sections.forEach { sec ->
                                    val isNext = sec.kind == CoachSectionKind.NEXT
                                    LifeosCard(
                                        accentBorder = if (isNext) c.accentDim else c.line,
                                        stripeColor = if (isNext) c.accent else null,
                                        backgroundColor = if (isNext) c.focusBg else c.surface,
                                        contentPadding = PaddingValues(14.dp),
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
            }
        }

        // Composer Card
        LifeosCard(elevated = true, accentBorder = c.line) {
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
                icon = Icons.Outlined.Send,
                enabled = consentAccepted && !sending && prompt.trim().isNotEmpty(),
                onClick = { sendPrompt(prompt) },
                modifier = Modifier.fillMaxWidth(),
                testTag = "coach_send_button",
            )
            if (sending) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                    CircularProgressIndicator(color = c.accent, modifier = Modifier.size(24.dp))
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }

    previewProposal?.let { p -> CoachPreviewProposalDialog(p) { previewProposal = null } }
    editingProposal?.let { target ->
        CoachEditProposalDialog(
            target = target,
            onSave = { updated ->
                scope.launch { vm.updateAiProposal(updated) }
                editingProposal = null
            },
            onDismiss = { editingProposal = null },
        )
    }
    if (showProviderDialog) {
        CoachProviderConfigDialog(vm = vm, aiPrefs = aiPrefs, onDismiss = { showProviderDialog = false })
    }
    editingMemory?.let { mem ->
        var draftText by remember(mem) { mutableStateOf(mem.content) }
        var draftTier by remember(mem) {
            mutableStateOf(runCatching { MemoryTier.valueOf(mem.memoryTier) }.getOrDefault(MemoryTier.PREFERENCE))
        }
        AlertDialog(
            onDismissRequest = { editingMemory = null },
            containerColor = c.surface,
            title = { Text("Correct AI Memory", color = c.text) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LifeosTextField(draftText, { draftText = it }, "Memory content", singleLine = false, minLines = 2, testTag = "coach_edit_mem_input")
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MemoryTier.entries.forEach { tier ->
                            FilterChipPill(tier.label, draftTier == tier, { draftTier = tier })
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = draftText.isNotBlank(),
                    onClick = {
                        scope.launch { vm.correctAiMemory(mem, draftText.trim(), draftTier, null) }
                        editingMemory = null
                    },
                ) { Text("Save Correction", color = c.accent) }
            },
            dismissButton = { TextButton(onClick = { editingMemory = null }) { Text("Cancel", color = c.muted) } },
        )
    }
}

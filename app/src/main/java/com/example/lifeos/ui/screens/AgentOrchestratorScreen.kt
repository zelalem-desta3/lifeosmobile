package com.example.lifeos.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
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
import com.example.lifeos.domain.AgentExecutionMode
import com.example.lifeos.domain.AgentId
import com.example.lifeos.domain.DataScope
import com.example.lifeos.domain.agent.AgentToolRegistry
import com.example.lifeos.ui.components.EmptyState
import com.example.lifeos.ui.components.Eyebrow
import com.example.lifeos.ui.components.FilterChipPill
import com.example.lifeos.ui.components.LifeosCard
import com.example.lifeos.ui.components.LifeosScrollScreen
import com.example.lifeos.ui.components.LifeosTextField
import com.example.lifeos.ui.components.LifeosTopBar
import com.example.lifeos.ui.components.MetricTile
import com.example.lifeos.ui.components.MutedText
import com.example.lifeos.ui.components.PrimaryBtn
import com.example.lifeos.ui.components.SecondaryBtn
import com.example.lifeos.ui.components.StatusPill
import com.example.lifeos.ui.theme.LocalLifeosColors
import com.example.lifeos.ui.viewmodel.LifeosViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AgentOrchestratorScreen(
    vm: LifeosViewModel,
    onBack: () -> Unit,
) {
    val c = LocalLifeosColors.current
    val scope = rememberCoroutineScope()
    val perms by vm.agentPermissions.collectAsStateWithLifecycle()
    val plan by vm.latestAgentPlan.collectAsStateWithLifecycle()
    val running by vm.agentRunning.collectAsStateWithLifecycle()
    val audits by vm.agentAudits.collectAsStateWithLifecycle()
    val proposals by vm.aiProposals.collectAsStateWithLifecycle()
    val messages by vm.agentMessages.collectAsStateWithLifecycle()
    val queueState by vm.latestAgentQueueState.collectAsStateWithLifecycle()

    var objective by remember { mutableStateOf("Full council weekly strategic, devops, document, opportunity & financial audit") }
    var executionMode by remember { mutableStateOf(AgentExecutionMode.PARALLEL) }
    var showPermissions by remember { mutableStateOf(false) }

    val presets = listOf(
        "Full council weekly strategic & financial audit",
        "Career transition, opportunities & learning roadmap",
        "Stabilize habits, wellbeing, sync & devops tasks",
    )

    val totalAgents = AgentId.entries.size
    Scaffold(
        containerColor = c.bg,
        topBar = {
            LifeosTopBar(
                title = "Multi-Agent Council",
                subtitle = "${perms.enabledAgents.size}/$totalAgents specialist agents armed",
                onBack = onBack,
            )
        },
    ) { padding ->
        LifeosScrollScreen(modifier = Modifier.fillMaxSize().padding(padding), maxContentWidth = 840.dp) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile("Agents", "${perms.enabledAgents.size}/$totalAgents", icon = Icons.Outlined.Groups, accentColor = c.accent, modifier = Modifier.weight(1f))
                MetricTile("Messages", "${messages.size}", icon = Icons.Outlined.Security, accentColor = c.info, modifier = Modifier.weight(1f))
                MetricTile("Audits", "${audits.size}", icon = Icons.Outlined.History, accentColor = c.warn, modifier = Modifier.weight(1f))
            }

            LifeosCard(accentBorder = c.accentDim, stripeColor = c.accent, elevated = true) {
                Eyebrow("24-AGENT PERSONAL INTELLIGENCE WORKFORCE")
                Text(
                    "Chief Intelligence Agent delegates, validates, and coordinates all 24 domain specialists across Strategy, DevOps/Network, Documents, Opportunities, Health/Wellness, Meetings, Communications, Sync, Career, Finance, and Accountability.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.text,
                )
                LifeosTextField(
                    value = objective,
                    onValueChange = { objective = it },
                    label = "Council Objective",
                    singleLine = false,
                    minLines = 2,
                    testTag = "agent_objective_input",
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    presets.forEachIndexed { idx, p ->
                        FilterChipPill(p, false, { objective = p }, testTag = "agent_preset_$idx")
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChipPill(
                        label = "Parallel Mode",
                        selected = executionMode == AgentExecutionMode.PARALLEL,
                        onClick = { executionMode = AgentExecutionMode.PARALLEL },
                        testTag = "agent_mode_parallel",
                    )
                    FilterChipPill(
                        label = "Sequential Mode",
                        selected = executionMode == AgentExecutionMode.SEQUENTIAL,
                        onClick = { executionMode = AgentExecutionMode.SEQUENTIAL },
                        testTag = "agent_mode_sequential",
                    )
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrimaryBtn(
                        label = if (running) "Orchestrating…" else "Run Agent Council",
                        icon = Icons.Outlined.AutoAwesome,
                        enabled = !running && objective.isNotBlank(),
                        onClick = { scope.launch { vm.runMultiAgentOrchestration(objective, executionMode) } },
                        testTag = "agent_run_btn",
                    )
                    if (running) {
                        SecondaryBtn(
                            label = "Cancel",
                            icon = Icons.Outlined.Close,
                            onClick = { vm.cancelMultiAgentOrchestration() },
                            testTag = "agent_cancel_btn",
                        )
                    }
                    SecondaryBtn(
                        label = if (showPermissions) "Hide Scopes" else "Permissions",
                        icon = Icons.Outlined.Security,
                        onClick = { showPermissions = !showPermissions },
                        testTag = "agent_permissions_toggle",
                    )
                }
                if (running) CircularProgressIndicator(color = c.accent)
            }

            queueState?.let { qs ->
                LifeosCard(testTag = "agent_queue_telemetry_card") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Eyebrow("EXECUTION QUEUE TELEMETRY")
                        StatusPill(qs.status, if (qs.status == "COMPLETED") "accent" else "warn")
                    }
                    MutedText("${qs.mode.name} · ${qs.completedAgents}/${qs.totalAgents} agents · ${qs.totalDurationMs} ms · ~${qs.estimatedTokens} tokens")
                }
            }

            if (showPermissions) {
                LifeosCard(testTag = "agent_permissions_card") {
                    Eyebrow("AGENT AUTHORIZATION & DATA SCOPES")
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Allow tool action proposals", style = MaterialTheme.typography.bodyMedium, color = c.text)
                        Switch(checked = perms.allowToolProposals, onCheckedChange = { vm.updateAgentPermissions(perms.copy(allowToolProposals = it)) })
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Optional Gemini enrichment", style = MaterialTheme.typography.bodyMedium, color = c.text)
                        Switch(checked = perms.useGeminiEnrichment, onCheckedChange = { vm.updateAgentPermissions(perms.copy(useGeminiEnrichment = it)) })
                    }
                    Eyebrow("ACTIVE SPECIALIST AGENTS (${perms.enabledAgents.size}/$totalAgents)")
                    AgentId.entries.forEach { agent ->
                        val enabled = agent in perms.enabledAgents
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(agent.displayName, style = MaterialTheme.typography.titleSmall, color = c.text)
                                MutedText("${agent.responsibility} · Tools: ${AgentToolRegistry.AGENT_TOOLS[agent]?.size ?: 0}")
                            }
                            Switch(
                                checked = enabled,
                                onCheckedChange = { on ->
                                    val next = if (on) perms.enabledAgents + agent else perms.enabledAgents - agent
                                    vm.updateAgentPermissions(perms.copy(enabledAgents = next))
                                },
                            )
                        }
                    }
                    Eyebrow("AUTHORIZED DATA SCOPES")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        DataScope.entries.forEach { sc ->
                            val active = sc in perms.authorizedScopes
                            FilterChipPill(
                                label = sc.name.lowercase().replace('_', ' '),
                                selected = active,
                                onClick = {
                                    val next = if (active) perms.authorizedScopes - sc else perms.authorizedScopes + sc
                                    vm.updateAgentPermissions(perms.copy(authorizedScopes = next))
                                },
                                testTag = "scope_chip_${sc.name}",
                            )
                        }
                    }
                }
            }

            if (plan == null) {
                EmptyState(
                    "Ready to orchestrate",
                    "Run the 24-Agent Council to produce one consolidated execution plan across your authorized modules.",
                )
            } else {
                val activePlan = plan!!
                LifeosCard(accentBorder = c.accent, backgroundColor = c.accentSoft, testTag = "agent_consolidated_plan") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Eyebrow("CONSOLIDATED PLAN")
                        StatusPill(if (activePlan.usedGemini) "Gemini + Tools" else "Offline Deterministic", "accent")
                    }
                    Text(activePlan.executiveSummary, style = MaterialTheme.typography.bodyLarge, color = c.text)
                    MutedText("Mode: ${activePlan.executionMode.name} · Duration: ${activePlan.totalDurationMs} ms · Est. tokens: ${activePlan.estimatedTokens}")
                }

                Eyebrow("AGENT COLLABORATION & HANDOFFS (${activePlan.contributions.size})")
                activePlan.contributions.forEach { contrib ->
                    val isChief = contrib.agent == AgentId.CHIEF_INTELLIGENCE
                    LifeosCard(
                        accentBorder = if (isChief) c.accent else c.line,
                        stripeColor = if (isChief) c.accent else null,
                        testTag = "agent_contrib_${contrib.agent.name}",
                    ) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(contrib.agent.displayName, style = MaterialTheme.typography.titleMedium, color = c.text, modifier = Modifier.weight(1f))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (isChief) StatusPill("Coordinator", "accent")
                                StatusPill("${contrib.toolCalls.count { it.authorized }}/${contrib.toolCalls.size} tools", "info")
                            }
                        }
                        contrib.findings.forEach { f -> Text("• $f", style = MaterialTheme.typography.bodyMedium, color = c.text) }
                        contrib.handoffNotes.forEach { h -> Text("→ Handoff: $h", style = MaterialTheme.typography.bodySmall, color = c.accent) }
                    }
                }

                val councilProposals = proposals.filter { it.messageId == activePlan.runId || it.status == "PENDING" }.take(6)
                if (councilProposals.isNotEmpty()) {
                    Eyebrow("APPROVAL-GATED PROPOSALS (${councilProposals.size})")
                    councilProposals.forEach { prop ->
                        LifeosCard(accentBorder = c.accentDim) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                StatusPill(prop.actionType, "accent")
                                StatusPill(prop.status, if (prop.status == "APPROVED") "accent" else "info")
                            }
                            Text(prop.title, style = MaterialTheme.typography.titleMedium, color = c.text)
                            MutedText(prop.explanation)
                            if (prop.status == "PENDING") {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    PrimaryBtn("Approve", icon = Icons.Outlined.CheckCircle, onClick = {
                                        scope.launch {
                                            vm.approveAndExecuteAiProposal(prop)
                                                .onSuccess { vm.showMessage(it) }
                                                .onFailure { vm.showMessage(it.message ?: "Failed") }
                                        }
                                    }, testTag = "council_approve_${prop.id}")
                                    SecondaryBtn("Reject", icon = Icons.Outlined.Close, onClick = {
                                        scope.launch { vm.rejectAiProposal(prop) }
                                    })
                                }
                            }
                        }
                    }
                }
            }

            if (messages.isNotEmpty()) {
                Eyebrow("PERSISTED INTER-AGENT MESSAGE QUEUE (${messages.size})")
                messages.take(12).forEach { msg ->
                    LifeosCard(testTag = "agent_message_${msg.id}") {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${msg.fromAgent.displayName} → ${msg.toAgent.displayName}", style = MaterialTheme.typography.labelLarge, color = c.text, modifier = Modifier.weight(1f))
                            StatusPill(msg.priority.uppercase(), if (msg.priority == "high") "warn" else "info")
                        }
                        MutedText(msg.payload)
                    }
                }
            }

            if (audits.isNotEmpty()) {
                Eyebrow("AGENT TOOL AUDIT TRAIL (${audits.size})")
                audits.take(15).forEach { a ->
                    LifeosCard {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${a.agentName} · ${a.actionType}", style = MaterialTheme.typography.labelLarge, color = c.text)
                            StatusPill(a.status, if (a.authorized) "accent" else "bad")
                        }
                        MutedText("${a.inputSummary} -> ${a.outputSummary}")
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

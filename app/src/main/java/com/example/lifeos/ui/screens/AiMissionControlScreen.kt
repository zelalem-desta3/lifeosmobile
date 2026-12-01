package com.example.lifeos.ui.screens

import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.lifeos.data.db.UniversalToolExecutionEntity
import com.example.lifeos.domain.AgentId
import com.example.lifeos.domain.LifeXFeatureFlag
import com.example.lifeos.domain.UniversalToolRequest
import com.example.lifeos.ui.components.EmptyState
import com.example.lifeos.ui.components.Eyebrow
import com.example.lifeos.ui.components.FeatureFlagGuard
import com.example.lifeos.ui.components.FilterChipPill
import com.example.lifeos.ui.components.LifeosCard
import com.example.lifeos.ui.components.LifeosScrollScreen
import com.example.lifeos.ui.components.LifeosTextField
import com.example.lifeos.ui.components.LifeosTopBar
import com.example.lifeos.ui.components.MetricTile
import com.example.lifeos.ui.components.MutedText
import com.example.lifeos.ui.components.ObsidianHudCard
import com.example.lifeos.ui.components.PrimaryBtn
import com.example.lifeos.ui.components.QuietBtn
import com.example.lifeos.ui.components.SecondaryBtn
import com.example.lifeos.ui.components.SectionHeader
import com.example.lifeos.ui.components.StatusPill
import com.example.lifeos.ui.navigation.Route
import com.example.lifeos.ui.theme.LocalLifeosColors
import com.example.lifeos.ui.viewmodel.LifeosViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiMissionControlScreen(
    vm: LifeosViewModel,
    onNavigate: (Route) -> Unit,
    onBack: () -> Unit,
) {
    FeatureFlagGuard(
        vm = vm,
        flag = LifeXFeatureFlag.AI_MISSION_CONTROL,
        title = "AI Mission Control",
        onBack = onBack,
    ) {
        val c = LocalLifeosColors.current
        val scope = rememberCoroutineScope()
        val agentPerms by vm.agentPermissions.collectAsStateWithLifecycle()
        val agentRunning by vm.agentRunning.collectAsStateWithLifecycle()
        val latestPlan by vm.latestAgentPlan.collectAsStateWithLifecycle()
        val toolExecutions by vm.universalToolExecutions.collectAsStateWithLifecycle()
        val pendingProposals by vm.aiProposals.collectAsStateWithLifecycle()
        val automationExecs by vm.automationExecutions.collectAsStateWithLifecycle()
        val aiMemories by vm.aiMemories.collectAsStateWithLifecycle()
        val aiPrefs by vm.aiPlatformPrefs.collectAsStateWithLifecycle()
        val autonomyState by vm.autonomyState.collectAsStateWithLifecycle()

        var missionObjective by remember { mutableStateOf("Align today's top priorities, learning roadmap & recovery") }
        var inspectedExec by remember { mutableStateOf<UniversalToolExecutionEntity?>(null) }

        val awaitingProposals = remember(pendingProposals) { pendingProposals.filter { it.status.equals("PENDING", ignoreCase = true) } }
        val awaitingAuto = remember(automationExecs) { automationExecs.filter { it.status == "PENDING_APPROVAL" } }
        val activeExecs = remember(toolExecutions) { toolExecutions.filter { it.status == "RUNNING" } }

        Scaffold(
            containerColor = c.bg,
            topBar = {
                LifeosTopBar(
                    title = "AI Mission Control",
                    subtitle = "${agentPerms.enabledAgents.size}/${AgentId.entries.size} agents · Autonomy L${autonomyState.level.levelIndex}",
                    onBack = onBack,
                )
            },
        ) { padding ->
            LifeosScrollScreen(modifier = Modifier.fillMaxSize().padding(padding), maxContentWidth = 860.dp) {
                // Tactical JARVIS-style HUD Top Telemetry
                ObsidianHudCard(glowColor = Color(0xFF38BDF8), testTag = "mc_hud_overview") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Eyebrow("AI CORE MISSION CONTROL", color = Color(0xFF38BDF8))
                        StatusPill(
                            label = when {
                                autonomyState.emergencyStopped -> "EMERGENCY STOP"
                                autonomyState.globalPaused -> "PAUSED"
                                agentRunning -> "EXECUTING"
                                else -> "SYSTEM OPTIMAL"
                            },
                            tone = if (autonomyState.emergencyStopped) "bad" else if (agentRunning) "warn" else "accent",
                        )
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetricTile("Agents Armed", "${agentPerms.enabledAgents.size}", accentColor = Color(0xFF38BDF8), modifier = Modifier.weight(1f))
                        MetricTile("Tool Runs", "${toolExecutions.size}", icon = Icons.Outlined.Terminal, accentColor = Color(0xFF3EE6A0), modifier = Modifier.weight(1f))
                        MetricTile("Memories", "${aiMemories.size}", icon = Icons.Outlined.Memory, accentColor = Color(0xFFA78BFA), modifier = Modifier.weight(1f))
                    }
                    Text(
                        "Active LLM Provider: ${aiPrefs.activeProviderId} · Pending Approvals: ${awaitingProposals.size + awaitingAuto.size}",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (c.isDark) Color(0xFFC5D7ED) else c.sub,
                    )
                    LifeosTextField(
                        value = missionObjective,
                        onValueChange = { missionObjective = it },
                        label = "Deploy Council Mission",
                        singleLine = false,
                        minLines = 2,
                        testTag = "mc_objective_input",
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PrimaryBtn(
                            label = if (agentRunning) "Running Mission…" else "Deploy Agents",
                            icon = Icons.Outlined.PlayArrow,
                            enabled = !agentRunning && !autonomyState.emergencyStopped && missionObjective.isNotBlank(),
                            onClick = { scope.launch { vm.runMultiAgentOrchestration(missionObjective) } },
                            testTag = "mc_deploy_agents_btn",
                        )
                        SecondaryBtn(
                            label = "Execute Diagnostics Tool",
                            icon = Icons.Outlined.Terminal,
                            onClick = {
                                scope.launch {
                                    vm.executeUniversalTool(
                                        UniversalToolRequest(
                                            toolId = "task.list_ranked",
                                            callerType = "AGENT",
                                            callerId = "mission_control",
                                            params = mapOf("limit" to "5"),
                                        ),
                                    )
                                }
                            },
                            testTag = "mc_run_tool_btn",
                        )
                        QuietBtn("Voice", onClick = { onNavigate(Route.VoiceAssistant) }, testTag = "mc_open_voice_btn")
                    }
                }

                // Active Specialist Agents Matrix
                SectionHeader("Agent Fleet Status", subtitle = "Tap Council to configure scopes")
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AgentId.entries.take(8).forEach { agent ->
                        val enabled = agent in agentPerms.enabledAgents
                        val agentReport = latestPlan?.contributions?.firstOrNull { it.agent == agent }
                        FilterChipPill(
                            label = "${agent.displayName.removeSuffix(" Agent")}: ${
                                when {
                                    !enabled -> "Off"
                                    agentRunning -> "Active"
                                    agentReport != null -> "Completed"
                                    else -> "Standby"
                                }
                            }",
                            selected = enabled,
                            onClick = { onNavigate(Route.AgentOrchestrator) },
                            testTag = "mc_agent_chip_${agent.name}",
                        )
                    }
                }

                // Pending Approvals Queue (Proposals + Automation Approvals)
                if (awaitingProposals.isNotEmpty() || awaitingAuto.isNotEmpty()) {
                    SectionHeader("Awaiting Human Approval", subtitle = "${awaitingProposals.size + awaitingAuto.size} pending")
                    awaitingProposals.forEach { prop ->
                        LifeosCard(accentBorder = c.warn, stripeColor = c.warn, testTag = "mc_proposal_${prop.id}") {
                            Eyebrow("AI PROPOSAL · ${prop.actionType.uppercase()}")
                            Text(prop.title, style = MaterialTheme.typography.titleSmall, color = c.text)
                            MutedText(prop.explanation)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                PrimaryBtn("Approve", icon = Icons.Outlined.CheckCircle, onClick = { scope.launch { vm.approveAndExecuteAiProposal(prop) } }, testTag = "mc_approve_prop_${prop.id}")
                                SecondaryBtn("Reject", icon = Icons.Outlined.Close, onClick = { scope.launch { vm.rejectAiProposal(prop) } }, testTag = "mc_reject_prop_${prop.id}")
                            }
                        }
                    }
                    awaitingAuto.forEach { exec ->
                        LifeosCard(accentBorder = c.warn, stripeColor = c.warn, testTag = "mc_auto_approval_${exec.id}") {
                            Eyebrow("WORKFLOW APPROVAL")
                            Text("Workflow ${exec.workflowId}", style = MaterialTheme.typography.titleSmall, color = c.text)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                PrimaryBtn("Approve", onClick = { scope.launch { vm.approveAutomationExecution(exec.id) } })
                                SecondaryBtn("Reject", onClick = { scope.launch { vm.rejectAutomationExecution(exec.id) } })
                            }
                        }
                    }
                }

                // Live Universal Tool Executions with Inspect & Cancel
                SectionHeader(
                    title = "Tool Execution Telemetry",
                    subtitle = "${activeExecs.size} active · ${toolExecutions.size} total",
                )
                if (toolExecutions.isEmpty()) {
                    EmptyState("No tool runs logged yet", "Tap Execute Diagnostics Tool or Deploy Agents to inspect real tool telemetry.", Icons.Outlined.Terminal)
                } else {
                    toolExecutions.take(10).forEach { exec ->
                        val tone = when (exec.status) {
                            "SUCCEEDED" -> "accent"
                            "RUNNING" -> "info"
                            "DENIED", "FAILED" -> "bad"
                            else -> "warn"
                        }
                        LifeosCard(
                            stripeColor = when (tone) {
                                "accent" -> c.accent
                                "info" -> c.info
                                "bad" -> c.bad
                                else -> c.warn
                            },
                            testTag = "mc_tool_exec_${exec.id}",
                        ) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("${exec.toolId} (${exec.callerType})", style = MaterialTheme.typography.titleSmall, color = c.text, modifier = Modifier.weight(1f))
                                StatusPill(exec.status, tone)
                            }
                            if (exec.outputSummary.isNotBlank()) {
                                MutedText(exec.outputSummary.take(120))
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                SecondaryBtn("Inspect", onClick = { inspectedExec = exec }, testTag = "mc_inspect_${exec.id}")
                                if (exec.status == "RUNNING") {
                                    SecondaryBtn("Cancel", icon = Icons.Outlined.Cancel, onClick = { scope.launch { vm.cancelUniversalTool(exec.id) } }, testTag = "mc_cancel_${exec.id}")
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }

        inspectedExec?.let { ex ->
            AlertDialog(
                onDismissRequest = { inspectedExec = null },
                containerColor = c.surface,
                title = { Text("${ex.toolId} · ${ex.status}", style = MaterialTheme.typography.titleMedium, color = c.text) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Caller: ${ex.callerType} (${ex.callerId})", style = MaterialTheme.typography.bodySmall, color = c.sub)
                        Text("Authorized: ${ex.authorized} · Duration: ${ex.durationMs}ms", style = MaterialTheme.typography.bodySmall, color = c.sub)
                        if (ex.inputSummary.isNotBlank()) Text("Input: ${ex.inputSummary}", style = MaterialTheme.typography.bodySmall, color = c.text)
                        if (ex.outputSummary.isNotBlank()) Text("Output: ${ex.outputSummary}", style = MaterialTheme.typography.bodySmall, color = c.text)
                        if (ex.errorMessage.isNotBlank()) Text("Error: ${ex.errorMessage}", style = MaterialTheme.typography.bodySmall, color = c.badText)
                    }
                },
                confirmButton = {
                    TextButton(onClick = { inspectedExec = null }) { Text("Close", color = c.accent) }
                },
            )
        }
    }
}

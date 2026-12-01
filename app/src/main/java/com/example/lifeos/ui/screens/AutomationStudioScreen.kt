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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PendingActions
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.lifeos.domain.AutomationAction
import com.example.lifeos.domain.AutomationActionType
import com.example.lifeos.domain.AutomationCondition
import com.example.lifeos.domain.AutomationConditionType
import com.example.lifeos.domain.AutomationDryRunResult
import com.example.lifeos.domain.AutomationTriggerEvent
import com.example.lifeos.domain.AutomationTriggerType
import com.example.lifeos.domain.AutonomyLevel
import com.example.lifeos.domain.LifeXFeatureFlag
import com.example.lifeos.domain.automation.AutomationEvaluator
import com.example.lifeos.domain.lifex.AutomationMarketplaceCatalog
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
import com.example.lifeos.ui.components.SectionHeader
import com.example.lifeos.ui.components.StatusPill
import com.example.lifeos.ui.theme.LocalLifeosColors
import com.example.lifeos.ui.viewmodel.LifeosViewModel
import kotlinx.coroutines.launch
import java.util.UUID

@Composable
fun AutomationStudioScreen(
    vm: LifeosViewModel,
    onBack: () -> Unit,
) {
    val c = LocalLifeosColors.current
    val scope = rememberCoroutineScope()
    val workflows by vm.automationWorkflows.collectAsStateWithLifecycle()
    val executions by vm.automationExecutions.collectAsStateWithLifecycle()
    val emergencyKilled by vm.automationEmergencyDisabled.collectAsStateWithLifecycle()
    val autonomyState by vm.autonomyState.collectAsStateWithLifecycle()
    val featureFlags by vm.featureFlagsX.collectAsStateWithLifecycle()

    var showBuilder by remember { mutableStateOf(false) }
    var dryRunResult by remember { mutableStateOf<AutomationDryRunResult?>(null) }

    val pendingApprovals = remember(executions) { executions.filter { it.status == "PENDING_APPROVAL" } }
    val retryCount = remember(executions) { executions.count { it.status == "RETRY_WAIT" } }
    val enabledCount = remember(workflows) { workflows.count { it.enabled } }

    Scaffold(
        containerColor = c.bg,
        topBar = {
            LifeosTopBar(
                title = "Automation Studio",
                subtitle = if (emergencyKilled) "Kill switch active — halted" else "$enabledCount armed workflow${if (enabledCount == 1) "" else "s"}",
                onBack = onBack,
                actions = {
                    IconButton(onClick = { showBuilder = true }, modifier = Modifier.testTag("auto_add_workflow_btn")) {
                        Icon(Icons.Outlined.Add, contentDescription = "New Workflow", tint = c.accent)
                    }
                },
            )
        },
    ) { padding ->
        LifeosScrollScreen(modifier = Modifier.fillMaxSize().padding(padding), maxContentWidth = 840.dp) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile("Workflows", "${workflows.size}", icon = Icons.Outlined.Bolt, accentColor = c.info, modifier = Modifier.weight(1f))
                MetricTile("Armed", "$enabledCount", icon = Icons.Outlined.Shield, accentColor = if (emergencyKilled) c.bad else c.accent, modifier = Modifier.weight(1f))
                MetricTile("Approvals", "${pendingApprovals.size}", icon = Icons.Outlined.PendingActions, accentColor = if (pendingApprovals.isNotEmpty()) c.warn else c.muted, modifier = Modifier.weight(1f))
            }

            LifeosCard(
                accentBorder = if (emergencyKilled) c.bad else c.accentDim,
                backgroundColor = if (emergencyKilled) c.badBg else c.surface,
                stripeColor = if (emergencyKilled) c.bad else c.accent,
                testTag = "auto_emergency_card",
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        ModuleIconBadge(
                            icon = Icons.Outlined.Shield,
                            tint = if (emergencyKilled) c.badText else c.accent,
                            containerColor = if (emergencyKilled) c.badBg else c.accentSoft,
                        )
                        Column(Modifier.weight(1f)) {
                            Eyebrow(if (emergencyKilled) "EMERGENCY KILL SWITCH ACTIVE" else "GLOBAL SAFETY GUARD", color = if (emergencyKilled) c.badText else c.accent)
                            Text(
                                if (emergencyKilled) "All automated triggers and scheduled retries are halted." else "Automation engine armed with loop protection and emergency kill switch.",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.text,
                            )
                        }
                    }
                    Switch(
                        checked = emergencyKilled || autonomyState.emergencyStopped,
                        onCheckedChange = { stopped ->
                            scope.launch { vm.setAutomationEmergencyDisabled(stopped) }
                            vm.setAutonomyEmergencyStop(stopped)
                        },
                        modifier = Modifier.testTag("auto_emergency_switch"),
                    )
                }
            }

            LifeosCard(accentBorder = c.accentDim, testTag = "auto_autonomy_control_card") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Eyebrow("AUTONOMY CONTROL PLANE (L0–L4)")
                    StatusPill(
                        label = if (autonomyState.globalPaused) "PAUSED" else autonomyState.level.label,
                        tone = if (autonomyState.globalPaused) "warn" else "accent",
                    )
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AutonomyLevel.entries.forEach { lvl ->
                        FilterChipPill(
                            label = "L${lvl.levelIndex}",
                            selected = autonomyState.level == lvl,
                            onClick = { vm.setAutonomyLevel(lvl) },
                            testTag = "auto_level_${lvl.name}",
                        )
                    }
                }
                Text(autonomyState.level.description, style = MaterialTheme.typography.bodySmall, color = c.sub)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Global Autonomy Pause (hold background execution)", style = MaterialTheme.typography.bodySmall, color = c.text, modifier = Modifier.weight(1f))
                    Switch(
                        checked = autonomyState.globalPaused,
                        onCheckedChange = { vm.setAutonomyGlobalPause(it) },
                        modifier = Modifier.testTag("auto_global_pause_switch"),
                    )
                }
            }

            LifeosCard(accentBorder = c.accentDim) {
                Eyebrow("PERSISTENT WORKFLOW ENGINE")
                Text(
                    "Triggers, conditions, and actions with unique execution IDs, deduplication, loop protection, retry/backoff, versioning, dry-run, and permission gating.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.text,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrimaryBtn("Create Workflow", icon = Icons.Outlined.Add, onClick = { showBuilder = true }, testTag = "auto_create_btn")
                    SecondaryBtn(
                        label = "Run Retries ($retryCount)",
                        icon = Icons.Outlined.Refresh,
                        onClick = {
                            scope.launch {
                                val n = vm.retryDueAutomations()
                                vm.showMessage("Processed $n due automation retry(ies).")
                            }
                        },
                        testTag = "auto_retry_btn",
                    )
                }
            }

            if (pendingApprovals.isNotEmpty()) {
                SectionHeader("Awaiting Approval", subtitle = "${pendingApprovals.size} queued")
                pendingApprovals.forEach { exec ->
                    val wfName = workflows.firstOrNull { it.id == exec.workflowId }?.name ?: "Workflow"
                    LifeosCard(accentBorder = c.warnLine, stripeColor = c.warn, testTag = "auto_pending_${exec.id}") {
                        Text(wfName, style = MaterialTheme.typography.titleMedium, color = c.text)
                        MutedText("Event: ${exec.triggerEventId} · Status: ${exec.status}")
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PrimaryBtn("Approve", icon = Icons.Outlined.CheckCircle, onClick = {
                                scope.launch {
                                    vm.approveAutomationExecution(exec.id)
                                        .onSuccess { vm.showMessage("Executed: ${it.resultSummary}") }
                                        .onFailure { vm.showMessage(it.message ?: "Failed") }
                                }
                            }, testTag = "auto_approve_${exec.id}")
                            SecondaryBtn("Reject", icon = Icons.Outlined.Close, onClick = {
                                scope.launch { vm.rejectAutomationExecution(exec.id) }
                            }, testTag = "auto_reject_${exec.id}")
                            QuietBtn("Cancel", color = c.badText, onClick = {
                                scope.launch { vm.cancelAutomationExecution(exec.id) }
                            }, testTag = "auto_cancel_${exec.id}")
                        }
                    }
                }
            }

            SectionHeader("Workflows", subtitle = "${workflows.size} configured")
            if (workflows.isEmpty()) {
                EmptyState("No workflows", "Tap Create Workflow to automate task follow-ups, briefings, and habit recovery.")
            } else {
                workflows.forEach { wf ->
                    val conditions = AutomationEvaluator.decodeConditions(wf.conditionsJson)
                    val actions = AutomationEvaluator.decodeActions(wf.actionsJson)
                    LifeosCard(
                        stripeColor = if (wf.enabled && !emergencyKilled) c.accent else c.warn,
                        testTag = "auto_wf_${wf.id}",
                    ) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(wf.name, style = MaterialTheme.typography.titleMedium, color = c.text)
                                MutedText(wf.description.ifBlank { "Trigger: ${wf.triggerType}" })
                            }
                            Switch(
                                checked = wf.enabled,
                                onCheckedChange = { scope.launch { vm.toggleAutomationWorkflow(wf, enabled = it) } },
                                modifier = Modifier.testTag("auto_toggle_${wf.id}"),
                            )
                        }
                        // Visual [Trigger] -> [Condition] -> [Action] Pipeline
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            StatusPill("v${wf.version}", "neutral")
                            StatusPill(wf.triggerType, "accent")
                            Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = null, tint = c.muted, modifier = Modifier.size(14.dp))
                            StatusPill(
                                label = if (conditions.isEmpty()) "Always" else "${conditions.size} cond",
                                tone = if (conditions.isEmpty()) "neutral" else "info",
                            )
                            Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = null, tint = c.muted, modifier = Modifier.size(14.dp))
                            StatusPill(
                                label = actions.firstOrNull()?.type?.label ?: "${actions.size} action",
                                tone = "info",
                            )
                            if (wf.requireApproval) StatusPill("Approval Gate", "warn")
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("User permission granted", style = MaterialTheme.typography.bodySmall, color = c.sub)
                            Switch(
                                checked = wf.userPermitted,
                                onCheckedChange = { scope.launch { vm.toggleAutomationWorkflow(wf, userPermitted = it) } },
                                modifier = Modifier.testTag("auto_perm_${wf.id}"),
                            )
                        }
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SecondaryBtn(
                                label = "Test Trigger",
                                icon = Icons.Outlined.PlayArrow,
                                onClick = {
                                    scope.launch {
                                        val res = vm.triggerAutomationEvent(
                                            AutomationTriggerEvent(
                                                eventId = "manual_${UUID.randomUUID()}",
                                                triggerType = runCatching { enumValueOf<AutomationTriggerType>(wf.triggerType) }.getOrDefault(AutomationTriggerType.TASK_COMPLETED),
                                                sourceTitle = "Manual Studio Test",
                                                priority = "high",
                                                transactionAmount = 500.0,
                                            ),
                                        )
                                        vm.showMessage("Triggered ${res.size} workflow run(s).")
                                    }
                                },
                                testTag = "auto_test_${wf.id}",
                            )
                            QuietBtn(
                                label = "Dry Run",
                                onClick = {
                                    scope.launch { dryRunResult = vm.dryRunAutomationWorkflow(wf) }
                                },
                                testTag = "auto_dryrun_${wf.id}",
                            )
                            QuietBtn("Delete", color = c.badText, icon = Icons.Outlined.DeleteOutline, onClick = {
                                scope.launch { vm.deleteAutomationWorkflow(wf.id) }
                            })
                        }
                    }
                }
            }

            if (featureFlags.isEnabled(LifeXFeatureFlag.AUTOMATION_MARKETPLACE)) {
                val installedIds = remember(workflows) { workflows.map { it.id }.toSet() }
                SectionHeader("Automation Marketplace", subtitle = "${AutomationMarketplaceCatalog.templates.size} ready templates")
                Column(
                    modifier = Modifier.fillMaxWidth().testTag("auto_marketplace_section"),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AutomationMarketplaceCatalog.templates.forEach { tpl ->
                        val isInstalled = "mkt_${tpl.id}" in installedIds
                        LifeosCard(accentBorder = if (isInstalled) c.accent else c.line, testTag = "auto_tpl_${tpl.id}") {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                StatusPill(tpl.category, "info")
                                StatusPill(if (isInstalled) "Installed" else if (tpl.requireApproval) "Approval Gated" else "Instant", if (isInstalled) "accent" else "neutral")
                            }
                            Text(tpl.title, style = MaterialTheme.typography.titleSmall, color = c.text)
                            Text(tpl.description, style = MaterialTheme.typography.bodySmall, color = c.sub)
                            MutedText("Why: ${tpl.recommendedReason}")
                            SecondaryBtn(
                                label = if (isInstalled) "Reinstall Template" else "Install Workflow",
                                icon = Icons.Outlined.Add,
                                onClick = { scope.launch { vm.installMarketplaceWorkflow(tpl) } },
                                testTag = "auto_install_${tpl.id}",
                            )
                        }
                    }
                }
            }

            Eyebrow("EXECUTION LOGS (${executions.size})")
            if (executions.isEmpty()) {
                MutedText("No executions recorded yet.")
            } else {
                executions.take(25).forEach { ex ->
                    val tone = when (ex.status) {
                        "SUCCEEDED" -> "accent"
                        "FAILED", "CANCELLED" -> "bad"
                        "RETRY_WAIT", "PENDING_APPROVAL", "RUNNING" -> "warn"
                        else -> "neutral"
                    }
                    LifeosCard(testTag = "auto_exec_${ex.id}") {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(workflows.firstOrNull { it.id == ex.workflowId }?.name ?: ex.workflowId.take(8), style = MaterialTheme.typography.labelLarge, color = c.text)
                            StatusPill("${ex.status} (try ${ex.attempts}/${ex.maxAttempts})", tone)
                        }
                        if (ex.resultSummary.isNotBlank()) MutedText(ex.resultSummary)
                        if (ex.errorMessage.isNotBlank()) Text(ex.errorMessage, style = MaterialTheme.typography.bodySmall, color = c.badText)
                        if (ex.status in listOf("PENDING_APPROVAL", "RETRY_WAIT", "RUNNING")) {
                            QuietBtn("Cancel Execution", color = c.badText, onClick = {
                                scope.launch { vm.cancelAutomationExecution(ex.id) }
                            }, testTag = "auto_exec_cancel_${ex.id}")
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    dryRunResult?.let { dry ->
        AlertDialog(
            onDismissRequest = { dryRunResult = null },
            containerColor = c.surface,
            title = { Text("Dry-Run Simulation (v${dry.version})", color = c.text, modifier = Modifier.testTag("auto_dryrun_dialog")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(dry.workflowName, style = MaterialTheme.typography.titleMedium, color = c.text)
                    StatusPill(if (!dry.emergencyKilled && dry.conditionsMatched && dry.workflowEnabled && dry.userPermitted) "WOULD EXECUTE" else "BLOCKED / NO-OP", if (!dry.emergencyKilled && dry.conditionsMatched) "accent" else "warn")
                    MutedText("Emergency Kill: ${dry.emergencyKilled} · Enabled: ${dry.workflowEnabled} · Permitted: ${dry.userPermitted}")
                    MutedText("Conditions Match: ${dry.conditionsMatched} · Daily Cap OK: ${dry.withinDailyCap} · Loop Safe: ${dry.loopSafe}")
                    Text(dry.summary, style = MaterialTheme.typography.bodyMedium, color = c.text)
                    dry.simulatedActions.forEach { act ->
                        Text("• Simulated: $act", style = MaterialTheme.typography.bodySmall, color = c.sub)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { dryRunResult = null }) { Text("Close", color = c.accent) } },
        )
    }

    if (showBuilder) {
        var name by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        var trigger by remember { mutableStateOf(AutomationTriggerType.TASK_COMPLETED) }
        var condType by remember { mutableStateOf<AutomationConditionType?>(null) }
        var condVal by remember { mutableStateOf("high") }
        var actionType by remember { mutableStateOf(AutomationActionType.CREATE_TASK) }
        var actionTitle by remember { mutableStateOf("") }
        var requireApproval by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showBuilder = false },
            containerColor = c.surface,
            title = { Text("Build Automation Workflow", color = c.text) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LifeosTextField(name, { name = it }, "Workflow name", placeholder = "e.g. Post-task debrief")
                    LifeosTextField(desc, { desc = it }, "Description")
                    Eyebrow("TRIGGER")
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AutomationTriggerType.entries.forEach { t ->
                            FilterChipPill(t.label, trigger == t, { trigger = t })
                        }
                    }
                    Eyebrow("OPTIONAL CONDITION")
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChipPill("None", condType == null, { condType = null })
                        AutomationConditionType.entries.forEach { ct ->
                            FilterChipPill(ct.label, condType == ct, { condType = ct })
                        }
                    }
                    if (condType != null) {
                        LifeosTextField(condVal, { condVal = it }, "Condition value")
                    }
                    Eyebrow("ACTION")
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AutomationActionType.entries.forEach { at ->
                            FilterChipPill(at.label, actionType == at, { actionType = at })
                        }
                    }
                    LifeosTextField(actionTitle, { actionTitle = it }, "Action title / message")
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Require manual approval", style = MaterialTheme.typography.bodySmall, color = c.text)
                        Switch(checked = requireApproval, onCheckedChange = { requireApproval = it })
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = name.isNotBlank(),
                    onClick = {
                        val conds = condType?.let { listOf(AutomationCondition(it, condVal.trim())) } ?: emptyList()
                        val acts = listOf(AutomationAction(type = actionType, title = actionTitle.trim().ifBlank { name.trim() }))
                        scope.launch {
                            vm.saveAutomationWorkflow(
                                name = name,
                                description = desc,
                                triggerType = trigger,
                                conditions = conds,
                                actions = acts,
                                requireApproval = requireApproval,
                            )
                        }
                        showBuilder = false
                    },
                ) { Text("Save Workflow", color = c.accent) }
            },
            dismissButton = { TextButton(onClick = { showBuilder = false }) { Text("Cancel", color = c.muted) } },
        )
    }
}

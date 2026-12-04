package com.example.lifeos.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.lifeos.domain.AiPlatformPrefs
import com.example.lifeos.domain.AiProposal
import com.example.lifeos.domain.AiProviderConfig
import com.example.lifeos.domain.AiProviderType
import com.example.lifeos.ui.components.Eyebrow
import com.example.lifeos.ui.components.FilterChipPill
import com.example.lifeos.ui.components.LifeosTextField
import com.example.lifeos.ui.components.MutedText
import com.example.lifeos.ui.components.SecondaryBtn
import com.example.lifeos.ui.theme.LocalLifeosColors
import com.example.lifeos.ui.viewmodel.LifeosViewModel
import kotlinx.coroutines.launch

@Composable
internal fun CoachPreviewProposalDialog(
    proposal: AiProposal,
    onDismiss: () -> Unit,
) {
    val c = LocalLifeosColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surfaceElevated,
        title = { Text("Proposal Preview", style = MaterialTheme.typography.titleLarge, color = c.text) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Action: ${proposal.actionType}", color = c.accent, style = MaterialTheme.typography.labelMedium)
                Text("Title: ${proposal.title}", color = c.text, style = MaterialTheme.typography.titleMedium)
                if (proposal.explanation.isNotBlank()) MutedText("Why: ${proposal.explanation}")
                MutedText("Priority: ${proposal.priority} · Due/Target: ${proposal.dueDate ?: proposal.targetDate ?: "Default"} · Est: ${proposal.estimatedMinutes ?: 25}m")
                MutedText("Source: ${proposal.sourceContext}")
                MutedText("Validation: ${if (proposal.isValid) "Valid" else proposal.validationErrors.joinToString()}")
                if (proposal.tasksBatch.isNotEmpty()) {
                    Eyebrow("BATCH TASKS (${proposal.tasksBatch.size})")
                    proposal.tasksBatch.forEach { t -> MutedText("• ${t.title} (${t.priority}, ${t.estimatedMinutes ?: 25}m)") }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close", color = c.accent) } },
    )
}

@Composable
internal fun CoachEditProposalDialog(
    target: AiProposal,
    onSave: (AiProposal) -> Unit,
    onDismiss: () -> Unit,
) {
    val c = LocalLifeosColors.current
    var editTitle by remember(target.id) { mutableStateOf(target.title) }
    var editExplanation by remember(target.id) { mutableStateOf(target.explanation) }
    var editPriority by remember(target.id) { mutableStateOf(target.priority) }
    var editDate by remember(target.id) { mutableStateOf(target.dueDate ?: target.targetDate.orEmpty()) }
    var editMinutes by remember(target.id) { mutableStateOf((target.estimatedMinutes ?: 25).toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surfaceElevated,
        title = { Text("Edit AI Proposal", style = MaterialTheme.typography.titleLarge, color = c.text) },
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
                onSave(
                    target.copy(
                        title = editTitle.trim(),
                        explanation = editExplanation.trim(),
                        priority = editPriority,
                        dueDate = cleanDate,
                        targetDate = cleanDate,
                        estimatedMinutes = mins,
                    ),
                )
            }) { Text("Save", color = c.accent) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = c.muted) } },
    )
}

@Composable
internal fun CoachProviderConfigDialog(
    vm: LifeosViewModel,
    aiPrefs: AiPlatformPrefs,
    onDismiss: () -> Unit,
) {
    val c = LocalLifeosColors.current
    val scope = rememberCoroutineScope()
    var targetProviderId by remember { mutableStateOf("openai_custom") }
    val customProv = aiPrefs.providers.firstOrNull { it.id == targetProviderId } ?: AiProviderConfig(
        id = targetProviderId,
        type = if (targetProviderId == "anthropic_claude") AiProviderType.ANTHROPIC else AiProviderType.OPENAI_COMPATIBLE,
        displayName = if (targetProviderId == "anthropic_claude") "Anthropic Claude" else "OpenAI-Compatible / Local LLM",
        baseUrl = if (targetProviderId == "anthropic_claude") "https://api.anthropic.com/v1" else "https://api.openai.com/v1",
        model = if (targetProviderId == "anthropic_claude") "claude-3-5-haiku-latest" else "gpt-4o-mini",
    )
    var baseUrlInput by remember(targetProviderId, customProv) { mutableStateOf(customProv.baseUrl) }
    var modelInput by remember(targetProviderId, customProv) { mutableStateOf(customProv.model) }
    var apiKeyInput by remember(targetProviderId) { mutableStateOf("") }
    var fallbackEnabled by remember(aiPrefs) { mutableStateOf(aiPrefs.enableFallbackChain) }
    var toolCallingEnabled by remember(aiPrefs) { mutableStateOf(aiPrefs.enableStructuredToolCalling) }
    var testStatus by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surfaceElevated,
        title = { Text("Configure AI Platform & Providers", style = MaterialTheme.typography.titleLarge, color = c.text) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChipPill("OpenAI / Local", targetProviderId == "openai_custom", { targetProviderId = "openai_custom" })
                    FilterChipPill("Anthropic Claude", targetProviderId == "anthropic_claude", { targetProviderId = "anthropic_claude" })
                }
                LifeosTextField(baseUrlInput, { baseUrlInput = it }, "Provider Base URL", testTag = "coach_provider_baseurl_input")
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
                        val hasExisting = aiPrefs.providers.any { it.id == customProv.id }
                        val updatedList = if (hasExisting) {
                            aiPrefs.providers.map { p ->
                                if (p.id == customProv.id) p.copy(baseUrl = baseUrlInput.trim(), model = modelInput.trim(), enabled = true) else p
                            }
                        } else {
                            aiPrefs.providers + customProv.copy(baseUrl = baseUrlInput.trim(), model = modelInput.trim(), enabled = true)
                        }
                        vm.saveAiPlatformPrefs(
                            aiPrefs.copy(
                                enableFallbackChain = fallbackEnabled,
                                enableStructuredToolCalling = toolCallingEnabled,
                                providers = updatedList,
                            ),
                        )
                    }
                    onDismiss()
                },
                modifier = Modifier.testTag("coach_provider_save_btn"),
            ) { Text("Save", color = c.accent) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = c.muted) } },
    )
}

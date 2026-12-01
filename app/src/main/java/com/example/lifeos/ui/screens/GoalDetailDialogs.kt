package com.example.lifeos.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.lifeos.domain.Milestone
import com.example.lifeos.ui.components.LifeosTextField
import com.example.lifeos.ui.components.MutedText
import com.example.lifeos.ui.theme.LocalLifeosColors

@Composable
internal fun GoalCompleteDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
    error: String?,
) {
    val c = LocalLifeosColors.current
    var reason by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        title = { Text("Complete Goal with Evidence", color = c.text) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MutedText("Completing a goal requires written completion evidence.")
                LifeosTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = "Completion evidence",
                    singleLine = false,
                    minLines = 2,
                    testTag = "goal_complete_reason_input",
                )
                if (error != null) Text(error, color = c.badText)
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(reason) }) { Text("Complete", color = c.accent) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = c.muted) }
        },
    )
}

@Composable
internal fun GoalMilestoneEditDialog(
    milestone: Milestone,
    onDismiss: () -> Unit,
    onSave: (title: String, targetDate: String?) -> Unit,
) {
    val c = LocalLifeosColors.current
    var title by remember(milestone.id) { mutableStateOf(milestone.title) }
    var targetDate by remember(milestone.id) { mutableStateOf(milestone.targetDate.orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        title = { Text("Edit Milestone", color = c.text) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LifeosTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = "Milestone title *",
                    testTag = "milestone_edit_title",
                )
                LifeosTextField(
                    value = targetDate,
                    onValueChange = { targetDate = it },
                    label = "Target date (YYYY-MM-DD)",
                    placeholder = "Optional",
                    testTag = "milestone_edit_date",
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = title.trim().isNotEmpty(),
                onClick = { onSave(title.trim(), targetDate.trim().takeIf { it.isNotEmpty() }) },
                modifier = Modifier.testTag("milestone_edit_save"),
            ) { Text("Save", color = c.accent) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = c.muted) }
        },
        modifier = Modifier.testTag("milestone_edit_dialog"),
    )
}

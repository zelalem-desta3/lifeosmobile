package com.example.lifeos.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.lifeos.domain.Habit
import com.example.lifeos.domain.HabitLog
import com.example.lifeos.ui.components.DatePickerField
import com.example.lifeos.ui.components.FilterChipPill
import com.example.lifeos.ui.components.LifeosCard
import com.example.lifeos.ui.components.LifeosTextField
import com.example.lifeos.ui.components.MutedText
import com.example.lifeos.ui.components.StatusPill
import com.example.lifeos.ui.theme.LocalLifeosColors
import java.time.LocalDate

@Composable
fun HabitDelayDialog(
    habit: Habit,
    onConfirm: (untilDate: String, reason: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val c = LocalLifeosColors.current
    var untilDate by remember(habit.id) { mutableStateOf(LocalDate.now().plusDays(1).toString()) }
    var reason by remember(habit.id) { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        title = { Text("Delay Habit Plan", color = c.text) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                MutedText("Pause \"${habit.title}\" intentionally so your streak stays protected during travel, illness, or recovery.")
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChipPill("Tomorrow", untilDate == LocalDate.now().plusDays(1).toString(), { untilDate = LocalDate.now().plusDays(1).toString() })
                    FilterChipPill("+3 Days", untilDate == LocalDate.now().plusDays(3).toString(), { untilDate = LocalDate.now().plusDays(3).toString() })
                    FilterChipPill("+1 Week", untilDate == LocalDate.now().plusDays(7).toString(), { untilDate = LocalDate.now().plusDays(7).toString() })
                }
                DatePickerField(value = untilDate, onChange = { untilDate = it }, label = "Resume on date")
                LifeosTextField(value = reason, onValueChange = { reason = it }, label = "Reason (optional)", placeholder = "Travel, recovery, sprint crunch…")
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(untilDate.ifBlank { LocalDate.now().plusDays(1).toString() }, reason) }) {
                Text("Delay Plan", color = c.accent)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = c.muted) } },
    )
}

@Composable
fun HabitHistoryDialog(
    habit: Habit,
    logs: List<HabitLog>,
    onDismiss: () -> Unit,
) {
    val c = LocalLifeosColors.current
    val sorted = remember(habit.id, logs) {
        logs.filter { it.habitId == habit.id }.sortedByDescending { it.dateKey }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        title = { Text("History · ${habit.title}", color = c.text) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                MutedText("${sorted.size} persisted check-in record(s). Historical logs remain intact even if cadence edits.")
                if (sorted.isEmpty()) {
                    MutedText("No completions logged yet.")
                } else {
                    sorted.take(30).forEach { log ->
                        LifeosCard(backgroundColor = c.surface2) {
                            Row(horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(log.dateKey, style = MaterialTheme.typography.titleSmall, color = c.text)
                                StatusPill(log.timingStatus, if (log.timingStatus == "recovered") "warn" else "accent")
                            }
                            if (!log.note.isNullOrBlank()) MutedText(log.note)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close", color = c.accent) } },
    )
}

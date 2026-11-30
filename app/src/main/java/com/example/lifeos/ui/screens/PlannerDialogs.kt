package com.example.lifeos.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.lifeos.domain.SchedulePreferences
import com.example.lifeos.domain.SmartSchedulePlan
import com.example.lifeos.ui.components.Eyebrow
import com.example.lifeos.ui.components.FilterChipPill
import com.example.lifeos.ui.components.LifeosCard
import com.example.lifeos.ui.components.LifeosTextField
import com.example.lifeos.ui.components.MutedText
import com.example.lifeos.ui.components.StatusPill
import com.example.lifeos.ui.theme.LocalLifeosColors

@Composable
fun SmartSchedulePreviewDialog(
    plan: SmartSchedulePlan,
    onApply: () -> Unit,
    onDismiss: () -> Unit,
) {
    val c = LocalLifeosColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        title = { Text("Smart Schedule Preview", color = c.text) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusPill("${plan.scheduledTodayMinutes}m today", "info")
                    StatusPill("${plan.availableTodayMinutes}m free", "accent")
                }
                if (plan.conflicts.isNotEmpty()) {
                    Eyebrow("CONFLICTS & WARNINGS (${plan.conflicts.size})", color = c.warn)
                    plan.conflicts.forEach { conf ->
                        Text("• ${conf.dateKey}: ${conf.message}", color = if (conf.severity == "high") c.badText else c.warn, style = MaterialTheme.typography.bodySmall)
                    }
                }
                if (plan.changesToApply.isEmpty()) {
                    MutedText("All unpinned tasks already fit cleanly inside your working hours and priorities.")
                } else {
                    Eyebrow("PROPOSED UPDATES (${plan.changesToApply.size})")
                    plan.changesToApply.take(10).forEach { ch ->
                        LifeosCard(backgroundColor = c.surface2) {
                            Text(ch.title, style = MaterialTheme.typography.titleSmall, color = c.text)
                            MutedText("${ch.newDueDate} @ ${ch.newStartHour.toString().padStart(2, '0')}:00 · ${ch.reason}")
                        }
                    }
                }
                val pinnedCount = plan.slots.count { it.isManualOverride }
                if (pinnedCount > 0) {
                    MutedText("$pinnedCount manually pinned task(s) are preserved untouched.")
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onApply,
                enabled = plan.changesToApply.isNotEmpty(),
                modifier = Modifier.testTag("smart_schedule_apply_btn"),
            ) { Text("Apply Schedule", color = c.accent) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = c.muted) }
        },
    )
}

@Composable
fun WorkingHoursSettingsDialog(
    initial: SchedulePreferences,
    onSave: (SchedulePreferences) -> Unit,
    onDismiss: () -> Unit,
) {
    val c = LocalLifeosColors.current
    var startHour by remember { mutableIntStateOf(initial.workStartHour) }
    var endHour by remember { mutableIntStateOf(initial.workEndHour) }
    var maxDailyText by remember { mutableStateOf(initial.maxDailyMinutes.toString()) }
    var peakWindow by remember { mutableStateOf(initial.peakEnergyWindow) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        title = { Text("Working Hours & Capacity", color = c.text) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Start Hour", style = MaterialTheme.typography.labelMedium, color = c.sub)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(6, 7, 8, 9, 10, 11).forEach { h ->
                        FilterChipPill("${h}:00", startHour == h, { startHour = h; if (endHour <= h) endHour = h + 4 })
                    }
                }
                Text("End Hour", style = MaterialTheme.typography.labelMedium, color = c.sub)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(15, 16, 17, 18, 19, 20, 21).forEach { h ->
                        FilterChipPill("${h}:00", endHour == h, { if (h > startHour) endHour = h })
                    }
                }
                LifeosTextField(
                    value = maxDailyText,
                    onValueChange = { maxDailyText = it.filter { ch -> ch.isDigit() }.take(3) },
                    label = "Max daily scheduled minutes (60–720)",
                    keyboardType = KeyboardType.Number,
                    testTag = "work_hours_max_min_input",
                )
                Text("Peak Energy Window", style = MaterialTheme.typography.labelMedium, color = c.sub)
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("morning", "afternoon", "evening").forEach { w ->
                        FilterChipPill(w.replaceFirstChar { it.uppercase() }, peakWindow == w, { peakWindow = w })
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val maxMins = (maxDailyText.toIntOrNull() ?: 360).coerceIn(60, 720)
                    onSave(
                        initial.copy(
                            workStartHour = startHour,
                            workEndHour = endHour.coerceAtLeast(startHour + 1),
                            maxDailyMinutes = maxMins,
                            peakEnergyWindow = peakWindow,
                        ),
                    )
                },
                modifier = Modifier.testTag("work_hours_save_btn"),
            ) { Text("Save", color = c.accent) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = c.muted) }
        },
    )
}

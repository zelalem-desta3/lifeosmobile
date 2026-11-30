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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.lifeos.data.db.AuditLogEntity
import com.example.lifeos.data.db.BackupValidationReport
import com.example.lifeos.data.db.ConflictStrategy
import com.example.lifeos.data.db.DatabaseIntegrityReport
import com.example.lifeos.domain.dateKeyFromMillis
import com.example.lifeos.ui.components.Eyebrow
import com.example.lifeos.ui.components.FilterChipPill
import com.example.lifeos.ui.components.LifeosCard
import com.example.lifeos.ui.components.LifeosTextField
import com.example.lifeos.ui.components.MutedText
import com.example.lifeos.ui.components.StatusPill
import com.example.lifeos.ui.theme.LocalLifeosColors

@Composable
fun BackupPreviewRestoreDialog(
    report: BackupValidationReport,
    onConfirmRestore: (ConflictStrategy) -> Unit,
    onDismiss: () -> Unit,
) {
    val c = LocalLifeosColors.current
    var strategy by remember { mutableStateOf(ConflictStrategy.NEWEST_WINS) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        title = { Text("Backup Pre-Restore Validation", color = c.text) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StatusPill(if (report.valid) "Valid v${report.version} · ${report.totalRecords} records" else "Invalid Backup", if (report.valid) "accent" else "bad")
                if (report.exportedAt > 0L) MutedText("Exported: ${dateKeyFromMillis(report.exportedAt)}")
                if (report.collectionCounts.isNotEmpty()) {
                    MutedText(report.collectionCounts.entries.joinToString(" · ") { "${it.key}: ${it.value}" })
                }
                report.errors.forEach { err ->
                    Text("• $err", color = c.warn, style = MaterialTheme.typography.bodySmall)
                }
                if (report.valid) {
                    Eyebrow("CONFLICT STRATEGY")
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ConflictStrategy.entries.forEach { st ->
                            FilterChipPill(
                                label = when (st) {
                                    ConflictStrategy.NEWEST_WINS -> "Newest Wins"
                                    ConflictStrategy.KEEP_LOCAL -> "Keep Local"
                                    ConflictStrategy.OVERWRITE_LOCAL -> "Overwrite Local"
                                },
                                selected = strategy == st,
                                onClick = { strategy = st },
                                testTag = "backup_strategy_${st.name.lowercase()}",
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (report.valid) {
                TextButton(onClick = { onConfirmRestore(strategy) }, modifier = Modifier.testTag("backup_confirm_restore_btn")) {
                    Text("Restore", color = c.accent)
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = c.muted) } },
    )
}

@Composable
fun EncryptedBackupPassphraseDialog(
    title: String,
    subtitle: String,
    confirmLabel: String,
    inputTestTag: String,
    confirmTestTag: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val c = LocalLifeosColors.current
    var passphrase by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        title = { Text(title, color = c.text) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MutedText(subtitle)
                LifeosTextField(
                    value = passphrase,
                    onValueChange = { passphrase = it },
                    label = "Passphrase (min 6 characters)",
                    isPassword = true,
                    testTag = inputTestTag,
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = passphrase.length >= 6,
                onClick = { onConfirm(passphrase) },
                modifier = Modifier.testTag(confirmTestTag),
            ) {
                Text(confirmLabel, color = c.accent)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = c.muted) } },
    )
}

@Composable
fun SecureWipeConfirmDialog(
    onConfirmWipe: () -> Unit,
    onDismiss: () -> Unit,
) {
    val c = LocalLifeosColors.current
    var confirmationText by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        title = { Text("Secure Full Data Wipe", color = c.badText) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "This permanently deletes all local Room tables, Vault secrets, API keys, OAuth tokens, and local backup snapshots.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.text,
                )
                LifeosTextField(
                    value = confirmationText,
                    onValueChange = { confirmationText = it },
                    label = "Type WIPE to confirm",
                    testTag = "settings_wipe_confirm_input",
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = confirmationText.trim() == "WIPE",
                onClick = onConfirmWipe,
                modifier = Modifier.testTag("settings_wipe_confirm_btn"),
            ) {
                Text("WIPE EVERYTHING", color = c.badText)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = c.muted) } },
    )
}

@Composable
fun IntegrityReportDialog(
    report: DatabaseIntegrityReport,
    onDismiss: () -> Unit,
) {
    val c = LocalLifeosColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        title = { Text("Database Integrity Check", color = c.text) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                StatusPill(if (report.healthy) "Healthy ✓" else "Attention Needed", if (report.healthy) "accent" else "bad")
                MutedText("Active records: ${report.activeRecords} · Soft-deleted: ${report.deletedRecords} · Dirty sync: ${report.dirtyRecords}")
                MutedText("Corrupt JSON: ${report.corruptJsonCount} · Orphan tasks: ${report.orphanTasksCount} · Orphan milestones: ${report.orphanMilestonesCount}")
                report.notes.forEach { n -> MutedText("• $n") }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close", color = c.accent) } },
    )
}

@Composable
fun AuditLogsDialog(
    logs: List<AuditLogEntity>,
    onDismiss: () -> Unit,
) {
    val c = LocalLifeosColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        title = { Text("Audit Logs (Redacted)", color = c.text) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (logs.isEmpty()) {
                    MutedText("No audit entries recorded yet.")
                } else {
                    logs.take(30).forEach { log ->
                        LifeosCard(backgroundColor = c.surface2) {
                            Row(horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(log.category.uppercase(), style = MaterialTheme.typography.labelSmall, color = c.accent)
                                StatusPill(log.severity, if (log.severity == "error") "bad" else "neutral")
                            }
                            Text(log.message, style = MaterialTheme.typography.bodyMedium, color = c.text)
                            if (log.details.isNotBlank()) MutedText(log.details)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close", color = c.accent) } },
    )
}

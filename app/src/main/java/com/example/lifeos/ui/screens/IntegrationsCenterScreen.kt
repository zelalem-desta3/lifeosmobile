package com.example.lifeos.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckCircleOutline
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.lifeos.domain.integrations.ConnectedAccountRecord
import com.example.lifeos.domain.integrations.EmailMessageRecord
import com.example.lifeos.domain.integrations.IntegrationProvider
import com.example.lifeos.ui.components.EmptyState
import com.example.lifeos.ui.components.Eyebrow
import com.example.lifeos.ui.components.FilterChipPill
import com.example.lifeos.ui.components.LifeosCard
import com.example.lifeos.ui.components.LifeosScrollScreen
import com.example.lifeos.ui.components.LifeosTextField
import com.example.lifeos.ui.components.MetricTile
import com.example.lifeos.ui.components.MutedText
import com.example.lifeos.ui.components.PrimaryBtn
import com.example.lifeos.ui.components.QuietBtn
import com.example.lifeos.ui.components.LifeosTopBar
import com.example.lifeos.ui.components.SecondaryBtn
import com.example.lifeos.ui.components.SectionHeader
import com.example.lifeos.ui.components.StatusPill
import com.example.lifeos.ui.theme.LocalLifeosColors
import com.example.lifeos.ui.viewmodel.LifeosViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IntegrationsCenterScreen(
    vm: LifeosViewModel,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }
    val c = LocalLifeosColors.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    val accounts by vm.connectedAccounts.collectAsStateWithLifecycle()
    val emails by vm.emailMessages.collectAsStateWithLifecycle()
    val drafts by vm.emailDrafts.collectAsStateWithLifecycle()
    val externalEvents by vm.externalCalendarEvents.collectAsStateWithLifecycle()
    val syncLogs by vm.integrationSyncLogs.collectAsStateWithLifecycle()

    var activeTab by remember { mutableStateOf("Inbox") } // Inbox | Accounts | Drafts | Logs
    var emailFilter by remember { mutableStateOf("All") }
    var showConnectDialog by remember { mutableStateOf(false) }
    var showTriagePasteDialog by remember { mutableStateOf(false) }
    var replyTargetEmail by remember { mutableStateOf<EmailMessageRecord?>(null) }

    val activeEmails = remember(emails, emailFilter) {
        emails.filter { !it.archived }
            .sortedByDescending { it.importanceScore }
            .filter { msg ->
                when (emailFilter) {
                    "All" -> true
                    "Unanswered" -> msg.unansweredNeedsReply
                    else -> msg.category.equals(emailFilter, ignoreCase = true)
                }
            }
    }
    val importantCount = remember(emails) { emails.count { !it.archived && it.isImportant } }
    val unansweredCount = remember(emails) { emails.count { !it.archived && it.unansweredNeedsReply } }

    LifeosScrollScreen(maxContentWidth = 860.dp) {
        LifeosTopBar("Connected Accounts & Email", onBack = onBack)

        LifeosCard(stripeColor = c.accent, elevated = true) {
            Eyebrow("EXTERNAL INTELLIGENCE HUB")
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile("Accounts", "${accounts.count { it.status == "CONNECTED" }}", icon = Icons.Outlined.CloudSync, accentColor = c.accent, modifier = Modifier.weight(1f))
                MetricTile("Important", "$importantCount", icon = Icons.Outlined.Email, accentColor = c.warn, modifier = Modifier.weight(1f))
                MetricTile("Need Reply", "$unansweredCount", icon = Icons.AutoMirrored.Outlined.Send, accentColor = c.bad, modifier = Modifier.weight(1f))
                MetricTile("Events", "${externalEvents.size}", icon = Icons.Outlined.CalendarMonth, accentColor = c.info, modifier = Modifier.weight(1f))
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PrimaryBtn(
                    label = "Connect Account",
                    icon = Icons.Outlined.Add,
                    onClick = { showConnectDialog = true },
                    testTag = "integrations_connect_btn",
                )
                SecondaryBtn(
                    label = "Sync All",
                    icon = Icons.Outlined.Sync,
                    onClick = { scope.launch { vm.syncAllConnectedAccounts() } },
                    testTag = "integrations_sync_all_btn",
                )
                SecondaryBtn(
                    label = "Analyze Email Text",
                    icon = Icons.Outlined.Email,
                    onClick = { showTriagePasteDialog = true },
                    testTag = "integrations_paste_triage_btn",
                )
            }
        }

        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Inbox", "Accounts", "Drafts", "Logs").forEach { tab ->
                FilterChipPill(tab, activeTab == tab, { activeTab = tab }, testTag = "integrations_tab_${tab.lowercase()}")
            }
        }

        when (activeTab) {
            "Inbox" -> {
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("All", "Action Required", "Meetings", "Finance", "Unanswered").forEach { cat ->
                        FilterChipPill(cat, emailFilter == cat, { emailFilter = cat }, testTag = "inbox_filter_${cat.lowercase().replace(" ", "_")}")
                    }
                }
                if (activeEmails.isEmpty()) {
                    EmptyState(
                        title = "No triaged messages",
                        hint = "Connect a Gmail/Outlook account via OAuth PKCE or paste an important email to extract deadlines, meetings, and suggested actions.",
                        icon = Icons.Outlined.Email,
                    )
                } else {
                    activeEmails.forEach { msg ->
                        LifeosCard(stripeColor = if (msg.importanceScore >= 70) c.warn else c.info) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    StatusPill(msg.category, tone = if (msg.category == "Action Required") "warn" else "info")
                                    StatusPill("Score ${msg.importanceScore}", tone = if (msg.importanceScore >= 70) "bad" else "neutral")
                                    if (msg.unansweredNeedsReply) StatusPill("Needs Reply", tone = "warn")
                                }
                                QuietBtn("Archive", icon = Icons.Outlined.Archive, onClick = { scope.launch { vm.archiveEmailMessage(msg) } })
                            }
                            Text(msg.subject, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = c.text)
                            MutedText("From: ${msg.senderName.ifBlank { msg.senderEmail }} (${msg.senderEmail})")
                            Text(msg.aiSummary.ifBlank { msg.snippet }, style = MaterialTheme.typography.bodySmall, color = c.sub)
                            if (msg.extractedDeadlines.isNotEmpty()) {
                                MutedText("Extracted deadlines: ${msg.extractedDeadlines.joinToString(", ")}")
                            }
                            if (msg.extractedMeetingTitle != null) {
                                MutedText("Meeting detected: ${msg.extractedMeetingTitle} (${msg.extractedMeetingIso ?: "TBD"})")
                            }
                            if (msg.attachmentNames.isNotEmpty()) {
                                MutedText("Attachments: ${msg.attachmentNames.joinToString(", ")}")
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (msg.convertedTaskId == null) {
                                    PrimaryBtn(
                                        label = "Create Task",
                                        icon = Icons.Outlined.CheckCircleOutline,
                                        onClick = { scope.launch { vm.convertEmailToTask(msg) } },
                                        testTag = "email_to_task_${msg.id}",
                                    )
                                } else {
                                    StatusPill("Task Linked", "accent")
                                }
                                if (msg.extractedMeetingIso != null && msg.convertedEventId == null) {
                                    SecondaryBtn(
                                        label = "Add Event",
                                        icon = Icons.Outlined.CalendarMonth,
                                        onClick = { scope.launch { vm.convertEmailToCalendarEvent(msg) } },
                                        testTag = "email_to_event_${msg.id}",
                                    )
                                }
                                SecondaryBtn(
                                    label = "Draft Reply",
                                    icon = Icons.AutoMirrored.Outlined.Send,
                                    onClick = { replyTargetEmail = msg },
                                    testTag = "email_reply_${msg.id}",
                                )
                            }
                        }
                    }
                }
            }

            "Accounts" -> {
                SectionHeader("Connected OAuth 2.0 Accounts", subtitle = "${accounts.size} configured")
                if (accounts.isEmpty()) {
                    EmptyState("No external accounts connected", "Tap Connect Account to link Gmail, Google Calendar, Outlook, or Microsoft Calendar using PKCE OAuth.", Icons.Outlined.CloudSync)
                } else {
                    accounts.forEach { acc ->
                        LifeosCard(stripeColor = if (acc.status == "CONNECTED") c.accent else c.warn) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(acc.provider.label, style = MaterialTheme.typography.titleSmall, color = c.text)
                                    MutedText(acc.email)
                                }
                                StatusPill(acc.status, tone = if (acc.status == "CONNECTED") "accent" else "warn")
                            }
                            MutedText("Folders: ${acc.selectedFolders.joinToString(", ")} · Sync every ${acc.syncIntervalMinutes}m")
                            if (acc.lastError.isNotBlank()) {
                                Text("Last error: ${acc.lastError}", style = MaterialTheme.typography.bodySmall, color = c.bad)
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                PrimaryBtn("Sync Now", icon = Icons.Outlined.Sync, onClick = { scope.launch { vm.syncConnectedAccount(acc) } })
                                if (acc.status == "CONNECTED") {
                                    SecondaryBtn("Revoke", icon = Icons.Outlined.LinkOff, onClick = { scope.launch { vm.revokeConnectedAccount(acc) } })
                                }
                                QuietBtn("Remove", icon = Icons.Outlined.DeleteOutline, onClick = { scope.launch { vm.deleteConnectedAccount(acc) } })
                            }
                        }
                    }
                }
            }

            "Drafts" -> {
                SectionHeader("Reply Drafts & Sent Log", subtitle = "${drafts.size} record(s)")
                if (drafts.isEmpty()) {
                    EmptyState("No drafts saved", "Use Draft Reply on any triaged email to compose safely before confirming send.", Icons.AutoMirrored.Outlined.Send)
                } else {
                    drafts.forEach { d ->
                        LifeosCard(stripeColor = if (d.status == "SENT_REMOTE") c.accent else c.info) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(d.subject, style = MaterialTheme.typography.titleSmall, color = c.text)
                                StatusPill(d.status, tone = if (d.status == "SENT_REMOTE") "accent" else "info")
                            }
                            MutedText("To: ${d.toEmail}")
                            Text(d.body, style = MaterialTheme.typography.bodySmall, color = c.sub)
                        }
                    }
                }
            }

            "Logs" -> {
                SectionHeader("Integration Sync History", subtitle = "${syncLogs.size} events")
                if (syncLogs.isEmpty()) {
                    EmptyState("No sync runs yet", "Sync an account to view fetched count, deduplication stats, and errors.", Icons.Outlined.Sync)
                } else {
                    syncLogs.forEach { log ->
                        LifeosCard(stripeColor = if (log.status == "SUCCEEDED") c.accent else c.bad) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(log.provider.label, style = MaterialTheme.typography.titleSmall, color = c.text)
                                StatusPill(log.status, tone = if (log.status == "SUCCEEDED") "accent" else "bad")
                            }
                            Text(log.message, style = MaterialTheme.typography.bodySmall, color = c.sub)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }

    if (showConnectDialog) {
        var provider by remember { mutableStateOf(IntegrationProvider.GMAIL) }
        var email by remember { mutableStateOf("") }
        var clientId by remember { mutableStateOf(vm.secureStorage.getIntegrationClientId(provider.name)) }
        var accessToken by remember { mutableStateOf("") }
        var authCode by remember { mutableStateOf("") }
        var folders by remember { mutableStateOf("INBOX") }
        var intervalText by remember { mutableStateOf("30") }
        var pkceUrl by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showConnectDialog = false },
            containerColor = c.surface,
            title = { Text("Connect External Account", color = c.text) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        IntegrationProvider.entries.forEach { p ->
                            FilterChipPill(p.name.replace("_", " "), provider == p, {
                                provider = p
                                clientId = vm.secureStorage.getIntegrationClientId(p.name)
                            })
                        }
                    }
                    LifeosTextField(email, { email = it }, "Account email", placeholder = "you@example.com", testTag = "connect_acc_email")
                    LifeosTextField(clientId, { clientId = it }, "OAuth Client ID (for PKCE flow)")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SecondaryBtn(
                            label = "Start OAuth PKCE",
                            icon = Icons.Outlined.OpenInBrowser,
                            enabled = email.contains("@") && clientId.isNotBlank(),
                            onClick = {
                                val session = vm.prepareIntegrationPkce(provider, email, clientId)
                                pkceUrl = session.authorizeUrl
                                runCatching {
                                    ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(session.authorizeUrl)))
                                }
                            },
                        )
                    }
                    if (pkceUrl != null) {
                        LifeosTextField(authCode, { authCode = it }, "Authorization code (from callback)")
                    }
                    MutedText("Or paste an existing scoped OAuth Access Token (stored strictly in AES-256 EncryptedSharedPreferences):")
                    LifeosTextField(accessToken, { accessToken = it }, "OAuth Access Token (optional if using PKCE)", testTag = "connect_acc_token")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LifeosTextField(folders, { folders = it }, "Folders", modifier = Modifier.weight(1f))
                        LifeosTextField(intervalText, { intervalText = it.filter(Char::isDigit) }, "Sync mins", modifier = Modifier.weight(1f))
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        scope.launch {
                            if (authCode.isNotBlank()) {
                                vm.completeIntegrationPkce(authCode)
                            } else {
                                vm.connectIntegrationWithToken(
                                    provider = provider,
                                    email = email,
                                    accessToken = accessToken,
                                    selectedFolders = folders.split(",").map { it.trim() }.filter { it.isNotEmpty() },
                                    syncIntervalMinutes = intervalText.toIntOrNull() ?: 30,
                                )
                            }
                            showConnectDialog = false
                        }
                    },
                    modifier = Modifier.testTag("connect_acc_save_btn"),
                ) { Text("Connect", color = c.accent) }
            },
            dismissButton = { TextButton(onClick = { showConnectDialog = false }) { Text("Cancel", color = c.muted) } },
        )
    }

    if (showTriagePasteDialog) {
        var sender by remember { mutableStateOf("") }
        var subject by remember { mutableStateOf("") }
        var body by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showTriagePasteDialog = false },
            containerColor = c.surface,
            title = { Text("Analyze Email Content", color = c.text) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MutedText("Paste any email message to classify importance, detect unanswered questions, extract deadlines/meetings, and generate a suggested reply.")
                    LifeosTextField(sender, { sender = it }, "From (name or email)", testTag = "triage_sender_input")
                    LifeosTextField(subject, { subject = it }, "Subject", testTag = "triage_subject_input")
                    LifeosTextField(body, { body = it }, "Email body", singleLine = false, testTag = "triage_body_input")
                }
            },
            confirmButton = {
                TextButton(
                    enabled = subject.isNotBlank() || body.isNotBlank(),
                    onClick = {
                        val capturedSender = sender
                        val capturedSubject = subject
                        val capturedBody = body
                        showTriagePasteDialog = false
                        scope.launch {
                            vm.ingestEmailForTriage(capturedSender, capturedSubject, capturedBody)
                        }
                    },
                    modifier = Modifier.testTag("triage_submit_btn"),
                ) { Text("Analyze & Triage", color = c.accent) }
            },
            dismissButton = { TextButton(onClick = { showTriagePasteDialog = false }) { Text("Cancel", color = c.muted) } },
        )
    }

    replyTargetEmail?.let { target ->
        var toEmail by remember(target.id) { mutableStateOf(target.senderEmail) }
        var replySubj by remember(target.id) { mutableStateOf("Re: ${target.subject}") }
        var replyBody by remember(target.id) { mutableStateOf(target.suggestedReply) }
        var confirmSendChecked by remember(target.id) { mutableStateOf(false) }
        val connectedSender = accounts.firstOrNull { it.status == "CONNECTED" && it.provider.supportsEmail }

        AlertDialog(
            onDismissRequest = { replyTargetEmail = null },
            containerColor = c.surface,
            title = { Text("Compose Reply (Explicit Send Gate)", color = c.text) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LifeosTextField(toEmail, { toEmail = it }, "To")
                    LifeosTextField(replySubj, { replySubj = it }, "Subject")
                    LifeosTextField(replyBody, { replyBody = it }, "Reply body", singleLine = false, testTag = "reply_body_input")
                    FilterChipPill(
                        label = "I confirm sending this email externally",
                        selected = confirmSendChecked,
                        onClick = { confirmSendChecked = !confirmSendChecked },
                        testTag = "reply_confirm_checkbox",
                    )
                    if (connectedSender == null) {
                        MutedText("No active OAuth email sender connected; saving will store a local draft.")
                    }
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = {
                        scope.launch {
                            vm.saveIntegrationEmailDraft(connectedSender?.id ?: "local", toEmail, replySubj, replyBody, target.id)
                            replyTargetEmail = null
                        }
                    }) { Text("Save Draft", color = c.info) }
                    if (connectedSender != null) {
                        TextButton(
                            enabled = confirmSendChecked && replyBody.isNotBlank(),
                            onClick = {
                                scope.launch {
                                    vm.sendEmailConfirmed(connectedSender, toEmail, replySubj, replyBody, target.id, confirmSendChecked)
                                    replyTargetEmail = null
                                }
                            },
                            modifier = Modifier.testTag("reply_send_confirmed_btn"),
                        ) { Text("Send Confirmed", color = if (confirmSendChecked) c.accent else c.muted) }
                    }
                }
            },
            dismissButton = { TextButton(onClick = { replyTargetEmail = null }) { Text("Close", color = c.muted) } },
        )
    }
}

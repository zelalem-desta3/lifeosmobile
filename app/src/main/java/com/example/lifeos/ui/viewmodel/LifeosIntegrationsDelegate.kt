package com.example.lifeos.ui.viewmodel

import com.example.lifeos.data.remote.ExternalIntegrationsClient
import com.example.lifeos.data.remote.PkceOAuthSession
import com.example.lifeos.data.repository.LifeosRepository
import com.example.lifeos.domain.AutomationTriggerEvent
import com.example.lifeos.domain.AutomationTriggerType
import com.example.lifeos.domain.TaskItem
import com.example.lifeos.domain.integrations.ConnectedAccountRecord
import com.example.lifeos.domain.integrations.EmailDraftRecord
import com.example.lifeos.domain.integrations.EmailIntelligenceEngine
import com.example.lifeos.domain.integrations.EmailMessageRecord
import com.example.lifeos.domain.integrations.ExternalCalendarEvent
import com.example.lifeos.domain.integrations.IntegrationProvider
import com.example.lifeos.domain.integrations.IntegrationSyncLog
import com.example.lifeos.domain.integrations.TimeBlockRecord
import com.example.lifeos.domain.todayDateKey
import com.example.lifeos.domain.usecase.AutomationEngineUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.Instant
import java.time.ZoneId
import java.util.UUID

class LifeosIntegrationsDelegate(
    private val repo: LifeosRepository,
    private val automationUseCase: AutomationEngineUseCase,
    val client: ExternalIntegrationsClient = ExternalIntegrationsClient(repo.secureStorage),
) {
    private val _pendingPkceSession = MutableStateFlow<Pair<PkceOAuthSession, ConnectedAccountRecord>?>(null)
    val pendingPkceSession: StateFlow<Pair<PkceOAuthSession, ConnectedAccountRecord>?> = _pendingPkceSession.asStateFlow()

    fun preparePkceConnect(
        provider: IntegrationProvider,
        email: String,
        clientId: String,
        displayName: String = "",
    ): PkceOAuthSession {
        val cleanClient = clientId.trim()
        if (cleanClient.isNotEmpty()) {
            repo.secureStorage.setIntegrationClientId(provider.name, cleanClient)
        }
        val session = client.startPkceAuthSession(provider, cleanClient)
        val account = ConnectedAccountRecord(
            id = "acc_${provider.name.lowercase()}_${email.trim().lowercase().hashCode()}",
            provider = provider,
            email = email.trim(),
            displayName = displayName.trim().ifBlank { email.trim().substringBefore("@") },
            scopes = session.scopes,
            status = "PENDING_OAUTH",
            createdAt = System.currentTimeMillis(),
        )
        _pendingPkceSession.value = session to account
        return session
    }

    suspend fun completePkceAuthorization(
        authCode: String,
        state: String? = null,
    ): Result<ConnectedAccountRecord> {
        val pending = _pendingPkceSession.value
            ?: return Result.failure(IllegalStateException("No active OAuth PKCE session."))
        val (session, draftAcc) = pending
        if (!state.isNullOrBlank() && state != session.state) {
            return Result.failure(SecurityException("OAuth state mismatch; authorization rejected."))
        }
        val clientId = repo.secureStorage.getIntegrationClientId(session.provider.name)
        val res = client.exchangeAuthorizationCode(session, clientId, authCode, draftAcc.id)
        return res.map {
            val active = draftAcc.copy(status = "CONNECTED", lastError = "")
            repo.store.put("connected_accounts", active.id, active)
            _pendingPkceSession.value = null
            active
        }
    }

    suspend fun connectWithToken(
        provider: IntegrationProvider,
        email: String,
        accessToken: String,
        refreshToken: String = "",
        selectedFolders: List<String> = listOf("INBOX"),
        syncIntervalMinutes: Int = 30,
    ): Result<ConnectedAccountRecord> {
        val cleanEmail = email.trim()
        val cleanToken = accessToken.trim()
        if (cleanEmail.isBlank() || !cleanEmail.contains("@")) {
            return Result.failure(IllegalArgumentException("Enter a valid account email address."))
        }
        if (cleanToken.length < 10) {
            return Result.failure(IllegalArgumentException("Enter a valid OAuth access token or complete PKCE sign-in."))
        }
        val id = "acc_${provider.name.lowercase()}_${cleanEmail.lowercase().hashCode()}"
        repo.secureStorage.saveIntegrationTokens(id, cleanToken, refreshToken.trim())
        val record = ConnectedAccountRecord(
            id = id,
            provider = provider,
            email = cleanEmail,
            displayName = cleanEmail.substringBefore("@"),
            scopes = client.defaultScopesFor(provider),
            status = "CONNECTED",
            syncEnabled = true,
            syncIntervalMinutes = syncIntervalMinutes.coerceIn(5, 1440),
            selectedFolders = selectedFolders.ifEmpty { listOf("INBOX") },
            createdAt = System.currentTimeMillis(),
        )
        repo.store.put("connected_accounts", record.id, record)
        repo.store.logAudit("integrations", "info", "Connected ${provider.label} ($cleanEmail)")
        return Result.success(record)
    }

    suspend fun updateAccountSyncPrefs(
        account: ConnectedAccountRecord,
        syncEnabled: Boolean,
        syncIntervalMinutes: Int,
        folders: List<String>,
    ) {
        repo.store.put(
            "connected_accounts",
            account.id,
            account.copy(
                syncEnabled = syncEnabled,
                syncIntervalMinutes = syncIntervalMinutes.coerceIn(5, 1440),
                selectedFolders = folders.ifEmpty { listOf("INBOX") },
            ),
            account.createdAt.takeIf { it > 0L },
        )
    }

    suspend fun revokeAndDisconnect(account: ConnectedAccountRecord) {
        client.revokeAccountTokens(account)
        repo.store.put(
            "connected_accounts",
            account.id,
            account.copy(status = "REVOKED", syncEnabled = false),
            account.createdAt.takeIf { it > 0L },
        )
        repo.store.logAudit("integrations", "warn", "Revoked ${account.provider.label} (${account.email})")
    }

    suspend fun deleteConnectedAccount(account: ConnectedAccountRecord) {
        client.revokeAccountTokens(account)
        repo.store.remove(account.id)
    }

    suspend fun syncAccount(account: ConnectedAccountRecord): IntegrationSyncLog {
        val now = System.currentTimeMillis()
        val fetch = client.fetchAccountUpdates(account)
        if (fetch.errorMessage != null && fetch.emails.isEmpty() && fetch.events.isEmpty()) {
            val failedAcc = account.copy(status = "ERROR", lastError = fetch.errorMessage)
            repo.store.put("connected_accounts", failedAcc.id, failedAcc, account.createdAt.takeIf { it > 0L })
            val log = IntegrationSyncLog(
                id = UUID.randomUUID().toString(),
                accountId = account.id,
                provider = account.provider,
                fetchedCount = 0,
                newCount = 0,
                duplicateSkipped = 0,
                status = "FAILED",
                message = fetch.errorMessage,
                createdAt = now,
            )
            repo.store.put("integration_sync_logs", log.id, log)
            return log
        }

        val existingEmails = repo.store.list<EmailMessageRecord>("email_messages").map { it.externalMessageId }.toSet()
        val existingEvents = repo.store.list<ExternalCalendarEvent>("external_calendar_events").map { it.externalEventId }.toSet()

        var newCount = 0
        var dupCount = 0

        fetch.emails.forEach { email ->
            if (email.externalMessageId in existingEmails) {
                dupCount++
            } else {
                val analyzed = EmailIntelligenceEngine.analyzeEmail(email, now)
                repo.store.put("email_messages", analyzed.id, analyzed)
                newCount++
                if (analyzed.isImportant) {
                    runCatching {
                        automationUseCase.processTriggerEvent(
                            AutomationTriggerEvent(
                                eventId = "email_${analyzed.externalMessageId}",
                                triggerType = AutomationTriggerType.IMPORTANT_EMAIL_RECEIVED,
                                sourceRecordId = analyzed.id,
                                sourceTitle = analyzed.subject,
                                priority = if (analyzed.importanceScore >= 75) "critical" else "high",
                                metadataText = analyzed.aiSummary,
                                timestampMs = now,
                            ),
                        )
                    }
                }
            }
        }

        fetch.events.forEach { ev ->
            if (ev.externalEventId in existingEvents) {
                dupCount++
            } else {
                repo.store.put("external_calendar_events", ev.id, ev)
                newCount++
            }
        }

        val updatedAcc = account.copy(
            status = "CONNECTED",
            lastSyncedAt = now,
            lastCursor = fetch.nextCursor.ifBlank { account.lastCursor },
            lastError = "",
        )
        repo.store.put("connected_accounts", updatedAcc.id, updatedAcc, account.createdAt.takeIf { it > 0L })

        val totalFetched = fetch.emails.size + fetch.events.size
        val log = IntegrationSyncLog(
            id = UUID.randomUUID().toString(),
            accountId = account.id,
            provider = account.provider,
            fetchedCount = totalFetched,
            newCount = newCount,
            duplicateSkipped = dupCount,
            status = "SUCCEEDED",
            message = "Synced $totalFetched item(s): $newCount new, $dupCount duplicate(s) skipped.",
            createdAt = now,
        )
        repo.store.put("integration_sync_logs", log.id, log)
        return log
    }

    suspend fun ingestManualEmailForTriage(
        sender: String,
        subject: String,
        body: String,
    ): EmailMessageRecord {
        val now = System.currentTimeMillis()
        val raw = EmailMessageRecord(
            id = UUID.randomUUID().toString(),
            accountId = "local_manual_triage",
            externalMessageId = "manual_$now",
            provider = IntegrationProvider.GMAIL,
            senderName = sender.substringBefore("<").trim().ifBlank { sender.trim() },
            senderEmail = sender.trim().ifBlank { "unknown@sender" },
            subject = subject.trim().ifBlank { "Forwarded Message" },
            snippet = body.trim().take(240),
            bodyPreview = body.trim(),
            receivedAt = now,
            isUnread = true,
        )
        val analyzed = EmailIntelligenceEngine.analyzeEmail(raw, now)
        repo.store.put("email_messages", analyzed.id, analyzed)
        if (analyzed.isImportant) {
            runCatching {
                automationUseCase.processTriggerEvent(
                    AutomationTriggerEvent(
                        eventId = "email_${analyzed.externalMessageId}",
                        triggerType = AutomationTriggerType.IMPORTANT_EMAIL_RECEIVED,
                        sourceRecordId = analyzed.id,
                        sourceTitle = analyzed.subject,
                        priority = if (analyzed.importanceScore >= 75) "critical" else "high",
                        metadataText = analyzed.aiSummary,
                        timestampMs = now,
                    ),
                )
            }
        }
        return analyzed
    }

    suspend fun convertEmailToTask(email: EmailMessageRecord): TaskItem {
        val due = email.extractedDeadlines.firstOrNull() ?: todayDateKey()
        val taskTitle = email.suggestedTasks.firstOrNull() ?: "Email: ${email.subject.take(70)}"
        val task = TaskItem(
            id = UUID.randomUUID().toString(),
            title = taskTitle,
            priority = if (email.importanceScore >= 75) "high" else "medium",
            dueAt = due,
            estimatedMinutes = 25,
            contextTag = "@calls",
            notes = "From: ${email.senderEmail}\nSummary: ${email.aiSummary}",
        )
        repo.store.put("tasks", task.id, task)
        repo.store.put("email_messages", email.id, email.copy(convertedTaskId = task.id, unansweredNeedsReply = false))
        return task
    }

    suspend fun convertEmailToCalendarEvent(email: EmailMessageRecord): ExternalCalendarEvent {
        val iso = email.extractedMeetingIso
        val startMs = iso?.let {
            runCatching {
                java.time.LocalDateTime.parse(it).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            }.getOrNull()
        } ?: (System.currentTimeMillis() + 86_400_000L)
        val endMs = startMs + 3_600_000L
        val dateKey = Instant.ofEpochMilli(startMs).atZone(ZoneId.systemDefault()).toLocalDate().toString()
        val ev = ExternalCalendarEvent(
            id = UUID.randomUUID().toString(),
            accountId = email.accountId,
            externalEventId = "email_ev_${email.id}",
            provider = email.provider,
            title = email.extractedMeetingTitle ?: email.subject,
            startMillis = startMs,
            endMillis = endMs,
            dateKey = dateKey,
            description = email.aiSummary,
            linkedEmailId = email.id,
        )
        repo.store.put("external_calendar_events", ev.id, ev)
        repo.store.put("email_messages", email.id, email.copy(convertedEventId = ev.id))
        return ev
    }

    suspend fun archiveEmail(email: EmailMessageRecord) {
        repo.store.put("email_messages", email.id, email.copy(archived = true, isUnread = false, unansweredNeedsReply = false))
    }

    suspend fun saveEmailDraft(
        accountId: String,
        toEmail: String,
        subject: String,
        body: String,
        replyToMessageId: String? = null,
    ): EmailDraftRecord {
        val now = System.currentTimeMillis()
        val draft = EmailDraftRecord(
            id = UUID.randomUUID().toString(),
            accountId = accountId,
            toEmail = toEmail.trim(),
            subject = subject.trim(),
            body = body.trim(),
            replyToMessageId = replyToMessageId,
            status = "DRAFT",
            createdAt = now,
            updatedAt = now,
        )
        repo.store.put("email_drafts", draft.id, draft)
        return draft
    }

    suspend fun sendEmailWithConfirmation(
        account: ConnectedAccountRecord,
        toEmail: String,
        subject: String,
        body: String,
        replyToMessageId: String?,
        explicitUserConfirmation: Boolean,
    ): Result<String> {
        if (!explicitUserConfirmation) {
            return Result.failure(SecurityException("Explicit user confirmation is required to send email."))
        }
        val res = client.sendEmailConfirmed(account, toEmail, subject, body, true)
        val now = System.currentTimeMillis()
        val draft = EmailDraftRecord(
            id = UUID.randomUUID().toString(),
            accountId = account.id,
            toEmail = toEmail.trim(),
            subject = subject.trim(),
            body = body.trim(),
            replyToMessageId = replyToMessageId,
            status = if (res.isSuccess) "SENT_REMOTE" else "DRAFT",
            createdAt = now,
            updatedAt = now,
        )
        repo.store.put("email_drafts", draft.id, draft)
        if (res.isSuccess && replyToMessageId != null) {
            repo.store.get<EmailMessageRecord>(replyToMessageId)?.let { msg ->
                repo.store.put("email_messages", msg.id, msg.copy(unansweredNeedsReply = false, isUnread = false))
            }
        }
        return res
    }

    suspend fun saveTimeBlock(
        title: String,
        dateKey: String,
        startHour: Int,
        durationMinutes: Int,
        linkedTaskId: String? = null,
        linkedGoalId: String? = null,
        isUltradian90m: Boolean = durationMinutes == 90,
    ): TimeBlockRecord {
        val block = TimeBlockRecord(
            id = UUID.randomUUID().toString(),
            title = title.trim().ifBlank { if (isUltradian90m) "90m Ultradian Deep Focus" else "Scheduled Time Block" },
            dateKey = dateKey,
            startHour = startHour.coerceIn(0, 23),
            durationMinutes = durationMinutes.coerceIn(15, 360),
            linkedTaskId = linkedTaskId?.takeIf { it.isNotBlank() },
            linkedGoalId = linkedGoalId?.takeIf { it.isNotBlank() },
            isUltradian90m = isUltradian90m,
            createdAt = System.currentTimeMillis(),
        )
        repo.store.put("time_blocks", block.id, block)
        return block
    }

    suspend fun completeTimeBlock(block: TimeBlockRecord, actualMinutes: Int) {
        repo.store.put(
            "time_blocks",
            block.id,
            block.copy(completed = true, actualMinutes = actualMinutes.coerceAtLeast(1)),
            block.createdAt.takeIf { it > 0L },
        )
    }

    suspend fun deleteTimeBlock(id: String) = repo.store.remove(id)

    suspend fun createExternalCalendarEventWithConfirmation(
        account: ConnectedAccountRecord,
        title: String,
        startMillis: Long,
        endMillis: Long,
        location: String = "",
        description: String = "",
        timeZoneId: String = ZoneId.systemDefault().id,
        explicitUserConfirmation: Boolean,
    ): Result<ExternalCalendarEvent> {
        val res = client.createExternalCalendarEventConfirmed(
            account = account,
            title = title,
            startMillis = startMillis,
            endMillis = endMillis,
            location = location,
            description = description,
            timeZoneId = timeZoneId,
            explicitUserConfirmation = explicitUserConfirmation,
        )
        res.onSuccess { ev ->
            repo.store.put("external_calendar_events", ev.id, ev)
            repo.store.logAudit("integrations", "info", "Created calendar event '${ev.title}' on ${account.provider.label}")
        }
        return res
    }

    suspend fun updateExternalCalendarEventWithConfirmation(
        account: ConnectedAccountRecord,
        event: ExternalCalendarEvent,
        title: String,
        startMillis: Long,
        endMillis: Long,
        location: String = "",
        description: String = "",
        timeZoneId: String = ZoneId.systemDefault().id,
        explicitUserConfirmation: Boolean,
    ): Result<ExternalCalendarEvent> {
        val res = client.updateExternalCalendarEventConfirmed(
            account = account,
            externalEventId = event.externalEventId,
            title = title,
            startMillis = startMillis,
            endMillis = endMillis,
            location = location,
            description = description,
            timeZoneId = timeZoneId,
            explicitUserConfirmation = explicitUserConfirmation,
        )
        res.onSuccess { updated ->
            repo.store.put("external_calendar_events", updated.id, updated)
        }
        return res
    }
}

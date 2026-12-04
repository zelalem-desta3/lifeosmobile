package com.example.lifeos.domain.usecase

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.room.withTransaction
import com.example.lifeos.MainActivity
import com.example.lifeos.R
import com.example.lifeos.audio.NotificationCategory
import com.example.lifeos.audio.SoundEngine
import com.example.lifeos.data.db.AutomationExecutionEntity
import com.example.lifeos.data.db.AutomationWorkflowEntity
import com.example.lifeos.data.db.LifeosReliability
import com.example.lifeos.data.repository.LifeosRepository
import com.example.lifeos.domain.AiProposal
import com.example.lifeos.domain.AutomationAction
import com.example.lifeos.domain.AutomationActionType
import com.example.lifeos.domain.AutomationDryRunResult
import com.example.lifeos.domain.AutomationTriggerEvent
import com.example.lifeos.domain.CoachMessage
import com.example.lifeos.domain.FeatureRecord
import com.example.lifeos.domain.Habit
import com.example.lifeos.domain.HabitLog
import com.example.lifeos.domain.Reminder
import com.example.lifeos.domain.TaskItem
import com.example.lifeos.domain.automation.AutomationEvaluator
import com.example.lifeos.domain.todayDateKey
import com.example.lifeos.notifications.ReminderReceiver
import com.example.lifeos.notifications.ReminderScheduler
import java.time.LocalTime
import java.util.UUID
import kotlin.math.abs

class AutomationEngineUseCase(private val repo: LifeosRepository) {

    suspend fun processTriggerEvent(event: AutomationTriggerEvent): List<AutomationExecutionEntity> {
        if (repo.isAutomationEmergencyDisabled()) {
            repo.store.logAudit("automation", "warn", "Skipped trigger ${event.triggerType.name}: emergency kill switch active")
            return emptyList()
        }
        repo.ensureStarterWorkflows()
        val workflows = repo.listAutomationWorkflows()
            .filter { it.enabled && it.userPermitted && it.triggerType == event.triggerType.name }

        val results = mutableListOf<AutomationExecutionEntity>()
        val now = event.timestampMs
        val dayStart = now - 86_400_000L

        for (wf in workflows) {
            if (AutomationEvaluator.wouldCauseLoop(wf.id, event)) {
                repo.store.logAudit("automation", "warn", "Loop prevented for workflow ${wf.name}", "origin=${event.originWorkflowId}, depth=${event.recursionDepth}")
                continue
            }

            val conditions = AutomationEvaluator.decodeConditions(wf.conditionsJson)
            if (!AutomationEvaluator.matchesAllConditions(conditions, event)) continue

            val dedupKey = AutomationEvaluator.buildDedupKey(wf.id, event, wf.cooldownMinutes)
            val dailyRuns = repo.dao.countWorkflowExecutionsSince(wf.id, dayStart)
            if (dailyRuns >= wf.maxRunsPerDay) {
                repo.store.logAudit("automation", "info", "Daily cap (${wf.maxRunsPerDay}) reached for ${wf.name}")
                continue
            }

            val execId = UUID.randomUUID().toString()
            val candidate = AutomationExecutionEntity(
                id = execId,
                workflowId = wf.id,
                dedupKey = dedupKey,
                triggerEventId = event.eventId,
                status = if (wf.requireApproval) "PENDING_APPROVAL" else "RUNNING",
                attempts = if (wf.requireApproval) 0 else 1,
                maxAttempts = 3,
                nextRetryAt = 0L,
                resultSummary = if (wf.requireApproval) "Awaiting user approval" else "",
                createdAt = now,
                updatedAt = now,
            )

            // Atomic duplicate-prevention insert
            val insertedRow = repo.db.withTransaction {
                repo.dao.insertAutomationExecutionIfNew(candidate)
            }
            if (insertedRow == -1L) {
                // Duplicate execution prevented
                continue
            }

            val finalExec = if (wf.requireApproval) {
                candidate
            } else {
                executeWorkflowActions(wf, candidate, event)
            }
            results += finalExec
        }
        return results
    }

    suspend fun approvePendingExecution(executionId: String): Result<AutomationExecutionEntity> {
        val exec = repo.dao.listAutomationExecutions(200).firstOrNull { it.id == executionId }
            ?: return Result.failure(IllegalArgumentException("Execution not found."))
        val wf = repo.dao.getAutomationWorkflow(exec.workflowId)
            ?: return Result.failure(IllegalStateException("Workflow no longer exists."))
        if (!wf.userPermitted) {
            return Result.failure(IllegalStateException("User permission revoked for workflow \"${wf.name}\"."))
        }
        val syntheticEvent = AutomationTriggerEvent(
            eventId = exec.triggerEventId,
            triggerType = enumValueOf(wf.triggerType),
            originWorkflowId = wf.id,
            recursionDepth = 1,
        )
        val running = exec.copy(status = "RUNNING", attempts = exec.attempts + 1, updatedAt = System.currentTimeMillis())
        repo.dao.upsertAutomationExecution(running)
        return Result.success(executeWorkflowActions(wf, running, syntheticEvent))
    }

    suspend fun rejectPendingExecution(executionId: String) {
        val exec = repo.dao.listAutomationExecutions(200).firstOrNull { it.id == executionId } ?: return
        repo.dao.upsertAutomationExecution(
            exec.copy(status = "SKIPPED", resultSummary = "Rejected by user", updatedAt = System.currentTimeMillis()),
        )
    }

    suspend fun cancelExecution(executionId: String): Boolean {
        val exec = repo.dao.getAutomationExecution(executionId) ?: return false
        if (exec.status !in listOf("PENDING_APPROVAL", "RETRY_WAIT", "RUNNING")) return false
        repo.dao.upsertAutomationExecution(
            exec.copy(
                status = "CANCELLED",
                resultSummary = "Cancelled by user",
                updatedAt = System.currentTimeMillis(),
            ),
        )
        repo.store.logAudit("automation", "info", "Cancelled execution ${exec.id}")
        return true
    }

    suspend fun dryRunWorkflow(
        wf: AutomationWorkflowEntity,
        event: AutomationTriggerEvent,
    ): AutomationDryRunResult {
        val emergencyKilled = repo.isAutomationEmergencyDisabled()
        val conditions = AutomationEvaluator.decodeConditions(wf.conditionsJson)
        val actions = AutomationEvaluator.decodeActions(wf.actionsJson)
        val conditionsMatched = AutomationEvaluator.matchesAllConditions(conditions, event)
        val loopSafe = !AutomationEvaluator.wouldCauseLoop(wf.id, event)
        val dayStart = event.timestampMs - 86_400_000L
        val dailyRuns = repo.dao.countWorkflowExecutionsSince(wf.id, dayStart)
        val withinCap = dailyRuns < wf.maxRunsPerDay
        val actionPreviews = actions.map { act ->
            "${act.type.label}: ${act.title.ifBlank { wf.name }} (offset ${act.minutesOffset}m)"
        }
        val wouldRun = !emergencyKilled && wf.enabled && wf.userPermitted && conditionsMatched && withinCap && loopSafe
        val summary = when {
            emergencyKilled -> "BLOCKED: Emergency Kill Switch is active."
            !wf.enabled -> "BLOCKED: Workflow is paused."
            !wf.userPermitted -> "BLOCKED: User permission is revoked."
            !loopSafe -> "BLOCKED: Loop protection triggered."
            !conditionsMatched -> "SKIPPED: Conditions did not match sample event."
            !withinCap -> "SKIPPED: Daily run cap (${wf.maxRunsPerDay}) reached."
            wf.requireApproval -> "READY (Dry Run): Would queue for manual approval -> ${actionPreviews.size} action(s)."
            else -> "READY (Dry Run): Would execute ${actionPreviews.size} action(s) immediately."
        }
        return AutomationDryRunResult(
            workflowId = wf.id,
            workflowName = wf.name,
            version = wf.version,
            emergencyKilled = emergencyKilled,
            workflowEnabled = wf.enabled,
            userPermitted = wf.userPermitted,
            conditionsMatched = conditionsMatched,
            withinDailyCap = withinCap,
            loopSafe = loopSafe,
            simulatedActions = actionPreviews,
            summary = summary,
        )
    }

    suspend fun processDueRetries(nowMs: Long = System.currentTimeMillis()): Int {
        if (repo.isAutomationEmergencyDisabled()) return 0
        val due = repo.dao.listDueAutomationRetries(nowMs)
        var retried = 0
        for (exec in due) {
            val wf = repo.dao.getAutomationWorkflow(exec.workflowId)
            if (wf == null || !wf.enabled || !wf.userPermitted) {
                repo.dao.upsertAutomationExecution(exec.copy(status = "SKIPPED", errorMessage = "Workflow disabled/deleted", updatedAt = nowMs))
                continue
            }
            val nextAttempt = exec.attempts + 1
            val running = exec.copy(status = "RUNNING", attempts = nextAttempt, updatedAt = nowMs)
            repo.dao.upsertAutomationExecution(running)
            val syntheticEvent = AutomationTriggerEvent(
                eventId = exec.triggerEventId,
                triggerType = enumValueOf(wf.triggerType),
                originWorkflowId = wf.id,
                recursionDepth = 1,
                timestampMs = nowMs,
            )
            executeWorkflowActions(wf, running, syntheticEvent)
            retried++
        }
        return retried
    }

    private suspend fun executeWorkflowActions(
        wf: AutomationWorkflowEntity,
        exec: AutomationExecutionEntity,
        event: AutomationTriggerEvent,
    ): AutomationExecutionEntity {
        val actions = AutomationEvaluator.decodeActions(wf.actionsJson)
        val summaries = mutableListOf<String>()
        return runCatching {
            repo.db.withTransaction {
                for (action in actions) {
                    summaries += runSingleAction(wf, action, event)
                }
            }
            val done = exec.copy(
                status = "SUCCEEDED",
                resultSummary = summaries.joinToString("; ").ifBlank { "Completed" },
                errorMessage = "",
                updatedAt = System.currentTimeMillis(),
            )
            repo.dao.upsertAutomationExecution(done)
            repo.store.logAudit("automation", "info", "Workflow \"${wf.name}\" succeeded", done.resultSummary)
            done
        }.getOrElse { err ->
            val now = System.currentTimeMillis()
            val canRetry = exec.attempts < exec.maxAttempts
            val backoffMs = (30_000L shl (exec.attempts - 1).coerceAtLeast(0))
            val failed = exec.copy(
                status = if (canRetry) "RETRY_WAIT" else "FAILED",
                nextRetryAt = if (canRetry) now + backoffMs else 0L,
                errorMessage = LifeosReliability.redactSensitive(err.message ?: "Execution error"),
                updatedAt = now,
            )
            repo.dao.upsertAutomationExecution(failed)
            repo.logSystemDiagnostic(
                category = "AUTOMATION",
                severity = if (canRetry) "WARN" else "ERROR",
                errorClass = err.javaClass.simpleName,
                message = "Workflow ${wf.name} failed (attempt ${exec.attempts}): ${failed.errorMessage}",
                recoverySuggestion = if (canRetry) "Automatic retry scheduled." else "Inspect workflow actions and retry manually.",
            )
            failed
        }
    }

    private suspend fun runSingleAction(
        wf: AutomationWorkflowEntity,
        action: AutomationAction,
        event: AutomationTriggerEvent,
    ): String {
        val now = System.currentTimeMillis()
        val today = todayDateKey(now)
        return when (action.type) {
            AutomationActionType.CREATE_TASK -> {
                val title = action.title.ifBlank { "Follow-up: ${event.sourceTitle.ifBlank { wf.name }}" }
                val task = TaskItem(
                    id = UUID.randomUUID().toString(),
                    title = title,
                    priority = action.priority.ifBlank { "medium" },
                    dueAt = today,
                    estimatedMinutes = 20,
                )
                repo.store.put("tasks", task.id, task)
                "Created task \"$title\""
            }

            AutomationActionType.UPDATE_TASK -> {
                val target = if (event.sourceRecordId != "global") repo.store.get<TaskItem>(event.sourceRecordId) else null
                if (target != null) {
                    repo.store.put("tasks", target.id, target.copy(priority = action.priority.ifBlank { target.priority }), target.createdAt)
                    "Updated task \"${target.title}\""
                } else {
                    "No matching task to update"
                }
            }

            AutomationActionType.PROPOSE_RESCHEDULING -> {
                val prop = AiProposal(
                    id = "auto_prop_${UUID.randomUUID()}",
                    createdAt = now,
                    updatedAt = now,
                    actionType = "RESCHEDULE_TASKS",
                    title = action.title.ifBlank { "Automation: Rebalance overdue schedule" },
                    explanation = "Triggered by workflow \"${wf.name}\"",
                    sourceContext = "Automation Studio (${wf.name})",
                    dedupKey = "AUTO_RESCHED_${wf.id}_$today",
                )
                repo.store.put("ai_proposals", prop.id, prop)
                "Queued reschedule proposal"
            }

            AutomationActionType.CREATE_REMINDER -> {
                val fireTime = LocalTime.now().plusMinutes(action.minutesOffset.coerceIn(5, 720).toLong())
                val id = UUID.randomUUID().toString()
                val title = action.title.ifBlank { wf.name }
                val fireAt = ReminderScheduler.scheduleReminder(
                    repo.context, id, title, action.detail.ifBlank { "LIFEOS Automation Reminder" },
                    fireTime.hour, fireTime.minute, "none",
                )
                repo.store.put("reminders", id, Reminder(id = id, title = title, fireAt = fireAt, repeat = "none"))
                "Scheduled reminder \"$title\""
            }

            AutomationActionType.GENERATE_REPORT -> {
                val tasksDone = repo.store.list<TaskItem>("tasks").count { it.status == "completed" }
                val rec = FeatureRecord(
                    id = UUID.randomUUID().toString(),
                    fields = mapOf(
                        "title" to action.title.ifBlank { "Automation Report ($today)" },
                        "body" to "Workflow: ${wf.name}. Trigger: ${event.triggerType.label}. Total completed tasks: $tasksDone.",
                        "tags" to "automation,report",
                    ),
                    status = "Generated",
                )
                repo.store.put("knowledge_notes", rec.id, rec)
                "Saved report to Second Brain"
            }

            AutomationActionType.CREATE_AI_BRIEFING -> {
                val msg = CoachMessage(
                    id = UUID.randomUUID().toString(),
                    role = "assistant",
                    content = "## NEXT ACTION\n${action.title.ifBlank { "Review automated briefing from ${wf.name}." }}\n\n## LIFEOS DATA\n- Triggered by ${event.triggerType.label} (${event.sourceTitle}).",
                    status = "sent",
                )
                repo.store.put("coach_messages", msg.id, msg)
                "Posted briefing to Coach"
            }

            AutomationActionType.TRIGGER_HABIT_RECOVERY -> {
                val targetHabit = if (event.sourceRecordId != "global") {
                    repo.store.get<Habit>(event.sourceRecordId)
                } else {
                    repo.store.list<Habit>("habits").firstOrNull { it.active }
                }
                if (targetHabit != null) {
                    val log = HabitLog(
                        id = UUID.randomUUID().toString(),
                        habitId = targetHabit.id,
                        dateKey = today,
                        value = 1.0,
                        note = "Automation grace recovery (${wf.name})",
                        timingStatus = "recovered",
                    )
                    repo.store.put("habit_logs", log.id, log)
                    "Logged grace recovery for \"${targetHabit.title}\""
                } else {
                    "No active habit found for recovery"
                }
            }

            AutomationActionType.NOTIFY_USER -> {
                val title = action.title.ifBlank { wf.name }
                val body = action.detail.ifBlank { "Triggered by ${event.triggerType.label}" }
                val posted = runCatching {
                    val ctx = repo.context
                    ReminderScheduler.ensureChannel(ctx)
                    val prefs = SoundEngine.loadPrefs(ctx)
                    val cat = NotificationCategory.TASK_REMINDER
                    val catCfg = prefs.configFor(cat)
                    if (!ReminderScheduler.hasNotificationPermission(ctx) || !catCfg.enabled) {
                        return@runCatching false
                    }
                    val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                    val tapIntent = Intent(ctx, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    }
                    val notifId = abs(("auto_${wf.id}_${event.eventId}").hashCode())
                    val pending = PendingIntent.getActivity(
                        ctx,
                        notifId,
                        tapIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    )
                    val quiet = SoundEngine.isWithinQuietHours(prefs)
                    val notif = NotificationCompat.Builder(ctx, cat.channelId)
                        .setSmallIcon(R.drawable.lifeos_icon_1796045136725)
                        .setContentTitle(title)
                        .setContentText(if (quiet) "$body (Quiet hours)" else body)
                        .setAutoCancel(true)
                        .setSilent(quiet)
                        .setContentIntent(pending)
                        .build()
                    nm.notify(notifId, notif)
                    true
                }.getOrDefault(false)
                repo.store.logAudit(
                    "automation",
                    "info",
                    "Notification: $title (osPosted=$posted)",
                    body,
                )
                if (posted) "Notified user: $title" else "Logged notification (OS permission/channel off): $title"
            }

            AutomationActionType.ANALYZE_EMAIL_AND_PROPOSE -> {
                val taskTitle = action.title.ifBlank { "Email Follow-Up: ${event.sourceTitle.ifBlank { "Priority Message" }}" }
                val prop = AiProposal(
                    id = "email_prop_${UUID.randomUUID()}",
                    createdAt = now,
                    updatedAt = now,
                    actionType = "CREATE_TASKS",
                    title = taskTitle,
                    explanation = event.metadataText.ifBlank { "Extracted from important incoming email (${event.sourceTitle})." },
                    sourceContext = "Email Intelligence (${wf.name})",
                    priority = action.priority.ifBlank { event.priority.ifBlank { "high" } },
                    dueDate = today,
                    dedupKey = "AUTO_EMAIL_${event.sourceRecordId}_$today",
                )
                repo.store.put("ai_proposals", prop.id, prop)
                "Queued email task proposal \"$taskTitle\""
            }
        }
    }
}

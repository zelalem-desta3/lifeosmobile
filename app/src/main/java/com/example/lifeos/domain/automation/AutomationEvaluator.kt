package com.example.lifeos.domain.automation

import com.example.lifeos.data.db.AutomationWorkflowEntity
import com.example.lifeos.domain.AutomationAction
import com.example.lifeos.domain.AutomationActionType
import com.example.lifeos.domain.AutomationCondition
import com.example.lifeos.domain.AutomationConditionType
import com.example.lifeos.domain.AutomationTriggerEvent
import com.example.lifeos.domain.AutomationTriggerType
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.ZoneId

object AutomationEvaluator {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val PRIORITY_RANK = mapOf("low" to 1, "medium" to 2, "high" to 3, "critical" to 4)

    const val MAX_RECURSION_DEPTH = 1

    fun buildDedupKey(
        workflowId: String,
        event: AutomationTriggerEvent,
        cooldownMinutes: Int,
    ): String {
        val bucketMs = (cooldownMinutes.coerceAtLeast(1) * 60_000L)
        val bucket = event.timestampMs / bucketMs
        return "${workflowId}__${event.triggerType.name}__${event.sourceRecordId}__$bucket"
    }

    fun wouldCauseLoop(workflowId: String, event: AutomationTriggerEvent): Boolean {
        if (event.originWorkflowId == workflowId) return true
        if (event.recursionDepth >= MAX_RECURSION_DEPTH) return true
        return false
    }

    fun decodeConditions(rawJson: String): List<AutomationCondition> =
        runCatching { json.decodeFromString<List<AutomationCondition>>(rawJson) }.getOrDefault(emptyList())

    fun encodeConditions(conditions: List<AutomationCondition>): String = json.encodeToString(conditions)

    fun decodeActions(rawJson: String): List<AutomationAction> =
        runCatching { json.decodeFromString<List<AutomationAction>>(rawJson) }.getOrDefault(emptyList())

    fun encodeActions(actions: List<AutomationAction>): String = json.encodeToString(actions)

    fun matchesAllConditions(
        conditions: List<AutomationCondition>,
        event: AutomationTriggerEvent,
    ): Boolean {
        if (conditions.isEmpty()) return true
        val hour = Instant.ofEpochMilli(event.timestampMs).atZone(ZoneId.systemDefault()).hour
        return conditions.all { cond ->
            when (cond.type) {
                AutomationConditionType.DATE_TIME_WINDOW -> {
                    val parts = cond.value.split("-").mapNotNull { it.trim().toIntOrNull() }
                    if (parts.size == 2) hour in parts[0]..parts[1] else true
                }
                AutomationConditionType.PRIORITY_AT_LEAST -> {
                    val req = PRIORITY_RANK[cond.value.trim().lowercase()] ?: 1
                    val actual = PRIORITY_RANK[event.priority.trim().lowercase()] ?: 2
                    actual >= req
                }
                AutomationConditionType.COMPLETION_STATUS -> {
                    event.completionStatus.equals(cond.value.trim(), ignoreCase = true)
                }
                AutomationConditionType.GOAL_PROGRESS_BELOW -> {
                    val threshold = cond.value.trim().toDoubleOrNull() ?: 100.0
                    (event.goalProgressPct ?: 0.0) < threshold
                }
                AutomationConditionType.AVAILABLE_TIME_AT_LEAST -> {
                    val minMins = cond.value.trim().toIntOrNull() ?: 0
                    event.availableMinutes >= minMins
                }
                AutomationConditionType.BUDGET_THRESHOLD_EXCEEDED -> {
                    val limit = cond.value.trim().toDoubleOrNull() ?: Double.MAX_VALUE
                    event.transactionAmount > limit
                }
                AutomationConditionType.CUSTOM_FIELD_MATCH -> {
                    val needle = cond.value.trim().lowercase()
                    needle.isEmpty() || "${event.sourceTitle} ${event.metadataText}".lowercase().contains(needle)
                }
            }
        }
    }

    fun starterWorkflows(now: Long): List<AutomationWorkflowEntity> = listOf(
        AutomationWorkflowEntity(
            id = "wf_overdue_reschedule",
            name = "Overdue Backlog Recovery",
            description = "When high-priority tasks go overdue, propose Smart Rescheduling & notify.",
            triggerType = AutomationTriggerType.TASK_OVERDUE.name,
            conditionsJson = encodeConditions(listOf(AutomationCondition(AutomationConditionType.PRIORITY_AT_LEAST, "high"))),
            actionsJson = encodeActions(
                listOf(
                    AutomationAction(AutomationActionType.PROPOSE_RESCHEDULING, "Recover overdue priority tasks"),
                    AutomationAction(AutomationActionType.NOTIFY_USER, "Overdue action recovery ready", "Review Smart Schedule proposals in Coach."),
                ),
            ),
            enabled = true,
            userPermitted = true,
            requireApproval = true,
            maxRunsPerDay = 3,
            cooldownMinutes = 120,
            createdAt = now,
            updatedAt = now,
        ),
        AutomationWorkflowEntity(
            id = "wf_habit_miss_recovery",
            name = "Missed Habit Grace Recovery",
            description = "Offer a 2-minute recovery action when a habit is missed.",
            triggerType = AutomationTriggerType.HABIT_MISSED.name,
            conditionsJson = "[]",
            actionsJson = encodeActions(
                listOf(
                    AutomationAction(AutomationActionType.TRIGGER_HABIT_RECOVERY, "Log 2-min minimum recovery"),
                    AutomationAction(AutomationActionType.CREATE_TASK, "2-minute habit reset", "Protect streak momentum today", "medium", 60),
                ),
            ),
            enabled = true,
            userPermitted = true,
            requireApproval = true,
            maxRunsPerDay = 2,
            cooldownMinutes = 240,
            createdAt = now,
            updatedAt = now,
        ),
        AutomationWorkflowEntity(
            id = "wf_focus_finished_digest",
            name = "Deep Work Milestone Logger",
            description = "Notify and generate a progress note after completing a focus sprint.",
            triggerType = AutomationTriggerType.FOCUS_SESSION_FINISHED.name,
            conditionsJson = "[]",
            actionsJson = encodeActions(
                listOf(
                    AutomationAction(AutomationActionType.GENERATE_REPORT, "Focus Sprint Summary"),
                    AutomationAction(AutomationActionType.NOTIFY_USER, "Focus Sprint Logged", "Great deep work block! Take a 5m recovery break."),
                ),
            ),
            enabled = true,
            userPermitted = true,
            requireApproval = false,
            maxRunsPerDay = 6,
            cooldownMinutes = 15,
            createdAt = now,
            updatedAt = now,
        ),
    )
}

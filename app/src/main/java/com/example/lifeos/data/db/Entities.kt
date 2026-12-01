package com.example.lifeos.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "records",
    indices = [
        Index(value = ["collection"]),
        Index(value = ["dirty"]),
    ],
)
data class RecordEntity(
    @PrimaryKey val id: String,
    val collection: String,
    val dataJson: String,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
    val dirty: Int = 1,
    val syncedAt: Long? = null,
    val rev: String? = null,
)

@Entity(tableName = "meta")
data class MetaEntity(
    @PrimaryKey val key: String,
    val value: String,
)

@Entity(
    tableName = "audit_logs",
    indices = [
        Index(value = ["createdAt"]),
        Index(value = ["category"]),
    ],
)
data class AuditLogEntity(
    @PrimaryKey val id: String,
    val createdAt: Long,
    val category: String, // sync | backup | migration | ai | integrity | error | voice | automation
    val severity: String, // info | warn | error
    val message: String,
    val details: String = "",
)

@Entity(
    tableName = "knowledge_edges",
    indices = [
        Index(value = ["fromId"]),
        Index(value = ["toId"]),
        Index(value = ["relationType"]),
    ],
)
data class KnowledgeEdgeEntity(
    @PrimaryKey val id: String,
    val fromId: String,
    val fromType: String,
    val toId: String,
    val toType: String,
    val relationType: String, // supports | blocks | depends_on | derived_from | prepares_for | measures
    val label: String = "",
    val strength: Double = 1.0,
    val notes: String = "",
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
)

@Entity(
    tableName = "automation_workflows",
    indices = [
        Index(value = ["triggerType"]),
        Index(value = ["enabled"]),
    ],
)
data class AutomationWorkflowEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String = "",
    val triggerType: String,
    val conditionsJson: String = "[]",
    val actionsJson: String = "[]",
    val enabled: Boolean = true,
    val userPermitted: Boolean = true,
    val requireApproval: Boolean = false,
    val maxRunsPerDay: Int = 5,
    val cooldownMinutes: Int = 15,
    val version: Int = 1,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
)

@Entity(
    tableName = "automation_executions",
    indices = [
        Index(value = ["workflowId"]),
        Index(value = ["dedupKey"], unique = true),
        Index(value = ["status"]),
    ],
)
data class AutomationExecutionEntity(
    @PrimaryKey val id: String,
    val workflowId: String,
    val dedupKey: String,
    val triggerEventId: String,
    val status: String, // PENDING_APPROVAL | RUNNING | SUCCEEDED | FAILED | RETRY_WAIT | SKIPPED | CANCELLED
    val attempts: Int = 0,
    val maxAttempts: Int = 3,
    val nextRetryAt: Long = 0L,
    val resultSummary: String = "",
    val errorMessage: String = "",
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(
    tableName = "digital_twin_scenarios",
    indices = [
        Index(value = ["domain"]),
        Index(value = ["updatedAt"]),
    ],
)
data class DigitalTwinScenarioEntity(
    @PrimaryKey val id: String,
    val name: String,
    val domain: String,
    val baselineJson: String,
    val assumptionsJson: String,
    val simulationResultJson: String,
    val horizonDays: Int = 90,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
)

@Entity(
    tableName = "voice_history",
    indices = [Index(value = ["createdAt"])],
)
data class VoiceHistoryEntity(
    @PrimaryKey val id: String,
    val transcript: String,
    val intentType: String, // QUESTION | COMMAND | CONFIRMATION_REQUIRED
    val actionName: String,
    val parsedActionJson: String = "{}",
    val responseText: String,
    val requiresConfirmation: Boolean = false,
    val confirmed: Boolean = false,
    val executed: Boolean = false,
    val createdAt: Long,
)

@Entity(
    tableName = "agent_audit_logs",
    indices = [
        Index(value = ["runId"]),
        Index(value = ["agentName"]),
        Index(value = ["createdAt"]),
    ],
)
data class AgentAuditEntity(
    @PrimaryKey val id: String,
    val runId: String,
    val agentName: String,
    val actionType: String,
    val authorized: Boolean,
    val inputSummary: String,
    val outputSummary: String,
    val status: String, // SUCCEEDED | DENIED | VALIDATION_FAILED | ERROR | LIMIT_REACHED
    val durationMs: Long = 0L,
    val createdAt: Long,
)

@Entity(
    tableName = "achievements",
    indices = [
        Index(value = ["achievementKey"], unique = true),
        Index(value = ["unlockedAt"]),
    ],
)
data class AchievementRecordEntity(
    @PrimaryKey val id: String,
    val achievementKey: String,
    val title: String,
    val category: String,
    val xpAwarded: Int,
    val unlockedAt: Long,
    val evidenceSummary: String = "",
)

@Entity(
    tableName = "system_diagnostics",
    indices = [
        Index(value = ["createdAt"]),
        Index(value = ["category"]),
        Index(value = ["resolved"]),
    ],
)
data class SystemDiagnosticEntity(
    @PrimaryKey val id: String,
    val category: String, // DATABASE | NETWORK | PERMISSION | AUTOMATION | AI | CRASH | STORAGE
    val severity: String, // INFO | WARN | ERROR | CRITICAL
    val errorClass: String,
    val message: String,
    val recoverySuggestion: String = "",
    val resolved: Boolean = false,
    val createdAt: Long,
)

@Entity(
    tableName = "ai_memory",
    indices = [
        Index(value = ["category"]),
        Index(value = ["createdAt"]),
        Index(value = ["memoryTier"]),
    ],
)
data class AiMemoryEntity(
    @PrimaryKey val id: String,
    val content: String,
    val category: String = "preference", // preference | fact | goal_context | constraint
    val tags: String = "",
    val sourceType: String = "coach", // coach | voice | manual | agent
    val importance: Int = 3, // 1..5
    val privacySensitive: Boolean = false,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
    val memoryTier: String = "PREFERENCE", // SHORT_TERM | LONG_TERM | EPISODIC | SEMANTIC | PREFERENCE
    val confidence: Double = 0.85,
    val sourceRef: String = "",
    val expiresAt: Long? = null,
    val consolidatedFromIds: String = "",
)

@Entity(
    tableName = "execution_outcomes",
    indices = [
        Index(value = ["domain"]),
        Index(value = ["createdAt"]),
    ],
)
data class ExecutionOutcomeEntity(
    @PrimaryKey val id: String,
    val planId: String = "",
    val sourceType: String, // task | focus | habit | proposal | agent_plan | autonomy_workflow
    val domain: String, // productivity | finance | career | learning | habit | strategy
    val actionTitle: String,
    val predictedSuccessProb: Double = 0.75,
    val actualOutcome: String, // COMPLETED | PARTIAL | MISSED | DELAYED | CANCELLED
    val deltaMinutes: Int = 0,
    val adherenceScore: Double = 1.0, // 0.0..1.0
    val reflectionNote: String = "",
    val createdAt: Long,
)

@Entity(
    tableName = "ai_usage_logs",
    indices = [
        Index(value = ["providerId"]),
        Index(value = ["createdAt"]),
    ],
)
data class AiUsageLogEntity(
    @PrimaryKey val id: String,
    val providerId: String,
    val providerType: String, // GEMINI | OPENAI_COMPATIBLE | LOCAL_DETERMINISTIC
    val model: String,
    val promptTokens: Int = 0,
    val completionTokens: Int = 0,
    val estimatedCostUsd: Double = 0.0,
    val latencyMs: Long = 0L,
    val success: Boolean = true,
    val errorMessage: String = "",
    val createdAt: Long,
)

@Entity(
    tableName = "universal_tool_executions",
    indices = [
        Index(value = ["toolId"]),
        Index(value = ["status"]),
        Index(value = ["createdAt"]),
    ],
)
data class UniversalToolExecutionEntity(
    @PrimaryKey val id: String,
    val toolId: String,
    val callerType: String, // COACH | VOICE | AGENT | AUTOMATION | UI
    val callerId: String = "",
    val authorized: Boolean = true,
    val dedupKey: String = "",
    val status: String, // SUCCEEDED | FAILED | DENIED | TIMEOUT | CANCELLED | VALIDATION_FAILED
    val durationMs: Long = 0L,
    val inputSummary: String = "",
    val outputSummary: String = "",
    val errorMessage: String = "",
    val createdAt: Long,
)


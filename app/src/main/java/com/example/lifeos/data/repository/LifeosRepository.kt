package com.example.lifeos.data.repository

import android.content.Context
import com.example.lifeos.data.assets.AssetRepository
import com.example.lifeos.data.db.AchievementRecordEntity
import com.example.lifeos.data.db.AgentAuditEntity
import com.example.lifeos.data.db.AuditLogEntity
import com.example.lifeos.data.db.AutomationExecutionEntity
import com.example.lifeos.data.db.AutomationWorkflowEntity
import com.example.lifeos.data.db.DigitalTwinScenarioEntity
import com.example.lifeos.data.db.ExecutionOutcomeEntity
import com.example.lifeos.data.db.KnowledgeEdgeEntity
import com.example.lifeos.data.db.LifeosDao
import com.example.lifeos.data.db.LifeosDatabase
import com.example.lifeos.data.db.LifeosReliability
import com.example.lifeos.data.db.LifeosStore
import com.example.lifeos.data.db.AiMemoryEntity
import com.example.lifeos.data.db.AiUsageLogEntity
import com.example.lifeos.data.db.SystemDiagnosticEntity
import com.example.lifeos.data.db.UniversalToolExecutionEntity
import com.example.lifeos.data.db.VoiceHistoryEntity
import com.example.lifeos.data.remote.LifeosApiClient
import com.example.lifeos.data.security.SecureStorage
import com.example.lifeos.domain.automation.AutomationEvaluator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

class LifeosRepository(
    val context: Context,
    val db: LifeosDatabase,
    val dao: LifeosDao = db.lifeosDao(),
    val store: LifeosStore = LifeosStore(dao),
    val assets: AssetRepository = AssetRepository(context),
    val secureStorage: SecureStorage = SecureStorage(context),
    val apiClient: LifeosApiClient = LifeosApiClient(context, secureStorage),
) {
    // ---- Knowledge Graph ----
    fun observeKnowledgeEdges(): Flow<List<KnowledgeEdgeEntity>> = dao.observeKnowledgeEdges()
    suspend fun listKnowledgeEdges(): List<KnowledgeEdgeEntity> = dao.listKnowledgeEdges()
    suspend fun saveKnowledgeEdge(edge: KnowledgeEdgeEntity) = dao.upsertKnowledgeEdge(edge)
    suspend fun deleteKnowledgeEdge(id: String) = dao.softDeleteKnowledgeEdge(id, System.currentTimeMillis())

    // ---- Automation Studio ----
    fun observeAutomationWorkflows(): Flow<List<AutomationWorkflowEntity>> = dao.observeAutomationWorkflows()
    fun observeAutomationExecutions(limit: Int = 100): Flow<List<AutomationExecutionEntity>> = dao.observeAutomationExecutions(limit)
    suspend fun listAutomationWorkflows(): List<AutomationWorkflowEntity> = dao.listAutomationWorkflows()
    suspend fun saveAutomationWorkflow(wf: AutomationWorkflowEntity) = dao.upsertAutomationWorkflow(wf)
    suspend fun deleteAutomationWorkflow(id: String) = dao.softDeleteAutomationWorkflow(id, System.currentTimeMillis())

    fun observeAutomationEmergencyDisabled(): Flow<Boolean> =
        store.observeMeta("automation.emergency_disabled").map { it == "1" }

    suspend fun isAutomationEmergencyDisabled(): Boolean =
        store.getMeta("automation.emergency_disabled") == "1"

    suspend fun setAutomationEmergencyDisabled(disabled: Boolean) {
        store.setMeta("automation.emergency_disabled", if (disabled) "1" else "0")
        store.logAudit(
            "automation",
            if (disabled) "warn" else "info",
            if (disabled) "Global Automation Emergency Kill Switch ACTIVATED" else "Global Automation Engine re-enabled",
        )
    }

    suspend fun ensureStarterWorkflows() {
        val seeded = store.getMeta("automation.starters_seeded") == "1"
        if (!seeded && dao.listAutomationWorkflows().isEmpty()) {
            val now = System.currentTimeMillis()
            AutomationEvaluator.starterWorkflows(now).forEach { dao.upsertAutomationWorkflow(it) }
            store.setMeta("automation.starters_seeded", "1")
        }
    }

    // ---- Digital Twin ----
    fun observeDigitalTwinScenarios(): Flow<List<DigitalTwinScenarioEntity>> = dao.observeDigitalTwinScenarios()
    suspend fun saveDigitalTwinScenario(s: DigitalTwinScenarioEntity) = dao.upsertDigitalTwinScenario(s)
    suspend fun deleteDigitalTwinScenario(id: String) = dao.softDeleteDigitalTwinScenario(id, System.currentTimeMillis())

    // ---- Voice History ----
    fun observeVoiceHistory(limit: Int = 60): Flow<List<VoiceHistoryEntity>> = dao.observeVoiceHistory(limit)
    suspend fun recordVoiceHistory(entry: VoiceHistoryEntity) = dao.insertVoiceHistory(entry)
    suspend fun clearVoiceHistory() = dao.clearVoiceHistory()

    // ---- Agent Audits ----
    fun observeAgentAudits(limit: Int = 100): Flow<List<AgentAuditEntity>> = dao.observeAgentAudits(limit)
    suspend fun recordAgentAudits(entries: List<AgentAuditEntity>) {
        entries.forEach { dao.insertAgentAudit(it) }
    }

    // ---- Achievements ----
    fun observeAchievements(): Flow<List<AchievementRecordEntity>> = dao.observeAchievements()
    suspend fun listAchievements(): List<AchievementRecordEntity> = dao.listAchievements()
    suspend fun insertAchievementsIfNew(items: List<AchievementRecordEntity>) {
        items.forEach { dao.insertAchievementIfNew(it) }
    }

    // ---- AI Memory & Usage (10.0) ----
    fun observeAiMemories(): Flow<List<AiMemoryEntity>> = dao.observeAiMemories()
    suspend fun listAiMemories(): List<AiMemoryEntity> = dao.listAiMemories()
    suspend fun saveAiMemory(entry: AiMemoryEntity) = dao.upsertAiMemory(entry)
    suspend fun deleteAiMemory(id: String) = dao.softDeleteAiMemory(id, System.currentTimeMillis())
    suspend fun clearAiMemories() = dao.clearAiMemories()

    fun observeAiUsageLogs(limit: Int = 100): Flow<List<AiUsageLogEntity>> = dao.observeAiUsageLogs(limit)
    suspend fun listAiUsageLogs(limit: Int = 100): List<AiUsageLogEntity> = dao.listAiUsageLogs(limit)
    suspend fun recordAiUsage(entry: AiUsageLogEntity) = dao.insertAiUsageLog(entry)
    suspend fun clearAiUsageLogs() = dao.clearAiUsageLogs()

    // ---- Universal Tool Executions (10.0) ----
    fun observeUniversalToolExecutions(limit: Int = 100): Flow<List<UniversalToolExecutionEntity>> = dao.observeUniversalToolExecutions(limit)
    suspend fun listUniversalToolExecutions(limit: Int = 100): List<UniversalToolExecutionEntity> = dao.listUniversalToolExecutions(limit)
    suspend fun recordUniversalToolExecution(entry: UniversalToolExecutionEntity) = dao.upsertUniversalToolExecution(entry)

    // ---- Execution Outcomes (LIFEOS X) ----
    fun observeExecutionOutcomes(limit: Int = 120): Flow<List<ExecutionOutcomeEntity>> = dao.observeExecutionOutcomes(limit)
    suspend fun listExecutionOutcomes(limit: Int = 120): List<ExecutionOutcomeEntity> = dao.listExecutionOutcomes(limit)
    suspend fun recordExecutionOutcome(entry: ExecutionOutcomeEntity) = dao.insertExecutionOutcome(entry)

    // ---- System Diagnostics ----
    fun observeSystemDiagnostics(limit: Int = 100): Flow<List<SystemDiagnosticEntity>> = dao.observeSystemDiagnostics(limit)
    suspend fun listSystemDiagnostics(limit: Int = 100): List<SystemDiagnosticEntity> = dao.listSystemDiagnostics(limit)
    suspend fun logSystemDiagnostic(
        category: String,
        severity: String,
        errorClass: String,
        message: String,
        recoverySuggestion: String = "",
    ) {
        dao.insertSystemDiagnostic(
            SystemDiagnosticEntity(
                id = UUID.randomUUID().toString(),
                category = category,
                severity = severity,
                errorClass = errorClass,
                message = LifeosReliability.redactSensitive(message).take(300),
                recoverySuggestion = recoverySuggestion,
                resolved = false,
                createdAt = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun resolveAllSystemDiagnostics() = dao.resolveAllDiagnostics()
    fun observeAuditLogs(limit: Int = 60): Flow<List<AuditLogEntity>> = store.observeAuditLogs(limit)

    // ---- Secure Full Data Wipe ----
    suspend fun wipeAllDataAndSecrets() {
        dao.wipeAllTables()
        secureStorage.wipeAllSecrets()
        LifeosReliability.wipeLocalBackupArtifacts(context)
    }
}

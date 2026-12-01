package com.example.lifeos.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface LifeosDao {
    @Query("SELECT * FROM records WHERE collection = :collection AND deletedAt IS NULL ORDER BY updatedAt DESC")
    fun observeCollection(collection: String): Flow<List<RecordEntity>>

    @Query("SELECT * FROM records WHERE collection = :collection AND deletedAt IS NULL ORDER BY updatedAt DESC")
    suspend fun listCollection(collection: String): List<RecordEntity>

    @Query("SELECT * FROM records WHERE id = :id AND deletedAt IS NULL LIMIT 1")
    suspend fun getById(id: String): RecordEntity?

    @Query("SELECT * FROM records WHERE id = :id LIMIT 1")
    suspend fun getRawById(id: String): RecordEntity?

    @Query("SELECT * FROM records")
    suspend fun listAllRaw(): List<RecordEntity>

    @Query("SELECT COUNT(*) FROM records WHERE dirty = 1 AND collection != 'vault'")
    fun observeDirtyCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM records WHERE dirty = 1 AND collection != 'vault'")
    suspend fun dirtyCount(): Int

    @Query("UPDATE records SET dirty = 1 WHERE collection != 'vault'")
    suspend fun markAllSyncableRecordsDirty()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecord(record: RecordEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecords(records: List<RecordEntity>)

    @Transaction
    suspend fun upsertRecordsTransactionally(records: List<RecordEntity>) {
        upsertRecords(records)
    }

    @Query("UPDATE records SET deletedAt = :deletedAt, updatedAt = :deletedAt, dirty = 1 WHERE id = :id")
    suspend fun softDeleteRecord(id: String, deletedAt: Long)

    @Query("SELECT value FROM meta WHERE key = :key LIMIT 1")
    fun observeMeta(key: String): Flow<String?>

    @Query("SELECT value FROM meta WHERE key = :key LIMIT 1")
    suspend fun getMeta(key: String): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMeta(meta: MetaEntity)

    @Query("SELECT * FROM audit_logs ORDER BY createdAt DESC LIMIT :limit")
    fun observeRecentAuditLogs(limit: Int = 50): Flow<List<AuditLogEntity>>

    @Query("SELECT * FROM audit_logs ORDER BY createdAt DESC LIMIT :limit")
    suspend fun listRecentAuditLogs(limit: Int = 50): List<AuditLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAuditLog(entry: AuditLogEntity)

    @Query("DELETE FROM audit_logs WHERE createdAt < :olderThanMs")
    suspend fun pruneAuditLogs(olderThanMs: Long)

    // ---- Knowledge Graph ----
    @Query("SELECT * FROM knowledge_edges WHERE deletedAt IS NULL ORDER BY updatedAt DESC")
    fun observeKnowledgeEdges(): Flow<List<KnowledgeEdgeEntity>>

    @Query("SELECT * FROM knowledge_edges WHERE deletedAt IS NULL ORDER BY updatedAt DESC")
    suspend fun listKnowledgeEdges(): List<KnowledgeEdgeEntity>

    @Query("SELECT * FROM knowledge_edges WHERE id = :id AND deletedAt IS NULL LIMIT 1")
    suspend fun getKnowledgeEdge(id: String): KnowledgeEdgeEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertKnowledgeEdge(edge: KnowledgeEdgeEntity)

    @Query("UPDATE knowledge_edges SET deletedAt = :deletedAt, updatedAt = :deletedAt WHERE id = :id")
    suspend fun softDeleteKnowledgeEdge(id: String, deletedAt: Long)

    // ---- Automation Studio ----
    @Query("SELECT * FROM automation_workflows WHERE deletedAt IS NULL ORDER BY updatedAt DESC")
    fun observeAutomationWorkflows(): Flow<List<AutomationWorkflowEntity>>

    @Query("SELECT * FROM automation_workflows WHERE deletedAt IS NULL ORDER BY updatedAt DESC")
    suspend fun listAutomationWorkflows(): List<AutomationWorkflowEntity>

    @Query("SELECT * FROM automation_workflows WHERE id = :id AND deletedAt IS NULL LIMIT 1")
    suspend fun getAutomationWorkflow(id: String): AutomationWorkflowEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAutomationWorkflow(workflow: AutomationWorkflowEntity)

    @Query("UPDATE automation_workflows SET deletedAt = :deletedAt, updatedAt = :deletedAt WHERE id = :id")
    suspend fun softDeleteAutomationWorkflow(id: String, deletedAt: Long)

    @Query("SELECT * FROM automation_executions ORDER BY createdAt DESC LIMIT :limit")
    fun observeAutomationExecutions(limit: Int = 100): Flow<List<AutomationExecutionEntity>>

    @Query("SELECT * FROM automation_executions ORDER BY createdAt DESC LIMIT :limit")
    suspend fun listAutomationExecutions(limit: Int = 100): List<AutomationExecutionEntity>

    @Query("SELECT * FROM automation_executions WHERE dedupKey = :dedupKey LIMIT 1")
    suspend fun findAutomationExecutionByDedupKey(dedupKey: String): AutomationExecutionEntity?

    @Query("SELECT * FROM automation_executions WHERE status = 'RETRY_WAIT' AND nextRetryAt <= :nowMs ORDER BY nextRetryAt ASC")
    suspend fun listDueAutomationRetries(nowMs: Long): List<AutomationExecutionEntity>

    @Query("SELECT COUNT(*) FROM automation_executions WHERE workflowId = :workflowId AND createdAt >= :sinceMs AND status IN ('SUCCEEDED', 'RUNNING', 'PENDING_APPROVAL')")
    suspend fun countWorkflowExecutionsSince(workflowId: String, sinceMs: Long): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAutomationExecutionIfNew(execution: AutomationExecutionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAutomationExecution(execution: AutomationExecutionEntity)

    // ---- Digital Twin ----
    @Query("SELECT * FROM digital_twin_scenarios WHERE deletedAt IS NULL ORDER BY updatedAt DESC")
    fun observeDigitalTwinScenarios(): Flow<List<DigitalTwinScenarioEntity>>

    @Query("SELECT * FROM digital_twin_scenarios WHERE deletedAt IS NULL ORDER BY updatedAt DESC")
    suspend fun listDigitalTwinScenarios(): List<DigitalTwinScenarioEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDigitalTwinScenario(scenario: DigitalTwinScenarioEntity)

    @Query("UPDATE digital_twin_scenarios SET deletedAt = :deletedAt, updatedAt = :deletedAt WHERE id = :id")
    suspend fun softDeleteDigitalTwinScenario(id: String, deletedAt: Long)

    // ---- Voice History ----
    @Query("SELECT * FROM voice_history ORDER BY createdAt DESC LIMIT :limit")
    fun observeVoiceHistory(limit: Int = 60): Flow<List<VoiceHistoryEntity>>

    @Query("SELECT * FROM voice_history ORDER BY createdAt DESC LIMIT :limit")
    suspend fun listVoiceHistory(limit: Int = 60): List<VoiceHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVoiceHistory(entry: VoiceHistoryEntity)

    @Query("DELETE FROM voice_history")
    suspend fun clearVoiceHistory()

    // ---- Agent Audit Logs ----
    @Query("SELECT * FROM agent_audit_logs ORDER BY createdAt DESC LIMIT :limit")
    fun observeAgentAudits(limit: Int = 100): Flow<List<AgentAuditEntity>>

    @Query("SELECT * FROM agent_audit_logs ORDER BY createdAt DESC LIMIT :limit")
    suspend fun listAgentAudits(limit: Int = 100): List<AgentAuditEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAgentAudit(entry: AgentAuditEntity)

    // ---- Achievements ----
    @Query("SELECT * FROM achievements ORDER BY unlockedAt DESC")
    fun observeAchievements(): Flow<List<AchievementRecordEntity>>

    @Query("SELECT * FROM achievements ORDER BY unlockedAt DESC")
    suspend fun listAchievements(): List<AchievementRecordEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAchievementIfNew(achievement: AchievementRecordEntity): Long

    // ---- System Diagnostics ----
    @Query("SELECT * FROM system_diagnostics ORDER BY createdAt DESC LIMIT :limit")
    fun observeSystemDiagnostics(limit: Int = 100): Flow<List<SystemDiagnosticEntity>>

    @Query("SELECT * FROM system_diagnostics ORDER BY createdAt DESC LIMIT :limit")
    suspend fun listSystemDiagnostics(limit: Int = 100): List<SystemDiagnosticEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSystemDiagnostic(entry: SystemDiagnosticEntity)

    @Query("UPDATE system_diagnostics SET resolved = 1 WHERE resolved = 0")
    suspend fun resolveAllDiagnostics()

    @Query("SELECT * FROM automation_executions WHERE id = :id LIMIT 1")
    suspend fun getAutomationExecution(id: String): AutomationExecutionEntity?

    // ---- AI Memory (10.0) ----
    @Query("SELECT * FROM ai_memory WHERE deletedAt IS NULL ORDER BY importance DESC, updatedAt DESC")
    fun observeAiMemories(): Flow<List<AiMemoryEntity>>

    @Query("SELECT * FROM ai_memory WHERE deletedAt IS NULL ORDER BY importance DESC, updatedAt DESC")
    suspend fun listAiMemories(): List<AiMemoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAiMemory(entry: AiMemoryEntity)

    @Query("UPDATE ai_memory SET deletedAt = :deletedAt, updatedAt = :deletedAt WHERE id = :id")
    suspend fun softDeleteAiMemory(id: String, deletedAt: Long)

    @Query("DELETE FROM ai_memory")
    suspend fun clearAiMemories()

    // ---- AI Usage & Cost Ledger (10.0) ----
    @Query("SELECT * FROM ai_usage_logs ORDER BY createdAt DESC LIMIT :limit")
    fun observeAiUsageLogs(limit: Int = 100): Flow<List<AiUsageLogEntity>>

    @Query("SELECT * FROM ai_usage_logs ORDER BY createdAt DESC LIMIT :limit")
    suspend fun listAiUsageLogs(limit: Int = 100): List<AiUsageLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAiUsageLog(entry: AiUsageLogEntity)

    @Query("DELETE FROM ai_usage_logs")
    suspend fun clearAiUsageLogs()

    // ---- Universal Tool Executions (10.0) ----
    @Query("SELECT * FROM universal_tool_executions ORDER BY createdAt DESC LIMIT :limit")
    fun observeUniversalToolExecutions(limit: Int = 100): Flow<List<UniversalToolExecutionEntity>>

    @Query("SELECT * FROM universal_tool_executions ORDER BY createdAt DESC LIMIT :limit")
    suspend fun listUniversalToolExecutions(limit: Int = 100): List<UniversalToolExecutionEntity>

    @Query("SELECT * FROM universal_tool_executions WHERE dedupKey = :dedupKey AND status = 'SUCCEEDED' LIMIT 1")
    suspend fun findUniversalToolExecutionByDedupKey(dedupKey: String): UniversalToolExecutionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUniversalToolExecution(entry: UniversalToolExecutionEntity)

    // ---- Execution Outcomes (LIFEOS X Layer 6) ----
    @Query("SELECT * FROM execution_outcomes ORDER BY createdAt DESC LIMIT :limit")
    fun observeExecutionOutcomes(limit: Int = 120): Flow<List<ExecutionOutcomeEntity>>

    @Query("SELECT * FROM execution_outcomes ORDER BY createdAt DESC LIMIT :limit")
    suspend fun listExecutionOutcomes(limit: Int = 120): List<ExecutionOutcomeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExecutionOutcome(entry: ExecutionOutcomeEntity)

    @Query("DELETE FROM execution_outcomes")
    suspend fun deleteAllExecutionOutcomes()

    // ---- Secure Deletion / Full Wipe ----
    @Query("DELETE FROM records")
    suspend fun deleteAllRecords()
    @Query("DELETE FROM meta")
    suspend fun deleteAllMeta()
    @Query("DELETE FROM audit_logs")
    suspend fun deleteAllAuditLogs()
    @Query("DELETE FROM knowledge_edges")
    suspend fun deleteAllKnowledgeEdges()
    @Query("DELETE FROM automation_workflows")
    suspend fun deleteAllAutomationWorkflows()
    @Query("DELETE FROM automation_executions")
    suspend fun deleteAllAutomationExecutions()
    @Query("DELETE FROM digital_twin_scenarios")
    suspend fun deleteAllDigitalTwinScenarios()
    @Query("DELETE FROM agent_audit_logs")
    suspend fun deleteAllAgentAudits()
    @Query("DELETE FROM achievements")
    suspend fun deleteAllAchievements()
    @Query("DELETE FROM system_diagnostics")
    suspend fun deleteAllSystemDiagnostics()
    @Query("DELETE FROM universal_tool_executions")
    suspend fun deleteAllUniversalToolExecutions()

    @Transaction
    suspend fun wipeAllTables() {
        deleteAllRecords()
        deleteAllMeta()
        deleteAllAuditLogs()
        deleteAllKnowledgeEdges()
        deleteAllAutomationWorkflows()
        deleteAllAutomationExecutions()
        deleteAllDigitalTwinScenarios()
        clearVoiceHistory()
        deleteAllAgentAudits()
        deleteAllAchievements()
        deleteAllSystemDiagnostics()
        clearAiMemories()
        clearAiUsageLogs()
        deleteAllUniversalToolExecutions()
        deleteAllExecutionOutcomes()
    }
}


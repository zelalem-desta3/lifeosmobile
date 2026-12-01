package com.example.lifeos.ui.viewmodel

import com.example.lifeos.data.db.AiMemoryEntity
import com.example.lifeos.data.db.ExecutionOutcomeEntity
import com.example.lifeos.data.repository.LifeosRepository
import com.example.lifeos.domain.AutonomyLevel
import com.example.lifeos.domain.AutonomyState
import com.example.lifeos.domain.DeviceIntegrationPrefs
import com.example.lifeos.domain.FeatureRecord
import com.example.lifeos.domain.Goal
import com.example.lifeos.domain.Habit
import com.example.lifeos.domain.HabitLog
import com.example.lifeos.domain.MemoryTier
import com.example.lifeos.domain.PerformanceTelemetry
import com.example.lifeos.domain.TaskItem
import com.example.lifeos.domain.TwinAssumptions
import com.example.lifeos.domain.TwinScenarioDomain
import com.example.lifeos.domain.TwinScenarioPack
import com.example.lifeos.domain.ai.AiMemoryEngine
import com.example.lifeos.domain.ai.OutcomeLearningEngine
import com.example.lifeos.domain.ai.OutcomeLearningSummary
import com.example.lifeos.domain.ai.ReasoningEngine
import com.example.lifeos.domain.ai.ReasoningTrace
import com.example.lifeos.domain.finance.FinanceHealthReport
import com.example.lifeos.domain.finance.FinanceIntelligenceEngine
import com.example.lifeos.domain.twin.DigitalTwinEngine
import com.example.lifeos.domain.usecase.SystemDiagnosticsUseCase
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

/**
 * Coordinates LIFEOS X capabilities (Autonomy Control Plane, 5-Tier Memory Consolidation,
 * ReasoningEngine, Outcome Learning Loop, Financial Command Center, Scenario Packs,
 * Device Revocation, and Self-Improvement Telemetry).
 */
class LifeosXDelegate(
    val repo: LifeosRepository,
    val diagnosticsUseCase: SystemDiagnosticsUseCase,
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    suspend fun saveAutonomyState(state: AutonomyState) {
        val next = state.copy(updatedAt = System.currentTimeMillis())
        repo.store.setMeta(AUTONOMY_STATE_META, json.encodeToString(next))
        if (next.emergencyStopped != repo.isAutomationEmergencyDisabled()) {
            repo.setAutomationEmergencyDisabled(next.emergencyStopped)
        }
        repo.store.logAudit(
            "autonomy",
            if (next.emergencyStopped) "warn" else "info",
            "Autonomy=${next.level.name}, paused=${next.globalPaused}, emergencyStop=${next.emergencyStopped}",
        )
    }

    suspend fun updateAutonomyLevel(current: AutonomyState, level: AutonomyLevel): AutonomyState {
        val next = current.copy(level = level, updatedAt = System.currentTimeMillis())
        saveAutonomyState(next)
        return next
    }

    suspend fun saveDeviceIntegrationPrefs(prefs: DeviceIntegrationPrefs) {
        repo.store.setMeta(DEVICE_INTEGRATION_PREFS_META, json.encodeToString(prefs))
    }

    suspend fun saveTieredMemory(
        content: String,
        category: String,
        tier: MemoryTier,
        tags: String,
        importance: Int,
        privacySensitive: Boolean,
        sourceRef: String = "manual",
    ) {
        if (content.isBlank()) return
        val mem = AiMemoryEngine.buildMemoryEntity(
            content = content,
            category = category,
            tags = tags,
            sourceType = "manual",
            importance = importance,
            privacySensitive = privacySensitive,
            memoryTier = tier,
            sourceRef = sourceRef,
        )
        repo.saveAiMemory(mem)
    }

    suspend fun consolidateAiMemories(): Int {
        val all = repo.listAiMemories()
        val expired = AiMemoryEngine.pruneExpiredIds(all)
        expired.forEach { repo.deleteAiMemory(it) }
        val active = all.filter { it.id !in expired }
        val result = AiMemoryEngine.consolidateMemories(active)
        result.removedIds.forEach { repo.deleteAiMemory(it) }
        result.createdOrUpdated.forEach { repo.saveAiMemory(it) }
        return result.mergedCount
    }

    suspend fun correctAiMemory(
        existing: AiMemoryEntity,
        newContent: String,
        newTier: MemoryTier?,
        newImportance: Int?,
    ) {
        val updated = AiMemoryEngine.correctMemory(existing, newContent, newTier, newImportance)
        repo.saveAiMemory(updated)
    }

    suspend fun recordExecutionOutcome(
        planId: String = "",
        sourceType: String,
        domain: String,
        actionTitle: String,
        predictedSuccessProb: Double = 0.75,
        actualOutcome: String,
        deltaMinutes: Int = 0,
        reflectionNote: String = "",
    ) {
        val entity = OutcomeLearningEngine.buildOutcome(
            planId = planId,
            sourceType = sourceType,
            domain = domain,
            actionTitle = actionTitle,
            predictedSuccessProb = predictedSuccessProb,
            actualOutcome = actualOutcome,
            deltaMinutes = deltaMinutes,
            reflectionNote = reflectionNote,
        )
        repo.recordExecutionOutcome(entity)
    }

    fun summarizeOutcomes(outcomes: List<ExecutionOutcomeEntity>): OutcomeLearningSummary =
        OutcomeLearningEngine.summarize(outcomes)

    fun buildReasoningTrace(
        objective: String,
        goals: List<Goal>,
        tasks: List<TaskItem>,
        habits: List<Habit>,
        habitLogs: List<HabitLog>,
        wellbeingEntries: List<FeatureRecord>,
        financeEntries: List<FeatureRecord>,
        outcomes: List<ExecutionOutcomeEntity>,
        autonomyState: AutonomyState,
        dailyCapacityMinutes: Int,
    ): ReasoningTrace = ReasoningEngine.reason(
        objective = objective,
        goals = goals,
        tasks = tasks,
        habits = habits,
        habitLogs = habitLogs,
        wellbeingEntries = wellbeingEntries,
        financeEntries = financeEntries,
        outcomes = outcomes,
        autonomyState = autonomyState,
        dailyCapacityMinutes = dailyCapacityMinutes,
    )

    fun analyzeFinance(
        entries: List<FeatureRecord>,
        budgets: List<FeatureRecord>,
        savingsGoals: List<FeatureRecord>,
        debts: List<FeatureRecord>,
        recurring: List<FeatureRecord>,
    ): FinanceHealthReport = FinanceIntelligenceEngine.analyze(entries, budgets, savingsGoals, debts, recurring)

    suspend fun saveFinanceSubRecord(collection: String, fields: Map<String, String>, status: String) {
        val rec = FeatureRecord(
            id = UUID.randomUUID().toString(),
            fields = fields,
            status = status,
        )
        repo.store.put(collection, rec.id, rec)
    }

    fun simulateTwinScenarioPack(
        domain: TwinScenarioDomain,
        baseline: TwinAssumptions,
        userDefined: TwinAssumptions,
        activeGoalsCount: Int,
        openTasksCount: Int,
    ): TwinScenarioPack = DigitalTwinEngine.simulateScenarioPack(domain, baseline, userDefined, activeGoalsCount, openTasksCount)

    suspend fun collectPerformanceTelemetry(): PerformanceTelemetry =
        diagnosticsUseCase.collectPerformanceTelemetry()

    companion object {
        const val AUTONOMY_STATE_META = "prefs.autonomy_state"
        const val DEVICE_INTEGRATION_PREFS_META = "prefs.device_integrations"
    }
}

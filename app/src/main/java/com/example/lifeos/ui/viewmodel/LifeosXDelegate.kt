package com.example.lifeos.ui.viewmodel

import com.example.lifeos.data.db.AiMemoryEntity
import com.example.lifeos.data.db.AutomationWorkflowEntity
import com.example.lifeos.data.db.ExecutionOutcomeEntity
import com.example.lifeos.data.repository.LifeosRepository
import com.example.lifeos.domain.AutomationTemplateItem
import com.example.lifeos.domain.AutonomyLevel
import com.example.lifeos.domain.AutonomyState
import com.example.lifeos.domain.DailyMission
import com.example.lifeos.domain.DeviceIntegrationPrefs
import com.example.lifeos.domain.FeatureFlagsConfig
import com.example.lifeos.domain.FeatureRecord
import com.example.lifeos.domain.FocusRoomConfig
import com.example.lifeos.domain.Goal
import com.example.lifeos.domain.Habit
import com.example.lifeos.domain.HabitLog
import com.example.lifeos.domain.LearningRoadmap
import com.example.lifeos.domain.LifeXFeatureFlag
import com.example.lifeos.domain.MemoryTier
import com.example.lifeos.domain.MissionClaimRecord
import com.example.lifeos.domain.PerformanceTelemetry
import com.example.lifeos.domain.ResearchDiscovery
import com.example.lifeos.domain.ResearchTopic
import com.example.lifeos.domain.RollbackCheckpoint
import com.example.lifeos.domain.SkillAssessmentOutcome
import com.example.lifeos.domain.SkillItem
import com.example.lifeos.domain.SkillNodeProgress
import com.example.lifeos.domain.SkillTreeNode
import com.example.lifeos.domain.TaskItem
import com.example.lifeos.domain.TwinAssumptions
import com.example.lifeos.domain.TwinScenarioDomain
import com.example.lifeos.domain.TwinScenarioPack
import com.example.lifeos.domain.WealthMissionItem
import com.example.lifeos.domain.ai.AiMemoryEngine
import com.example.lifeos.domain.ai.OutcomeLearningEngine
import com.example.lifeos.domain.ai.OutcomeLearningSummary
import com.example.lifeos.domain.ai.ReasoningEngine
import com.example.lifeos.domain.ai.ReasoningTrace
import com.example.lifeos.domain.finance.FinanceHealthReport
import com.example.lifeos.domain.finance.FinanceIntelligenceEngine
import com.example.lifeos.domain.lifex.PortableDataImporter
import com.example.lifeos.domain.lifex.PortableImportBundle
import com.example.lifeos.domain.lifex.SkillTreeEngine
import com.example.lifeos.domain.twin.DigitalTwinEngine
import com.example.lifeos.domain.usecase.SystemDiagnosticsUseCase
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

/**
 * Coordinates LIFEOS X capabilities:
 * - Autonomy Control Plane, 5-Tier Memory Consolidation, ReasoningEngine, Outcome Learning Loop,
 *   Financial Intelligence, Scenario Packs, Device Revocation, Telemetry
 * - Feature Flags & Safe Rollback Checkpoints
 * - Skill Tree Mastery Assessment & Career/Roadmap Sync
 * - Daily Missions, Focus Rooms, Research Radar, Wealth Missions, Automation Marketplace & Portable Import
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

    // ==================== SAFE EVOLUTION: FEATURE FLAGS & ROLLBACK ====================

    suspend fun saveFeatureFlags(config: FeatureFlagsConfig) {
        repo.store.setMeta(FEATURE_FLAGS_META, json.encodeToString(config))
        repo.store.logAudit(
            "migration",
            "info",
            "Updated LIFEOS X feature flags (${config.disabledFlags.size} disabled)",
        )
    }

    suspend fun toggleFeatureFlag(
        current: FeatureFlagsConfig,
        flag: LifeXFeatureFlag,
        enabled: Boolean,
    ): FeatureFlagsConfig {
        saveRollbackCheckpoint("Before toggling ${flag.title}", current)
        val next = current.withFlag(flag, enabled)
        saveFeatureFlags(next)
        return next
    }

    suspend fun saveRollbackCheckpoint(label: String, config: FeatureFlagsConfig): RollbackCheckpoint {
        val cp = RollbackCheckpoint(
            id = UUID.randomUUID().toString(),
            label = label,
            featureFlags = config,
            createdAt = System.currentTimeMillis(),
        )
        repo.store.put("rollback_checkpoints", cp.id, cp)
        return cp
    }

    suspend fun restoreLatestRollbackCheckpoint(): RollbackCheckpoint? {
        val latest = repo.store.list<RollbackCheckpoint>("rollback_checkpoints")
            .maxByOrNull { it.createdAt } ?: return null
        saveFeatureFlags(latest.featureFlags)
        repo.store.logAudit("migration", "warn", "Rolled back LIFEOS X flags to '${latest.label}'")
        return latest
    }

    // ==================== SKILL TREE & MASTERY LAB ====================

    suspend fun submitSkillAssessment(
        node: SkillTreeNode,
        selectedAnswers: Map<String, Int>,
        labSubmission: String,
        existingProgress: List<SkillNodeProgress>,
        existingSkills: List<SkillItem>,
        existingRoadmaps: List<LearningRoadmap>,
    ): SkillAssessmentOutcome {
        val existing = existingProgress.firstOrNull { it.nodeId == node.id }
        val outcome = SkillTreeEngine.evaluateAssessment(
            node = node,
            selectedAnswers = selectedAnswers,
            labSubmission = labSubmission,
            existing = existing,
            allProgress = existingProgress,
        )
        repo.store.put("skill_tree_progress", node.id, outcome.progress)

        if (outcome.passedNow) {
            val syncedSkill = SkillTreeEngine.syncLinkedSkillItem(existingSkills, node, outcome.domainMasteryPct)
            repo.store.put("skills_inventory", syncedSkill.id, syncedSkill, syncedSkill.createdAt.takeIf { it > 0L })

            val syncedRoadmap = SkillTreeEngine.syncLinkedRoadmap(existingRoadmaps, node, outcome.domainMasteryPct)
            repo.store.put("learning_roadmaps", syncedRoadmap.id, syncedRoadmap, syncedRoadmap.createdAt.takeIf { it > 0L })

            recordExecutionOutcome(
                sourceType = "skill_assessment",
                domain = "learning",
                actionTitle = "Mastered ${node.title}",
                actualOutcome = "COMPLETED",
                reflectionNote = "Quiz ${outcome.progress.quizScorePct}% · Domain ${outcome.domainMasteryPct}%",
            )
            repo.store.logAudit("learning", "info", outcome.summary)
        }
        return outcome
    }

    // ==================== MISSIONS, FOCUS ROOMS, RESEARCH, WEALTH, MARKETPLACE ====================

    suspend fun claimDailyMission(mission: DailyMission): Boolean {
        val claimId = "claim_${mission.id}"
        val existing = repo.store.list<MissionClaimRecord>("mission_claims").any { it.id == claimId }
        if (existing) return false
        val rec = MissionClaimRecord(
            id = claimId,
            missionId = mission.id,
            dateKey = mission.dateKey,
            xpAwarded = mission.xpReward,
        )
        repo.store.put("mission_claims", rec.id, rec)
        return true
    }

    suspend fun saveFocusRoomConfig(config: FocusRoomConfig) {
        repo.store.setMeta(FOCUS_ROOM_META, json.encodeToString(config))
    }

    suspend fun saveResearchTopic(topic: ResearchTopic) {
        repo.store.put("research_topics", topic.id, topic, topic.createdAt)
    }

    suspend fun deleteResearchTopic(id: String) = repo.store.remove(id)

    suspend fun saveResearchDiscovery(discovery: ResearchDiscovery, topics: List<ResearchTopic>) {
        repo.store.put("research_discoveries", discovery.id, discovery, discovery.createdAt)
        topics.firstOrNull { it.id == discovery.topicId }?.let { t ->
            val updatedDigest = if (t.summaryDigest.isBlank()) discovery.keyTakeaway else {
                "${t.summaryDigest}\n• ${discovery.title}: ${discovery.keyTakeaway}".take(1000)
            }
            saveResearchTopic(t.copy(summaryDigest = updatedDigest, updatedAt = System.currentTimeMillis()))
        }
    }

    suspend fun saveWealthMission(mission: WealthMissionItem) {
        repo.store.put("wealth_missions", mission.id, mission, mission.createdAt)
    }

    suspend fun deleteWealthMission(id: String) = repo.store.remove(id)

    suspend fun installMarketplaceWorkflow(template: AutomationTemplateItem): String {
        val id = "mkt_${template.id}"
        val now = System.currentTimeMillis()
        val entity = AutomationWorkflowEntity(
            id = id,
            name = template.title,
            description = template.description,
            triggerType = template.triggerType.name,
            conditionsJson = json.encodeToString(template.conditions),
            actionsJson = json.encodeToString(template.actions),
            enabled = true,
            userPermitted = true,
            requireApproval = template.requireApproval,
            maxRunsPerDay = 5,
            cooldownMinutes = template.cooldownMinutes,
            version = 1,
            createdAt = now,
            updatedAt = now,
        )
        repo.saveAutomationWorkflow(entity)
        repo.store.logAudit("automation", "info", "Installed Marketplace template: ${template.title}")
        return id
    }

    suspend fun importPortableData(rawContent: String, fileNameHint: String): Result<PortableImportBundle> {
        val parsed = PortableDataImporter.parse(rawContent, fileNameHint).getOrElse { return Result.failure(it) }
        parsed.tasksToCreate.forEach { t ->
            repo.store.put("tasks", t.id, t, t.createdAt)
        }
        parsed.notesToCreate.forEach { n ->
            repo.store.put("knowledge_notes", n.id, n, n.createdAt)
        }
        repo.store.logAudit("import", "info", parsed.summary)
        return Result.success(parsed)
    }

    companion object {
        const val AUTONOMY_STATE_META = "prefs.autonomy_state"
        const val DEVICE_INTEGRATION_PREFS_META = "prefs.device_integrations"
        const val FEATURE_FLAGS_META = "prefs.feature_flags_x"
        const val FOCUS_ROOM_META = "prefs.focus_room_x"
    }
}

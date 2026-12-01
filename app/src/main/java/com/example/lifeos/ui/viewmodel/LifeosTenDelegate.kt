package com.example.lifeos.ui.viewmodel

import android.app.Application
import com.example.lifeos.data.db.AutomationExecutionEntity
import com.example.lifeos.data.db.AutomationWorkflowEntity
import com.example.lifeos.data.db.BackupValidationReport
import com.example.lifeos.data.db.ConflictStrategy
import com.example.lifeos.data.db.LifeosReliability
import com.example.lifeos.data.remote.AiPlatformService
import com.example.lifeos.data.repository.LifeosRepository
import com.example.lifeos.domain.AgentPermissionConfig
import com.example.lifeos.domain.AiMemoryPrivacyConfig
import com.example.lifeos.domain.AiPlatformPrefs
import com.example.lifeos.domain.AiPlatformResponse
import com.example.lifeos.domain.AiProviderConfig
import com.example.lifeos.domain.AiProviderTestResult
import com.example.lifeos.domain.AutomationDryRunResult
import com.example.lifeos.domain.AutonomyState
import com.example.lifeos.domain.AutomationTriggerEvent
import com.example.lifeos.domain.AutomationTriggerType
import com.example.lifeos.domain.CareerObjective
import com.example.lifeos.domain.Checkin
import com.example.lifeos.domain.CoachMessage
import com.example.lifeos.domain.CommandCenterLayoutConfig
import com.example.lifeos.domain.CommandCenterWidgetId
import com.example.lifeos.domain.DailyReflection
import com.example.lifeos.domain.DuplicateCandidate
import com.example.lifeos.domain.FeatureRecord
import com.example.lifeos.domain.Goal
import com.example.lifeos.domain.Habit
import com.example.lifeos.domain.HabitLog
import com.example.lifeos.domain.IntelligencePrivacyConfig
import com.example.lifeos.domain.KnowledgeNode
import com.example.lifeos.domain.LearningRoadmap
import com.example.lifeos.domain.Milestone
import com.example.lifeos.domain.PersonalPerformanceReport
import com.example.lifeos.domain.SkillItem
import com.example.lifeos.domain.TaskItem
import com.example.lifeos.domain.UniversalToolOutcome
import com.example.lifeos.domain.UniversalToolRequest
import com.example.lifeos.domain.ai.AiMemoryEngine
import com.example.lifeos.domain.career.CareerLearningEngine
import com.example.lifeos.domain.knowledge.KnowledgeGraphEngine
import com.example.lifeos.domain.predictive.PredictiveEngine
import com.example.lifeos.domain.tools.UniversalToolRegistry
import com.example.lifeos.domain.usecase.AutomationEngineUseCase
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

/**
 * Coordinates LIFEOS 10.0 capabilities (Multi-Provider AI, Personal AI Memory,
 * Universal Tool Execution, Automation 10.0, Performance Reports, Cross-Module Provenance,
 * Encrypted Backups & Full Wipe) so [LifeosViewModel] stays modular and clean.
 */
class LifeosTenDelegate(
    private val app: Application,
    val repo: LifeosRepository,
    val toolRegistry: UniversalToolRegistry,
    val aiPlatform: AiPlatformService,
    val automationUseCase: AutomationEngineUseCase,
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    suspend fun chatWithAiPlatform(
        systemPrompt: String,
        history: List<CoachMessage>,
        userPrompt: String,
        privacy: IntelligencePrivacyConfig,
        perms: AgentPermissionConfig,
        autonomyState: AutonomyState = AutonomyState(),
    ): AiPlatformResponse = aiPlatform.chat(systemPrompt, history, userPrompt, privacy, perms, autonomyState = autonomyState)

    suspend fun saveAiPlatformPrefs(prefs: AiPlatformPrefs) = aiPlatform.savePrefs(prefs)

    suspend fun testProviderConnection(config: AiProviderConfig): AiProviderTestResult =
        aiPlatform.testProviderConnection(config)

    suspend fun saveAiMemory(
        content: String,
        category: String,
        tags: String,
        importance: Int,
        privacySensitive: Boolean,
    ) {
        if (content.isBlank()) return
        val mem = AiMemoryEngine.buildMemoryEntity(
            content = content,
            category = category,
            tags = tags,
            sourceType = "manual",
            importance = importance,
            privacySensitive = privacySensitive,
        )
        repo.saveAiMemory(mem)
    }

    suspend fun deleteAiMemory(id: String) = repo.deleteAiMemory(id)
    suspend fun clearAiUsageLogs() = repo.clearAiUsageLogs()

    suspend fun executeUniversalTool(
        request: UniversalToolRequest,
        privacy: IntelligencePrivacyConfig,
        perms: AgentPermissionConfig,
        autonomyState: AutonomyState? = null,
    ): UniversalToolOutcome = toolRegistry.execute(request, privacy, perms, autonomyState = autonomyState)

    suspend fun cancelUniversalTool(executionId: String): Boolean = toolRegistry.cancelExecution(executionId)

    suspend fun dryRunAutomationWorkflow(wf: AutomationWorkflowEntity): AutomationDryRunResult =
        automationUseCase.dryRunWorkflow(
            wf = wf,
            event = AutomationTriggerEvent(
                eventId = "dryrun_${UUID.randomUUID()}",
                triggerType = runCatching { enumValueOf<AutomationTriggerType>(wf.triggerType) }.getOrDefault(AutomationTriggerType.TASK_COMPLETED),
                sourceTitle = "Dry-Run Simulation Event",
                priority = "high",
                transactionAmount = 500.0,
            ),
        )

    suspend fun cancelAutomationExecution(executionId: String): Boolean =
        automationUseCase.cancelExecution(executionId)

    suspend fun setAutomationEmergencyDisabled(disabled: Boolean) =
        repo.setAutomationEmergencyDisabled(disabled)

    fun buildPerformanceReport(
        periodDays: Int,
        goals: List<Goal>,
        milestones: List<Milestone>,
        tasks: List<TaskItem>,
        checkins: List<Checkin>,
        habits: List<Habit>,
        habitLogs: List<HabitLog>,
        focusSessions: List<FeatureRecord>,
        financeEntries: List<FeatureRecord>,
        wellbeingEntries: List<FeatureRecord>,
        reflections: List<DailyReflection>,
        skills: List<SkillItem>,
        roadmaps: List<LearningRoadmap>,
        careerObjectives: List<CareerObjective>,
        dailyCapacityMinutes: Int,
        nowMillis: Long = System.currentTimeMillis(),
        projects: List<FeatureRecord> = emptyList(),
    ): PersonalPerformanceReport = PredictiveEngine.generatePerformanceReport(
        periodDays = periodDays,
        goals = goals,
        milestones = milestones,
        tasks = tasks,
        checkins = checkins,
        habits = habits,
        habitLogs = habitLogs,
        focusSessions = focusSessions,
        financeEntries = financeEntries,
        wellbeingEntries = wellbeingEntries,
        reflections = reflections,
        skills = skills,
        roadmaps = roadmaps,
        careerObjectives = careerObjectives,
        dailyCapacityMinutes = dailyCapacityMinutes,
        nowMillis = nowMillis,
        projects = projects,
    )

    suspend fun autoLinkCareerKnowledgeGraph(
        objectives: List<CareerObjective>,
        skills: List<SkillItem>,
        roadmaps: List<LearningRoadmap>,
        goals: List<Goal>,
    ): Int {
        val existing = repo.listKnowledgeEdges()
        val created = CareerLearningEngine.buildCrossModuleEdges(objectives, skills, roadmaps, goals, existing)
        created.forEach { repo.saveKnowledgeEdge(it) }
        return created.size
    }

    fun detectKnowledgeDuplicates(nodes: List<KnowledgeNode>): List<DuplicateCandidate> =
        KnowledgeGraphEngine.detectDuplicates(nodes)

    suspend fun saveCommandCenterLayout(config: CommandCenterLayoutConfig) {
        repo.store.setMeta(COMMAND_CENTER_LAYOUT_META, json.encodeToString(config))
    }

    suspend fun exportEncryptedBackup(passphrase: String): Result<String> =
        LifeosReliability.exportEncryptedBackup(repo.store, passphrase)

    fun decryptAndValidateBackup(rawPayload: String, passphrase: String?): Pair<String?, BackupValidationReport> {
        val decrypted = LifeosReliability.decryptBackupPayload(rawPayload, passphrase)
        if (decrypted.isFailure) {
            return null to BackupValidationReport(
                valid = false,
                version = 0,
                exportedAt = 0L,
                totalRecords = 0,
                collectionCounts = emptyMap(),
                errors = listOf(decrypted.exceptionOrNull()?.message ?: "Unable to decrypt backup."),
            )
        }
        val plain = decrypted.getOrThrow()
        return plain to LifeosReliability.validateBackupJson(plain)
    }

    suspend fun importMaybeEncryptedBackup(
        rawPayload: String,
        passphrase: String?,
        strategy: ConflictStrategy,
    ): Result<Int> = LifeosReliability.importMaybeEncryptedBackup(repo.dao, rawPayload, passphrase, strategy)

    suspend fun secureWipeAllData() = repo.wipeAllDataAndSecrets()

    companion object {
        const val COMMAND_CENTER_LAYOUT_META = "prefs.command_center_layout"
        const val SYNC_CONFLICT_STRATEGY_META = "sync.conflict_strategy"
    }
}

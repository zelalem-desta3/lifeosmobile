package com.example.lifeos.ui.viewmodel

import android.app.Application
import com.example.lifeos.data.db.AutomationWorkflowEntity
import com.example.lifeos.data.db.DigitalTwinScenarioEntity
import com.example.lifeos.data.db.KnowledgeEdgeEntity
import com.example.lifeos.data.db.LifeosReliability
import com.example.lifeos.data.remote.GeminiClient
import com.example.lifeos.data.repository.LifeosRepository
import com.example.lifeos.device.DeviceIntegrationService
import com.example.lifeos.domain.AchievementDashboardState
import com.example.lifeos.domain.AgentExecutionMode
import com.example.lifeos.domain.AgentPermissionConfig
import com.example.lifeos.domain.agent.AgentWorkspaceSnapshot
import com.example.lifeos.domain.AutomationAction
import com.example.lifeos.domain.AutomationCondition
import com.example.lifeos.domain.AutomationTriggerType
import com.example.lifeos.domain.CareerLearningAnalytics
import com.example.lifeos.domain.CareerObjective
import com.example.lifeos.domain.CertificationItem
import com.example.lifeos.domain.CoachFormat
import com.example.lifeos.domain.ConsolidatedAgentPlan
import com.example.lifeos.domain.Goal
import com.example.lifeos.domain.HealthCheckStatus
import com.example.lifeos.domain.Habit
import com.example.lifeos.domain.HabitLog
import com.example.lifeos.domain.IntelligencePrivacyConfig
import com.example.lifeos.domain.InterviewPrepItem
import com.example.lifeos.domain.JobApplication
import com.example.lifeos.domain.KnowledgeNode
import com.example.lifeos.domain.KnowledgeRelationType
import com.example.lifeos.domain.LearningResource
import com.example.lifeos.domain.LearningRoadmap
import com.example.lifeos.domain.LocationReminderRule
import com.example.lifeos.domain.Milestone
import com.example.lifeos.domain.ParsedVoiceIntent
import com.example.lifeos.domain.PortfolioProject
import com.example.lifeos.domain.PredictiveReport
import com.example.lifeos.domain.Reminder
import com.example.lifeos.domain.SkillGapItem
import com.example.lifeos.domain.SkillItem
import com.example.lifeos.domain.SystemHealthDashboard
import com.example.lifeos.domain.TaskItem
import com.example.lifeos.domain.TwinAssumptions
import com.example.lifeos.domain.TwinScenarioDomain
import com.example.lifeos.domain.TwinSimulationResult
import com.example.lifeos.domain.VoiceExecutionResult
import com.example.lifeos.domain.VoiceSettings
import com.example.lifeos.domain.achievement.AchievementEngine
import com.example.lifeos.domain.agent.MultiAgentOrchestrator
import com.example.lifeos.domain.automation.AutomationEvaluator
import com.example.lifeos.domain.career.CareerLearningEngine
import com.example.lifeos.domain.diagnostics.CrashDiagnosticsRecorder
import com.example.lifeos.domain.knowledge.KnowledgeGraphEngine
import com.example.lifeos.domain.predictive.PredictiveEngine
import com.example.lifeos.domain.twin.DigitalTwinEngine
import com.example.lifeos.domain.usecase.AutomationEngineUseCase
import com.example.lifeos.domain.usecase.SystemDiagnosticsUseCase
import com.example.lifeos.domain.usecase.VoiceCommandUseCase
import com.example.lifeos.notifications.ReminderScheduler
import com.example.lifeos.sync.AutomationWorker
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

/**
 * Coordinates LIFEOS 9.0 Use Cases cleanly so [LifeosViewModel] stays modular and under 500–750 lines.
 */
class LifeosNineDelegate(
    private val app: Application,
    val repo: LifeosRepository,
    val deviceService: DeviceIntegrationService,
    val automationUseCase: AutomationEngineUseCase,
    val voiceUseCase: VoiceCommandUseCase,
    val diagnosticsUseCase: SystemDiagnosticsUseCase,
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    suspend fun runVoiceTranscript(
        transcript: String,
        settings: VoiceSettings,
        confirmed: Boolean,
        privacy: IntelligencePrivacyConfig,
    ): VoiceExecutionResult = voiceUseCase.handleTranscript(transcript, settings, confirmed, privacy)

    suspend fun confirmVoiceIntent(
        intent: ParsedVoiceIntent,
        settings: VoiceSettings,
        privacy: IntelligencePrivacyConfig,
    ): VoiceExecutionResult = voiceUseCase.executeParsed(intent, settings, confirmed = true, privacy = privacy)

    suspend fun runMultiAgentCouncil(
        objective: String,
        goals: List<Goal>,
        milestones: List<Milestone>,
        tasks: List<TaskItem>,
        checkins: List<com.example.lifeos.domain.Checkin>,
        habits: List<Habit>,
        habitLogs: List<HabitLog>,
        focusSessions: List<com.example.lifeos.domain.FeatureRecord>,
        financeEntries: List<com.example.lifeos.domain.FeatureRecord>,
        wellbeingEntries: List<com.example.lifeos.domain.FeatureRecord>,
        knowledgeNotes: List<com.example.lifeos.domain.FeatureRecord>,
        careerObjectives: List<CareerObjective>,
        skills: List<SkillItem>,
        roadmaps: List<LearningRoadmap>,
        privacy: IntelligencePrivacyConfig,
        perms: AgentPermissionConfig,
        geminiApiKey: String,
        geminiModel: String,
        projects: List<com.example.lifeos.domain.FeatureRecord> = emptyList(),
        decisions: List<com.example.lifeos.domain.DecisionRecord> = emptyList(),
        executionOutcomes: List<com.example.lifeos.data.db.ExecutionOutcomeEntity> = emptyList(),
        vaultLockEnabled: Boolean = false,
        automationEmergencyDisabled: Boolean = false,
        documentsCount: Int = 0,
        confidentialDocsCount: Int = 0,
        opportunities: List<com.example.lifeos.domain.opportunities.OpportunityRecord> = emptyList(),
        experimentsCount: Int = 0,
        activeExperimentsCount: Int = 0,
        connectedAccountsCount: Int = 0,
        emailsCount: Int = 0,
        upcomingMeetingsCount: Int = 0,
        githubReposCount: Int = 0,
        networkAssetsCount: Int = 0,
        deploymentsCount: Int = 0,
        pendingSyncCount: Int = 0,
        mode: AgentExecutionMode = AgentExecutionMode.SEQUENTIAL,
        cancelSignal: () -> Boolean = { false },
    ): ConsolidatedAgentPlan {
        val predictive = PredictiveEngine.evaluateAll(
            goals = goals,
            milestones = milestones,
            tasks = tasks,
            checkins = checkins,
            habits = habits,
            habitLogs = habitLogs,
            focusSessions = focusSessions,
            financeEntries = financeEntries,
            wellbeingEntries = wellbeingEntries,
            skills = skills,
            roadmaps = roadmaps,
            careerObjectives = careerObjectives,
            projects = projects,
        )
        val snapshot = AgentWorkspaceSnapshot(
            goals = goals,
            milestones = milestones,
            tasks = tasks,
            checkins = checkins,
            habits = habits,
            habitLogs = habitLogs,
            focusSessions = focusSessions,
            financeEntries = financeEntries,
            wellbeingEntries = wellbeingEntries,
            knowledgeNotes = knowledgeNotes,
            careerObjectives = careerObjectives,
            skills = skills,
            roadmaps = roadmaps,
            predictiveReport = predictive,
            projects = projects,
            decisions = decisions,
            executionOutcomes = executionOutcomes,
            vaultLockEnabled = vaultLockEnabled,
            automationEmergencyDisabled = automationEmergencyDisabled,
            documentsCount = documentsCount,
            confidentialDocsCount = confidentialDocsCount,
            opportunities = opportunities,
            experimentsCount = experimentsCount,
            activeExperimentsCount = activeExperimentsCount,
            connectedAccountsCount = connectedAccountsCount,
            emailsCount = emailsCount,
            upcomingMeetingsCount = upcomingMeetingsCount,
            githubReposCount = githubReposCount,
            networkAssetsCount = networkAssetsCount,
            deploymentsCount = deploymentsCount,
            pendingSyncCount = pendingSyncCount,
        )
        val res = MultiAgentOrchestrator.orchestrate(
            objective = objective,
            snapshot = snapshot,
            privacy = privacy,
            perms = perms,
            geminiApiKey = geminiApiKey,
            geminiModel = geminiModel,
            mode = mode,
            cancelSignal = cancelSignal,
        )
        repo.recordAgentAudits(res.auditEntries)
        res.messageQueue.forEach { msg ->
            repo.store.put("agent_messages", msg.id, msg, msg.createdAt)
        }
        res.runState?.let { state ->
            repo.store.put("agent_run_states", state.runId, state, state.updatedAt)
        }
        res.plan.proposals.forEach { prop ->
            val validated = CoachFormat.validateProposal(prop)
            if (validated.isValid) {
                repo.store.put("ai_proposals", validated.id, validated)
            }
        }
        return res.plan
    }

    suspend fun summarizeKnowledgeNode(
        node: KnowledgeNode,
        related: List<KnowledgeNode>,
        edges: List<com.example.lifeos.domain.KnowledgeEdgeView>,
        useGemini: Boolean,
        apiKey: String,
        model: String,
    ): String {
        val offline = KnowledgeGraphEngine.buildOfflineSubgraphSummary(node, edges, related)
        if (!useGemini || apiKey.isBlank()) return offline
        val res = GeminiClient.askGemini(
            apiKey = apiKey,
            system = "Summarize this Knowledge Graph node and its relationships concisely in 3 bullet points.",
            history = emptyList(),
            prompt = offline,
            model = model,
        )
        return if (res is GeminiClient.AskResult.Success && res.text.isNotBlank()) res.text.trim() else offline
    }

    suspend fun createKnowledgeEdge(
        fromId: String,
        fromType: String,
        toId: String,
        toType: String,
        relationType: KnowledgeRelationType,
        label: String,
        notes: String,
    ) {
        val now = System.currentTimeMillis()
        repo.saveKnowledgeEdge(
            KnowledgeEdgeEntity(
                id = UUID.randomUUID().toString(),
                fromId = fromId,
                fromType = fromType,
                toId = toId,
                toType = toType,
                relationType = relationType.key,
                label = label.trim().ifBlank { relationType.label },
                strength = 1.0,
                notes = notes.trim(),
                createdAt = now,
                updatedAt = now,
            ),
        )
    }

    suspend fun saveAutomationWorkflow(
        id: String?,
        name: String,
        description: String,
        triggerType: AutomationTriggerType,
        conditions: List<AutomationCondition>,
        actions: List<AutomationAction>,
        requireApproval: Boolean,
        cooldownMinutes: Int,
        maxRunsPerDay: Int,
        enabled: Boolean = true,
        userPermitted: Boolean = true,
    ) {
        val now = System.currentTimeMillis()
        val existing = id?.let { repo.dao.getAutomationWorkflow(it) }
        repo.saveAutomationWorkflow(
            AutomationWorkflowEntity(
                id = existing?.id ?: UUID.randomUUID().toString(),
                name = name.trim().ifBlank { triggerType.label },
                description = description.trim(),
                triggerType = triggerType.name,
                conditionsJson = json.encodeToString(conditions),
                actionsJson = json.encodeToString(actions),
                enabled = enabled,
                requireApproval = requireApproval,
                userPermitted = userPermitted,
                cooldownMinutes = cooldownMinutes.coerceIn(1, 10080),
                maxRunsPerDay = maxRunsPerDay.coerceIn(1, 50),
                version = if (existing != null) existing.version + 1 else 1,
                createdAt = existing?.createdAt ?: now,
                updatedAt = now,
            ),
        )
    }

    suspend fun saveTwinScenario(
        id: String?,
        name: String,
        domain: TwinScenarioDomain,
        baseline: TwinAssumptions,
        assumptions: TwinAssumptions,
        result: TwinSimulationResult,
    ) {
        val now = System.currentTimeMillis()
        repo.saveDigitalTwinScenario(
            DigitalTwinScenarioEntity(
                id = id ?: UUID.randomUUID().toString(),
                name = name.trim().ifBlank { domain.label },
                domain = domain.name,
                baselineJson = json.encodeToString(baseline),
                assumptionsJson = json.encodeToString(assumptions),
                simulationResultJson = json.encodeToString(result),
                horizonDays = assumptions.horizonDays,
                createdAt = now,
                updatedAt = now,
            ),
        )
    }

    suspend fun queueCareerProposals(
        objective: CareerObjective,
        skills: List<SkillItem>,
    ): Int {
        val proposals = CareerLearningEngine.buildCareerExecutionProposals(objective, skills)
        var queued = 0
        proposals.forEach { raw ->
            val valid = CoachFormat.validateProposal(raw)
            if (valid.isValid) {
                repo.store.put("ai_proposals", valid.id, valid)
                queued++
            }
        }
        return queued
    }

    suspend fun syncAndEvaluateAchievements(
        goals: List<Goal>,
        milestones: List<Milestone>,
        tasks: List<TaskItem>,
        habits: List<Habit>,
        habitLogs: List<HabitLog>,
        focusSessions: List<com.example.lifeos.domain.FeatureRecord>,
    ): AchievementDashboardState {
        val existing = repo.listAchievements()
        val computed = AchievementEngine.evaluate(
            goals = goals,
            milestones = milestones,
            tasks = tasks,
            habits = habits,
            habitLogs = habitLogs,
            focusSessions = focusSessions,
            existingUnlocked = existing,
        )
        if (computed.newlyUnlocked.isNotEmpty()) {
            repo.insertAchievementsIfNew(computed.newlyUnlocked)
        }
        return computed.dashboard
    }

    suspend fun runRecoveryAction(checkId: String): String = when (checkId) {
        "workers" -> {
            AutomationWorker.schedulePeriodic(app)
            "Rescheduled WorkManager automation worker."
        }
        "alarms" -> {
            val restored = ReminderScheduler.restoreAllAlarms(app)
            "Restored $restored reminder alarm(s)."
        }
        "backups" -> {
            LifeosReliability.createAutoBackupSnapshot(app, repo.store)
                .fold(
                    onSuccess = { "Created backup snapshot (${it.sizeBytes / 1024} KB)." },
                    onFailure = { it.message ?: "Backup failed." },
                )
        }
        "automation_failures" -> {
            val retried = automationUseCase.processDueRetries()
            "Processed $retried due automation retry(ies)."
        }
        "crash_monitor" -> {
            CrashDiagnosticsRecorder.clearLastCrash(app)
            repo.resolveAllSystemDiagnostics()
            "Cleared crash marker and acknowledged diagnostic events."
        }
        else -> {
            val report = LifeosReliability.checkDatabaseIntegrity(repo.dao)
            "Integrity check complete: healthy=${report.healthy}, active=${report.activeRecords}."
        }
    }
}

package com.example.lifeos.domain.agent

import com.example.lifeos.data.db.AgentAuditEntity
import com.example.lifeos.data.db.ExecutionOutcomeEntity
import com.example.lifeos.data.remote.GeminiClient
import com.example.lifeos.domain.AgentContribution
import com.example.lifeos.domain.AgentId
import com.example.lifeos.domain.AgentPermissionConfig
import com.example.lifeos.domain.AgentTool
import com.example.lifeos.domain.AgentToolCallRecord
import com.example.lifeos.domain.AiProposal
import com.example.lifeos.domain.CareerObjective
import com.example.lifeos.domain.Checkin
import com.example.lifeos.domain.CoachFormat
import com.example.lifeos.domain.ConsolidatedAgentPlan
import com.example.lifeos.domain.DataScope
import com.example.lifeos.domain.DecisionRecord
import com.example.lifeos.domain.FeatureRecord
import com.example.lifeos.domain.Goal
import com.example.lifeos.domain.Habit
import com.example.lifeos.domain.HabitLog
import com.example.lifeos.domain.IntelligencePrivacyConfig
import com.example.lifeos.domain.LearningRoadmap
import com.example.lifeos.domain.Milestone
import com.example.lifeos.domain.PredictiveReport
import com.example.lifeos.domain.SkillItem
import com.example.lifeos.domain.TaskItem
import com.example.lifeos.domain.career.CareerLearningEngine
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.util.UUID

data class AgentWorkspaceSnapshot(
    val goals: List<Goal>,
    val milestones: List<Milestone>,
    val tasks: List<TaskItem>,
    val checkins: List<Checkin>,
    val habits: List<Habit>,
    val habitLogs: List<HabitLog>,
    val focusSessions: List<FeatureRecord>,
    val financeEntries: List<FeatureRecord>,
    val wellbeingEntries: List<FeatureRecord>,
    val knowledgeNotes: List<FeatureRecord>,
    val careerObjectives: List<CareerObjective>,
    val skills: List<SkillItem>,
    val roadmaps: List<LearningRoadmap>,
    val predictiveReport: PredictiveReport,
    val projects: List<FeatureRecord> = emptyList(),
    val decisions: List<DecisionRecord> = emptyList(),
    val executionOutcomes: List<ExecutionOutcomeEntity> = emptyList(),
    val vaultLockEnabled: Boolean = false,
    val automationEmergencyDisabled: Boolean = false,
    val healthChecksCount: Int = 12,
    val failingHealthChecksCount: Int = 0,
)

object AgentToolRegistry {
    val AGENT_SCOPES: Map<AgentId, Set<DataScope>> = mapOf(
        AgentId.CHIEF_INTELLIGENCE to DataScope.entries.toSet(),
        AgentId.STRATEGY to setOf(DataScope.GOALS, DataScope.WELLBEING),
        AgentId.PRODUCTIVITY to setOf(DataScope.TASKS, DataScope.FOCUS, DataScope.GOALS),
        AgentId.FINANCE to setOf(DataScope.FINANCE),
        AgentId.CAREER to setOf(DataScope.CAREER_LEARNING, DataScope.GOALS),
        AgentId.LEARNING to setOf(DataScope.CAREER_LEARNING, DataScope.KNOWLEDGE),
        AgentId.RESEARCH to setOf(DataScope.KNOWLEDGE, DataScope.QUESTIONNAIRES),
        AgentId.KNOWLEDGE to setOf(DataScope.KNOWLEDGE, DataScope.GOALS),
        AgentId.HABIT to setOf(DataScope.HABITS),
        AgentId.PROJECT_MANAGER to setOf(DataScope.GOALS, DataScope.TASKS),
        AgentId.DECISION_ANALYST to setOf(DataScope.GOALS, DataScope.KNOWLEDGE),
        AgentId.SECURITY to setOf(DataScope.ACHIEVEMENTS, DataScope.WELLBEING),
        AgentId.AUTOMATION to setOf(DataScope.TASKS, DataScope.GOALS),
        AgentId.SYSTEM_RELIABILITY to setOf(DataScope.ACHIEVEMENTS),
        AgentId.ACCOUNTABILITY to setOf(DataScope.GOALS, DataScope.TASKS, DataScope.HABITS, DataScope.ACHIEVEMENTS),
    )

    val AGENT_TOOLS: Map<AgentId, Set<AgentTool>> = mapOf(
        AgentId.CHIEF_INTELLIGENCE to setOf(AgentTool.ORCHESTRATE_DELEGATION, AgentTool.READ_PREDICTIONS, AgentTool.READ_GOALS),
        AgentId.STRATEGY to setOf(AgentTool.READ_GOALS, AgentTool.READ_PREDICTIONS, AgentTool.READ_WELLBEING, AgentTool.PROPOSE_GOAL, AgentTool.PROPOSE_GOAL_ADJUSTMENT),
        AgentId.PRODUCTIVITY to setOf(AgentTool.READ_TASKS, AgentTool.READ_FOCUS, AgentTool.READ_PREDICTIONS, AgentTool.PROPOSE_TASKS, AgentTool.PROPOSE_SCHEDULE),
        AgentId.FINANCE to setOf(AgentTool.READ_FINANCE, AgentTool.READ_PREDICTIONS, AgentTool.PROPOSE_TASKS, AgentTool.PROPOSE_BUDGET_ACTION),
        AgentId.CAREER to setOf(AgentTool.READ_CAREER_LEARNING, AgentTool.READ_GOALS, AgentTool.PROPOSE_GOAL, AgentTool.PROPOSE_MILESTONE),
        AgentId.LEARNING to setOf(AgentTool.READ_CAREER_LEARNING, AgentTool.SEARCH_KNOWLEDGE, AgentTool.PROPOSE_TASKS, AgentTool.PROPOSE_LEARNING_PROJECT),
        AgentId.RESEARCH to setOf(AgentTool.SEARCH_KNOWLEDGE, AgentTool.LINK_KNOWLEDGE_EDGE),
        AgentId.KNOWLEDGE to setOf(AgentTool.SEARCH_KNOWLEDGE, AgentTool.LINK_KNOWLEDGE_EDGE),
        AgentId.HABIT to setOf(AgentTool.READ_HABITS, AgentTool.READ_PREDICTIONS, AgentTool.PROPOSE_HABIT),
        AgentId.PROJECT_MANAGER to setOf(AgentTool.READ_PROJECTS, AgentTool.READ_TASKS, AgentTool.PROPOSE_PROJECT_ACTION),
        AgentId.DECISION_ANALYST to setOf(AgentTool.READ_DECISIONS, AgentTool.SEARCH_KNOWLEDGE),
        AgentId.SECURITY to setOf(AgentTool.READ_SECURITY_POSTURE, AgentTool.READ_WELLBEING),
        AgentId.AUTOMATION to setOf(AgentTool.READ_AUTOMATION, AgentTool.READ_TASKS),
        AgentId.SYSTEM_RELIABILITY to setOf(AgentTool.READ_SYSTEM_HEALTH),
        AgentId.ACCOUNTABILITY to setOf(AgentTool.READ_GOALS, AgentTool.READ_TASKS, AgentTool.READ_HABITS, AgentTool.PROPOSE_TASKS),
    )

    fun isScopeAuthorized(
        scope: DataScope,
        privacy: IntelligencePrivacyConfig,
        perms: AgentPermissionConfig,
    ): Boolean {
        if (scope !in perms.authorizedScopes) return false
        return when (scope) {
            DataScope.GOALS -> privacy.allowGoals
            DataScope.TASKS -> privacy.allowTasks
            DataScope.HABITS -> privacy.allowHabits
            DataScope.FOCUS -> privacy.allowFocus
            DataScope.FINANCE -> privacy.allowFinance
            DataScope.WELLBEING -> privacy.allowWellbeing
            DataScope.QUESTIONNAIRES -> privacy.allowQuestionnaires
            DataScope.KNOWLEDGE -> privacy.allowSecondBrain
            DataScope.CAREER_LEARNING, DataScope.ACHIEVEMENTS -> true
        }
    }

    fun requiredScopeForTool(tool: AgentTool): DataScope = when (tool) {
        AgentTool.READ_GOALS, AgentTool.PROPOSE_GOAL, AgentTool.PROPOSE_MILESTONE, AgentTool.PROPOSE_GOAL_ADJUSTMENT,
        AgentTool.READ_PROJECTS, AgentTool.PROPOSE_PROJECT_ACTION, AgentTool.READ_DECISIONS, AgentTool.ORCHESTRATE_DELEGATION,
        -> DataScope.GOALS
        AgentTool.READ_TASKS, AgentTool.PROPOSE_TASKS, AgentTool.PROPOSE_SCHEDULE, AgentTool.READ_AUTOMATION -> DataScope.TASKS
        AgentTool.READ_HABITS, AgentTool.PROPOSE_HABIT -> DataScope.HABITS
        AgentTool.READ_FOCUS -> DataScope.FOCUS
        AgentTool.READ_FINANCE, AgentTool.PROPOSE_BUDGET_ACTION -> DataScope.FINANCE
        AgentTool.READ_WELLBEING -> DataScope.WELLBEING
        AgentTool.READ_CAREER_LEARNING, AgentTool.PROPOSE_LEARNING_PROJECT -> DataScope.CAREER_LEARNING
        AgentTool.SEARCH_KNOWLEDGE, AgentTool.LINK_KNOWLEDGE_EDGE -> DataScope.KNOWLEDGE
        AgentTool.READ_PREDICTIONS -> DataScope.GOALS
        AgentTool.READ_SECURITY_POSTURE, AgentTool.READ_SYSTEM_HEALTH -> DataScope.ACHIEVEMENTS
    }

    fun isToolAllowed(
        agent: AgentId,
        tool: AgentTool,
        privacy: IntelligencePrivacyConfig,
        perms: AgentPermissionConfig,
    ): Boolean {
        if (agent !in perms.enabledAgents) return false
        val allowed = AGENT_TOOLS[agent].orEmpty()
        if (tool !in allowed) return false
        if (tool.name.startsWith("PROPOSE_") && !perms.allowToolProposals) return false
        return isScopeAuthorized(requiredScopeForTool(tool), privacy, perms)
    }
}

object MultiAgentOrchestrator {

    data class OrchestrationRunResult(
        val plan: ConsolidatedAgentPlan,
        val auditEntries: List<AgentAuditEntity>,
    )

    suspend fun orchestrate(
        objective: String,
        snapshot: AgentWorkspaceSnapshot,
        privacy: IntelligencePrivacyConfig,
        perms: AgentPermissionConfig,
        geminiApiKey: String = "",
        geminiModel: String = GeminiClient.DEFAULT_MODEL,
        nowMillis: Long = System.currentTimeMillis(),
    ): OrchestrationRunResult {
        val cleanObjective = objective.trim().ifBlank { "Weekly LifeOS Strategic & Execution Review" }
        val runId = UUID.randomUUID().toString()
        val auditEntries = mutableListOf<AgentAuditEntity>()
        val contributions = mutableListOf<AgentContribution>()
        val proposals = mutableListOf<AiProposal>()

        val selectedAgents = selectCollaboratingAgents(cleanObjective, perms)
        val shared = SharedCouncilContext(
            identifiedCareerObjective = snapshot.careerObjectives.firstOrNull { it.status == "Active" },
            identifiedSkillGaps = CareerLearningEngine.analyzeSkillGaps(snapshot.careerObjectives, snapshot.skills),
            priorityQueue = selectedAgents,
        )

        for (agent in selectedAgents) {
            currentCoroutineContext().ensureActive()
            val start = System.currentTimeMillis()
            if (agent !in perms.enabledAgents) {
                auditEntries += AgentAuditEntity(
                    id = UUID.randomUUID().toString(),
                    runId = runId,
                    agentName = agent.name,
                    actionType = "SKIP_AGENT",
                    authorized = false,
                    inputSummary = cleanObjective.take(120),
                    outputSummary = "Agent disabled by user permission",
                    status = "DENIED",
                    durationMs = 0L,
                    createdAt = nowMillis,
                )
                continue
            }

            val findings = mutableListOf<String>()
            val handoffs = mutableListOf<String>()
            val toolCalls = mutableListOf<AgentToolCallRecord>()
            var toolBudget = perms.maxToolsPerAgentRun.coerceIn(1, 8)

            fun tryTool(tool: AgentTool, input: String, block: () -> String): Boolean {
                if (toolBudget <= 0) {
                    toolCalls += AgentToolCallRecord(agent, tool, false, input, "Execution limit reached")
                    return false
                }
                val ok = AgentToolRegistry.isToolAllowed(agent, tool, privacy, perms)
                if (!ok) {
                    toolCalls += AgentToolCallRecord(agent, tool, false, input, "Blocked by user data/tool permission")
                    auditEntries += AgentAuditEntity(
                        id = UUID.randomUUID().toString(), runId = runId, agentName = agent.name,
                        actionType = tool.name, authorized = false, inputSummary = input,
                        outputSummary = "Permission denied", status = "DENIED", durationMs = 0L, createdAt = nowMillis,
                    )
                    return false
                }
                toolBudget--
                var lastErr: Throwable? = null
                var out = ""
                for (attempt in 1..2) {
                    val res = runCatching { block() }
                    if (res.isSuccess) {
                        out = res.getOrThrow()
                        lastErr = null
                        break
                    } else {
                        lastErr = res.exceptionOrNull()
                    }
                }
                if (lastErr != null) {
                    val errMsg = lastErr.message ?: "Agent tool error"
                    toolCalls += AgentToolCallRecord(agent, tool, true, input, "Failed after retry: $errMsg")
                    auditEntries += AgentAuditEntity(
                        id = UUID.randomUUID().toString(), runId = runId, agentName = agent.name,
                        actionType = tool.name, authorized = true, inputSummary = input,
                        outputSummary = errMsg.take(220), status = "ERROR",
                        durationMs = System.currentTimeMillis() - start, createdAt = nowMillis,
                    )
                    return false
                }
                toolCalls += AgentToolCallRecord(agent, tool, true, input, out)
                auditEntries += AgentAuditEntity(
                    id = UUID.randomUUID().toString(), runId = runId, agentName = agent.name,
                    actionType = tool.name, authorized = true, inputSummary = input,
                    outputSummary = out.take(220), status = "SUCCEEDED", durationMs = System.currentTimeMillis() - start, createdAt = nowMillis,
                )
                return true
            }

            AgentSpecialistRunners.runAgent(
                agent = agent,
                runId = runId,
                objective = cleanObjective,
                snapshot = snapshot,
                shared = shared,
                findings = findings,
                handoffs = handoffs,
                proposals = proposals,
                tryTool = ::tryTool,
                nowMillis = nowMillis,
            )

            contributions += AgentContribution(
                agent = agent,
                findings = findings.ifEmpty { listOf("No authorized records requiring intervention.") },
                handoffNotes = handoffs,
                toolCalls = toolCalls,
                status = "COMPLETED",
            )
        }

        // Validate every emitted proposal before surfacing to user
        val validatedProposals = proposals
            .map { CoachFormat.validateProposal(it) }
            .filter { it.isValid }
            .distinctBy { it.dedupKey.ifBlank { it.id } }

        var usedGemini = false
        var executiveSummary = buildDeterministicSummary(cleanObjective, contributions, validatedProposals)
        if (perms.useGeminiEnrichment && geminiApiKey.isNotBlank()) {
            val digest = contributions.joinToString("\n") { c ->
                "${c.agent.displayName}: ${c.findings.joinToString("; ")}"
            }
            val res = GeminiClient.askGemini(
                apiKey = geminiApiKey,
                system = "You are the LIFEOS Chief Intelligence Consolidator. Summarize the agent council findings in 3-5 concise plain sentences grounded strictly in the provided facts. Do not invent tasks or dates.",
                history = emptyList(),
                prompt = "Objective: $cleanObjective\n\nAgent Findings:\n$digest",
                model = geminiModel,
            )
            if (res is GeminiClient.AskResult.Success && res.text.isNotBlank()) {
                executiveSummary = res.text.trim()
                usedGemini = true
            }
        }

        val plan = ConsolidatedAgentPlan(
            runId = runId,
            objective = cleanObjective,
            executiveSummary = executiveSummary,
            usedGemini = usedGemini,
            contributions = contributions,
            proposals = validatedProposals,
            generatedAt = nowMillis,
        )
        return OrchestrationRunResult(plan, auditEntries)
    }

    private fun selectCollaboratingAgents(objective: String, perms: AgentPermissionConfig): List<AgentId> {
        val l = objective.lowercase()
        val ordered = mutableListOf<AgentId>()
        if (AgentId.CHIEF_INTELLIGENCE in perms.enabledAgents) ordered += AgentId.CHIEF_INTELLIGENCE
        ordered += AgentId.STRATEGY
        if (l.contains("career") || l.contains("job") || l.contains("skill") || l.contains("learn") || l.contains("interview") || l.contains("full")) {
            ordered += AgentId.CAREER
            ordered += AgentId.LEARNING
        }
        if (l.contains("finance") || l.contains("budget") || l.contains("money") || l.contains("saving") || l.contains("cashflow") || l.contains("cash flow") || l.contains("debt") || l.contains("full")) {
            ordered += AgentId.FINANCE
        }
        if (l.contains("project") || l.contains("milestone") || l.contains("full")) {
            ordered += AgentId.PROJECT_MANAGER
        }
        ordered += AgentId.PRODUCTIVITY
        if (l.contains("habit") || l.contains("routine") || l.contains("streak") || l.contains("full")) {
            ordered += AgentId.HABIT
        }
        if (l.contains("research") || l.contains("note") || l.contains("knowledge") || l.contains("full")) {
            ordered += AgentId.RESEARCH
            ordered += AgentId.KNOWLEDGE
        }
        if (l.contains("decision") || l.contains("tradeoff") || l.contains("full")) {
            ordered += AgentId.DECISION_ANALYST
        }
        if (l.contains("security") || l.contains("privacy") || l.contains("vault") || l.contains("audit") || l.contains("full")) {
            ordered += AgentId.SECURITY
        }
        if (l.contains("automation") || l.contains("workflow") || l.contains("health") || l.contains("system") || l.contains("full")) {
            ordered += AgentId.AUTOMATION
            ordered += AgentId.SYSTEM_RELIABILITY
        }
        ordered += AgentId.ACCOUNTABILITY
        if (l.contains("council") || l.contains("weekly") || l.contains("audit") || l.contains("all") || l.contains("full")) {
            AgentId.entries.forEach { if (it !in ordered) ordered += it }
        }
        return ordered.distinct().filter { it in perms.enabledAgents || it == AgentId.STRATEGY }
    }

    private fun buildDeterministicSummary(
        objective: String,
        contributions: List<AgentContribution>,
        proposals: List<AiProposal>,
    ): String = buildString {
        append("Consolidated Plan for \"$objective\" across ${contributions.size} specialized agents. ")
        val highlights = contributions.flatMap { it.findings }.take(3)
        if (highlights.isNotEmpty()) append(highlights.joinToString(" "))
        append(" ${proposals.size} validated action proposal(s) queued for your approval.")
    }
}

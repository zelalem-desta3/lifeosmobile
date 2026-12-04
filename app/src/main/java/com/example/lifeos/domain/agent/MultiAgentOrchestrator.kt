package com.example.lifeos.domain.agent

import com.example.lifeos.data.db.AgentAuditEntity
import com.example.lifeos.data.db.ExecutionOutcomeEntity
import com.example.lifeos.data.remote.GeminiClient
import com.example.lifeos.domain.AgentContribution
import com.example.lifeos.domain.AgentExecutionMode
import com.example.lifeos.domain.AgentId
import com.example.lifeos.domain.AgentMessageEnvelope
import com.example.lifeos.domain.AgentPermissionConfig
import com.example.lifeos.domain.AgentQueueRunState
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
import com.example.lifeos.domain.opportunities.OpportunityRecord
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeoutOrNull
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
    val documentsCount: Int = 0,
    val confidentialDocsCount: Int = 0,
    val opportunities: List<OpportunityRecord> = emptyList(),
    val experimentsCount: Int = 0,
    val activeExperimentsCount: Int = 0,
    val connectedAccountsCount: Int = 0,
    val emailsCount: Int = 0,
    val upcomingMeetingsCount: Int = 0,
    val githubReposCount: Int = 0,
    val networkAssetsCount: Int = 0,
    val deploymentsCount: Int = 0,
    val pendingSyncCount: Int = 0,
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
        AgentId.NETWORK_OPERATIONS to setOf(DataScope.ACHIEVEMENTS, DataScope.TASKS),
        AgentId.DOCUMENT_INTELLIGENCE to setOf(DataScope.KNOWLEDGE),
        AgentId.TRAVEL_INTELLIGENCE to setOf(DataScope.TASKS, DataScope.GOALS),
        AgentId.HEALTH_WELLNESS to setOf(DataScope.WELLBEING, DataScope.HABITS),
        AgentId.COMMUNICATION_SPECIALIST to setOf(DataScope.TASKS, DataScope.KNOWLEDGE),
        AgentId.ASSET_MANAGEMENT to setOf(DataScope.ACHIEVEMENTS, DataScope.FINANCE),
        AgentId.MEETING_INTELLIGENCE to setOf(DataScope.TASKS, DataScope.GOALS),
        AgentId.OPPORTUNITY_DISCOVERY to setOf(DataScope.CAREER_LEARNING, DataScope.GOALS),
        AgentId.INTEGRATION_DATA_SYNC to setOf(DataScope.ACHIEVEMENTS),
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
        AgentId.NETWORK_OPERATIONS to setOf(AgentTool.READ_DEVOPS, AgentTool.READ_SYSTEM_HEALTH),
        AgentId.DOCUMENT_INTELLIGENCE to setOf(AgentTool.READ_DOCUMENTS, AgentTool.SEARCH_KNOWLEDGE),
        AgentId.TRAVEL_INTELLIGENCE to setOf(AgentTool.READ_CALENDAR_MEETINGS, AgentTool.READ_TASKS),
        AgentId.HEALTH_WELLNESS to setOf(AgentTool.READ_WELLBEING, AgentTool.READ_EXPERIMENTS),
        AgentId.COMMUNICATION_SPECIALIST to setOf(AgentTool.READ_COMMUNICATIONS, AgentTool.READ_TASKS),
        AgentId.ASSET_MANAGEMENT to setOf(AgentTool.READ_DEVOPS, AgentTool.READ_EXPERIMENTS),
        AgentId.MEETING_INTELLIGENCE to setOf(AgentTool.READ_CALENDAR_MEETINGS, AgentTool.READ_TASKS),
        AgentId.OPPORTUNITY_DISCOVERY to setOf(AgentTool.READ_OPPORTUNITIES, AgentTool.READ_CAREER_LEARNING, AgentTool.PROPOSE_OPPORTUNITY_ACTION),
        AgentId.INTEGRATION_DATA_SYNC to setOf(AgentTool.READ_SYNC_STATUS, AgentTool.READ_SYSTEM_HEALTH),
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
        AgentTool.READ_TASKS, AgentTool.PROPOSE_TASKS, AgentTool.PROPOSE_SCHEDULE, AgentTool.READ_AUTOMATION,
        AgentTool.READ_COMMUNICATIONS, AgentTool.READ_CALENDAR_MEETINGS,
        -> DataScope.TASKS
        AgentTool.READ_HABITS, AgentTool.PROPOSE_HABIT -> DataScope.HABITS
        AgentTool.READ_FOCUS -> DataScope.FOCUS
        AgentTool.READ_FINANCE, AgentTool.PROPOSE_BUDGET_ACTION -> DataScope.FINANCE
        AgentTool.READ_WELLBEING, AgentTool.READ_EXPERIMENTS -> DataScope.WELLBEING
        AgentTool.READ_CAREER_LEARNING, AgentTool.PROPOSE_LEARNING_PROJECT,
        AgentTool.READ_OPPORTUNITIES, AgentTool.PROPOSE_OPPORTUNITY_ACTION,
        -> DataScope.CAREER_LEARNING
        AgentTool.SEARCH_KNOWLEDGE, AgentTool.LINK_KNOWLEDGE_EDGE, AgentTool.READ_DOCUMENTS -> DataScope.KNOWLEDGE
        AgentTool.READ_PREDICTIONS -> DataScope.GOALS
        AgentTool.READ_SECURITY_POSTURE, AgentTool.READ_SYSTEM_HEALTH,
        AgentTool.READ_DEVOPS, AgentTool.READ_SYNC_STATUS,
        -> DataScope.ACHIEVEMENTS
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
        val messageQueue: List<AgentMessageEnvelope> = emptyList(),
        val runState: AgentQueueRunState? = null,
    )

    private data class SingleAgentExecution(
        val agent: AgentId,
        val contribution: AgentContribution?,
        val audits: List<AgentAuditEntity>,
        val proposals: List<AiProposal>,
        val messages: List<AgentMessageEnvelope>,
        val estimatedTokens: Int,
    )

    suspend fun orchestrate(
        objective: String,
        snapshot: AgentWorkspaceSnapshot,
        privacy: IntelligencePrivacyConfig,
        perms: AgentPermissionConfig,
        geminiApiKey: String = "",
        geminiModel: String = GeminiClient.DEFAULT_MODEL,
        nowMillis: Long = System.currentTimeMillis(),
        mode: AgentExecutionMode = AgentExecutionMode.SEQUENTIAL,
        perAgentTimeoutMs: Long = 3500L,
        cancelSignal: () -> Boolean = { false },
    ): OrchestrationRunResult {
        val startedAt = System.currentTimeMillis()
        val cleanObjective = objective.trim().ifBlank { "Weekly LifeOS Strategic & Execution Review" }
        val runId = UUID.randomUUID().toString()
        val auditEntries = mutableListOf<AgentAuditEntity>()
        val contributions = mutableListOf<AgentContribution>()
        val proposals = mutableListOf<AiProposal>()
        val messageQueue = mutableListOf<AgentMessageEnvelope>()
        var estimatedTokens = 0

        val selectedAgents = selectCollaboratingAgents(cleanObjective, perms)
        val shared = SharedCouncilContext(
            identifiedCareerObjective = snapshot.careerObjectives.firstOrNull { it.status == "Active" },
            identifiedSkillGaps = CareerLearningEngine.analyzeSkillGaps(snapshot.careerObjectives, snapshot.skills),
            priorityQueue = selectedAgents,
        )

        var cancelled = false

        suspend fun executeOne(agent: AgentId): SingleAgentExecution {
            currentCoroutineContext().ensureActive()
            val start = System.currentTimeMillis()
            if (agent !in perms.enabledAgents) {
                return SingleAgentExecution(
                    agent = agent,
                    contribution = null,
                    audits = listOf(
                        AgentAuditEntity(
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
                        ),
                    ),
                    proposals = emptyList(),
                    messages = emptyList(),
                    estimatedTokens = 0,
                )
            }

            val findings = mutableListOf<String>()
            val handoffs = mutableListOf<String>()
            val localToolCalls = mutableListOf<AgentToolCallRecord>()
            val localAudits = mutableListOf<AgentAuditEntity>()
            val localProposals = mutableListOf<AiProposal>()
            var toolBudget = perms.maxToolsPerAgentRun.coerceIn(1, 8)

            fun tryTool(tool: AgentTool, input: String, block: () -> String): Boolean {
                if (toolBudget <= 0) {
                    localToolCalls += AgentToolCallRecord(agent, tool, false, input, "Execution limit reached")
                    return false
                }
                val ok = AgentToolRegistry.isToolAllowed(agent, tool, privacy, perms)
                if (!ok) {
                    localToolCalls += AgentToolCallRecord(agent, tool, false, input, "Blocked by user data/tool permission")
                    localAudits += AgentAuditEntity(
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
                    localToolCalls += AgentToolCallRecord(agent, tool, true, input, "Failed after retry: $errMsg")
                    localAudits += AgentAuditEntity(
                        id = UUID.randomUUID().toString(), runId = runId, agentName = agent.name,
                        actionType = tool.name, authorized = true, inputSummary = input,
                        outputSummary = errMsg.take(220), status = "ERROR",
                        durationMs = System.currentTimeMillis() - start, createdAt = nowMillis,
                    )
                    return false
                }
                localToolCalls += AgentToolCallRecord(agent, tool, true, input, out)
                localAudits += AgentAuditEntity(
                    id = UUID.randomUUID().toString(), runId = runId, agentName = agent.name,
                    actionType = tool.name, authorized = true, inputSummary = input,
                    outputSummary = out.take(220), status = "SUCCEEDED", durationMs = System.currentTimeMillis() - start, createdAt = nowMillis,
                )
                return true
            }

            val completed = withTimeoutOrNull(perAgentTimeoutMs) {
                AgentSpecialistRunners.runAgent(
                    agent = agent,
                    runId = runId,
                    objective = cleanObjective,
                    snapshot = snapshot,
                    shared = shared,
                    findings = findings,
                    handoffs = handoffs,
                    proposals = localProposals,
                    tryTool = ::tryTool,
                    nowMillis = nowMillis,
                )
                true
            } ?: false

            val statusLabel = if (completed) "COMPLETED" else "TIMED_OUT"
            if (!completed) {
                findings += "Agent execution hit ${perAgentTimeoutMs}ms timeout guard."
            }
            val contrib = AgentContribution(
                agent = agent,
                findings = findings.ifEmpty { listOf("No authorized records requiring intervention.") },
                handoffNotes = handoffs,
                toolCalls = localToolCalls,
                status = statusLabel,
            )
            val agentMessages = handoffs.map { h ->
                AgentMessageEnvelope(
                    id = UUID.randomUUID().toString(),
                    runId = runId,
                    fromAgent = agent,
                    toAgent = AgentId.CHIEF_INTELLIGENCE,
                    topic = "Specialist Handoff",
                    payload = h,
                    priority = if (h.contains("critical", true) || h.contains("alert", true) || h.contains("negative", true)) "high" else "normal",
                    createdAt = nowMillis,
                )
            }
            val tokens = ((findings.sumOf { it.length } + handoffs.sumOf { it.length } + cleanObjective.length) / 4).coerceAtLeast(18)
            return SingleAgentExecution(
                agent = agent,
                contribution = contrib,
                audits = localAudits,
                proposals = localProposals,
                messages = agentMessages,
                estimatedTokens = tokens,
            )
        }

        if (mode == AgentExecutionMode.PARALLEL && selectedAgents.size > 3) {
            val leadAgents = selectedAgents.filter { it == AgentId.CHIEF_INTELLIGENCE || it == AgentId.STRATEGY }
            val tailAgents = selectedAgents.filter { it == AgentId.ACCOUNTABILITY }
            val parallelSpecialists = selectedAgents.filter { it !in leadAgents && it !in tailAgents }

            for (agent in leadAgents) {
                if (cancelSignal()) {
                    cancelled = true
                    break
                }
                val r = executeOne(agent)
                r.contribution?.let { contributions += it }
                auditEntries += r.audits
                proposals += r.proposals
                messageQueue += r.messages
                estimatedTokens += r.estimatedTokens
            }
            if (!cancelled && parallelSpecialists.isNotEmpty()) {
                val parallelResults = coroutineScope {
                    parallelSpecialists.map { agent ->
                        async {
                            if (cancelSignal()) null else executeOne(agent)
                        }
                    }.awaitAll()
                }
                if (parallelResults.any { it == null } || cancelSignal()) {
                    cancelled = true
                }
                parallelResults.filterNotNull().forEach { r ->
                    r.contribution?.let { contributions += it }
                    auditEntries += r.audits
                    proposals += r.proposals
                    messageQueue += r.messages
                    estimatedTokens += r.estimatedTokens
                }
            }
            if (!cancelled) {
                for (agent in tailAgents) {
                    if (cancelSignal()) {
                        cancelled = true
                        break
                    }
                    val r = executeOne(agent)
                    r.contribution?.let { contributions += it }
                    auditEntries += r.audits
                    proposals += r.proposals
                    messageQueue += r.messages
                    estimatedTokens += r.estimatedTokens
                }
            }
        } else {
            for (agent in selectedAgents) {
                if (cancelSignal()) {
                    cancelled = true
                    break
                }
                val r = executeOne(agent)
                r.contribution?.let { contributions += it }
                auditEntries += r.audits
                proposals += r.proposals
                messageQueue += r.messages
                estimatedTokens += r.estimatedTokens
            }
        }

        val validatedProposals = proposals
            .map { CoachFormat.validateProposal(it) }
            .filter { it.isValid }
            .distinctBy { it.dedupKey.ifBlank { it.id } }

        var usedGemini = false
        var executiveSummary = buildDeterministicSummary(cleanObjective, contributions, validatedProposals, mode, cancelled)
        if (!cancelled && perms.useGeminiEnrichment && geminiApiKey.isNotBlank()) {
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
                estimatedTokens += ((digest.length + executiveSummary.length) / 4)
            }
        }

        val totalDurationMs = (System.currentTimeMillis() - startedAt).coerceAtLeast(1L)
        val finalState = AgentQueueRunState(
            runId = runId,
            objective = cleanObjective,
            mode = mode,
            status = when {
                cancelled -> "CANCELLED"
                contributions.size < selectedAgents.count { it in perms.enabledAgents } -> "PARTIAL"
                else -> "COMPLETED"
            },
            totalAgents = selectedAgents.size,
            completedAgents = contributions.size,
            activeAgent = contributions.lastOrNull()?.agent?.displayName ?: "",
            totalDurationMs = totalDurationMs,
            estimatedTokens = estimatedTokens,
            cancelled = cancelled,
            updatedAt = System.currentTimeMillis(),
        )

        val plan = ConsolidatedAgentPlan(
            runId = runId,
            objective = cleanObjective,
            executiveSummary = executiveSummary,
            usedGemini = usedGemini,
            contributions = contributions,
            proposals = validatedProposals,
            generatedAt = nowMillis,
            executionMode = mode,
            totalDurationMs = totalDurationMs,
            estimatedTokens = estimatedTokens,
            cancelled = cancelled,
        )
        return OrchestrationRunResult(
            plan = plan,
            auditEntries = auditEntries,
            messageQueue = messageQueue,
            runState = finalState,
        )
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
            ordered += AgentId.HEALTH_WELLNESS
        }
        if (l.contains("network") || l.contains("devops") || l.contains("server") || l.contains("github") || l.contains("asset") || l.contains("full")) {
            ordered += AgentId.NETWORK_OPERATIONS
            ordered += AgentId.ASSET_MANAGEMENT
        }
        if (l.contains("doc") || l.contains("pdf") || l.contains("report") || l.contains("full")) {
            ordered += AgentId.DOCUMENT_INTELLIGENCE
        }
        if (l.contains("travel") || l.contains("trip") || l.contains("flight") || l.contains("full")) {
            ordered += AgentId.TRAVEL_INTELLIGENCE
        }
        if (l.contains("email") || l.contains("message") || l.contains("meeting") || l.contains("calendar") || l.contains("full")) {
            ordered += AgentId.COMMUNICATION_SPECIALIST
            ordered += AgentId.MEETING_INTELLIGENCE
        }
        if (l.contains("opportunity") || l.contains("grant") || l.contains("scholarship") || l.contains("job") || l.contains("full")) {
            ordered += AgentId.OPPORTUNITY_DISCOVERY
        }
        if (l.contains("sync") || l.contains("account") || l.contains("full")) {
            ordered += AgentId.INTEGRATION_DATA_SYNC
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
        mode: AgentExecutionMode,
        cancelled: Boolean,
    ): String = buildString {
        if (cancelled) append("[CANCELLED BY USER] ")
        append("Consolidated Plan (${mode.name.lowercase()}) for \"$objective\" across ${contributions.size} specialized agents. ")
        val highlights = contributions.flatMap { it.findings }.take(3)
        if (highlights.isNotEmpty()) append(highlights.joinToString(" "))
        append(" ${proposals.size} validated action proposal(s) queued for your approval.")
    }
}

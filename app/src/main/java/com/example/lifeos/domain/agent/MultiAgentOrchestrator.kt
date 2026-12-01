package com.example.lifeos.domain.agent

import com.example.lifeos.data.db.AgentAuditEntity
import com.example.lifeos.data.remote.GeminiClient
import com.example.lifeos.domain.AgentContribution
import com.example.lifeos.domain.AgentId
import com.example.lifeos.domain.AgentPermissionConfig
import com.example.lifeos.domain.AgentTool
import com.example.lifeos.domain.AgentToolCallRecord
import com.example.lifeos.domain.AiProposal
import com.example.lifeos.domain.AiProposalTaskSpec
import com.example.lifeos.domain.CareerObjective
import com.example.lifeos.domain.Checkin
import com.example.lifeos.domain.CoachFormat
import com.example.lifeos.domain.ConsolidatedAgentPlan
import com.example.lifeos.domain.DataScope
import com.example.lifeos.domain.FeatureRecord
import com.example.lifeos.domain.Goal
import com.example.lifeos.domain.Habit
import com.example.lifeos.domain.HabitLog
import com.example.lifeos.domain.IntelligencePrivacyConfig
import com.example.lifeos.domain.LearningRoadmap
import com.example.lifeos.domain.Milestone
import com.example.lifeos.domain.PredictiveReport
import com.example.lifeos.domain.RiskLevel
import com.example.lifeos.domain.SkillItem
import com.example.lifeos.domain.TaskItem
import com.example.lifeos.domain.career.CareerLearningEngine
import com.example.lifeos.domain.habitConsistencyPercent
import com.example.lifeos.domain.isClosedTask
import com.example.lifeos.domain.isOverdue
import com.example.lifeos.domain.summarizeFinance
import com.example.lifeos.domain.summarizeWellbeing
import com.example.lifeos.domain.todayDateKey
import java.time.LocalDate
import java.util.UUID
import kotlin.math.roundToInt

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
)

object AgentToolRegistry {
    val AGENT_SCOPES: Map<AgentId, Set<DataScope>> = mapOf(
        AgentId.STRATEGY to setOf(DataScope.GOALS, DataScope.WELLBEING),
        AgentId.PRODUCTIVITY to setOf(DataScope.TASKS, DataScope.FOCUS, DataScope.GOALS),
        AgentId.FINANCE to setOf(DataScope.FINANCE),
        AgentId.CAREER to setOf(DataScope.CAREER_LEARNING, DataScope.GOALS),
        AgentId.LEARNING to setOf(DataScope.CAREER_LEARNING, DataScope.KNOWLEDGE),
        AgentId.RESEARCH to setOf(DataScope.KNOWLEDGE, DataScope.QUESTIONNAIRES),
        AgentId.HABIT to setOf(DataScope.HABITS),
        AgentId.ACCOUNTABILITY to setOf(DataScope.GOALS, DataScope.TASKS, DataScope.HABITS, DataScope.ACHIEVEMENTS),
    )

    val AGENT_TOOLS: Map<AgentId, Set<AgentTool>> = mapOf(
        AgentId.STRATEGY to setOf(AgentTool.READ_GOALS, AgentTool.READ_PREDICTIONS, AgentTool.READ_WELLBEING, AgentTool.PROPOSE_GOAL, AgentTool.PROPOSE_GOAL_ADJUSTMENT),
        AgentId.PRODUCTIVITY to setOf(AgentTool.READ_TASKS, AgentTool.READ_FOCUS, AgentTool.READ_PREDICTIONS, AgentTool.PROPOSE_TASKS, AgentTool.PROPOSE_SCHEDULE),
        AgentId.FINANCE to setOf(AgentTool.READ_FINANCE, AgentTool.READ_PREDICTIONS, AgentTool.PROPOSE_TASKS),
        AgentId.CAREER to setOf(AgentTool.READ_CAREER_LEARNING, AgentTool.READ_GOALS, AgentTool.PROPOSE_GOAL, AgentTool.PROPOSE_MILESTONE),
        AgentId.LEARNING to setOf(AgentTool.READ_CAREER_LEARNING, AgentTool.SEARCH_KNOWLEDGE, AgentTool.PROPOSE_TASKS, AgentTool.PROPOSE_LEARNING_PROJECT),
        AgentId.RESEARCH to setOf(AgentTool.SEARCH_KNOWLEDGE, AgentTool.LINK_KNOWLEDGE_EDGE),
        AgentId.HABIT to setOf(AgentTool.READ_HABITS, AgentTool.READ_PREDICTIONS, AgentTool.PROPOSE_HABIT),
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
        AgentTool.READ_GOALS, AgentTool.PROPOSE_GOAL, AgentTool.PROPOSE_MILESTONE, AgentTool.PROPOSE_GOAL_ADJUSTMENT -> DataScope.GOALS
        AgentTool.READ_TASKS, AgentTool.PROPOSE_TASKS, AgentTool.PROPOSE_SCHEDULE -> DataScope.TASKS
        AgentTool.READ_HABITS, AgentTool.PROPOSE_HABIT -> DataScope.HABITS
        AgentTool.READ_FOCUS -> DataScope.FOCUS
        AgentTool.READ_FINANCE -> DataScope.FINANCE
        AgentTool.READ_WELLBEING -> DataScope.WELLBEING
        AgentTool.READ_CAREER_LEARNING, AgentTool.PROPOSE_LEARNING_PROJECT -> DataScope.CAREER_LEARNING
        AgentTool.SEARCH_KNOWLEDGE, AgentTool.LINK_KNOWLEDGE_EDGE -> DataScope.KNOWLEDGE
        AgentTool.READ_PREDICTIONS -> DataScope.GOALS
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

        // Shared handoff context passed across agents so Strategy -> Career -> Learning -> Productivity -> Accountability collaborate
        var identifiedCareerObjective: CareerObjective? = snapshot.careerObjectives.firstOrNull { it.status == "Active" }
        var identifiedSkillGaps = CareerLearningEngine.analyzeSkillGaps(snapshot.careerObjectives, snapshot.skills)

        for (agent in selectedAgents) {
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
                val out = block()
                toolCalls += AgentToolCallRecord(agent, tool, true, input, out)
                auditEntries += AgentAuditEntity(
                    id = UUID.randomUUID().toString(), runId = runId, agentName = agent.name,
                    actionType = tool.name, authorized = true, inputSummary = input,
                    outputSummary = out.take(220), status = "SUCCEEDED", durationMs = System.currentTimeMillis() - start, createdAt = nowMillis,
                )
                return true
            }

            when (agent) {
                AgentId.STRATEGY -> {
                    tryTool(AgentTool.READ_GOALS, "Inspect active portfolio") {
                        val active = snapshot.goals.filter { it.status == "active" }
                        val stalled = active.filter { g -> snapshot.tasks.none { it.goalId == g.id && !isClosedTask(it) } }
                        findings += "${active.size} active goal(s); ${stalled.size} without next tasks."
                        if (identifiedCareerObjective != null) {
                            handoffs += "Flagged career objective \"${identifiedCareerObjective!!.title}\" for Career & Learning decomposition."
                        } else if (cleanObjective.contains("career", true) || cleanObjective.contains("engineer", true) || cleanObjective.contains("job", true)) {
                            handoffs += "Detected career intent in prompt; delegating gap analysis to Career Agent."
                        }
                        "Read ${active.size} goals"
                    }
                    tryTool(AgentTool.READ_PREDICTIONS, "Check risk alerts") {
                        val high = snapshot.predictiveReport.predictions.filter { it.riskLevel == RiskLevel.HIGH || it.riskLevel == RiskLevel.CRITICAL }
                        if (high.isNotEmpty()) findings += "Predictive watch: ${high.joinToString { it.domain.label }}."
                        "${high.size} high-risk predictions"
                    }
                }

                AgentId.CAREER -> {
                    tryTool(AgentTool.READ_CAREER_LEARNING, "Evaluate skill gaps & objectives") {
                        if (identifiedCareerObjective == null && snapshot.careerObjectives.isNotEmpty()) {
                            identifiedCareerObjective = snapshot.careerObjectives.first()
                        }
                        findings += "Open skill gaps: ${identifiedSkillGaps.size}; active objectives: ${snapshot.careerObjectives.count { it.status == "Active" }}."
                        if (identifiedSkillGaps.isNotEmpty()) {
                            handoffs += "Top gaps passed to Learning Agent: ${identifiedSkillGaps.take(3).joinToString { "${it.skillName} (L${it.currentLevel}->L${it.targetLevel})" }}."
                        }
                        "Evaluated ${identifiedSkillGaps.size} skill gaps"
                    }
                    if (identifiedCareerObjective != null) {
                        tryTool(AgentTool.PROPOSE_MILESTONE, "Career milestone") {
                            val topGap = identifiedSkillGaps.firstOrNull()
                            if (topGap != null) {
                                proposals += CoachFormat.validateProposal(
                                    AiProposal(
                                        id = UUID.randomUUID().toString(),
                                        createdAt = nowMillis,
                                        updatedAt = nowMillis,
                                        messageId = runId,
                                        actionType = "CREATE_MILESTONE",
                                        title = "Close ${topGap.skillName} gap to L${topGap.targetLevel}",
                                        explanation = "Recommended by Career Agent for ${identifiedCareerObjective!!.title}",
                                        sourceContext = "Multi-Agent Council (Career Agent)",
                                        goalId = snapshot.goals.firstOrNull { it.status == "active" }?.id,
                                        targetDate = LocalDate.now().plusWeeks(4).toString(),
                                        dedupKey = "AGENT_CAREER_MS_${topGap.skillName.lowercase()}_${todayDateKey(nowMillis)}",
                                    ),
                                )
                            }
                            "Proposed career milestone"
                        }
                    }
                }

                AgentId.LEARNING -> {
                    tryTool(AgentTool.READ_CAREER_LEARNING, "Build learning roadmap blocks") {
                        val totalRm = snapshot.roadmaps.size
                        val gaps = identifiedSkillGaps.take(2)
                        findings += if (gaps.isNotEmpty()) {
                            "Mapped deliberate practice for ${gaps.joinToString { it.skillName }} (~${gaps.sumOf { it.estimatedHoursToClose }}h total)."
                        } else {
                            "$totalRm learning roadmap(s) tracked."
                        }
                        if (gaps.isNotEmpty()) {
                            handoffs += "Sending ${gaps.size} study block(s) to Productivity Agent for calendar placement."
                        }
                        "Analyzed $totalRm roadmaps"
                    }
                }

                AgentId.PRODUCTIVITY -> {
                    var overdueCount = 0
                    tryTool(AgentTool.READ_TASKS, "Inspect open & overdue tasks") {
                        val open = snapshot.tasks.filter { !isClosedTask(it) }
                        overdueCount = open.count { isOverdue(it, nowMillis) }
                        findings += "${open.size} open tasks ($overdueCount overdue)."
                        "Scheduled ${open.size} open tasks"
                    }
                    if (overdueCount >= 2) {
                        tryTool(AgentTool.PROPOSE_SCHEDULE, "Propose overdue rebalance") {
                            proposals += CoachFormat.validateProposal(
                                AiProposal(
                                    id = UUID.randomUUID().toString(),
                                    createdAt = nowMillis,
                                    updatedAt = nowMillis,
                                    messageId = runId,
                                    actionType = "RESCHEDULE_TASKS",
                                    title = "Rebalance $overdueCount overdue task(s) cleanly",
                                    explanation = "Productivity Agent distributes overdue queue across available capacity.",
                                    sourceContext = "Multi-Agent Council (Productivity Agent)",
                                    dedupKey = "AGENT_RESCHED_${todayDateKey(nowMillis)}",
                                ),
                            )
                            "Proposed overdue task rebalance"
                        }
                    }
                    if (identifiedSkillGaps.isNotEmpty()) {
                        tryTool(AgentTool.PROPOSE_TASKS, "Propose learning study block") {
                            val topGap = identifiedSkillGaps.first()
                            proposals += CoachFormat.validateProposal(
                                AiProposal(
                                    id = UUID.randomUUID().toString(),
                                    createdAt = nowMillis,
                                    updatedAt = nowMillis,
                                    messageId = runId,
                                    actionType = "BUILD_DAILY_SCHEDULE",
                                    title = "Schedule learning + top priority block",
                                    explanation = "Distributes Learning Agent practice (${topGap.skillName}) into today's 9:00 AM slot.",
                                    sourceContext = "Multi-Agent Council (Learning -> Productivity)",
                                    tasksBatch = listOf(
                                        AiProposalTaskSpec(
                                            title = "Deep study: ${topGap.skillName}",
                                            priority = "high",
                                            dueDate = todayDateKey(nowMillis),
                                            estimatedMinutes = 45,
                                            startHour = 9,
                                        ),
                                    ),
                                    dedupKey = "AGENT_DAILY_SCHED_${todayDateKey(nowMillis)}",
                                ),
                            )
                            "Proposed daily study schedule"
                        }
                    }
                }

                AgentId.FINANCE -> {
                    var negativeCashFlow = false
                    var currency = "USD"
                    tryTool(AgentTool.READ_FINANCE, "Inspect cash flow") {
                        val fin = summarizeFinance(snapshot.financeEntries)
                        currency = fin.currency
                        negativeCashFlow = fin.netCashFlow < 0
                        findings += "Cash flow (${fin.currency}): net ${fin.netCashFlow.roundToInt()}, savings rate ${fin.savingsRatePct}%."
                        if (negativeCashFlow) {
                            handoffs += "Flagged negative cash flow to Strategy & Productivity Agents."
                        }
                        "Audited ${snapshot.financeEntries.size} finance entries"
                    }
                    if (negativeCashFlow) {
                        tryTool(AgentTool.PROPOSE_TASKS, "Queue expense & budget audit task") {
                            proposals += CoachFormat.validateProposal(
                                AiProposal(
                                    id = UUID.randomUUID().toString(),
                                    createdAt = nowMillis,
                                    updatedAt = nowMillis,
                                    messageId = runId,
                                    actionType = "CREATE_TASKS",
                                    title = "Audit $currency cash-flow & cut top non-essential expense",
                                    explanation = "Finance Agent detected negative net cash flow across recent ledger entries.",
                                    sourceContext = "Multi-Agent Council (Finance Agent)",
                                    priority = "high",
                                    dueDate = todayDateKey(nowMillis),
                                    estimatedMinutes = 30,
                                    dedupKey = "AGENT_FIN_AUDIT_${todayDateKey(nowMillis)}",
                                ),
                            )
                            "Proposed cash-flow recovery task"
                        }
                    }
                }

                AgentId.RESEARCH -> {
                    var topNoteTitle: String? = null
                    tryTool(AgentTool.SEARCH_KNOWLEDGE, "Synthesize Second Brain context") {
                        val hits = snapshot.knowledgeNotes.take(5).mapNotNull { it.fields["title"] }
                        topNoteTitle = hits.firstOrNull()
                        findings += "Indexed ${snapshot.knowledgeNotes.size} Second Brain note(s)${if (hits.isNotEmpty()) ": ${hits.take(2).joinToString()}" else ""}."
                        "Reviewed ${snapshot.knowledgeNotes.size} notes"
                    }
                    val targetTitle = identifiedCareerObjective?.title ?: snapshot.goals.firstOrNull { it.status == "active" }?.title
                    if (!topNoteTitle.isNullOrBlank() && !targetTitle.isNullOrBlank()) {
                        tryTool(AgentTool.LINK_KNOWLEDGE_EDGE, "Connect note \"$topNoteTitle\" -> \"$targetTitle\"") {
                            handoffs += "Cross-linked note \"$topNoteTitle\" to \"$targetTitle\" for Strategy & Learning alignment."
                            "Prepared link: $topNoteTitle -> $targetTitle"
                        }
                    }
                }

                AgentId.HABIT -> {
                    var atRiskTitle: String? = null
                    tryTool(AgentTool.READ_HABITS, "Assess habit stability") {
                        val todayDate = java.time.Instant.ofEpochMilli(nowMillis).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
                        val active = snapshot.habits.filter { it.active }
                        val low = active.filter { habitConsistencyPercent(it, snapshot.habitLogs, 14, todayDate) < 50 }
                        findings += "${active.size} active habits (${low.size} below 50% 14-day rate)."
                        if (low.isNotEmpty()) {
                            atRiskTitle = low.first().title
                            handoffs += "Notified Accountability Agent about ${low.first().title} minimum-action fallback."
                        }
                        "Checked ${active.size} habits"
                    }
                    if (!atRiskTitle.isNullOrBlank()) {
                        tryTool(AgentTool.READ_PREDICTIONS, "Inspect habit abandonment forecast") {
                            val habPred = snapshot.predictiveReport.predictions.firstOrNull {
                                it.domain.name == "HABIT_ABANDONMENT"
                            }
                            if (habPred != null) findings += "Habit risk level: ${habPred.riskLevel.name} (${habPred.predictedValue})."
                            "Checked habit forecast"
                        }
                        tryTool(AgentTool.PROPOSE_HABIT, "Propose 21-day minimum-action anchor") {
                            proposals += CoachFormat.validateProposal(
                                AiProposal(
                                    id = UUID.randomUUID().toString(),
                                    createdAt = nowMillis,
                                    updatedAt = nowMillis,
                                    messageId = runId,
                                    actionType = "CREATE_HABIT",
                                    title = "2-min reset: $atRiskTitle",
                                    explanation = "Habit Agent suggests a tiny fallback anchor to protect consistency.",
                                    sourceContext = "Multi-Agent Council (Habit Agent)",
                                    minimumAction = "Complete 2 minutes only",
                                    journeyDays = 21,
                                    cadence = "daily",
                                    dedupKey = "AGENT_HAB_RECOVER_${atRiskTitle!!.lowercase()}_${todayDateKey(nowMillis)}",
                                ),
                            )
                            "Proposed habit recovery anchor"
                        }
                    }
                }

                AgentId.ACCOUNTABILITY -> {
                    var needsCheckinProposal = false
                    val today = todayDateKey(nowMillis)
                    tryTool(AgentTool.READ_GOALS, "Verify check-ins & execution follow-through") {
                        val checkedIn = snapshot.checkins.count { it.dateKey == today }
                        val openTasks = snapshot.tasks.count { !isClosedTask(it) }
                        findings += "$checkedIn goal check-in(s) logged today; $openTasks open execution items."
                        needsCheckinProposal = checkedIn == 0 && snapshot.goals.any { it.status == "active" }
                        "Verified accountability metrics"
                    }
                    if (needsCheckinProposal) {
                        tryTool(AgentTool.PROPOSE_TASKS, "Queue accountability check-in task") {
                            proposals += CoachFormat.validateProposal(
                                AiProposal(
                                    id = UUID.randomUUID().toString(),
                                    createdAt = nowMillis,
                                    updatedAt = nowMillis,
                                    messageId = runId,
                                    actionType = "CREATE_TASKS",
                                    title = "Run 5-min accountability check-in on top goal",
                                    explanation = "Accountability Agent enforces daily evidence & progress logging.",
                                    sourceContext = "Multi-Agent Council (Accountability Agent)",
                                    priority = "medium",
                                    dueDate = today,
                                    estimatedMinutes = 10,
                                    dedupKey = "AGENT_ACCT_CHECKIN_$today",
                                ),
                            )
                            "Proposed daily check-in"
                        }
                    }
                }
            }

            contributions += AgentContribution(
                agent = agent,
                findings = findings.ifEmpty { listOf("No authorized records requiring intervention.") },
                handoffNotes = handoffs,
                toolCalls = toolCalls,
                status = "COMPLETED",
            )
        }

        // Optional Gemini enrichment using strict validation (degrades gracefully offline)
        var usedGemini = false
        var executiveSummary = buildDeterministicSummary(cleanObjective, contributions, proposals)
        if (perms.useGeminiEnrichment && geminiApiKey.isNotBlank()) {
            val digest = contributions.joinToString("\n") { c ->
                "${c.agent.displayName}: ${c.findings.joinToString("; ")}"
            }
            val res = GeminiClient.askGemini(
                apiKey = geminiApiKey,
                system = "You are the LIFEOS Multi-Agent Consolidator. Summarize the agent council findings in 3-5 concise plain sentences grounded strictly in the provided facts. Do not invent tasks or dates.",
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
            proposals = proposals.distinctBy { it.dedupKey.ifBlank { it.id } },
            generatedAt = nowMillis,
        )
        return OrchestrationRunResult(plan, auditEntries)
    }

    private fun selectCollaboratingAgents(objective: String, perms: AgentPermissionConfig): List<AgentId> {
        val l = objective.lowercase()
        val ordered = mutableListOf<AgentId>()
        ordered += AgentId.STRATEGY
        if (l.contains("career") || l.contains("job") || l.contains("skill") || l.contains("learn") || l.contains("interview") || l.contains("full")) {
            ordered += AgentId.CAREER
            ordered += AgentId.LEARNING
        }
        if (l.contains("finance") || l.contains("budget") || l.contains("money") || l.contains("saving") || l.contains("cashflow") || l.contains("cash flow") || l.contains("full")) {
            ordered += AgentId.FINANCE
        }
        ordered += AgentId.PRODUCTIVITY
        if (l.contains("habit") || l.contains("routine") || l.contains("streak") || l.contains("full")) {
            ordered += AgentId.HABIT
        }
        if (l.contains("research") || l.contains("note") || l.contains("knowledge") || l.contains("full")) {
            ordered += AgentId.RESEARCH
        }
        ordered += AgentId.ACCOUNTABILITY
        // Ensure all enabled agents appear if user asks for "full council" or "weekly"
        if (l.contains("council") || l.contains("weekly") || l.contains("audit") || l.contains("all")) {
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

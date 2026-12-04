package com.example.lifeos.domain.agent

import com.example.lifeos.domain.AgentId
import com.example.lifeos.domain.AgentTool
import com.example.lifeos.domain.AiProposal
import com.example.lifeos.domain.AiProposalTaskSpec
import com.example.lifeos.domain.CareerObjective
import com.example.lifeos.domain.CoachFormat
import com.example.lifeos.domain.RiskLevel
import com.example.lifeos.domain.SkillGapItem
import com.example.lifeos.domain.career.CareerLearningEngine
import com.example.lifeos.domain.habitConsistencyPercent
import com.example.lifeos.domain.isClosedTask
import com.example.lifeos.domain.isOverdue
import com.example.lifeos.domain.summarizeFinance
import com.example.lifeos.domain.summarizeWellbeing
import com.example.lifeos.domain.todayDateKey
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import kotlin.math.roundToInt

internal class SharedCouncilContext(
    var identifiedCareerObjective: CareerObjective? = null,
    var identifiedSkillGaps: List<SkillGapItem> = emptyList(),
    var priorityQueue: List<AgentId> = emptyList(),
)

internal object AgentSpecialistRunners {

    fun runAgent(
        agent: AgentId,
        runId: String,
        objective: String,
        snapshot: AgentWorkspaceSnapshot,
        shared: SharedCouncilContext,
        findings: MutableList<String>,
        handoffs: MutableList<String>,
        proposals: MutableList<AiProposal>,
        tryTool: (AgentTool, String, () -> String) -> Boolean,
        nowMillis: Long,
    ) {
        when (agent) {
            AgentId.CHIEF_INTELLIGENCE -> {
                tryTool(AgentTool.ORCHESTRATE_DELEGATION, "Delegate specialist execution queue") {
                    findings += "Delegated priority order: ${shared.priorityQueue.take(6).joinToString(" -> ") { it.name }} (${shared.priorityQueue.size} agents)."
                    handoffs += "Chief Intelligence coordinating validation & conflict resolution across ${shared.priorityQueue.size} specialists."
                    "Delegated ${shared.priorityQueue.size} specialists"
                }
                tryTool(AgentTool.READ_PREDICTIONS, "Scan critical risk triggers") {
                    val critical = snapshot.predictiveReport.predictions.filter { it.riskLevel == RiskLevel.CRITICAL || it.riskLevel == RiskLevel.HIGH }
                    if (critical.isNotEmpty()) {
                        findings += "Priority escalation: ${critical.size} high/critical prediction(s) flagged."
                    }
                    "Scanned ${snapshot.predictiveReport.predictions.size} risk models"
                }
            }

            AgentId.STRATEGY -> {
                tryTool(AgentTool.READ_GOALS, "Inspect active portfolio") {
                    val active = snapshot.goals.filter { it.status == "active" }
                    val stalled = active.filter { g -> snapshot.tasks.none { it.goalId == g.id && !isClosedTask(it) } }
                    findings += "${active.size} active goal(s); ${stalled.size} without next tasks."
                    val careerObj = shared.identifiedCareerObjective
                    if (careerObj != null) {
                        handoffs += "Flagged career objective \"${careerObj.title}\" for Career & Learning decomposition."
                    } else if (objective.contains("career", true) || objective.contains("engineer", true) || objective.contains("job", true)) {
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
                    if (shared.identifiedCareerObjective == null && snapshot.careerObjectives.isNotEmpty()) {
                        shared.identifiedCareerObjective = snapshot.careerObjectives.first()
                    }
                    findings += "Open skill gaps: ${shared.identifiedSkillGaps.size}; active objectives: ${snapshot.careerObjectives.count { it.status == "Active" }}."
                    if (shared.identifiedSkillGaps.isNotEmpty()) {
                        handoffs += "Top gaps passed to Learning Agent: ${shared.identifiedSkillGaps.take(3).joinToString { "${it.skillName} (L${it.currentLevel}->L${it.targetLevel})" }}."
                    }
                    "Evaluated ${shared.identifiedSkillGaps.size} skill gaps"
                }
                val careerObj = shared.identifiedCareerObjective
                if (careerObj != null) {
                    tryTool(AgentTool.PROPOSE_MILESTONE, "Career milestone") {
                        val topGap = shared.identifiedSkillGaps.firstOrNull()
                        if (topGap != null) {
                            proposals += CoachFormat.validateProposal(
                                AiProposal(
                                    id = UUID.randomUUID().toString(),
                                    createdAt = nowMillis,
                                    updatedAt = nowMillis,
                                    messageId = runId,
                                    actionType = "CREATE_MILESTONE",
                                    title = "Close ${topGap.skillName} gap to L${topGap.targetLevel}",
                                    explanation = "Recommended by Career Agent for ${careerObj.title}",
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
                    val gaps = shared.identifiedSkillGaps.take(2)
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
                if (shared.identifiedSkillGaps.isNotEmpty()) {
                    tryTool(AgentTool.PROPOSE_TASKS, "Propose learning study block") {
                        val topGap = shared.identifiedSkillGaps.first()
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
                val targetTitle = shared.identifiedCareerObjective?.title ?: snapshot.goals.firstOrNull { it.status == "active" }?.title
                if (!topNoteTitle.isNullOrBlank() && !targetTitle.isNullOrBlank()) {
                    tryTool(AgentTool.LINK_KNOWLEDGE_EDGE, "Connect note \"$topNoteTitle\" -> \"$targetTitle\"") {
                        handoffs += "Cross-linked note \"$topNoteTitle\" to \"$targetTitle\" for Strategy & Learning alignment."
                        "Prepared link: $topNoteTitle -> $targetTitle"
                    }
                }
            }

            AgentId.KNOWLEDGE -> {
                tryTool(AgentTool.SEARCH_KNOWLEDGE, "Audit note tags and cross-module index") {
                    val taggedCount = snapshot.knowledgeNotes.count { !it.fields["tags"].isNullOrBlank() }
                    findings += "Knowledge index: ${snapshot.knowledgeNotes.size} notes ($taggedCount tagged), ${snapshot.decisions.size} decisions."
                    if (snapshot.knowledgeNotes.size > taggedCount) {
                        handoffs += "Recommended adding tags to ${snapshot.knowledgeNotes.size - taggedCount} untagged notes."
                    }
                    "Indexed ${snapshot.knowledgeNotes.size} knowledge nodes"
                }
            }

            AgentId.HABIT -> {
                var atRiskTitle: String? = null
                tryTool(AgentTool.READ_HABITS, "Assess habit stability") {
                    val todayDate = Instant.ofEpochMilli(nowMillis).atZone(ZoneId.systemDefault()).toLocalDate()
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
                        val habPred = snapshot.predictiveReport.predictions.firstOrNull { it.domain.name == "HABIT_ABANDONMENT" }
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

            AgentId.PROJECT_MANAGER -> {
                var stalledProjectTitle: String? = null
                tryTool(AgentTool.READ_PROJECTS, "Evaluate Execution Projects critical path") {
                    val activeProjects = snapshot.projects.filter { !it.status.equals("Completed", ignoreCase = true) }
                    val atRisk = activeProjects.firstOrNull {
                        it.status.equals("Blocked", ignoreCase = true) || it.status.equals("At Risk", ignoreCase = true)
                    }
                    stalledProjectTitle = atRisk?.fields?.get("title")
                    findings += "${snapshot.projects.size} total project(s), ${activeProjects.size} active${atRisk?.let { " (watch: ${it.fields["title"] ?: it.status})" } ?: ""}."
                    if (atRisk != null) handoffs += "Escalated stalled project '${atRisk.fields["title"] ?: atRisk.id}' to Productivity Agent."
                    "Inspected ${snapshot.projects.size} projects"
                }
                if (!stalledProjectTitle.isNullOrBlank()) {
                    tryTool(AgentTool.PROPOSE_PROJECT_ACTION, "Queue project unblock sprint") {
                        proposals += CoachFormat.validateProposal(
                            AiProposal(
                                id = UUID.randomUUID().toString(),
                                createdAt = nowMillis,
                                updatedAt = nowMillis,
                                messageId = runId,
                                actionType = "CREATE_TASKS",
                                title = "Unblock project: $stalledProjectTitle",
                                explanation = "Project Manager Agent flagged project blocker requiring immediate triage.",
                                sourceContext = "Multi-Agent Council (Project Manager)",
                                priority = "high",
                                dueDate = todayDateKey(nowMillis),
                                estimatedMinutes = 30,
                                dedupKey = "AGENT_PROJ_UNBLOCK_${stalledProjectTitle!!.lowercase()}_${todayDateKey(nowMillis)}",
                            ),
                        )
                        "Proposed project triage task"
                    }
                }
            }

            AgentId.DECISION_ANALYST -> {
                tryTool(AgentTool.READ_DECISIONS, "Audit pending decisions & reversibility") {
                    val open = snapshot.decisions.filter { it.status.equals("Open", ignoreCase = true) || it.status.equals("Pending", ignoreCase = true) }
                    findings += "${snapshot.decisions.size} Decision Lab entry/entries (${open.size} open for decision)."
                    if (open.isNotEmpty()) {
                        handoffs += "Flagged open decision '${open.first().title}' for expected-value vs reversibility review."
                    }
                    "Evaluated ${snapshot.decisions.size} decisions"
                }
            }

            AgentId.SECURITY -> {
                tryTool(AgentTool.READ_SECURITY_POSTURE, "Audit vault & privacy boundaries") {
                    val wb = summarizeWellbeing(snapshot.wellbeingEntries, 7, nowMillis)
                    val vaultState = if (snapshot.vaultLockEnabled) "Biometric/PIN lock armed" else "Vault lock optional"
                    val autoKill = if (snapshot.automationEmergencyDisabled) "Emergency Kill engaged" else "Normal operations"
                    findings += "$vaultState · $autoKill · burnoutGuard=${wb.burnoutRisk}."
                    "Audited security posture"
                }
            }

            AgentId.AUTOMATION -> {
                tryTool(AgentTool.READ_AUTOMATION, "Inspect automation safety & kill-switch state") {
                    findings += if (snapshot.automationEmergencyDisabled) {
                        "Automation Emergency Kill Switch is ENGAGED — zero background workflows executing."
                    } else {
                        "Automation rules operating within bounded daily caps and deduplication guards."
                    }
                    "Verified automation guardrails"
                }
            }

            AgentId.SYSTEM_RELIABILITY -> {
                tryTool(AgentTool.READ_SYSTEM_HEALTH, "Audit Room health & execution outcomes") {
                    val outcomeCount = snapshot.executionOutcomes.size
                    findings += "System checks: ${snapshot.healthChecksCount - snapshot.failingHealthChecksCount}/${snapshot.healthChecksCount} healthy; $outcomeCount logged outcomes."
                    "Verified reliability telemetry"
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

            AgentId.NETWORK_OPERATIONS -> {
                tryTool(AgentTool.READ_DEVOPS, "Audit GitHub repos, VLAN plans & deployments") {
                    findings += "IT/DevOps posture: ${snapshot.githubReposCount} repo(s), ${snapshot.networkAssetsCount} tracked host/network asset(s), ${snapshot.deploymentsCount} deployment record(s)."
                    if (snapshot.deploymentsCount > 0) {
                        handoffs += "Notified System Reliability Agent to monitor post-deployment readiness."
                    }
                    "Audited DevOps & network state"
                }
            }

            AgentId.DOCUMENT_INTELLIGENCE -> {
                tryTool(AgentTool.READ_DOCUMENTS, "Review Document Studio library & confidentiality fences") {
                    findings += "Document Studio: ${snapshot.documentsCount} imported/authored document(s) (${snapshot.confidentialDocsCount} marked confidential & excluded from search/AI)."
                    if (snapshot.documentsCount > snapshot.confidentialDocsCount) {
                        handoffs += "Available public document summaries shared with Knowledge Agent for cross-linking."
                    }
                    "Scanned ${snapshot.documentsCount} documents"
                }
            }

            AgentId.TRAVEL_INTELLIGENCE -> {
                tryTool(AgentTool.READ_CALENDAR_MEETINGS, "Check itinerary & timezone events") {
                    val travelEvents = snapshot.upcomingMeetingsCount
                    findings += "Calendar & travel horizon: $travelEvents scheduled external/time-zoned event(s) and ${snapshot.tasks.count { !isClosedTask(it) && (it.title.contains("travel", true) || it.title.contains("flight", true)) }} travel task(s)."
                    "Checked travel readiness"
                }
            }

            AgentId.HEALTH_WELLNESS -> {
                tryTool(AgentTool.READ_WELLBEING, "Assess energy, stress, sleep & experiment signals") {
                    val wb = summarizeWellbeing(snapshot.wellbeingEntries, 7, nowMillis)
                    val eLabel = wb.avgEnergy?.let { "%.1f/5".format(it) } ?: "n/a"
                    val sLabel = wb.avgStress?.let { "%.1f/5".format(it) } ?: "n/a"
                    findings += "7-day wellness: avg energy $eLabel, avg stress $sLabel, burnoutRisk=${wb.burnoutRisk}, active experiments=${snapshot.activeExperimentsCount}."
                    if (wb.burnoutRisk) {
                        handoffs += "Alerted Productivity Agent to cap deep-work load and insert recovery breaks."
                    }
                    "Audited wellness & recovery state"
                }
            }

            AgentId.COMMUNICATION_SPECIALIST -> {
                tryTool(AgentTool.READ_COMMUNICATIONS, "Triage synced inbox & drafts") {
                    findings += "Communications: ${snapshot.emailsCount} synced email(s) across ${snapshot.connectedAccountsCount} connected account(s)."
                    if (snapshot.emailsCount > 0) {
                        handoffs += "Flagged high-signal correspondence to Productivity & Meeting Intelligence Agents (outbound sends remain approval-gated)."
                    }
                    "Triaged ${snapshot.emailsCount} messages"
                }
            }

            AgentId.ASSET_MANAGEMENT -> {
                tryTool(AgentTool.READ_DEVOPS, "Audit infrastructure & hardware inventory") {
                    findings += "Asset ledger: ${snapshot.networkAssetsCount} infrastructure/endpoint asset(s) tracked; ${snapshot.experimentsCount} active/archived lab protocols."
                    "Reviewed ${snapshot.networkAssetsCount} assets"
                }
            }

            AgentId.MEETING_INTELLIGENCE -> {
                tryTool(AgentTool.READ_CALENDAR_MEETINGS, "Analyze upcoming meetings & prep blocks") {
                    findings += "Meeting intelligence: ${snapshot.upcomingMeetingsCount} external calendar event(s) queued for prep notes and action-item extraction."
                    if (snapshot.upcomingMeetingsCount > 0) {
                        handoffs += "Passed upcoming meeting commitments to Productivity Agent for time-block protection."
                    }
                    "Reviewed ${snapshot.upcomingMeetingsCount} calendar events"
                }
            }

            AgentId.OPPORTUNITY_DISCOVERY -> {
                val topOpp = snapshot.opportunities.maxByOrNull { it.fitScore }
                tryTool(AgentTool.READ_OPPORTUNITIES, "Score open opportunities against skill inventory") {
                    findings += "Opportunity pipeline: ${snapshot.opportunities.size} tracked record(s)${topOpp?.let { "; top fit '${it.title}' (${it.fitScore}%)" } ?: ""}."
                    if (topOpp != null && topOpp.fitScore >= 65) {
                        handoffs += "Passed high-fit opportunity '${topOpp.title}' (${topOpp.fitScore}%) to Career & Strategy Agents."
                    }
                    "Evaluated ${snapshot.opportunities.size} opportunities"
                }
                if (topOpp != null && topOpp.fitScore >= 70 && topOpp.linkedGoalId.isNullOrBlank()) {
                    tryTool(AgentTool.PROPOSE_OPPORTUNITY_ACTION, "Queue prep task for top-fit opportunity") {
                        proposals += CoachFormat.validateProposal(
                            AiProposal(
                                id = UUID.randomUUID().toString(),
                                createdAt = nowMillis,
                                updatedAt = nowMillis,
                                messageId = runId,
                                actionType = "CREATE_TASKS",
                                title = "Prepare application for ${topOpp.title}",
                                explanation = "Opportunity Discovery Agent found a ${topOpp.fitScore}% skill match with no active goal link.",
                                sourceContext = "Multi-Agent Council (Opportunity Discovery)",
                                priority = "high",
                                dueDate = topOpp.deadlineDate ?: todayDateKey(nowMillis),
                                estimatedMinutes = 45,
                                dedupKey = "AGENT_OPP_PREP_${topOpp.id}",
                            ),
                        )
                        "Proposed opportunity prep task"
                    }
                }
            }

            AgentId.INTEGRATION_DATA_SYNC -> {
                tryTool(AgentTool.READ_SYNC_STATUS, "Verify connected accounts & pending local-cloud sync queue") {
                    findings += "Sync & integrations: ${snapshot.connectedAccountsCount} external account(s), ${snapshot.pendingSyncCount} local record(s) queued for two-way merge sync."
                    if (snapshot.pendingSyncCount > 0) {
                        handoffs += "Recommended running incremental merge sync via Cloud Sync to clear ${snapshot.pendingSyncCount} dirty item(s)."
                    }
                    "Audited sync queue (${snapshot.pendingSyncCount} pending)"
                }
            }
        }
    }
}

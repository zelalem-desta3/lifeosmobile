package com.example.lifeos

import com.example.lifeos.domain.AgentId
import com.example.lifeos.domain.AgentPermissionConfig
import com.example.lifeos.domain.AgentTool
import com.example.lifeos.domain.AiProposal
import com.example.lifeos.domain.CareerObjective
import com.example.lifeos.domain.CoachFormat
import com.example.lifeos.domain.DataScope
import com.example.lifeos.domain.FeatureRecord
import com.example.lifeos.domain.Goal
import com.example.lifeos.domain.IntelligencePrivacyConfig
import com.example.lifeos.domain.SkillItem
import com.example.lifeos.domain.TaskItem
import com.example.lifeos.domain.agent.AgentToolRegistry
import com.example.lifeos.domain.agent.AgentWorkspaceSnapshot
import com.example.lifeos.domain.agent.MultiAgentOrchestrator
import com.example.lifeos.domain.predictive.PredictiveEngine
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AgentAndOrchestrationTest {

    private fun sampleSnapshot(): AgentWorkspaceSnapshot {
        val goals = listOf(Goal(id = "g1", title = "Become Staff Security Engineer", status = "active"))
        val tasks = listOf(
            TaskItem(id = "t1", title = "Old task 1", dueAt = "2020-01-01", status = "not_started"),
            TaskItem(id = "t2", title = "Old task 2", dueAt = "2020-01-02", status = "not_started"),
        )
        val career = listOf(CareerObjective(id = "co1", title = "Staff Security Engineer", targetRole = "Staff Security", requiredSkills = listOf("Threat Modeling", "Kubernetes")))
        val skills = listOf(SkillItem(id = "s1", name = "Threat Modeling", currentLevel = 2, targetLevel = 5))
        val finance = listOf(FeatureRecord(id = "f1", fields = mapOf("amount" to "1500"), status = "Expense"))
        val pred = PredictiveEngine.evaluateAll(goals, emptyList(), tasks, emptyList(), emptyList(), emptyList(), emptyList(), finance, emptyList(), skills, emptyList(), career)
        return AgentWorkspaceSnapshot(
            goals = goals, milestones = emptyList(), tasks = tasks, checkins = emptyList(),
            habits = emptyList(), habitLogs = emptyList(), focusSessions = emptyList(),
            financeEntries = finance, wellbeingEntries = emptyList(), knowledgeNotes = emptyList(),
            careerObjectives = career, skills = skills, roadmaps = emptyList(), predictiveReport = pred,
        )
    }

    @Test
    fun agentPermissionsAndPrivacyRevocationBlockUnauthorizedTools(): Unit = runBlocking {
        val privacy = IntelligencePrivacyConfig(allowFinance = false)
        val perms = AgentPermissionConfig(
            enabledAgents = setOf(AgentId.STRATEGY, AgentId.FINANCE, AgentId.CAREER, AgentId.LEARNING, AgentId.PRODUCTIVITY, AgentId.ACCOUNTABILITY),
            authorizedScopes = DataScope.entries.toSet() - DataScope.TASKS,
            allowToolProposals = false,
        )
        assertFalse(AgentToolRegistry.isToolAllowed(AgentId.FINANCE, AgentTool.READ_FINANCE, privacy, perms))
        assertFalse(AgentToolRegistry.isToolAllowed(AgentId.PRODUCTIVITY, AgentTool.READ_TASKS, privacy, perms))
        assertFalse(AgentToolRegistry.isToolAllowed(AgentId.CAREER, AgentTool.PROPOSE_MILESTONE, privacy, perms))

        val res = MultiAgentOrchestrator.orchestrate(
            objective = "Full council career and finance audit",
            snapshot = sampleSnapshot(),
            privacy = privacy,
            perms = perms,
        )
        assertTrue(res.plan.proposals.isEmpty())
        assertTrue(res.auditEntries.any { it.agentName == "FINANCE" && !it.authorized })
        assertTrue(res.auditEntries.any { it.agentName == "PRODUCTIVITY" && !it.authorized })
    }

    @Test
    fun multiAgentCollaborationProducesConsolidatedPlanHandoffsAndRespectsLimits(): Unit = runBlocking {
        val perms = AgentPermissionConfig(maxToolsPerAgentRun = 1, useGeminiEnrichment = false)
        val res = MultiAgentOrchestrator.orchestrate(
            objective = "Full council career transition and weekly schedule plan",
            snapshot = sampleSnapshot(),
            privacy = IntelligencePrivacyConfig(),
            perms = perms,
        )
        assertEquals(AgentId.entries.size, res.plan.contributions.size)
        assertFalse(res.plan.usedGemini)
        // With maxToolsPerAgentRun=1, second tool calls hit execution limit cleanly
        val limitedCalls = res.plan.contributions.flatMap { it.toolCalls }.filter { it.outputSummary == "Execution limit reached" }
        assertTrue(limitedCalls.isNotEmpty())

        // With generous tool limit, Career -> Learning -> Productivity collaborate and emit proposals
        val fullRes = MultiAgentOrchestrator.orchestrate(
            objective = "Career transition roadmap & productivity schedule",
            snapshot = sampleSnapshot(),
            privacy = IntelligencePrivacyConfig(),
            perms = AgentPermissionConfig(maxToolsPerAgentRun = 4),
        )
        assertTrue(fullRes.plan.proposals.isNotEmpty())
        assertTrue(fullRes.plan.contributions.any { it.handoffNotes.isNotEmpty() })
        assertTrue(fullRes.auditEntries.isNotEmpty())
    }

    @Test
    fun aiProposalValidatorRejectsMalformedPayloads() {
        val badDate = CoachFormat.validateProposal(
            AiProposal(id = "p1", actionType = "CREATE_GOAL", title = "Valid Goal", targetDate = "invalid-date"),
        )
        assertFalse(badDate.isValid)
        assertTrue(badDate.validationErrors.any { it.contains("targetDate") })

        val badHabit = CoachFormat.validateProposal(
            AiProposal(id = "p2", actionType = "CREATE_HABIT", title = "Read", journeyDays = 99),
        )
        assertFalse(badHabit.isValid)

        val unknownType = CoachFormat.validateProposal(
            AiProposal(id = "p3", actionType = "DROP_DATABASE", title = "Hack"),
        )
        assertFalse(unknownType.isValid)

        val valid = CoachFormat.validateProposal(
            AiProposal(id = "p4", actionType = "CREATE_GOAL", title = "Ship Release", targetDate = "2026-12-30"),
        )
        assertTrue(valid.isValid)
    }

    @Test
    fun twentyFourAgentsParallelQueueTelemetryAndCancellationWork(): Unit = runBlocking {
        assertEquals(24, AgentId.entries.size)
        AgentId.entries.forEach { agent ->
            assertTrue("Missing scopes for $agent", AgentToolRegistry.AGENT_SCOPES.containsKey(agent))
            assertTrue("Missing tools for $agent", AgentToolRegistry.AGENT_TOOLS.containsKey(agent))
        }

        val richSnap = sampleSnapshot().copy(
            documentsCount = 4,
            confidentialDocsCount = 1,
            opportunities = listOf(
                com.example.lifeos.domain.opportunities.OpportunityRecord(
                    id = "opp1",
                    title = "Staff Security Fellowship",
                    fitScore = 82,
                    deadlineDate = "2026-12-20",
                ),
            ),
            githubReposCount = 3,
            networkAssetsCount = 5,
            deploymentsCount = 2,
            connectedAccountsCount = 2,
            emailsCount = 10,
            upcomingMeetingsCount = 4,
            pendingSyncCount = 3,
        )
        val parallelRes = MultiAgentOrchestrator.orchestrate(
            objective = "Full council devops, documents, opportunities, meetings, communications & sync audit",
            snapshot = richSnap,
            privacy = IntelligencePrivacyConfig(),
            perms = AgentPermissionConfig(useGeminiEnrichment = false),
            mode = com.example.lifeos.domain.AgentExecutionMode.PARALLEL,
        )
        assertEquals(24, parallelRes.plan.contributions.size)
        assertEquals(com.example.lifeos.domain.AgentExecutionMode.PARALLEL, parallelRes.plan.executionMode)
        assertTrue(parallelRes.plan.estimatedTokens > 0)
        assertEquals("COMPLETED", parallelRes.runState?.status)
        assertEquals(24, parallelRes.runState?.completedAgents)
        assertTrue(parallelRes.messageQueue.isNotEmpty())
        assertTrue(parallelRes.plan.contributions.any { it.agent == AgentId.OPPORTUNITY_DISCOVERY && it.findings.first().contains("Staff Security Fellowship") })
        assertTrue(parallelRes.plan.contributions.any { it.agent == AgentId.DOCUMENT_INTELLIGENCE && it.findings.first().contains("1 marked confidential") })

        val cancelledRes = MultiAgentOrchestrator.orchestrate(
            objective = "Full council review",
            snapshot = richSnap,
            privacy = IntelligencePrivacyConfig(),
            perms = AgentPermissionConfig(useGeminiEnrichment = false),
            cancelSignal = { true },
        )
        assertTrue(cancelledRes.plan.cancelled)
        assertEquals("CANCELLED", cancelledRes.runState?.status)
        assertEquals(0, cancelledRes.plan.contributions.size)
    }
}

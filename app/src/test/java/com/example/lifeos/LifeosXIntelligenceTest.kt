package com.example.lifeos

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import com.example.lifeos.data.db.AiMemoryEntity
import com.example.lifeos.data.db.LifeosDatabase
import com.example.lifeos.data.remote.CoachContextBuilder
import com.example.lifeos.data.repository.LifeosRepository
import com.example.lifeos.device.DeviceIntegrationService
import com.example.lifeos.domain.AgentId
import com.example.lifeos.domain.AgentPermissionConfig
import com.example.lifeos.domain.AutonomyLevel
import com.example.lifeos.domain.AutonomyState
import com.example.lifeos.domain.DeviceIntegrationPrefs
import com.example.lifeos.domain.FeatureRecord
import com.example.lifeos.domain.Goal
import com.example.lifeos.domain.IntelligencePrivacyConfig
import com.example.lifeos.domain.MemoryTier
import com.example.lifeos.domain.PredictionDomain
import com.example.lifeos.domain.TaskItem
import com.example.lifeos.domain.TwinAssumptions
import com.example.lifeos.domain.TwinScenarioDomain
import com.example.lifeos.domain.agent.AgentWorkspaceSnapshot
import com.example.lifeos.domain.agent.MultiAgentOrchestrator
import com.example.lifeos.domain.ai.AiMemoryEngine
import com.example.lifeos.domain.ai.OutcomeLearningEngine
import com.example.lifeos.domain.ai.ReasoningEngine
import com.example.lifeos.domain.autonomy.AutonomyActionRisk
import com.example.lifeos.domain.autonomy.AutonomyDecisionStatus
import com.example.lifeos.domain.autonomy.AutonomyPolicyEngine
import com.example.lifeos.domain.career.CareerLearningEngine
import com.example.lifeos.domain.finance.FinanceIntelligenceEngine
import com.example.lifeos.domain.predictive.PredictiveEngine
import com.example.lifeos.domain.tools.UniversalToolRegistry
import com.example.lifeos.domain.twin.DigitalTwinEngine
import com.example.lifeos.domain.usecase.SystemDiagnosticsUseCase
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LifeosXIntelligenceTest {

    @Test
    fun fiveTierMemoryEngineExpiresConsolidatesAndCorrects() {
        val now = 1_000_000_000L
        val m1 = AiMemoryEntity(
            id = "m1",
            content = "I prefer deep focus blocks early morning before meetings",
            category = "preference",
            tags = "focus",
            importance = 3,
            memoryTier = MemoryTier.SHORT_TERM.name,
            confidence = 0.80,
            createdAt = now,
            updatedAt = now,
        )
        val m2 = AiMemoryEntity(
            id = "m2",
            content = "I prefer deep focus blocks early morning before meetings!",
            category = "preference",
            tags = "morning",
            importance = 4,
            memoryTier = MemoryTier.EPISODIC.name,
            confidence = 0.82,
            createdAt = now,
            updatedAt = now,
        )
        val expired = AiMemoryEntity(
            id = "m_exp",
            content = "Temporary sprint note",
            memoryTier = MemoryTier.SHORT_TERM.name,
            expiresAt = now - 5_000L,
            createdAt = now - 20_000L,
            updatedAt = now - 20_000L,
        )

        val prunedIds = AiMemoryEngine.pruneExpiredIds(listOf(m1, m2, expired), nowMillis = now)
        assertEquals(listOf("m_exp"), prunedIds)

        val consolidated = AiMemoryEngine.consolidateMemories(listOf(m1, m2, expired), nowMillis = now)
        assertEquals(1, consolidated.mergedCount)
        assertEquals(1, consolidated.createdOrUpdated.size)
        val merged = consolidated.createdOrUpdated.first()
        assertEquals(MemoryTier.LONG_TERM.name, merged.memoryTier)
        assertTrue(merged.confidence > 0.85)
        assertTrue(merged.consolidatedFromIds.isNotBlank())

        val corrected = AiMemoryEngine.correctMemory(merged, "Deep focus 7am-10am daily", MemoryTier.PREFERENCE, 5, now)
        assertEquals("Deep focus 7am-10am daily", corrected.content)
        assertEquals(MemoryTier.PREFERENCE.name, corrected.memoryTier)
        assertEquals(0.98, corrected.confidence, 0.01)
    }

    @Test
    fun reasoningEngineDetectsBurnoutAndOutcomeLoopFeedsCoachContext() {
        val wbBurnout = listOf(
            FeatureRecord(
                id = "w1",
                fields = mapOf("energy" to "2", "stress" to "5", "sleepHours" to "5.2"),
                createdAt = System.currentTimeMillis(),
            ),
        )
        val outcomes = listOf(
            OutcomeLearningEngine.buildOutcome(sourceType = "task", domain = "productivity", actionTitle = "Task A", actualOutcome = "MISSED", deltaMinutes = 25),
            OutcomeLearningEngine.buildOutcome(sourceType = "task", domain = "productivity", actionTitle = "Task B", actualOutcome = "DELAYED", deltaMinutes = 30),
        )
        val trace = ReasoningEngine.reason(
            objective = "Plan my next 3 days",
            goals = listOf(Goal(id = "g1", title = "Launch Product", status = "active")),
            tasks = listOf(TaskItem(id = "t1", title = "Ship SDK", dueAt = "2020-01-01", estimatedMinutes = 240)),
            habits = emptyList(),
            habitLogs = emptyList(),
            wellbeingEntries = wbBurnout,
            financeEntries = emptyList(),
            outcomes = outcomes,
            autonomyState = AutonomyState(level = AutonomyLevel.LEVEL_2_SAFE_EXECUTION),
            dailyCapacityMinutes = 180,
        )
        assertTrue(trace.steps.any { it.phase == "EVIDENCE" })
        assertTrue(trace.steps.any { it.phase == "CONSTRAINT" })
        assertTrue(trace.steps.any { it.phase == "SCENARIO_COMPARE" })
        assertTrue(trace.steps.any { it.phase == "VERIFICATION" })
        assertTrue(trace.constraintWarnings.any { it.contains("Burnout", ignoreCase = true) })

        val ctx = CoachContextBuilder.buildWithIntelligence(
            goals = listOf(Goal(id = "g1", title = "Launch Product", status = "active")),
            milestones = emptyList(),
            tasks = emptyList(),
            habits = emptyList(),
            habitLogs = emptyList(),
            focusSessions = emptyList(),
            financeEntries = emptyList(),
            wellbeingEntries = wbBurnout,
            questionnaireRuns = emptyList(),
            templates = emptyList(),
            knowledgeNotes = emptyList(),
            reflections = emptyList(),
            fearWorksheets = emptyList(),
            privacy = IntelligencePrivacyConfig(),
            executionOutcomes = outcomes,
            autonomyState = AutonomyState(),
        )
        assertTrue(ctx.intelligenceSummary.contains("OUTCOME LEARNING LOOP"))
        assertTrue(ctx.intelligenceSummary.contains("REASONING TRACE"))
    }

    @Test
    fun autonomyPolicyEngineEnforcesSafetyGatesAndStops() {
        val stopped = AutonomyState(level = AutonomyLevel.LEVEL_4_BOUNDED_WORKFLOWS, emergencyStopped = true)
        assertEquals(
            AutonomyDecisionStatus.BLOCKED_PAUSED_OR_STOPPED,
            AutonomyPolicyEngine.evaluate(stopped, AutonomyActionRisk.SAFE_WORKFLOW, explicitUserConfirmed = true).status,
        )

        val paused = AutonomyState(level = AutonomyLevel.LEVEL_4_BOUNDED_WORKFLOWS, globalPaused = true)
        assertEquals(
            AutonomyDecisionStatus.BLOCKED_PAUSED_OR_STOPPED,
            AutonomyPolicyEngine.evaluate(paused, AutonomyActionRisk.SAFE_WORKFLOW, callerIsAutonomousBackground = true).status,
        )

        val l4Active = AutonomyState(level = AutonomyLevel.LEVEL_4_BOUNDED_WORKFLOWS)
        // High-risk financial/security/destructive/goal actions MUST always ask confirmation even at L4
        assertEquals(
            AutonomyDecisionStatus.REQUIRE_CONFIRMATION,
            AutonomyPolicyEngine.evaluate(l4Active, AutonomyActionRisk.FINANCIAL, explicitUserConfirmed = false).status,
        )
        assertEquals(
            AutonomyDecisionStatus.REQUIRE_CONFIRMATION,
            AutonomyPolicyEngine.evaluate(l4Active, AutonomyActionRisk.SECURITY_OR_VAULT, explicitUserConfirmed = false).status,
        )
        assertEquals(
            AutonomyDecisionStatus.REQUIRE_CONFIRMATION,
            AutonomyPolicyEngine.evaluate(l4Active, AutonomyActionRisk.DESTRUCTIVE, explicitUserConfirmed = false).status,
        )
        assertEquals(
            AutonomyDecisionStatus.ALLOW_AUTOMATIC,
            AutonomyPolicyEngine.evaluate(l4Active, AutonomyActionRisk.SAFE_WORKFLOW, explicitUserConfirmed = false).status,
        )
    }

    @Test
    fun fifteenAgentsPredictiveTenDomainsAndTwinScenarioPackOperateEndToEnd(): Unit = runBlocking {
        val goals = listOf(Goal(id = "g1", title = "Senior Architecture Mastery", status = "active"))
        val tasks = listOf(TaskItem(id = "t1", title = "Audit service", dueAt = "2020-01-01", status = "not_started"))
        val projects = listOf(FeatureRecord(id = "p1", fields = mapOf("title" to "Platform Migration", "deadline" to "2020-01-10"), status = "Blocked"))
        val pred = PredictiveEngine.evaluateAll(
            goals = goals,
            milestones = emptyList(),
            tasks = tasks,
            checkins = emptyList(),
            habits = emptyList(),
            habitLogs = emptyList(),
            focusSessions = emptyList(),
            financeEntries = emptyList(),
            wellbeingEntries = emptyList(),
            skills = emptyList(),
            roadmaps = emptyList(),
            careerObjectives = emptyList(),
            projects = projects,
        )
        assertEquals(10, PredictionDomain.entries.size)
        assertEquals(10, pred.predictions.size)
        assertTrue(pred.predictions.all { it.timePeriod.isNotBlank() && it.limitations.isNotBlank() })

        val snap = AgentWorkspaceSnapshot(
            goals = goals,
            milestones = emptyList(),
            tasks = tasks,
            checkins = emptyList(),
            habits = emptyList(),
            habitLogs = emptyList(),
            focusSessions = emptyList(),
            financeEntries = emptyList(),
            wellbeingEntries = emptyList(),
            knowledgeNotes = emptyList(),
            careerObjectives = emptyList(),
            skills = emptyList(),
            roadmaps = emptyList(),
            predictiveReport = pred,
            projects = projects,
        )
        val orch = MultiAgentOrchestrator.orchestrate(
            objective = "Full system review",
            snapshot = snap,
            privacy = IntelligencePrivacyConfig(),
            perms = AgentPermissionConfig(useGeminiEnrichment = false),
        )
        assertEquals(15, AgentId.entries.size)
        assertEquals(15, orch.plan.contributions.size)
        assertEquals(AgentId.CHIEF_INTELLIGENCE, orch.plan.contributions.first().agent)

        val baseline = TwinAssumptions(monthlyIncome = 6000.0, monthlyFixedExpenses = 3200.0, debtBalance = 4000.0, debtAprPct = 8.0)
        val userDef = baseline.copy(monthlyContribution = 1200.0)
        val pack = DigitalTwinEngine.simulateScenarioPack(TwinScenarioDomain.FINANCIAL_GROWTH, baseline, userDef, 1, 1)
        assertEquals(4, pack.tiers.size)
        assertTrue(pack.sensitivityDrivers.isNotEmpty())
        assertTrue(pack.projectedDebtPayoffMonths in 1..60)
        assertEquals(2800.0, pack.netMonthlyCashFlow, 0.01)

        val score = CareerLearningEngine.scoreCareerGoalAlignment(emptyList(), emptyList(), goals)
        assertTrue(score in 0..100)
    }

    @Test
    fun financeIntelligenceDeviceRevocationToolRegistryAndTelemetryWorkCleanly(): Unit = runBlocking {
        val entries = listOf(
            FeatureRecord(id = "i1", status = "Income", fields = mapOf("title" to "Salary", "amount" to "5000", "category" to "Salary")),
            FeatureRecord(id = "e1", status = "Expense", fields = mapOf("title" to "Groceries 1", "amount" to "120", "category" to "Food")),
            FeatureRecord(id = "e2", status = "Expense", fields = mapOf("title" to "Groceries 2", "amount" to "130", "category" to "Food")),
            FeatureRecord(id = "e3", status = "Expense", fields = mapOf("title" to "Groceries 3", "amount" to "125", "category" to "Food")),
            FeatureRecord(id = "e4", status = "Expense", fields = mapOf("title" to "Huge Dining Splurge", "amount" to "950", "category" to "Food")),
        )
        val budgets = listOf(FeatureRecord(id = "b1", fields = mapOf("category" to "Food", "limit" to "600")))
        val savings = listOf(FeatureRecord(id = "s1", fields = mapOf("title" to "Emergency Fund", "target" to "10000", "current" to "5500")))
        val debts = listOf(FeatureRecord(id = "d1", fields = mapOf("title" to "Auto Loan", "balance" to "6000", "apr" to "5.5", "monthly_payment" to "350")))
        val recurring = listOf(FeatureRecord(id = "r1", fields = mapOf("title" to "Fiber Internet", "amount" to "75", "cadence" to "Monthly")))

        val finReport = FinanceIntelligenceEngine.analyze(entries, budgets, savings, debts, recurring)
        assertTrue(finReport.budgets.first().isOverBudget)
        assertTrue(finReport.anomalies.isNotEmpty())
        assertTrue(finReport.debts.first().estimatedPayoffMonths in 15..25)
        assertTrue(finReport.healthScore in 5..100)

        val ctx = ApplicationProvider.getApplicationContext<Context>()
        WorkManagerTestInitHelper.initializeTestWorkManager(ctx)
        val deviceService = DeviceIntegrationService(ctx)
        val revokedSnap = deviceService.collectSnapshot(
            ttsReady = true,
            prefs = DeviceIntegrationPrefs(enabledAdapters = mapOf("calendar" to false, "speech" to false)),
        )
        assertFalse(revokedSnap.statuses.first { it.id == "calendar" }.userEnabled)
        assertFalse(revokedSnap.statuses.first { it.id == "speech" }.userEnabled)

        val db = Room.inMemoryDatabaseBuilder(ctx, LifeosDatabase::class.java).allowMainThreadQueries().build()
        val repo = LifeosRepository(ctx, db)
        val toolReg = UniversalToolRegistry(repo)
        val secOut = toolReg.execute(
            request = com.example.lifeos.domain.UniversalToolRequest(toolId = "security.posture"),
            privacy = IntelligencePrivacyConfig(),
            perms = AgentPermissionConfig(),
            autonomyState = AutonomyState(),
        )
        assertEquals("SUCCEEDED", secOut.status)

        val diag = SystemDiagnosticsUseCase(repo)
        val tel = diag.collectPerformanceTelemetry()
        assertTrue(tel.recommendations.isNotEmpty())
        db.close()
    }
}

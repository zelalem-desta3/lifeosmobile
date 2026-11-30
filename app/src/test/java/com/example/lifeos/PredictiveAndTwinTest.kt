package com.example.lifeos

import com.example.lifeos.domain.Checkin
import com.example.lifeos.domain.FeatureRecord
import com.example.lifeos.domain.Goal
import com.example.lifeos.domain.Habit
import com.example.lifeos.domain.HabitLog
import com.example.lifeos.domain.Milestone
import com.example.lifeos.domain.PredictionDomain
import com.example.lifeos.domain.RiskLevel
import com.example.lifeos.domain.SkillItem
import com.example.lifeos.domain.TaskItem
import com.example.lifeos.domain.TwinScenarioDomain
import com.example.lifeos.domain.predictive.PredictiveEngine
import com.example.lifeos.domain.todayDateKey
import com.example.lifeos.domain.twin.DigitalTwinEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PredictiveAndTwinTest {

    @Test
    fun predictiveEngineProducesAllEightEvidenceBackedPredictions() {
        val now = System.currentTimeMillis()
        val goals = listOf(Goal(id = "g1", title = "Launch Mobile App", status = "active", targetDate = "2020-01-01"))
        val milestones = listOf(Milestone(id = "m1", goalId = "g1", title = "Alpha", completed = false))
        val tasks = listOf(
            TaskItem(id = "t1", goalId = "g1", title = "Overdue Work", dueAt = "2020-01-01", estimatedMinutes = 300, status = "not_started"),
            TaskItem(id = "t2", goalId = "g1", title = "Late Work", dueAt = "2020-01-01", status = "completed", completedAt = now),
        )
        val checkins = listOf(Checkin(id = "c1", goalId = "g1", dateKey = todayDateKey(now), status = "blocked"))
        val habits = listOf(Habit(id = "h1", title = "Code Practice", active = true))
        val finance = listOf(
            FeatureRecord(id = "f1", fields = mapOf("amount" to "1000"), status = "Income"),
            FeatureRecord(id = "f2", fields = mapOf("amount" to "1200", "category" to "Rent"), status = "Expense"),
        )
        val skills = listOf(SkillItem(id = "s1", name = "Kotlin", currentLevel = 1, targetLevel = 5))

        val report = PredictiveEngine.evaluateAll(
            goals = goals, milestones = milestones, tasks = tasks, checkins = checkins,
            habits = habits, habitLogs = emptyList(), focusSessions = emptyList(),
            financeEntries = finance, wellbeingEntries = emptyList(), skills = skills,
            dailyCapacityMinutes = 120, nowMillis = now,
        )

        assertEquals(PredictionDomain.entries.size, report.predictions.size)
        assertTrue(report.predictions.all { it.supportingEvidence.isNotEmpty() && it.assumptions.isNotEmpty() && it.recommendedIntervention.isNotBlank() && it.confidence in 0.1..1.0 && it.calculatedAt == now })
        val deadline = report.predictions.first { it.domain == PredictionDomain.DEADLINE_RISK }
        assertTrue(deadline.riskLevel >= RiskLevel.HIGH)
        val budget = report.predictions.first { it.domain == PredictionDomain.FINANCIAL_BUDGET }
        assertTrue(budget.riskLevel >= RiskLevel.HIGH)
    }

    @Test
    fun digitalTwinSimulatesAllDomainsReproduciblyWithoutModifyingRecords() {
        val goals = mutableListOf(Goal(id = "g1", title = "Goal 1", status = "active"))
        val tasks = mutableListOf(TaskItem(id = "t1", title = "Task 1", status = "not_started"))
        val baseline = DigitalTwinEngine.computeBaselineAssumptions(
            goals = goals, tasks = tasks, habits = emptyList(), habitLogs = emptyList(),
            focusSessions = emptyList(), financeEntries = emptyList(), wellbeingEntries = emptyList(),
        )
        val alternative = baseline.copy(
            dailyDeepWorkHours = baseline.dailyDeepWorkHours + 2.0,
            weeklyTasksCapacity = baseline.weeklyTasksCapacity + 6,
            monthlyContribution = baseline.monthlyContribution + 500.0,
            learningHoursPerWeek = baseline.learningHoursPerWeek + 4.0,
            habitAdherencePct = 90.0,
            careerSalaryDeltaPct = 35.0,
        )

        TwinScenarioDomain.entries.forEach { domain ->
            val r1 = DigitalTwinEngine.simulate(domain, baseline, alternative, goals.size, tasks.size)
            val r2 = DigitalTwinEngine.simulate(domain, baseline, alternative, goals.size, tasks.size)
            assertEquals(r1, r2)
            assertTrue(r1.comparisons.isNotEmpty())
            assertTrue(r1.expectedOutcomes.isNotEmpty())
            assertTrue(r1.risks.isNotEmpty())
            assertTrue(r1.uncertaintyRange.isNotBlank())
        }

        // Source inputs remain unchanged
        assertEquals(1, goals.size)
        assertEquals(1, tasks.size)
    }
}

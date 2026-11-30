package com.example.lifeos

import com.example.lifeos.domain.Evidence
import com.example.lifeos.domain.FeatureRecord
import com.example.lifeos.domain.Goal
import com.example.lifeos.domain.HabitLog
import com.example.lifeos.domain.Outcome
import com.example.lifeos.domain.PaceStatus
import com.example.lifeos.domain.TaskItem
import com.example.lifeos.domain.buildMomentumSeries
import com.example.lifeos.domain.dateKeyFromMillis
import com.example.lifeos.domain.goalBurnUp
import com.example.lifeos.domain.habitStreaks
import com.example.lifeos.domain.summarizeFinance
import com.example.lifeos.domain.summarizeWellbeing
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InsightsMathTest {

    private val dayMs = 86_400_000L

    @Test
    fun `buildMomentumSeries aggregates focus habits tasks energy and sleep`() {
        val now = 1_780_000_000_000L
        val todayKey = dateKeyFromMillis(now)
        val tasks = listOf(
            TaskItem(id = "t1", title = "Task 1", status = "completed", completedAt = now),
            TaskItem(id = "t2", title = "Task 2", status = "not_started"),
        )
        val logs = listOf(HabitLog(id = "hl1", habitId = "h1", dateKey = todayKey))
        val focus = listOf(FeatureRecord(id = "f1", createdAt = now, fields = mapOf("date" to todayKey, "minutes" to "45")))
        val wellbeing = listOf(FeatureRecord(id = "w1", createdAt = now, fields = mapOf("energy" to "4", "sleep" to "8.0")))

        val series = buildMomentumSeries(14, tasks, logs, focus, wellbeing, now)
        assertEquals(14, series.size)
        val today = series.last()
        assertEquals(todayKey, today.dateKey)
        assertEquals(45, today.focusMinutes)
        assertEquals(1, today.habitCheckins)
        assertEquals(1, today.tasksDone)
        assertEquals(4.0, today.energyAvg!!, 0.01)
        assertEquals(8.0, today.sleepAvg!!, 0.01)
    }

    @Test
    fun `summarizeFinance computes net cash flow savings rate and top categories`() {
        val entries = listOf(
            FeatureRecord(id = "1", status = "Income", fields = mapOf("amount" to "5000", "currency" to "usd", "category" to "Salary")),
            FeatureRecord(id = "2", status = "Expense", fields = mapOf("amount" to "1500", "category" to "Rent")),
            FeatureRecord(id = "3", status = "Expense", fields = mapOf("amount" to "500", "category" to "Food")),
            FeatureRecord(id = "4", status = "Transfer", fields = mapOf("amount" to "1000", "category" to "Savings")),
        )
        val summary = summarizeFinance(entries)
        assertEquals("USD", summary.currency)
        assertEquals(5000.0, summary.totalIncome, 0.01)
        assertEquals(2000.0, summary.totalExpenses, 0.01)
        assertEquals(1000.0, summary.totalTransfers, 0.01)
        assertEquals(3000.0, summary.netCashFlow, 0.01)
        assertEquals(60, summary.savingsRatePct)
        assertEquals("Rent", summary.topExpenseCategories.first().category)
    }

    @Test
    fun `summarizeWellbeing flags burnout risk when stress high and sleep low`() {
        val now = 1_780_000_000_000L
        val highStressLowSleep = listOf(
            FeatureRecord(id = "1", createdAt = now, fields = mapOf("energy" to "2", "stress" to "4", "sleep" to "5.5")),
            FeatureRecord(id = "2", createdAt = now - dayMs, fields = mapOf("energy" to "2", "stress" to "5", "sleep" to "5.0")),
        )
        val risky = summarizeWellbeing(highStressLowSleep, days = 7, nowMillis = now)
        assertTrue(risky.burnoutRisk)

        val healthy = summarizeWellbeing(
            listOf(FeatureRecord(id = "3", createdAt = now, fields = mapOf("energy" to "4", "stress" to "2", "sleep" to "8.0"))),
            days = 7,
            nowMillis = now,
        )
        assertFalse(healthy.burnoutRisk)
    }

    @Test
    fun `goalBurnUp detects ahead of pace`() {
        val start = 1_770_000_000_000L
        val now = start + 10 * dayMs
        val targetDate = dateKeyFromMillis(start + 100 * dayMs)
        val goal = Goal(
            id = "g1",
            createdAt = start,
            title = "Save Emergency Fund",
            targetDate = targetDate,
            outcome = Outcome(targetValue = 100.0, currentValue = 0.0, unit = "%"),
        )
        val ev = listOf(Evidence(id = "e1", createdAt = now - dayMs, goalId = "g1", value = 50.0))
        val burn = goalBurnUp(goal, ev, emptyList(), now)
        assertEquals(PaceStatus.AHEAD, burn.status)
    }

    @Test
    fun `habitStreaks computes longest and current consecutive days`() {
        val now = 1_780_000_000_000L
        val logs = listOf(
            HabitLog(id = "1", habitId = "h1", dateKey = dateKeyFromMillis(now - 2 * dayMs)),
            HabitLog(id = "2", habitId = "h1", dateKey = dateKeyFromMillis(now - dayMs)),
            HabitLog(id = "3", habitId = "h1", dateKey = dateKeyFromMillis(now)),
        )
        val st = habitStreaks(logs, now, "h1")
        assertEquals(3, st.current)
        assertEquals(3, st.longest)
    }
}

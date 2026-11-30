package com.example.lifeos

import com.example.lifeos.domain.Habit
import com.example.lifeos.domain.calculateFutureValue
import com.example.lifeos.domain.computeDailyVictoryScore
import com.example.lifeos.domain.csvCell
import com.example.lifeos.domain.detectHabitTimingStatus
import com.example.lifeos.domain.habitJourneyProgress
import com.example.lifeos.domain.isHabitDelayed
import com.example.lifeos.domain.validateScenario
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class HabitRulesTest {

    @Test
    fun `habit delay detection respects future pause date`() {
        val h1 = Habit(id = "h1", title = "Run 5k", pausedUntilDate = "2026-05-10")
        assertTrue(isHabitDelayed(h1, todayKey = "2026-05-05"))
        assertFalse(isHabitDelayed(h1, todayKey = "2026-05-10"))
        assertFalse(isHabitDelayed(h1, todayKey = "2026-05-11"))
        assertFalse(isHabitDelayed(h1.copy(pausedUntilDate = null), todayKey = "2026-05-05"))
    }

    @Test
    fun `habit timing status detects early wins and explicit override`() {
        assertEquals("early", detectHabitTimingStatus("09:00", LocalTime.of(8, 30), markEarlyExplicitly = false))
        assertEquals("on_time", detectHabitTimingStatus("09:00", LocalTime.of(8, 50), markEarlyExplicitly = false))
        assertEquals("on_time", detectHabitTimingStatus(null, LocalTime.of(7, 0), markEarlyExplicitly = false))
        assertEquals("early", detectHabitTimingStatus(null, LocalTime.of(22, 0), markEarlyExplicitly = true))
    }

    @Test
    fun `daily victory score rewards tasks habits focus and early bonus`() {
        val high = computeDailyVictoryScore(
            tasksDoneToday = 3,
            habitsDoneToday = 4,
            activeHabitsDueToday = 4,
            earlyHabitWins = 2,
            focusMinutesToday = 50,
        )
        assertEquals(100, high.scorePercent)
        assertEquals("Legend Day", high.gradeLabel)

        val empty = computeDailyVictoryScore(0, 0, 2, 0, 0)
        assertEquals(0, empty.scorePercent)
        assertEquals("Fresh Slate", empty.gradeLabel)
    }

    @Test
    fun `habit journey progress clamps and completes at target days`() {
        val p = habitJourneyProgress("2026-01-01", journeyDays = 21, nowDate = LocalDate.of(2026, 1, 21))
        assertEquals(21, p.day)
        assertEquals(100, p.percent)
        assertTrue(p.complete)
    }

    @Test
    fun `future simulator compound math and validation`() {
        assertEquals(12000.0, calculateFutureValue(current = 0.0, monthly = 1000.0, annualPercent = 0.0, years = 1), 0.001)
        assertTrue(calculateFutureValue(1000.0, 200.0, 8.0, 10) > 36000.0)
        assertNull(validateScenario(100.0, 50.0, 7.0, 10))
        assertNotNull(validateScenario(-1.0, 50.0, 7.0, 10))
        assertNotNull(validateScenario(100.0, 50.0, 40.0, 10))
        assertNotNull(validateScenario(100.0, 50.0, 7.0, 0))
    }

    @Test
    fun `csvCell neutralizes spreadsheet formula injection`() {
        assertEquals("'=SUM(A1:A2)", csvCell("=SUM(A1:A2)"))
        assertEquals("'+cmd", csvCell("+cmd"))
        assertEquals("\"hello, world\"", csvCell("hello, world"))
        assertEquals("42", csvCell(42))
    }
}

package com.example.lifeos

import com.example.lifeos.domain.QuestionCondition
import com.example.lifeos.domain.QuestionnaireEngine
import com.example.lifeos.domain.TaskItem
import com.example.lifeos.domain.Template
import com.example.lifeos.domain.TemplateQuestion
import com.example.lifeos.domain.TemplateSection
import com.example.lifeos.domain.dateKeyFromMillis
import com.example.lifeos.domain.parseNaturalDate
import com.example.lifeos.domain.rankOpenTasks
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class GoalAndQuestionnaireTest {

    @Test
    fun `parseNaturalDate resolves relative and named dates`() {
        val base = LocalDate.of(2026, 6, 15)
        assertEquals("2026-06-15", parseNaturalDate("today", base))
        assertEquals("2026-06-16", parseNaturalDate("tomorrow", base))
        assertEquals("2026-06-22", parseNaturalDate("next week", base))
        assertEquals("2026-07-04", parseNaturalDate("4 July", base))
        assertNull(parseNaturalDate("", base))
    }

    @Test
    fun `rankOpenTasks orders overdue then priority`() {
        val now = 1_780_000_000_000L
        val pastDue = dateKeyFromMillis(now - 3 * 86_400_000L)
        val today = dateKeyFromMillis(now)
        val tasks = listOf(
            TaskItem(id = "low", title = "Low", priority = "low", dueAt = today),
            TaskItem(id = "crit", title = "Crit", priority = "critical", dueAt = today),
            TaskItem(id = "overdue", title = "Overdue", priority = "medium", dueAt = pastDue),
            TaskItem(id = "done", title = "Done", status = "completed", priority = "critical", dueAt = pastDue),
        )
        val ranked = rankOpenTasks(tasks, now)
        assertEquals(listOf("overdue", "crit", "low"), ranked.map { it.id })
    }

    @Test
    fun `questionnaire engine evaluates conditional questions progress and summary`() {
        val template = Template(
            familyId = "f1",
            name = "Career Check",
            description = "Desc",
            category = "Career",
            sections = listOf(TemplateSection("s1", "Basics", 1)),
            questions = listOf(
                TemplateQuestion(id = "q1", section = "s1", order = 1, type = "boolean", label = "Employed?", required = true),
                TemplateQuestion(
                    id = "q2",
                    section = "s1",
                    order = 2,
                    type = "text",
                    label = "Target role?",
                    required = true,
                    conditions = listOf(QuestionCondition("q1", "equals", JsonPrimitive(true))),
                ),
            ),
        )

        val initialProgress = QuestionnaireEngine.progress(template, emptyMap())
        assertEquals(1, initialProgress.total)
        assertEquals(1, initialProgress.missing)

        val answers = mapOf("q1" to JsonPrimitive(true), "q2" to JsonPrimitive("Staff Engineer"))
        val fullProgress = QuestionnaireEngine.progress(template, answers)
        assertEquals(2, fullProgress.total)
        assertEquals(100, fullProgress.percent)
        assertEquals(0, fullProgress.missing)

        val summary = QuestionnaireEngine.summarize(template, answers)
        assertTrue(summary.contains("Employed? Yes"))
        assertTrue(summary.contains("Target role? Staff Engineer"))
    }
}

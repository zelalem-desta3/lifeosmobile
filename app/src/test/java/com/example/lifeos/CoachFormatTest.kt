package com.example.lifeos

import com.example.lifeos.domain.CoachFormat
import com.example.lifeos.domain.CoachSectionKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CoachFormatTest {

    @Test
    fun `parseActionProposals extracts task goal and habit proposals and strips fences`() {
        val raw = """
            NEXT ACTION: Start with 25m deep work.

            LIFEOS DATA:
            You have 2 overdue tasks and 80% habit consistency.

            ## ACTION_JSON
            ```json
            [
              {"type":"CREATE_TASK","title":"Draft project outline","priority":"high","dueDate":"2026-06-01","estimatedMinutes":30},
              {"type":"CREATE_GOAL","title":"Ship v2 app","category":"career","targetDate":"2026-08-01"},
              {"type":"CREATE_HABIT","title":"Morning walk","minimumAction":"Walk 5 minutes","journeyDays":21}
            ]
            ```
        """.trimIndent()

        val (cleaned, proposals) = CoachFormat.parseActionProposals(raw)
        assertFalse(cleaned.contains("CREATE_TASK"))
        assertFalse(cleaned.contains("ACTION_JSON"))
        assertTrue(cleaned.contains("NEXT ACTION"))
        assertEquals(3, proposals.size)
        assertEquals("CREATE_TASK", proposals[0].type)
        assertEquals(30, proposals[0].estimatedMinutes)
        assertEquals("CREATE_GOAL", proposals[1].type)
        assertEquals("Ship v2 app", proposals[1].title)
        assertEquals("CREATE_HABIT", proposals[2].type)
        assertEquals(21, proposals[2].journeyDays)
    }

    @Test
    fun `parseCoachReply extracts sections and clean next action title`() {
        val reply = """
            NEXT ACTION: Complete unit tests for domain layer.
            LIFEOS DATA: Build stability depends on core rules.
            ESTIMATED EFFORT: 25m
            QUESTION: Would you like me to draft focus blocks too?
        """.trimIndent()

        val parsed = CoachFormat.parseCoachReply(reply)
        assertEquals("25m", parsed.effort)
        assertEquals(3, parsed.sections.size)
        assertEquals(CoachSectionKind.NEXT, parsed.sections[0].kind)
        assertEquals("Complete unit tests for domain layer", CoachFormat.nextActionTitle(parsed.sections[0].body))
    }
}

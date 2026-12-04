package com.example.lifeos.domain.integrations

import com.example.lifeos.domain.TaskItem
import com.example.lifeos.domain.dueTimeMillis
import com.example.lifeos.domain.isClosedTask
import com.example.lifeos.domain.parseNaturalDate
import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@Serializable
enum class IntegrationProvider(val label: String, val supportsEmail: Boolean, val supportsCalendar: Boolean) {
    GMAIL("Gmail (Google OAuth 2.0)", true, false),
    GOOGLE_CALENDAR("Google Calendar", false, true),
    MICROSOFT_OUTLOOK("Microsoft Outlook (Graph)", true, true),
    MICROSOFT_CALENDAR("Microsoft Calendar", false, true),
}

@Serializable
data class ConnectedAccountRecord(
    val id: String,
    val provider: IntegrationProvider,
    val email: String,
    val displayName: String = "",
    val scopes: List<String> = emptyList(),
    val status: String = "CONNECTED", // CONNECTED | REVOKED | ERROR
    val syncEnabled: Boolean = true,
    val syncIntervalMinutes: Int = 30,
    val selectedFolders: List<String> = listOf("INBOX"),
    val lastSyncedAt: Long = 0L,
    val lastCursor: String = "",
    val lastError: String = "",
    val createdAt: Long = 0L,
)

@Serializable
data class EmailMessageRecord(
    val id: String,
    val accountId: String,
    val externalMessageId: String,
    val provider: IntegrationProvider,
    val senderName: String = "",
    val senderEmail: String,
    val recipients: String = "",
    val subject: String,
    val snippet: String,
    val bodyPreview: String = "",
    val receivedAt: Long,
    val category: String = "Updates", // Action Required | Meetings | Finance | Updates | Waiting On | Low Priority
    val importanceScore: Int = 40, // 0..100
    val isImportant: Boolean = false,
    val isUnread: Boolean = true,
    val unansweredNeedsReply: Boolean = false,
    val attachmentNames: List<String> = emptyList(),
    val extractedDeadlines: List<String> = emptyList(),
    val extractedMeetingIso: String? = null,
    val extractedMeetingTitle: String? = null,
    val aiSummary: String = "",
    val suggestedTasks: List<String> = emptyList(),
    val suggestedReply: String = "",
    val convertedTaskId: String? = null,
    val convertedEventId: String? = null,
    val archived: Boolean = false,
)

@Serializable
data class EmailDraftRecord(
    val id: String,
    val accountId: String,
    val toEmail: String,
    val subject: String,
    val body: String,
    val replyToMessageId: String? = null,
    val status: String = "DRAFT", // DRAFT | SENT_LOCAL_LOG | SENT_REMOTE
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
)

@Serializable
data class ExternalCalendarEvent(
    val id: String,
    val accountId: String,
    val externalEventId: String,
    val provider: IntegrationProvider,
    val title: String,
    val startMillis: Long,
    val endMillis: Long,
    val dateKey: String,
    val location: String = "",
    val description: String = "",
    val attendees: List<String> = emptyList(),
    val linkedEmailId: String? = null,
)

@Serializable
data class TimeBlockRecord(
    val id: String,
    val title: String,
    val dateKey: String,
    val startHour: Int, // 0..23
    val durationMinutes: Int = 90,
    val linkedTaskId: String? = null,
    val linkedGoalId: String? = null,
    val actualMinutes: Int? = null,
    val isUltradian90m: Boolean = true,
    val completed: Boolean = false,
    val createdAt: Long = 0L,
)

@Serializable
data class IntegrationSyncLog(
    val id: String,
    val accountId: String,
    val provider: IntegrationProvider,
    val fetchedCount: Int,
    val newCount: Int,
    val duplicateSkipped: Int,
    val status: String, // SUCCEEDED | FAILED
    val message: String,
    val createdAt: Long,
)

data class ScheduleConflict(
    val dateKey: String,
    val itemA: String,
    val itemB: String,
    val hourWindow: String,
)

object EmailIntelligenceEngine {

    fun analyzeEmail(
        raw: EmailMessageRecord,
        nowMillis: Long = System.currentTimeMillis(),
    ): EmailMessageRecord {
        val text = "${raw.subject} ${raw.snippet} ${raw.bodyPreview}".trim()
        val lower = text.lowercase()

        var score = 25
        val urgentTerms = listOf("urgent", "asap", "action required", "deadline", "due", "review", "confirm", "approval", "invoice", "offer", "interview", "meeting")
        urgentTerms.forEach { term ->
            if (lower.contains(term)) score += 12
        }
        if (raw.isUnread) score += 10
        if (raw.attachmentNames.isNotEmpty()) score += 8
        val clampedScore = score.coerceIn(0, 100)

        val category = when {
            lower.contains("invoice") || lower.contains("receipt") || lower.contains("payment") || lower.contains("bank") || lower.contains("tax") -> "Finance"
            lower.contains("meeting") || lower.contains("calendar") || lower.contains("invite") || lower.contains("zoom") || lower.contains("call at") -> "Meetings"
            lower.contains("please") || lower.contains("action") || lower.contains("deadline") || lower.contains("confirm") || lower.contains("reply") || lower.contains("?") -> "Action Required"
            lower.contains("newsletter") || lower.contains("digest") || lower.contains("unsubscribe") -> "Low Priority"
            else -> "Updates"
        }

        val deadlines = extractDeadlines(text, nowMillis)
        val meetingTuple = extractMeeting(raw.subject, text, nowMillis)
        val isImportant = clampedScore >= 55 || category == "Action Required" || deadlines.isNotEmpty()
        val needsReply = (category == "Action Required" || lower.contains("?") || lower.contains("let me know") || lower.contains("please confirm")) &&
            !lower.contains("noreply") && !lower.contains("no-reply")

        val suggestedTasks = buildList {
            if (category == "Action Required" || deadlines.isNotEmpty()) {
                val dueHint = deadlines.firstOrNull()?.let { " (by $it)" } ?: ""
                add("Follow up: ${raw.subject.take(70)}$dueHint")
            }
            if (meetingTuple != null) {
                add("Prepare agenda for ${meetingTuple.second}")
            }
            if (category == "Finance") {
                add("Log/verify financial item from ${raw.senderName.ifBlank { raw.senderEmail }}")
            }
        }

        val summary = buildString {
            append("${raw.senderName.ifBlank { raw.senderEmail }} — $category")
            if (deadlines.isNotEmpty()) append(" · Deadline: ${deadlines.first()}")
            if (raw.attachmentNames.isNotEmpty()) append(" · ${raw.attachmentNames.size} attachment(s)")
            append(". ${raw.snippet.take(150)}")
        }

        val suggestedReply = if (needsReply) {
            "Hi ${raw.senderName.substringBefore(" ").ifBlank { "there" }},\n\n" +
                "Thanks for your message regarding \"${raw.subject}\". I have reviewed it and scheduled a follow-up" +
                (deadlines.firstOrNull()?.let { " before $it" } ?: "") +
                ". I will share an update shortly.\n\nBest regards,"
        } else {
            ""
        }

        return raw.copy(
            category = category,
            importanceScore = clampedScore,
            isImportant = isImportant,
            unansweredNeedsReply = needsReply && !raw.archived,
            extractedDeadlines = deadlines,
            extractedMeetingTitle = meetingTuple?.second,
            extractedMeetingIso = meetingTuple?.first,
            aiSummary = summary,
            suggestedTasks = suggestedTasks,
            suggestedReply = suggestedReply,
        )
    }

    fun extractDeadlines(text: String, nowMillis: Long = System.currentTimeMillis()): List<String> {
        val base = Instant.ofEpochMilli(nowMillis).atZone(ZoneId.systemDefault()).toLocalDate()
        val found = mutableListOf<String>()
        Regex("""\b(20\d{2}-\d{2}-\d{2})\b""").findAll(text).forEach { m ->
            parseNaturalDate(m.groupValues[1], base)?.let { found += it }
        }
        val lower = text.lowercase()
        if (lower.contains("today") || lower.contains("eod") || lower.contains("end of day")) {
            found += base.toString()
        }
        if (lower.contains("tomorrow")) {
            found += base.plusDays(1).toString()
        }
        if (lower.contains("next week")) {
            found += base.plusWeeks(1).toString()
        }
        Regex("""\b(\d{1,2}\s+(?:jan|january|feb|february|mar|march|apr|april|may|jun|june|jul|july|aug|august|sep|sept|september|oct|october|nov|november|dec|december)(?:\s+\d{4})?)\b""", RegexOption.IGNORE_CASE)
            .findAll(text)
            .forEach { m ->
                parseNaturalDate(m.groupValues[1], base)?.let { found += it }
            }
        return found.distinct()
    }

    private fun extractMeeting(subject: String, text: String, nowMillis: Long): Pair<String, String>? {
        val lower = text.lowercase()
        val hasMeetingSignal = lower.contains("meeting") || lower.contains("sync") || lower.contains("call") ||
            lower.contains("zoom") || lower.contains("interview") || lower.contains("calendar")
        if (!hasMeetingSignal) return null
        val date = extractDeadlines(text, nowMillis).firstOrNull()
            ?: Instant.ofEpochMilli(nowMillis).atZone(ZoneId.systemDefault()).toLocalDate().plusDays(1).toString()
        val timeMatch = Regex("""\b(\d{1,2})(?::(\d{2}))?\s*(am|pm)?\b""", RegexOption.IGNORE_CASE).find(lower)
        val hour = timeMatch?.let {
            val h = it.groupValues[1].toIntOrNull() ?: 10
            val ampm = it.groupValues[3].lowercase()
            when {
                ampm == "pm" && h < 12 -> h + 12
                ampm == "am" && h == 12 -> 0
                else -> h.coerceIn(0, 23)
            }
        } ?: 10
        val mins = timeMatch?.groupValues?.getOrNull(2)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
        val iso = "${date}T${hour.toString().padStart(2, '0')}:${mins.toString().padStart(2, '0')}:00"
        return iso to subject.ifBlank { "Scheduled Meeting" }
    }

    fun detectScheduleConflicts(
        dateKey: String,
        tasks: List<TaskItem>,
        blocks: List<TimeBlockRecord>,
        externalEvents: List<ExternalCalendarEvent>,
    ): List<ScheduleConflict> {
        data class WindowEntry(val title: String, val startMin: Int, val endMin: Int)

        val entries = mutableListOf<WindowEntry>()
        tasks.filter { !isClosedTask(it) && it.dueAt?.take(10) == dateKey && it.scheduledStartHour != null }
            .forEach { t ->
                val s = t.scheduledStartHour!! * 60
                val dur = (t.estimatedMinutes ?: 30).coerceIn(15, 360)
                entries += WindowEntry("Task: ${t.title}", s, s + dur)
            }
        blocks.filter { it.dateKey == dateKey }
            .forEach { b ->
                val s = b.startHour.coerceIn(0, 23) * 60
                val dur = b.durationMinutes.coerceIn(15, 360)
                entries += WindowEntry("Focus Block: ${b.title}", s, s + dur)
            }
        externalEvents.filter { it.dateKey == dateKey }
            .forEach { ev ->
                val sZ = Instant.ofEpochMilli(ev.startMillis).atZone(ZoneId.systemDefault())
                val eZ = Instant.ofEpochMilli(ev.endMillis).atZone(ZoneId.systemDefault())
                val s = sZ.hour * 60 + sZ.minute
                val e = maxOf(s + 15, eZ.hour * 60 + eZ.minute)
                entries += WindowEntry("Event: ${ev.title}", s, e)
            }

        val sorted = entries.sortedBy { it.startMin }
        val conflicts = mutableListOf<ScheduleConflict>()
        for (i in 0 until sorted.size) {
            for (j in (i + 1) until sorted.size) {
                val a = sorted[i]
                val b = sorted[j]
                if (b.startMin < a.endMin) {
                    val hStr = "${(b.startMin / 60).toString().padStart(2, '0')}:${(b.startMin % 60).toString().padStart(2, '0')}"
                    conflicts += ScheduleConflict(dateKey, a.title, b.title, hStr)
                }
            }
        }
        return conflicts
    }
}

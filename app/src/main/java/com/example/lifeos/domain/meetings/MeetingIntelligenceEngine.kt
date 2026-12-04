package com.example.lifeos.domain.meetings

import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.UUID

@Serializable
data class MeetingPrepItem(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val done: Boolean = false,
)

@Serializable
data class MeetingActionItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val owner: String = "Me",
    val dueDate: String = "",
    val convertedTaskId: String? = null,
)

@Serializable
data class MeetingRecord(
    val id: String,
    val title: String,
    val dateKey: String,
    val startTimeLabel: String = "09:00",
    val timeZoneId: String = ZoneId.systemDefault().id,
    val attendees: List<String> = emptyList(),
    val agendaItems: List<String> = emptyList(),
    val prepChecklist: List<MeetingPrepItem> = emptyList(),
    val notes: String = "",
    val transcript: String = "",
    val transcriptConsentGranted: Boolean = false,
    val decisions: List<String> = emptyList(),
    val actionItems: List<MeetingActionItem> = emptyList(),
    val linkedGoalId: String? = null,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
)

data class MeetingExtractionResult(
    val decisions: List<String>,
    val actionItems: List<MeetingActionItem>,
)

object MeetingIntelligenceEngine {

    val supportedTimeZones: List<String> = listOf(
        ZoneId.systemDefault().id,
        "UTC",
        "America/New_York",
        "Europe/London",
        "Africa/Addis_Ababa",
        "Asia/Tokyo",
    ).distinct()

    fun formatInstantInZone(millis: Long, zoneIdStr: String): String {
        val zone = runCatching { ZoneId.of(zoneIdStr) }.getOrElse { ZoneId.systemDefault() }
        val dt = Instant.ofEpochMilli(millis).atZone(zone)
        return "${dt.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))} (${zone.id.substringAfterLast('/')})"
    }

    fun extractActionItemsAndDecisions(
        notesAndTranscript: String,
        defaultDueDate: String,
    ): MeetingExtractionResult {
        val lines = notesAndTranscript.lines().map { it.trim() }.filter { it.isNotBlank() }
        val decisions = mutableListOf<String>()
        val actions = mutableListOf<MeetingActionItem>()

        val actionRegex = Regex("""^(?:action|todo|task|next\s*step|follow[\s-]*up|\[ \])\s*[:\-]?\s*(.+)$""", RegexOption.IGNORE_CASE)
        val decisionRegex = Regex("""^(?:decision|decided|agreed|approved|resolved)\s*[:\-]?\s*(.+)$""", RegexOption.IGNORE_CASE)
        val dateRegex = Regex("""\b(20\d{2}-\d{2}-\d{2})\b""")

        lines.forEach { raw ->
            val clean = raw.trimStart('-', '*', '•', ' ')
            decisionRegex.find(clean)?.let { m ->
                decisions += m.groupValues[1].trim()
                return@forEach
            }
            actionRegex.find(clean)?.let { m ->
                val text = m.groupValues[1].trim()
                val due = dateRegex.find(text)?.groupValues?.get(1) ?: defaultDueDate
                actions += MeetingActionItem(title = text, dueDate = due)
                return@forEach
            }
            if (clean.contains(" will ", ignoreCase = true) || clean.contains("send ", ignoreCase = true) || clean.contains("prepare ", ignoreCase = true)) {
                val due = dateRegex.find(clean)?.groupValues?.get(1) ?: defaultDueDate
                actions += MeetingActionItem(title = clean.take(120), dueDate = due)
            }
        }
        return MeetingExtractionResult(
            decisions = decisions.distinct(),
            actionItems = actions.distinctBy { it.title.lowercase() },
        )
    }

    fun defaultPrepChecklist(title: String): List<MeetingPrepItem> = listOf(
        MeetingPrepItem(text = "Confirm agenda & objective for $title"),
        MeetingPrepItem(text = "Review open tasks or notes from prior session"),
        MeetingPrepItem(text = "Prepare key questions & decision criteria"),
    )
}

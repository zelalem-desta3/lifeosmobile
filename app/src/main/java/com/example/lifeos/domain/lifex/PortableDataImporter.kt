package com.example.lifeos.domain.lifex

import com.example.lifeos.domain.FeatureRecord
import com.example.lifeos.domain.TaskItem
import com.example.lifeos.domain.todayDateKey
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.util.UUID

@Serializable
data class PortableImportJsonRoot(
    val tasks: List<PortableTaskDto> = emptyList(),
    val notes: List<PortableNoteDto> = emptyList(),
)

@Serializable
data class PortableTaskDto(
    val title: String,
    val priority: String = "medium",
    val dueAt: String? = null,
    val estimatedMinutes: Int? = null,
)

@Serializable
data class PortableNoteDto(
    val title: String,
    val body: String = "",
    val tags: String = "",
)

data class PortableImportBundle(
    val formatDetected: String, // ICS | MARKDOWN | JSON
    val tasksToCreate: List<TaskItem>,
    val notesToCreate: List<FeatureRecord>,
    val summary: String,
)

/**
 * 100% offline, permission-free Portable Data Importer supporting:
 * - iCalendar (.ics) VEVENTs -> Planner tasks
 * - Markdown (.md) notes & `- [ ]` checkboxes -> Second Brain notes + Planner tasks
 * - Structured JSON (.json) -> tasks & Second Brain notes
 */
object PortableDataImporter {
    private val json = Json { ignoreUnknownKeys = true }

    fun parse(rawContent: String, fileNameHint: String = ""): Result<PortableImportBundle> {
        val raw = rawContent.trim()
        if (raw.isEmpty()) return Result.failure(IllegalArgumentException("Imported file is empty."))

        val lowerHint = fileNameHint.lowercase()
        return when {
            lowerHint.endsWith(".ics") || raw.contains("BEGIN:VCALENDAR", ignoreCase = true) || raw.contains("BEGIN:VEVENT", ignoreCase = true) -> {
                if (!raw.contains("BEGIN:VCALENDAR", ignoreCase = true) && !raw.contains("BEGIN:VEVENT", ignoreCase = true)) {
                    Result.failure(IllegalArgumentException("Invalid iCalendar (.ics) file: missing BEGIN:VCALENDAR or BEGIN:VEVENT."))
                } else {
                    val bundle = parseIcs(raw)
                    if (bundle.tasksToCreate.isEmpty()) {
                        Result.failure(IllegalArgumentException("iCalendar (.ics) file contains no valid VEVENT summary entries."))
                    } else {
                        Result.success(bundle)
                    }
                }
            }
            lowerHint.endsWith(".json") || raw.startsWith("{") ->
                parseJson(raw)
            else ->
                Result.success(parseMarkdown(raw, fileNameHint))
        }
    }

    fun parseIcs(raw: String): PortableImportBundle {
        val unfolded = raw.replace(Regex("\\r\\n[ \\t]|\\n[ \\t]"), "")
        val blocks = unfolded.split("BEGIN:VEVENT").drop(1)
        val tasks = mutableListOf<TaskItem>()
        blocks.forEach { block ->
            val end = block.substringBefore("END:VEVENT")
            var summary = ""
            var dueDate: String? = null
            var description = ""
            end.lines().forEach { line ->
                val clean = line.trim()
                when {
                    clean.startsWith("SUMMARY", ignoreCase = true) -> {
                        summary = clean.substringAfter(':', "").trim()
                    }
                    clean.startsWith("DTSTART", ignoreCase = true) -> {
                        val v = clean.substringAfter(':', "").trim()
                        if (v.length >= 8 && v.take(8).all { it.isDigit() }) {
                            dueDate = "${v.substring(0, 4)}-${v.substring(4, 6)}-${v.substring(6, 8)}"
                        }
                    }
                    clean.startsWith("DESCRIPTION", ignoreCase = true) -> {
                        description = clean.substringAfter(':', "").trim()
                    }
                }
            }
            if (summary.isNotBlank()) {
                val title = if (description.isNotBlank()) "$summary (${description.take(40)})" else summary
                tasks += TaskItem(
                    id = UUID.randomUUID().toString(),
                    title = title.take(180),
                    priority = "medium",
                    dueAt = dueDate ?: todayDateKey(),
                    estimatedMinutes = 30,
                )
            }
        }
        return PortableImportBundle(
            formatDetected = "ICS",
            tasksToCreate = tasks,
            notesToCreate = emptyList(),
            summary = "Parsed ${tasks.size} calendar event(s) from .ics into Planner tasks.",
        )
    }

    fun parseMarkdown(raw: String, fileNameHint: String): PortableImportBundle {
        val lines = raw.lines()
        val heading = lines.firstOrNull { it.trim().startsWith("#") }
            ?.trim()?.trimStart('#', ' ')
            ?.takeIf { it.isNotBlank() }
            ?: fileNameHint.substringBeforeLast('.').ifBlank { "Imported Markdown Note" }

        val tasks = mutableListOf<TaskItem>()
        val bodyLines = mutableListOf<String>()
        lines.forEach { line ->
            val tr = line.trim()
            if (tr.startsWith("- [ ] ") || tr.startsWith("* [ ] ")) {
                val taskTitle = tr.drop(6).trim()
                if (taskTitle.isNotBlank()) {
                    tasks += TaskItem(
                        id = UUID.randomUUID().toString(),
                        title = taskTitle.take(180),
                        priority = "medium",
                        dueAt = todayDateKey(),
                        estimatedMinutes = 25,
                    )
                }
            } else {
                bodyLines += line
            }
        }

        val note = FeatureRecord(
            id = UUID.randomUUID().toString(),
            fields = mapOf(
                "title" to heading.take(160),
                "tags" to "imported, markdown",
                "summary" to bodyLines.joinToString("\n").trim().take(240),
                "body" to raw.take(4000),
            ),
            status = "Captured",
        )
        return PortableImportBundle(
            formatDetected = "MARKDOWN",
            tasksToCreate = tasks,
            notesToCreate = listOf(note),
            summary = "Imported 1 Second Brain note and ${tasks.size} checklist task(s) from Markdown.",
        )
    }

    private fun parseJson(raw: String): Result<PortableImportBundle> {
        val parsed = runCatching { json.decodeFromString<PortableImportJsonRoot>(raw) }
            .getOrElse { return Result.failure(IllegalArgumentException("Invalid portable JSON import format: ${it.message}")) }
        val tasks = parsed.tasks.filter { it.title.isNotBlank() }.map {
            TaskItem(
                id = UUID.randomUUID().toString(),
                title = it.title.trim().take(180),
                priority = it.priority.lowercase().takeIf { p -> p in setOf("low", "medium", "high", "critical") } ?: "medium",
                dueAt = it.dueAt ?: todayDateKey(),
                estimatedMinutes = it.estimatedMinutes,
            )
        }
        val notes = parsed.notes.filter { it.title.isNotBlank() }.map {
            FeatureRecord(
                id = UUID.randomUUID().toString(),
                fields = mapOf(
                    "title" to it.title.trim(),
                    "tags" to it.tags.ifBlank { "imported" },
                    "summary" to it.body.take(240),
                    "body" to it.body,
                ),
                status = "Captured",
            )
        }
        return Result.success(
            PortableImportBundle(
                formatDetected = "JSON",
                tasksToCreate = tasks,
                notesToCreate = notes,
                summary = "Imported ${tasks.size} task(s) and ${notes.size} note(s) from JSON.",
            ),
        )
    }
}

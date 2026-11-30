package com.example.lifeos.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val PRIORITY_RANK = mapOf("critical" to 0, "high" to 1, "medium" to 2, "low" to 3)
private val CLOSED_TASK_STATUS = setOf("completed", "skipped", "cancelled")
private val CLOSED_GOAL_STATUS = setOf("completed", "archived", "cancelled", "paused")

fun isClosedTask(task: TaskItem): Boolean = task.status in CLOSED_TASK_STATUS

fun todayDateKey(nowMillis: Long = System.currentTimeMillis()): String =
    Instant.ofEpochMilli(nowMillis).atZone(ZoneId.systemDefault()).toLocalDate().format(DateTimeFormatter.ISO_LOCAL_DATE)

fun dateKeyFromMillis(millis: Long): String = todayDateKey(millis)

fun startOfDayMillis(nowMillis: Long = System.currentTimeMillis()): Long =
    Instant.ofEpochMilli(nowMillis).atZone(ZoneId.systemDefault()).toLocalDate()
        .atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

fun dueTimeMillis(value: String): Long? {
    val plainDate = Regex("^(\\d{4})-(\\d{2})-(\\d{2})$").matchEntire(value.trim())
    if (plainDate != null) {
        return runCatching {
            LocalDate.of(
                plainDate.groupValues[1].toInt(),
                plainDate.groupValues[2].toInt(),
                plainDate.groupValues[3].toInt(),
            ).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        }.getOrNull()
    }
    return runCatching { Instant.parse(value.trim()).toEpochMilli() }.getOrNull()
}

fun isOverdue(task: TaskItem, nowMillis: Long = System.currentTimeMillis()): Boolean {
    if (isClosedTask(task)) return false
    val due = task.dueAt?.takeIf { it.isNotBlank() } ?: return false
    val dueMs = dueTimeMillis(due) ?: return false
    return dueMs < startOfDayMillis(nowMillis)
}

fun rankOpenTasks(tasks: List<TaskItem>, nowMillis: Long = System.currentTimeMillis()): List<TaskItem> {
    return tasks.filter { !isClosedTask(it) }.sortedWith { a, b ->
        val ao = if (isOverdue(a, nowMillis)) 0 else 1
        val bo = if (isOverdue(b, nowMillis)) 0 else 1
        if (ao != bo) return@sortedWith ao - bo
        val pa = PRIORITY_RANK[a.priority] ?: 9
        val pb = PRIORITY_RANK[b.priority] ?: 9
        if (pa != pb) return@sortedWith pa - pb
        val da = a.dueAt?.let { dueTimeMillis(it) } ?: Long.MAX_VALUE
        val db = b.dueAt?.let { dueTimeMillis(it) } ?: Long.MAX_VALUE
        da.compareTo(db)
    }
}

fun nextBestAction(tasks: List<TaskItem>, nowMillis: Long = System.currentTimeMillis()): TaskItem? =
    rankOpenTasks(tasks, nowMillis).firstOrNull()

fun checkinStreak(checkins: List<Checkin>, nowMillis: Long = System.currentTimeMillis()): Int {
    val keys = checkins.map { it.dateKey }.toSet()
    var cursor = Instant.ofEpochMilli(nowMillis).atZone(ZoneId.systemDefault()).toLocalDate()
    if (cursor.toString() !in keys) {
        cursor = cursor.minusDays(1)
    }
    var streak = 0
    while (cursor.toString() in keys) {
        streak += 1
        cursor = cursor.minusDays(1)
    }
    return streak
}

fun outcomePercent(goal: Goal): Double? {
    val o = goal.outcome ?: return null
    val target = o.targetValue ?: return null
    val current = o.currentValue ?: return null
    if (target == 0.0) return null
    return ((current / target) * 100.0).coerceIn(0.0, 100.0)
}

data class DiagnosisFinding(val code: String, val detail: String)
data class GoalDiagnosis(val healthy: Boolean, val findings: List<DiagnosisFinding>)

fun diagnoseGoal(
    goal: Goal,
    tasks: List<TaskItem>,
    checkins: List<Checkin>,
    nowMillis: Long = System.currentTimeMillis(),
): GoalDiagnosis {
    if (goal.status in CLOSED_GOAL_STATUS) return GoalDiagnosis(true, emptyList())
    val findings = mutableListOf<DiagnosisFinding>()
    val overdue = tasks.filter { isOverdue(it, nowMillis) }
    if (overdue.isNotEmpty()) {
        val plural = if (overdue.size == 1) " is" else "s are"
        findings.add(DiagnosisFinding("OVERDUE_TASKS", "${overdue.size} task$plural past due."))
    }
    val open = tasks.filter { !isClosedTask(it) }
    if (open.isNotEmpty()) {
        val last = checkins.map { it.dateKey }.sorted().lastOrNull()
        val days = last?.let {
            val lastMs = dueTimeMillis(it) ?: return@let null
            ((startOfDayMillis(nowMillis) - lastMs) / 86_400_000L).toInt()
        }
        if (days == null || days >= 5) {
            findings.add(
                DiagnosisFinding(
                    "NO_RECENT_CHECKIN",
                    if (days == null) "You have not checked in on this goal yet." else "No check-in for $days days.",
                ),
            )
        }
    }
    goal.targetDate?.takeIf { it.isNotBlank() }?.let { target ->
        dueTimeMillis(target)?.let { targetMs ->
            val left = kotlin.math.ceil((targetMs - nowMillis) / 86_400_000.0).toInt()
            val done = tasks.count { it.status == "completed" }
            if (left < 0) {
                val ago = -left
                findings.add(DiagnosisFinding("DEADLINE_PASSED", "The target date passed $ago day${if (ago == 1) "" else "s"} ago."))
            } else if (left <= 7 && tasks.isNotEmpty() && done.toDouble() / tasks.size < 0.5) {
                findings.add(DiagnosisFinding("DEADLINE_AT_RISK", "$left day${if (left == 1) "" else "s"} left and under half of the tasks are done."))
            }
        }
    }
    return GoalDiagnosis(findings.isEmpty(), findings)
}

data class RescheduleChange(
    val taskId: String,
    val title: String,
    val beforeDueAt: String,
    val afterDueAt: String,
)

fun previewReschedule(
    tasks: List<TaskItem>,
    nowMillis: Long = System.currentTimeMillis(),
    perDay: Int = 3,
): List<RescheduleChange> {
    val overdue = rankOpenTasks(tasks.filter { isOverdue(it, nowMillis) }, nowMillis)
    val baseDate = Instant.ofEpochMilli(nowMillis).atZone(ZoneId.systemDefault()).toLocalDate()
    return overdue.mapIndexed { idx, task ->
        val nextDay = baseDate.plusDays(1L + (idx / perDay))
        val targetIso = nextDay.atTime(17, 0).atZone(ZoneId.systemDefault()).toInstant().toString()
        RescheduleChange(
            taskId = task.id,
            title = task.title,
            beforeDueAt = task.dueAt ?: "",
            afterDueAt = targetIso,
        )
    }
}

fun isValidGoalDate(value: String): Boolean {
    if (value.isBlank()) return true
    val m = Regex("^(\\d{4})-(\\d{2})-(\\d{2})$").matchEntire(value.trim()) ?: return false
    return runCatching {
        LocalDate.of(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt())
        true
    }.getOrDefault(false)
}

fun validateGoalEdit(
    title: String,
    description: String,
    motivation: String,
    targetDate: String,
    currentValue: String,
    targetValue: String,
): String? {
    if (title.trim().length < 3) return "Enter a title with at least 3 characters."
    if (title.trim().length > 200) return "The title cannot exceed 200 characters."
    if (description.trim().length > 5000 || motivation.trim().length > 2000) return "Description or motivation is too long."
    if (!isValidGoalDate(targetDate)) return "Choose a valid target date."
    val curTrim = currentValue.trim()
    val tarTrim = targetValue.trim()
    val curNum = if (curTrim.isNotEmpty()) curTrim.toDoubleOrNull() ?: return "Current and target measurements must be valid numbers." else null
    val tarNum = if (tarTrim.isNotEmpty()) tarTrim.toDoubleOrNull() ?: return "Current and target measurements must be valid numbers." else null
    if (curNum != null && tarNum != null && tarNum < curNum) {
        return "The target cannot be lower than the current measurement. Adjust it if this is intentional."
    }
    return null
}

private val MONTH_MAP = mapOf(
    "january" to 1, "jan" to 1, "february" to 2, "feb" to 2, "march" to 3, "mar" to 3,
    "april" to 4, "apr" to 4, "may" to 5, "june" to 6, "jun" to 6, "july" to 7, "jul" to 7,
    "august" to 8, "aug" to 8, "september" to 9, "sep" to 9, "sept" to 9, "october" to 10, "oct" to 10,
    "november" to 11, "nov" to 11, "december" to 12, "dec" to 12,
)

fun parseNaturalDate(input: String, baseDate: LocalDate = LocalDate.now()): String? {
    val value = input.trim().lowercase(Locale.US).replace(",", " ").replace(Regex("\\s+"), " ")
    if (value.isEmpty()) return null
    return when (value) {
        "today", "tonight" -> baseDate.toString()
        "tomorrow" -> baseDate.plusDays(1).toString()
        "yesterday" -> baseDate.minusDays(1).toString()
        "next week" -> baseDate.plusWeeks(1).toString()
        "next month" -> baseDate.plusMonths(1).toString()
        "next year" -> baseDate.plusYears(1).toString()
        else -> {
            val iso = Regex("^(\\d{4})-(\\d{1,2})-(\\d{1,2})$").matchEntire(value)
            if (iso != null) {
                return runCatching {
                    LocalDate.of(iso.groupValues[1].toInt(), iso.groupValues[2].toInt(), iso.groupValues[3].toInt()).toString()
                }.getOrNull()
            }
            val named = Regex("^(\\d{1,2})[ -]([a-z]+)(?:[ -](\\d{4}))?$").matchEntire(value) ?: return null
            val day = named.groupValues[1].toInt()
            val month = MONTH_MAP[named.groupValues[2]] ?: return null
            val explicitYear = named.groupValues[3].toIntOrNull()
            var year = explicitYear ?: baseDate.year
            var date = runCatching { LocalDate.of(year, month, day) }.getOrNull() ?: return null
            if (explicitYear == null && date.isBefore(baseDate)) {
                year += 1
                date = runCatching { LocalDate.of(year, month, day) }.getOrNull() ?: return null
            }
            date.toString()
        }
    }
}

package com.example.lifeos.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

const val FIVE_SECOND_START_COUNTDOWN_SECONDS = 5
const val FIVE_MINUTE_ACTION_SECONDS = 5 * 60

data class HabitJourneyProgress(
    val day: Int,
    val elapsedDays: Int,
    val journeyDays: Int,
    val percent: Int,
    val complete: Boolean,
)

fun habitJourneyDay(startedAt: String?, nowDate: LocalDate = LocalDate.now()): Int {
    if (startedAt.isNullOrBlank()) return 1
    val startDate = runCatching {
        if (startedAt.length == 10) LocalDate.parse(startedAt)
        else Instant.parse(startedAt).atZone(ZoneId.systemDefault()).toLocalDate()
    }.getOrNull() ?: return 1
    val diff = nowDate.toEpochDay() - startDate.toEpochDay()
    return max(1, diff.toInt() + 1)
}

fun habitJourneyProgress(startedAt: String?, journeyDays: Int = 21, nowDate: LocalDate = LocalDate.now()): HabitJourneyProgress {
    val safeJourney = if (journeyDays in listOf(21, 42, 63)) journeyDays else 21
    val elapsed = habitJourneyDay(startedAt, nowDate)
    val clamped = min(elapsed, safeJourney)
    val pct = min(100, ((clamped.toDouble() / safeJourney) * 100.0).roundToInt())
    return HabitJourneyProgress(clamped, elapsed, safeJourney, pct, elapsed >= safeJourney)
}

fun isValidHabitTitle(value: String): Boolean {
    val trimmed = value.trim()
    return trimmed.length in 2..120
}

fun resolveHabitEntryValue(method: String, rawValue: String, fiveMinuteAction: Boolean = false): Double? {
    if (method == "checkbox") return 1.0
    if (method == "minutes" && fiveMinuteAction) return 5.0
    val num = rawValue.trim().toDoubleOrNull() ?: return null
    return if (num.isFinite() && num > 0.0) num else null
}

// ---- Future Simulator math ----

fun calculateFutureValue(current: Double, monthly: Double, annualPercent: Double, years: Int): Double {
    val months = years * 12
    val rate = annualPercent / 100.0 / 12.0
    if (rate == 0.0) return current + monthly * months
    val growth = (1.0 + rate).pow(months)
    return current * growth + monthly * ((growth - 1.0) / rate)
}

fun validateScenario(current: Double, monthly: Double, annualPercent: Double, years: Int): String? {
    if (!current.isFinite() || !monthly.isFinite() || !annualPercent.isFinite()) return "All scenario values must be valid numbers."
    if (current < 0.0 || monthly < 0.0) return "Savings and monthly contributions cannot be negative."
    if (annualPercent < 0.0 || annualPercent > 30.0) return "Annual return assumption must be between 0% and 30%."
    if (years !in 1..50) return "Time horizon must be a whole number from 1 to 50 years."
    return null
}

// ---- CSV Export with RFC 4180 + spreadsheet formula guard ----

fun csvCell(value: Any?): String {
    if (value == null) return ""
    var str = value.toString()
    if (value !is Number && Regex("^[=+\\-@\\t\\r]").containsMatchIn(str)) {
        str = "'$str"
    }
    return if (Regex("[\",\\r\\n]").containsMatchIn(str)) {
        "\"${str.replace("\"", "\"\"")}\""
    } else {
        str
    }
}

private fun csvRow(cells: List<Any?>): String = cells.joinToString(",") { csvCell(it) }

fun buildProgressCsv(
    goals: List<Goal>,
    tasks: List<TaskItem>,
    evidence: List<Evidence>,
    habits: List<Habit>,
    habitLogs: List<HabitLog>,
): String {
    val goalTitle = goals.associate { it.id to it.title }
    val habitTitle = habits.associate { it.id to it.title }
    val rows = mutableListOf(csvRow(listOf("type", "title", "goal", "status_or_value", "date")))
    goals.forEach { g ->
        rows.add(csvRow(listOf("goal", g.title, "", g.status, g.targetDate ?: "")))
    }
    tasks.forEach { t ->
        val dateStr = if (t.completedAt != null) dateKeyFromMillis(t.completedAt) else (t.dueAt ?: "")
        rows.add(csvRow(listOf("task", t.title, goalTitle[t.goalId] ?: "", t.status, dateStr)))
    }
    evidence.forEach { e ->
        rows.add(csvRow(listOf("evidence", "", goalTitle[e.goalId] ?: "", e.value ?: (e.note ?: ""), dateKeyFromMillis(e.createdAt))))
    }
    habitLogs.forEach { l ->
        rows.add(csvRow(listOf("habit_checkin", habitTitle[l.habitId] ?: "", "", l.value ?: "done", l.dateKey)))
    }
    return rows.joinToString("\r\n") + "\r\n"
}

// ---- Reading statistics for Books ----

fun wordsOfChapters(chapters: List<Chapter>): Int =
    chapters.sumOf { ch -> ch.body.sumOf { p -> p.trim().split(Regex("\\s+")).count { it.isNotEmpty() } } }

fun condensedPercent(book: Book): Double? {
    val full = book.fullWords ?: return null
    if (full <= 0) return null
    return floor(((wordsOfChapters(book.chapters).toDouble() / full) * 1000.0) + 0.5) / 10.0
}

fun readMinutesOf(chapters: List<Chapter>): Int = max(1, (wordsOfChapters(chapters).toDouble() / 220.0).roundToInt())

// ---- Advanced Habit Recurrence, Delay, Early & Missed-Day Recovery ----

fun isHabitDelayed(habit: Habit, todayKey: String = todayDateKey()): Boolean {
    val until = habit.pausedUntilDate?.take(10) ?: return false
    return until > todayKey
}

fun isHabitDueOnDate(habit: Habit, date: LocalDate = LocalDate.now()): Boolean {
    if (!habit.active) return false
    if (isHabitDelayed(habit, date.toString())) return false
    return when (habit.cadence.lowercase()) {
        "weekly" -> {
            val anchorDow = habit.startedAt?.take(10)
                ?.let { runCatching { LocalDate.parse(it).dayOfWeek.value }.getOrNull() }
                ?: 1
            date.dayOfWeek.value == anchorDow
        }
        "custom" -> {
            if (habit.recurrenceDays.isNotEmpty()) {
                date.dayOfWeek.value in habit.recurrenceDays
            } else {
                val interval = habit.intervalDays.coerceIn(1, 30)
                val start = habit.startedAt?.take(10)
                    ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                    ?: date
                val diff = date.toEpochDay() - start.toEpochDay()
                diff >= 0 && (diff % interval) == 0L
            }
        }
        else -> true
    }
}

fun missedDatesForHabit(
    habit: Habit,
    logs: List<HabitLog>,
    lookbackDays: Int = 7,
    today: LocalDate = LocalDate.now(),
): List<String> {
    val loggedDays = logs.filter { it.habitId == habit.id }.map { it.dateKey }.toSet()
    val startEpoch = habit.startedAt?.take(10)?.let { runCatching { LocalDate.parse(it).toEpochDay() }.getOrNull() }
    return (1..lookbackDays).mapNotNull { offset ->
        val d = today.minusDays(offset.toLong())
        if (startEpoch != null && d.toEpochDay() < startEpoch) return@mapNotNull null
        val key = d.toString()
        if (key !in loggedDays && isHabitDueOnDate(habit, d)) key else null
    }
}

fun habitConsistencyPercent(
    habit: Habit,
    logs: List<HabitLog>,
    lookbackDays: Int = 14,
    today: LocalDate = LocalDate.now(),
): Int {
    val loggedDays = logs.filter { it.habitId == habit.id }.map { it.dateKey }.toSet()
    var due = 0
    var completed = 0
    for (offset in 0 until lookbackDays) {
        val d = today.minusDays(offset.toLong())
        if (isHabitDueOnDate(habit, d)) {
            due++
            if (d.toString() in loggedDays) completed++
        }
    }
    return if (due == 0) {
        if (loggedDays.isNotEmpty()) 100 else 0
    } else {
        ((completed.toDouble() / due) * 100.0).roundToInt().coerceIn(0, 100)
    }
}

data class HabitDiagnosticItem(
    val habitId: String,
    val title: String,
    val consistencyPct: Int,
    val status: String, // strong | fragile | stalled | dependency_blocked
    val recommendation: String,
)

fun diagnoseHabits(
    habits: List<Habit>,
    logs: List<HabitLog>,
    nowMillis: Long = System.currentTimeMillis(),
): List<HabitDiagnosticItem> {
    val today = Instant.ofEpochMilli(nowMillis).atZone(ZoneId.systemDefault()).toLocalDate()
    val todayKey = today.toString()
    val doneToday = logs.filter { it.dateKey == todayKey }.map { it.habitId }.toSet()
    val byId = habits.associateBy { it.id }
    return habits.filter { it.active }.map { h ->
        val pct = habitConsistencyPercent(h, logs, 14, today)
        val anchor = h.dependsOnHabitId?.let { byId[it] }
        val anchorPending = anchor != null && anchor.id !in doneToday && h.id !in doneToday
        val missed = missedDatesForHabit(h, logs, 3, today)
        when {
            anchorPending -> HabitDiagnosticItem(
                h.id, h.title, pct, "dependency_blocked",
                "Anchored after \"${anchor?.title}\". Complete the anchor habit first to trigger this ritual.",
            )
            pct < 40 || missed.size >= 2 -> HabitDiagnosticItem(
                h.id, h.title, pct, "stalled",
                "Drop to the 2-minute floor (${h.minimumAction ?: "tiny step"}) or pause with Plan Delay while recovering.",
            )
            pct < 75 -> HabitDiagnosticItem(
                h.id, h.title, pct, "fragile",
                "Consistency is $pct%. Pin a ${h.preferredWindow} window and use 5-second Start on busy days.",
            )
            else -> HabitDiagnosticItem(
                h.id, h.title, pct, "strong",
                "Locked in at $pct% consistency over the last 14 days.",
            )
        }
    }
}

fun detectHabitTimingStatus(
    scheduledTime: String?,
    nowTime: java.time.LocalTime = java.time.LocalTime.now(),
    markEarlyExplicitly: Boolean = false,
): String {
    if (markEarlyExplicitly) return "early"
    if (scheduledTime.isNullOrBlank()) return "on_time"
    val parsed = runCatching { java.time.LocalTime.parse(scheduledTime.trim()) }.getOrNull() ?: return "on_time"
    return if (nowTime.isBefore(parsed.minusMinutes(15))) "early" else "on_time"
}

data class DailyVictorySummary(
    val tasksDoneToday: Int,
    val habitsDoneToday: Int,
    val activeHabitsDueToday: Int,
    val earlyHabitWins: Int,
    val focusMinutesToday: Int,
    val scorePercent: Int,
    val gradeLabel: String,
)

fun computeDailyVictoryScore(
    tasksDoneToday: Int,
    habitsDoneToday: Int,
    activeHabitsDueToday: Int,
    earlyHabitWins: Int,
    focusMinutesToday: Int,
): DailyVictorySummary {
    val taskPts = min(40, tasksDoneToday * 15)
    val habitPts = if (activeHabitsDueToday > 0) {
        min(40, ((habitsDoneToday.toDouble() / activeHabitsDueToday) * 40.0).roundToInt())
    } else if (habitsDoneToday > 0) 40 else 15
    val focusPts = min(20, (focusMinutesToday / 25) * 10 + if (focusMinutesToday in 1..24) 6 else 0)
    val earlyBonus = min(10, earlyHabitWins * 5)
    val score = min(100, taskPts + habitPts + focusPts + earlyBonus)
    val grade = when {
        score >= 85 -> "Legend Day"
        score >= 65 -> "Strong Win"
        score >= 40 -> "Solid Progress"
        score > 0 -> "Momentum Started"
        else -> "Fresh Slate"
    }
    return DailyVictorySummary(
        tasksDoneToday = tasksDoneToday,
        habitsDoneToday = habitsDoneToday,
        activeHabitsDueToday = activeHabitsDueToday,
        earlyHabitWins = earlyHabitWins,
        focusMinutesToday = focusMinutesToday,
        scorePercent = score,
        gradeLabel = grade,
    )
}

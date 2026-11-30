package com.example.lifeos.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private const val DAY_MS = 86_400_000L
private const val AHEAD_BEHIND_POINTS = 10

val WEEKDAY_NAMES = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

private fun clamp01(v: Double): Double = min(1.0, max(0.0, v))

private fun dayNumber(key: String): Long = runCatching { LocalDate.parse(key).toEpochDay() }.getOrDefault(0L)

private fun keyFromDayNumber(n: Long): String = LocalDate.ofEpochDay(n).toString()

private fun weekdayOfKey(key: String): Int {
    val dow = runCatching { LocalDate.parse(key).dayOfWeek.value }.getOrDefault(1) // Mon=1..Sun=7
    return dow - 1
}

data class ChartPoint(val t: Long, val v: Double)

enum class PaceStatus { AHEAD, ON_TRACK, BEHIND, DONE, NO_DATA }

data class BurnUp(
    val mode: String, // outcome | tasks | none
    val start: Long,
    val end: Long?,
    val planned: List<ChartPoint>,
    val actual: List<ChartPoint>,
    val expectedNow: Double,
    val actualNow: Double,
    val deltaPct: Int,
    val status: PaceStatus,
    val label: String,
    val reason: String? = null,
    val unit: String? = null,
    val baseline: Double? = null,
    val target: Double? = null,
    val current: Double? = null,
)

fun goalBurnUp(goal: Goal, evidence: List<Evidence>, tasks: List<TaskItem>, nowMillis: Long): BurnUp {
    val start = if (goal.createdAt > 0L) goal.createdAt else nowMillis
    val end = goal.targetDate?.takeIf { it.isNotBlank() }?.let { dueTimeMillis(it) }
    val planned = if (end != null) listOf(ChartPoint(start, 0.0), ChartPoint(max(end, start + 1), 1.0)) else emptyList()
    val expectedNow = when {
        end == null -> 0.0
        end <= start -> 1.0
        else -> clamp01((nowMillis - start).toDouble() / (end - start).toDouble())
    }

    var mode = "none"
    val actualPts = mutableListOf<ChartPoint>()
    var unit: String? = null
    var baseline: Double? = null
    var target: Double? = null
    var current: Double? = null

    val targetValue = goal.outcome?.targetValue
    if (targetValue != null) {
        mode = "outcome"
        val points = evidence.filter { it.goalId == goal.id && it.value != null }.sortedBy { it.createdAt }
        val baseVal = if (points.size >= 2) (points.first().value ?: 0.0) else 0.0
        val frac: (Double) -> Double = { v ->
            if (targetValue == baseVal) (if (v == targetValue) 1.0 else 0.0) else clamp01((v - baseVal) / (targetValue - baseVal))
        }
        actualPts.add(ChartPoint(start, 0.0))
        points.forEach { p -> actualPts.add(ChartPoint(max(p.createdAt, start), frac(p.value ?: 0.0))) }
        current = if (points.isNotEmpty()) points.last().value else goal.outcome.currentValue
        unit = goal.outcome.unit
        baseline = baseVal
        target = targetValue
    } else {
        val own = tasks.filter { it.goalId == goal.id && it.status != "cancelled" }
        if (own.isNotEmpty()) {
            mode = "tasks"
            val done = own.filter { it.status == "completed" && it.completedAt != null }.sortedBy { it.completedAt }
            actualPts.add(ChartPoint(start, 0.0))
            done.forEachIndexed { idx, t ->
                actualPts.add(ChartPoint(max(t.completedAt ?: start, start), (idx + 1).toDouble() / own.size))
            }
        }
    }
    if (actualPts.isNotEmpty()) {
        actualPts.add(ChartPoint(max(nowMillis, actualPts.last().t), actualPts.last().v))
    }

    val actualNow = actualPts.lastOrNull()?.v ?: 0.0
    val deltaPct = ((actualNow - expectedNow) * 100.0).roundToInt()

    return when {
        goal.status == "completed" || actualNow >= 1.0 -> BurnUp(
            mode, start, end, planned, actualPts, expectedNow, 1.0, 0, PaceStatus.DONE, "Goal reached",
            unit = unit, baseline = baseline, target = target, current = current,
        )
        mode == "none" -> BurnUp(
            mode, start, end, planned, actualPts, expectedNow, actualNow, 0, PaceStatus.NO_DATA,
            "No measurable progress yet", "Add a target value with measurements, or add tasks to this goal.",
            unit, baseline, target, current,
        )
        end == null -> BurnUp(
            mode, start, end, planned, actualPts, expectedNow, actualNow, 0, PaceStatus.NO_DATA,
            "Add a target date to see pace", "Pace compares your progress with the straight line to the target date.",
            unit, baseline, target, current,
        )
        deltaPct >= AHEAD_BEHIND_POINTS -> BurnUp(
            mode, start, end, planned, actualPts, expectedNow, actualNow, deltaPct, PaceStatus.AHEAD,
            "Ahead by $deltaPct points", unit = unit, baseline = baseline, target = target, current = current,
        )
        deltaPct <= -AHEAD_BEHIND_POINTS -> BurnUp(
            mode, start, end, planned, actualPts, expectedNow, actualNow, deltaPct, PaceStatus.BEHIND,
            "Behind by ${-deltaPct} points", unit = unit, baseline = baseline, target = target, current = current,
        )
        else -> BurnUp(
            mode, start, end, planned, actualPts, expectedNow, actualNow, deltaPct, PaceStatus.ON_TRACK,
            "On track", unit = unit, baseline = baseline, target = target, current = current,
        )
    }
}

data class GoalForecast(
    val risk: String, // on_track | at_risk | off_track | unknown | done
    val projectedAt: Long?,
    val daysLate: Int?,
    val message: String,
)

fun forecastGoal(burn: BurnUp, nowMillis: Long): GoalForecast {
    if (burn.status == PaceStatus.DONE) return GoalForecast("done", null, null, "Goal reached.")
    val elapsedDays = (nowMillis - burn.start).toDouble() / DAY_MS
    if (burn.mode == "none" || burn.end == null || elapsedDays < 2.0 || burn.actualNow <= 0.0) {
        return GoalForecast("unknown", null, null, "Not enough progress yet to forecast. Log a measurement or finish a task.")
    }
    val perDay = burn.actualNow / elapsedDays
    val projectedAt = nowMillis + (((1.0 - burn.actualNow) / perDay) * DAY_MS).toLong()
    val daysLate = ((projectedAt - burn.end).toDouble() / DAY_MS).roundToInt()
    val whenKey = dateKeyFromMillis(projectedAt)
    if (daysLate <= 0) {
        return GoalForecast("on_track", projectedAt, daysLate, "At this pace you finish around $whenKey, on time.")
    }
    val plannedSpan = max(DAY_MS, burn.end - burn.start).toDouble()
    val risk = if ((projectedAt - burn.end) / plannedSpan <= 0.25) "at_risk" else "off_track"
    val suffix = if (daysLate == 1) "" else "s"
    return GoalForecast(risk, projectedAt, daysLate, "At this pace you finish around $whenKey, $daysLate day$suffix after your target date.")
}

data class HeatCell(val key: String, val count: Int, val level: Int, val future: Boolean)

fun habitHeatmap(logs: List<HabitLog>, habitCount: Int, weeks: Int, nowMillis: Long): List<List<HeatCell>> {
    val perDay = mutableMapOf<String, MutableSet<String>>()
    logs.forEach { perDay.getOrPut(it.dateKey) { mutableSetOf() }.add(it.habitId) }
    val todayKey = dateKeyFromMillis(nowMillis)
    val today = dayNumber(todayKey)
    val monday = today - weekdayOfKey(todayKey)
    val denom = max(1, habitCount).toDouble()

    return (weeks - 1 downTo 0).map { w ->
        (0 until 7).map { d ->
            val n = monday - w * 7L + d
            val key = keyFromDayNumber(n)
            val count = perDay[key]?.size ?: 0
            val ratio = min(1.0, count / denom)
            val level = when {
                count == 0 -> 0
                ratio <= 0.25 -> 1
                ratio <= 0.50 -> 2
                ratio <= 0.75 -> 3
                else -> 4
            }
            HeatCell(key, count, level, n > today)
        }
    }
}

data class StreakStats(val current: Int, val longest: Int)

fun habitStreaks(logs: List<HabitLog>, nowMillis: Long, habitId: String? = null): StreakStats {
    val days = logs.filter { habitId == null || it.habitId == habitId }
        .map { dayNumber(it.dateKey) }
        .distinct()
        .sorted()
    if (days.isEmpty()) return StreakStats(0, 0)
    var longest = 1
    var run = 1
    for (i in 1 until days.size) {
        run = if (days[i] == days[i - 1] + 1) run + 1 else 1
        longest = max(longest, run)
    }
    val set = days.toSet()
    val today = dayNumber(dateKeyFromMillis(nowMillis))
    var cursor = if (today in set) today else today - 1
    var current = 0
    while (cursor in set) {
        current++
        cursor--
    }
    return StreakStats(current, longest)
}

data class WeekdaySummary(val counts: List<Int>, val bestIndex: Int?)

fun bestWeekdays(logs: List<HabitLog>, nowMillis: Long, weeks: Int = 12): WeekdaySummary {
    val todayNum = dayNumber(dateKeyFromMillis(nowMillis))
    val from = todayNum - weeks * 7L + 1
    val counts = IntArray(7)
    logs.forEach { l ->
        val n = dayNumber(l.dateKey)
        if (n in from..todayNum) {
            counts[weekdayOfKey(l.dateKey)]++
        }
    }
    val maxVal = counts.maxOrNull() ?: 0
    val best = if (maxVal == 0) null else counts.indexOfFirst { it == maxVal }
    return WeekdaySummary(counts.toList(), best)
}

data class WeekStat(
    val weekStart: String,
    val tasksCompleted: Int,
    val habitCheckins: Int,
    val goalCheckins: Int,
)

fun weeklyTrend(
    tasks: List<TaskItem>,
    habitLogs: List<HabitLog>,
    checkins: List<Checkin>,
    weeks: Int,
    nowMillis: Long,
): List<WeekStat> {
    val todayKey = dateKeyFromMillis(nowMillis)
    val monday = dayNumber(todayKey) - weekdayOfKey(todayKey)
    val buckets = Array(weeks) { i ->
        WeekStat(keyFromDayNumber(monday - (weeks - 1 - i) * 7L), 0, 0, 0)
    }
    fun indexFor(n: Long): Int {
        val diff = monday + 6 - n
        if (diff < 0) return -1
        val i = weeks - 1 - (diff / 7L).toInt()
        return if (i in 0 until weeks) i else -1
    }
    tasks.forEach { t ->
        if (t.status == "completed" && t.completedAt != null) {
            val idx = indexFor(dayNumber(dateKeyFromMillis(t.completedAt)))
            if (idx >= 0) buckets[idx] = buckets[idx].copy(tasksCompleted = buckets[idx].tasksCompleted + 1)
        }
    }
    habitLogs.forEach { l ->
        val idx = indexFor(dayNumber(l.dateKey))
        if (idx >= 0) buckets[idx] = buckets[idx].copy(habitCheckins = buckets[idx].habitCheckins + 1)
    }
    checkins.forEach { c ->
        val idx = indexFor(dayNumber(c.dateKey))
        if (idx >= 0) buckets[idx] = buckets[idx].copy(goalCheckins = buckets[idx].goalCheckins + 1)
    }
    return buckets.toList()
}

data class DigestAction(
    val text: String,
    val goalId: String? = null,
    val taskId: String? = null,
    val habitId: String? = null,
)

data class StalledGoalInfo(val goalId: String, val title: String, val idleDays: Int?)

data class WeeklyDigest(
    val headline: String,
    val tasksDone: Int,
    val tasksDonePrev: Int,
    val habitCheckins: Int,
    val habitCheckinsPrev: Int,
    val consistencyPct: Int,
    val wins: List<String>,
    val risks: List<String>,
    val stalledGoals: List<StalledGoalInfo>,
    val actions: List<DigestAction>,
)

fun weeklyDigest(
    goals: List<Goal>,
    tasks: List<TaskItem>,
    evidence: List<Evidence>,
    checkins: List<Checkin>,
    habits: List<Habit>,
    habitLogs: List<HabitLog>,
    nowMillis: Long = System.currentTimeMillis(),
): WeeklyDigest {
    val today = dayNumber(dateKeyFromMillis(nowMillis))
    fun tasksIn(from: Long, to: Long) = tasks.count {
        it.status == "completed" && it.completedAt != null &&
            dayNumber(dateKeyFromMillis(it.completedAt)) in from..to
    }
    fun logsIn(from: Long, to: Long) = habitLogs.count { dayNumber(it.dateKey) in from..to }

    val tasksDone = tasksIn(today - 6, today)
    val tasksDonePrev = tasksIn(today - 13, today - 7)
    val habitCheckins = logsIn(today - 6, today)
    val habitCheckinsPrev = logsIn(today - 13, today - 7)
    val activeHabits = habits.filter { it.active }
    val consistencyPct = if (activeHabits.isNotEmpty()) {
        min(100, ((habitCheckins.toDouble() / (activeHabits.size * 7)) * 100).roundToInt())
    } else 0

    val activeGoals = goals.filter { it.status == "active" }
    val wins = mutableListOf<String>()
    val risks = mutableListOf<String>()
    val stalledGoals = mutableListOf<StalledGoalInfo>()
    val burns = activeGoals.map { it to goalBurnUp(it, evidence, tasks, nowMillis) }

    burns.forEach { (goal, burn) ->
        val stamps = mutableListOf<Long>()
        evidence.filter { it.goalId == goal.id }.forEach { stamps.add(it.createdAt) }
        checkins.filter { it.goalId == goal.id }.forEach { stamps.add(dayNumber(it.dateKey) * DAY_MS) }
        tasks.filter { it.goalId == goal.id && it.completedAt != null }.forEach { stamps.add(it.completedAt!!) }
        val last = stamps.maxOrNull()
        val idleDays = last?.let { ((nowMillis - it) / DAY_MS).toInt() }
        if (nowMillis - goal.createdAt >= 7 * DAY_MS && (idleDays == null || idleDays >= 7)) {
            stalledGoals.add(StalledGoalInfo(goal.id, goal.title, idleDays))
        }
        if (burn.status == PaceStatus.AHEAD) wins.add("${goal.title} is ahead of pace.")
        if (burn.status == PaceStatus.BEHIND) risks.add("${goal.title} is behind pace (${burn.label.lowercase()}).")
    }
    if (tasksDone > tasksDonePrev) wins.add("$tasksDone tasks finished, up from $tasksDonePrev the week before.")
    if (activeHabits.isNotEmpty() && consistencyPct >= 70) wins.add("Habit consistency was $consistencyPct% this week.")
    stalledGoals.forEach { s ->
        risks.add(if (s.idleDays == null) "${s.title} has no activity recorded yet." else "${s.title} has had no activity for ${s.idleDays} days.")
    }
    if (activeHabits.isNotEmpty() && habitCheckins == 0) risks.add("No habit check-ins this week.")

    val actions = mutableListOf<DigestAction>()
    fun nextTask(goalId: String) = tasks.filter {
        it.goalId == goalId && (it.status == "not_started" || it.status == "in_progress")
    }.minByOrNull { it.dueAt ?: "9999" }

    val worst = burns.filter { it.second.status == PaceStatus.BEHIND }.minByOrNull { it.second.deltaPct }
    if (worst != null) {
        val t = nextTask(worst.first.id)
        actions.add(
            if (t != null) DigestAction("Do \"${t.title}\" next to close the gap on ${worst.first.title}.", worst.first.id, t.id)
            else DigestAction("Log a measurement or add a task for ${worst.first.title}: it is behind pace.", worst.first.id),
        )
    }
    stalledGoals.forEach { s ->
        if (actions.size < 3 && actions.none { it.goalId == s.goalId }) {
            val t = nextTask(s.goalId)
            actions.add(
                if (t != null) DigestAction("Restart ${s.title} with one small step: \"${t.title}\".", s.goalId, t.id)
                else DigestAction("Check in on ${s.title}: decide its next step or pause it.", s.goalId),
            )
        }
    }
    activeHabits.forEach { h ->
        if (actions.size < 3) {
            val st = habitStreaks(habitLogs, nowMillis, h.id)
            val hadRun = habitLogs.any { it.habitId == h.id }
            if (hadRun && st.current == 0) {
                val minAct = h.minimumAction?.takeIf { it.isNotBlank() }?.let { " with its minimum action: $it" }
                    ?: " today, even in the smallest form"
                actions.add(DigestAction("Restart \"${h.title}\"$minAct.", habitId = h.id))
            }
        }
    }
    if (actions.size < 3 && activeGoals.isNotEmpty()) {
        actions.add(DigestAction("Pick your top three tasks for the coming week and give each a due date."))
    }
    if (actions.size < 3 && activeGoals.isEmpty()) {
        actions.add(DigestAction("Create one goal with a target value and a target date so progress can be measured."))
    }

    val headline = when {
        risks.isEmpty() && wins.isNotEmpty() -> "A strong week. Keep the pace."
        risks.isNotEmpty() -> "${risks.size} thing${if (risks.size == 1) "" else "s"} need${if (risks.size == 1) "s" else ""} attention this week."
        else -> "Quiet week. Add activity to see insights."
    }

    return WeeklyDigest(
        headline, tasksDone, tasksDonePrev, habitCheckins, habitCheckinsPrev,
        consistencyPct, wins, risks, stalledGoals, actions.take(3),
    )
}

data class BestHourResult(val hour: Int, val samples: Int)

fun bestCompletionHour(tasks: List<TaskItem>, habitLogs: List<HabitLog>): BestHourResult? {
    val hours = IntArray(24)
    val zone = ZoneId.systemDefault()
    tasks.forEach { t ->
        if (t.status == "completed" && t.completedAt != null) {
            val h = Instant.ofEpochMilli(t.completedAt).atZone(zone).hour
            hours[h]++
        }
    }
    habitLogs.forEach { l ->
        val h = Instant.ofEpochMilli(l.createdAt).atZone(zone).hour
        hours[h]++
    }
    val samples = hours.sum()
    if (samples < 5) return null
    val bestHour = hours.indices.maxByOrNull { hours[it] } ?: 0
    return BestHourResult(bestHour, samples)
}

data class OverallProgress(
    val goals: Int,
    val measured: Int,
    val actualPct: Int,
    val expectedPct: Int,
    val ahead: Int,
    val onTrack: Int,
    val behind: Int,
    val done: Int,
)

fun overallProgress(burns: List<BurnUp>): OverallProgress {
    val measured = burns.filter { it.mode != "none" && it.end != null }
    val actualAvg = if (measured.isNotEmpty()) ((measured.sumOf { it.actualNow } / measured.size) * 100).roundToInt() else 0
    val expectedAvg = if (measured.isNotEmpty()) ((measured.sumOf { it.expectedNow } / measured.size) * 100).roundToInt() else 0
    return OverallProgress(
        goals = burns.size,
        measured = measured.size,
        actualPct = actualAvg,
        expectedPct = expectedAvg,
        ahead = measured.count { it.status == PaceStatus.AHEAD },
        onTrack = measured.count { it.status == PaceStatus.ON_TRACK },
        behind = measured.count { it.status == PaceStatus.BEHIND },
        done = measured.count { it.status == PaceStatus.DONE },
    )
}

data class MomentumDayPoint(
    val dateKey: String,
    val focusMinutes: Int,
    val habitCheckins: Int,
    val tasksDone: Int,
    val energyAvg: Double?,
    val sleepAvg: Double?,
)

fun buildMomentumSeries(
    days: Int = 14,
    tasks: List<TaskItem>,
    habitLogs: List<HabitLog>,
    focusSessions: List<FeatureRecord>,
    wellbeingEntries: List<FeatureRecord>,
    nowMillis: Long = System.currentTimeMillis(),
): List<MomentumDayPoint> {
    val safeDays = days.coerceIn(7, 30)
    val todayNum = dayNumber(dateKeyFromMillis(nowMillis))
    val keys = (safeDays - 1 downTo 0).map { offset -> keyFromDayNumber(todayNum - offset.toLong()) }

    val tasksByDay = tasks.filter { it.status == "completed" && it.completedAt != null }
        .groupingBy { dateKeyFromMillis(it.completedAt!!) }
        .eachCount()
    val habitsByDay = habitLogs.groupingBy { it.dateKey }.eachCount()

    val focusByDay = mutableMapOf<String, Int>()
    focusSessions.forEach { rec ->
        val key = rec.fields["date"]?.take(10)?.takeIf { it.length == 10 } ?: dateKeyFromMillis(rec.createdAt)
        val mins = rec.fields["minutes"]?.toIntOrNull() ?: 25
        focusByDay[key] = (focusByDay[key] ?: 0) + mins
    }

    val energyByDay = mutableMapOf<String, MutableList<Double>>()
    val sleepByDay = mutableMapOf<String, MutableList<Double>>()
    wellbeingEntries.forEach { rec ->
        val key = dateKeyFromMillis(rec.createdAt)
        rec.fields["energy"]?.toDoubleOrNull()?.let { energyByDay.getOrPut(key) { mutableListOf() }.add(it) }
        rec.fields["sleep"]?.toDoubleOrNull()?.let { sleepByDay.getOrPut(key) { mutableListOf() }.add(it) }
    }

    return keys.map { key ->
        val eList = energyByDay[key]
        val sList = sleepByDay[key]
        MomentumDayPoint(
            dateKey = key,
            focusMinutes = focusByDay[key] ?: 0,
            habitCheckins = habitsByDay[key] ?: 0,
            tasksDone = tasksByDay[key] ?: 0,
            energyAvg = eList?.takeIf { it.isNotEmpty() }?.average(),
            sleepAvg = sList?.takeIf { it.isNotEmpty() }?.average(),
        )
    }
}

data class FinanceCategoryTotal(val category: String, val amount: Double)

data class FinanceSummary(
    val totalIncome: Double,
    val totalExpenses: Double,
    val totalTransfers: Double,
    val netCashFlow: Double,
    val savingsRatePct: Int,
    val currency: String,
    val topExpenseCategories: List<FinanceCategoryTotal>,
)

fun summarizeFinance(records: List<FeatureRecord>): FinanceSummary {
    var income = 0.0
    var expense = 0.0
    var transfers = 0.0
    val catTotals = mutableMapOf<String, Double>()
    var currency = "USD"
    records.forEach { rec ->
        val amt = rec.fields["amount"]?.replace(",", "")?.toDoubleOrNull() ?: 0.0
        val cur = rec.fields["currency"]?.trim()?.uppercase()?.takeIf { it.isNotEmpty() }
        if (cur != null) currency = cur
        when (rec.status.lowercase()) {
            "income" -> income += amt
            "transfer" -> transfers += amt
            else -> {
                expense += amt
                val cat = rec.fields["category"]?.trim()?.takeIf { it.isNotEmpty() } ?: "General"
                catTotals[cat] = (catTotals[cat] ?: 0.0) + amt
            }
        }
    }
    val net = income - expense
    val savingsRate = if (income > 0.0) ((net / income) * 100.0).roundToInt().coerceIn(-100, 100) else 0
    val topCats = catTotals.entries
        .sortedByDescending { it.value }
        .take(5)
        .map { FinanceCategoryTotal(it.key, it.value) }
    return FinanceSummary(income, expense, transfers, net, savingsRate, currency, topCats)
}

data class WellbeingSummary(
    val avgEnergy: Double?,
    val avgStress: Double?,
    val avgSleep: Double?,
    val sampleCount: Int,
    val burnoutRisk: Boolean,
)

fun summarizeWellbeing(records: List<FeatureRecord>, days: Int = 7, nowMillis: Long = System.currentTimeMillis()): WellbeingSummary {
    val cutoff = nowMillis - days * DAY_MS
    val recent = records.filter { it.createdAt >= cutoff }.ifEmpty { records.take(7) }
    val energies = recent.mapNotNull { it.fields["energy"]?.toDoubleOrNull() }
    val stresses = recent.mapNotNull { it.fields["stress"]?.toDoubleOrNull() }
    val sleeps = recent.mapNotNull { it.fields["sleep"]?.toDoubleOrNull() }
    val avgE = energies.takeIf { it.isNotEmpty() }?.average()
    val avgSt = stresses.takeIf { it.isNotEmpty() }?.average()
    val avgSl = sleeps.takeIf { it.isNotEmpty() }?.average()
    val burnout = (avgSt != null && avgSt >= 3.8 && (avgE != null && avgE <= 2.6 || avgSl != null && avgSl < 6.2))
    return WellbeingSummary(avgE, avgSt, avgSl, recent.size, burnout)
}

enum class AnalyticsTimeframe(val label: String, val days: Int) {
    DAILY("Daily", 1),
    WEEKLY("Weekly", 7),
    MONTHLY("Monthly", 30),
    QUARTERLY("Quarterly", 90),
    YEARLY("Yearly", 365),
}

data class AnalyticsDashboardSummary(
    val timeframe: AnalyticsTimeframe,
    val periodLabel: String,
    val operatingScore: Int, // 0..100
    val dailyExecutionPct: Int,
    val completionRatePct: Int,
    val habitConsistencyPct: Int,
    val goalVelocityPct: Int,
    val plannedMinutes: Int,
    val actualFocusMinutes: Int,
    val completedTasksInPeriod: Int,
    val openTasksTotal: Int,
    val overdueTasksCount: Int,
    val productivityDeltaPct: Int,
    val financeSummary: FinanceSummary,
    val hasSufficientData: Boolean,
)

fun computeAnalyticsDashboard(
    timeframe: AnalyticsTimeframe,
    goals: List<Goal>,
    tasks: List<TaskItem>,
    evidence: List<Evidence>,
    habits: List<Habit>,
    habitLogs: List<HabitLog>,
    focusSessions: List<FeatureRecord>,
    financeEntries: List<FeatureRecord>,
    wellbeingEntries: List<FeatureRecord>,
    nowMillis: Long = System.currentTimeMillis(),
    zoneId: ZoneId = ZoneId.systemDefault(),
): AnalyticsDashboardSummary {
    val todayDate = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
    val startDate = todayDate.minusDays((timeframe.days - 1).toLong())
    val prevStartDate = startDate.minusDays(timeframe.days.toLong())
    val startEpoch = startDate.toEpochDay()
    val endEpoch = todayDate.toEpochDay()
    val prevStartEpoch = prevStartDate.toEpochDay()

    fun localDateOfMillis(ms: Long): LocalDate = Instant.ofEpochMilli(ms).atZone(zoneId).toLocalDate()

    val tasksDoneInPeriod = tasks.count { t ->
        t.status == "completed" && t.completedAt != null && localDateOfMillis(t.completedAt).toEpochDay() in startEpoch..endEpoch
    }
    val tasksDonePrev = tasks.count { t ->
        t.status == "completed" && t.completedAt != null && localDateOfMillis(t.completedAt).toEpochDay() in prevStartEpoch until startEpoch
    }
    val tasksDueInPeriod = tasks.count { t ->
        val due = t.dueAt?.take(10)?.let { runCatching { LocalDate.parse(it).toEpochDay() }.getOrNull() }
        due != null && due in startEpoch..endEpoch
    }
    val completionRatePct = if (tasksDueInPeriod > 0) {
        min(100, ((tasksDoneInPeriod.toDouble() / tasksDueInPeriod) * 100.0).roundToInt())
    } else if (tasksDoneInPeriod > 0) 100 else 0

    // Daily execution % (for today specifically)
    val todayKey = todayDate.toString()
    val todayDone = tasks.count { it.status == "completed" && it.completedAt != null && localDateOfMillis(it.completedAt) == todayDate }
    val todayDueOrDone = tasks.count { t ->
        val dueToday = t.dueAt?.take(10) == todayKey
        val doneToday = t.status == "completed" && t.completedAt != null && localDateOfMillis(t.completedAt) == todayDate
        dueToday || doneToday
    }
    val dailyExecPct = if (todayDueOrDone > 0) min(100, ((todayDone.toDouble() / todayDueOrDone) * 100.0).roundToInt()) else if (todayDone > 0) 100 else 0

    // Planned vs Actual focus minutes in timeframe
    val plannedMinutes = tasks.filter { t ->
        val due = t.dueAt?.take(10)?.let { runCatching { LocalDate.parse(it).toEpochDay() }.getOrNull() }
        val comp = t.completedAt?.let { localDateOfMillis(it).toEpochDay() }
        (due != null && due in startEpoch..endEpoch) || (comp != null && comp in startEpoch..endEpoch)
    }.sumOf { it.estimatedMinutes ?: 25 }

    val actualFocusMinutes = focusSessions.filter { rec ->
        val dk = rec.fields["date"]?.take(10)?.let { runCatching { LocalDate.parse(it).toEpochDay() }.getOrNull() }
            ?: localDateOfMillis(rec.createdAt).toEpochDay()
        dk in startEpoch..endEpoch
    }.sumOf { it.fields["minutes"]?.toIntOrNull() ?: 25 }

    // Habit consistency in timeframe
    val activeHabits = habits.filter { it.active }
    val habitConsistencyPct = if (activeHabits.isNotEmpty()) {
        activeHabits.map { habitConsistencyPercent(it, habitLogs, timeframe.days, todayDate) }.average().roundToInt()
    } else 0

    // Goal progress velocity (% of active measurable goals)
    val activeGoals = goals.filter { it.status == "active" }
    val burns = activeGoals.map { goalBurnUp(it, evidence, tasks, nowMillis) }
    val goalVelocityPct = overallProgress(burns).actualPct

    // Finance entries filtered to period if dates present, otherwise overall
    val periodFinance = financeEntries.filter { rec ->
        val dk = rec.fields["date"]?.take(10)?.let { runCatching { LocalDate.parse(it).toEpochDay() }.getOrNull() }
            ?: localDateOfMillis(rec.createdAt).toEpochDay()
        dk in startEpoch..endEpoch
    }
    val finSummary = summarizeFinance(periodFinance)

    val openTasks = tasks.filter { !isClosedTask(it) }
    val overdueCount = openTasks.count { isOverdue(it, nowMillis) }
    val productivityDeltaPct = when {
        tasksDonePrev > 0 -> (((tasksDoneInPeriod - tasksDonePrev).toDouble() / tasksDonePrev) * 100.0).roundToInt()
        tasksDoneInPeriod > 0 -> 100
        else -> 0
    }

    val wb = summarizeWellbeing(wellbeingEntries, min(timeframe.days, 30), nowMillis)
    val wellbeingScore = wb.avgEnergy?.let { ((it / 5.0) * 100.0).roundToInt() } ?: 70
    val focusComponent = min(100, if (plannedMinutes > 0) ((actualFocusMinutes.toDouble() / plannedMinutes) * 100.0).roundToInt() else if (actualFocusMinutes > 0) 80 else 0)
    val operatingScore = (
        (completionRatePct * 0.25) +
            (habitConsistencyPct * 0.25) +
            (focusComponent * 0.20) +
            (goalVelocityPct * 0.15) +
            (wellbeingScore * 0.15)
        ).roundToInt().coerceIn(0, 100)

    val hasData = tasks.isNotEmpty() || habitLogs.isNotEmpty() || focusSessions.isNotEmpty() || goals.isNotEmpty() || financeEntries.isNotEmpty()

    return AnalyticsDashboardSummary(
        timeframe = timeframe,
        periodLabel = "$startDate → $todayDate",
        operatingScore = operatingScore,
        dailyExecutionPct = dailyExecPct,
        completionRatePct = completionRatePct,
        habitConsistencyPct = habitConsistencyPct,
        goalVelocityPct = goalVelocityPct,
        plannedMinutes = plannedMinutes,
        actualFocusMinutes = actualFocusMinutes,
        completedTasksInPeriod = tasksDoneInPeriod,
        openTasksTotal = openTasks.size,
        overdueTasksCount = overdueCount,
        productivityDeltaPct = productivityDeltaPct,
        financeSummary = finSummary,
        hasSufficientData = hasData,
    )
}



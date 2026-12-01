package com.example.lifeos.domain.predictive

import com.example.lifeos.domain.CareerObjective
import com.example.lifeos.domain.Checkin
import com.example.lifeos.domain.DailyReflection
import com.example.lifeos.domain.FeatureRecord
import com.example.lifeos.domain.Goal
import com.example.lifeos.domain.Habit
import com.example.lifeos.domain.HabitLog
import com.example.lifeos.domain.LearningRoadmap
import com.example.lifeos.domain.LifePrediction
import com.example.lifeos.domain.Milestone
import com.example.lifeos.domain.PersonalPerformanceReport
import com.example.lifeos.domain.PredictionBasisType
import com.example.lifeos.domain.PredictionDomain
import com.example.lifeos.domain.PredictiveReport
import com.example.lifeos.domain.RiskLevel
import com.example.lifeos.domain.SkillItem
import com.example.lifeos.domain.TaskItem
import com.example.lifeos.domain.isHabitDueOnDate
import com.example.lifeos.domain.dateKeyFromMillis
import com.example.lifeos.domain.dueTimeMillis
import com.example.lifeos.domain.habitConsistencyPercent
import com.example.lifeos.domain.isClosedTask
import com.example.lifeos.domain.isHabitDelayed
import com.example.lifeos.domain.isOverdue
import com.example.lifeos.domain.outcomePercent
import com.example.lifeos.domain.summarizeFinance
import com.example.lifeos.domain.summarizeWellbeing
import com.example.lifeos.domain.todayDateKey
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object PredictiveEngine {
    private const val DAY_MS = 86_400_000L

    fun evaluateAll(
        goals: List<Goal>,
        milestones: List<Milestone>,
        tasks: List<TaskItem>,
        checkins: List<Checkin>,
        habits: List<Habit>,
        habitLogs: List<HabitLog>,
        focusSessions: List<FeatureRecord>,
        financeEntries: List<FeatureRecord>,
        wellbeingEntries: List<FeatureRecord>,
        skills: List<SkillItem> = emptyList(),
        roadmaps: List<LearningRoadmap> = emptyList(),
        careerObjectives: List<CareerObjective> = emptyList(),
        dailyCapacityMinutes: Int = 180,
        nowMillis: Long = System.currentTimeMillis(),
        projects: List<FeatureRecord> = emptyList(),
    ): PredictiveReport {
        val out = mutableListOf<LifePrediction>()
        out += predictGoalCompletion(goals, milestones, tasks, checkins, nowMillis)
        out += predictDeadlineRisk(goals, tasks, dailyCapacityMinutes, nowMillis)
        out += predictHabitAbandonment(habits, habitLogs, nowMillis)
        out += predictTaskDelay(tasks, nowMillis)
        out += predictScheduleOverload(tasks, wellbeingEntries, focusSessions, dailyCapacityMinutes, nowMillis)
        out += predictFocusDeterioration(focusSessions, nowMillis)
        out += predictFinancialBudgetRisk(financeEntries, nowMillis)
        out += predictLearningProgress(skills, roadmaps, careerObjectives, focusSessions, nowMillis)
        out += predictCareerGap(careerObjectives, skills, roadmaps, nowMillis)
        out += predictProjectDelay(projects, milestones, tasks, nowMillis)

        val enriched = out.map { p ->
            val uncertainty = ((1.0 - p.confidence) * 40.0).roundToInt().coerceIn(5, 35)
            val basis = p.supportingEvidence.firstOrNull().orEmpty()
            val window = when (p.domain) {
                PredictionDomain.SCHEDULE_OVERLOAD -> "Next 72 hours"
                PredictionDomain.TASK_DELAY -> "Next 7 days"
                PredictionDomain.HABIT_ABANDONMENT, PredictionDomain.FOCUS_DETERIORATION -> "Next 14 days"
                PredictionDomain.FINANCIAL_BUDGET, PredictionDomain.PROJECT_DELAY, PredictionDomain.DEADLINE_RISK -> "Next 30 days"
                PredictionDomain.GOAL_COMPLETION, PredictionDomain.LEARNING_PROGRESS, PredictionDomain.CAREER_GAP -> "Next 90 days"
            }
            val limitNote = if (p.confidence < 0.5) {
                "Sparse local sample size; accuracy improves as more completions and logs are recorded."
            } else {
                "Statistical model estimate from local Room records; external calendar/market shifts are not modeled."
            }
            p.copy(
                basisType = PredictionBasisType.MODEL_ESTIMATE,
                measuredBasis = basis,
                uncertaintyMarginPct = uncertainty,
                timePeriod = window,
                limitations = limitNote,
            )
        }
        val highRisk = enriched.count { it.riskLevel == RiskLevel.HIGH || it.riskLevel == RiskLevel.CRITICAL }
        val avgConf = if (enriched.isEmpty()) 0.0 else enriched.map { it.confidence }.average()
        return PredictiveReport(
            predictions = enriched,
            highRiskCount = highRisk,
            averageConfidence = avgConf,
            calculatedAt = nowMillis,
        )
    }

    fun generatePerformanceReport(
        periodDays: Int = 7,
        goals: List<Goal>,
        milestones: List<Milestone>,
        tasks: List<TaskItem>,
        checkins: List<Checkin>,
        habits: List<Habit>,
        habitLogs: List<HabitLog>,
        focusSessions: List<FeatureRecord>,
        financeEntries: List<FeatureRecord>,
        wellbeingEntries: List<FeatureRecord>,
        reflections: List<DailyReflection> = emptyList(),
        skills: List<SkillItem> = emptyList(),
        roadmaps: List<LearningRoadmap> = emptyList(),
        careerObjectives: List<CareerObjective> = emptyList(),
        dailyCapacityMinutes: Int = 180,
        nowMillis: Long = System.currentTimeMillis(),
        projects: List<FeatureRecord> = emptyList(),
    ): PersonalPerformanceReport {
        val cutoff = nowMillis - periodDays * DAY_MS
        val periodTasks = tasks.filter { it.updatedAt >= cutoff || !isClosedTask(it) }
        val doneCount = periodTasks.count { it.status == "completed" && (it.completedAt ?: it.updatedAt) >= cutoff }
        val execPct = if (periodTasks.isEmpty()) 0 else ((doneCount.toDouble() / periodTasks.size) * 100.0).roundToInt().coerceIn(0, 100)

        val todayDate = java.time.Instant.ofEpochMilli(nowMillis).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
        val activeHabits = habits.filter { it.active }
        val habitPct = if (activeHabits.isEmpty()) 0
        else activeHabits.map { habitConsistencyPercent(it, habitLogs, periodDays, todayDate) }.average().roundToInt()

        val focusMins = focusSessions.filter { it.createdAt >= cutoff }.sumOf { it.fields["minutes"]?.toIntOrNull() ?: 0 }
        val periodReflections = reflections.filter { it.createdAt >= cutoff || it.updatedAt >= cutoff }
        val avgMood = periodReflections.mapNotNull { it.score.takeIf { s -> s > 0 }?.toDouble() }.takeIf { it.isNotEmpty() }?.average()
        val fin = summarizeFinance(financeEntries)

        val openDemandMins = tasks.filter { !isClosedTask(it) }.sumOf { it.estimatedMinutes ?: 25 }
        val periodCapacity = max(60, dailyCapacityMinutes * min(7, periodDays))
        val loadRatio = openDemandMins.toDouble() / periodCapacity
        val timeBalanceScore = (100.0 - abs(loadRatio - 0.75) * 80.0).roundToInt().coerceIn(15, 100)

        val predictive = evaluateAll(
            goals = goals, milestones = milestones, tasks = tasks, checkins = checkins,
            habits = habits, habitLogs = habitLogs, focusSessions = focusSessions,
            financeEntries = financeEntries, wellbeingEntries = wellbeingEntries,
            skills = skills, roadmaps = roadmaps, careerObjectives = careerObjectives,
            dailyCapacityMinutes = dailyCapacityMinutes, nowMillis = nowMillis, projects = projects,
        )

        val measured = listOf(
            "Tasks: $doneCount completed (${execPct}% period execution rate).",
            "Habits: $habitPct% rolling ${periodDays}-day adherence across ${activeHabits.size} active habits.",
            "Focus: ${focusMins}m verified deep work logged in window.",
            "Reflections: ${periodReflections.size} review(s) logged" + (avgMood?.let { " (avg mood ${String.format("%.1f", it)}/5)" } ?: "") + ".",
            "Finance (Measured): Net ${fin.netCashFlow.roundToInt()} ${fin.currency}, savings ${fin.savingsRatePct}%.",
        )
        val forecasts = predictive.predictions.map {
            "${it.domain.label}: ${it.predictedValue} (±${it.uncertaintyMarginPct}% uncertainty)"
        }
        val topRisks = predictive.predictions
            .filter { it.riskLevel == RiskLevel.HIGH || it.riskLevel == RiskLevel.CRITICAL }
            .map { "${it.domain.label}: ${it.recommendedIntervention}" }

        val recFocus = topRisks.firstOrNull()
            ?: if (habitPct < 60) "Stabilize daily habit consistency using 2-minute fallback actions."
            else if (focusMins < 60) "Schedule 2 protected 25m deep-work sessions in the morning."
            else "Execution momentum is balanced; protect top flagship goal."

        return PersonalPerformanceReport(
            periodLabel = if (periodDays <= 7) "Weekly" else "Monthly",
            generatedAt = nowMillis,
            executionRatePct = execPct,
            habitConsistencyPct = habitPct,
            focusMinutesTotal = focusMins,
            reflectionCount = periodReflections.size,
            avgReflectionMood = avgMood,
            netFinanceCashFlow = fin.netCashFlow,
            timeBalanceScore = timeBalanceScore,
            measuredHighlights = measured,
            modelForecasts = forecasts,
            topRisks = topRisks,
            recommendedFocus = recFocus,
        )
    }

    private fun predictGoalCompletion(
        goals: List<Goal>,
        milestones: List<Milestone>,
        tasks: List<TaskItem>,
        checkins: List<Checkin>,
        nowMillis: Long,
    ): LifePrediction {
        val activeGoals = goals.filter { it.status == "active" }
        if (activeGoals.isEmpty()) {
            return LifePrediction(
                id = "pred_goal_completion",
                domain = PredictionDomain.GOAL_COMPLETION,
                subjectTitle = "Active Goal Portfolio",
                predictedValue = "No active goals to score",
                probabilityScore = 0.0,
                riskLevel = RiskLevel.LOW,
                confidence = 0.25,
                confidenceLabel = "Low (no active goals)",
                supportingEvidence = listOf("0 active goals found in Room."),
                assumptions = listOf("Requires at least 1 active goal with tasks or milestones."),
                recommendedIntervention = "Create one flagship outcome goal with 2–3 milestones.",
                calculatedAt = nowMillis,
            )
        }
        val scores = activeGoals.map { g ->
            val gTasks = tasks.filter { it.goalId == g.id }
            val taskRatio = if (gTasks.isNotEmpty()) gTasks.count { it.status == "completed" }.toDouble() / gTasks.size else 0.45
            val gMs = milestones.filter { it.goalId == g.id }
            val msRatio = if (gMs.isNotEmpty()) gMs.count { it.completed }.toDouble() / gMs.size else 0.5
            val outcomeRatio = (outcomePercent(g) ?: 50.0) / 100.0
            val recentCheckin = checkins.filter { it.goalId == g.id }.maxByOrNull { it.dateKey }
            val checkinMod = when (recentCheckin?.status) {
                "on_track", "completed" -> 0.12
                "behind" -> -0.15
                "blocked" -> -0.28
                else -> -0.05
            }
            (0.35 * taskRatio + 0.30 * msRatio + 0.35 * outcomeRatio + checkinMod).coerceIn(0.05, 0.98)
        }
        val avgProb = scores.average()
        val pct = (avgProb * 100).roundToInt()
        val risk = when {
            avgProb < 0.40 -> RiskLevel.HIGH
            avgProb < 0.65 -> RiskLevel.MODERATE
            else -> RiskLevel.LOW
        }
        val samplePts = activeGoals.size + tasks.count { it.goalId != null } + checkins.size
        val conf = confidenceFromSamples(samplePts, 15)
        return LifePrediction(
            id = "pred_goal_completion",
            domain = PredictionDomain.GOAL_COMPLETION,
            subjectTitle = "${activeGoals.size} Active Goal(s)",
            predictedValue = "$pct% projected on-time completion",
            probabilityScore = avgProb,
            riskLevel = risk,
            confidence = conf,
            confidenceLabel = confidenceText(conf, "$samplePts goal/task/check-in signals"),
            supportingEvidence = listOf(
                "${activeGoals.size} active goals evaluated; ${milestones.count { it.completed }}/${milestones.size} milestones completed.",
                "${checkins.count { it.status == "behind" || it.status == "blocked" }} check-ins flagged behind/blocked.",
            ),
            assumptions = listOf(
                "Weights: 35% linked task completion, 30% milestone attainment, 35% outcome metric + check-in modifier.",
            ),
            recommendedIntervention = if (risk == RiskLevel.LOW) "Maintain current weekly check-in cadence." else "Unblock stalled goals by adding concrete 30-minute next tasks.",
            calculatedAt = nowMillis,
        )
    }

    private fun predictDeadlineRisk(
        goals: List<Goal>,
        tasks: List<TaskItem>,
        dailyCapacityMinutes: Int,
        nowMillis: Long,
    ): LifePrediction {
        val datedGoals = goals.filter { it.status == "active" && !it.targetDate.isNullOrBlank() }
        if (datedGoals.isEmpty()) {
            return LifePrediction(
                id = "pred_deadline_risk",
                domain = PredictionDomain.DEADLINE_RISK,
                subjectTitle = "Dated Milestones & Goals",
                predictedValue = "No dated deadlines set",
                probabilityScore = 0.1,
                riskLevel = RiskLevel.LOW,
                confidence = 0.3,
                confidenceLabel = "Low (no target dates)",
                supportingEvidence = listOf("0 active goals have a targetDate."),
                assumptions = listOf("Assumes ${dailyCapacityMinutes}m/day capacity."),
                recommendedIntervention = "Set realistic target dates on your top 1–2 goals to enable deadline risk tracking.",
                calculatedAt = nowMillis,
            )
        }
        var highestRisk = 0.0
        var riskiestTitle = datedGoals.first().title
        var detailLine = ""
        datedGoals.forEach { g ->
            val targetMs = g.targetDate?.let { dueTimeMillis(it) } ?: return@forEach
            val daysLeft = max(1, ((targetMs - nowMillis) / DAY_MS).toInt())
            val openMins = tasks.filter { it.goalId == g.id && !isClosedTask(it) }.sumOf { it.estimatedMinutes ?: 30 }
            val capacityMins = daysLeft * dailyCapacityMinutes * 0.6
            val ratio = if (capacityMins <= 0.0) 1.0 else (openMins / capacityMins).coerceIn(0.0, 1.5)
            val risk = (ratio * 0.75 + if (targetMs < nowMillis) 0.35 else 0.0).coerceIn(0.05, 0.99)
            if (risk > highestRisk) {
                highestRisk = risk
                riskiestTitle = g.title
                detailLine = "${openMins}m open work vs ${daysLeft}d remaining (~${capacityMins.roundToInt()}m allocated capacity)."
            }
        }
        val riskLevel = scoreToRisk(highestRisk)
        return LifePrediction(
            id = "pred_deadline_risk",
            domain = PredictionDomain.DEADLINE_RISK,
            subjectTitle = riskiestTitle,
            predictedValue = "${(highestRisk * 100).roundToInt()}% deadline slip risk",
            probabilityScore = highestRisk,
            riskLevel = riskLevel,
            confidence = confidenceFromSamples(datedGoals.size + tasks.size, 12),
            confidenceLabel = confidenceText(confidenceFromSamples(datedGoals.size + tasks.size, 12), "${datedGoals.size} dated goals"),
            supportingEvidence = listOf(
                detailLine.ifBlank { "${datedGoals.size} dated goals checked against open task minutes." },
            ),
            assumptions = listOf(
                "Assumes 60% of ${dailyCapacityMinutes}m daily focus budget is available for goal-linked work.",
            ),
            recommendedIntervention = if (riskLevel >= RiskLevel.HIGH) "Stagger target date or descope non-critical tasks on \"$riskiestTitle\"." else "Deadline buffer is currently healthy.",
            calculatedAt = nowMillis,
        )
    }

    private fun predictHabitAbandonment(
        habits: List<Habit>,
        logs: List<HabitLog>,
        nowMillis: Long,
    ): LifePrediction {
        val active = habits.filter { it.active }
        if (active.isEmpty()) {
            return LifePrediction(
                id = "pred_habit_abandonment",
                domain = PredictionDomain.HABIT_ABANDONMENT,
                subjectTitle = "Habit Continuity",
                predictedValue = "No active habits",
                probabilityScore = 0.0,
                riskLevel = RiskLevel.LOW,
                confidence = 0.25,
                confidenceLabel = "Low (no habits)",
                supportingEvidence = listOf("0 active habits configured."),
                assumptions = listOf("Evaluates 14-day adherence and grace delays."),
                recommendedIntervention = "Create 1–2 cornerstone daily habits with a 2-minute minimum action.",
                calculatedAt = nowMillis,
            )
        }
        val today = todayDateKey(nowMillis)
        val todayDate = java.time.Instant.ofEpochMilli(nowMillis).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
        val atRisk = active.map { h ->
            val c14 = habitConsistencyPercent(h, logs, 14, todayDate)
            val delayed = isHabitDelayed(h, today)
            val risk = when {
                c14 < 25 -> 0.86
                c14 < 45 -> 0.65
                c14 < 70 -> 0.35
                else -> 0.12
            } + (if (delayed) 0.1 else 0.0)
            Triple(h, c14, risk.coerceIn(0.05, 0.96))
        }.maxByOrNull { it.third }!!

        val riskScore = atRisk.third
        val conf = confidenceFromSamples(logs.size, 21)
        return LifePrediction(
            id = "pred_habit_abandonment",
            domain = PredictionDomain.HABIT_ABANDONMENT,
            subjectTitle = atRisk.first.title,
            predictedValue = "${(riskScore * 100).roundToInt()}% abandonment risk (${atRisk.second}% 14d rate)",
            probabilityScore = riskScore,
            riskLevel = scoreToRisk(riskScore),
            confidence = conf,
            confidenceLabel = confidenceText(conf, "${logs.size} habit logs"),
            supportingEvidence = listOf(
                "\"${atRisk.first.title}\" has ${atRisk.second}% consistency over the last 14 days.",
                "${active.count { habitConsistencyPercent(it, logs, 14, todayDate) < 50 }} of ${active.size} active habits are below 50%.",
            ),
            assumptions = listOf(
                "14-day rolling completion rate <45% strongly predicts habit drop-off without fallback shrinkage.",
            ),
            recommendedIntervention = if (riskScore >= 0.5) "Switch \"${atRisk.first.title}\" to its minimum 2-minute fallback for 3 days or trigger Grace Recovery." else "Habit momentum is stable.",
            calculatedAt = nowMillis,
        )
    }

    private fun predictTaskDelay(tasks: List<TaskItem>, nowMillis: Long): LifePrediction {
        val open = tasks.filter { !isClosedTask(it) }
        val completed = tasks.filter { it.status == "completed" }
        val overdueOpen = open.count { isOverdue(it, nowMillis) }
        val historicalLate = completed.count { t ->
            val dueMs = t.dueAt?.let { dueTimeMillis(it) } ?: return@count false
            val compMs = t.completedAt ?: return@count false
            compMs > dueMs + DAY_MS
        }
        val histRate = if (completed.isNotEmpty()) historicalLate.toDouble() / completed.size else 0.25
        val queuePressure = if (open.isNotEmpty()) overdueOpen.toDouble() / open.size else 0.0
        val prob = (0.55 * histRate + 0.45 * queuePressure).coerceIn(0.05, 0.95)
        val conf = confidenceFromSamples(completed.size + open.size, 20)
        return LifePrediction(
            id = "pred_task_delay",
            domain = PredictionDomain.TASK_DELAY,
            subjectTitle = "Task Queue (${open.size} open)",
            predictedValue = "${(prob * 100).roundToInt()}% delay probability",
            probabilityScore = prob,
            riskLevel = scoreToRisk(prob),
            confidence = conf,
            confidenceLabel = confidenceText(conf, "${completed.size} completed + ${open.size} open tasks"),
            supportingEvidence = listOf(
                "$overdueOpen of ${open.size} open tasks are currently overdue.",
                "$historicalLate of ${completed.size} completed tasks finished past their due date.",
            ),
            assumptions = listOf(
                "Combines 55% personal late-completion base rate with 45% active overdue queue pressure.",
            ),
            recommendedIntervention = if (prob >= 0.5) "Run Smart Reschedule and split >60m tasks into 25m focus blocks." else "Task pacing is aligned with deadlines.",
            calculatedAt = nowMillis,
        )
    }

    private fun predictScheduleOverload(
        tasks: List<TaskItem>,
        wellbeing: List<FeatureRecord>,
        focusSessions: List<FeatureRecord>,
        dailyCapacityMinutes: Int,
        nowMillis: Long,
    ): LifePrediction {
        val today = todayDateKey(nowMillis)
        val horizonEnd = LocalDate.parse(today).plusDays(2).toString()
        val nearTasks = tasks.filter { !isClosedTask(it) && (isOverdue(it, nowMillis) || (it.dueAt != null && it.dueAt.take(10) <= horizonEnd)) }
        val demandMins = nearTasks.sumOf { it.estimatedMinutes ?: 25 }
        val wb = summarizeWellbeing(wellbeing, 7, nowMillis)
        val fatigueFactor = if (wb.burnoutRisk) 0.7 else 1.0
        val threeDayCap = max(60, (dailyCapacityMinutes * 3 * fatigueFactor).roundToInt())
        val ratio = (demandMins.toDouble() / threeDayCap).coerceIn(0.0, 1.5)
        val riskScore = (ratio * 0.72).coerceIn(0.05, 0.98)
        val conf = confidenceFromSamples(nearTasks.size + focusSessions.size, 15)
        return LifePrediction(
            id = "pred_schedule_overload",
            domain = PredictionDomain.SCHEDULE_OVERLOAD,
            subjectTitle = "Next 72 Hours Workload",
            predictedValue = "${demandMins}m queued vs ${threeDayCap}m realistic capacity (${(ratio * 100).roundToInt()}%)",
            probabilityScore = riskScore,
            riskLevel = scoreToRisk(riskScore),
            confidence = conf,
            confidenceLabel = confidenceText(conf, "${nearTasks.size} near-term tasks"),
            supportingEvidence = listOf(
                "${nearTasks.size} tasks due within 72h (or overdue) totaling ${demandMins}m.",
                if (wb.burnoutRisk) "Wellbeing burnout watch active: capacity scaled to 70%." else "Standard capacity factor 100%.",
            ),
            assumptions = listOf(
                "Assumes ${dailyCapacityMinutes}m/day deep work ceiling${if (wb.burnoutRisk) " reduced 30% due to stress/sleep signals" else ""}.",
            ),
            recommendedIntervention = if (ratio > 0.9) "Defer ${max(1, nearTasks.size / 3)} lower-priority tasks to next week." else "Schedule load fits safely inside capacity.",
            calculatedAt = nowMillis,
        )
    }

    private fun predictFocusDeterioration(focusSessions: List<FeatureRecord>, nowMillis: Long): LifePrediction {
        val last7 = focusSessions.filter { it.createdAt >= nowMillis - 7 * DAY_MS }.sumOf { it.fields["minutes"]?.toIntOrNull() ?: 25 }
        val prior14 = focusSessions.filter { it.createdAt in (nowMillis - 21 * DAY_MS) until (nowMillis - 7 * DAY_MS) }
            .sumOf { it.fields["minutes"]?.toIntOrNull() ?: 25 } / 2.0
        val riskScore = when {
            focusSessions.isEmpty() -> 0.45
            prior14 <= 0.0 -> if (last7 >= 60) 0.15 else 0.45
            else -> {
                val drop = ((prior14 - last7) / max(1.0, prior14)).coerceIn(-0.5, 1.0)
                (0.25 + drop * 0.7).coerceIn(0.05, 0.95)
            }
        }
        val conf = confidenceFromSamples(focusSessions.size, 10)
        return LifePrediction(
            id = "pred_focus_deterioration",
            domain = PredictionDomain.FOCUS_DETERIORATION,
            subjectTitle = "Deep Work Focus Consistency",
            predictedValue = "${last7}m last 7d vs ${prior14.roundToInt()}m/wk baseline",
            probabilityScore = riskScore,
            riskLevel = scoreToRisk(riskScore),
            confidence = conf,
            confidenceLabel = confidenceText(conf, "${focusSessions.size} focus sessions"),
            supportingEvidence = listOf(
                "${last7}m logged in the last 7 days vs ${prior14.roundToInt()}m weekly average over prior 14 days.",
            ),
            assumptions = listOf(
                "Compares 7-day focus minutes against prior 14-day weekly mean.",
            ),
            recommendedIntervention = if (riskScore >= 0.5) "Lock one protected 25-minute morning focus sprint tomorrow." else "Deep work consistency is holding steady.",
            calculatedAt = nowMillis,
        )
    }

    private fun predictFinancialBudgetRisk(financeEntries: List<FeatureRecord>, nowMillis: Long): LifePrediction {
        if (financeEntries.isEmpty()) {
            return LifePrediction(
                id = "pred_finance_budget",
                domain = PredictionDomain.FINANCIAL_BUDGET,
                subjectTitle = "Cash Flow & Budget",
                predictedValue = "No finance entries logged",
                probabilityScore = 0.2,
                riskLevel = RiskLevel.LOW,
                confidence = 0.2,
                confidenceLabel = "Low (no ledger data)",
                supportingEvidence = listOf("0 entries in local finance ledger."),
                assumptions = listOf("Evaluates expense-to-income ratio and net cash flow."),
                recommendedIntervention = "Log income and expenses in Finance Intelligence for cash-flow forecasting.",
                calculatedAt = nowMillis,
            )
        }
        val fin = summarizeFinance(financeEntries)
        val expenseRatio = if (fin.totalIncome > 0) (fin.totalExpenses / fin.totalIncome).coerceIn(0.0, 1.5) else if (fin.totalExpenses > 0) 1.2 else 0.2
        val riskScore = (expenseRatio * 0.75).coerceIn(0.05, 0.97)
        val conf = confidenceFromSamples(financeEntries.size, 12)
        return LifePrediction(
            id = "pred_finance_budget",
            domain = PredictionDomain.FINANCIAL_BUDGET,
            subjectTitle = "Monthly Budget (${fin.currency})",
            predictedValue = "${(riskScore * 100).roundToInt()}% budget overrun risk (savings rate ${fin.savingsRatePct}%)",
            probabilityScore = riskScore,
            riskLevel = scoreToRisk(riskScore),
            confidence = conf,
            confidenceLabel = confidenceText(conf, "${financeEntries.size} ledger entries"),
            supportingEvidence = listOf(
                "Income: ${fin.totalIncome.roundToInt()} ${fin.currency}, Expenses: ${fin.totalExpenses.roundToInt()} ${fin.currency}, Net: ${fin.netCashFlow.roundToInt()}.",
                fin.topExpenseCategories.firstOrNull()?.let { "Top category: ${it.category} (${it.amount.roundToInt()} ${fin.currency})." } ?: "No expense breakdown yet.",
            ),
            assumptions = listOf(
                "Assumes current expense-to-income ratio continues through the billing cycle.",
            ),
            recommendedIntervention = if (riskScore >= 0.55) "Cap discretionary spend in ${fin.topExpenseCategories.firstOrNull()?.category ?: "top category"} and run a Digital Twin savings scenario." else "Cash flow margin is healthy.",
            calculatedAt = nowMillis,
        )
    }

    private fun predictLearningProgress(
        skills: List<SkillItem>,
        roadmaps: List<LearningRoadmap>,
        objectives: List<CareerObjective>,
        focusSessions: List<FeatureRecord>,
        nowMillis: Long,
    ): LifePrediction {
        val totalGapHours = skills.sumOf { max(0, it.targetLevel - it.currentLevel) * 20 } +
            roadmaps.sumOf { max(0, it.estimatedTotalHours - it.completedHours) }
        val loggedSkillHours = skills.sumOf { it.practiceHoursLogged } + roadmaps.sumOf { it.completedHours }
        val weeklyFocusHours = focusSessions.filter { it.createdAt >= nowMillis - 14 * DAY_MS }
            .sumOf { it.fields["minutes"]?.toIntOrNull() ?: 25 } / 120.0 // avg hrs/wk over 2w
        val effectiveRate = max(1.0, weeklyFocusHours * 0.5 + (if (loggedSkillHours > 0) 2.0 else 0.5))
        val weeksToClose = if (totalGapHours == 0) 0 else (totalGapHours / effectiveRate).roundToInt()
        val riskScore = when {
            skills.isEmpty() && roadmaps.isEmpty() -> 0.3
            weeksToClose > 24 -> 0.72
            weeksToClose > 12 -> 0.45
            else -> 0.18
        }
        val conf = confidenceFromSamples(skills.size + roadmaps.size + objectives.size, 8)
        return LifePrediction(
            id = "pred_learning_progress",
            domain = PredictionDomain.LEARNING_PROGRESS,
            subjectTitle = "Skill & Career Learning Pace",
            predictedValue = if (totalGapHours == 0) "On track (0h remaining gap)" else "~$weeksToClose weeks to close ${totalGapHours}h skill gap",
            probabilityScore = riskScore,
            riskLevel = scoreToRisk(riskScore),
            confidence = conf,
            confidenceLabel = confidenceText(conf, "${skills.size} skills, ${roadmaps.size} roadmaps"),
            supportingEvidence = listOf(
                "${skills.size} tracked skills (${loggedSkillHours.roundToInt()}h practiced); ${roadmaps.size} active roadmaps.",
                "Estimated learning throughput ~${(effectiveRate * 10).roundToInt() / 10.0}h/week.",
            ),
            assumptions = listOf(
                "Assumes ~20 deliberate-practice hours per proficiency level gap.",
            ),
            recommendedIntervention = if (weeksToClose > 12) "Schedule 3 dedicated 45m deliberate-practice blocks per week." else "Maintain steady practice pace.",
            calculatedAt = nowMillis,
        )
    }

    private fun predictCareerGap(
        objectives: List<CareerObjective>,
        skills: List<SkillItem>,
        roadmaps: List<LearningRoadmap>,
        nowMillis: Long,
    ): LifePrediction {
        val activeObj = objectives.filter { it.status == "Active" }
        val bySkill = skills.associateBy { it.name.trim().lowercase() }
        val required = activeObj.flatMap { it.requiredSkills }.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        val missingCount = required.count { req ->
            val sk = bySkill[req.lowercase()]
            sk == null || sk.currentLevel < sk.targetLevel
        }
        val gapRatio = if (required.isEmpty()) {
            if (activeObj.isEmpty()) 0.22 else 0.35
        } else {
            missingCount.toDouble() / required.size
        }
        val riskScore = gapRatio.coerceIn(0.1, 0.95)
        val conf = confidenceFromSamples(activeObj.size + skills.size + roadmaps.size, 8)
        return LifePrediction(
            id = "pred_career_gap",
            domain = PredictionDomain.CAREER_GAP,
            subjectTitle = activeObj.firstOrNull()?.title ?: "Career Skill Alignment",
            predictedValue = if (required.isEmpty()) "No required skills mapped yet" else "$missingCount/${required.size} required skills below target",
            probabilityScore = riskScore,
            riskLevel = scoreToRisk(riskScore),
            confidence = conf,
            confidenceLabel = confidenceText(conf, "${activeObj.size} objectives, ${skills.size} skills"),
            supportingEvidence = listOf(
                "${activeObj.size} active career objective(s) requiring ${required.size} skill(s); $missingCount open gap(s).",
                "${roadmaps.size} roadmap(s) linked to close gaps.",
            ),
            assumptions = listOf(
                "Compares required target-role skills against logged skill inventory levels.",
            ),
            recommendedIntervention = if (missingCount > 0) "Generate a Career -> Planner milestone & weekly study blocks for open skill gaps." else "Career capability readiness is aligned.",
            calculatedAt = nowMillis,
        )
    }

    private fun predictProjectDelay(
        projects: List<FeatureRecord>,
        milestones: List<Milestone>,
        tasks: List<TaskItem>,
        nowMillis: Long,
    ): LifePrediction {
        val activeProjects = projects.filter { !it.status.equals("Completed", ignoreCase = true) }
        if (activeProjects.isEmpty()) {
            val openMs = milestones.count { !it.completed }
            val overdueTasks = tasks.count { !isClosedTask(it) && isOverdue(it, nowMillis) }
            val estRisk = if (openMs + overdueTasks == 0) 0.15 else min(0.75, 0.25 + overdueTasks * 0.08)
            return LifePrediction(
                id = "pred_project_delay",
                domain = PredictionDomain.PROJECT_DELAY,
                subjectTitle = "Execution Projects",
                predictedValue = if (projects.isEmpty()) "No active execution projects" else "All projects completed",
                probabilityScore = estRisk,
                riskLevel = scoreToRisk(estRisk),
                confidence = confidenceFromSamples(milestones.size + tasks.size, 10),
                confidenceLabel = confidenceText(confidenceFromSamples(milestones.size + tasks.size, 10), "${milestones.size} milestones"),
                supportingEvidence = listOf(
                    "${projects.size} project records; $openMs open milestones, $overdueTasks overdue task(s).",
                ),
                assumptions = listOf("Uses overdue tasks and pending milestones when explicit project cards are empty."),
                recommendedIntervention = if (overdueTasks > 0) "Clear $overdueTasks overdue task(s) or group into an Execution Project." else "Track major deliverables in Execution Projects for critical-path tracking.",
                calculatedAt = nowMillis,
            )
        }
        val blockedCount = activeProjects.count { it.status.equals("Blocked", ignoreCase = true) || it.status.equals("At Risk", ignoreCase = true) }
        val overdueTasks = tasks.count { !isClosedTask(it) && isOverdue(it, nowMillis) }
        val riskScore = ((blockedCount.toDouble() / activeProjects.size) * 0.6 + min(0.35, overdueTasks * 0.05) + 0.15).coerceIn(0.1, 0.96)
        val conf = confidenceFromSamples(activeProjects.size + milestones.size, 8)
        return LifePrediction(
            id = "pred_project_delay",
            domain = PredictionDomain.PROJECT_DELAY,
            subjectTitle = activeProjects.first().fields["title"]?.ifBlank { "Execution Projects" } ?: "Execution Projects",
            predictedValue = "${(riskScore * 100).roundToInt()}% project slip risk ($blockedCount/${activeProjects.size} at risk)",
            probabilityScore = riskScore,
            riskLevel = scoreToRisk(riskScore),
            confidence = conf,
            confidenceLabel = confidenceText(conf, "${activeProjects.size} active projects"),
            supportingEvidence = listOf(
                "${activeProjects.size} active project(s); $blockedCount marked Blocked/At Risk; $overdueTasks overdue queue items.",
            ),
            assumptions = listOf("Evaluates project status flags alongside open overdue execution load."),
            recommendedIntervention = if (riskScore >= 0.5) "Unblock stalled project milestone and isolate a 30-min critical-path task today." else "Active projects are pacing within schedule.",
            calculatedAt = nowMillis,
        )
    }

    private fun scoreToRisk(score: Double): RiskLevel = when {
        score >= 0.8 -> RiskLevel.CRITICAL
        score >= 0.6 -> RiskLevel.HIGH
        score >= 0.35 -> RiskLevel.MODERATE
        else -> RiskLevel.LOW
    }

    private fun confidenceFromSamples(samples: Int, fullConfidenceThreshold: Int): Double =
        (0.2 + 0.75 * min(1.0, samples.toDouble() / max(1, fullConfidenceThreshold))).coerceIn(0.2, 0.95)

    private fun confidenceText(conf: Double, basis: String): String {
        val tier = when {
            conf >= 0.75 -> "High"
            conf >= 0.5 -> "Moderate"
            else -> "Low"
        }
        return "$tier (${(conf * 100).roundToInt()}% · $basis)"
    }
}

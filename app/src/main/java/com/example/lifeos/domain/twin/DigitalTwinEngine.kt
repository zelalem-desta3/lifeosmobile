package com.example.lifeos.domain.twin

import com.example.lifeos.domain.FeatureRecord
import com.example.lifeos.domain.Goal
import com.example.lifeos.domain.Habit
import com.example.lifeos.domain.HabitLog
import com.example.lifeos.domain.SkillItem
import com.example.lifeos.domain.TaskItem
import com.example.lifeos.domain.TwinAssumptions
import com.example.lifeos.domain.TwinMetricComparison
import com.example.lifeos.domain.TwinScenarioDomain
import com.example.lifeos.domain.TwinSimulationResult
import com.example.lifeos.domain.calculateFutureValue
import com.example.lifeos.domain.habitConsistencyPercent
import com.example.lifeos.domain.isClosedTask
import com.example.lifeos.domain.summarizeFinance
import com.example.lifeos.domain.summarizeWellbeing
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

object DigitalTwinEngine {

    fun computeBaselineAssumptions(
        goals: List<Goal>,
        tasks: List<TaskItem>,
        habits: List<Habit>,
        habitLogs: List<HabitLog>,
        focusSessions: List<FeatureRecord>,
        financeEntries: List<FeatureRecord>,
        wellbeingEntries: List<FeatureRecord>,
        skills: List<SkillItem> = emptyList(),
        nowMillis: Long = System.currentTimeMillis(),
    ): TwinAssumptions {
        val focus7d = focusSessions.filter { it.createdAt >= nowMillis - 7 * 86_400_000L }
            .sumOf { it.fields["minutes"]?.toIntOrNull() ?: 25 }
        val dailyDeep = max(0.5, (focus7d / 7.0) / 60.0)
        val wb = summarizeWellbeing(wellbeingEntries, 7, nowMillis)
        val fin = summarizeFinance(financeEntries)
        val todayDate = java.time.Instant.ofEpochMilli(nowMillis).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
        val activeHabits = habits.filter { it.active }
        val avgHabit = if (activeHabits.isNotEmpty()) {
            activeHabits.map { habitConsistencyPercent(it, habitLogs, 14, todayDate) }.average()
        } else 65.0
        val completedLast7 = tasks.count { it.status == "completed" && (it.completedAt ?: 0L) >= nowMillis - 7 * 86_400_000L }
        val gapHours = skills.sumOf { max(0, it.targetLevel - it.currentLevel) * 20 }.toDouble().takeIf { it > 0 } ?: 100.0
        val income = max(fin.totalIncome, 1500.0)
        val fixedExp = max(fin.totalExpenses * 0.7, 900.0)
        return TwinAssumptions(
            dailyDeepWorkHours = (dailyDeep * 10).roundToInt() / 10.0,
            dailyAdminHours = 1.5,
            sleepHours = wb.avgSleep ?: 7.0,
            weeklyTasksCapacity = max(8, completedLast7.coerceAtLeast(10)),
            startingSavings = max(0.0, fin.netCashFlow),
            monthlyContribution = max(100.0, fin.netCashFlow.coerceAtLeast(250.0)),
            annualReturnPct = 7.0,
            learningHoursPerWeek = max(2.0, (dailyDeep * 7.0 * 0.4 * 10).roundToInt() / 10.0),
            targetSkillGapHours = gapHours,
            habitAdherencePct = avgHabit.roundToInt().toDouble(),
            careerSalaryDeltaPct = 0.0,
            careerTransitionMonths = 12,
            horizonDays = 90,
            monthlyIncome = income.roundToInt().toDouble(),
            monthlyFixedExpenses = fixedExp.roundToInt().toDouble(),
            debtBalance = 0.0,
            debtAprPct = 6.5,
            goalPriorityWeight = 1.0,
        )
    }

    fun simulate(
        domain: TwinScenarioDomain,
        baseline: TwinAssumptions,
        alternative: TwinAssumptions,
        activeGoalsCount: Int,
        openTasksCount: Int,
    ): TwinSimulationResult {
        val horizonWeeks = max(1.0, alternative.horizonDays / 7.0)
        return when (domain) {
            TwinScenarioDomain.DAILY_TIME_ALLOCATION -> {
                val baseWeeklyDeep = baseline.dailyDeepWorkHours * 7.0
                val altWeeklyDeep = alternative.dailyDeepWorkHours * 7.0
                val baseHorizonHours = baseWeeklyDeep * horizonWeeks
                val altHorizonHours = altWeeklyDeep * horizonWeeks
                val burnoutRiskBase = burnoutIndex(baseline)
                val burnoutRiskAlt = burnoutIndex(alternative)
                TwinSimulationResult(
                    domain = domain,
                    summary = "Deep work shifts from ${fmt1(baseWeeklyDeep)}h/wk to ${fmt1(altWeeklyDeep)}h/wk over ${alternative.horizonDays} days.",
                    comparisons = listOf(
                        TwinMetricComparison("Horizon deep work", "${baseHorizonHours.roundToInt()}h", "${altHorizonHours.roundToInt()}h", deltaStr(altHorizonHours - baseHorizonHours, "h")),
                        TwinMetricComparison("Sleep recovery", "${fmt1(baseline.sleepHours)}h/nt", "${fmt1(alternative.sleepHours)}h/nt", deltaStr(alternative.sleepHours - baseline.sleepHours, "h")),
                        TwinMetricComparison("Burnout risk index", "$burnoutRiskBase%", "$burnoutRiskAlt%", deltaStr((burnoutRiskAlt - burnoutRiskBase).toDouble(), "%")),
                    ),
                    expectedOutcomes = listOf(
                        "Produces ${(altHorizonHours - baseHorizonHours).roundToInt()} net deep-work hours over ${alternative.horizonDays} days.",
                        if (alternative.sleepHours >= 7.5) "Protects cognitive recovery with >=7.5h sleep." else "Sleep below 7.5h compounds fatigue risk.",
                    ),
                    risks = buildList {
                        if (alternative.dailyDeepWorkHours + alternative.dailyAdminHours + alternative.sleepHours > 19.0) {
                            add("Over-scheduled day leaves <5h for meals, transit, and decompression.")
                        }
                        if (burnoutRiskAlt >= 60) add("Elevated burnout risk ($burnoutRiskAlt%) under high hours / low sleep.")
                    }.ifEmpty { listOf("Sustainable daily energy envelope.") },
                    uncertaintyRange = "±15% execution variance due to unplanned interruptions",
                    keyAssumptions = listOf(
                        "Deep work: ${fmt1(alternative.dailyDeepWorkHours)}h/d, Admin: ${fmt1(alternative.dailyAdminHours)}h/d, Sleep: ${fmt1(alternative.sleepHours)}h/nt",
                        "Horizon: ${alternative.horizonDays} days (does not modify actual records)",
                    ),
                )
            }

            TwinScenarioDomain.WEEKLY_SCHEDULE -> {
                val baseDone = (baseline.weeklyTasksCapacity * horizonWeeks).roundToInt()
                val altDone = (alternative.weeklyTasksCapacity * horizonWeeks).roundToInt()
                val backlogBase = max(0, openTasksCount - baseline.weeklyTasksCapacity)
                val backlogAlt = max(0, openTasksCount - alternative.weeklyTasksCapacity)
                TwinSimulationResult(
                    domain = domain,
                    summary = "Weekly throughput moves from ${baseline.weeklyTasksCapacity} to ${alternative.weeklyTasksCapacity} tasks/week.",
                    comparisons = listOf(
                        TwinMetricComparison("Tasks completed (${alternative.horizonDays}d)", "$baseDone", "$altDone", deltaStr((altDone - baseDone).toDouble(), "")),
                        TwinMetricComparison("Week-1 remaining backlog", "$backlogBase", "$backlogAlt", deltaStr((backlogAlt - backlogBase).toDouble(), "")),
                    ),
                    expectedOutcomes = listOf(
                        "Clears ${min(openTasksCount, alternative.weeklyTasksCapacity)} of $openTasksCount open tasks in week 1.",
                    ),
                    risks = if (alternative.weeklyTasksCapacity > 28) listOf("Throughput >28 tasks/wk often degrades task quality.") else listOf("Backlog clears steadily."),
                    uncertaintyRange = "±12% based on task size variability",
                    keyAssumptions = listOf("Open backlog: $openTasksCount tasks; weekly capacity: ${alternative.weeklyTasksCapacity} tasks/wk"),
                )
            }

            TwinScenarioDomain.FINANCIAL_GROWTH -> {
                val years = max(1, (alternative.horizonDays / 365.0).roundToInt().coerceIn(1, 50))
                val baseFv = calculateFutureValue(baseline.startingSavings, baseline.monthlyContribution, baseline.annualReturnPct, years)
                val altFv = calculateFutureValue(alternative.startingSavings, alternative.monthlyContribution, alternative.annualReturnPct, years)
                val conservativeFv = calculateFutureValue(alternative.startingSavings, alternative.monthlyContribution, max(0.0, alternative.annualReturnPct - 2.5), years)
                val optimisticFv = calculateFutureValue(alternative.startingSavings, alternative.monthlyContribution, min(30.0, alternative.annualReturnPct + 2.5), years)
                TwinSimulationResult(
                    domain = domain,
                    summary = "${years}-year projection reaches $${altFv.roundToInt()} vs $${baseFv.roundToInt()} baseline.",
                    comparisons = listOf(
                        TwinMetricComparison("Projected balance (${years}y)", "$${baseFv.roundToInt()}", "$${altFv.roundToInt()}", deltaStr(altFv - baseFv, "")),
                        TwinMetricComparison("Monthly contribution", "$${baseline.monthlyContribution.roundToInt()}", "$${alternative.monthlyContribution.roundToInt()}", deltaStr(alternative.monthlyContribution - baseline.monthlyContribution, "")),
                    ),
                    expectedOutcomes = listOf("Net wealth delta of $${(altFv - baseFv).roundToInt()} over $years year(s)."),
                    risks = listOf("Market return volatility (±2.5% band spans $${conservativeFv.roundToInt()} to $${optimisticFv.roundToInt()})."),
                    uncertaintyRange = "$${conservativeFv.roundToInt()} (p25) – $${optimisticFv.roundToInt()} (p75)",
                    keyAssumptions = listOf("Monthly compounding at ${fmt1(alternative.annualReturnPct)}%/yr, +$${alternative.monthlyContribution.roundToInt()}/mo"),
                )
            }

            TwinScenarioDomain.LEARNING_PROGRESS -> {
                val baseWeeks = (baseline.targetSkillGapHours / max(0.5, baseline.learningHoursPerWeek)).roundToInt()
                val altWeeks = (alternative.targetSkillGapHours / max(0.5, alternative.learningHoursPerWeek)).roundToInt()
                val hoursInHorizon = alternative.learningHoursPerWeek * horizonWeeks
                val pctCovered = ((hoursInHorizon / max(1.0, alternative.targetSkillGapHours)) * 100).coerceIn(0.0, 100.0).roundToInt()
                TwinSimulationResult(
                    domain = domain,
                    summary = "Skill gap (${alternative.targetSkillGapHours.roundToInt()}h) closes in ~$altWeeks weeks vs $baseWeeks weeks baseline.",
                    comparisons = listOf(
                        TwinMetricComparison("Weeks to close gap", "${baseWeeks}w", "${altWeeks}w", deltaStr((altWeeks - baseWeeks).toDouble(), "w")),
                        TwinMetricComparison("Gap closed in ${alternative.horizonDays}d", "${((baseline.learningHoursPerWeek * horizonWeeks / max(1.0, baseline.targetSkillGapHours)) * 100).coerceIn(0.0, 100.0).roundToInt()}%", "$pctCovered%", ""),
                    ),
                    expectedOutcomes = listOf("Accumulates ${hoursInHorizon.roundToInt()} deliberate practice hours in ${alternative.horizonDays} days."),
                    risks = if (alternative.learningHoursPerWeek > 15.0) listOf("Learning >15h/wk alongside full-time work risks retention decay.") else listOf("Spaced repetition schedule is sustainable."),
                    uncertaintyRange = "±20% depending on topic difficulty & recall retention",
                    keyAssumptions = listOf("Target gap: ${alternative.targetSkillGapHours.roundToInt()}h at ${fmt1(alternative.learningHoursPerWeek)}h/wk"),
                )
            }

            TwinScenarioDomain.GOAL_COMPLETION -> {
                val goalCount = max(1, activeGoalsCount)
                val baseHoursPerGoal = (baseline.dailyDeepWorkHours * 7.0) / goalCount
                val altHoursPerGoal = (alternative.dailyDeepWorkHours * 7.0) / goalCount
                val baseProb = min(96, (35 + baseHoursPerGoal * 8.0).roundToInt())
                val altProb = min(96, (35 + altHoursPerGoal * 8.0).roundToInt())
                TwinSimulationResult(
                    domain = domain,
                    summary = "Allocating ${fmt1(altHoursPerGoal)}h/wk per active goal lifts completion probability from $baseProb% to $altProb%.",
                    comparisons = listOf(
                        TwinMetricComparison("Hours/wk per active goal", "${fmt1(baseHoursPerGoal)}h", "${fmt1(altHoursPerGoal)}h", deltaStr(altHoursPerGoal - baseHoursPerGoal, "h")),
                        TwinMetricComparison("Completion forecast", "$baseProb%", "$altProb%", deltaStr((altProb - baseProb).toDouble(), "%")),
                    ),
                    expectedOutcomes = listOf("Each of your $goalCount active goal(s) receives ${fmt1(altHoursPerGoal * horizonWeeks)}h over ${alternative.horizonDays} days."),
                    risks = if (goalCount >= 4) listOf("Splitting focus across $goalCount simultaneous goals dilutes velocity.") else listOf("Portfolio focus is concentrated."),
                    uncertaintyRange = "±14% probability band",
                    keyAssumptions = listOf("$goalCount active goals, ${fmt1(alternative.dailyDeepWorkHours)}h/day deep work"),
                )
            }

            TwinScenarioDomain.HABIT_CONSISTENCY -> {
                val baseStreakScore = (1.0 + (baseline.habitAdherencePct / 100.0) * 0.015).pow(alternative.horizonDays.toDouble())
                val altStreakScore = (1.0 + (alternative.habitAdherencePct / 100.0) * 0.015).pow(alternative.horizonDays.toDouble())
                val baseDaysHit = (alternative.horizonDays * (baseline.habitAdherencePct / 100.0)).roundToInt()
                val altDaysHit = (alternative.horizonDays * (alternative.habitAdherencePct / 100.0)).roundToInt()
                TwinSimulationResult(
                    domain = domain,
                    summary = "${alternative.habitAdherencePct.roundToInt()}% adherence yields $altDaysHit habit completions over ${alternative.horizonDays} days (${fmt1(altStreakScore)}x compound index).",
                    comparisons = listOf(
                        TwinMetricComparison("Days completed", "$baseDaysHit d", "$altDaysHit d", deltaStr((altDaysHit - baseDaysHit).toDouble(), "d")),
                        TwinMetricComparison("Compound habit index", "${fmt1(baseStreakScore)}x", "${fmt1(altStreakScore)}x", deltaStr(altStreakScore - baseStreakScore, "x")),
                    ),
                    expectedOutcomes = listOf("Builds ${altDaysHit - baseDaysHit} additional completed ritual days without streak collapse."),
                    risks = if (alternative.habitAdherencePct > 95) listOf("Perfectionism (>95% target) can cause all-or-nothing drop-off; keep 2-minute fallbacks.") else listOf("Realistic consistency target with room for grace recovery."),
                    uncertaintyRange = "±8% adherence variance",
                    keyAssumptions = listOf("Daily compound factor 1.5% * adherence over ${alternative.horizonDays} days"),
                )
            }

            TwinScenarioDomain.ALTERNATIVE_CAREER_PATH -> {
                val baseAnnualized = baseline.monthlyContribution * 12.0 * 3.0
                val upsideMultiplier = 1.0 + (alternative.careerSalaryDeltaPct / 100.0)
                val transitionCostMonths = max(0, alternative.careerTransitionMonths)
                val activeEarningMonths = max(1, 36 - transitionCostMonths)
                val alt3YrSavings = (alternative.monthlyContribution * upsideMultiplier) * activeEarningMonths -
                    (alternative.learningHoursPerWeek * 4.0) // nominal upskilling effort index
                val readinessWeeks = (alternative.targetSkillGapHours / max(0.5, alternative.learningHoursPerWeek)).roundToInt()
                TwinSimulationResult(
                    domain = domain,
                    summary = "Transitioning with +${alternative.careerSalaryDeltaPct.roundToInt()}% compensation delta over ${alternative.careerTransitionMonths}mo transition yields ~$${alt3YrSavings.roundToInt()} 3-yr net savings impact.",
                    comparisons = listOf(
                        TwinMetricComparison("3-yr cumulative savings", "$${baseAnnualized.roundToInt()}", "$${alt3YrSavings.roundToInt()}", deltaStr(alt3YrSavings - baseAnnualized, "")),
                        TwinMetricComparison("Upskilling readiness", "${readinessWeeks}w", "${readinessWeeks}w @ ${fmt1(alternative.learningHoursPerWeek)}h/wk", ""),
                    ),
                    expectedOutcomes = listOf(
                        "Skill gap closes in ~$readinessWeeks weeks at ${fmt1(alternative.learningHoursPerWeek)}h/week.",
                        "Breaks even after transition ramp of $transitionCostMonths month(s).",
                    ),
                    risks = buildList {
                        if (transitionCostMonths >= 9) add("Long transition window ($transitionCostMonths mo) increases runway drawdown risk.")
                        if (alternative.startingSavings < alternative.monthlyContribution * 3) add("Build 3–6 months emergency buffer before switching roles.")
                    }.ifEmpty { listOf("Transition runway and upskilling pace are balanced.") },
                    uncertaintyRange = "±20% market compensation & hiring timeline variance",
                    keyAssumptions = listOf("Salary delta: +${alternative.careerSalaryDeltaPct.roundToInt()}%, Transition ramp: ${alternative.careerTransitionMonths}mo, Horizon: 36mo"),
                )
            }
        }
    }

    fun simulateScenarioPack(
        domain: TwinScenarioDomain,
        baseline: TwinAssumptions,
        userDefined: TwinAssumptions,
        activeGoalsCount: Int,
        openTasksCount: Int,
    ): com.example.lifeos.domain.TwinScenarioPack {
        val conservative = baseline.copy(
            dailyDeepWorkHours = max(1.0, baseline.dailyDeepWorkHours * 0.85),
            monthlyContribution = max(50.0, baseline.monthlyContribution * 0.75),
            learningHoursPerWeek = max(1.0, baseline.learningHoursPerWeek * 0.8),
            habitAdherencePct = max(45.0, baseline.habitAdherencePct - 10.0),
            weeklyTasksCapacity = max(5, (baseline.weeklyTasksCapacity * 0.8).roundToInt()),
        )
        val expected = baseline.copy(
            dailyDeepWorkHours = baseline.dailyDeepWorkHours * 1.1,
            monthlyContribution = baseline.monthlyContribution * 1.15,
            learningHoursPerWeek = baseline.learningHoursPerWeek * 1.15,
            habitAdherencePct = min(92.0, baseline.habitAdherencePct + 5.0),
            weeklyTasksCapacity = (baseline.weeklyTasksCapacity * 1.1).roundToInt(),
        )
        val ambitious = baseline.copy(
            dailyDeepWorkHours = min(7.0, baseline.dailyDeepWorkHours * 1.45),
            monthlyContribution = baseline.monthlyContribution * 1.5,
            learningHoursPerWeek = min(20.0, baseline.learningHoursPerWeek * 1.6),
            habitAdherencePct = min(98.0, baseline.habitAdherencePct + 12.0),
            weeklyTasksCapacity = min(35, (baseline.weeklyTasksCapacity * 1.35).roundToInt()),
        )

        val pairs = listOf(
            com.example.lifeos.domain.TwinScenarioTier.CONSERVATIVE to conservative,
            com.example.lifeos.domain.TwinScenarioTier.EXPECTED to expected,
            com.example.lifeos.domain.TwinScenarioTier.AMBITIOUS to ambitious,
            com.example.lifeos.domain.TwinScenarioTier.USER_DEFINED to userDefined,
        )
        val tiers = pairs.map { (tier, assumptions) ->
            val sim = simulate(domain, baseline, assumptions, activeGoalsCount, openTasksCount)
            val headline = sim.comparisons.firstOrNull()?.let { "${it.metricName}: ${it.alternativeValue}" } ?: sim.summary
            val riskSummary = sim.risks.firstOrNull() ?: "Balanced trajectory"
            com.example.lifeos.domain.TwinScenarioTierResult(
                tier = tier,
                headlineMetric = headline,
                riskSummary = riskSummary,
                result = sim,
            )
        }

        val netCash = userDefined.monthlyIncome - userDefined.monthlyFixedExpenses
        val monthlyDebtPay = max(50.0, max(netCash * 0.35, userDefined.monthlyContribution * 0.5))
        val debtMonths = estimatePayoffMonths(userDefined.debtBalance, userDefined.debtAprPct, monthlyDebtPay)

        val sensitivity = listOf(
            com.example.lifeos.domain.TwinSensitivityItem(
                parameter = "Daily Deep Work (${fmt1(userDefined.dailyDeepWorkHours)}h/d)",
                impactScore = (userDefined.dailyDeepWorkHours / 6.0).coerceIn(0.1, 1.0),
                directionNote = "High leverage on Goal Completion & Learning speed; >5h without sleep recovery raises burnout risk.",
            ),
            com.example.lifeos.domain.TwinSensitivityItem(
                parameter = "Net Monthly Surplus ($${netCash.roundToInt()}/mo)",
                impactScore = (max(0.0, netCash) / max(500.0, userDefined.monthlyIncome)).coerceIn(0.1, 1.0),
                directionNote = "Directly drives savings compounding and reduces debt payoff timeline to $debtMonths month(s).",
            ),
            com.example.lifeos.domain.TwinSensitivityItem(
                parameter = "Sleep Recovery (${fmt1(userDefined.sleepHours)}h/nt)",
                impactScore = ((userDefined.sleepHours - 5.0) / 4.0).coerceIn(0.1, 1.0),
                directionNote = "Controls burnout multiplier across all multi-week projections.",
            ),
        ).sortedByDescending { it.impactScore }

        return com.example.lifeos.domain.TwinScenarioPack(
            domain = domain,
            tiers = tiers,
            sensitivityDrivers = sensitivity,
            netMonthlyCashFlow = netCash,
            projectedDebtPayoffMonths = debtMonths,
        )
    }

    private fun estimatePayoffMonths(balance: Double, aprPct: Double, payment: Double): Int {
        if (balance <= 0.0) return 0
        var rem = balance
        val rate = (aprPct / 100.0) / 12.0
        var m = 0
        while (rem > 0.5 && m < 360) {
            rem = rem * (1.0 + rate) - payment
            m++
            if (m == 1 && rem >= balance) return 360
        }
        return m
    }

    private fun burnoutIndex(a: TwinAssumptions): Int {
        val load = (a.dailyDeepWorkHours + a.dailyAdminHours) * 8.0
        val sleepPenalty = max(0.0, (7.5 - a.sleepHours) * 18.0)
        return (load + sleepPenalty).roundToInt().coerceIn(5, 98)
    }

    private fun fmt1(v: Double): String = ((v * 10).roundToInt() / 10.0).toString()

    private fun deltaStr(delta: Double, unit: String): String {
        val rounded = (delta * 10).roundToInt() / 10.0
        val sign = if (rounded > 0) "+" else ""
        val num = if (rounded % 1.0 == 0.0) rounded.toInt().toString() else rounded.toString()
        return "$sign$num$unit"
    }

    data class ResourceAllocationSlice(
        val resource: String, // Time | Money | Attention | Energy
        val baselineBudget: String,
        val projectedLoad: String,
        val utilizationPct: Int,
        val feasibilityNote: String,
    )

    data class LearningPathComparison(
        val pathName: String,
        val weeksToTarget: Int,
        val weeklyHours: Double,
        val opportunityCostNote: String,
    )

    data class FourResourceAllocationReport(
        val slices: List<ResourceAllocationSlice>,
        val workloadFeasible: Boolean,
        val feasibilityVerdict: String,
        val opportunityCostSummary: String,
        val learningPaths: List<LearningPathComparison>,
        val longTermAlignmentPct: Int,
    )

    fun analyzeFourResourcesAndTradeoffs(
        baseline: TwinAssumptions,
        alternative: TwinAssumptions,
        activeGoalsCount: Int,
        openTasksCount: Int,
    ): FourResourceAllocationReport {
        val weeklyDeep = alternative.dailyDeepWorkHours * 7.0
        val weeklyAdmin = alternative.dailyAdminHours * 7.0
        val weeklySleep = alternative.sleepHours * 7.0
        val weeklyLearning = alternative.learningHoursPerWeek
        val committedHours = weeklyDeep + weeklyAdmin + weeklySleep + weeklyLearning + 21.0 // meals/hygiene/transit floor
        val timeUtilPct = ((committedHours / 168.0) * 100.0).roundToInt().coerceIn(5, 130)

        val moneyOut = alternative.monthlyFixedExpenses + alternative.monthlyContribution
        val moneyUtilPct = ((moneyOut / max(1.0, alternative.monthlyIncome)) * 100.0).roundToInt().coerceIn(5, 150)

        val attentionLoad = max(1, activeGoalsCount) * 18 + (if (openTasksCount > 15) 22 else openTasksCount) + (alternative.dailyAdminHours * 6).roundToInt()
        val attentionPct = attentionLoad.coerceIn(10, 120)

        val burnout = burnoutIndex(alternative)
        val sleepDeficitLoad = max(0.0, (7.5 - alternative.sleepHours) * 16.0).roundToInt()
        val energyLoadPct = ((burnout * 0.85).roundToInt() + sleepDeficitLoad).coerceIn(10, 130)

        val feasible = timeUtilPct <= 95 && moneyUtilPct <= 100 && attentionPct <= 90 && energyLoadPct <= 85
        val verdict = when {
            feasible -> "Feasible across Time, Money, Attention & Energy (${alternative.horizonDays}d horizon)."
            timeUtilPct > 95 -> "Time overcommitted ($timeUtilPct% of 168h/wk): trim admin or learning hours."
            moneyUtilPct > 100 -> "Cash-flow deficit ($moneyUtilPct%): reduce fixed burn or monthly contribution."
            attentionPct > 90 -> "Attention fragmentation ($attentionPct% across $activeGoalsCount goals): pause lower-priority work."
            else -> "Energy deficit ($energyLoadPct% strain): raise sleep or trim daily load."
        }

        val deepDeltaWeekly = (alternative.dailyDeepWorkHours - baseline.dailyDeepWorkHours) * 7.0
        val oppCost = buildString {
            append("Shifting ${fmt1(deepDeltaWeekly)}h/wk to deep work ")
            if (deepDeltaWeekly > 0) {
                append("trades ${fmt1(deepDeltaWeekly)}h/wk of discretionary/leisure time for ")
            } else {
                append("frees ${fmt1(-deepDeltaWeekly)}h/wk for recovery at a cost of ")
            }
            val netSavingsDelta = alternative.monthlyContribution - baseline.monthlyContribution
            append("${deltaStr(netSavingsDelta, "$/mo")} savings commitment.")
        }

        val intensiveWeeks = (alternative.targetSkillGapHours / max(1.0, alternative.learningHoursPerWeek * 1.5)).roundToInt()
        val balancedWeeks = (alternative.targetSkillGapHours / max(1.0, alternative.learningHoursPerWeek)).roundToInt()
        val steadyWeeks = (alternative.targetSkillGapHours / max(1.0, alternative.learningHoursPerWeek * 0.6)).roundToInt()
        val learningPaths = listOf(
            LearningPathComparison("Intensive Sprint", intensiveWeeks, ((alternative.learningHoursPerWeek * 1.5) * 10).roundToInt() / 10.0, "Fastest closure; reduces leisure/project margin."),
            LearningPathComparison("Balanced Path", balancedWeeks, ((alternative.learningHoursPerWeek) * 10).roundToInt() / 10.0, "Preserves daily habits & sleep recovery."),
            LearningPathComparison("Low-Burn Steady", steadyWeeks, ((alternative.learningHoursPerWeek * 0.6) * 10).roundToInt() / 10.0, "Lowest cognitive fatigue; slower promotion ramp."),
        )

        val alignment = (
            (if (feasible) 75 else 52) +
                ((alternative.goalPriorityWeight - 0.5) * 18.0).roundToInt() +
                (if (alternative.habitAdherencePct >= 80) 8 else 0)
            ).coerceIn(15, 100)

        return FourResourceAllocationReport(
            slices = listOf(
                ResourceAllocationSlice("Time", "168h/wk total", "${committedHours.roundToInt()}h/wk committed", timeUtilPct, if (timeUtilPct <= 90) "Margin intact" else "Tight schedule"),
                ResourceAllocationSlice("Money", "$${alternative.monthlyIncome.roundToInt()}/mo income", "$${moneyOut.roundToInt()}/mo allocated", moneyUtilPct, if (moneyUtilPct <= 95) "Positive buffer" else "Tight cash margin"),
                ResourceAllocationSlice("Attention", "$activeGoalsCount active goals", "$attentionPct% cognitive load", attentionPct, if (attentionPct <= 80) "Focused" else "Switch cost risk"),
                ResourceAllocationSlice("Energy", "${fmt1(alternative.sleepHours)}h sleep", "$burnout% burnout index", energyLoadPct, if (energyLoadPct <= 80) "Recoverable" else "Fatigue risk"),
            ),
            workloadFeasible = feasible,
            feasibilityVerdict = verdict,
            opportunityCostSummary = oppCost,
            learningPaths = learningPaths,
            longTermAlignmentPct = alignment,
        )
    }
}

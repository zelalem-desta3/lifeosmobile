package com.example.lifeos.domain.ai

import com.example.lifeos.data.db.ExecutionOutcomeEntity
import com.example.lifeos.domain.AutonomyState
import com.example.lifeos.domain.FeatureRecord
import com.example.lifeos.domain.Goal
import com.example.lifeos.domain.Habit
import com.example.lifeos.domain.HabitLog
import com.example.lifeos.domain.TaskItem
import com.example.lifeos.domain.isClosedTask
import com.example.lifeos.domain.isOverdue
import com.example.lifeos.domain.summarizeFinance
import com.example.lifeos.domain.summarizeWellbeing
import kotlin.math.roundToInt

data class ReasoningStep(
    val phase: String, // EVIDENCE | CONSTRAINT | SCENARIO_COMPARE | VERIFICATION
    val title: String,
    val detail: String,
    val passed: Boolean = true,
)

data class ReasoningOption(
    val label: String,
    val score: Int, // 0..100
    val tradeoff: String,
)

data class ReasoningTrace(
    val objective: String,
    val steps: List<ReasoningStep>,
    val comparedOptions: List<ReasoningOption>,
    val chosenStrategy: String,
    val constraintWarnings: List<String>,
    val confidencePct: Int,
    val generatedAt: Long,
) {
    fun formatSummaryBlock(): String = buildString {
        appendLine("REASONING TRACE ($confidencePct% confidence):")
        appendLine("- Chosen Strategy: $chosenStrategy")
        if (constraintWarnings.isNotEmpty()) {
            appendLine("- Active Constraints: ${constraintWarnings.joinToString("; ")}")
        }
        comparedOptions.take(2).forEach { opt ->
            appendLine("- Option [${opt.label}] score ${opt.score}/100: ${opt.tradeoff}")
        }
    }.trim()
}

object ReasoningEngine {

    fun reason(
        objective: String,
        goals: List<Goal>,
        tasks: List<TaskItem>,
        habits: List<Habit>,
        habitLogs: List<HabitLog>,
        wellbeingEntries: List<FeatureRecord>,
        financeEntries: List<FeatureRecord>,
        outcomes: List<ExecutionOutcomeEntity> = emptyList(),
        autonomyState: AutonomyState = AutonomyState(),
        dailyCapacityMinutes: Int = 180,
        nowMillis: Long = System.currentTimeMillis(),
    ): ReasoningTrace {
        val activeGoals = goals.filter { it.status == "active" }
        val openTasks = tasks.filter { !isClosedTask(it) }
        val overdue = openTasks.count { isOverdue(it, nowMillis) }
        val queuedMins = openTasks.sumOf { it.estimatedMinutes ?: 25 }
        val wb = summarizeWellbeing(wellbeingEntries, 7, nowMillis)
        val fin = summarizeFinance(financeEntries)
        val outcomeSummary = OutcomeLearningEngine.summarize(outcomes)

        val steps = mutableListOf<ReasoningStep>()
        val warnings = mutableListOf<String>()

        // Step 1: Evidence inspection
        steps += ReasoningStep(
            phase = "EVIDENCE",
            title = "Workspace Context Scan",
            detail = "${activeGoals.size} active goal(s), ${openTasks.size} open task(s) ($overdue overdue, ${queuedMins}m), ${habits.count { it.active }} active habit(s), ${outcomes.size} recorded outcome(s).",
            passed = true,
        )

        // Step 2: Capacity & Burnout Constraints
        val effectiveCap = if (wb.burnoutRisk) (dailyCapacityMinutes * 0.7).roundToInt() else dailyCapacityMinutes
        val overloaded = queuedMins > effectiveCap * 3
        if (wb.burnoutRisk) {
            warnings += "Burnout risk elevated — protective 70% daily capacity (${effectiveCap}m/day) applied."
        }
        if (overloaded) {
            warnings += "Open queue (${queuedMins}m) exceeds 3-day realistic capacity (${effectiveCap * 3}m)."
        }
        steps += ReasoningStep(
            phase = "CONSTRAINT",
            title = "Energy & Time Capacity Check",
            detail = "Effective cap ${effectiveCap}m/day; 3-day demand ${queuedMins}m.",
            passed = !overloaded && !wb.burnoutRisk,
        )

        // Step 3: Financial & Policy Constraints
        if (financeEntries.isNotEmpty() && fin.netCashFlow < 0) {
            warnings += "Negative cash flow (${fin.netCashFlow.roundToInt()} ${fin.currency}); avoid unbudgeted financial commitments."
        }
        if (autonomyState.emergencyStopped || autonomyState.globalPaused) {
            warnings += "Autonomy execution paused/stopped — propose actions only; zero autonomous writes."
        }
        steps += ReasoningStep(
            phase = "CONSTRAINT",
            title = "Financial & Autonomy Guardrails",
            detail = "Autonomy ${autonomyState.level.label}; financial/security/destructive changes confirmation-gated.",
            passed = !autonomyState.emergencyStopped,
        )

        // Step 4: Option Comparison
        val recoveryScore = (if (wb.burnoutRisk || overloaded) 88 else 64) + if (outcomeSummary.avgAdherencePct in 1..60) 6 else 0
        val sprintScore = if (wb.burnoutRisk || overloaded) 48 else 86
        val steadyScore = 76
        val options = listOf(
            ReasoningOption(
                label = "Recovery & Rescope",
                score = recoveryScore.coerceIn(0, 100),
                tradeoff = "Trim overdue queue and shrink habits to 2-min fallback until adherence stabilizes.",
            ),
            ReasoningOption(
                label = "Balanced Deep-Work Block",
                score = steadyScore,
                tradeoff = "Protect 1–2 high-leverage blocks aligned with top active goal while capping admin load.",
            ),
            ReasoningOption(
                label = "High-Intensity Sprint",
                score = sprintScore,
                tradeoff = "Maximum throughput on deadlines; risks burnout if sleep or overdue debt is high.",
            ),
        ).sortedByDescending { it.score }

        steps += ReasoningStep(
            phase = "SCENARIO_COMPARE",
            title = "Multi-Option Tradeoff Evaluation",
            detail = "Ranked ${options.size} strategies; top option '${options.first().label}' (${options.first().score}/100).",
            passed = true,
        )

        val chosen = options.first()
        steps += ReasoningStep(
            phase = "VERIFICATION",
            title = "Outcome Calibration & Action Plan",
            detail = if (outcomes.isEmpty()) {
                "No historical execution outcomes yet — applying conservative baseline assumptions."
            } else {
                "Calibrated using ${outcomes.size} prior execution outcomes (${outcomeSummary.avgAdherencePct}% avg adherence)."
            },
            passed = true,
        )

        val conf = (55 + (if (outcomes.size >= 5) 15 else outcomes.size * 3) + (if (wellbeingEntries.isNotEmpty()) 10 else 0) + (if (activeGoals.isNotEmpty()) 10 else 0))
            .coerceIn(45, 95)

        return ReasoningTrace(
            objective = objective,
            steps = steps,
            comparedOptions = options,
            chosenStrategy = "${chosen.label}: ${chosen.tradeoff}",
            constraintWarnings = warnings,
            confidencePct = conf,
            generatedAt = nowMillis,
        )
    }
}

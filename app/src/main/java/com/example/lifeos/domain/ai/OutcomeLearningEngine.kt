package com.example.lifeos.domain.ai

import com.example.lifeos.data.db.ExecutionOutcomeEntity
import java.util.UUID
import kotlin.math.roundToInt

data class OutcomeLearningSummary(
    val totalOutcomes: Int,
    val completionRatePct: Int,
    val avgAdherencePct: Int,
    val avgDeltaMinutes: Int,
    val weakDomains: List<String>,
    val adaptationAdvice: String,
)

object OutcomeLearningEngine {

    fun buildOutcome(
        planId: String = "",
        sourceType: String,
        domain: String,
        actionTitle: String,
        predictedSuccessProb: Double = 0.75,
        actualOutcome: String, // COMPLETED | PARTIAL | MISSED | DELAYED | CANCELLED
        deltaMinutes: Int = 0,
        reflectionNote: String = "",
        nowMillis: Long = System.currentTimeMillis(),
    ): ExecutionOutcomeEntity {
        val normOutcome = actualOutcome.trim().uppercase().ifBlank { "COMPLETED" }
        val adherence = when (normOutcome) {
            "COMPLETED" -> 1.0
            "PARTIAL" -> 0.65
            "DELAYED" -> 0.45
            "MISSED" -> 0.1
            "CANCELLED" -> 0.25
            else -> 0.5
        }
        return ExecutionOutcomeEntity(
            id = UUID.randomUUID().toString(),
            planId = planId,
            sourceType = sourceType,
            domain = domain.lowercase(),
            actionTitle = actionTitle.take(180),
            predictedSuccessProb = predictedSuccessProb.coerceIn(0.05, 0.99),
            actualOutcome = normOutcome,
            deltaMinutes = deltaMinutes,
            adherenceScore = adherence,
            reflectionNote = reflectionNote.take(280),
            createdAt = nowMillis,
        )
    }

    fun summarize(outcomes: List<ExecutionOutcomeEntity>): OutcomeLearningSummary {
        if (outcomes.isEmpty()) {
            return OutcomeLearningSummary(
                totalOutcomes = 0,
                completionRatePct = 0,
                avgAdherencePct = 0,
                avgDeltaMinutes = 0,
                weakDomains = emptyList(),
                adaptationAdvice = "No execution outcomes logged yet. Complete tasks, habits, or focus sprints to calibrate recommendations.",
            )
        }
        val completed = outcomes.count { it.actualOutcome == "COMPLETED" }
        val completionRate = ((completed.toDouble() / outcomes.size) * 100.0).roundToInt().coerceIn(0, 100)
        val avgAdherence = (outcomes.map { it.adherenceScore }.average() * 100.0).roundToInt().coerceIn(0, 100)
        val avgDelta = outcomes.map { it.deltaMinutes }.average().roundToInt()

        val weakDomains = outcomes.groupBy { it.domain }
            .filter { (_, items) -> items.size >= 2 && items.map { it.adherenceScore }.average() < 0.60 }
            .keys
            .sorted()

        val advice = buildString {
            when {
                avgAdherence < 55 -> append("Adherence is low ($avgAdherence%): split future recommendations into smaller 15–25m tasks and cap daily commitments.")
                avgAdherence < 80 -> append("Moderate adherence ($avgAdherence%): keep realistic time buffers and prioritize top 1–2 actions.")
                else -> append("Strong execution calibration ($avgAdherence% adherence across ${outcomes.size} outcomes).")
            }
            if (avgDelta > 15) {
                append(" Tasks run ~${avgDelta}m longer than estimated; inflate future time budgets by 25%.")
            }
            if (weakDomains.isNotEmpty()) {
                append(" Fragile domain(s): ${weakDomains.joinToString()}.")
            }
        }

        return OutcomeLearningSummary(
            totalOutcomes = outcomes.size,
            completionRatePct = completionRate,
            avgAdherencePct = avgAdherence,
            avgDeltaMinutes = avgDelta,
            weakDomains = weakDomains,
            adaptationAdvice = advice,
        )
    }

    fun formatPromptContext(outcomes: List<ExecutionOutcomeEntity>): String {
        val summary = summarize(outcomes)
        if (summary.totalOutcomes == 0) return ""
        return "OUTCOME LEARNING LOOP (${summary.totalOutcomes} logged actions, ${summary.completionRatePct}% completion, ${summary.avgAdherencePct}% adherence): ${summary.adaptationAdvice}"
    }
}

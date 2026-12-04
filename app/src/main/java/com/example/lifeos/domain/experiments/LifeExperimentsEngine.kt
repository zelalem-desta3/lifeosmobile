package com.example.lifeos.domain.experiments

import kotlinx.serialization.Serializable
import kotlin.math.abs
import kotlin.math.roundToInt

@Serializable
enum class ExperimentDomain(val label: String) {
    SLEEP("Sleep"),
    FOCUS("Focus"),
    HABIT("Habits"),
    PRODUCTIVITY("Productivity"),
    LEARNING("Learning"),
    WELLBEING("Wellbeing"),
    FINANCE("Finance"),
}

@Serializable
data class ExperimentObservation(
    val id: String,
    val dateKey: String,
    val measuredValue: Double,
    val adherencePct: Int = 100,
    val note: String = "",
    val recordedAt: Long = System.currentTimeMillis(),
)

@Serializable
data class LifeExperiment(
    val id: String,
    val title: String,
    val domain: ExperimentDomain,
    val hypothesis: String,
    val independentVariable: String,
    val dependentVariable: String,
    val baselineValue: Double,
    val targetValue: Double,
    val unit: String = "units",
    val durationDays: Int = 14,
    val startDate: String,
    val status: String = "ACTIVE", // ACTIVE | COMPLETED | PAUSED
    val observations: List<ExperimentObservation> = emptyList(),
    val decisionOutcome: String = "PENDING", // PENDING | ADOPTED | ITERATING | RETIRED
    val conclusionNote: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

data class ExperimentAnalysis(
    val sampleCount: Int,
    val meanValue: Double,
    val deltaFromBaseline: Double,
    val pctChange: Double,
    val targetGap: Double,
    val recommendedDecision: String,
    val summary: String,
)

object LifeExperimentsEngine {

    fun analyze(exp: LifeExperiment): ExperimentAnalysis {
        if (exp.observations.isEmpty()) {
            return ExperimentAnalysis(
                sampleCount = 0,
                meanValue = exp.baselineValue,
                deltaFromBaseline = 0.0,
                pctChange = 0.0,
                targetGap = exp.targetValue - exp.baselineValue,
                recommendedDecision = "GATHER_DATA",
                summary = "Log daily measurements (${exp.dependentVariable}) to compare against baseline ${fmt(exp.baselineValue)} ${exp.unit}.",
            )
        }

        val values = exp.observations.map { it.measuredValue }
        val mean = values.average()
        val delta = mean - exp.baselineValue
        val pct = if (abs(exp.baselineValue) > 1e-6) (delta / abs(exp.baselineValue)) * 100.0 else 0.0
        val desiredDirection = exp.targetValue - exp.baselineValue
        val movingRightWay = (desiredDirection >= 0 && delta > 0) || (desiredDirection < 0 && delta < 0)
        val reachedTarget = if (desiredDirection >= 0) mean >= exp.targetValue else mean <= exp.targetValue

        val decision = when {
            exp.observations.size < 3 -> "CONTINUE_MEASURING"
            reachedTarget -> "ADOPT_PROTOCOL"
            movingRightWay -> "KEEP_ITERATING"
            else -> "REVISE_OR_RETIRE"
        }

        val sign = if (delta >= 0) "+" else ""
        val summary = "Avg ${fmt(mean)} ${exp.unit} across ${values.size} day(s) ($sign${fmt(delta)} ${exp.unit} vs ${fmt(exp.baselineValue)} baseline, ${pct.roundToInt()}%)."
        return ExperimentAnalysis(
            sampleCount = values.size,
            meanValue = (mean * 100.0).roundToInt() / 100.0,
            deltaFromBaseline = (delta * 100.0).roundToInt() / 100.0,
            pctChange = (pct * 10.0).roundToInt() / 10.0,
            targetGap = ((exp.targetValue - mean) * 100.0).roundToInt() / 100.0,
            recommendedDecision = decision,
            summary = summary,
        )
    }

    private fun fmt(v: Double): String {
        val r = (v * 100.0).roundToInt() / 100.0
        return if (r % 1.0 == 0.0) r.toInt().toString() else r.toString()
    }
}

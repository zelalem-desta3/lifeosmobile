package com.example.lifeos.domain.lifex

import com.example.lifeos.domain.AutomationAction
import com.example.lifeos.domain.AutomationActionType
import com.example.lifeos.domain.AutomationCondition
import com.example.lifeos.domain.AutomationConditionType
import com.example.lifeos.domain.AutomationTemplateItem
import com.example.lifeos.domain.AutomationTriggerType
import com.example.lifeos.domain.DecisionArenaOutcome
import com.example.lifeos.domain.DecisionRecord
import com.example.lifeos.domain.LifeXFeatureFlag
import com.example.lifeos.domain.LifeXPluginSpec
import kotlin.math.roundToInt

object WealthAndDecisionArenaEngine {

    fun evaluateDecisionArena(decision: DecisionRecord): List<DecisionArenaOutcome> {
        val totalWeight = decision.criteria.sumOf { it.weight }.coerceAtLeast(1)
        return decision.options.map { opt ->
            val weightedSum = decision.criteria.sumOf { cr ->
                (opt.scores[cr.id] ?: 5) * cr.weight
            }
            val score = (weightedSum.toDouble() / totalWeight * 10.0) / 10.0
            val avgScore = score.coerceIn(1.0, 10.0)
            val confidence = ((avgScore / 10.0) * 75.0 + 18.0).roundToInt().coerceIn(30, 96)

            val bestCase = opt.note.takeIf { it.isNotBlank() }
                ?: "Strong upside aligned with ${decision.criteria.firstOrNull()?.name ?: "top criteria"}."
            val worstCase = if (opt.note.contains("risk", ignoreCase = true)) opt.note
                else "Execution friction if assumptions on ${opt.name} fail under stress."
            val reversibility = when {
                opt.note.contains("irreversible", ignoreCase = true) ||
                    opt.note.contains("lock", ignoreCase = true) -> "Low (Hard to reverse)"
                avgScore >= 7.0 -> "Moderate (Two-way adjustable)"
                else -> "High (Easy to pivot)"
            }
            val otherBest = decision.options.filter { it.id != opt.id }.maxOfOrNull { other ->
                val w = decision.criteria.sumOf { cr -> (other.scores[cr.id] ?: 5) * cr.weight }
                w.toDouble() / totalWeight
            } ?: 0.0

            val oppCost = if (otherBest > avgScore) {
                "Foregoes ${String.format("%.1f", otherBest - avgScore)} weighted score advantage vs. top alternative."
            } else {
                "Outscores next alternative by +${String.format("%.1f", avgScore - otherBest)}; minimal foregone upside."
            }

            DecisionArenaOutcome(
                optionId = opt.id,
                optionTitle = opt.name,
                weightedScore = (avgScore * 10).roundToInt() / 10.0,
                bestCase = bestCase,
                expectedCase = "Weighted fit ${String.format("%.1f", avgScore)}/10 across ${decision.criteria.size} criterion/criteria.",
                worstCase = worstCase,
                opportunityCost = oppCost,
                confidencePct = confidence,
                reversibility = reversibility,
            )
        }.sortedByDescending { it.weightedScore }
    }
}

object AutomationMarketplaceCatalog {

    val templates: List<AutomationTemplateItem> = listOf(
        AutomationTemplateItem(
            id = "tpl_task_followup",
            title = "Momentum Follow-Up Scheduler",
            category = "Productivity",
            description = "Automatically schedules a follow-up reflection reminder when a high-priority task is completed.",
            triggerType = AutomationTriggerType.TASK_COMPLETED,
            conditions = listOf(AutomationCondition(AutomationConditionType.PRIORITY_AT_LEAST, "high")),
            actions = listOf(
                AutomationAction(AutomationActionType.NOTIFY_USER, "Momentum Unlocked", "Great finish! Pick your next step."),
                AutomationAction(AutomationActionType.GENERATE_REPORT, "Completed high-priority execution", ""),
            ),
            requireApproval = false,
            cooldownMinutes = 60,
            recommendedReason = "Captures wins without manual overhead.",
        ),
        AutomationTemplateItem(
            id = "tpl_habit_recovery",
            title = "Gentle Habit Recovery Net",
            category = "Habits",
            description = "Suggests a 5-minute minimum action task if a cornerstone habit streak slips.",
            triggerType = AutomationTriggerType.HABIT_MISSED,
            conditions = emptyList(),
            actions = listOf(
                AutomationAction(AutomationActionType.CREATE_TASK, "5m Habit Recovery Reset", "today"),
                AutomationAction(AutomationActionType.NOTIFY_USER, "Gentle Reset Ready", "One tiny step restores momentum."),
            ),
            requireApproval = true,
            cooldownMinutes = 720,
            recommendedReason = "Eliminates all-or-nothing drop-offs.",
        ),
        AutomationTemplateItem(
            id = "tpl_focus_synthesis",
            title = "Deep Work Synthesis Capture",
            category = "Focus & Knowledge",
            description = "Prompts a Second Brain note capture right after a long deep-work sprint completes.",
            triggerType = AutomationTriggerType.FOCUS_SESSION_FINISHED,
            conditions = listOf(AutomationCondition(AutomationConditionType.AVAILABLE_TIME_AT_LEAST, "40")),
            actions = listOf(
                AutomationAction(AutomationActionType.CREATE_AI_BRIEFING, "Log 2-sentence takeaway from your focus block", ""),
            ),
            requireApproval = false,
            cooldownMinutes = 90,
            recommendedReason = "Turns deep work hours into durable reusable notes.",
        ),
        AutomationTemplateItem(
            id = "tpl_spend_guard",
            title = "Wealth Budget Guardrail",
            category = "Wealth",
            description = "Queues a review proposal when a single expense exceeds your configured threshold.",
            triggerType = AutomationTriggerType.NEW_FINANCIAL_TRANSACTION,
            conditions = listOf(AutomationCondition(AutomationConditionType.BUDGET_THRESHOLD_EXCEEDED, "200")),
            actions = listOf(
                AutomationAction(AutomationActionType.CREATE_AI_BRIEFING, "Review major expense vs. Wealth Builder mission", ""),
                AutomationAction(AutomationActionType.NOTIFY_USER, "Budget Guardrail", "Large expense logged — check runway."),
            ),
            requireApproval = true,
            cooldownMinutes = 360,
            recommendedReason = "Keeps spending aligned with Wealth Builder targets.",
        ),
        AutomationTemplateItem(
            id = "tpl_milestone_celebrate",
            title = "Goal Milestone Unblock Chain",
            category = "Strategy",
            description = "Creates a review & next-milestone planning task whenever a milestone is reached.",
            triggerType = AutomationTriggerType.GOAL_MILESTONE_REACHED,
            conditions = emptyList(),
            actions = listOf(
                AutomationAction(AutomationActionType.CREATE_TASK, "Define next milestone deliverable", "tomorrow"),
                AutomationAction(AutomationActionType.NOTIFY_USER, "Milestone Reached", "Next milestone queued for review."),
            ),
            requireApproval = false,
            cooldownMinutes = 120,
            recommendedReason = "Prevents post-milestone stall.",
        ),
        AutomationTemplateItem(
            id = "tpl_important_email_triage",
            title = "Important Email Action Extractor",
            category = "Communications",
            description = "Proposes a Planner task and alerts you whenever an urgent or deadline-bearing email arrives.",
            triggerType = AutomationTriggerType.IMPORTANT_EMAIL_RECEIVED,
            conditions = listOf(AutomationCondition(AutomationConditionType.PRIORITY_AT_LEAST, "high")),
            actions = listOf(
                AutomationAction(AutomationActionType.ANALYZE_EMAIL_AND_PROPOSE, "Review & schedule email action", "", "high"),
                AutomationAction(AutomationActionType.NOTIFY_USER, "Important Email Triaged", "Review proposed action in Coach or Integrations Center."),
            ),
            requireApproval = true,
            cooldownMinutes = 30,
            recommendedReason = "Turns urgent inbox threads into verified actions without clutter.",
        ),
    )
}

object LifeXPluginRegistry {
    val plugins: List<LifeXPluginSpec> = LifeXFeatureFlag.entries.map { flag ->
        LifeXPluginSpec(
            id = "plugin_${flag.key}",
            flag = flag,
            title = flag.title,
            version = "10.1.0",
            capabilities = listOf(flag.phaseGroup, "Room Store", "Rollback Safe"),
            offlineCapable = true,
        )
    }
}

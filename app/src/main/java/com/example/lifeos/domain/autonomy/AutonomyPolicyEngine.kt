package com.example.lifeos.domain.autonomy

import com.example.lifeos.domain.AutonomyLevel
import com.example.lifeos.domain.AutonomyState

enum class AutonomyDecisionStatus {
    ALLOW_AUTOMATIC,
    REQUIRE_CONFIRMATION,
    BLOCKED_PAUSED_OR_STOPPED,
}

enum class AutonomyActionRisk {
    READ_ONLY,
    LOW_RISK_BRIEFING,
    TASK_RESCHEDULE,
    HABIT_RECOVERY,
    SAFE_WORKFLOW,
    GOAL_OR_MAJOR_CREATE,
    FINANCIAL,
    SECURITY_OR_VAULT,
    DESTRUCTIVE,
}

data class AutonomyDecision(
    val status: AutonomyDecisionStatus,
    val reason: String,
) {
    val canExecuteAutomatically: Boolean get() = status == AutonomyDecisionStatus.ALLOW_AUTOMATIC
}

object AutonomyPolicyEngine {

    fun classifyToolRisk(toolId: String): AutonomyActionRisk = when {
        toolId.startsWith("finance.log") || toolId.contains("budget") || toolId.contains("debt") -> AutonomyActionRisk.FINANCIAL
        toolId.contains("security") || toolId.contains("wipe") || toolId.contains("secret") -> AutonomyActionRisk.SECURITY_OR_VAULT
        toolId.contains("delete") || toolId.contains("wipe") -> AutonomyActionRisk.DESTRUCTIVE
        toolId == "goal.create" || toolId == "milestone.create" -> AutonomyActionRisk.GOAL_OR_MAJOR_CREATE
        toolId == "focus.start" || toolId == "task.create" || toolId == "task.complete" -> AutonomyActionRisk.SAFE_WORKFLOW
        toolId == "habit.checkin" -> AutonomyActionRisk.HABIT_RECOVERY
        toolId == "note.create" || toolId == "wellbeing.log" || toolId == "checkin.log" || toolId == "memory.save" || toolId == "knowledge.link" -> AutonomyActionRisk.SAFE_WORKFLOW
        else -> AutonomyActionRisk.READ_ONLY
    }

    fun evaluate(
        state: AutonomyState,
        risk: AutonomyActionRisk,
        explicitUserConfirmed: Boolean = false,
        callerIsAutonomousBackground: Boolean = false,
    ): AutonomyDecision {
        // Emergency Stop blocks ALL autonomous actions immediately
        if (state.emergencyStopped) {
            return if (risk == AutonomyActionRisk.READ_ONLY && !callerIsAutonomousBackground) {
                AutonomyDecision(AutonomyDecisionStatus.ALLOW_AUTOMATIC, "Read-only inspection permitted.")
            } else {
                AutonomyDecision(
                    AutonomyDecisionStatus.BLOCKED_PAUSED_OR_STOPPED,
                    "Emergency Stop active — all autonomous actions & background executions are halted.",
                )
            }
        }

        // Global Pause halts autonomous background/AI write actions while allowing manual UI actions when confirmed
        if (state.globalPaused && callerIsAutonomousBackground) {
            return AutonomyDecision(
                AutonomyDecisionStatus.BLOCKED_PAUSED_OR_STOPPED,
                "Global Autonomy Pause active — action deferred until resumed.",
            )
        }

        // Hard safety gates: critical/financial/security/destructive/goal-creation always require explicit confirmation
        when (risk) {
            AutonomyActionRisk.FINANCIAL -> {
                return if (explicitUserConfirmed || !state.requireConfirmFinancial) {
                    AutonomyDecision(AutonomyDecisionStatus.ALLOW_AUTOMATIC, "Financial action confirmed by user.")
                } else {
                    AutonomyDecision(AutonomyDecisionStatus.REQUIRE_CONFIRMATION, "Financial changes always require explicit confirmation.")
                }
            }
            AutonomyActionRisk.SECURITY_OR_VAULT -> {
                return if (explicitUserConfirmed) {
                    AutonomyDecision(AutonomyDecisionStatus.ALLOW_AUTOMATIC, "Security change confirmed by user.")
                } else {
                    AutonomyDecision(AutonomyDecisionStatus.REQUIRE_CONFIRMATION, "Security and privacy settings require explicit confirmation.")
                }
            }
            AutonomyActionRisk.DESTRUCTIVE -> {
                return if (explicitUserConfirmed) {
                    AutonomyDecision(AutonomyDecisionStatus.ALLOW_AUTOMATIC, "Destructive action confirmed by user.")
                } else {
                    AutonomyDecision(AutonomyDecisionStatus.REQUIRE_CONFIRMATION, "Destructive modifications require explicit confirmation.")
                }
            }
            AutonomyActionRisk.GOAL_OR_MAJOR_CREATE -> {
                return if (explicitUserConfirmed) {
                    AutonomyDecision(AutonomyDecisionStatus.ALLOW_AUTOMATIC, "Goal change confirmed by user.")
                } else {
                    AutonomyDecision(AutonomyDecisionStatus.REQUIRE_CONFIRMATION, "Goal & major milestone creation require explicit confirmation.")
                }
            }
            AutonomyActionRisk.READ_ONLY -> {
                return AutonomyDecision(AutonomyDecisionStatus.ALLOW_AUTOMATIC, "Read-only query allowed.")
            }
            else -> Unit
        }

        if (explicitUserConfirmed) {
            return AutonomyDecision(AutonomyDecisionStatus.ALLOW_AUTOMATIC, "Explicitly confirmed by user.")
        }

        return when (state.level) {
            AutonomyLevel.LEVEL_0_OBSERVE -> AutonomyDecision(
                AutonomyDecisionStatus.REQUIRE_CONFIRMATION,
                "Autonomy L0 (Observe Only): action must be triggered or confirmed manually.",
            )
            AutonomyLevel.LEVEL_1_ASSIST -> AutonomyDecision(
                AutonomyDecisionStatus.REQUIRE_CONFIRMATION,
                "Autonomy L1 (Assist): queued as suggestion pending your approval.",
            )
            AutonomyLevel.LEVEL_2_SAFE_EXECUTION -> {
                val allowed = (risk == AutonomyActionRisk.LOW_RISK_BRIEFING && state.allowBriefingAutoRun) ||
                    (risk == AutonomyActionRisk.TASK_RESCHEDULE && state.allowTaskReschedule)
                if (allowed) {
                    AutonomyDecision(AutonomyDecisionStatus.ALLOW_AUTOMATIC, "Permitted under L2 Bounded Safe Execution.")
                } else {
                    AutonomyDecision(AutonomyDecisionStatus.REQUIRE_CONFIRMATION, "Outside L2 scope — confirmation required.")
                }
            }
            AutonomyLevel.LEVEL_3_PROACTIVE_PLANNING -> {
                val allowed = (risk == AutonomyActionRisk.LOW_RISK_BRIEFING && state.allowBriefingAutoRun) ||
                    (risk == AutonomyActionRisk.TASK_RESCHEDULE && state.allowTaskReschedule) ||
                    (risk == AutonomyActionRisk.HABIT_RECOVERY && state.allowHabitRecovery)
                if (allowed) {
                    AutonomyDecision(AutonomyDecisionStatus.ALLOW_AUTOMATIC, "Permitted under L3 Proactive Planning.")
                } else {
                    AutonomyDecision(AutonomyDecisionStatus.REQUIRE_CONFIRMATION, "Workflow action requires L4 or explicit confirmation.")
                }
            }
            AutonomyLevel.LEVEL_4_BOUNDED_WORKFLOWS -> {
                if (state.globalPaused) {
                    AutonomyDecision(AutonomyDecisionStatus.BLOCKED_PAUSED_OR_STOPPED, "Global Autonomy Pause active.")
                } else {
                    AutonomyDecision(AutonomyDecisionStatus.ALLOW_AUTOMATIC, "Permitted within L4 Bounded Workflows.")
                }
            }
        }
    }
}

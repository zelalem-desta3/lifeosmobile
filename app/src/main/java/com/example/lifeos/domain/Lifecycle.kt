package com.example.lifeos.domain

enum class StageKey {
    GOAL, MILESTONE, TASK, EXECUTION, EVIDENCE, PROGRESS, REVIEW, RECOVERY, REMINDER
}

enum class StageState {
    DONE, ACTIVE, ATTENTION, EMPTY
}

data class LifecycleStage(
    val key: StageKey,
    val label: String,
    val state: StageState,
    val metric: String,
    val hint: String,
    val cta: String,
)

fun computeStages(
    goal: Goal,
    milestones: List<Milestone>,
    tasks: List<TaskItem>,
    evidenceCount: Int,
    checkinCount: Int,
    checkinStreak: Int,
    diagnosisHealthy: Boolean?,
    reminderCount: Int,
    reviewCount: Int,
    nowMillis: Long = System.currentTimeMillis(),
): List<LifecycleStage> {
    val doneMilestones = milestones.count { it.completed }
    val completedTasks = tasks.count { it.status == "completed" }
    val openTasks = tasks.count { !isClosedTask(it) }
    val overdueCount = tasks.count { isOverdue(it, nowMillis) }
    val goalDefined = !goal.outcome?.description.isNullOrBlank() && !goal.targetDate.isNullOrBlank()

    return listOf(
        LifecycleStage(
            key = StageKey.GOAL,
            label = "Goal",
            state = if (goalDefined) StageState.DONE else StageState.ATTENTION,
            metric = if (goalDefined) "Defined" else "Incomplete",
            hint = if (goalDefined) "Outcome and target date are set." else "Write an observable outcome and a target date.",
            cta = "Define outcome",
        ),
        LifecycleStage(
            key = StageKey.MILESTONE,
            label = "Milestones",
            state = when {
                milestones.isEmpty() -> StageState.EMPTY
                doneMilestones == milestones.size -> StageState.DONE
                else -> StageState.ACTIVE
            },
            metric = if (milestones.isNotEmpty()) "$doneMilestones/${milestones.size}" else "None",
            hint = if (milestones.isNotEmpty()) "Checkpoints that prove you are on the path." else "Add 2–5 verifiable checkpoints.",
            cta = "Add milestone",
        ),
        LifecycleStage(
            key = StageKey.TASK,
            label = "Tasks",
            state = when {
                tasks.isEmpty() -> StageState.EMPTY
                openTasks == 0 -> StageState.DONE
                else -> StageState.ACTIVE
            },
            metric = if (tasks.isNotEmpty()) "$openTasks open" else "None",
            hint = if (tasks.isNotEmpty()) "Concrete actions under each milestone." else "Break the first milestone into actions under 60 minutes.",
            cta = "Add task",
        ),
        LifecycleStage(
            key = StageKey.EXECUTION,
            label = "Execution",
            state = when {
                tasks.isEmpty() -> StageState.EMPTY
                overdueCount > 0 -> StageState.ATTENTION
                completedTasks == tasks.size -> StageState.DONE
                else -> StageState.ACTIVE
            },
            metric = if (tasks.isNotEmpty()) "$completedTasks/${tasks.size} done" else " - ",
            hint = if (overdueCount > 0) {
                "$overdueCount overdue task${if (overdueCount == 1) " needs" else "s need"} a decision."
            } else {
                "Completion of tasks is activity, not proof of outcome."
            },
            cta = if (overdueCount > 0) "Review overdue" else "Open tasks",
        ),
        LifecycleStage(
            key = StageKey.EVIDENCE,
            label = "Evidence",
            state = if (evidenceCount == 0) StageState.EMPTY else StageState.DONE,
            metric = if (evidenceCount > 0) "$evidenceCount item${if (evidenceCount == 1) "" else "s"}" else "None",
            hint = if (evidenceCount > 0) "Measured values, links and notes that support progress." else "Record the first measurement or proof.",
            cta = "Log evidence",
        ),
        LifecycleStage(
            key = StageKey.PROGRESS,
            label = "Progress",
            state = if (checkinCount == 0 && evidenceCount == 0) StageState.EMPTY else StageState.ACTIVE,
            metric = if (checkinStreak > 0) "$checkinStreak-day streak" else "$checkinCount check-in${if (checkinCount == 1) "" else "s"}",
            hint = "Measured outcome plus daily check-ins.",
            cta = "Check in today",
        ),
        LifecycleStage(
            key = StageKey.REVIEW,
            label = "AI review",
            state = if (reviewCount > 0) StageState.DONE else StageState.EMPTY,
            metric = if (reviewCount > 0) "$reviewCount review${if (reviewCount == 1) "" else "s"}" else "None yet",
            hint = "Weekly review and coach analysis of this goal.",
            cta = "Ask the coach",
        ),
        LifecycleStage(
            key = StageKey.RECOVERY,
            label = "Recovery",
            state = when (diagnosisHealthy) {
                null -> StageState.EMPTY
                true -> StageState.DONE
                false -> StageState.ATTENTION
            },
            metric = when (diagnosisHealthy) {
                null -> "Checking"
                true -> "Healthy"
                false -> "Needs action"
            },
            hint = if (diagnosisHealthy == false) "A recovery plan is available - preview before applying." else "No recovery needed right now.",
            cta = "Review recovery",
        ),
        LifecycleStage(
            key = StageKey.REMINDER,
            label = "Reminders",
            state = if (reminderCount > 0) StageState.DONE else StageState.EMPTY,
            metric = if (reminderCount > 0) "$reminderCount set" else "None",
            hint = if (reminderCount > 0) "Scheduled nudges tied to this goal." else "Schedule a nudge so the plan survives busy days.",
            cta = "Add reminder",
        ),
    )
}

fun nextLifecycleStep(stages: List<LifecycleStage>, goalStatus: String): LifecycleStage? {
    if (goalStatus in setOf("completed", "archived", "cancelled")) return null
    return stages.firstOrNull { it.state == StageState.ATTENTION } ?: stages.firstOrNull { it.state == StageState.EMPTY }
}

fun lifecycleCompletion(stages: List<LifecycleStage>): Int {
    if (stages.isEmpty()) return 0
    return kotlin.math.round((stages.count { it.state == StageState.DONE }.toDouble() / stages.size) * 100.0).toInt()
}

package com.example.lifeos.ui.viewmodel

import com.example.lifeos.data.db.LifeosReliability
import com.example.lifeos.data.db.LifeosStore
import com.example.lifeos.domain.AiProposal
import com.example.lifeos.domain.Checkin
import com.example.lifeos.domain.CoachFormat
import com.example.lifeos.domain.Goal
import com.example.lifeos.domain.Habit
import com.example.lifeos.domain.Milestone
import com.example.lifeos.domain.SchedulePreferences
import com.example.lifeos.domain.SmartScheduler
import com.example.lifeos.domain.TaskItem
import com.example.lifeos.domain.WellbeingSummary
import com.example.lifeos.domain.todayDateKey
import java.time.LocalDate
import java.util.UUID

object LifeosAiDelegate {
    suspend fun executeProposalTransactionally(
        store: LifeosStore,
        proposal: AiProposal,
        goals: List<Goal>,
        milestones: List<Milestone>,
        tasks: List<TaskItem>,
        habits: List<Habit>,
        wellbeingSummary: WellbeingSummary,
        schedulePrefs: SchedulePreferences,
    ): Result<String> {
        val validated = CoachFormat.validateProposal(proposal)
        if (!validated.isValid) {
            return Result.failure(IllegalArgumentException(validated.validationErrors.joinToString("; ")))
        }
        val existingProposals = store.list<AiProposal>("ai_proposals")
        val currentStored = existingProposals.firstOrNull { it.id == validated.id }
        if (currentStored?.status == "APPROVED") {
            return Result.failure(IllegalStateException("Proposal was already approved and executed."))
        }
        if (validated.dedupKey.isNotBlank() &&
            existingProposals.any { it.id != validated.id && it.status == "APPROVED" && it.dedupKey == validated.dedupKey }
        ) {
            return Result.failure(IllegalStateException("Duplicate execution blocked (${validated.title})."))
        }

        val cleanTitle = validated.title.trim()
        val summary: String = when (validated.actionType) {
            "CREATE_GOAL" -> {
                val dup = goals.firstOrNull { it.title.equals(cleanTitle, ignoreCase = true) && it.status == "active" }
                if (dup != null) {
                    return Result.failure(IllegalStateException("An active goal named \"$cleanTitle\" already exists."))
                }
                val goal = Goal(
                    id = UUID.randomUUID().toString(),
                    title = cleanTitle,
                    description = validated.explanation.takeIf { it.isNotBlank() },
                    category = validated.category.ifBlank { "personal" },
                    priority = validated.priority.ifBlank { "medium" },
                    targetDate = validated.targetDate?.takeIf { it.isNotBlank() },
                )
                store.put("goals", goal.id, goal)
                "Created goal \"$cleanTitle\""
            }
            "CREATE_MILESTONE" -> {
                val targetGoalId = validated.goalId?.takeIf { id -> goals.any { it.id == id } }
                    ?: goals.firstOrNull { it.status == "active" }?.id
                    ?: return Result.failure(IllegalStateException("Create or select an active goal before adding a milestone."))
                val m = Milestone(
                    id = UUID.randomUUID().toString(),
                    goalId = targetGoalId,
                    title = cleanTitle,
                    targetDate = (validated.targetDate ?: validated.dueDate)?.takeIf { it.isNotBlank() },
                )
                store.put("milestones", m.id, m)
                "Added milestone \"$cleanTitle\""
            }
            "CREATE_HABIT" -> {
                val days = if (validated.journeyDays in listOf(21, 42, 63)) validated.journeyDays else 21
                val h = Habit(
                    id = UUID.randomUUID().toString(),
                    title = cleanTitle,
                    why = validated.explanation.takeIf { it.isNotBlank() },
                    minimumAction = validated.minimumAction?.takeIf { it.isNotBlank() },
                    cadence = validated.cadence.ifBlank { "daily" },
                    startedAt = todayDateKey(),
                    journeyDays = days,
                    active = true,
                )
                store.put("habits", h.id, h)
                "Created $days-day habit \"$cleanTitle\""
            }
            "RESCHEDULE_TASKS" -> {
                val plan = SmartScheduler.buildSmartSchedule(tasks, goals, milestones, habits, wellbeingSummary, schedulePrefs)
                var count = 0
                plan.changesToApply.forEach { ch ->
                    store.get<TaskItem>(ch.taskId)?.let { t ->
                        if (!t.isManualSchedule) {
                            store.put("tasks", t.id, t.copy(dueAt = ch.newDueDate, scheduledStartHour = ch.newStartHour), t.createdAt)
                            count++
                        }
                    }
                }
                "Rescheduled $count task${if (count == 1) "" else "s"} using Smart Scheduler"
            }
            "BUILD_DAILY_SCHEDULE" -> {
                var added = 0
                validated.tasksBatch.forEach { spec ->
                    if (spec.title.isNotBlank()) {
                        val t = TaskItem(
                            id = UUID.randomUUID().toString(),
                            title = spec.title.trim(),
                            goalId = validated.goalId,
                            priority = spec.priority.ifBlank { validated.priority },
                            dueAt = spec.dueDate ?: todayDateKey(),
                            estimatedMinutes = spec.estimatedMinutes ?: validated.estimatedMinutes ?: 30,
                            scheduledStartHour = spec.startHour,
                        )
                        store.put("tasks", t.id, t)
                        added++
                    }
                }
                val plan = SmartScheduler.buildSmartSchedule(tasks, goals, milestones, habits, wellbeingSummary, schedulePrefs)
                var adjusted = 0
                plan.changesToApply.filter { it.newDueDate == todayDateKey() }.forEach { ch ->
                    store.get<TaskItem>(ch.taskId)?.let { t ->
                        if (!t.isManualSchedule) {
                            store.put("tasks", t.id, t.copy(dueAt = ch.newDueDate, scheduledStartHour = ch.newStartHour), t.createdAt)
                            adjusted++
                        }
                    }
                }
                "Built today's schedule ($added new, $adjusted aligned)"
            }
            "GENERATE_WEEKLY_PLAN" -> {
                val specs = validated.tasksBatch.ifEmpty {
                    listOf(com.example.lifeos.domain.AiProposalTaskSpec(cleanTitle, validated.priority, validated.dueDate, validated.estimatedMinutes ?: 45))
                }
                val baseDate = LocalDate.now()
                specs.forEachIndexed { i, spec ->
                    val targetDay = spec.dueDate ?: baseDate.plusDays((i % 7).toLong()).toString()
                    val t = TaskItem(
                        id = UUID.randomUUID().toString(),
                        title = spec.title.trim(),
                        goalId = validated.goalId,
                        priority = spec.priority.ifBlank { validated.priority },
                        dueAt = targetDay,
                        estimatedMinutes = spec.estimatedMinutes ?: 30,
                        scheduledStartHour = spec.startHour,
                    )
                    store.put("tasks", t.id, t)
                }
                "Generated weekly plan with ${specs.size} scheduled actions"
            }
            "RECOMMEND_GOAL_ADJUSTMENT" -> {
                val targetGoal = validated.goalId?.let { id -> goals.firstOrNull { it.id == id } }
                    ?: goals.firstOrNull { it.status == "active" }
                    ?: return Result.failure(IllegalStateException("No matching goal found to adjust."))
                val nextStatus = validated.recommendedStatus?.takeIf { it in listOf("active", "paused", "completed", "archived") } ?: targetGoal.status
                val nextTargetDate = validated.targetDate?.takeIf { it.isNotBlank() } ?: targetGoal.targetDate
                store.put("goals", targetGoal.id, targetGoal.copy(status = nextStatus, targetDate = nextTargetDate), targetGoal.createdAt)
                val ch = Checkin(
                    id = UUID.randomUUID().toString(),
                    goalId = targetGoal.id,
                    dateKey = todayDateKey(),
                    status = "on_track",
                    nextAction = validated.explanation.ifBlank { cleanTitle },
                )
                store.put("checkins", ch.id, ch)
                "Adjusted goal \"${targetGoal.title}\" (status=$nextStatus)"
            }
            else -> {
                // CREATE_TASKS
                val specs = validated.tasksBatch.ifEmpty {
                    listOf(com.example.lifeos.domain.AiProposalTaskSpec(cleanTitle, validated.priority, validated.dueDate ?: todayDateKey(), validated.estimatedMinutes))
                }
                specs.forEach { spec ->
                    val t = TaskItem(
                        id = UUID.randomUUID().toString(),
                        title = spec.title.trim(),
                        goalId = validated.goalId,
                        priority = spec.priority.ifBlank { validated.priority },
                        dueAt = spec.dueDate ?: validated.dueDate ?: todayDateKey(),
                        estimatedMinutes = spec.estimatedMinutes ?: validated.estimatedMinutes,
                        scheduledStartHour = spec.startHour,
                    )
                    store.put("tasks", t.id, t)
                }
                if (specs.size == 1) "Created task \"${specs.first().title}\"" else "Created ${specs.size} tasks in Planner"
            }
        }

        store.put(
            "ai_proposals",
            validated.id,
            validated.copy(status = "APPROVED", updatedAt = System.currentTimeMillis()),
            currentStored?.createdAt ?: validated.createdAt.takeIf { it > 0L },
        )
        LifeosReliability.logAudit(store.dao, "ai_proposal", "info", "Approved ${validated.actionType}: $summary")
        return Result.success(summary)
    }
}

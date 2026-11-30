package com.example.lifeos.domain.achievement

import com.example.lifeos.data.db.AchievementRecordEntity
import com.example.lifeos.domain.AchievementCatalogItem
import com.example.lifeos.domain.AchievementDashboardState
import com.example.lifeos.domain.ChallengeProgress
import com.example.lifeos.domain.FeatureRecord
import com.example.lifeos.domain.Goal
import com.example.lifeos.domain.Habit
import com.example.lifeos.domain.HabitLog
import com.example.lifeos.domain.Milestone
import com.example.lifeos.domain.PersonalRecordsSummary
import com.example.lifeos.domain.TaskItem
import com.example.lifeos.domain.computeDailyVictoryScore
import com.example.lifeos.domain.dateKeyFromMillis
import com.example.lifeos.domain.habitStreaks
import com.example.lifeos.domain.isHabitDelayed
import com.example.lifeos.domain.isOverdue
import com.example.lifeos.domain.todayDateKey
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.sqrt

object AchievementEngine {
    private const val DAY_MS = 86_400_000L
    private const val MAX_TASK_XP_PER_DAY = 5 // Anti-overwork & anti-spam cap

    data class ComputedAchievements(
        val dashboard: AchievementDashboardState,
        val newlyUnlocked: List<AchievementRecordEntity>,
    )

    fun evaluate(
        goals: List<Goal>,
        milestones: List<Milestone>,
        tasks: List<TaskItem>,
        habits: List<Habit>,
        habitLogs: List<HabitLog>,
        focusSessions: List<FeatureRecord>,
        existingUnlocked: List<AchievementRecordEntity>,
        nowMillis: Long = System.currentTimeMillis(),
    ): ComputedAchievements {
        val unlockedByKey = existingUnlocked.associateBy { it.achievementKey }

        val completedGoals = goals.count { it.status == "completed" }
        val completedMilestones = milestones.count { it.completed }
        val totalFocusMinutes = focusSessions.sumOf { it.fields["minutes"]?.toIntOrNull() ?: 0 }
        val focusCount = focusSessions.size
        val longestStreak = habits.maxOfOrNull { habitStreaks(habitLogs, nowMillis, it.id).longest } ?: 0
        val recoveries = habitLogs.count { it.timingStatus == "recovered" }
        val overdueTasksCount = tasks.count { isOverdue(it, nowMillis) }

        // Meaningful task XP: capped at MAX_TASK_XP_PER_DAY per calendar day to avoid spamming trivial tasks
        val completedTasksByDay = tasks.filter { it.status == "completed" && it.completedAt != null }
            .groupBy { dateKeyFromMillis(it.completedAt!!) }
        val meaningfulTasksXp = completedTasksByDay.values.sumOf { dayTasks -> min(MAX_TASK_XP_PER_DAY, dayTasks.size) * 15 }

        // Sustainable focus XP: rewards 15..180m/day; caps daily focus XP at 180m to discourage unhealthy overwork
        val focusMinutesByDay = focusSessions.groupBy { it.fields["date"]?.take(10) ?: dateKeyFromMillis(it.createdAt) }
            .values.sumOf { daySess -> min(180, daySess.sumOf { it.fields["minutes"]?.toIntOrNull() ?: 0 }) }
        val focusXp = (focusMinutesByDay / 15) * 10

        val todayKey = todayDateKey(nowMillis)
        val dueToday = habits.count { it.active && !isHabitDelayed(it, todayKey) }
        val todayVictory = computeDailyVictoryScore(
            tasksDoneToday = completedTasksByDay[todayKey]?.size ?: 0,
            habitsDoneToday = habitLogs.count { it.dateKey == todayKey },
            activeHabitsDueToday = dueToday,
            earlyHabitWins = habitLogs.count { it.dateKey == todayKey && it.timingStatus == "early" },
            focusMinutesToday = focusSessions.filter { (it.fields["date"]?.take(10) ?: dateKeyFromMillis(it.createdAt)) == todayKey }
                .sumOf { it.fields["minutes"]?.toIntOrNull() ?: 0 },
        ).scorePercent

        val specs = listOf(
            Spec("FIRST_GOAL_COMPLETED", "Outcome Finisher", "Complete 1 measurable goal with evidence.", "Goal", 250, completedGoals >= 1, "$completedGoals/1 goals"),
            Spec("GOAL_PORTFOLIO_3", "Portfolio Architect", "Complete 3 full goals.", "Goal", 600, completedGoals >= 3, "$completedGoals/3 goals"),
            Spec("MILESTONE_5", "Milestone Builder", "Reach 5 goal milestones.", "Goal", 200, completedMilestones >= 5, "$completedMilestones/5 milestones"),
            Spec("FOCUS_SPRINT_1", "First Deep Sprint", "Complete your first focus session.", "Focus", 75, focusCount >= 1, "$focusCount/1 sessions"),
            Spec("DEEP_WORK_5H", "Deep Work Rhythm", "Log 300 minutes of focused deep work.", "Focus", 200, totalFocusMinutes >= 300, "${totalFocusMinutes}/300m"),
            Spec("DEEP_WORK_25H", "Mastery Craftsman", "Log 1,500 minutes of focused deep work.", "Focus", 500, totalFocusMinutes >= 1500, "${totalFocusMinutes}/1500m"),
            Spec("HABIT_STREAK_7", "7-Day Momentum", "Maintain a 7-day habit streak.", "Habit", 150, longestStreak >= 7, "$longestStreak/7 days"),
            Spec("HABIT_STREAK_21", "21-Day Neural Path", "Reach a 21-day habit streak.", "Habit", 350, longestStreak >= 21, "$longestStreak/21 days"),
            Spec("HABIT_STREAK_42", "42-Day Automaticity", "Reach a 42-day habit streak.", "Habit", 550, longestStreak >= 42, "$longestStreak/42 days"),
            Spec("HABIT_STREAK_63", "63-Day Identity Shift", "Complete a full 63-day habit journey.", "Habit", 800, longestStreak >= 63, "$longestStreak/63 days"),
            Spec("GRACE_RECOVERY_1", "Resilient Return", "Use Grace Recovery after a missed habit day instead of quitting.", "Recovery", 150, recoveries >= 1, "$recoveries/1 recoveries"),
            Spec("ZERO_OVERDUE", "Clean Horizon", "Have at least 3 completed tasks and 0 overdue tasks.", "Recovery", 175, tasks.count { it.status == "completed" } >= 3 && overdueTasksCount == 0, "$overdueTasksCount overdue"),
        )

        val newlyUnlocked = mutableListOf<AchievementRecordEntity>()
        val catalog = specs.map { spec ->
            val existing = unlockedByKey[spec.key]
            val unlocked = existing != null || spec.conditionMet
            if (existing == null && spec.conditionMet) {
                newlyUnlocked.add(
                    AchievementRecordEntity(
                        id = "ach_${spec.key}",
                        achievementKey = spec.key,
                        title = spec.title,
                        category = spec.category,
                        xpAwarded = spec.xp,
                        unlockedAt = nowMillis,
                        evidenceSummary = spec.progressLabel,
                    ),
                )
            }
            AchievementCatalogItem(
                key = spec.key,
                title = spec.title,
                description = spec.description,
                category = spec.category,
                xp = spec.xp,
                unlocked = unlocked,
                unlockedAt = existing?.unlockedAt ?: if (spec.conditionMet) nowMillis else null,
                progressLabel = spec.progressLabel,
            )
        }

        // Challenges (Weekly & Monthly)
        val weekAgo = nowMillis - 7 * DAY_MS
        val monthAgo = nowMillis - 30 * DAY_MS
        val weeklyPriorityTasks = tasks.count { it.status == "completed" && (it.completedAt ?: 0L) >= weekAgo && it.priority in listOf("high", "critical") }
        val weeklyHabitDays = habitLogs.filter { it.createdAt >= weekAgo }.map { it.dateKey }.distinct().size
        val monthlyFocusMins = focusSessions.filter { it.createdAt >= monthAgo }.sumOf { it.fields["minutes"]?.toIntOrNull() ?: 0 }
        val monthlyMilestones = milestones.count { it.completed && (it.completedAt ?: 0L) >= monthAgo }

        val challenges = listOf(
            ChallengeProgress("wk_priority", "Weekly", "Complete 3 high/critical priority tasks", weeklyPriorityTasks, 3, 120),
            ChallengeProgress("wk_habits", "Weekly", "Check in on habits across 5 distinct days", weeklyHabitDays, 5, 120),
            ChallengeProgress("mo_focus", "Monthly", "Log 300 minutes of sustainable deep work", monthlyFocusMins, 300, 300),
            ChallengeProgress("mo_milestone", "Monthly", "Reach 2 goal milestones", monthlyMilestones, 2, 250),
        )

        val achievementXp = catalog.filter { it.unlocked }.sumOf { it.xp }
        val challengeXp = challenges.filter { it.completed }.sumOf { it.xpReward }
        val totalXp = meaningfulTasksXp + focusXp + achievementXp + challengeXp
        val level = floor(sqrt(totalXp / 100.0)).toInt() + 1
        val currentLevelFloor = (level - 1) * (level - 1) * 100
        val nextLevelFloor = level * level * 100

        val records = PersonalRecordsSummary(
            longestHabitStreak = longestStreak,
            highestDailyScore = todayVictory,
            totalFocusMinutes = totalFocusMinutes,
            completedGoalsCount = completedGoals,
            gracefulRecoveriesCount = recoveries,
        )

        val dashboard = AchievementDashboardState(
            totalXp = totalXp,
            level = level,
            xpInCurrentLevel = (totalXp - currentLevelFloor).coerceAtLeast(0),
            xpForNextLevel = (nextLevelFloor - currentLevelFloor).coerceAtLeast(100),
            achievements = catalog,
            personalRecords = records,
            challenges = challenges,
            antiOverworkNote = "Guardrail active: daily task XP caps at $MAX_TASK_XP_PER_DAY tasks/day and focus XP caps at 180m/day to reward consistency over burnout.",
        )
        return ComputedAchievements(dashboard, newlyUnlocked)
    }

    private data class Spec(
        val key: String,
        val title: String,
        val description: String,
        val category: String,
        val xp: Int,
        val conditionMet: Boolean,
        val progressLabel: String,
    )
}

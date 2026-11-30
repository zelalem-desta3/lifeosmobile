package com.example.lifeos.domain

import kotlinx.serialization.Serializable

@Serializable
data class CelebrationPrefs(
    val enabled: Boolean = true,
    val visualEffectsEnabled: Boolean = true,
    val soundEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val celebrateTasks: Boolean = true,
    val celebrateHabitMilestones: Boolean = true,
    val celebrateFocusComplete: Boolean = true,
    val celebrateGoalMilestones: Boolean = true,
    val celebrateDailyTargets: Boolean = true,
    val celebrateWeeklyAchievements: Boolean = true,
)

enum class CelebrationCategory {
    TASK_COMPLETED,
    HABIT_MILESTONE,
    FOCUS_COMPLETE,
    GOAL_MILESTONE,
    DAILY_TARGET,
    WEEKLY_ACHIEVEMENT,
    MANUAL,
}

data class CelebrationDecision(
    val shouldTrigger: Boolean,
    val eventKey: String,
    val title: String,
    val subtitle: String,
    val scorePercent: Int? = null,
)

object CelebrationEngine {
    fun buildEventKey(category: CelebrationCategory, refId: String, dateKey: String): String =
        "${category.name}_${refId.ifBlank { "global" }}_$dateKey"

    fun evaluate(
        category: CelebrationCategory,
        refId: String,
        dateKey: String,
        title: String,
        subtitle: String,
        scorePercent: Int? = null,
        prefs: CelebrationPrefs,
        seenEventKeys: Set<String>,
    ): CelebrationDecision {
        val key = buildEventKey(category, refId, dateKey)
        if (!prefs.enabled && category != CelebrationCategory.MANUAL) {
            return CelebrationDecision(false, key, title, subtitle, scorePercent)
        }
        val categoryAllowed = when (category) {
            CelebrationCategory.TASK_COMPLETED -> prefs.celebrateTasks
            CelebrationCategory.HABIT_MILESTONE -> prefs.celebrateHabitMilestones
            CelebrationCategory.FOCUS_COMPLETE -> prefs.celebrateFocusComplete
            CelebrationCategory.GOAL_MILESTONE -> prefs.celebrateGoalMilestones
            CelebrationCategory.DAILY_TARGET -> prefs.celebrateDailyTargets
            CelebrationCategory.WEEKLY_ACHIEVEMENT -> prefs.celebrateWeeklyAchievements
            CelebrationCategory.MANUAL -> true
        }
        if (!categoryAllowed) {
            return CelebrationDecision(false, key, title, subtitle, scorePercent)
        }
        val duplicate = category != CelebrationCategory.MANUAL && key in seenEventKeys
        if (duplicate) {
            return CelebrationDecision(false, key, title, subtitle, scorePercent)
        }
        return CelebrationDecision(true, key, title, subtitle, scorePercent)
    }
}

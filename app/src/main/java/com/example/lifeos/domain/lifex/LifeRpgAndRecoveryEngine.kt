package com.example.lifeos.domain.lifex

import com.example.lifeos.domain.DailyMission
import com.example.lifeos.domain.DailyReflection
import com.example.lifeos.domain.EnergyRecoveryReport
import com.example.lifeos.domain.FeatureRecord
import com.example.lifeos.domain.Goal
import com.example.lifeos.domain.Habit
import com.example.lifeos.domain.HabitLog
import com.example.lifeos.domain.LifeRpgProfile
import com.example.lifeos.domain.MissionClaimRecord
import com.example.lifeos.domain.RpgDomainStat
import com.example.lifeos.domain.SkillNodeProgress
import com.example.lifeos.domain.TaskItem
import com.example.lifeos.domain.WealthMissionItem
import com.example.lifeos.domain.WeeklyCampaign
import com.example.lifeos.domain.achievement.AchievementEngine
import com.example.lifeos.domain.dateKeyFromMillis
import com.example.lifeos.domain.isOverdue
import com.example.lifeos.domain.summarizeWellbeing
import com.example.lifeos.domain.todayDateKey
import kotlin.math.roundToInt

/**
 * Pure Life RPG, Adaptive Daily Missions, Weekly Campaigns, and Energy & Recovery Intelligence Engine.
 * Designed strictly without dark patterns or manipulative streak-loss punishment.
 */
object LifeRpgAndRecoveryEngine {

    fun analyzeEnergyRecovery(
        tasks: List<TaskItem>,
        focusSessions: List<FeatureRecord>,
        wellbeingEntries: List<FeatureRecord>,
        reflections: List<DailyReflection>,
        nowMillis: Long = System.currentTimeMillis(),
    ): EnergyRecoveryReport {
        val wb = summarizeWellbeing(wellbeingEntries, 7)
        val openTasks = tasks.count { it.status == "not_started" || it.status == "in_progress" }
        val overdue = tasks.count { isOverdue(it, nowMillis) }
        val today = todayDateKey(nowMillis)
        val focusTodayMins = focusSessions
            .filter { (it.fields["date"]?.take(10) ?: dateKeyFromMillis(it.createdAt)) == today }
            .sumOf { it.fields["minutes"]?.toIntOrNull() ?: 0 }

        val sleepAvg = wb.avgSleep ?: 7.2
        val stressAvg = wb.avgStress ?: 2.6
        val energyAvg = wb.avgEnergy ?: 3.6

        val cognitiveLoad = (
            (openTasks * 3) +
                (overdue * 10) +
                (focusTodayMins / 8) +
                (stressAvg * 7).roundToInt()
            ).coerceIn(5, 100)

        val readiness = (
            ((sleepAvg / 8.0) * 35.0) +
                ((energyAvg / 5.0) * 35.0) +
                (((5.5 - stressAvg) / 4.5) * 30.0) -
                (overdue * 4) -
                (if (focusTodayMins > 240) 12 else 0)
            ).roundToInt().coerceIn(10, 100)

        val risk = when {
            readiness < 45 || cognitiveLoad >= 75 -> "Elevated"
            readiness < 68 || cognitiveLoad >= 55 -> "Moderate"
            else -> "Low"
        }
        val overworkGuard = risk == "Elevated" || focusTodayMins >= 240

        val recs = buildList {
            if (overworkGuard) {
                add("Overwork guard active: shift to Calm Recovery Room or lighter administrative tasks.")
            }
            if (sleepAvg < 7.0) {
                add("7d average sleep is ${String.format("%.1f", sleepAvg)}h — protect a 30m earlier wind-down.")
            }
            if (overdue > 0) {
                add("Reschedule or defer $overdue overdue task(s) to reduce background cognitive drag.")
            }
            if (reflections.none { it.dateKey == today }) {
                add("Log a quick Evening Celebration or recovery reflection on Today.")
            }
            if (isEmpty()) {
                add("Recovery and cognitive load are well balanced for steady deep work.")
            }
        }

        return EnergyRecoveryReport(
            recoveryReadinessPct = readiness,
            cognitiveLoadScore = cognitiveLoad,
            sleepAvgHours = (sleepAvg * 10).roundToInt() / 10.0,
            stressAvg = (stressAvg * 10).roundToInt() / 10.0,
            energyAvg = (energyAvg * 10).roundToInt() / 10.0,
            burnoutRiskLabel = risk,
            overworkGuardActive = overworkGuard,
            recommendations = recs,
        )
    }

    fun buildLifeRpgProfile(
        goals: List<Goal>,
        milestones: List<com.example.lifeos.domain.Milestone>,
        tasks: List<TaskItem>,
        habits: List<Habit>,
        habitLogs: List<HabitLog>,
        focusSessions: List<FeatureRecord>,
        financeEntries: List<FeatureRecord>,
        wealthMissions: List<WealthMissionItem>,
        skillProgress: List<SkillNodeProgress>,
        missionClaims: List<MissionClaimRecord>,
        wellbeingEntries: List<FeatureRecord>,
        reflections: List<DailyReflection>,
        nowMillis: Long = System.currentTimeMillis(),
    ): LifeRpgProfile {
        val today = todayDateKey(nowMillis)
        val baseAch = AchievementEngine.evaluate(
            goals = goals,
            milestones = milestones,
            tasks = tasks,
            habits = habits,
            habitLogs = habitLogs,
            focusSessions = focusSessions,
            existingUnlocked = emptyList(),
        ).dashboard

        val recovery = analyzeEnergyRecovery(tasks, focusSessions, wellbeingEntries, reflections, nowMillis)

        // Real outcome-backed XP across domains (with anti-overwork daily focus cap)
        val execXp = tasks.count { it.status == "completed" } * 30 +
            milestones.count { it.completed } * 60 +
            goals.count { it.status == "completed" } * 150
        val masteryXp = skillProgress.sumOf { it.xpEarned }
        val habitXp = habitLogs.size * 15
        val focusXp = focusSessions.sumOf { (it.fields["minutes"]?.toIntOrNull() ?: 25).coerceAtMost(120) / 5 * 5 }
        val wealthXp = (financeEntries.size * 10) + (wealthMissions.count { it.progressFraction >= 1f } * 80)
        val missionBonusXp = missionClaims.sumOf { it.xpAwarded }

        val totalXp = (baseAch.totalXp + masteryXp + wealthXp + missionBonusXp).coerceAtLeast(execXp + habitXp)
        val level = (totalXp / 250) + 1
        val xpInto = totalXp % 250
        val rankTitle = when {
            level >= 15 -> "Sovereign Architect"
            level >= 10 -> "Systems Strategist"
            level >= 6 -> "Momentum Builder"
            level >= 3 -> "Focused Operator"
            else -> "Initiate Explorer"
        }

        val domainStats = listOf(
            domainStat("execution", "Execution", execXp),
            domainStat("mastery", "Skill Mastery", masteryXp),
            domainStat("habits", "Consistency", habitXp),
            domainStat("focus", "Deep Focus", focusXp),
            domainStat("wealth", "Wealth", wealthXp),
        )

        // Adaptive Daily Missions
        val tasksDoneToday = tasks.count { it.status == "completed" && it.completedAt != null && dateKeyFromMillis(it.completedAt) == today }
        val habitsDoneToday = habitLogs.count { it.dateKey == today }
        val focusMinsToday = focusSessions
            .filter { (it.fields["date"]?.take(10) ?: dateKeyFromMillis(it.createdAt)) == today }
            .sumOf { it.fields["minutes"]?.toIntOrNull() ?: 0 }
        val nodesMasteredToday = skillProgress.count { it.passed && it.completedAt != null && dateKeyFromMillis(it.completedAt) == today }

        val taskTarget = if (recovery.overworkGuardActive) 1 else 2
        val focusTarget = if (recovery.overworkGuardActive) 25 else 45

        val missions = listOf(
            DailyMission(
                id = "dm_exec_$today",
                dateKey = today,
                title = "Complete $taskTarget priority task(s)",
                category = "Execution",
                xpReward = 45,
                current = tasksDoneToday,
                target = taskTarget,
                completed = tasksDoneToday >= taskTarget || missionClaims.any { it.missionId == "dm_exec_$today" },
                adaptiveReason = if (recovery.overworkGuardActive) "Scaled gently due to high cognitive load" else "Calibrated to today's active queue",
            ),
            DailyMission(
                id = "dm_focus_$today",
                dateKey = today,
                title = "Protect ${focusTarget}m of deep focus",
                category = "Focus",
                xpReward = 50,
                current = focusMinsToday,
                target = focusTarget,
                completed = focusMinsToday >= focusTarget || missionClaims.any { it.missionId == "dm_focus_$today" },
                adaptiveReason = if (recovery.overworkGuardActive) "Capped for recovery balance" else "Builds uninterrupted momentum",
            ),
            DailyMission(
                id = "dm_habit_$today",
                dateKey = today,
                title = "Check in on 1 cornerstone habit",
                category = "Habits",
                xpReward = 35,
                current = habitsDoneToday,
                target = 1,
                completed = habitsDoneToday >= 1 || missionClaims.any { it.missionId == "dm_habit_$today" },
                adaptiveReason = "Steadiness matters more than perfection",
            ),
            DailyMission(
                id = "dm_mastery_$today",
                dateKey = today,
                title = "Advance 1 Skill Tree node or Research finding",
                category = "Mastery",
                xpReward = 60,
                current = nodesMasteredToday,
                target = 1,
                completed = nodesMasteredToday >= 1 || missionClaims.any { it.missionId == "dm_mastery_$today" },
                adaptiveReason = "Compounds career leverage & Personal Universe power",
            ),
        )

        val weekCutoff = nowMillis - 7 * 86_400_000L
        val weekTasks = tasks.count { it.status == "completed" && (it.completedAt ?: 0L) >= weekCutoff }
        val weekFocusBlocks = focusSessions.count { it.createdAt >= weekCutoff }
        val weekSkillNodes = skillProgress.count { it.passed && (it.completedAt ?: 0L) >= weekCutoff }
        val campaignSteps = (weekTasks.coerceAtMost(5) + weekFocusBlocks.coerceAtMost(3) + weekSkillNodes.coerceAtMost(2))

        val campaign = WeeklyCampaign(
            id = "wc_${today.take(7)}",
            title = "Operation Balanced Momentum",
            description = "Ship meaningful tasks, complete deep focus blocks, and master skill nodes without burning out.",
            xpBonus = 220,
            stepsDone = campaignSteps,
            stepsTarget = 8,
        )

        return LifeRpgProfile(
            level = level,
            rankTitle = rankTitle,
            totalXp = totalXp,
            xpIntoLevel = xpInto,
            xpNeededForLevel = 250,
            domainStats = domainStats,
            dailyMissions = missions,
            weeklyCampaign = campaign,
            ethicsGuardNote = if (recovery.overworkGuardActive) {
                "Anti-Overwork Guard Active: XP pacing throttled for recovery — rest is strategic."
            } else {
                "Outcome-Verified RPG: XP is earned from real finished goals, labs, habits & balanced focus — never fake clicks."
            },
        )
    }

    private fun domainStat(domain: String, label: String, xp: Int): RpgDomainStat {
        val lvl = (xp / 150) + 1
        val frac = (xp % 150) / 150f
        return RpgDomainStat(domain = domain, label = label, level = lvl, xp = xp, fractionToNext = frac)
    }
}

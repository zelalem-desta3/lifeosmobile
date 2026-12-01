package com.example.lifeos.domain.lifex

import com.example.lifeos.domain.CareerObjective
import com.example.lifeos.domain.DecisionRecord
import com.example.lifeos.domain.FeatureRecord
import com.example.lifeos.domain.Goal
import com.example.lifeos.domain.Habit
import com.example.lifeos.domain.HabitLog
import com.example.lifeos.domain.LearningRoadmap
import com.example.lifeos.domain.PersonalUniverseSnapshot
import com.example.lifeos.domain.ResearchTopic
import com.example.lifeos.domain.SkillItem
import com.example.lifeos.domain.SkillNodeProgress
import com.example.lifeos.domain.TaskItem
import com.example.lifeos.domain.UniverseEdgeLink
import com.example.lifeos.domain.UniverseNodeItem
import com.example.lifeos.domain.UniverseWorldId
import com.example.lifeos.domain.UniverseWorldState
import com.example.lifeos.domain.WealthMissionItem
import com.example.lifeos.domain.outcomePercent
import com.example.lifeos.domain.summarizeFinance
import com.example.lifeos.domain.summarizeWellbeing
import kotlin.math.roundToInt

/**
 * Pure domain synthesizer that builds the 6 interconnected worlds of the Personal Universe
 * directly from real Room records and computes cross-world causal impact.
 */
object PersonalUniverseEngine {

    fun buildUniverse(
        goals: List<Goal>,
        tasks: List<TaskItem>,
        habits: List<Habit>,
        habitLogs: List<HabitLog>,
        focusSessions: List<FeatureRecord>,
        financeEntries: List<FeatureRecord>,
        wealthMissions: List<WealthMissionItem>,
        wellbeingEntries: List<FeatureRecord>,
        skills: List<SkillItem>,
        skillProgress: List<SkillNodeProgress>,
        roadmaps: List<LearningRoadmap>,
        careerObjectives: List<CareerObjective>,
        decisions: List<DecisionRecord>,
        knowledgeNotes: List<FeatureRecord>,
        researchTopics: List<ResearchTopic>,
        bookProgressCount: Int,
        nowMillis: Long = System.currentTimeMillis(),
    ): PersonalUniverseSnapshot {
        val completedTasks = tasks.count { it.status == "completed" }
        val openTasks = tasks.count { it.status == "not_started" || it.status == "in_progress" }
        val focusMins = focusSessions.sumOf { it.fields["minutes"]?.toIntOrNull() ?: 0 }
        val passedNodes = skillProgress.count { it.passed }
        val avgSkill = if (skills.isEmpty()) 0.0 else skills.map { it.currentLevel }.average()
        val financeSum = summarizeFinance(financeEntries)
        val wb = summarizeWellbeing(wellbeingEntries, 14)

        val knowledgeScore = (
            (knowledgeNotes.size * 10) +
                (researchTopics.size * 15) +
                (bookProgressCount * 12) +
                if (knowledgeNotes.isNotEmpty() || researchTopics.isNotEmpty()) 22 else 8
            ).coerceIn(8, 100)

        val roadmapAvgPct = if (roadmaps.isEmpty()) 0 else {
            roadmaps.map { r -> ((r.completedHours.toDouble() / r.estimatedTotalHours.coerceAtLeast(1)) * 100.0).coerceIn(0.0, 100.0) }.average().roundToInt()
        }
        val careerScore = (
            (careerObjectives.size * 14) +
                (skills.size * 10) +
                (passedNodes * 14) +
                (roadmapAvgPct / 3) +
                (avgSkill * 6).roundToInt()
            ).coerceIn(8, 100)

        val wealthMissionProgress = if (wealthMissions.isEmpty()) 0 else {
            (wealthMissions.map { it.progressFraction }.average() * 45).roundToInt()
        }
        val wealthScore = (
            (financeEntries.size * 6) +
                wealthMissionProgress +
                (if (financeSum.netCashFlow > 0) 24 else if (financeEntries.isNotEmpty()) 10 else 0) +
                10
            ).coerceIn(8, 100)

        val prodRatio = if (tasks.isEmpty()) 0 else ((completedTasks.toDouble() / tasks.size) * 45).roundToInt()
        val prodScore = (
            prodRatio +
                (focusMins / 12) +
                (completedTasks * 6) +
                10
            ).coerceIn(8, 100)

        val growthScore = (
            (habits.count { it.active } * 10) +
                (habitLogs.size * 3) +
                ((wb.avgEnergy ?: 3.0) * 10).roundToInt() +
                10
            ).coerceIn(8, 100)

        val activeGoals = goals.filter { it.status == "active" }
        val completedGoals = goals.count { it.status == "completed" }
        val avgGoalPct = activeGoals.mapNotNull { outcomePercent(it) }.takeIf { it.isNotEmpty() }?.average()?.roundToInt() ?: 0
        val strategyScore = (
            (activeGoals.size * 10) +
                (completedGoals * 18) +
                (decisions.size * 12) +
                (avgGoalPct / 3) +
                10
            ).coerceIn(8, 100)

        val worlds = listOf(
            UniverseWorldState(
                worldId = UniverseWorldId.KNOWLEDGE,
                title = UniverseWorldId.KNOWLEDGE.title,
                tagline = UniverseWorldId.KNOWLEDGE.tagline,
                luminosityScore = knowledgeScore,
                nodeCount = knowledgeNotes.size + researchTopics.size + bookProgressCount,
                activeHighlights = listOfNotNull(
                    "${knowledgeNotes.size} Second Brain note(s)",
                    "${researchTopics.size} Research Radar topic(s)",
                    if (bookProgressCount > 0) "$bookProgressCount curated book(s) studied" else null,
                ),
                nextBestMove = if (researchTopics.isEmpty()) "Add a Research Radar topic or capture a Second Brain note."
                else "Connect '${researchTopics.first().topic}' to a Goal or Skill Tree node.",
                impactExplanation = "Knowledge synthesis increases Strategy decision quality and unlocks Skill Tree proficiency.",
                nodes = (
                    knowledgeNotes.take(4).map {
                        UniverseNodeItem(it.id, it.fields["title"] ?: "Note", UniverseWorldId.KNOWLEDGE, 0.7f, it.status)
                    } + researchTopics.take(4).map {
                        UniverseNodeItem(it.id, it.topic, UniverseWorldId.KNOWLEDGE, 0.85f, it.priority)
                    }
                    ),
            ),
            UniverseWorldState(
                worldId = UniverseWorldId.CAREER,
                title = UniverseWorldId.CAREER.title,
                tagline = UniverseWorldId.CAREER.tagline,
                luminosityScore = careerScore,
                nodeCount = careerObjectives.size + skills.size + passedNodes,
                activeHighlights = listOf(
                    "${careerObjectives.size} objective(s) · ${skills.size} tracked skill(s)",
                    "$passedNodes Skill Tree node(s) mastered",
                    "${roadmaps.size} roadmap(s) active",
                ),
                nextBestMove = if (passedNodes == 0) "Complete a Mastery Quiz in Skill Tree & Mastery Lab."
                else "Apply mastered skills to your highest-priority Career Objective.",
                impactExplanation = "Mastery labs expand Career leverage, which reinforces long-term Wealth capacity.",
                nodes = (
                    skills.take(5).map {
                        UniverseNodeItem(it.id, it.name, UniverseWorldId.CAREER, (it.currentLevel / 5.0).toFloat().coerceIn(0.3f, 1f), "L${it.currentLevel}")
                    } + careerObjectives.take(3).map {
                        UniverseNodeItem(it.id, it.targetRole, UniverseWorldId.CAREER, 0.9f, it.status)
                    }
                    ),
            ),
            UniverseWorldState(
                worldId = UniverseWorldId.WEALTH,
                title = UniverseWorldId.WEALTH.title,
                tagline = UniverseWorldId.WEALTH.tagline,
                luminosityScore = wealthScore,
                nodeCount = financeEntries.size + wealthMissions.size,
                activeHighlights = listOf(
                    "Net cash flow ${financeSum.netCashFlow.roundToInt()} · ${financeEntries.size} ledger entries",
                    "${wealthMissions.size} Wealth Builder mission(s)",
                ),
                nextBestMove = if (wealthMissions.isEmpty()) "Create a Savings or Debt Payoff mission in Wealth Builder."
                else "Allocate surplus cash flow to '${wealthMissions.first().title}'.",
                impactExplanation = "Financial runway reduces stress load in Growth World and funds strategic options.",
                nodes = wealthMissions.take(5).map {
                    UniverseNodeItem(it.id, it.title, UniverseWorldId.WEALTH, it.progressFraction.coerceIn(0.25f, 1f), it.kind)
                },
            ),
            UniverseWorldState(
                worldId = UniverseWorldId.PRODUCTIVITY,
                title = UniverseWorldId.PRODUCTIVITY.title,
                tagline = UniverseWorldId.PRODUCTIVITY.tagline,
                luminosityScore = prodScore,
                nodeCount = tasks.size + focusSessions.size,
                activeHighlights = listOf(
                    "$completedTasks completed / $openTasks open task(s)",
                    "${focusMins}m total deep focus logged",
                ),
                nextBestMove = if (openTasks > 0) "Finish your top ranked task or launch an Immersive Focus Room."
                else "Plan tomorrow's high-impact outcome in Planner.",
                impactExplanation = "Consistent deep work turns Strategy goals into tangible completed milestones.",
                nodes = tasks.take(6).map {
                    UniverseNodeItem(it.id, it.title, UniverseWorldId.PRODUCTIVITY, if (it.status == "completed") 1f else 0.55f, it.status)
                },
            ),
            UniverseWorldState(
                worldId = UniverseWorldId.GROWTH,
                title = UniverseWorldId.GROWTH.title,
                tagline = UniverseWorldId.GROWTH.tagline,
                luminosityScore = growthScore,
                nodeCount = habits.size + wellbeingEntries.size,
                activeHighlights = listOf(
                    "${habits.count { it.active }} active habit(s) · ${habitLogs.size} logs",
                    wb.avgEnergy?.let { "Avg energy ${String.format("%.1f", it)}/5" } ?: "Log energy check-ins to calibrate",
                ),
                nextBestMove = if (habits.isEmpty()) "Create one low-friction cornerstone habit."
                else "Keep sustainable pacing — protect recovery when cognitive load rises.",
                impactExplanation = "Steady energy & habits sustain Productivity without triggering burnout.",
                nodes = habits.take(6).map {
                    UniverseNodeItem(it.id, it.title, UniverseWorldId.GROWTH, if (it.active) 0.85f else 0.4f, it.cadence)
                },
            ),
            UniverseWorldState(
                worldId = UniverseWorldId.STRATEGY,
                title = UniverseWorldId.STRATEGY.title,
                tagline = UniverseWorldId.STRATEGY.tagline,
                luminosityScore = strategyScore,
                nodeCount = goals.size + decisions.size,
                activeHighlights = listOf(
                    "${activeGoals.size} active · $completedGoals completed goal(s)",
                    "${decisions.size} Decision Arena matrix/matrices",
                ),
                nextBestMove = if (activeGoals.isEmpty()) "Define a measurable outcome goal to anchor your universe."
                else "Review '${activeGoals.first().title}' milestones and run a Decision check.",
                impactExplanation = "Clear Strategy aligns Productivity, Knowledge, and Career toward one coherent direction.",
                nodes = goals.take(6).map {
                    val p = (outcomePercent(it)?.toFloat()?.div(100f)) ?: 0.5f
                    UniverseNodeItem(it.id, it.title, UniverseWorldId.STRATEGY, p.coerceIn(0.3f, 1f), it.status)
                },
            ),
        )

        val edges = listOf(
            UniverseEdgeLink(
                fromWorld = UniverseWorldId.KNOWLEDGE,
                toWorld = UniverseWorldId.CAREER,
                strength = ((knowledgeScore + careerScore) / 200f).coerceIn(0.25f, 1f),
                reason = "Notes, books & research radar strengthen skill mastery and career readiness.",
            ),
            UniverseEdgeLink(
                fromWorld = UniverseWorldId.CAREER,
                toWorld = UniverseWorldId.WEALTH,
                strength = ((careerScore + wealthScore) / 200f).coerceIn(0.25f, 1f),
                reason = "Skill growth & completed milestones expand income & financial resilience.",
            ),
            UniverseEdgeLink(
                fromWorld = UniverseWorldId.STRATEGY,
                toWorld = UniverseWorldId.PRODUCTIVITY,
                strength = ((strategyScore + prodScore) / 200f).coerceIn(0.25f, 1f),
                reason = "Weighted goals & Decision Arena choices direct daily execution tasks.",
            ),
            UniverseEdgeLink(
                fromWorld = UniverseWorldId.GROWTH,
                toWorld = UniverseWorldId.PRODUCTIVITY,
                strength = ((growthScore + prodScore) / 200f).coerceIn(0.25f, 1f),
                reason = "Recovery habits and stable energy protect deep focus output.",
            ),
            UniverseEdgeLink(
                fromWorld = UniverseWorldId.WEALTH,
                toWorld = UniverseWorldId.STRATEGY,
                strength = ((wealthScore + strategyScore) / 200f).coerceIn(0.25f, 1f),
                reason = "Runway and savings missions unlock bolder multi-year strategic bets.",
            ),
            UniverseEdgeLink(
                fromWorld = UniverseWorldId.PRODUCTIVITY,
                toWorld = UniverseWorldId.GROWTH,
                strength = ((prodScore + growthScore) / 200f).coerceIn(0.25f, 1f),
                reason = "Completed deep work and deliberate reviews fuel RPG progression cleanly.",
            ),
        )

        val dominant = worlds.maxByOrNull { it.luminosityScore }?.worldId ?: UniverseWorldId.STRATEGY
        val weakest = worlds.minByOrNull { it.luminosityScore }?.worldId ?: UniverseWorldId.KNOWLEDGE
        val totalPower = worlds.map { it.luminosityScore }.average().roundToInt()

        val narrative = "Your universe shines brightest in ${dominant.title} while ${weakest.title} holds your highest cross-world leverage right now. " +
            "Investing one focused action in ${weakest.title} lifts connected worlds automatically."

        return PersonalUniverseSnapshot(
            totalCosmicPower = totalPower,
            dominantWorld = dominant,
            worlds = worlds,
            crossWorldEdges = edges,
            systemNarrative = narrative,
            generatedAt = nowMillis,
        )
    }
}

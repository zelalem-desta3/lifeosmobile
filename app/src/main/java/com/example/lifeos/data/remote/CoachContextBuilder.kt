package com.example.lifeos.data.remote

import com.example.lifeos.data.db.ExecutionOutcomeEntity
import com.example.lifeos.domain.AutonomyState
import com.example.lifeos.domain.DailyReflection
import com.example.lifeos.domain.FearSettingWorksheet
import com.example.lifeos.domain.FeatureRecord
import com.example.lifeos.domain.Goal
import com.example.lifeos.domain.Habit
import com.example.lifeos.domain.HabitLog
import com.example.lifeos.domain.IntelligenceEngine
import com.example.lifeos.domain.IntelligencePrivacyConfig
import com.example.lifeos.domain.Milestone
import com.example.lifeos.domain.QuestionnaireEngine
import com.example.lifeos.domain.QuestionnaireRun
import com.example.lifeos.domain.TaskItem
import com.example.lifeos.domain.Template
import com.example.lifeos.domain.ai.OutcomeLearningEngine
import com.example.lifeos.domain.ai.ReasoningEngine
import com.example.lifeos.domain.habitStreaks
import com.example.lifeos.domain.isHabitDelayed
import com.example.lifeos.domain.summarizeFinance
import com.example.lifeos.domain.summarizeWellbeing
import com.example.lifeos.domain.todayDateKey
import kotlin.math.roundToInt

object CoachContextBuilder {
    fun build(
        habits: List<Habit>,
        habitLogs: List<HabitLog>,
        focusSessions: List<FeatureRecord>,
        wellbeingEntries: List<FeatureRecord>,
        financeEntries: List<FeatureRecord>,
        knowledgeNotes: List<FeatureRecord>,
        questionnaireRuns: List<QuestionnaireRun>,
        templates: List<Template>,
        includeWellbeing: Boolean,
        includeFinance: Boolean,
        includeNotes: Boolean,
        nowMillis: Long = System.currentTimeMillis(),
    ): GeminiClient.CoachContextBundle {
        val today = todayDateKey(nowMillis)
        val activeHabits = habits.filter { it.active }
        val doneTodayIds = habitLogs.filter { it.dateKey == today }.map { it.habitId }.toSet()
        val habitLines = activeHabits.take(10).map { h ->
            val st = habitStreaks(habitLogs, nowMillis, h.id)
            val status = when {
                h.id in doneTodayIds -> "done today"
                isHabitDelayed(h, today) -> "delayed until ${h.pausedUntilDate}"
                else -> "pending today"
            }
            "- \"${h.title}\" ($status, streak ${st.current}d / best ${st.longest}d)"
        }
        val habitsSummary = if (habitLines.isNotEmpty()) {
            "HABITS (${doneTodayIds.size}/${activeHabits.size} checked in today):\n${habitLines.joinToString("\n")}"
        } else ""

        val recentFocusMins = focusSessions.filter { nowMillis - it.createdAt <= 7 * 86_400_000L }
            .sumOf { it.fields["minutes"]?.toIntOrNull() ?: 25 }
        val focusSummary = if (focusSessions.isNotEmpty()) {
            "FOCUS: $recentFocusMins min logged across recent deep work sprints (${focusSessions.size} total sprints)."
        } else ""

        val wellbeingSummary = if (includeWellbeing && wellbeingEntries.isNotEmpty()) {
            val wb = summarizeWellbeing(wellbeingEntries, 7, nowMillis)
            val e = wb.avgEnergy?.let { "${(it * 10).roundToInt() / 10.0}/5" } ?: "n/a"
            val s = wb.avgStress?.let { "${(it * 10).roundToInt() / 10.0}/5" } ?: "n/a"
            val sl = wb.avgSleep?.let { "${(it * 10).roundToInt() / 10.0}h" } ?: "n/a"
            val risk = if (wb.burnoutRisk) " [BURNOUT RISK HIGH]" else ""
            "WELLBEING (7d avg across ${wb.sampleCount} logs): Energy $e, Stress $s, Sleep $sl$risk."
        } else ""

        val financeSummary = if (includeFinance && financeEntries.isNotEmpty()) {
            val fin = summarizeFinance(financeEntries)
            "FINANCE (${fin.currency}): Income ${fin.totalIncome.roundToInt()}, Expenses ${fin.totalExpenses.roundToInt()}, Net ${fin.netCashFlow.roundToInt()} (${fin.savingsRatePct}% savings rate)."
        } else ""

        val notesSummary = if (includeNotes && knowledgeNotes.isNotEmpty()) {
            val titles = knowledgeNotes.sortedByDescending { it.updatedAt }.take(5).mapNotNull { rec ->
                val t = rec.fields["title"] ?: return@mapNotNull null
                val tags = rec.fields["tags"]?.takeIf { it.isNotBlank() }?.let { " [$it]" } ?: ""
                "- $t$tags"
            }
            if (titles.isNotEmpty()) "SECOND BRAIN RECENT NOTES:\n${titles.joinToString("\n")}" else ""
        } else ""

        val completedRuns = questionnaireRuns.filter { it.status == "completed" }.sortedByDescending { it.updatedAt }.take(3)
        val questionnaireSummary = if (completedRuns.isNotEmpty()) {
            val lines = completedRuns.mapNotNull { run ->
                val tpl = templates.firstOrNull { it.familyId == run.familyId } ?: return@mapNotNull null
                val preview = QuestionnaireEngine.summarize(tpl, run.answers).lines().take(4).joinToString("; ")
                "- ${tpl.name}: $preview"
            }
            if (lines.isNotEmpty()) "QUESTIONNAIRE INSIGHTS:\n${lines.joinToString("\n")}" else ""
        } else ""

        return GeminiClient.CoachContextBundle(
            habitsSummary = habitsSummary,
            wellbeingSummary = wellbeingSummary,
            focusSummary = focusSummary,
            financeSummary = financeSummary,
            notesSummary = notesSummary,
            questionnaireSummary = questionnaireSummary,
        )
    }

    fun buildWithIntelligence(
        goals: List<Goal>,
        milestones: List<Milestone>,
        tasks: List<TaskItem>,
        habits: List<Habit>,
        habitLogs: List<HabitLog>,
        focusSessions: List<FeatureRecord>,
        financeEntries: List<FeatureRecord>,
        wellbeingEntries: List<FeatureRecord>,
        questionnaireRuns: List<QuestionnaireRun>,
        templates: List<Template>,
        knowledgeNotes: List<FeatureRecord>,
        reflections: List<DailyReflection>,
        fearWorksheets: List<FearSettingWorksheet>,
        privacy: IntelligencePrivacyConfig,
        executionOutcomes: List<ExecutionOutcomeEntity> = emptyList(),
        autonomyState: AutonomyState = AutonomyState(),
        nowMillis: Long = System.currentTimeMillis(),
    ): GeminiClient.CoachContextBundle {
        val base = build(
            habits = if (privacy.allowHabits) habits else emptyList(),
            habitLogs = if (privacy.allowHabits) habitLogs else emptyList(),
            focusSessions = if (privacy.allowFocus) focusSessions else emptyList(),
            wellbeingEntries = wellbeingEntries,
            financeEntries = financeEntries,
            knowledgeNotes = knowledgeNotes,
            questionnaireRuns = if (privacy.allowQuestionnaires) questionnaireRuns else emptyList(),
            templates = templates,
            includeWellbeing = privacy.allowWellbeing,
            includeFinance = privacy.allowFinance,
            includeNotes = privacy.allowSecondBrain,
            nowMillis = nowMillis,
        )
        val report = IntelligenceEngine.analyze(
            goals = goals,
            milestones = milestones,
            tasks = tasks,
            habits = habits,
            habitLogs = habitLogs,
            focusSessions = focusSessions,
            financeEntries = financeEntries,
            wellbeingEntries = wellbeingEntries,
            questionnaireRuns = questionnaireRuns,
            templates = templates,
            knowledgeNotes = knowledgeNotes,
            reflections = reflections,
            fearWorksheets = fearWorksheets,
            privacy = privacy,
            nowMillis = nowMillis,
        )
        val reasoning = ReasoningEngine.reason(
            objective = "Coach Decision & Daily Planning",
            goals = if (privacy.allowGoals) goals else emptyList(),
            tasks = if (privacy.allowTasks) tasks else emptyList(),
            habits = if (privacy.allowHabits) habits else emptyList(),
            habitLogs = if (privacy.allowHabits) habitLogs else emptyList(),
            wellbeingEntries = if (privacy.allowWellbeing) wellbeingEntries else emptyList(),
            financeEntries = if (privacy.allowFinance) financeEntries else emptyList(),
            outcomes = executionOutcomes,
            autonomyState = autonomyState,
            nowMillis = nowMillis,
        )
        val outcomeBlock = OutcomeLearningEngine.formatPromptContext(executionOutcomes)
        val diagLines = buildList {
            if (report.trends.isNotEmpty()) add("TRENDS:\n${report.trends.joinToString("\n") { "- $it" }}")
            if (report.behavioralPatterns.isNotEmpty()) add("PATTERNS:\n${report.behavioralPatterns.joinToString("\n") { "- $it" }}")
            if (report.goalConflicts.isNotEmpty()) add("CONFLICTS:\n${report.goalConflicts.joinToString("\n") { "- $it" }}")
            if (outcomeBlock.isNotBlank()) add(outcomeBlock)
            add(reasoning.formatSummaryBlock())
        }.joinToString("\n\n")
        return base.copy(intelligenceSummary = diagLines)
    }
}

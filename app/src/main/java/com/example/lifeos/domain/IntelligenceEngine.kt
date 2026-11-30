package com.example.lifeos.domain

import kotlinx.serialization.Serializable
import kotlin.math.roundToInt

@Serializable
data class IntelligencePrivacyConfig(
    val allowGoals: Boolean = true,
    val allowTasks: Boolean = true,
    val allowHabits: Boolean = true,
    val allowFocus: Boolean = true,
    val allowFinance: Boolean = true,
    val allowWellbeing: Boolean = true,
    val allowQuestionnaires: Boolean = true,
    val allowSecondBrain: Boolean = true,
    val allowWisdomReflections: Boolean = true,
)

data class IntelligenceAlert(
    val id: String,
    val category: String, // trend | pattern | conflict | recommendation
    val severity: String, // info | warn | bad | accent
    val title: String,
    val detail: String,
    val recommendedAction: String,
)

data class IntelligenceReport(
    val headline: String,
    val trends: List<String>,
    val behavioralPatterns: List<String>,
    val goalConflicts: List<String>,
    val recommendations: List<String>,
    val alerts: List<IntelligenceAlert>,
    val contextDigestForAi: String,
)

object IntelligenceEngine {
    fun analyze(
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
        privacy: IntelligencePrivacyConfig = IntelligencePrivacyConfig(),
        nowMillis: Long = System.currentTimeMillis(),
    ): IntelligenceReport {
        val trends = mutableListOf<String>()
        val patterns = mutableListOf<String>()
        val conflicts = mutableListOf<String>()
        val recs = mutableListOf<String>()
        val alerts = mutableListOf<IntelligenceAlert>()

        val today = todayDateKey(nowMillis)
        val weekAgo = nowMillis - 7 * 86_400_000L
        val twoWeeksAgo = nowMillis - 14 * 86_400_000L

        val activeGoals = if (privacy.allowGoals) goals.filter { it.status == "active" } else emptyList()
        val openTasks = if (privacy.allowTasks) tasks.filter { !isClosedTask(it) } else emptyList()
        val overdueTasks = openTasks.filter { isOverdue(it, nowMillis) }

        // 1. Historical trend analysis
        if (privacy.allowTasks) {
            val doneThisWeek = tasks.count { it.status == "completed" && (it.completedAt ?: 0L) >= weekAgo }
            val donePrevWeek = tasks.count { it.status == "completed" && (it.completedAt ?: 0L) in twoWeeksAgo until weekAgo }
            trends.add("Task velocity: $doneThisWeek completed this week vs $donePrevWeek last week (${overdueTasks.size} overdue).")
        }
        if (privacy.allowFocus) {
            val focus7d = focusSessions.filter { it.createdAt >= weekAgo }.sumOf { it.fields["minutes"]?.toIntOrNull() ?: 25 }
            val focusPrev = focusSessions.filter { it.createdAt in twoWeeksAgo until weekAgo }.sumOf { it.fields["minutes"]?.toIntOrNull() ?: 25 }
            trends.add("Deep work focus: ${focus7d}m this week vs ${focusPrev}m last week.")
        }
        if (privacy.allowHabits) {
            val activeHabits = habits.filter { it.active }
            val avgConsistency = if (activeHabits.isNotEmpty()) {
                activeHabits.map { habitConsistencyPercent(it, habitLogs, 14) }.average().roundToInt()
            } else 0
            trends.add("14-day habit consistency: $avgConsistency% across ${activeHabits.size} active habits.")
        }

        // 2. Behavioral pattern detection
        val wb = if (privacy.allowWellbeing) summarizeWellbeing(wellbeingEntries, 7, nowMillis) else WellbeingSummary(null, null, null, 0, false)
        if (wb.burnoutRisk) {
            patterns.add("Burnout mismatch: high stress (${wb.avgStress?.let { String.format("%.1f", it) }} / 5) paired with low sleep or energy.")
            alerts.add(
                IntelligenceAlert(
                    id = "burnout_risk",
                    category = "pattern",
                    severity = "bad",
                    title = "Burnout Risk Detected",
                    detail = "Recent stress averages ${wb.avgStress?.let { String.format("%.1f", it) } ?: "high"} with ${openTasks.size} open tasks.",
                    recommendedAction = "Enable 70% recovery scheduling cap and move non-critical tasks out.",
                ),
            )
            recs.add("Cap daily focus to 70% capacity until stress drops below 3.5/5.")
        }

        if (privacy.allowTasks && overdueTasks.size >= 3) {
            patterns.add("Backlog accumulation: ${overdueTasks.size} overdue tasks concentrated in priority queue.")
            alerts.add(
                IntelligenceAlert(
                    id = "overdue_spike",
                    category = "pattern",
                    severity = "warn",
                    title = "${overdueTasks.size} Overdue Tasks Waiting",
                    detail = "Overdue backlog weakens daily execution score and increases cognitive load.",
                    recommendedAction = "Run Smart Reschedule in Planner to spread tasks across realistic working hours.",
                ),
            )
            recs.add("Use Smart Scheduler to recover ${overdueTasks.size} overdue actions cleanly.")
        }

        if (privacy.allowHabits) {
            val diag = diagnoseHabits(habits, habitLogs, nowMillis)
            val stalled = diag.filter { it.status == "stalled" }
            if (stalled.isNotEmpty()) {
                patterns.add("${stalled.size} habit(s) below 40% consistency (${stalled.take(2).joinToString { it.title }}).")
                recs.add("Shrink stalled habits to their 2-minute floor or pause intentionally with Plan Delay.")
            }
        }

        // 3. Goal conflict detection
        if (privacy.allowGoals) {
            val dated = activeGoals.filter { !it.targetDate.isNullOrBlank() }
            val byMonth = dated.groupBy { it.targetDate!!.take(7) }
            byMonth.filter { it.value.size >= 3 }.forEach { (month, list) ->
                val msg = "Goal bottleneck: ${list.size} active goals share deadlines in $month (${list.take(3).joinToString { it.title }})."
                conflicts.add(msg)
                alerts.add(
                    IntelligenceAlert(
                        id = "goal_cluster_$month",
                        category = "conflict",
                        severity = "warn",
                        title = "${list.size} Goal Deadlines in $month",
                        detail = msg,
                        recommendedAction = "Stagger target dates or prioritize 1–2 flagship outcomes.",
                    ),
                )
            }
            val criticalGoals = activeGoals.filter { it.priority == "critical" }
            if (criticalGoals.size >= 3) {
                conflicts.add("Priority dilution: ${criticalGoals.size} goals marked Critical simultaneously.")
            }
            activeGoals.filter { g -> tasks.none { it.goalId == g.id && !isClosedTask(it) } }.take(2).forEach { g ->
                conflicts.add("Execution gap: active goal \"${g.title}\" has zero open next tasks.")
                recs.add("Add at least one concrete 30-minute task for \"${g.title}\".")
            }
        }

        if (privacy.allowFinance && financeEntries.isNotEmpty()) {
            val fin = summarizeFinance(financeEntries)
            if (fin.netCashFlow < 0) {
                patterns.add("Negative cash flow (${fin.netCashFlow.roundToInt()} ${fin.currency}) across logged entries.")
                recs.add("Review top expense category (${fin.topExpenseCategories.firstOrNull()?.category ?: "General"}) before next budget cycle.")
            }
        }

        // 4. Compact AI context digest obeying strict privacy permissions
        val aiSections = mutableListOf<String>()
        if (privacy.allowGoals) {
            val goalLines = activeGoals.take(8).map { g ->
                val msCount = milestones.count { it.goalId == g.id && !it.completed }
                "- \"${g.title}\" (${g.priority}, target=${g.targetDate ?: "none"}, openMilestones=$msCount)"
            }
            aiSections.add(if (goalLines.isNotEmpty()) "GOALS:\n${goalLines.joinToString("\n")}" else "GOALS: none active")
        }
        if (privacy.allowTasks) {
            val ranked = rankOpenTasks(openTasks, nowMillis).take(12).mapIndexed { i, t ->
                val od = if (isOverdue(t, nowMillis)) " OVERDUE" else ""
                "${i + 1}. \"${t.title}\" [${t.priority}, due=${t.dueAt?.take(10) ?: "none"}, ~${t.estimatedMinutes ?: 25}m$od]"
            }
            aiSections.add(if (ranked.isNotEmpty()) "OPEN TASKS:\n${ranked.joinToString("\n")}" else "OPEN TASKS: none")
        }
        if (privacy.allowHabits) {
            val doneIds = habitLogs.filter { it.dateKey == today }.map { it.habitId }.toSet()
            val hLines = habits.filter { it.active }.take(10).map { h ->
                val st = habitStreaks(habitLogs, nowMillis, h.id)
                "- \"${h.title}\" (${h.cadence}, streak=${st.current}d, ${if (h.id in doneIds) "done today" else if (isHabitDelayed(h, today)) "delayed" else "pending"})"
            }
            if (hLines.isNotEmpty()) aiSections.add("HABITS:\n${hLines.joinToString("\n")}")
        }
        if (privacy.allowFocus && focusSessions.isNotEmpty()) {
            val focus7d = focusSessions.filter { it.createdAt >= weekAgo }.sumOf { it.fields["minutes"]?.toIntOrNull() ?: 25 }
            aiSections.add("FOCUS: ${focus7d}m logged in last 7 days (${focusSessions.size} sessions total).")
        }
        if (privacy.allowWellbeing && wb.sampleCount > 0) {
            aiSections.add("WELLBEING (7d): energy=${wb.avgEnergy?.let { (it * 10).roundToInt() / 10.0 } ?: "n/a"}, stress=${wb.avgStress?.let { (it * 10).roundToInt() / 10.0 } ?: "n/a"}, sleep=${wb.avgSleep?.let { (it * 10).roundToInt() / 10.0 } ?: "n/a"}h, burnoutRisk=${wb.burnoutRisk}")
        }
        if (privacy.allowFinance && financeEntries.isNotEmpty()) {
            val fin = summarizeFinance(financeEntries)
            aiSections.add("FINANCE SUMMARY (${fin.currency}): income=${fin.totalIncome.roundToInt()}, expenses=${fin.totalExpenses.roundToInt()}, net=${fin.netCashFlow.roundToInt()}, savingsRate=${fin.savingsRatePct}%.")
        }
        if (privacy.allowQuestionnaires && questionnaireRuns.any { it.status == "completed" }) {
            val qLines = questionnaireRuns.filter { it.status == "completed" }.sortedByDescending { it.updatedAt }.take(3).mapNotNull { run ->
                val tpl = templates.firstOrNull { it.familyId == run.familyId } ?: return@mapNotNull null
                "- ${tpl.name}: ${QuestionnaireEngine.summarize(tpl, run.answers).lines().take(3).joinToString("; ")}"
            }
            if (qLines.isNotEmpty()) aiSections.add("QUESTIONNAIRES:\n${qLines.joinToString("\n")}")
        }
        if (privacy.allowSecondBrain && knowledgeNotes.isNotEmpty()) {
            val nLines = knowledgeNotes.sortedByDescending { it.updatedAt }.take(5).mapNotNull { r ->
                r.fields["title"]?.let { "- $it [${r.fields["tags"] ?: ""}]" }
            }
            if (nLines.isNotEmpty()) aiSections.add("SECOND BRAIN TITLES:\n${nLines.joinToString("\n")}")
        }
        if (privacy.allowWisdomReflections && (reflections.isNotEmpty() || fearWorksheets.isNotEmpty())) {
            val recentWin = reflections.maxByOrNull { it.updatedAt }?.winsSummary?.take(120)
            val recentFear = fearWorksheets.maxByOrNull { it.updatedAt }?.title
            aiSections.add(
                listOfNotNull(
                    recentWin?.takeIf { it.isNotBlank() }?.let { "Latest win: $it" },
                    recentFear?.let { "Active fear-setting review: $it" },
                ).joinToString(" | ").let { "REFLECTIONS & WISDOM: $it" },
            )
        }
        if (conflicts.isNotEmpty()) aiSections.add("DETECTED CONFLICTS:\n${conflicts.joinToString("\n")}")

        val headline = when {
            alerts.any { it.severity == "bad" } -> "Action needed: reduce overload and protect recovery."
            alerts.isNotEmpty() -> "${alerts.size} optimization opportunity${if (alerts.size == 1) "" else "s"} identified."
            else -> "Systems aligned. Momentum is healthy."
        }

        return IntelligenceReport(
            headline = headline,
            trends = trends,
            behavioralPatterns = patterns,
            goalConflicts = conflicts,
            recommendations = recs.ifEmpty { listOf("Stay focused on your #1 ranked action and protect one deep-work block today.") },
            alerts = alerts,
            contextDigestForAi = aiSections.joinToString("\n\n"),
        )
    }
}

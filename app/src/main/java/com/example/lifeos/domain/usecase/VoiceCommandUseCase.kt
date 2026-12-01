package com.example.lifeos.domain.usecase

import com.example.lifeos.data.db.VoiceHistoryEntity
import com.example.lifeos.data.repository.LifeosRepository
import com.example.lifeos.domain.DailyReflection
import com.example.lifeos.domain.FeatureRecord
import com.example.lifeos.domain.Goal
import com.example.lifeos.domain.Habit
import com.example.lifeos.domain.HabitLog
import com.example.lifeos.domain.IntelligencePrivacyConfig
import com.example.lifeos.domain.ParsedVoiceIntent
import com.example.lifeos.domain.SecondBrainEngine
import com.example.lifeos.domain.TaskItem
import com.example.lifeos.domain.VoiceActionType
import com.example.lifeos.domain.VoiceExecutionResult
import com.example.lifeos.domain.VoiceIntentKind
import com.example.lifeos.domain.VoiceSettings
import com.example.lifeos.domain.computeDailyVictoryScore
import com.example.lifeos.domain.dateKeyFromMillis
import com.example.lifeos.domain.isClosedTask
import com.example.lifeos.domain.isHabitDelayed
import com.example.lifeos.domain.isOverdue
import com.example.lifeos.domain.UniversalToolRequest
import com.example.lifeos.domain.predictive.PredictiveEngine
import com.example.lifeos.domain.rankOpenTasks
import com.example.lifeos.domain.todayDateKey
import com.example.lifeos.domain.tools.UniversalToolRegistry
import com.example.lifeos.domain.voice.VoiceIntentParser
import com.example.lifeos.timer.FocusTimerManager
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

class VoiceCommandUseCase(
    private val repo: LifeosRepository,
    private val toolRegistry: UniversalToolRegistry = UniversalToolRegistry(repo),
) {
    private val json = Json { encodeDefaults = true }

    suspend fun handleTranscript(
        transcript: String,
        settings: VoiceSettings,
        confirmed: Boolean = false,
        privacy: IntelligencePrivacyConfig = IntelligencePrivacyConfig(),
    ): VoiceExecutionResult {
        val parsed = VoiceIntentParser.parse(transcript)
        return executeParsed(parsed, settings, confirmed, privacy)
    }

    suspend fun executeParsed(
        parsed: ParsedVoiceIntent,
        settings: VoiceSettings,
        confirmed: Boolean = false,
        privacy: IntelligencePrivacyConfig = IntelligencePrivacyConfig(),
    ): VoiceExecutionResult {
        if (parsed.rawTranscript.isBlank()) {
            return VoiceExecutionResult.Rejected("No speech or command text provided.")
        }

        val mustConfirm = parsed.kind == VoiceIntentKind.CONFIRMATION_REQUIRED &&
            (parsed.actionType != VoiceActionType.CREATE_GOAL || settings.confirmGoalCreation)
        if (mustConfirm && !confirmed) {
            val prompt = parsed.confirmationPrompt ?: "Confirm action: ${parsed.title}?"
            recordHistory(parsed, prompt, requiresConfirmation = true, confirmed = false, executed = false)
            return VoiceExecutionResult.NeedsConfirmation(parsed, prompt)
        }

        val now = System.currentTimeMillis()
        val today = todayDateKey(now)
        var navTarget: String? = null

        val response: String = when (parsed.actionType) {
            VoiceActionType.START_FOCUS -> {
                val mins = parsed.durationMinutes ?: 25
                if (mins !in FocusTimerManager.MIN_CUSTOM_MINUTES..FocusTimerManager.MAX_CUSTOM_MINUTES) {
                    val err = "Focus duration must be between 1 and ${FocusTimerManager.MAX_CUSTOM_MINUTES} minutes."
                    recordHistory(parsed, err, requiresConfirmation = false, confirmed = true, executed = false)
                    return VoiceExecutionResult.Rejected(err)
                }
                val out = toolRegistry.execute(
                    UniversalToolRequest(
                        toolId = "focus.start",
                        params = mapOf("minutes" to mins.toString(), "intention" to parsed.title.ifBlank { "${mins}m Voice Focus" }),
                        callerType = "VOICE",
                        confirmed = true,
                    ),
                    privacy = privacy,
                )
                navTarget = "focus"
                if (out.status == "SUCCEEDED") out.outputText else return VoiceExecutionResult.Rejected(out.errorMessage ?: out.outputText)
            }

            VoiceActionType.PAUSE_FOCUS -> {
                val out = toolRegistry.execute(
                    UniversalToolRequest(toolId = "focus.pause", callerType = "VOICE", confirmed = true),
                    privacy = privacy,
                )
                out.outputText
            }

            VoiceActionType.RESUME_FOCUS -> {
                val out = toolRegistry.execute(
                    UniversalToolRequest(toolId = "focus.resume", callerType = "VOICE", confirmed = true),
                    privacy = privacy,
                )
                out.outputText
            }

            VoiceActionType.RESET_FOCUS -> {
                FocusTimerManager.reset(repo.context)
                "Focus timer reset."
            }

            VoiceActionType.NAVIGATE -> {
                navTarget = parsed.targetRouteKey
                "Opening ${parsed.targetRouteKey?.replace('_', ' ') ?: "screen"}."
            }

            VoiceActionType.CREATE_TASK -> {
                val cleanTitle = parsed.title.trim()
                if (cleanTitle.length < 2) {
                    return VoiceExecutionResult.Rejected("Please specify a task title.")
                }
                val out = toolRegistry.execute(
                    UniversalToolRequest(
                        toolId = "task.create",
                        params = mapOf(
                            "title" to cleanTitle,
                            "priority" to parsed.priority,
                            "dueAt" to (parsed.dueDate ?: today),
                            "estimatedMinutes" to "25",
                        ),
                        callerType = "VOICE",
                        confirmed = true,
                    ),
                    privacy = privacy,
                )
                if (out.status == "SUCCEEDED") out.outputText else return VoiceExecutionResult.Rejected(out.errorMessage ?: out.outputText)
            }

            VoiceActionType.CREATE_GOAL -> {
                val cleanTitle = parsed.title.trim()
                if (cleanTitle.length < 3) {
                    return VoiceExecutionResult.Rejected("Goal title must be at least 3 characters.")
                }
                val out = toolRegistry.execute(
                    UniversalToolRequest(
                        toolId = "goal.create",
                        params = buildMap {
                            put("title", cleanTitle)
                            put("priority", parsed.priority)
                            parsed.dueDate?.let { put("targetDate", it) }
                        },
                        callerType = "VOICE",
                        confirmed = true,
                    ),
                    privacy = privacy,
                )
                if (out.status == "SUCCEEDED") out.outputText else return VoiceExecutionResult.Rejected(out.errorMessage ?: out.outputText)
            }

            VoiceActionType.CHECKIN_HABIT -> {
                val out = toolRegistry.execute(
                    UniversalToolRequest(
                        toolId = "habit.checkin",
                        params = mapOf("habitTitle" to parsed.title.trim()),
                        callerType = "VOICE",
                        confirmed = true,
                    ),
                    privacy = privacy,
                )
                if (out.status != "SUCCEEDED") {
                    val err = "No active habit matching \"${parsed.title}\" found."
                    recordHistory(parsed, err, requiresConfirmation = false, confirmed = true, executed = false)
                    return VoiceExecutionResult.Rejected(err)
                }
                out.outputText
            }

            VoiceActionType.VOICE_JOURNAL -> {
                val body = parsed.title.trim()
                if (body.isBlank()) return VoiceExecutionResult.Rejected("Voice journal entry cannot be empty.")
                val rec = FeatureRecord(
                    id = UUID.randomUUID().toString(),
                    fields = mapOf(
                        "title" to "Voice Journal ($today)",
                        "body" to body,
                        "tags" to "voice,journal",
                        "date" to today,
                    ),
                    status = "Voice Log",
                )
                repo.store.put("voice_journals", rec.id, rec)
                if (settings.saveVoiceJournalsToSecondBrain) {
                    repo.store.put("knowledge_notes", "vj_${rec.id}", rec)
                }
                "Saved voice journal entry to your local store."
            }

            VoiceActionType.SEARCH_RECORDS -> {
                val q = parsed.searchQuery.orEmpty().trim()
                val hits = SecondBrainEngine.searchAll(
                    query = q,
                    privacy = privacy,
                    notes = repo.store.list("knowledge_notes"),
                    goals = repo.store.list("goals"),
                    tasks = repo.store.list("tasks"),
                    habits = repo.store.list("habits"),
                    decisions = repo.store.list("decisions"),
                    reflections = repo.store.list<DailyReflection>("daily_reviews"),
                    books = repo.assets.books,
                )
                if (hits.isEmpty()) {
                    "No personal records matched \"$q\"."
                } else {
                    "Found ${hits.size} record(s) for \"$q\". Top matches: ${hits.take(3).joinToString("; ") { "${it.title} (${it.sourceType})" }}."
                }
            }

            VoiceActionType.DAILY_BRIEFING -> {
                buildSpokenBriefing(now)
            }

            VoiceActionType.DELETE_TASK -> {
                val needle = parsed.title.trim().lowercase()
                val tasks = repo.store.list<TaskItem>("tasks").filter { !isClosedTask(it) }
                val match = tasks.firstOrNull { it.title.lowercase().contains(needle) }
                if (match == null) {
                    return VoiceExecutionResult.Rejected("No open task matching \"${parsed.title}\".")
                }
                repo.store.remove(match.id)
                "Deleted task \"${match.title}\"."
            }

            VoiceActionType.LOG_WELLBEING -> {
                val out = toolRegistry.execute(
                    UniversalToolRequest(
                        toolId = "wellbeing.log",
                        params = mapOf(
                            "energy" to (parsed.wellbeingEnergy ?: 3).toString(),
                            "stress" to (parsed.wellbeingStress ?: 2).toString(),
                            "sleepHours" to (parsed.wellbeingSleepHours ?: 7.5).toString(),
                            "note" to "Voice check-in",
                        ),
                        callerType = "VOICE",
                        confirmed = true,
                    ),
                    privacy = privacy,
                )
                if (out.status == "SUCCEEDED") out.outputText else return VoiceExecutionResult.Rejected(out.errorMessage ?: out.outputText)
            }

            VoiceActionType.ASK_COACH -> {
                buildContextualAnswer(parsed.rawTranscript, now)
            }
        }

        recordHistory(
            parsed = parsed,
            responseText = response,
            requiresConfirmation = mustConfirm,
            confirmed = true,
            executed = true,
        )
        repo.store.logAudit("voice", "info", "Voice ${parsed.actionType.name}: ${parsed.title}", response)
        return VoiceExecutionResult.Executed(response, navTarget)
    }

    private suspend fun buildSpokenBriefing(now: Long): String {
        val today = todayDateKey(now)
        val goals = repo.store.list<Goal>("goals").filter { it.status == "active" }
        val tasks = repo.store.list<TaskItem>("tasks")
        val habits = repo.store.list<Habit>("habits").filter { it.active }
        val habitLogs = repo.store.list<HabitLog>("habit_logs")
        val focusSessions = repo.store.list<FeatureRecord>("focus_sessions")
        val ranked = rankOpenTasks(tasks, now)
        val overdueCount = ranked.count { isOverdue(it, now) }
        val dueHabits = habits.count { !isHabitDelayed(it, today) }
        val todayLogs = habitLogs.filter { it.dateKey == today }
        val doneHabits = todayLogs.map { it.habitId }.distinct().size
        val tasksDoneToday = tasks.count {
            it.status == "completed" && it.completedAt != null && dateKeyFromMillis(it.completedAt) == today
        }
        val earlyHabitWins = todayLogs.count { it.timingStatus == "early" }
        val focusMinutesToday = focusSessions
            .filter { (it.fields["date"] ?: dateKeyFromMillis(it.createdAt)) == today }
            .sumOf { it.fields["minutes"]?.toIntOrNull() ?: 0 }
        val victory = computeDailyVictoryScore(
            tasksDoneToday = tasksDoneToday,
            habitsDoneToday = doneHabits,
            activeHabitsDueToday = dueHabits,
            earlyHabitWins = earlyHabitWins,
            focusMinutesToday = focusMinutesToday,
        )
        val topTask = ranked.firstOrNull()?.title
        val pred = PredictiveEngine.evaluateAll(
            goals = goals,
            milestones = repo.store.list("milestones"),
            tasks = tasks,
            checkins = repo.store.list("checkins"),
            habits = habits,
            habitLogs = habitLogs,
            focusSessions = focusSessions,
            financeEntries = repo.store.list("finance_entries"),
            wellbeingEntries = repo.store.list("wellbeing_checkins"),
            nowMillis = now,
        )
        return buildString {
            append("Here is your LIFEOS daily briefing. ")
            append("You have ${goals.size} active goals, ${ranked.size} open tasks")
            if (overdueCount > 0) append(" including $overdueCount overdue")
            append(", $tasksDoneToday task(s) completed today, $doneHabits of $dueHabits habits checked in")
            if (focusMinutesToday > 0) append(", and ${focusMinutesToday}m of focus logged")
            append(". ")
            if (topTask != null) append("Your next best action is: $topTask. ")
            if (pred.highRiskCount > 0) {
                val topAlert = pred.predictions.firstOrNull { it.riskLevel.name in listOf("HIGH", "CRITICAL") }
                if (topAlert != null) append("Predictive alert: ${topAlert.domain.label} — ${topAlert.recommendedIntervention}")
            } else {
                append("Today's momentum score is ${victory.scorePercent}% (${victory.gradeLabel}).")
            }
        }
    }

    private suspend fun buildContextualAnswer(question: String, now: Long): String {
        val tasks = repo.store.list<TaskItem>("tasks")
        val goals = repo.store.list<Goal>("goals")
        val ranked = rankOpenTasks(tasks, now)
        val lower = question.lowercase()
        return when {
            lower.contains("next") || lower.contains("work on") || lower.contains("priority") -> {
                val top = ranked.firstOrNull()
                if (top != null) "Your highest-priority action is \"${top.title}\" (${top.priority}, ~${top.estimatedMinutes ?: 25} minutes)."
                else "You have no open tasks right now."
            }
            lower.contains("forecast") || lower.contains("risk") || lower.contains("predict") -> {
                val report = PredictiveEngine.evaluateAll(
                    goals = goals, milestones = repo.store.list("milestones"), tasks = tasks,
                    checkins = repo.store.list("checkins"), habits = repo.store.list("habits"),
                    habitLogs = repo.store.list("habit_logs"), focusSessions = repo.store.list("focus_sessions"),
                    financeEntries = repo.store.list("finance_entries"), wellbeingEntries = repo.store.list("wellbeing_checkins"),
                    nowMillis = now,
                )
                "Predictive summary: ${report.highRiskCount} high-risk area(s). ${report.predictions.first().let { "${it.domain.label}: ${it.predictedValue}." }}"
            }
            else -> buildSpokenBriefing(now)
        }
    }

    private suspend fun recordHistory(
        parsed: ParsedVoiceIntent,
        responseText: String,
        requiresConfirmation: Boolean,
        confirmed: Boolean,
        executed: Boolean,
    ) {
        repo.recordVoiceHistory(
            VoiceHistoryEntity(
                id = UUID.randomUUID().toString(),
                transcript = parsed.rawTranscript,
                intentType = parsed.kind.name,
                actionName = parsed.actionType.name,
                parsedActionJson = json.encodeToString(parsed),
                responseText = responseText,
                requiresConfirmation = requiresConfirmation,
                confirmed = confirmed,
                executed = executed,
                createdAt = System.currentTimeMillis(),
            ),
        )
    }
}

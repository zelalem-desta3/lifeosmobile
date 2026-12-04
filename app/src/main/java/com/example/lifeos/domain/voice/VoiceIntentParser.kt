package com.example.lifeos.domain.voice

import com.example.lifeos.domain.ParsedVoiceIntent
import com.example.lifeos.domain.VoiceActionType
import com.example.lifeos.domain.VoiceIntentKind
import com.example.lifeos.domain.parseNaturalDate
import java.time.LocalDate
import java.util.Locale

object VoiceIntentParser {
    private val NAVIGATION_TARGETS = listOf(
        listOf("command center", "dashboard") to "command_center",
        listOf("digital twin", "simulator", "future simulator") to "digital_twin",
        listOf("automation", "workflow") to "automation_studio",
        listOf("knowledge graph", "graph") to "knowledge_graph",
        listOf("career", "learning", "skills", "roadmap") to "career_learning",
        listOf("prediction", "predictive", "forecast") to "predictions",
        listOf("achievement", "xp", "challenge", "badge") to "achievements",
        listOf("system health", "diagnostics") to "system_health",
        listOf("email", "inbox", "gmail", "outlook", "connected account") to "integrations_center",
        listOf("device", "integrations", "calendar sync") to "device_integrations",
        listOf("agent", "orchestrator", "council") to "agents",
        listOf("planner", "tasks", "todo") to "planner",
        listOf("goal", "goals") to "goals",
        listOf("habit", "habits") to "habits",
        listOf("focus", "timer") to "focus",
        listOf("insight", "insights", "analytics") to "insights",
        listOf("coach") to "coach",
        listOf("settings", "preferences") to "settings",
        listOf("today", "home") to "today",
        listOf("vault") to "vault",
        listOf("library", "books") to "library",
        listOf("wisdom") to "wisdom",
        listOf("calendar", "agenda") to "calendar",
        listOf("decision", "decisions", "decision lab") to "decisions",
        listOf("voice", "voice assistant") to "voice",
        listOf("search", "second brain") to "search",
    )

    fun parse(rawInput: String, baseDate: LocalDate = LocalDate.now()): ParsedVoiceIntent {
        val raw = rawInput.trim()
        val lower = raw.lowercase(Locale.US).replace(Regex("\\s+"), " ")
        if (lower.isBlank()) {
            return ParsedVoiceIntent(
                rawTranscript = raw,
                kind = VoiceIntentKind.QUESTION,
                actionType = VoiceActionType.ASK_COACH,
                title = "",
                confidence = 0.0,
            )
        }

        // 1. Focus timer controls
        if (lower.contains("pause focus") || lower == "pause timer" || lower.contains("pause the focus")) {
            return ParsedVoiceIntent(raw, VoiceIntentKind.COMMAND, VoiceActionType.PAUSE_FOCUS, "Pause focus timer")
        }
        if (lower.contains("resume focus") || lower == "resume timer" || lower.contains("continue focus")) {
            return ParsedVoiceIntent(raw, VoiceIntentKind.COMMAND, VoiceActionType.RESUME_FOCUS, "Resume focus timer")
        }
        if (lower.contains("reset focus") || lower.contains("stop focus") || lower == "reset timer") {
            return ParsedVoiceIntent(raw, VoiceIntentKind.COMMAND, VoiceActionType.RESET_FOCUS, "Reset focus timer")
        }
        val focusMatch = Regex("""(?:start|begin|run)\s+(?:a\s+)?(\d{1,4})[\s-]*(?:minute|min|m)\s+(?:focus|deep work|sprint)(?:\s+(?:session|timer))?(?:\s+(?:on|for)\s+(.+))?""")
            .find(lower)
            ?: Regex("""focus\s+for\s+(\d{1,4})\s*(?:minute|min|minutes|m)(?:\s+(?:on|for)\s+(.+))?""")
                .find(lower)
        if (focusMatch != null || lower == "start focus" || lower == "start focus session" || lower == "start timer") {
            val mins = focusMatch?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 25
            val intention = focusMatch?.groupValues?.getOrNull(2)?.trim()?.takeIf { it.isNotBlank() } ?: ""
            return ParsedVoiceIntent(
                rawTranscript = raw,
                kind = VoiceIntentKind.COMMAND,
                actionType = VoiceActionType.START_FOCUS,
                title = intention.ifBlank { "${mins}m Focus Session" },
                durationMinutes = mins,
            )
        }

        // 2. Spoken daily briefing
        if (lower.contains("briefing") || lower.contains("morning brief") || lower.contains("speak today") || lower.contains("read my day")) {
            return ParsedVoiceIntent(raw, VoiceIntentKind.COMMAND, VoiceActionType.DAILY_BRIEFING, "Daily Briefing")
        }

        // 3. Voice journaling
        val journalPrefix = Regex("""^(?:journal|voice journal|log reflection|note to self)[:\s-]+(.+)$""").find(raw.trim())
            ?: Regex("""^(?:journal|voice journal|log reflection|note to self)[:\s-]+(.+)$""", RegexOption.IGNORE_CASE).find(raw.trim())
        if (journalPrefix != null) {
            return ParsedVoiceIntent(
                rawTranscript = raw,
                kind = VoiceIntentKind.COMMAND,
                actionType = VoiceActionType.VOICE_JOURNAL,
                title = journalPrefix.groupValues[1].trim(),
            )
        }

        // 4. Destructive delete requires confirmation
        val deleteMatch = Regex("""^(?:delete|remove)\s+(?:task|todo)\s+(.+)$""", RegexOption.IGNORE_CASE).find(raw.trim())
        if (deleteMatch != null) {
            val targetTitle = deleteMatch.groupValues[1].trim()
            return ParsedVoiceIntent(
                rawTranscript = raw,
                kind = VoiceIntentKind.CONFIRMATION_REQUIRED,
                actionType = VoiceActionType.DELETE_TASK,
                title = targetTitle,
                confirmationPrompt = "Confirm deleting task matching \"$targetTitle\"?",
            )
        }

        // 5. Voice goal creation (requires confirmation by default for safety)
        val goalMatch = Regex("""^(?:create|add|set|new)\s+(?:a\s+)?goal(?:\s+to)?\s+(.+)$""", RegexOption.IGNORE_CASE).find(raw.trim())
        if (goalMatch != null) {
            var body = goalMatch.groupValues[1].trim()
            var due: String? = null
            val byMatch = Regex("""\s+(?:by|before|on)\s+(today|tomorrow|next week|next month|\d{4}-\d{2}-\d{2}|\d{1,2}\s+[a-z]+)$""", RegexOption.IGNORE_CASE).find(body)
            if (byMatch != null) {
                due = parseNaturalDate(byMatch.groupValues[1], baseDate)
                body = body.removeRange(byMatch.range).trim()
            }
            val priority = extractPriority(body)
            body = stripPriorityWords(body)
            return ParsedVoiceIntent(
                rawTranscript = raw,
                kind = VoiceIntentKind.CONFIRMATION_REQUIRED,
                actionType = VoiceActionType.CREATE_GOAL,
                title = body,
                dueDate = due,
                priority = priority,
                confirmationPrompt = "Create goal \"$body\"${due?.let { " (target $it)" } ?: ""}?",
            )
        }

        // 6. Voice task creation
        if (lower == "add task" || lower == "create task" || lower == "schedule task" || lower == "new task") {
            return ParsedVoiceIntent(
                rawTranscript = raw,
                kind = VoiceIntentKind.COMMAND,
                actionType = VoiceActionType.CREATE_TASK,
                title = "",
                dueDate = baseDate.toString(),
            )
        }
        val explicitTaskMatch = Regex("""^(?:create|add|schedule)\s+(?:a\s+)?(?:task|todo)\s*(?:to|:)?\s+(.+)$""", RegexOption.IGNORE_CASE).find(raw)
        val remindTaskMatch = Regex("""^remind\s+me\s+to\s+(.+)$""", RegexOption.IGNORE_CASE).find(raw)
        val inlineTaskMatch = if (
            (lower.startsWith("create ") || lower.startsWith("add ") || lower.startsWith("schedule ")) &&
            lower.contains("task")
        ) {
            Regex("""^(?:create|add|schedule)\s+(?:a\s+)?(?:task\s+)?(.+)$""", RegexOption.IGNORE_CASE).find(raw)
        } else {
            null
        }
        val taskMatch = explicitTaskMatch ?: remindTaskMatch ?: inlineTaskMatch
        if (taskMatch != null) {
            var body = taskMatch.groupValues[1].trim()
            val priority = extractPriority(body)
            body = stripPriorityWords(body)
            var due: String? = null
            val dateMatch = Regex("""\s+(?:for|due|on|by)?\s*(today|tomorrow|next week|next month|\d{4}-\d{2}-\d{2}|\d{1,2}\s+[a-z]+)$""", RegexOption.IGNORE_CASE).find(body)
            if (dateMatch != null) {
                due = parseNaturalDate(dateMatch.groupValues[1], baseDate)
                if (due != null) body = body.removeRange(dateMatch.range).trim()
            }
            return ParsedVoiceIntent(
                rawTranscript = raw,
                kind = VoiceIntentKind.COMMAND,
                actionType = VoiceActionType.CREATE_TASK,
                title = body,
                dueDate = due ?: baseDate.toString(),
                priority = priority,
            )
        }

        // 6b. Voice wellbeing check-in ("log wellbeing energy 4 stress 2 sleep 7.5")
        if (lower.startsWith("log wellbeing") || lower.startsWith("wellbeing ") ||
            (lower.contains("energy ") && (lower.contains("stress ") || lower.contains("sleep ")))
        ) {
            val energy = Regex("""energy\s+(\d)""").find(lower)?.groupValues?.getOrNull(1)?.toIntOrNull()?.coerceIn(1, 5)
            val stress = Regex("""stress\s+(\d)""").find(lower)?.groupValues?.getOrNull(1)?.toIntOrNull()?.coerceIn(1, 5)
            val sleep = Regex("""sleep\s+(\d+(?:\.\d+)?)""").find(lower)?.groupValues?.getOrNull(1)?.toDoubleOrNull()?.coerceIn(0.0, 24.0)
            if (energy != null || stress != null || sleep != null) {
                return ParsedVoiceIntent(
                    rawTranscript = raw,
                    kind = VoiceIntentKind.COMMAND,
                    actionType = VoiceActionType.LOG_WELLBEING,
                    title = "Wellbeing Check-in",
                    wellbeingEnergy = energy ?: 3,
                    wellbeingStress = stress ?: 2,
                    wellbeingSleepHours = sleep ?: 7.5,
                )
            }
        }

        // 7. Voice habit check-in
        val habitMatch = Regex("""^(?:check in|log habit|complete habit|did habit|mark habit)\s+(.+)$""", RegexOption.IGNORE_CASE).find(raw.trim())
            ?: Regex("""^(?:did|completed|finished)\s+(?:my\s+)?(.+?)\s+habit$""", RegexOption.IGNORE_CASE).find(raw.trim())
        if (habitMatch != null) {
            return ParsedVoiceIntent(
                rawTranscript = raw,
                kind = VoiceIntentKind.COMMAND,
                actionType = VoiceActionType.CHECKIN_HABIT,
                title = habitMatch.groupValues[1].trim(),
            )
        }

        // 8. Voice search
        val searchMatch = Regex("""^(?:search|find|lookup|look up)\s+(?:records|notes|everything|my)?\s*(?:about|for|matching)?\s*(.+)$""", RegexOption.IGNORE_CASE).find(raw.trim())
        if (searchMatch != null) {
            val q = searchMatch.groupValues[1].trim()
            return ParsedVoiceIntent(
                rawTranscript = raw,
                kind = VoiceIntentKind.COMMAND,
                actionType = VoiceActionType.SEARCH_RECORDS,
                title = q,
                searchQuery = q,
            )
        }

        // 9. Voice navigation
        if (lower.startsWith("open ") || lower.startsWith("go to ") || lower.startsWith("navigate to ") || lower.startsWith("show ")) {
            val matchedRoute = NAVIGATION_TARGETS.firstOrNull { (keys, _) -> keys.any { k -> lower.contains(k) } }
            if (matchedRoute != null) {
                return ParsedVoiceIntent(
                    rawTranscript = raw,
                    kind = VoiceIntentKind.COMMAND,
                    actionType = VoiceActionType.NAVIGATE,
                    title = "Open ${matchedRoute.second.replace('_', ' ')}",
                    targetRouteKey = matchedRoute.second,
                )
            }
        }

        // 10. Question vs fallback
        val isQuestion = lower.endsWith("?") ||
            listOf("what", "how", "why", "when", "should", "which", "who", "can i", "am i").any { lower.startsWith("$it ") }
        return ParsedVoiceIntent(
            rawTranscript = raw,
            kind = if (isQuestion) VoiceIntentKind.QUESTION else VoiceIntentKind.QUESTION,
            actionType = VoiceActionType.ASK_COACH,
            title = raw,
            confidence = if (isQuestion) 0.85 else 0.65,
        )
    }

    private fun extractPriority(text: String): String {
        val l = text.lowercase(Locale.US)
        return when {
            l.contains("critical") || l.contains("urgent") -> "critical"
            l.contains("high priority") || l.contains("priority high") -> "high"
            l.contains("low priority") || l.contains("priority low") -> "low"
            else -> "medium"
        }
    }

    private fun stripPriorityWords(text: String): String =
        text.replace(Regex("""\b(?:priority\s+(?:critical|high|medium|low)|(?:critical|high|low)\s+priority)\b""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\s+"), " ")
            .trim()
}

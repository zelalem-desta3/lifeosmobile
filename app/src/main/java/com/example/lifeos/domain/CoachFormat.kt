package com.example.lifeos.domain

enum class CoachSectionKind(val title: String) {
    NEXT("NEXT ACTION"),
    DATA("LIFEOS DATA"),
    ASSUMPTION("ASSUMPTION"),
    ALTERNATIVE("ALTERNATIVES"),
    QUESTION("QUESTION"),
    EFFORT("ESTIMATED EFFORT"),
}

data class CoachSection(val kind: CoachSectionKind, val body: String)
data class ParsedCoachReply(val intro: String, val sections: List<CoachSection>, val effort: String? = null)

object CoachFormat {
    private val LABELS = mapOf(
        "NEXT ACTION" to CoachSectionKind.NEXT, "NEXT ACTIONS" to CoachSectionKind.NEXT,
        "NEXT STEP" to CoachSectionKind.NEXT, "NEXT STEPS" to CoachSectionKind.NEXT,
        "RECOMMENDED NEXT STEP" to CoachSectionKind.NEXT, "RECOMMENDED ACTION" to CoachSectionKind.NEXT,
        "RECOMMENDATION" to CoachSectionKind.NEXT, "DO THIS NEXT" to CoachSectionKind.NEXT,
        "START HERE" to CoachSectionKind.NEXT, "DO THIS FIRST" to CoachSectionKind.NEXT,
        "LIFEOS DATA" to CoachSectionKind.DATA, "WHY" to CoachSectionKind.DATA,
        "WHY THIS FIRST" to CoachSectionKind.DATA, "WHY THIS" to CoachSectionKind.DATA,
        "WHY THIS NEXT" to CoachSectionKind.DATA, "YOUR DATA" to CoachSectionKind.DATA,
        "FROM YOUR RECORDS" to CoachSectionKind.DATA, "EVIDENCE" to CoachSectionKind.DATA,
        "WHAT I SEE" to CoachSectionKind.DATA, "WHAT THE DATA SHOWS" to CoachSectionKind.DATA,
        "DATA" to CoachSectionKind.DATA, "WHAT LIFEOS SHOWS" to CoachSectionKind.DATA,
        "ASSUMPTION" to CoachSectionKind.ASSUMPTION, "ASSUMPTIONS" to CoachSectionKind.ASSUMPTION,
        "ASSUMING" to CoachSectionKind.ASSUMPTION, "WHAT I'M ASSUMING" to CoachSectionKind.ASSUMPTION,
        "PROPOSAL" to CoachSectionKind.ALTERNATIVE, "PROPOSALS" to CoachSectionKind.ALTERNATIVE,
        "ALTERNATIVE" to CoachSectionKind.ALTERNATIVE, "ALTERNATIVES" to CoachSectionKind.ALTERNATIVE,
        "OPTIONS" to CoachSectionKind.ALTERNATIVE, "OTHER OPTIONS" to CoachSectionKind.ALTERNATIVE,
        "BACKUP OPTION" to CoachSectionKind.ALTERNATIVE, "BACKUP OPTIONS" to CoachSectionKind.ALTERNATIVE,
        "IF THAT DOESN'T FIT" to CoachSectionKind.ALTERNATIVE, "IF THIS DOESN'T FIT" to CoachSectionKind.ALTERNATIVE,
        "ESTIMATED EFFORT" to CoachSectionKind.EFFORT, "EFFORT" to CoachSectionKind.EFFORT,
        "TIME ESTIMATE" to CoachSectionKind.EFFORT, "ESTIMATE" to CoachSectionKind.EFFORT,
        "QUESTION" to CoachSectionKind.QUESTION, "QUESTIONS" to CoachSectionKind.QUESTION,
        "ONE QUESTION" to CoachSectionKind.QUESTION, "QUESTION FOR YOU" to CoachSectionKind.QUESTION,
        "BEFORE I REFINE THIS" to CoachSectionKind.QUESTION,
    )

    private fun normalizeLabel(raw: String): String =
        raw.replace(Regex("\\([^)]*\\)"), " ")
            .replace(Regex("[*_`#:：.\\-– ]+$"), "")
            .replace(Regex("^[*_`#\\s\\d.)]+"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
            .uppercase()

    private fun matchLabelLine(rawLine: String): Pair<CoachSectionKind, String>? {
        val line = rawLine.trim()
        if (line.isEmpty() || line.length > 220) return null

        Regex("^#{1,6}\\s+(.*)$").matchEntire(line)?.let { heading ->
            val hText = heading.groupValues[1]
            val parts = hText.split(Regex("[:：]"), limit = 2)
            val fullKind = LABELS[normalizeLabel(hText)]
            val partKind = LABELS[normalizeLabel(parts[0])]
            val kind = fullKind ?: partKind ?: return null
            val rest = if (fullKind != null || parts.size < 2) "" else parts[1].trim()
            return kind to rest
        }

        Regex("^(\\*\\*|__)\\s*([^*_\\n]{2,60}?)\\s*(\\*\\*|__)\\s*[:：]?\\s*(.*)$").matchEntire(line)?.let { bold ->
            val kind = LABELS[normalizeLabel(bold.groupValues[2])] ?: return null
            return kind to bold.groupValues[4].trim()
        }

        Regex("^([A-Z][A-Z '’()/&-]{2,40}?)\\s*(?:[:：]\\s*(.*))?$").matchEntire(line)?.let { upper ->
            val kind = LABELS[normalizeLabel(upper.groupValues[1])] ?: return null
            return kind to upper.groupValues[2].trim()
        }
        return null
    }

    fun parseCoachReply(content: String): ParsedCoachReply {
        val lines = content.replace("\r\n", "\n").split("\n")
        val intro = mutableListOf<String>()
        val rawSections = mutableListOf<CoachSection>()
        var currentKind: CoachSectionKind? = null
        val currentBody = mutableListOf<String>()
        var inFence = false

        fun flush() {
            currentKind?.let { rawSections.add(CoachSection(it, currentBody.joinToString("\n").trim())) }
            currentKind = null
            currentBody.clear()
        }

        for (line in lines) {
            if (Regex("^\\s*(```|~~~)").containsMatchIn(line)) inFence = !inFence
            val match = if (inFence) null else matchLabelLine(line)
            if (match != null) {
                flush()
                currentKind = match.first
                if (match.second.isNotEmpty()) currentBody.add(match.second)
            } else {
                if (currentKind != null) currentBody.add(line) else intro.add(line)
            }
        }
        flush()

        val nonEmpty = rawSections.filter { it.body.isNotEmpty() }
        if (nonEmpty.isEmpty()) return ParsedCoachReply(content.trim(), emptyList())

        val effort = nonEmpty.firstOrNull { it.kind == CoachSectionKind.EFFORT }
            ?.body?.lines()?.firstOrNull()?.replace(Regex("[*_`#.]"), "")?.trim()

        val merged = linkedMapOf<CoachSectionKind, String>()
        for (sec in nonEmpty) {
            if (sec.kind == CoachSectionKind.EFFORT) continue
            merged[sec.kind] = if (sec.kind in merged) "${merged[sec.kind]}\n\n${sec.body}" else sec.body
        }
        val order = listOf(
            CoachSectionKind.NEXT, CoachSectionKind.DATA,
            CoachSectionKind.ASSUMPTION, CoachSectionKind.ALTERNATIVE, CoachSectionKind.QUESTION,
        )
        val sorted = order.mapNotNull { kind -> merged[kind]?.let { CoachSection(kind, it) } }
        return ParsedCoachReply(intro.joinToString("\n").trim(), sorted, effort?.takeIf { it.isNotEmpty() })
    }

    fun nextActionTitle(body: String): String {
        val plain = body.lines().firstOrNull { it.isNotBlank() } ?: body
        var text = plain.replace(Regex("[*_`#>\\-]"), " ")
            .replace(Regex("^\\s*(action|step|do this|next action)\\s*[:\\-–]\\s*", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (text.isEmpty()) text = "Next action from LIFEOS Coach"
        if (text.length <= 140) return text.trimEnd('.', ' ')
        return text.take(137).trimEnd('.', ' ') + "…"
    }

    @kotlinx.serialization.Serializable
    data class CoachActionProposal(
        val type: String = "CREATE_TASKS", // CREATE_GOAL | CREATE_MILESTONE | CREATE_TASKS | CREATE_TASK | CREATE_HABIT | RESCHEDULE_TASKS | BUILD_DAILY_SCHEDULE | GENERATE_WEEKLY_PLAN | RECOMMEND_GOAL_ADJUSTMENT
        val title: String = "",
        val explanation: String = "",
        val sourceContext: String = "",
        val priority: String = "high",
        val dueDate: String? = null,
        val estimatedMinutes: Int? = null,
        val category: String = "personal",
        val targetDate: String? = null,
        val goalId: String? = null,
        val minimumAction: String? = null,
        val journeyDays: Int = 21,
        val cadence: String = "daily",
        val tasks: List<AiProposalTaskSpec> = emptyList(),
        val recommendedStatus: String? = null,
    )

    private val SUPPORTED_ACTION_TYPES = setOf(
        "CREATE_GOAL",
        "CREATE_MILESTONE",
        "CREATE_TASKS",
        "CREATE_TASK",
        "CREATE_HABIT",
        "RESCHEDULE_TASKS",
        "BUILD_DAILY_SCHEDULE",
        "GENERATE_WEEKLY_PLAN",
        "RECOMMEND_GOAL_ADJUSTMENT",
    )

    private val actionJson = kotlinx.serialization.json.Json { ignoreUnknownKeys = true; isLenient = true }

    fun normalizeActionType(raw: String): String {
        val up = raw.trim().uppercase()
        return if (up == "CREATE_TASK") "CREATE_TASKS" else up
    }

    fun validateProposal(proposal: AiProposal): AiProposal {
        val errors = mutableListOf<String>()
        val normType = normalizeActionType(proposal.actionType)
        if (normType !in SUPPORTED_ACTION_TYPES) {
            errors.add("Unsupported action type: ${proposal.actionType}")
        }
        if (proposal.title.isBlank() && proposal.tasksBatch.isEmpty()) {
            errors.add("Proposal title or task batch cannot be empty.")
        }
        if (proposal.estimatedMinutes != null && proposal.estimatedMinutes !in 1..720) {
            errors.add("Estimated minutes must be between 1 and 720.")
        }
        proposal.dueDate?.takeIf { it.isNotBlank() }?.let {
            if (!isValidGoalDate(it.take(10))) errors.add("Invalid dueDate format (expected YYYY-MM-DD).")
        }
        proposal.targetDate?.takeIf { it.isNotBlank() }?.let {
            if (!isValidGoalDate(it.take(10))) errors.add("Invalid targetDate format (expected YYYY-MM-DD).")
        }
        if (normType == "CREATE_HABIT" && proposal.journeyDays !in listOf(21, 42, 63)) {
            errors.add("Habit journeyDays must be 21, 42, or 63.")
        }
        return proposal.copy(
            actionType = normType,
            validationErrors = errors,
            isValid = errors.isEmpty(),
        )
    }

    fun parseAiProposals(
        content: String,
        messageId: String = "",
        defaultSourceContext: String = "LIFEOS Personal Intelligence",
        nowMillis: Long = System.currentTimeMillis(),
    ): Pair<String, List<AiProposal>> {
        val blockRegex = Regex("```json\\s*(\\[.*?\\]|\\{.*?\\})\\s*```", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        val proposals = mutableListOf<AiProposal>()
        val cleaned = content.replace(blockRegex) { match ->
            val rawJson = match.groupValues[1].trim()
            val decodedList = runCatching {
                if (rawJson.startsWith("[")) {
                    actionJson.decodeFromString<List<CoachActionProposal>>(rawJson)
                } else {
                    listOf(actionJson.decodeFromString<CoachActionProposal>(rawJson))
                }
            }.getOrDefault(emptyList())
            decodedList.forEachIndexed { idx, raw ->
                val normType = normalizeActionType(raw.type)
                val cleanTitle = raw.title.trim().ifEmpty {
                    raw.tasks.firstOrNull()?.title?.trim().orEmpty()
                }
                if (cleanTitle.isNotBlank() || normType in listOf("RESCHEDULE_TASKS", "BUILD_DAILY_SCHEDULE")) {
                    val dedup = "${normType}_${cleanTitle.lowercase()}_${raw.dueDate ?: raw.targetDate ?: ""}"
                    val base = AiProposal(
                        id = if (messageId.isNotBlank()) "prop_${messageId}_$idx" else java.util.UUID.randomUUID().toString(),
                        createdAt = nowMillis,
                        updatedAt = nowMillis,
                        messageId = messageId,
                        actionType = normType,
                        title = cleanTitle.ifBlank { normType.replace('_', ' ') },
                        explanation = raw.explanation.ifBlank { "Proposed by AI Coach based on your active goals and schedule." },
                        sourceContext = raw.sourceContext.ifBlank { defaultSourceContext },
                        goalId = raw.goalId,
                        priority = raw.priority.ifBlank { "medium" },
                        category = raw.category.ifBlank { "personal" },
                        dueDate = raw.dueDate,
                        targetDate = raw.targetDate,
                        estimatedMinutes = raw.estimatedMinutes,
                        minimumAction = raw.minimumAction,
                        journeyDays = if (raw.journeyDays in listOf(21, 42, 63)) raw.journeyDays else 21,
                        cadence = raw.cadence.ifBlank { "daily" },
                        tasksBatch = raw.tasks.ifEmpty {
                            if (normType == "CREATE_TASKS" || normType == "GENERATE_WEEKLY_PLAN" || normType == "BUILD_DAILY_SCHEDULE") {
                                if (cleanTitle.isNotBlank()) listOf(AiProposalTaskSpec(cleanTitle, raw.priority, raw.dueDate, raw.estimatedMinutes)) else emptyList()
                            } else emptyList()
                        },
                        recommendedStatus = raw.recommendedStatus,
                        dedupKey = dedup,
                    )
                    proposals.add(validateProposal(base))
                }
            }
            ""
        }
        val strippedHeading = cleaned
            .replace(Regex("(?im)^#{1,6}\\s*ACTION_JSON\\s*$"), "")
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()
        return strippedHeading to proposals
    }

    fun parseActionProposals(content: String): Pair<String, List<CoachActionProposal>> {
        val blockRegex = Regex("```json\\s*(\\[.*?\\]|\\{.*?\\})\\s*```", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        val proposals = mutableListOf<CoachActionProposal>()
        val cleaned = content.replace(blockRegex) { match ->
            val rawJson = match.groupValues[1].trim()
            val decodedList = runCatching {
                if (rawJson.startsWith("[")) {
                    actionJson.decodeFromString<List<CoachActionProposal>>(rawJson)
                } else {
                    listOf(actionJson.decodeFromString<CoachActionProposal>(rawJson))
                }
            }.getOrDefault(emptyList())
            proposals.addAll(decodedList.filter { it.title.isNotBlank() || it.tasks.isNotEmpty() })
            ""
        }
        val strippedHeading = cleaned
            .replace(Regex("(?im)^#{1,6}\\s*ACTION_JSON\\s*$"), "")
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()
        return strippedHeading to proposals
    }
}

data class FeatureFieldSpec(
    val key: String,
    val label: String,
    val placeholder: String,
    val multiline: Boolean = false,
    val numeric: Boolean = false,
    val decimal: Boolean = false,
    val required: Boolean = false,
    val maxLength: Int = 500,
)

data class FeatureModuleSpec(
    val id: String,
    val title: String,
    val eyebrow: String,
    val description: String,
    val collection: String,
    val fields: List<FeatureFieldSpec>,
    val statusLabels: List<String>,
    val emptyTitle: String,
    val emptyHint: String,
)

object FeatureCatalog {
    val modules: Map<String, FeatureModuleSpec> = mapOf(
        "strategist" to FeatureModuleSpec(
            id = "strategist",
            title = "AI Strategy Studio",
            eyebrow = "PERSONAL INTELLIGENCE",
            description = "Turn an important ambition into a clear strategy, assumptions, obstacles and next actions. Use the AI Coach to challenge and refine your plan.",
            collection = "strategy_plans",
            fields = listOf(
                FeatureFieldSpec("title", "What outcome are you pursuing?", "e.g. Move into a senior security engineering role", required = true, maxLength = 120),
                FeatureFieldSpec("why", "Why does this matter?", "Your reason and desired impact", multiline = true, maxLength = 1000),
                FeatureFieldSpec("success", "How will you measure success?", "A measurable result or clear evidence", multiline = true, maxLength = 600),
                FeatureFieldSpec("nextAction", "Next action (within 48 hours)", "The smallest meaningful action", required = true, maxLength = 300),
                FeatureFieldSpec("obstacles", "Main obstacles and assumptions", "What could block progress? What are you assuming?", multiline = true, maxLength = 1000),
                FeatureFieldSpec("reviewDate", "Review date (YYYY-MM-DD)", "2026-12-01", maxLength = 10),
            ),
            statusLabels = listOf("Draft", "Active", "On hold", "Completed"),
            emptyTitle = "No strategies yet",
            emptyHint = "Start with one outcome that matters and define its next action.",
        ),
        "finance" to FeatureModuleSpec(
            id = "finance",
            title = "Finance Intelligence",
            eyebrow = "PERSONAL RESOURCES",
            description = "Track cash flow, budgets and savings locally. Amounts are recorded in the currency you choose; projections are planning aids, not financial advice.",
            collection = "finance_entries",
            fields = listOf(
                FeatureFieldSpec("title", "Transaction", "e.g. Monthly salary or groceries", required = true, maxLength = 120),
                FeatureFieldSpec("amount", "Amount", "0.00", decimal = true, required = true, maxLength = 18),
                FeatureFieldSpec("currency", "Currency code", "USD, ETB, EUR…", maxLength = 3),
                FeatureFieldSpec("category", "Category", "Income, rent, food, transport…", maxLength = 60),
                FeatureFieldSpec("date", "Date (YYYY-MM-DD)", todayDateKey(), maxLength = 10),
                FeatureFieldSpec("note", "Note", "Optional context", multiline = true, maxLength = 500),
            ),
            statusLabels = listOf("Expense", "Income", "Transfer"),
            emptyTitle = "No transactions yet",
            emptyHint = "Add an income or expense to start understanding your cash flow.",
        ),
        "knowledge" to FeatureModuleSpec(
            id = "knowledge",
            title = "Second Brain",
            eyebrow = "PERSONAL KNOWLEDGE",
            description = "Capture ideas, lessons and research; connect each note to a project or goal so knowledge turns into action.",
            collection = "knowledge_notes",
            fields = listOf(
                FeatureFieldSpec("title", "Note title", "A useful idea worth keeping", required = true, maxLength = 140),
                FeatureFieldSpec("body", "Your note", "Write the insight in your own words…", multiline = true, required = true, maxLength = 5000),
                FeatureFieldSpec("tags", "Tags (comma-separated)", "career, security, learning", maxLength = 240),
                FeatureFieldSpec("source", "Source or reference", "Book, URL, person, project…", maxLength = 500),
                FeatureFieldSpec("nextAction", "How could you apply it?", "One practical action", maxLength = 400),
            ),
            statusLabels = listOf("Inbox", "Reviewed", "Applied", "Archived"),
            emptyTitle = "Your second brain is ready",
            emptyHint = "Save a useful idea, then review and apply it.",
        ),
        "skills" to FeatureModuleSpec(
            id = "skills",
            title = "Skill Development",
            eyebrow = "GROWTH ENGINE",
            description = "Track demonstrated competence, deliberate practice and evidence—not just courses watched.",
            collection = "skill_tracks",
            fields = listOf(
                FeatureFieldSpec("title", "Skill", "e.g. Network automation with Python", required = true, maxLength = 120),
                FeatureFieldSpec("level", "Current level (0–5)", "1", numeric = true, maxLength = 1),
                FeatureFieldSpec("targetLevel", "Target level (1–5)", "4", numeric = true, maxLength = 1),
                FeatureFieldSpec("practice", "Weekly practice target (hours)", "5", decimal = true, maxLength = 6),
                FeatureFieldSpec("evidence", "Evidence of competence", "Projects, labs, assessments or work outcomes", multiline = true, maxLength = 1000),
                FeatureFieldSpec("nextAction", "Next practice task", "What will you build or practice next?", maxLength = 400),
            ),
            statusLabels = listOf("Learning", "Practicing", "Demonstrated", "Paused"),
            emptyTitle = "No skill tracks yet",
            emptyHint = "Choose one skill and define what proof of improvement looks like.",
        ),
        "projects" to FeatureModuleSpec(
            id = "projects",
            title = "Project Execution",
            eyebrow = "DELIVERY SYSTEM",
            description = "Break a major outcome into deliverables, owners, deadlines and blockers.",
            collection = "execution_projects",
            fields = listOf(
                FeatureFieldSpec("title", "Project name", "A concrete project outcome", required = true, maxLength = 140),
                FeatureFieldSpec("objective", "Definition of done", "What must be true for this project to be complete?", multiline = true, maxLength = 1000),
                FeatureFieldSpec("milestone", "Next milestone", "The next verifiable deliverable", maxLength = 300),
                FeatureFieldSpec("dueDate", "Target date (YYYY-MM-DD)", "2026-12-15", maxLength = 10),
                FeatureFieldSpec("blockers", "Risks or blockers", "Dependencies, risks, missing decisions…", multiline = true, maxLength = 1000),
                FeatureFieldSpec("nextAction", "Next action", "A task small enough to start", required = true, maxLength = 300),
            ),
            statusLabels = listOf("Not started", "In progress", "Blocked", "Completed"),
            emptyTitle = "No projects in execution",
            emptyHint = "Add a project with a clear definition of done and next milestone.",
        ),
        "wellbeing" to FeatureModuleSpec(
            id = "wellbeing",
            title = "Life Balance",
            eyebrow = "SUSTAINABLE PROGRESS",
            description = "Use private self-reported check-ins to notice patterns in energy, stress and recovery. Not a medical assessment.",
            collection = "wellbeing_checkins",
            fields = listOf(
                FeatureFieldSpec("title", "Check-in title", "Daily reflection", required = true, maxLength = 100),
                FeatureFieldSpec("energy", "Energy (1–5)", "3", numeric = true, maxLength = 1),
                FeatureFieldSpec("stress", "Stress (1–5)", "2", numeric = true, maxLength = 1),
                FeatureFieldSpec("sleep", "Sleep (hours)", "7.5", decimal = true, maxLength = 5),
                FeatureFieldSpec("movement", "Movement / recovery", "Walk, exercise, rest…", maxLength = 300),
                FeatureFieldSpec("note", "Reflection", "What do you need more or less of?", multiline = true, maxLength = 1000),
            ),
            statusLabels = listOf("Logged", "Needs attention"),
            emptyTitle = "Start with a check-in",
            emptyHint = "A short honest reflection is more useful than a perfect score.",
        ),
    )
}

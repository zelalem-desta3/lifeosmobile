package com.example.lifeos.domain.tools

import com.example.lifeos.data.db.AiMemoryEntity
import com.example.lifeos.data.db.KnowledgeEdgeEntity
import com.example.lifeos.data.db.UniversalToolExecutionEntity
import com.example.lifeos.data.repository.LifeosRepository
import com.example.lifeos.domain.AgentPermissionConfig
import com.example.lifeos.domain.AutonomyState
import com.example.lifeos.domain.CareerObjective
import com.example.lifeos.domain.Checkin
import com.example.lifeos.domain.DataScope
import com.example.lifeos.domain.DecisionRecord
import com.example.lifeos.domain.FeatureRecord
import com.example.lifeos.domain.Goal
import com.example.lifeos.domain.Habit
import com.example.lifeos.domain.HabitLog
import com.example.lifeos.domain.IntelligencePrivacyConfig
import com.example.lifeos.domain.KnowledgeRelationType
import com.example.lifeos.domain.LearningRoadmap
import com.example.lifeos.domain.Milestone
import com.example.lifeos.domain.SkillItem
import com.example.lifeos.domain.TaskItem
import com.example.lifeos.domain.ToolParamSpec
import com.example.lifeos.domain.UniversalToolOutcome
import com.example.lifeos.domain.UniversalToolRequest
import com.example.lifeos.domain.UniversalToolSpec
import com.example.lifeos.domain.agent.AgentToolRegistry
import com.example.lifeos.domain.ai.AiMemoryEngine
import com.example.lifeos.domain.autonomy.AutonomyDecisionStatus
import com.example.lifeos.domain.autonomy.AutonomyPolicyEngine
import com.example.lifeos.domain.career.CareerLearningEngine
import com.example.lifeos.domain.finance.FinanceIntelligenceEngine
import com.example.lifeos.domain.isValidGoalDate
import com.example.lifeos.domain.knowledge.KnowledgeGraphEngine
import com.example.lifeos.domain.predictive.PredictiveEngine
import com.example.lifeos.domain.rankOpenTasks
import com.example.lifeos.domain.summarizeFinance
import com.example.lifeos.domain.todayDateKey
import com.example.lifeos.domain.usecase.SystemDiagnosticsUseCase
import com.example.lifeos.timer.FocusTimerManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.coroutineContext
import kotlin.math.roundToInt

/**
 * Centralized LIFEOS 10.0 Universal Tool Execution Engine.
 * Every Voice command, AI Coach tool call, Multi-Agent action, and Automation tool routes cleanly
 * with parameter validation, scope authorization, dedup protection, timeout, cancellation, and audit logging.
 */
class UniversalToolRegistry(private val repo: LifeosRepository) {

    private val activeJobs = ConcurrentHashMap<String, Job>()

    val specs: List<UniversalToolSpec> = listOf(
        UniversalToolSpec(
            toolId = "goal.list",
            name = "List Active Goals",
            description = "Returns active goals, priorities, and target dates.",
            requiredScope = DataScope.GOALS,
        ),
        UniversalToolSpec(
            toolId = "goal.create",
            name = "Create Goal",
            description = "Creates a new validated goal in Room.",
            requiredScope = DataScope.GOALS,
            isWriteAction = true,
            requiresConfirmationByDefault = true,
            params = listOf(
                ToolParamSpec("title", "string", required = true, description = "Goal title (min 3 chars)"),
                ToolParamSpec("priority", "string", required = false, description = "low | medium | high | critical"),
                ToolParamSpec("targetDate", "string", required = false, description = "YYYY-MM-DD"),
            ),
        ),
        UniversalToolSpec(
            toolId = "task.list_ranked",
            name = "List Ranked Open Tasks",
            description = "Returns top priority & overdue open tasks.",
            requiredScope = DataScope.TASKS,
            params = listOf(ToolParamSpec("limit", "int", required = false, description = "Max tasks (1..25)")),
        ),
        UniversalToolSpec(
            toolId = "task.create",
            name = "Create Task",
            description = "Creates a new task in the Planner.",
            requiredScope = DataScope.TASKS,
            isWriteAction = true,
            params = listOf(
                ToolParamSpec("title", "string", required = true, description = "Task title (min 2 chars)"),
                ToolParamSpec("priority", "string", required = false, description = "low | medium | high | critical"),
                ToolParamSpec("dueAt", "string", required = false, description = "YYYY-MM-DD"),
                ToolParamSpec("estimatedMinutes", "int", required = false, description = "Minutes (5..480)"),
            ),
        ),
        UniversalToolSpec(
            toolId = "task.complete",
            name = "Complete Task",
            description = "Marks an open task completed by ID or exact title match.",
            requiredScope = DataScope.TASKS,
            isWriteAction = true,
            params = listOf(
                ToolParamSpec("taskId", "string", required = false),
                ToolParamSpec("title", "string", required = false),
            ),
        ),
        UniversalToolSpec(
            toolId = "habit.checkin",
            name = "Check In Habit",
            description = "Logs completion for an active habit today.",
            requiredScope = DataScope.HABITS,
            isWriteAction = true,
            params = listOf(
                ToolParamSpec("habitTitle", "string", required = true, description = "Habit title or ID"),
            ),
        ),
        UniversalToolSpec(
            toolId = "focus.start",
            name = "Start Focus Session",
            description = "Starts the real Android FocusTimerManager session.",
            requiredScope = DataScope.FOCUS,
            isWriteAction = true,
            params = listOf(
                ToolParamSpec("minutes", "int", required = true, description = "Duration in minutes (1..180)"),
                ToolParamSpec("intention", "string", required = false),
            ),
        ),
        UniversalToolSpec(
            toolId = "focus.pause",
            name = "Pause Focus Session",
            description = "Pauses the running FocusTimerManager session.",
            requiredScope = DataScope.FOCUS,
            isWriteAction = true,
        ),
        UniversalToolSpec(
            toolId = "finance.summary",
            name = "Finance Cash-Flow Summary",
            description = "Computes net cash flow, expenses, and savings rate.",
            requiredScope = DataScope.FINANCE,
        ),
        UniversalToolSpec(
            toolId = "finance.log_entry",
            name = "Log Finance Transaction",
            description = "Records an income or expense entry in Finance Intelligence.",
            requiredScope = DataScope.FINANCE,
            isWriteAction = true,
            params = listOf(
                ToolParamSpec("title", "string", required = true),
                ToolParamSpec("amount", "double", required = true),
                ToolParamSpec("kind", "string", required = false, description = "Expense | Income"),
                ToolParamSpec("category", "string", required = false),
            ),
        ),
        UniversalToolSpec(
            toolId = "knowledge.search",
            name = "Search Knowledge Graph",
            description = "Searches all authorized Knowledge Graph nodes.",
            requiredScope = DataScope.KNOWLEDGE,
            params = listOf(ToolParamSpec("query", "string", required = true)),
        ),
        UniversalToolSpec(
            toolId = "predictive.evaluate",
            name = "Run Predictive Intelligence",
            description = "Computes statistical risk forecasts across all domains.",
            requiredScope = DataScope.GOALS,
        ),
        UniversalToolSpec(
            toolId = "career.skill_gaps",
            name = "Analyze Career Skill Gaps",
            description = "Computes open proficiency gaps for active career objectives.",
            requiredScope = DataScope.CAREER_LEARNING,
        ),
        UniversalToolSpec(
            toolId = "memory.save",
            name = "Save AI Memory",
            description = "Stores an approved personal preference or constraint in AI Memory.",
            requiredScope = DataScope.KNOWLEDGE,
            isWriteAction = true,
            params = listOf(
                ToolParamSpec("content", "string", required = true),
                ToolParamSpec("category", "string", required = false),
            ),
        ),
        UniversalToolSpec(
            toolId = "memory.recall",
            name = "Recall AI Memories",
            description = "Retrieves relevant stored personal AI memories.",
            requiredScope = DataScope.KNOWLEDGE,
            params = listOf(ToolParamSpec("query", "string", required = false)),
        ),
        UniversalToolSpec(
            toolId = "system.diagnostics",
            name = "Run System Health Diagnostics",
            description = "Checks Room integrity, workers, alarms, and backup health.",
            requiredScope = DataScope.ACHIEVEMENTS,
            defaultTimeoutMs = 8_000L,
        ),
        UniversalToolSpec(
            toolId = "milestone.create",
            name = "Create Goal Milestone",
            description = "Adds a milestone under a specified or active goal.",
            requiredScope = DataScope.GOALS,
            isWriteAction = true,
            params = listOf(
                ToolParamSpec("title", "string", required = true, description = "Milestone title (min 2 chars)"),
                ToolParamSpec("goalId", "string", required = false, description = "Optional goal ID"),
                ToolParamSpec("targetDate", "string", required = false, description = "YYYY-MM-DD"),
            ),
        ),
        UniversalToolSpec(
            toolId = "checkin.log",
            name = "Log Daily Goal Check-In",
            description = "Records an on_track/behind/blocked check-in for an active goal.",
            requiredScope = DataScope.GOALS,
            isWriteAction = true,
            params = listOf(
                ToolParamSpec("status", "string", required = false, description = "on_track | behind | blocked"),
                ToolParamSpec("goalId", "string", required = false),
                ToolParamSpec("nextAction", "string", required = false),
            ),
        ),
        UniversalToolSpec(
            toolId = "focus.resume",
            name = "Resume Focus Session",
            description = "Resumes the paused or ready FocusTimerManager session.",
            requiredScope = DataScope.FOCUS,
            isWriteAction = true,
        ),
        UniversalToolSpec(
            toolId = "note.create",
            name = "Save Second Brain Note",
            description = "Creates a searchable knowledge note in Second Brain.",
            requiredScope = DataScope.KNOWLEDGE,
            isWriteAction = true,
            params = listOf(
                ToolParamSpec("title", "string", required = true),
                ToolParamSpec("body", "string", required = false),
                ToolParamSpec("tags", "string", required = false),
            ),
        ),
        UniversalToolSpec(
            toolId = "knowledge.link",
            name = "Link Knowledge Graph Nodes",
            description = "Creates a typed Knowledge Graph edge between two entity IDs.",
            requiredScope = DataScope.KNOWLEDGE,
            isWriteAction = true,
            params = listOf(
                ToolParamSpec("fromId", "string", required = true),
                ToolParamSpec("toId", "string", required = true),
                ToolParamSpec("relationType", "string", required = false, description = "supports | blocks | depends_on | prepares_for"),
                ToolParamSpec("notes", "string", required = false),
            ),
        ),
        UniversalToolSpec(
            toolId = "decision.list",
            name = "List Decision Lab Records",
            description = "Lists recent decisions and chosen options from Decision Lab.",
            requiredScope = DataScope.GOALS,
            params = listOf(ToolParamSpec("limit", "int", required = false)),
        ),
        UniversalToolSpec(
            toolId = "wellbeing.log",
            name = "Log Wellbeing Check-In",
            description = "Records energy, stress, sleep hours, and optional note in Life Balance.",
            requiredScope = DataScope.WELLBEING,
            isWriteAction = true,
            params = listOf(
                ToolParamSpec("energy", "int", required = false, description = "1..5"),
                ToolParamSpec("stress", "int", required = false, description = "1..5"),
                ToolParamSpec("sleepHours", "double", required = false, description = "0..24"),
                ToolParamSpec("note", "string", required = false),
            ),
        ),
        UniversalToolSpec(
            toolId = "project.summary",
            name = "Execution Projects Summary",
            description = "Summarizes active Execution Projects and milestone readiness.",
            requiredScope = DataScope.GOALS,
        ),
        UniversalToolSpec(
            toolId = "security.posture",
            name = "Personal Security Posture",
            description = "Audits vault lock, encryption, privacy scopes, and emergency kill switches.",
            requiredScope = DataScope.ACHIEVEMENTS,
        ),
        UniversalToolSpec(
            toolId = "automation.status",
            name = "Automation & Autonomy Status",
            description = "Reports enabled workflows, emergency switch, and execution stats.",
            requiredScope = DataScope.TASKS,
        ),
        UniversalToolSpec(
            toolId = "finance.health",
            name = "Financial Health Command Center",
            description = "Computes Financial Health Score, budgets, savings goals, debts, and anomalies.",
            requiredScope = DataScope.FINANCE,
        ),
    )

    fun getSpec(toolId: String): UniversalToolSpec? = specs.firstOrNull { it.toolId == toolId }

    fun describeToolsForPrompt(): String = specs.joinToString("\n") { spec ->
        val pDesc = if (spec.params.isEmpty()) "none" else spec.params.joinToString { "${it.name}:${it.type}${if (it.required) "*" else ""}" }
        "- ${spec.toolId} (${spec.description}) params=[$pDesc]"
    }

    suspend fun cancelExecution(executionId: String): Boolean {
        val job = activeJobs[executionId]
        if (job != null) {
            job.cancel(CancellationException("Cancelled by user"))
            withContext(NonCancellable) {
                repo.dao.listUniversalToolExecutions(100).firstOrNull { it.id == executionId }?.let { existing ->
                    repo.recordUniversalToolExecution(existing.copy(status = "CANCELLED", errorMessage = "Cancelled by user"))
                }
            }
            return true
        }
        val existing = repo.dao.listUniversalToolExecutions(100).firstOrNull { it.id == executionId } ?: return false
        repo.recordUniversalToolExecution(
            existing.copy(status = "CANCELLED", errorMessage = "Cancelled by user"),
        )
        return true
    }

    suspend fun execute(
        request: UniversalToolRequest,
        privacy: IntelligencePrivacyConfig = IntelligencePrivacyConfig(),
        perms: AgentPermissionConfig = AgentPermissionConfig(),
        executionIdOverride: String? = null,
        extraWorkDelayMs: Long = 0L,
        autonomyState: AutonomyState? = null,
    ): UniversalToolOutcome {
        val started = System.currentTimeMillis()
        val execId = executionIdOverride ?: UUID.randomUUID().toString()
        val spec = getSpec(request.toolId)
        val inputSummary = request.params.entries.joinToString { "${it.key}=${it.value.take(40)}" }.take(220)

        suspend fun recordAndReturn(
            status: String,
            authorized: Boolean,
            output: String,
            data: Map<String, String> = emptyMap(),
            err: String? = null,
        ): UniversalToolOutcome {
            val dur = (System.currentTimeMillis() - started).coerceAtLeast(0L)
            repo.recordUniversalToolExecution(
                UniversalToolExecutionEntity(
                    id = execId,
                    toolId = request.toolId,
                    callerType = request.callerType,
                    callerId = request.callerId,
                    authorized = authorized,
                    dedupKey = request.dedupKey,
                    status = status,
                    durationMs = dur,
                    inputSummary = inputSummary,
                    outputSummary = output.take(280),
                    errorMessage = err.orEmpty().take(240),
                    createdAt = started,
                ),
            )
            return UniversalToolOutcome(
                executionId = execId,
                toolId = request.toolId,
                status = status,
                authorized = authorized,
                outputText = output,
                structuredData = data,
                durationMs = dur,
                errorMessage = err,
            )
        }

        if (spec == null) {
            return recordAndReturn("VALIDATION_FAILED", false, "Unknown tool: ${request.toolId}", err = "Unknown tool ID")
        }

        if (!AgentToolRegistry.isScopeAuthorized(spec.requiredScope, privacy, perms)) {
            return recordAndReturn("DENIED", false, "Blocked: ${spec.requiredScope.name} scope disabled in Privacy/Agent permissions.", err = "Scope denied")
        }

        val validationError = validateParams(spec, request.params)
        if (validationError != null) {
            return recordAndReturn("VALIDATION_FAILED", true, validationError, err = validationError)
        }

        if (autonomyState != null && spec.isWriteAction) {
            val risk = AutonomyPolicyEngine.classifyToolRisk(spec.toolId)
            val isBgCaller = request.callerType in listOf("AUTOMATION", "AGENT")
            val isForegroundAssistant = request.callerType in listOf("COACH", "VOICE")
            val isHighRisk = risk in setOf(
                com.example.lifeos.domain.autonomy.AutonomyActionRisk.FINANCIAL,
                com.example.lifeos.domain.autonomy.AutonomyActionRisk.SECURITY_OR_VAULT,
                com.example.lifeos.domain.autonomy.AutonomyActionRisk.DESTRUCTIVE,
                com.example.lifeos.domain.autonomy.AutonomyActionRisk.GOAL_OR_MAJOR_CREATE,
            )
            val decision = when {
                autonomyState.emergencyStopped -> AutonomyPolicyEngine.evaluate(
                    state = autonomyState,
                    risk = risk,
                    explicitUserConfirmed = request.confirmed,
                    callerIsAutonomousBackground = true,
                )
                autonomyState.globalPaused && (isBgCaller || isForegroundAssistant) -> AutonomyPolicyEngine.evaluate(
                    state = autonomyState,
                    risk = risk,
                    explicitUserConfirmed = request.confirmed,
                    callerIsAutonomousBackground = true,
                )
                isForegroundAssistant && !isHighRisk && !spec.requiresConfirmationByDefault &&
                    autonomyState.level != com.example.lifeos.domain.AutonomyLevel.LEVEL_0_OBSERVE ->
                    com.example.lifeos.domain.autonomy.AutonomyDecision(
                        AutonomyDecisionStatus.ALLOW_AUTOMATIC,
                        "Permitted for user-initiated ${request.callerType} request.",
                    )
                else -> AutonomyPolicyEngine.evaluate(
                    state = autonomyState,
                    risk = risk,
                    explicitUserConfirmed = request.confirmed,
                    callerIsAutonomousBackground = isBgCaller,
                )
            }
            when (decision.status) {
                AutonomyDecisionStatus.BLOCKED_PAUSED_OR_STOPPED -> {
                    return recordAndReturn("DENIED", false, decision.reason, err = decision.reason)
                }
                AutonomyDecisionStatus.REQUIRE_CONFIRMATION -> {
                    return recordAndReturn("CONFIRMATION_REQUIRED", true, decision.reason)
                }
                AutonomyDecisionStatus.ALLOW_AUTOMATIC -> Unit
            }
        }

        if (spec.requiresConfirmationByDefault && !request.confirmed) {
            return recordAndReturn(
                "CONFIRMATION_REQUIRED",
                true,
                "Confirmation required before executing ${spec.name}.",
            )
        }

        if (request.dedupKey.isNotBlank()) {
            val prev = repo.dao.findUniversalToolExecutionByDedupKey(request.dedupKey)
            if (prev != null) {
                return UniversalToolOutcome(
                    executionId = prev.id,
                    toolId = request.toolId,
                    status = "DEDUP_SKIPPED",
                    authorized = true,
                    outputText = "Skipped duplicate execution (already completed as ${prev.id}): ${prev.outputSummary}",
                    durationMs = 0L,
                )
            }
        }

        val timeoutMs = request.timeoutMs ?: spec.defaultTimeoutMs
        val currentJob = coroutineContext[Job]
        if (currentJob != null) activeJobs[execId] = currentJob
        repo.recordUniversalToolExecution(
            UniversalToolExecutionEntity(
                id = execId,
                toolId = request.toolId,
                callerType = request.callerType,
                callerId = request.callerId,
                authorized = true,
                dedupKey = request.dedupKey,
                status = "RUNNING",
                durationMs = 0L,
                inputSummary = inputSummary,
                outputSummary = "Executing ${spec.name}",
                errorMessage = "",
                createdAt = started,
            ),
        )

        return try {
            val (output, data) = withTimeout(timeoutMs) {
                if (extraWorkDelayMs > 0L) kotlinx.coroutines.delay(extraWorkDelayMs)
                dispatchTool(request.toolId, request.params, privacy)
            }
            recordAndReturn("SUCCEEDED", true, output, data)
        } catch (_: TimeoutCancellationException) {
            withContext(NonCancellable) {
                recordAndReturn("TIMEOUT", true, "Tool ${spec.name} timed out after ${timeoutMs}ms.", err = "Timeout after ${timeoutMs}ms")
            }
        } catch (ce: CancellationException) {
            withContext(NonCancellable) {
                recordAndReturn("CANCELLED", true, "Tool execution cancelled.", err = ce.message)
            }
        } catch (err: Exception) {
            recordAndReturn("FAILED", true, err.message ?: "Execution failed", err = err.message ?: err.javaClass.simpleName)
        } finally {
            activeJobs.remove(execId)
        }
    }

    private fun validateParams(spec: UniversalToolSpec, params: Map<String, String>): String? {
        for (p in spec.params) {
            val v = params[p.name]?.trim().orEmpty()
            if (p.required && v.isEmpty()) return "Missing required parameter '${p.name}'."
            if (v.isNotEmpty()) {
                when (p.type) {
                    "int" -> if (v.toIntOrNull() == null) return "Parameter '${p.name}' must be an integer."
                    "double" -> if (v.toDoubleOrNull() == null) return "Parameter '${p.name}' must be a valid number."
                }
                if ((p.name == "dueAt" || p.name == "targetDate") && !isValidGoalDate(v.take(10))) {
                    return "Parameter '${p.name}' must be YYYY-MM-DD."
                }
            }
        }
        return null
    }

    private suspend fun dispatchTool(
        toolId: String,
        params: Map<String, String>,
        privacy: IntelligencePrivacyConfig,
    ): Pair<String, Map<String, String>> {
        val now = System.currentTimeMillis()
        val today = todayDateKey(now)
        return when (toolId) {
            "goal.list" -> {
                val active = repo.store.list<Goal>("goals").filter { it.status == "active" }
                val summary = if (active.isEmpty()) "No active goals."
                else active.joinToString("; ") { "${it.title} (${it.priority})" }
                summary to mapOf("count" to active.size.toString())
            }

            "goal.create" -> {
                val title = params["title"]!!.trim()
                require(title.length >= 3) { "Goal title must be at least 3 characters." }
                val priority = normalizePriority(params["priority"])
                val goal = Goal(
                    id = UUID.randomUUID().toString(),
                    title = title,
                    priority = priority,
                    targetDate = params["targetDate"]?.takeIf { it.isNotBlank() },
                )
                repo.store.put("goals", goal.id, goal)
                "Created goal \"${goal.title}\" (${goal.priority})." to mapOf("goalId" to goal.id)
            }

            "task.list_ranked" -> {
                val limit = (params["limit"]?.toIntOrNull() ?: 8).coerceIn(1, 25)
                val ranked = rankOpenTasks(repo.store.list("tasks"), now).take(limit)
                val summary = if (ranked.isEmpty()) "No open tasks."
                else ranked.joinToString("; ") { "${it.title} (${it.priority})" }
                summary to mapOf("count" to ranked.size.toString())
            }

            "task.create" -> {
                val title = params["title"]!!.trim()
                require(title.length >= 2) { "Task title must be at least 2 characters." }
                val priority = normalizePriority(params["priority"])
                val mins = (params["estimatedMinutes"]?.toIntOrNull() ?: 25).coerceIn(5, 480)
                val due = params["dueAt"]?.trim()?.takeIf { it.isNotBlank() } ?: today
                val task = TaskItem(
                    id = UUID.randomUUID().toString(),
                    title = title,
                    priority = priority,
                    dueAt = due,
                    estimatedMinutes = mins,
                )
                repo.store.put("tasks", task.id, task)
                "Created task \"${task.title}\" (due $due, ${mins}m)." to mapOf("taskId" to task.id)
            }

            "task.complete" -> {
                val tasks = repo.store.list<TaskItem>("tasks").filter { it.status != "completed" }
                val byId = params["taskId"]?.let { id -> tasks.firstOrNull { it.id == id } }
                val needle = params["title"]?.trim()?.lowercase().orEmpty()
                val target = byId ?: tasks.firstOrNull { it.title.lowercase().contains(needle) && needle.isNotBlank() }
                    ?: throw IllegalStateException("No matching open task found.")
                repo.store.put("tasks", target.id, target.copy(status = "completed", completedAt = now), target.createdAt)
                "Completed task \"${target.title}\"." to mapOf("taskId" to target.id)
            }

            "habit.checkin" -> {
                val needle = params["habitTitle"]!!.trim().lowercase()
                val habits = repo.store.list<Habit>("habits").filter { it.active }
                val match = habits.firstOrNull { it.id == needle || it.title.lowercase().contains(needle) || needle.contains(it.title.lowercase()) }
                    ?: throw IllegalStateException("No active habit matching '$needle'.")
                val existing = repo.store.list<HabitLog>("habit_logs").firstOrNull { it.habitId == match.id && it.dateKey == today }
                val log = HabitLog(
                    id = existing?.id ?: UUID.randomUUID().toString(),
                    habitId = match.id,
                    dateKey = today,
                    value = match.target ?: 1.0,
                    note = "Logged via Universal Tool",
                )
                repo.store.put("habit_logs", log.id, log, existing?.createdAt)
                "Checked in habit \"${match.title}\" for $today." to mapOf("habitId" to match.id, "logId" to log.id)
            }

            "focus.start" -> {
                val mins = params["minutes"]!!.toInt()
                require(mins in FocusTimerManager.MIN_CUSTOM_MINUTES..FocusTimerManager.MAX_CUSTOM_MINUTES) {
                    "Duration must be between 1 and ${FocusTimerManager.MAX_CUSTOM_MINUTES} minutes."
                }
                val intention = params["intention"]?.takeIf { it.isNotBlank() } ?: "${mins}m Focus Session"
                if (FocusTimerManager.state.value.isRunning) FocusTimerManager.pause(repo.context)
                FocusTimerManager.setDurationMinutes(repo.context, mins)
                FocusTimerManager.updateMeta(repo.context, intention, "Started by tool", null)
                FocusTimerManager.startOrResume(repo.context)
                "Started $mins-minute focus session ($intention)." to mapOf("minutes" to mins.toString())
            }

            "focus.pause" -> {
                FocusTimerManager.pause(repo.context)
                "Focus timer paused." to emptyMap()
            }

            "finance.summary" -> {
                val entries = repo.store.list<FeatureRecord>("finance_entries")
                val fin = summarizeFinance(entries)
                "Net cash flow ${fin.netCashFlow.roundToInt()} ${fin.currency} (income ${fin.totalIncome.roundToInt()}, expenses ${fin.totalExpenses.roundToInt()}, savings ${fin.savingsRatePct}%)." to
                    mapOf("netCashFlow" to fin.netCashFlow.toString(), "currency" to fin.currency)
            }

            "finance.log_entry" -> {
                val amount = params["amount"]!!.toDouble()
                require(amount > 0.0) { "Amount must be greater than zero." }
                val kind = if (params["kind"]?.equals("Income", ignoreCase = true) == true) "Income" else "Expense"
                val rec = FeatureRecord(
                    id = UUID.randomUUID().toString(),
                    fields = mapOf(
                        "title" to params["title"]!!.trim(),
                        "amount" to amount.toString(),
                        "kind" to kind,
                        "category" to (params["category"]?.ifBlank { "General" } ?: "General"),
                        "date" to today,
                    ),
                    status = kind,
                )
                repo.store.put("finance_entries", rec.id, rec)
                "Logged $kind '${params["title"]}' for $amount." to mapOf("entryId" to rec.id)
            }

            "knowledge.search" -> {
                val q = params["query"]!!.trim()
                val nodes = KnowledgeGraphEngine.buildAllNodes(
                    goals = repo.store.list("goals"),
                    milestones = repo.store.list("milestones"),
                    tasks = repo.store.list("tasks"),
                    projects = repo.store.list("execution_projects"),
                    habits = repo.store.list("habits"),
                    books = repo.assets.books,
                    notes = repo.store.list("knowledge_notes"),
                    decisions = repo.store.list("decisions"),
                    questionnaireRuns = repo.store.list("questionnaires"),
                    templates = repo.assets.templates,
                    skills = repo.store.list("skills_inventory"),
                    roadmaps = repo.store.list("learning_roadmaps"),
                    careerObjectives = repo.store.list("career_objectives"),
                    privacy = privacy,
                )
                val hits = KnowledgeGraphEngine.searchNodes(q, null, nodes).take(6)
                val summary = if (hits.isEmpty()) "No records matched '$q'."
                else hits.joinToString("; ") { "[${it.type.label}] ${it.title}" }
                summary to mapOf("hitCount" to hits.size.toString())
            }

            "predictive.evaluate" -> {
                val report = PredictiveEngine.evaluateAll(
                    goals = repo.store.list("goals"),
                    milestones = repo.store.list("milestones"),
                    tasks = repo.store.list("tasks"),
                    checkins = repo.store.list("checkins"),
                    habits = repo.store.list("habits"),
                    habitLogs = repo.store.list("habit_logs"),
                    focusSessions = repo.store.list("focus_sessions"),
                    financeEntries = repo.store.list("finance_entries"),
                    wellbeingEntries = repo.store.list("wellbeing_checkins"),
                    skills = repo.store.list("skills_inventory"),
                    roadmaps = repo.store.list("learning_roadmaps"),
                    careerObjectives = repo.store.list("career_objectives"),
                    nowMillis = now,
                )
                val top = report.predictions.joinToString("; ") { "${it.domain.label}=${it.riskLevel.name}" }
                "${report.highRiskCount} high-risk area(s). $top" to mapOf("highRiskCount" to report.highRiskCount.toString())
            }

            "career.skill_gaps" -> {
                val gaps = CareerLearningEngine.analyzeSkillGaps(
                    repo.store.list<CareerObjective>("career_objectives"),
                    repo.store.list<SkillItem>("skills_inventory"),
                )
                val summary = if (gaps.isEmpty()) "No open skill gaps."
                else gaps.take(5).joinToString("; ") { "${it.skillName} L${it.currentLevel}->L${it.targetLevel}" }
                summary to mapOf("gapCount" to gaps.size.toString())
            }

            "memory.save" -> {
                val mem = AiMemoryEngine.buildMemoryEntity(
                    content = params["content"]!!,
                    category = params["category"] ?: "preference",
                    sourceType = "tool",
                    nowMillis = now,
                )
                repo.saveAiMemory(mem)
                "Saved AI memory: \"${mem.content.take(80)}\"" to mapOf("memoryId" to mem.id)
            }

            "memory.recall" -> {
                val all = repo.listAiMemories()
                val q = params["query"].orEmpty()
                val matches = if (q.isBlank()) all.take(5) else all.filter { it.content.contains(q, ignoreCase = true) || it.tags.contains(q, ignoreCase = true) }.take(5)
                val summary = if (matches.isEmpty()) "No matching AI memories." else matches.joinToString("; ") { it.content }
                summary to mapOf("count" to matches.size.toString())
            }

            "system.diagnostics" -> {
                val dash = SystemDiagnosticsUseCase(repo).runFullHealthCheck(probeRemote = false)
                "Health ${dash.overallStatus.name}: ${dash.checks.count { it.status.name == "HEALTHY" }}/${dash.checks.size} checks healthy." to
                    mapOf("overallStatus" to dash.overallStatus.name)
            }

            "milestone.create" -> {
                val title = params["title"]!!.trim()
                require(title.length >= 2) { "Milestone title must be at least 2 characters." }
                val activeGoals = repo.store.list<Goal>("goals").filter { it.status == "active" }
                val targetGoalId = params["goalId"]?.takeIf { id -> activeGoals.any { it.id == id } }
                    ?: activeGoals.firstOrNull()?.id
                    ?: throw IllegalStateException("No active goal available for milestone.")
                val ms = Milestone(
                    id = UUID.randomUUID().toString(),
                    goalId = targetGoalId,
                    title = title,
                    targetDate = params["targetDate"]?.trim()?.takeIf { it.isNotBlank() },
                )
                repo.store.put("milestones", ms.id, ms)
                "Created milestone \"${ms.title}\"." to mapOf("milestoneId" to ms.id, "goalId" to targetGoalId)
            }

            "checkin.log" -> {
                val activeGoals = repo.store.list<Goal>("goals").filter { it.status == "active" }
                val targetGoalId = params["goalId"]?.takeIf { id -> activeGoals.any { it.id == id } }
                    ?: activeGoals.firstOrNull()?.id
                    ?: throw IllegalStateException("No active goal available for check-in.")
                val status = when (params["status"]?.trim()?.lowercase()) {
                    "on_track", "behind", "blocked" -> params["status"]!!.trim().lowercase()
                    else -> "on_track"
                }
                val ch = Checkin(
                    id = UUID.randomUUID().toString(),
                    goalId = targetGoalId,
                    dateKey = today,
                    status = status,
                    nextAction = params["nextAction"]?.trim()?.takeIf { it.isNotBlank() },
                )
                repo.store.put("checkins", ch.id, ch)
                "Logged check-in ($status) for goal $targetGoalId." to mapOf("checkinId" to ch.id)
            }

            "focus.resume" -> {
                FocusTimerManager.startOrResume(repo.context)
                "Focus timer resumed." to mapOf("isRunning" to FocusTimerManager.state.value.isRunning.toString())
            }

            "note.create" -> {
                val title = params["title"]!!.trim()
                require(title.length >= 2) { "Note title must be at least 2 characters." }
                val rec = FeatureRecord(
                    id = UUID.randomUUID().toString(),
                    fields = mapOf(
                        "title" to title,
                        "body" to (params["body"]?.trim()?.ifBlank { title } ?: title),
                        "tags" to (params["tags"]?.trim().orEmpty()),
                    ),
                    status = "Inbox",
                )
                repo.store.put("knowledge_notes", rec.id, rec)
                "Saved Second Brain note \"$title\"." to mapOf("noteId" to rec.id)
            }

            "knowledge.link" -> {
                val fromId = params["fromId"]!!.trim()
                val toId = params["toId"]!!.trim()
                require(fromId != toId) { "Cannot link a node to itself." }
                val allNodes = KnowledgeGraphEngine.buildAllNodes(
                    goals = repo.store.list("goals"),
                    milestones = repo.store.list("milestones"),
                    tasks = repo.store.list("tasks"),
                    projects = repo.store.list("execution_projects"),
                    habits = repo.store.list("habits"),
                    books = repo.assets.books,
                    notes = repo.store.list("knowledge_notes"),
                    decisions = repo.store.list("decisions"),
                    questionnaireRuns = repo.store.list("questionnaires"),
                    templates = repo.assets.templates,
                    skills = repo.store.list("skills_inventory"),
                    roadmaps = repo.store.list("learning_roadmaps"),
                    careerObjectives = repo.store.list("career_objectives"),
                    privacy = privacy,
                )
                val fromNode = allNodes.firstOrNull { it.id == fromId }
                    ?: throw IllegalStateException("Source node '$fromId' not found or not authorized.")
                val toNode = allNodes.firstOrNull { it.id == toId }
                    ?: throw IllegalStateException("Target node '$toId' not found or not authorized.")
                val rel = KnowledgeRelationType.entries.firstOrNull {
                    it.key.equals(params["relationType"]?.trim(), ignoreCase = true)
                } ?: KnowledgeRelationType.SUPPORTS
                val edge = KnowledgeEdgeEntity(
                    id = UUID.randomUUID().toString(),
                    fromId = fromNode.id,
                    fromType = fromNode.type.key,
                    toId = toNode.id,
                    toType = toNode.type.key,
                    relationType = rel.key,
                    label = rel.label,
                    strength = 0.85,
                    notes = params["notes"]?.trim().orEmpty(),
                    createdAt = now,
                    updatedAt = now,
                )
                repo.saveKnowledgeEdge(edge)
                "Linked \"${fromNode.title}\" --[${rel.label}]--> \"${toNode.title}\"." to mapOf("edgeId" to edge.id)
            }

            "decision.list" -> {
                val limit = (params["limit"]?.toIntOrNull() ?: 6).coerceIn(1, 20)
                val decs = repo.store.list<DecisionRecord>("decisions").take(limit)
                val summary = if (decs.isEmpty()) "No Decision Lab records found."
                else decs.joinToString("; ") { "${it.title} (${it.status})" }
                summary to mapOf("count" to decs.size.toString())
            }

            "wellbeing.log" -> {
                val energy = (params["energy"]?.toIntOrNull() ?: 3).coerceIn(1, 5)
                val stress = (params["stress"]?.toIntOrNull() ?: 2).coerceIn(1, 5)
                val sleep = (params["sleepHours"]?.toDoubleOrNull() ?: 7.5).coerceIn(0.0, 24.0)
                val rec = FeatureRecord(
                    id = UUID.randomUUID().toString(),
                    fields = mapOf(
                        "title" to "Wellbeing ($today)",
                        "energy" to energy.toString(),
                        "stress" to stress.toString(),
                        "sleep" to sleep.toString(),
                        "movement" to "Logged",
                        "note" to params["note"]?.trim().orEmpty(),
                    ),
                    status = if (stress >= 4 || energy <= 2) "Needs attention" else "Logged",
                )
                repo.store.put("wellbeing_checkins", rec.id, rec)
                "Logged wellbeing (Energy $energy/5, Stress $stress/5, Sleep ${sleep}h)." to mapOf("entryId" to rec.id)
            }

            "project.summary" -> {
                val projects = repo.store.list<FeatureRecord>("execution_projects")
                val active = projects.filter { !it.status.equals("Completed", ignoreCase = true) }
                val summary = if (projects.isEmpty()) "No execution projects tracked."
                else "${projects.size} projects (${active.size} active): ${active.take(4).joinToString { it.fields["title"].orEmpty().ifBlank { it.status } }}"
                summary to mapOf("totalProjects" to projects.size.toString(), "activeProjects" to active.size.toString())
            }

            "security.posture" -> {
                val autoKilled = repo.isAutomationEmergencyDisabled()
                val geminiPresent = repo.secureStorage.getGeminiApiKey().isNotEmpty()
                "Vault active; emergency kill=${if (autoKilled) "ENGAGED" else "clear"}; key=${if (geminiPresent) "encrypted" else "none"}." to
                    mapOf("emergencyKilled" to autoKilled.toString(), "geminiKeyEncrypted" to geminiPresent.toString())
            }

            "automation.status" -> {
                val wfs = repo.listAutomationWorkflows()
                val killed = repo.isAutomationEmergencyDisabled()
                val enabled = wfs.count { it.enabled && it.userPermitted }
                "Automation ${if (killed) "STOPPED" else "ACTIVE"}: $enabled/${wfs.size} workflow(s) armed." to
                    mapOf("totalWorkflows" to wfs.size.toString(), "armed" to enabled.toString())
            }

            "finance.health" -> {
                val report = FinanceIntelligenceEngine.analyze(
                    entries = repo.store.list("finance_entries"),
                    budgets = repo.store.list("finance_budgets"),
                    savingsGoals = repo.store.list("finance_savings"),
                    debts = repo.store.list("finance_debts"),
                    recurring = repo.store.list("finance_recurring"),
                )
                report.summaryText to mapOf("healthScore" to report.healthScore.toString(), "currency" to report.currency)
            }

            else -> throw IllegalArgumentException("Unhandled tool $toolId")
        }
    }

    private fun normalizePriority(raw: String?): String = when (raw?.trim()?.lowercase()) {
        "low", "medium", "high", "critical" -> raw.trim().lowercase()
        else -> "medium"
    }
}

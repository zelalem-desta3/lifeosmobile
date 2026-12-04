package com.example.lifeos.domain.action

import com.example.lifeos.domain.SubTaskItem
import com.example.lifeos.domain.TaskItem
import com.example.lifeos.domain.isClosedTask
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.UUID

data class TaskTemplatePreset(
    val id: String,
    val name: String,
    val defaultTitle: String,
    val priority: String,
    val estimatedMinutes: Int,
    val contextTag: String,
    val recurrence: String,
    val checklistTitles: List<String>,
)

data class GeneratedMilestoneSpec(
    val title: String,
    val weekOffset: Int,
    val assessmentPrompt: String,
)

data class GeneratedTaskSpec(
    val title: String,
    val priority: String,
    val estimatedMinutes: Int,
    val dayOffset: Int,
    val contextTag: String,
    val milestoneIndex: Int,
    val checklist: List<String> = emptyList(),
)

data class GeneratedProjectSpec(
    val title: String,
    val outcome: String,
    val stackOrFocus: String,
)

data class ActionExecutionPlan(
    val goalTitle: String,
    val goalDescription: String,
    val category: String,
    val horizonDays: Int,
    val targetDateIso: String,
    val milestones: List<GeneratedMilestoneSpec>,
    val tasks: List<GeneratedTaskSpec>,
    val practiceProjects: List<GeneratedProjectSpec>,
    val resources: List<String>,
    val adaptiveRuleNote: String,
)

object ActionExecutionEngine {
    val contextTags = listOf("@deep_work", "@learning", "@calls", "@admin", "@errands")

    val taskTemplates = listOf(
        TaskTemplatePreset(
            id = "tpl_deep_sprint",
            name = "90m Ultradian Sprint",
            defaultTitle = "Deep Focus Deliverable Block",
            priority = "high",
            estimatedMinutes = 90,
            contextTag = "@deep_work",
            recurrence = "none",
            checklistTitles = listOf("Define single exit criterion", "Silence notifications", "Log completion outcome & next step"),
        ),
        TaskTemplatePreset(
            id = "tpl_weekly_review",
            name = "Weekly Executive Review",
            defaultTitle = "Weekly Goals, Inbox & Backlog Review",
            priority = "high",
            estimatedMinutes = 45,
            contextTag = "@admin",
            recurrence = "weekly",
            checklistTitles = listOf("Triage overdue tasks", "Review goal check-ins", "Schedule top 3 priorities for next week"),
        ),
        TaskTemplatePreset(
            id = "tpl_skill_lab",
            name = "Hands-on Mastery Lab",
            defaultTitle = "Build & Verify Technical Lab Exercise",
            priority = "medium",
            estimatedMinutes = 60,
            contextTag = "@learning",
            recurrence = "none",
            checklistTitles = listOf("Review core concept notes", "Write working implementation + unit test", "Capture takeaway in Second Brain"),
        ),
        TaskTemplatePreset(
            id = "tpl_daily_inbox",
            name = "Inbox Zero Sweep",
            defaultTitle = "Clear Priority Emails & Follow-Ups",
            priority = "medium",
            estimatedMinutes = 25,
            contextTag = "@calls",
            recurrence = "weekdays",
            checklistTitles = listOf("Extract deadlines into Planner", "Draft replies for unanswered threads", "Archive processed updates"),
        ),
    )

    fun isTaskBlocked(task: TaskItem, allTasks: List<TaskItem>): Boolean {
        if (task.dependsOnTaskIds.isEmpty()) return false
        val byId = allTasks.associateBy { it.id }
        return task.dependsOnTaskIds.any { depId ->
            val dep = byId[depId]
            dep != null && !isClosedTask(dep)
        }
    }

    fun blockingTitles(task: TaskItem, allTasks: List<TaskItem>): List<String> {
        if (task.dependsOnTaskIds.isEmpty()) return emptyList()
        val byId = allTasks.associateBy { it.id }
        return task.dependsOnTaskIds.mapNotNull { depId ->
            val dep = byId[depId]
            if (dep != null && !isClosedTask(dep)) dep.title else null
        }
    }

    fun nextRecurrenceDueDate(currentDue: String?, recurrence: String, today: LocalDate = LocalDate.now()): String? {
        val norm = recurrence.trim().lowercase()
        if (norm == "none" || norm.isBlank()) return null
        val anchor = currentDue?.take(10)?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: today
        val base = if (anchor.isBefore(today)) today else anchor
        val next = when (norm) {
            "daily" -> base.plusDays(1)
            "weekdays" -> {
                var candidate = base.plusDays(1)
                while (candidate.dayOfWeek == DayOfWeek.SATURDAY || candidate.dayOfWeek == DayOfWeek.SUNDAY) {
                    candidate = candidate.plusDays(1)
                }
                candidate
            }
            "weekly" -> base.plusWeeks(1)
            "monthly" -> base.plusMonths(1)
            else -> base.plusDays(1)
        }
        return next.toString()
    }

    fun buildChecklist(titles: List<String>): List<SubTaskItem> =
        titles.filter { it.isNotBlank() }.map {
            SubTaskItem(id = UUID.randomUUID().toString(), title = it.trim(), done = false)
        }

    fun generateExecutionPlan(
        prompt: String,
        baseDate: LocalDate = LocalDate.now(),
    ): ActionExecutionPlan {
        val cleanPrompt = prompt.trim().ifBlank { "Build a structured personal execution plan" }
        val lower = cleanPrompt.lowercase()
        val horizonDays = when {
            lower.contains("year") || lower.contains("12 month") -> 365
            lower.contains("6 month") || lower.contains("six month") -> 180
            lower.contains("90 day") || lower.contains("quarter") || lower.contains("3 month") -> 90
            lower.contains("month") -> 30
            else -> 60
        }
        val targetDateIso = baseDate.plusDays(horizonDays.toLong()).toString()

        return when {
            lower.contains("full-stack") || lower.contains("fullstack") || lower.contains("developer") || lower.contains("software") || lower.contains("coding") -> {
                ActionExecutionPlan(
                    goalTitle = cleanPrompt.take(100),
                    goalDescription = "Structured $horizonDays-day engineering mastery roadmap covering backend APIs, data architecture, frontend UI, testing, and production deployment.",
                    category = "career",
                    horizonDays = horizonDays,
                    targetDateIso = targetDateIso,
                    milestones = listOf(
                        GeneratedMilestoneSpec("Phase 1: Core TypeScript/Kotlin, Git & REST API Foundations", 3, "Build & pass automated API contract tests without boilerplate scaffolding."),
                        GeneratedMilestoneSpec("Phase 2: Relational Databases, Auth & Production Frontend State", 8, "Deploy end-to-end authenticated CRUD module with conflict-safe migrations."),
                        GeneratedMilestoneSpec("Phase 3: System Design, Security, Testing & Cloud Deployment", 16, "Ship capstone full-stack system with CI checks, observability & load benchmark."),
                        GeneratedMilestoneSpec("Phase 4: Portfolio Capstone & Technical Interview Readiness", 24, "Complete timed architecture walkthrough and 2 production case studies."),
                    ),
                    tasks = listOf(
                        GeneratedTaskSpec("Audit current skill baseline in Skill Tree & select target stack", "critical", 30, 0, "@learning", 0, listOf("Benchmark frontend/backend gaps", "Set daily 90m focus cadence")),
                        GeneratedTaskSpec("Implement REST API service with schema validation & error handling", "high", 90, 2, "@deep_work", 0, listOf("Define DTO schemas", "Write integration tests")),
                        GeneratedTaskSpec("Design normalized SQLite/SQL schema & index migration strategy", "high", 60, 5, "@deep_work", 1, listOf("Model foreign keys & indices", "Verify rollback migration")),
                        GeneratedTaskSpec("Build responsive UI flow with offline cache & optimistic sync", "high", 90, 9, "@deep_work", 1, listOf("Handle loading/error/empty states", "Persist offline edits safely")),
                        GeneratedTaskSpec("Implement OAuth 2.0 PKCE + encrypted token storage", "high", 60, 14, "@deep_work", 2, listOf("Verify state/PKCE challenge", "Audit token revocation path")),
                        GeneratedTaskSpec("Weekly Practice Assessment: Timed debugging & refactor drill", "medium", 45, 7, "@learning", 0, listOf("Review errors", "Log lessons in Second Brain")),
                    ),
                    practiceProjects = listOf(
                        GeneratedProjectSpec("Distributed Task & Sync Engine", "End-to-end offline-first task manager with conflict resolution", "Kotlin / TypeScript + SQL + REST"),
                        GeneratedProjectSpec("Full-Stack Analytics Portal", "Authenticated dashboard with streaming charts and role-based audit logs", "Compose / React + Postgres + Redis"),
                    ),
                    resources = listOf(
                        "Designing Data-Intensive Applications (Chapters 1, 5, 7)",
                        "Clean Code & The Pragmatic Programmer (LIFEOS Library)",
                        "LIFEOS Skill Tree: Clean Architecture & Cybersecurity Branches",
                    ),
                    adaptiveRuleNote = "If weekly task adherence drops below 65%, LIFEOS shrinks daily practice blocks from 90m to 45m while protecting core project continuity.",
                )
            }
            lower.contains("cyber") || lower.contains("security") || lower.contains("network") -> {
                ActionExecutionPlan(
                    goalTitle = cleanPrompt.take(100),
                    goalDescription = "Hands-on cybersecurity and networking progression covering TCP/IP, threat modeling, hardening, and incident response.",
                    category = "career",
                    horizonDays = horizonDays,
                    targetDateIso = targetDateIso,
                    milestones = listOf(
                        GeneratedMilestoneSpec("Phase 1: TCP/IP, DNS, TLS & Packet Analysis", 3, "Trace TLS handshake and diagnose packet drops."),
                        GeneratedMilestoneSpec("Phase 2: AppSec, OWASP Top 10 & Zero-Trust Auth", 8, "Audit & remediate 5 authentication and injection vulnerabilities."),
                        GeneratedMilestoneSpec("Phase 3: Detection Engineering & Incident Recovery", 14, "Run documented tabletop recovery & forensic timeline drill."),
                    ),
                    tasks = listOf(
                        GeneratedTaskSpec("Map OSI layers & capture sample HTTP/TLS trace notes", "high", 60, 0, "@learning", 0, listOf("Review TCP 3-way handshake", "Summarize cipher negotiation")),
                        GeneratedTaskSpec("Complete OWASP auth & token hardening checklist lab", "critical", 90, 3, "@deep_work", 1, listOf("Verify PKCE flow", "Audit encryption key rotation")),
                        GeneratedTaskSpec("Review Computer Networking: A Top-Down Approach notes", "medium", 45, 6, "@learning", 0, listOf("Extract 3 mental models", "Link notes to Career objective")),
                    ),
                    practiceProjects = listOf(
                        GeneratedProjectSpec("Zero-Trust API Gateway Audit Lab", "Harden auth, rate limiting, and audit trails", "TLS + OAuth PKCE + Logging"),
                    ),
                    resources = listOf(
                        "Computer Networking: A Top-Down Approach (LIFEOS Library)",
                        "OWASP ASVS Verification Standard",
                    ),
                    adaptiveRuleNote = "Adapts lab complexity automatically based on passed Skill Tree assessments.",
                )
            }
            else -> {
                val quarterStep = (horizonDays / 3).coerceAtLeast(7)
                ActionExecutionPlan(
                    goalTitle = cleanPrompt.take(100),
                    goalDescription = "Goal-to-execution roadmap generated over $horizonDays days with milestones, weekly sprints, practice deliverables, and review checkpoints.",
                    category = if (lower.contains("finance") || lower.contains("money") || lower.contains("business")) "finance" else "personal",
                    horizonDays = horizonDays,
                    targetDateIso = targetDateIso,
                    milestones = listOf(
                        GeneratedMilestoneSpec("Milestone 1: Foundations & Baseline Audit", 2, "Complete initial diagnostic and lock daily rhythm."),
                        GeneratedMilestoneSpec("Milestone 2: Core Execution & Proof Output", (quarterStep / 7).coerceAtLeast(4), "Deliver first measurable artifact and measure adherence."),
                        GeneratedMilestoneSpec("Milestone 3: Mastery Verification & Consolidation", (horizonDays / 7).coerceAtLeast(8), "Achieve target outcome metric and document playbook."),
                    ),
                    tasks = listOf(
                        GeneratedTaskSpec("Define measurable target outcome for: ${cleanPrompt.take(55)}", "critical", 30, 0, "@deep_work", 0, listOf("Clarify definition of done", "Link weekly habit")),
                        GeneratedTaskSpec("Run 90-minute deep execution sprint on phase 1 deliverable", "high", 90, 1, "@deep_work", 0, listOf("Prepare environment", "Complete draft output")),
                        GeneratedTaskSpec("Curate 2 top books/resources in LIFEOS Library", "medium", 30, 3, "@learning", 1, listOf("Search Open Library / Google Books", "Save chapter action notes")),
                        GeneratedTaskSpec("Weekly progress assessment & adaptive schedule recalibration", "high", 30, 7, "@admin", 1, listOf("Inspect Planned vs Actual minutes", "Adjust next week's workload")),
                    ),
                    practiceProjects = listOf(
                        GeneratedProjectSpec("Flagship Execution Deliverable", "Tangible portfolio or outcome proof for ${cleanPrompt.take(45)}", "Measured Milestone Output"),
                    ),
                    resources = listOf(
                        "The Inner Edge (LIFEOS Library)",
                        "Atomic Habits & Deep Work Frameworks",
                    ),
                    adaptiveRuleNote = "Automatically adjusts sprint size via Smart Scheduler when overdue items or elevated burnout risk appear.",
                )
            }
        }
    }
}

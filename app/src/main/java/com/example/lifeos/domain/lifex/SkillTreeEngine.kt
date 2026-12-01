package com.example.lifeos.domain.lifex

import com.example.lifeos.domain.LearningRoadmap
import com.example.lifeos.domain.SkillAssessmentOutcome
import com.example.lifeos.domain.SkillDomain
import com.example.lifeos.domain.SkillItem
import com.example.lifeos.domain.SkillNodeProgress
import com.example.lifeos.domain.SkillQuizQuestion
import com.example.lifeos.domain.SkillTreeNode
import kotlin.math.roundToInt

/**
 * Interactive Skill Tree & Mastery Lab Engine.
 * Provides structured lessons, hands-on lab prompts, quizzes, prerequisites, and
 * propagates verified mastery back into SkillItem inventory & LearningRoadmaps.
 */
object SkillTreeEngine {

    val catalog: List<SkillTreeNode> = listOf(
        // PROGRAMMING
        SkillTreeNode(
            id = "prog_clean_arch",
            domain = SkillDomain.PROGRAMMING,
            title = "Clean Architecture & Modularity",
            tier = 1,
            prerequisiteIds = emptyList(),
            lessonSummary = "Separate pure domain logic from database/UI frameworks. Keep dependencies pointing inward so features can evolve or be toggled safely.",
            labPrompt = "Refactor one business rule in your codebase into a pure deterministic function with zero Android Context dependencies.",
            quiz = listOf(
                SkillQuizQuestion(
                    id = "q_prog_1",
                    prompt = "In Clean Architecture, which direction should source-code dependencies point?",
                    options = listOf("Domain -> UI", "UI & Data -> Pure Domain", "Database -> ViewModel -> UI"),
                    correctIndex = 1,
                    explanation = "Outer infrastructure layers (UI, DB, network) depend on inner pure domain contracts.",
                ),
                SkillQuizQuestion(
                    id = "q_prog_2",
                    prompt = "Why place new capabilities behind isolated feature flags?",
                    options = listOf("To duplicate database tables", "To allow safe disabling and rollback without breaking core workflows", "To bypass unit testing"),
                    correctIndex = 1,
                    explanation = "Feature isolation guarantees core workflows stay resilient if any module is disabled.",
                ),
            ),
            xpReward = 120,
            estimatedMinutes = 25,
            linkedSkillName = "Kotlin & Software Architecture",
        ),
        SkillTreeNode(
            id = "prog_concurrency",
            domain = SkillDomain.PROGRAMMING,
            title = "Structured Coroutines & StateFlow",
            tier = 2,
            prerequisiteIds = listOf("prog_clean_arch"),
            lessonSummary = "Use structured concurrency (`viewModelScope`, `SupervisorJob`), cold Flows converted cleanly via `stateIn`, and `NonCancellable` only for critical cleanup.",
            labPrompt = "Inspect one async repository call and verify cancellation leaves persisted state consistent.",
            quiz = listOf(
                SkillQuizQuestion(
                    id = "q_prog_3",
                    prompt = "Why wrap DB cancellation status persistence inside withContext(NonCancellable)?",
                    options = listOf("To block the main thread", "So cleanup writes complete even while the coroutine is cancelling", "To ignore exceptions permanently"),
                    correctIndex = 1,
                    explanation = "Suspending calls inside a cancelled coroutine immediately throw CancellationException unless guarded by NonCancellable for brief cleanup.",
                ),
            ),
            xpReward = 150,
            estimatedMinutes = 30,
            linkedSkillName = "Kotlin & Software Architecture",
        ),
        SkillTreeNode(
            id = "prog_testing",
            domain = SkillDomain.PROGRAMMING,
            title = "Deterministic & Robolectric Verification",
            tier = 3,
            prerequisiteIds = listOf("prog_concurrency"),
            lessonSummary = "Test real DB persistence, state transitions, and Compose semantics end-to-end instead of trusting compile-only checks.",
            labPrompt = "Write an integration test verifying a UI action persists to Room and updates derived analytics.",
            quiz = listOf(
                SkillQuizQuestion(
                    id = "q_prog_4",
                    prompt = "What makes an engineering test suite reliable across refactors?",
                    options = listOf("Mocking every repository and returning hardcoded true", "Asserting persisted outcomes and visible user state", "Skipping failed assertions"),
                    correctIndex = 1,
                    explanation = "Real behavioral verification proves the user journey actually works end-to-end.",
                ),
            ),
            xpReward = 180,
            estimatedMinutes = 35,
            linkedSkillName = "Automated Testing & QA",
        ),

        // CYBERSECURITY
        SkillTreeNode(
            id = "sec_zero_trust",
            domain = SkillDomain.CYBERSECURITY,
            title = "Zero-Trust Secrets & Encryption",
            tier = 1,
            prerequisiteIds = emptyList(),
            lessonSummary = "Never hardcode API keys or store sensitive credentials in plaintext. Use hardware-backed Keystore / EncryptedSharedPreferences and PBKDF2 + AES-GCM for portable exports.",
            labPrompt = "Verify zero secrets appear in diagnostic logs or unencrypted backups.",
            quiz = listOf(
                SkillQuizQuestion(
                    id = "q_sec_1",
                    prompt = "Which cipher mode provides both confidentiality and tamper-detection authenticity for encrypted backups?",
                    options = listOf("AES-ECB", "AES-256-GCM", "Base64 encoding"),
                    correctIndex = 1,
                    explanation = "AES-GCM is an authenticated encryption mode that detects ciphertext tampering.",
                ),
                SkillQuizQuestion(
                    id = "q_sec_2",
                    prompt = "How should user secrets behave during diagnostic export?",
                    options = listOf("Include masked/redacted placeholders only", "Include raw API keys for support", "Log to Logcat"),
                    correctIndex = 0,
                    explanation = "Diagnostics must redact keys, tokens, and personal vault contents.",
                ),
            ),
            xpReward = 130,
            estimatedMinutes = 25,
            linkedSkillName = "Application Security",
        ),
        SkillTreeNode(
            id = "sec_least_priv",
            domain = SkillDomain.CYBERSECURITY,
            title = "Agent Scopes & Least Privilege",
            tier = 2,
            prerequisiteIds = listOf("sec_zero_trust"),
            lessonSummary = "Every autonomous agent and external integration must check explicit DataScope authorization before reading or mutating records.",
            labPrompt = "Audit a tool call path to confirm unauthorized scopes are logged as DENIED and produce zero writes.",
            quiz = listOf(
                SkillQuizQuestion(
                    id = "q_sec_3",
                    prompt = "When an AI agent lacks the FINANCES DataScope and calls a financial write tool, what must happen?",
                    options = listOf("Execute anyway with a warning", "Deny execution, audit the denial, and preserve data unchanged", "Disable all security checks"),
                    correctIndex = 1,
                    explanation = "Strict scope enforcement blocks unauthorized reads/writes before execution.",
                ),
            ),
            xpReward = 160,
            estimatedMinutes = 30,
            linkedSkillName = "Application Security",
        ),

        // NETWORKING
        SkillTreeNode(
            id = "net_offline_sync",
            domain = SkillDomain.NETWORKING,
            title = "Offline-First Sync & Conflict Resolution",
            tier = 1,
            prerequisiteIds = emptyList(),
            lessonSummary = "Persist mutations locally first, queue outbound requests cleanly while disconnected, and apply deterministic conflict resolution (NEWEST_WINS / KEEP_LOCAL / OVERWRITE_LOCAL).",
            labPrompt = "Trace how dirty Room rows queue and reconcile after reconnecting.",
            quiz = listOf(
                SkillQuizQuestion(
                    id = "q_net_1",
                    prompt = "Why should a mobile OS app treat the local Room database as the immediate source of truth?",
                    options = listOf("So offline edits work instantly and reconcile cleanly later", "To prevent backups", "To force network latency on every tap"),
                    correctIndex = 0,
                    explanation = "Offline-first persistence keeps the app fast and resilient on unstable mobile networks.",
                ),
            ),
            xpReward = 120,
            estimatedMinutes = 20,
            linkedSkillName = "Distributed Systems & Networking",
        ),
        SkillTreeNode(
            id = "net_resilience",
            domain = SkillDomain.NETWORKING,
            title = "Backoff, Deduplication & Loop Guards",
            tier = 2,
            prerequisiteIds = listOf("net_offline_sync"),
            lessonSummary = "Network and automation retries require idempotency dedupKeys, bounded attempts, and circuit-breaker kill switches to stop infinite cascades.",
            labPrompt = "Verify an automation rule triggers only once per unique dedupKey.",
            quiz = listOf(
                SkillQuizQuestion(
                    id = "q_net_2",
                    prompt = "What prevents an automation rule from firing infinitely on the same task event?",
                    options = listOf("Higher CPU threads", "Unique dedupKey + cooldown + maxRunsPerDay", "Removing timestamps"),
                    correctIndex = 1,
                    explanation = "Deduplication keys and cooldown bounds enforce safe idempotent execution.",
                ),
            ),
            xpReward = 150,
            estimatedMinutes = 25,
            linkedSkillName = "Distributed Systems & Networking",
        ),

        // AI ENGINEERING
        SkillTreeNode(
            id = "ai_tool_grounding",
            domain = SkillDomain.AI_ENGINEERING,
            title = "Grounded Tool Execution & Validation",
            tier = 1,
            prerequisiteIds = emptyList(),
            lessonSummary = "Never trust free-form LLM text directly to mutate user state. Route every command through validated parameter schemas and explicit user confirmations on high-impact writes.",
            labPrompt = "Test an AI tool call with missing parameters and confirm validation catches it cleanly.",
            quiz = listOf(
                SkillQuizQuestion(
                    id = "q_ai_1",
                    prompt = "Why route AI actions through a UniversalToolRegistry instead of letting prompts directly edit Room?",
                    options = listOf("To make responses longer", "For schema validation, scope authorization, timeouts & audit trails", "To skip unit tests"),
                    correctIndex = 1,
                    explanation = "A central registry enforces parameter contracts, permissions, cancellation, and traceability.",
                ),
            ),
            xpReward = 130,
            estimatedMinutes = 25,
            linkedSkillName = "AI Systems Engineering",
        ),
        SkillTreeNode(
            id = "ai_memory_eval",
            domain = SkillDomain.AI_ENGINEERING,
            title = "Tiered Memory & Outcome Calibration",
            tier = 2,
            prerequisiteIds = listOf("ai_tool_grounding"),
            lessonSummary = "Combine short-term, episodic, semantic, and preference memory with real execution outcomes so predictions calibrate over time.",
            labPrompt = "Log an execution outcome and check how adherence calibrates future recommendations.",
            quiz = listOf(
                SkillQuizQuestion(
                    id = "q_ai_2",
                    prompt = "What closes the intelligence feedback loop in personal AI systems?",
                    options = listOf("Hardcoded advice strings", "Comparing predicted success vs. actual execution outcomes", "Ignoring missed tasks"),
                    correctIndex = 1,
                    explanation = "Outcome tracking lets the system refine realism and capacity pacing.",
                ),
            ),
            xpReward = 170,
            estimatedMinutes = 30,
            linkedSkillName = "AI Systems Engineering",
        ),

        // BUSINESS STRATEGY
        SkillTreeNode(
            id = "biz_leverage",
            domain = SkillDomain.BUSINESS_STRATEGY,
            title = "Asymmetric Leverage & Decision Matrices",
            tier = 1,
            prerequisiteIds = emptyList(),
            lessonSummary = "Evaluate irreversible high-stakes choices using weighted criteria, worst-case downside floors, and explicit opportunity cost before committing capital or months of focus.",
            labPrompt = "Score a real choice in Decision Arena across at least 3 weighted criteria.",
            quiz = listOf(
                SkillQuizQuestion(
                    id = "q_biz_1",
                    prompt = "What distinguishes a high-quality strategic decision even before the outcome unfolds?",
                    options = listOf("Weighted criteria + clear opportunity cost + downside protection", "Following urgency alone", "Ignoring reversibility"),
                    correctIndex = 0,
                    explanation = "Structured weighting and worst-case analysis neutralize short-term cognitive biases.",
                ),
            ),
            xpReward = 120,
            estimatedMinutes = 20,
            linkedSkillName = "Strategic Decision Making",
        ),
    )

    fun isNodeUnlocked(node: SkillTreeNode, progressMap: Map<String, SkillNodeProgress>): Boolean {
        if (node.prerequisiteIds.isEmpty()) return true
        return node.prerequisiteIds.all { reqId -> progressMap[reqId]?.passed == true }
    }

    fun domainMasteryPct(domain: SkillDomain, progressList: List<SkillNodeProgress>): Int {
        val domainNodes = catalog.filter { it.domain == domain }
        if (domainNodes.isEmpty()) return 0
        val passed = domainNodes.count { node -> progressList.any { it.nodeId == node.id && it.passed } }
        return ((passed.toDouble() / domainNodes.size) * 100.0).roundToInt()
    }

    fun evaluateAssessment(
        node: SkillTreeNode,
        selectedAnswers: Map<String, Int>,
        labSubmission: String,
        existing: SkillNodeProgress?,
        allProgress: List<SkillNodeProgress>,
        nowMillis: Long = System.currentTimeMillis(),
    ): SkillAssessmentOutcome {
        val trimmedLab = labSubmission.trim()
        val totalQ = node.quiz.size.coerceAtLeast(1)
        val correctCount = node.quiz.count { q -> selectedAnswers[q.id] == q.correctIndex }
        val quizScorePct = ((correctCount.toDouble() / totalQ) * 100.0).roundToInt()
        val labAcceptable = trimmedLab.length >= 12
        val passed = quizScorePct >= 70 && labAcceptable

        val updatedProgress = SkillNodeProgress(
            nodeId = node.id,
            lessonCompleted = true,
            labSubmittedOrNote = trimmedLab,
            quizScorePct = quizScorePct,
            passed = passed || (existing?.passed == true),
            xpEarned = if (passed || (existing?.passed == true)) node.xpReward else (existing?.xpEarned ?: 20),
            attempts = (existing?.attempts ?: 0) + 1,
            completedAt = if (passed) (existing?.completedAt ?: nowMillis) else existing?.completedAt,
        )

        val mergedList = allProgress.filterNot { it.nodeId == node.id } + updatedProgress
        val masteryPct = domainMasteryPct(node.domain, mergedList)
        val summary = when {
            passed -> "Mastered ${node.title} ($quizScorePct% quiz · lab verified · +${node.xpReward} XP)."
            !labAcceptable -> "Quiz scored $quizScorePct%. Add a concise practical lab reflection (12+ chars) to unlock mastery."
            else -> "Quiz scored $quizScorePct% (70% needed). Review explanations and retry to master ${node.title}."
        }
        return SkillAssessmentOutcome(
            progress = updatedProgress,
            domainMasteryPct = masteryPct,
            passedNow = passed,
            summary = summary,
        )
    }

    // Small helper extension constructor bridge using exact SkillNodeProgress property name
    private fun SkillNodeProgress(
        nodeId: String,
        lessonCompleted: Boolean,
        labSubmittedOrNote: String,
        quizScorePct: Int,
        passed: Boolean,
        xpEarned: Int,
        attempts: Int,
        completedAt: Long?,
    ): SkillNodeProgress = com.example.lifeos.domain.SkillNodeProgress(
        nodeId = nodeId,
        lessonCompleted = lessonCompleted,
        labSubmission = labSubmittedOrNote,
        quizScorePct = quizScorePct,
        passed = passed,
        xpEarned = xpEarned,
        attempts = attempts,
        completedAt = completedAt,
    )

    fun syncLinkedSkillItem(
        existingSkills: List<SkillItem>,
        node: SkillTreeNode,
        domainMasteryPct: Int,
    ): SkillItem {
        val match = existingSkills.firstOrNull { it.name.equals(node.linkedSkillName, ignoreCase = true) }
        val derivedLevel = when {
            domainMasteryPct >= 90 -> 5
            domainMasteryPct >= 66 -> 4
            domainMasteryPct >= 33 -> 3
            else -> 2
        }
        val base = match ?: SkillItem(
            id = "skill_${node.domain.key}",
            name = node.linkedSkillName,
            category = node.domain.label,
            currentLevel = 1,
            targetLevel = 5,
            practiceHoursLogged = 0.0,
            lastPracticedDate = com.example.lifeos.domain.todayDateKey(),
        )
        return base.copy(
            currentLevel = maxOf(base.currentLevel, derivedLevel).coerceIn(1, 5),
            practiceHoursLogged = base.practiceHoursLogged + (node.estimatedMinutes / 60.0),
            lastPracticedDate = com.example.lifeos.domain.todayDateKey(),
        )
    }

    fun syncLinkedRoadmap(
        existingRoadmaps: List<LearningRoadmap>,
        node: SkillTreeNode,
        domainMasteryPct: Int,
    ): LearningRoadmap {
        val domainNodes = catalog.filter { it.domain == node.domain }.map { it.title }
        val match = existingRoadmaps.firstOrNull {
            it.title.contains(node.domain.label, ignoreCase = true) ||
                it.title.contains(node.linkedSkillName, ignoreCase = true)
        }
        val addedHours = (node.estimatedMinutes / 60.0).roundToInt().coerceAtLeast(1)
        return if (match != null) {
            val mergedPhases = (match.phases + domainNodes).distinct()
            val mergedCompleted = (match.completedPhases + node.title).distinct()
            match.copy(
                phases = mergedPhases,
                completedPhases = mergedCompleted,
                completedHours = (match.completedHours + addedHours).coerceAtLeast((domainMasteryPct * match.estimatedTotalHours) / 100),
            )
        } else {
            val totalEst = (catalog.filter { it.domain == node.domain }.sumOf { it.estimatedMinutes } / 60.0).roundToInt().coerceAtLeast(10)
            LearningRoadmap(
                id = "roadmap_${node.domain.key}",
                title = "${node.domain.label} Mastery Path",
                phases = domainNodes,
                completedPhases = listOf(node.title),
                estimatedTotalHours = totalEst,
                completedHours = ((domainMasteryPct / 100.0) * totalEst).roundToInt().coerceAtLeast(addedHours),
            )
        }
    }
}

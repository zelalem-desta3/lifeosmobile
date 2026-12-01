package com.example.lifeos.domain.career

import com.example.lifeos.data.db.KnowledgeEdgeEntity
import com.example.lifeos.domain.AiProposal
import com.example.lifeos.domain.AiProposalTaskSpec
import com.example.lifeos.domain.CareerLearningAnalytics
import com.example.lifeos.domain.CareerObjective
import com.example.lifeos.domain.CertificationItem
import com.example.lifeos.domain.Goal
import com.example.lifeos.domain.InterviewPrepItem
import com.example.lifeos.domain.JobApplication
import com.example.lifeos.domain.KnowledgeNodeType
import com.example.lifeos.domain.KnowledgeRelationType
import com.example.lifeos.domain.LearningRoadmap
import com.example.lifeos.domain.SkillGapItem
import com.example.lifeos.domain.SkillItem
import com.example.lifeos.domain.todayDateKey
import java.time.LocalDate
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

object CareerLearningEngine {

    fun analyzeSkillGaps(
        objectives: List<CareerObjective>,
        skills: List<SkillItem>,
    ): List<SkillGapItem> {
        val byName = skills.associateBy { it.name.trim().lowercase() }
        val gaps = mutableListOf<SkillGapItem>()

        objectives.filter { it.status == "Active" }.forEach { obj ->
            obj.requiredSkills.forEach { req ->
                val clean = req.trim()
                if (clean.isEmpty()) return@forEach
                val existing = byName[clean.lowercase()]
                val cur = existing?.currentLevel ?: 1
                val target = max(existing?.targetLevel ?: 4, 4)
                val gap = max(0, target - cur)
                if (gap > 0) {
                    gaps += SkillGapItem(
                        skillName = existing?.name ?: clean,
                        currentLevel = cur,
                        targetLevel = target,
                        gapLevels = gap,
                        estimatedHoursToClose = gap * 20,
                        linkedObjectiveTitle = obj.title,
                    )
                }
            }
        }

        // Also include standalone skill inventory gaps not already covered
        val coveredLower = gaps.map { it.skillName.lowercase() }.toSet()
        skills.forEach { s ->
            if (s.name.trim().lowercase() !in coveredLower && s.targetLevel > s.currentLevel) {
                val gap = s.targetLevel - s.currentLevel
                gaps += SkillGapItem(
                    skillName = s.name,
                    currentLevel = s.currentLevel,
                    targetLevel = s.targetLevel,
                    gapLevels = gap,
                    estimatedHoursToClose = gap * 20,
                    linkedObjectiveTitle = "Skill Inventory",
                )
            }
        }
        return gaps.sortedByDescending { it.gapLevels }
    }

    fun computeAnalytics(
        objectives: List<CareerObjective>,
        skills: List<SkillItem>,
        roadmaps: List<LearningRoadmap>,
        certifications: List<CertificationItem>,
        interviewItems: List<InterviewPrepItem>,
        applications: List<JobApplication>,
    ): CareerLearningAnalytics {
        val gaps = analyzeSkillGaps(objectives, skills)
        val totalHrs = skills.sumOf { it.practiceHoursLogged } + roadmaps.sumOf { it.completedHours }
        val avgProf = if (skills.isEmpty()) 0.0 else skills.map { it.currentLevel }.average()
        val rmTotal = roadmaps.sumOf { max(1, it.estimatedTotalHours) }
        val rmDone = roadmaps.sumOf { it.completedHours }
        val rmPct = if (roadmaps.isEmpty()) 0 else ((rmDone.toDouble() / rmTotal) * 100.0).coerceIn(0.0, 100.0).roundToInt()
        val interviewPct = if (interviewItems.isEmpty()) 0 else ((interviewItems.map { it.confidenceScore }.average() / 5.0) * 100.0).roundToInt()

        return CareerLearningAnalytics(
            activeObjectives = objectives.count { it.status == "Active" },
            totalSkills = skills.size,
            averageProficiency = (avgProf * 10).roundToInt() / 10.0,
            openSkillGaps = gaps.size,
            totalPracticeHours = (totalHrs * 10).roundToInt() / 10.0,
            roadmapProgressPct = rmPct,
            certificationsEarned = certifications.count { it.status == "Earned" },
            activeApplications = applications.count { it.stage !in listOf("Closed", "Offer") },
            interviewReadinessPct = interviewPct,
        )
    }

    /**
     * Converts a Career Objective + its Skill Gaps into validated AiProposal objects
     * (Goal + Milestones + Daily Tasks) that go through the user approval workflow.
     */
    fun buildCareerExecutionProposals(
        objective: CareerObjective,
        skills: List<SkillItem>,
        baseDate: LocalDate = LocalDate.now(),
    ): List<AiProposal> {
        val gaps = analyzeSkillGaps(listOf(objective), skills)
        val now = System.currentTimeMillis()
        val msgId = "career_${objective.id}_$now"
        val proposals = mutableListOf<AiProposal>()

        proposals += AiProposal(
            id = UUID.randomUUID().toString(),
            createdAt = now,
            updatedAt = now,
            messageId = msgId,
            actionType = "CREATE_GOAL",
            title = objective.title,
            explanation = "Career objective (${objective.targetRole.ifBlank { "Growth" }}): closes ${gaps.size} skill gap(s).",
            sourceContext = "Career & Learning Intelligence",
            priority = "high",
            category = "career",
            targetDate = objective.targetDate ?: baseDate.plusMonths(3).toString(),
            dedupKey = "CAREER_GOAL_${objective.id}",
        )

        gaps.take(3).forEachIndexed { idx, gap ->
            proposals += AiProposal(
                id = UUID.randomUUID().toString(),
                createdAt = now + idx + 1,
                updatedAt = now + idx + 1,
                messageId = msgId,
                actionType = "CREATE_MILESTONE",
                title = "Reach L${gap.targetLevel} in ${gap.skillName}",
                explanation = "Closes ${gap.gapLevels}-level gap (~${gap.estimatedHoursToClose}h deliberate practice).",
                sourceContext = "Skill Gap Analysis for ${objective.title}",
                targetDate = baseDate.plusWeeks(((idx + 1) * 3).toLong()).toString(),
                dedupKey = "CAREER_MS_${objective.id}_${gap.skillName.lowercase()}",
            )
        }

        val taskSpecs = buildList {
            if (gaps.isNotEmpty()) {
                gaps.take(3).forEachIndexed { idx, gap ->
                    add(
                        AiProposalTaskSpec(
                            title = "Deliberate practice: ${gap.skillName} (${objective.targetRole.ifBlank { "Career" }})",
                            priority = if (idx == 0) "high" else "medium",
                            dueDate = baseDate.plusDays(idx.toLong()).toString(),
                            estimatedMinutes = 45,
                            startHour = 9 + idx,
                        ),
                    )
                }
            } else {
                add(
                    AiProposalTaskSpec(
                        title = "Advance portfolio & interview prep for ${objective.title}",
                        priority = "high",
                        dueDate = todayDateKey(),
                        estimatedMinutes = 45,
                        startHour = 9,
                    ),
                )
            }
        }

        proposals += AiProposal(
            id = UUID.randomUUID().toString(),
            createdAt = now + 10,
            updatedAt = now + 10,
            messageId = msgId,
            actionType = "CREATE_TASKS",
            title = "Learning & execution sprint for ${objective.title}",
            explanation = "Schedules ${taskSpecs.size} concrete tasks in Planner derived from skill gap analysis.",
            sourceContext = "Career & Learning Roadmap",
            priority = "high",
            tasksBatch = taskSpecs,
            dedupKey = "CAREER_TASKS_${objective.id}_${baseDate}",
        )

        return proposals
    }

    fun buildCrossModuleEdges(
        objectives: List<CareerObjective>,
        skills: List<SkillItem>,
        roadmaps: List<LearningRoadmap>,
        goals: List<Goal>,
        existingEdges: List<KnowledgeEdgeEntity>,
        nowMillis: Long = System.currentTimeMillis(),
    ): List<KnowledgeEdgeEntity> {
        val existingPairs = existingEdges.map { "${it.fromId}->${it.toId}" }.toSet()
        val created = mutableListOf<KnowledgeEdgeEntity>()

        for (obj in objectives) {
            val reqLower = obj.requiredSkills.map { it.trim().lowercase() }.toSet()
            skills.filter { it.name.trim().lowercase() in reqLower }.forEach { sk ->
                val pairKey = "${sk.id}->${obj.id}"
                if (pairKey !in existingPairs) {
                    created += KnowledgeEdgeEntity(
                        id = "edge_skill_${sk.id}_${obj.id}",
                        fromId = sk.id,
                        fromType = KnowledgeNodeType.LEARNING.key,
                        toId = obj.id,
                        toType = KnowledgeNodeType.CAREER.key,
                        relationType = KnowledgeRelationType.PREPARES_FOR.key,
                        label = "Prepares for",
                        notes = "Auto-linked from required skill '${sk.name}'",
                        createdAt = nowMillis,
                        updatedAt = nowMillis,
                    )
                }
            }
            goals.firstOrNull { g ->
                g.title.contains(obj.title, ignoreCase = true) || obj.title.contains(g.title, ignoreCase = true)
            }?.let { matchingGoal ->
                val pairKey = "${matchingGoal.id}->${obj.id}"
                if (pairKey !in existingPairs) {
                    created += KnowledgeEdgeEntity(
                        id = "edge_goal_${matchingGoal.id}_${obj.id}",
                        fromId = matchingGoal.id,
                        fromType = KnowledgeNodeType.GOAL.key,
                        toId = obj.id,
                        toType = KnowledgeNodeType.CAREER.key,
                        relationType = KnowledgeRelationType.SUPPORTS.key,
                        label = "Supports",
                        notes = "Auto-linked Career Objective & Goal",
                        createdAt = nowMillis,
                        updatedAt = nowMillis,
                    )
                }
            }
        }
        roadmaps.forEach { rm ->
            val objId = rm.careerObjectiveId
            if (!objId.isNullOrBlank() && "${rm.id}->$objId" !in existingPairs) {
                created += KnowledgeEdgeEntity(
                    id = "edge_rm_${rm.id}_$objId",
                    fromId = rm.id,
                    fromType = KnowledgeNodeType.LEARNING.key,
                    toId = objId,
                    toType = KnowledgeNodeType.CAREER.key,
                    relationType = KnowledgeRelationType.PREPARES_FOR.key,
                    label = "Roadmap for",
                    notes = "Learning roadmap link",
                    createdAt = nowMillis,
                    updatedAt = nowMillis,
                )
            }
        }
        return created
    }

    fun scoreCareerGoalAlignment(
        objectives: List<CareerObjective>,
        skills: List<SkillItem>,
        goals: List<Goal>,
    ): Int {
        val activeObj = objectives.filter { it.status == "Active" }
        if (activeObj.isEmpty()) return 0
        val linkedGoals = activeObj.count { obj ->
            goals.any { g ->
                g.status == "active" && (g.title.contains(obj.title, ignoreCase = true) || obj.title.contains(g.title, ignoreCase = true))
            }
        }
        val gaps = analyzeSkillGaps(activeObj, skills)
        val totalReq = activeObj.sumOf { max(1, it.requiredSkills.size) }
        val closedRatio = (1.0 - (gaps.size.toDouble() / max(1, totalReq))).coerceIn(0.0, 1.0)
        val goalLinkRatio = linkedGoals.toDouble() / activeObj.size
        return ((closedRatio * 65.0) + (goalLinkRatio * 35.0)).roundToInt().coerceIn(0, 100)
    }
}

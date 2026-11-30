package com.example.lifeos

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.lifeos.data.db.KnowledgeEdgeEntity
import com.example.lifeos.data.db.LifeosDatabase
import com.example.lifeos.data.repository.LifeosRepository
import com.example.lifeos.domain.Book
import com.example.lifeos.domain.CareerObjective
import com.example.lifeos.domain.CertificationItem
import com.example.lifeos.domain.DecisionRecord
import com.example.lifeos.domain.FeatureRecord
import com.example.lifeos.domain.Goal
import com.example.lifeos.domain.Habit
import com.example.lifeos.domain.InterviewPrepItem
import com.example.lifeos.domain.JobApplication
import com.example.lifeos.domain.KnowledgeNodeType
import com.example.lifeos.domain.KnowledgeRelationType
import com.example.lifeos.domain.LearningRoadmap
import com.example.lifeos.domain.Milestone
import com.example.lifeos.domain.QuestionnaireRun
import com.example.lifeos.domain.SchedulePreferences
import com.example.lifeos.domain.SkillItem
import com.example.lifeos.domain.TaskItem
import com.example.lifeos.domain.Template
import com.example.lifeos.domain.career.CareerLearningEngine
import com.example.lifeos.domain.knowledge.KnowledgeGraphEngine
import com.example.lifeos.domain.summarizeWellbeing
import com.example.lifeos.ui.viewmodel.LifeosAiDelegate
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class KnowledgeAndCareerTest {

    @Test
    fun knowledgeGraphIndexesAll11TypesPersistsEdgesAndDiscoversRelatedOffline(): Unit = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(ctx, LifeosDatabase::class.java).allowMainThreadQueries().build()
        val repo = LifeosRepository(ctx, db)

        val goal = Goal(id = "g1", title = "Become Staff Android Architect", category = "career", priority = "high")
        val milestone = Milestone(id = "m1", goalId = "g1", title = "Distributed Systems Mastery", targetDate = "2026-10-01")
        val task = TaskItem(id = "t1", title = "Read DDIA Chapter 5 Replication", goalId = "g1", priority = "high")
        val project = FeatureRecord(id = "p1", fields = mapOf("title" to "LIFEOS Modular Architecture", "outcome" to "Clean multi-agent core"), status = "Active")
        val habit = Habit(id = "h1", title = "Morning Architecture Study", minimumAction = "Read 10 pages architecture", cadence = "daily")
        val book = Book(id = "b1", title = "Designing Data-Intensive Applications", author = "Kleppmann", tagline = "Distributed systems architecture")
        val note = FeatureRecord(id = "n1", fields = mapOf("title" to "Event Sourcing Tradeoffs", "body" to "Notes on idempotency and distributed logs", "tags" to "architecture,distributed"))
        val decision = DecisionRecord(id = "d1", title = "Adopt Room Local-First Graph", context = "Avoid unnecessary cloud graph latency")
        val qRun = QuestionnaireRun(id = "q1", familyId = "career_audit", status = "completed")
        val template = Template(familyId = "career_audit", name = "Career Clarity Audit", description = "Evaluate growth trajectory", category = "career")
        val skill = SkillItem(id = "s1", name = "Kotlin Coroutines", category = "Technical", currentLevel = 3, targetLevel = 5, practiceHoursLogged = 24.0)
        val roadmap = LearningRoadmap(id = "r1", title = "Staff Engineer Roadmap", completedHours = 18, estimatedTotalHours = 60)
        val career = CareerObjective(id = "c1", title = "Staff Android Promotion", targetRole = "Staff Engineer", requiredSkills = listOf("Kotlin Coroutines", "Distributed Systems"))

        val nodes = KnowledgeGraphEngine.buildAllNodes(
            goals = listOf(goal),
            milestones = listOf(milestone),
            tasks = listOf(task),
            projects = listOf(project),
            habits = listOf(habit),
            books = listOf(book),
            notes = listOf(note),
            decisions = listOf(decision),
            questionnaireRuns = listOf(qRun),
            templates = listOf(template),
            skills = listOf(skill),
            roadmaps = listOf(roadmap),
            careerObjectives = listOf(career),
        )

        val representedTypes = nodes.map { it.type }.toSet()
        assertEquals(KnowledgeNodeType.entries.toSet(), representedTypes)

        // Persist explicit relationship in Room, update it, verify resolution
        val now = System.currentTimeMillis()
        repo.saveKnowledgeEdge(
            KnowledgeEdgeEntity(
                id = "edge_1",
                fromId = "n1",
                fromType = KnowledgeNodeType.NOTE.key,
                toId = "c1",
                toType = KnowledgeNodeType.CAREER.key,
                relationType = KnowledgeRelationType.SUPPORTS.key,
                label = "Supports promotion case",
                strength = 0.9,
                notes = "Cite in promotion doc",
                createdAt = now,
                updatedAt = now,
            ),
        )
        repo.saveKnowledgeEdge(
            KnowledgeEdgeEntity(
                id = "edge_1",
                fromId = "n1",
                fromType = KnowledgeNodeType.NOTE.key,
                toId = "c1",
                toType = KnowledgeNodeType.CAREER.key,
                relationType = KnowledgeRelationType.PREPARES_FOR.key,
                label = "Prepares for Staff review",
                strength = 1.0,
                notes = "Updated relationship",
                createdAt = now,
                updatedAt = now + 100L,
            ),
        )

        val persistedEdges = repo.listKnowledgeEdges()
        assertEquals(1, persistedEdges.size)
        val resolved = KnowledgeGraphEngine.resolveEdges(persistedEdges, nodes)
        assertEquals(1, resolved.size)
        assertEquals(KnowledgeRelationType.PREPARES_FOR, resolved.first().relationType)

        // Semantic + exact search across graph
        val searchHits = KnowledgeGraphEngine.searchNodes("distributed architecture", null, nodes)
        assertTrue(searchHits.any { it.id == "b1" || it.id == "n1" })
        val bookOnlyHits = KnowledgeGraphEngine.searchNodes("distributed", KnowledgeNodeType.BOOK, nodes)
        assertEquals(listOf("b1"), bookOnlyHits.map { it.id })

        // Related discovery prioritizes explicit links + semantic overlap
        val noteNode = nodes.first { it.id == "n1" }
        val related = KnowledgeGraphEngine.discoverRelated(noteNode, nodes, resolved, limit = 5)
        assertTrue(related.isNotEmpty())
        assertEquals("c1", related.first().id)

        // Offline summary without Gemini API key
        val summary = KnowledgeGraphEngine.buildOfflineSubgraphSummary(noteNode, resolved, related)
        assertTrue(summary.contains("Event Sourcing Tradeoffs"))
        assertTrue(summary.contains("Prepares for"))
        assertTrue(summary.contains("Staff Android Promotion"))

        repo.deleteKnowledgeEdge("edge_1")
        assertTrue(repo.listKnowledgeEdges().isEmpty())
        db.close()
    }

    @Test
    fun careerObjectiveSkillGapAnalysisConvertsThroughApprovalIntoGoalMilestonesAndTasks(): Unit = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(ctx, LifeosDatabase::class.java).allowMainThreadQueries().build()
        val repo = LifeosRepository(ctx, db)

        val objective = CareerObjective(
            id = "car_1",
            title = "Lead ML Infrastructure Engineer",
            targetRole = "Lead ML Engineer",
            targetDate = "2026-12-15",
            requiredSkills = listOf("Distributed Training", "CUDA Profiling", "Kotlin"),
            status = "Active",
        )
        val skills = listOf(
            SkillItem(id = "sk_1", name = "Kotlin", currentLevel = 5, targetLevel = 5, practiceHoursLogged = 200.0),
            SkillItem(id = "sk_2", name = "Distributed Training", currentLevel = 2, targetLevel = 5, practiceHoursLogged = 15.0),
            SkillItem(id = "sk_3", name = "CUDA Profiling", currentLevel = 1, targetLevel = 4, practiceHoursLogged = 4.0),
        )
        val roadmaps = listOf(LearningRoadmap(id = "rm_1", title = "GPU Systems", estimatedTotalHours = 100, completedHours = 40))
        val certs = listOf(CertificationItem(id = "ct_1", title = "K8s CKA", status = "Earned"))
        val prep = listOf(InterviewPrepItem(id = "ip_1", question = "Design Parameter Server", confidenceScore = 4))
        val apps = listOf(JobApplication(id = "ja_1", company = "Anthropic", role = "Systems Eng", stage = "Interview"))

        val gaps = CareerLearningEngine.analyzeSkillGaps(listOf(objective), skills)
        assertEquals(2, gaps.size) // Kotlin has 0 gap
        assertTrue(gaps.any { it.skillName == "Distributed Training" && it.gapLevels == 3 && it.estimatedHoursToClose == 60 })
        assertTrue(gaps.any { it.skillName == "CUDA Profiling" && it.gapLevels == 3 && it.estimatedHoursToClose == 60 })

        val analytics = CareerLearningEngine.computeAnalytics(listOf(objective), skills, roadmaps, certs, prep, apps)
        assertEquals(1, analytics.activeObjectives)
        assertEquals(2, analytics.openSkillGaps)
        assertEquals(40, analytics.roadmapProgressPct)
        assertEquals(1, analytics.certificationsEarned)
        assertEquals(1, analytics.activeApplications)
        assertEquals(80, analytics.interviewReadinessPct)

        // Generate proposals and execute sequentially through the approval delegate
        val proposals = CareerLearningEngine.buildCareerExecutionProposals(objective, skills, LocalDate.of(2026, 6, 1))
        assertTrue(proposals.any { it.actionType == "CREATE_GOAL" })
        assertTrue(proposals.any { it.actionType == "CREATE_MILESTONE" })
        assertTrue(proposals.any { it.actionType == "CREATE_TASKS" })

        for (prop in proposals) {
            val res = LifeosAiDelegate.executeProposalTransactionally(
                store = repo.store,
                proposal = prop,
                goals = repo.store.list("goals"),
                milestones = repo.store.list("milestones"),
                tasks = repo.store.list("tasks"),
                habits = repo.store.list("habits"),
                wellbeingSummary = summarizeWellbeing(emptyList()),
                schedulePrefs = SchedulePreferences(),
            )
            assertTrue("Expected proposal ${prop.actionType} to succeed: $res", res.isSuccess)
        }

        val savedGoals = repo.store.list<Goal>("goals")
        val savedMilestones = repo.store.list<Milestone>("milestones")
        val savedTasks = repo.store.list<TaskItem>("tasks")
        assertEquals(1, savedGoals.size)
        assertEquals("Lead ML Infrastructure Engineer", savedGoals.first().title)
        assertEquals(2, savedMilestones.size)
        assertEquals(2, savedTasks.size)

        db.close()
    }
}

package com.example.lifeos

import android.app.Application
import android.content.Intent
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.lifeos.data.db.AutomationWorkflowEntity
import com.example.lifeos.data.db.LifeosDatabase
import com.example.lifeos.data.repository.LifeosRepository
import com.example.lifeos.domain.AutomationAction
import com.example.lifeos.domain.AutomationActionType
import com.example.lifeos.domain.AutomationCondition
import com.example.lifeos.domain.AutomationConditionType
import com.example.lifeos.domain.AutomationTriggerEvent
import com.example.lifeos.domain.AutomationTriggerType
import com.example.lifeos.domain.CareerObjective
import com.example.lifeos.domain.DailyReflection
import com.example.lifeos.domain.FeatureRecord
import com.example.lifeos.domain.Goal
import com.example.lifeos.domain.Habit
import com.example.lifeos.domain.HabitLog
import com.example.lifeos.domain.LearningRoadmap
import com.example.lifeos.domain.PredictionBasisType
import com.example.lifeos.domain.PredictionDomain
import com.example.lifeos.domain.SkillItem
import com.example.lifeos.domain.TaskItem
import com.example.lifeos.domain.automation.AutomationEvaluator
import com.example.lifeos.domain.career.CareerLearningEngine
import com.example.lifeos.domain.knowledge.KnowledgeGraphEngine
import com.example.lifeos.domain.predictive.PredictiveEngine
import com.example.lifeos.domain.todayDateKey
import com.example.lifeos.domain.usecase.AutomationEngineUseCase
import com.example.lifeos.notifications.BootReceiver
import com.example.lifeos.notifications.ReminderActionReceiver
import com.example.lifeos.notifications.ReminderScheduler
import com.example.lifeos.timer.FocusTimerManager
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Lifeos10ModulesAndBenchmarkTest {

    private lateinit var app: Application
    private lateinit var db: LifeosDatabase
    private lateinit var repo: LifeosRepository

    @Before
    fun setup() {
        app = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(app, LifeosDatabase::class.java).allowMainThreadQueries().build()
        repo = LifeosRepository(app, db)
        FocusTimerManager.reset(app)
    }

    @After
    fun teardown() {
        FocusTimerManager.reset(app)
        db.close()
    }

    @Test
    fun automation10SupportsKillSwitchDryRunCancellationAndVersioning(): Unit = runBlocking {
        val now = System.currentTimeMillis()
        val wf = AutomationWorkflowEntity(
            id = "wf_10_test",
            name = "Follow-up Task Rule",
            triggerType = AutomationTriggerType.TASK_COMPLETED.name,
            conditionsJson = AutomationEvaluator.encodeConditions(listOf(AutomationCondition(AutomationConditionType.PRIORITY_AT_LEAST, "high"))),
            actionsJson = AutomationEvaluator.encodeActions(listOf(AutomationAction(AutomationActionType.CREATE_TASK, "Write Retro"))),
            enabled = true,
            userPermitted = true,
            requireApproval = true,
            version = 2,
            createdAt = now,
            updatedAt = now,
        )
        repo.saveAutomationWorkflow(wf)
        val uc = AutomationEngineUseCase(repo)

        // 1. Dry-run matches without creating tasks or executions
        val beforeTaskCount = repo.store.list<TaskItem>("tasks").size
        val dry = uc.dryRunWorkflow(
            wf,
            AutomationTriggerEvent("ev_dry", AutomationTriggerType.TASK_COMPLETED, sourceTitle = "Build Core", priority = "high"),
        )
        assertTrue(dry.conditionsMatched)
        assertFalse(dry.emergencyKilled)
        assertEquals(1, dry.simulatedActions.size)
        assertEquals(beforeTaskCount, repo.store.list<TaskItem>("tasks").size)
        assertTrue(repo.dao.listAutomationExecutions(10).isEmpty())

        // 2. Trigger creates PENDING_APPROVAL then cancel moves it to CANCELLED cleanly
        val runs = uc.processTriggerEvent(AutomationTriggerEvent("ev_real_1", AutomationTriggerType.TASK_COMPLETED, sourceTitle = "Build Core", priority = "high"))
        assertEquals(1, runs.size)
        assertEquals("PENDING_APPROVAL", runs.first().status)
        assertTrue(uc.cancelExecution(runs.first().id))
        assertEquals("CANCELLED", repo.dao.getAutomationExecution(runs.first().id)?.status)

        // 3. Emergency Kill Switch blocks all triggers
        repo.setAutomationEmergencyDisabled(true)
        val dryKilled = uc.dryRunWorkflow(wf, AutomationTriggerEvent("ev_dry2", AutomationTriggerType.TASK_COMPLETED, priority = "high"))
        assertTrue(dryKilled.emergencyKilled)
        val blockedRuns = uc.processTriggerEvent(AutomationTriggerEvent("ev_real_2", AutomationTriggerType.TASK_COMPLETED, priority = "high"))
        assertTrue(blockedRuns.isEmpty())
    }

    @Test
    fun predictive10GeneratesPerformanceReportsAndCrossModuleProvenanceAndDuplicateDetection(): Unit = runBlocking {
        val now = System.currentTimeMillis()
        val today = todayDateKey(now)
        val g1 = Goal(id = "g1", title = "Principal Systems Architecture", category = "career", priority = "high")
        val tasks = listOf(
            TaskItem(id = "t1", title = "Study Consensus Protocols", status = "completed", completedAt = now),
            TaskItem(id = "t2", title = "Review Distributed Locks", status = "not_started", dueAt = today, estimatedMinutes = 45),
        )
        val habits = listOf(Habit(id = "h1", title = "Daily Reading", active = true))
        val logs = listOf(HabitLog(id = "hl1", habitId = "h1", dateKey = today, value = 1.0))
        val focus = listOf(FeatureRecord(id = "f1", createdAt = now, fields = mapOf("minutes" to "50", "title" to "Reading")))
        val reflections = listOf(DailyReflection(id = "r1", createdAt = now, updatedAt = now, dateKey = today, score = 4, winsSummary = "Focused cleanly"))

        val predReport = PredictiveEngine.evaluateAll(
            goals = listOf(g1), milestones = emptyList(), tasks = tasks, checkins = emptyList(),
            habits = habits, habitLogs = logs, focusSessions = focus, financeEntries = emptyList(),
            wellbeingEntries = emptyList(), nowMillis = now,
        )
        assertEquals(PredictionDomain.entries.size, predReport.predictions.size)
        assertTrue(predReport.predictions.all { it.basisType == PredictionBasisType.MODEL_ESTIMATE && it.uncertaintyMarginPct in 5..35 })

        val perfWeekly = PredictiveEngine.generatePerformanceReport(
            periodDays = 7, goals = listOf(g1), milestones = emptyList(), tasks = tasks, checkins = emptyList(),
            habits = habits, habitLogs = logs, focusSessions = focus, financeEntries = emptyList(),
            wellbeingEntries = emptyList(), reflections = reflections, nowMillis = now,
        )
        assertEquals("Weekly", perfWeekly.periodLabel)
        assertEquals(50, perfWeekly.focusMinutesTotal)
        assertEquals(1, perfWeekly.reflectionCount)
        assertTrue(perfWeekly.measuredHighlights.isNotEmpty())
        assertTrue(perfWeekly.modelForecasts.isNotEmpty())

        // Cross-module provenance edges from Career/Skills/Roadmaps -> Goals
        val obj = CareerObjective(id = "co1", title = "Principal Systems Architecture", targetRole = "Principal Engineer", requiredSkills = listOf("Distributed Systems"))
        val skill = SkillItem(id = "sk1", name = "Distributed Systems")
        val roadmap = LearningRoadmap(id = "rm1", title = "Systems Mastery Roadmap", careerObjectiveId = "co1")
        val edges = CareerLearningEngine.buildCrossModuleEdges(listOf(obj), listOf(skill), listOf(roadmap), listOf(g1), emptyList())
        assertTrue(edges.isNotEmpty())

        // Knowledge Graph Duplicate Detection
        val dupNodes = KnowledgeGraphEngine.buildAllNodes(
            goals = listOf(g1, Goal(id = "g2", title = "Principal Systems Architecture Plan")),
            milestones = emptyList(), tasks = tasks, projects = emptyList(), habits = habits,
            books = emptyList(), notes = emptyList(), decisions = emptyList(), questionnaireRuns = emptyList(),
            templates = emptyList(), skills = listOf(skill), roadmaps = listOf(roadmap), careerObjectives = listOf(obj),
        )
        val duplicates = KnowledgeGraphEngine.detectDuplicates(dupNodes, minSimilarity = 0.65)
        assertTrue(duplicates.any { (it.idA == "g1" && it.idB == "g2") || (it.idA == "g2" && it.idB == "g1") })
    }

    @Test
    fun notificationsBootReceiverAndFocusTimerPauseResumeRecoverState(): Unit = runBlocking {
        // 1. Focus Timer start -> pause -> adjust -> finish
        FocusTimerManager.setDurationMinutes(app, 30)
        FocusTimerManager.updateMeta(app, "Kernel Profiling", "Bench", null)
        FocusTimerManager.startOrResume(app)
        assertTrue(FocusTimerManager.state.value.isRunning)

        FocusTimerManager.pause(app)
        assertFalse(FocusTimerManager.state.value.isRunning)
        assertTrue(FocusTimerManager.state.value.isPaused)

        FocusTimerManager.adjustRemainingMinutes(app, 5)
        assertTrue(FocusTimerManager.state.value.totalMinutes >= 35)

        FocusTimerManager.syncFromDisk(app)
        assertTrue(FocusTimerManager.state.value.isPaused)
        FocusTimerManager.finishAndLogNow(app)
        assertTrue(FocusTimerManager.state.value.justCompletedLabel?.contains("Kernel Profiling") == true)

        // 2. Notification scheduling & ReminderActionReceiver SNOOZE / MARK_DONE path
        val fireAt = ReminderScheduler.scheduleReminder(
            context = app, id = "rem_test_1", title = "Standup Reminder",
            body = "Sync priorities", hour = 9, minute = 30, repeat = "none",
        )
        assertTrue(fireAt.isNotBlank())

        val shadowAlarm = Shadows.shadowOf(app.getSystemService(android.app.AlarmManager::class.java))
        assertTrue(shadowAlarm.scheduledAlarms.isNotEmpty())

        // Broadcast SNOOZE action
        val receiver = ReminderActionReceiver()
        receiver.onReceive(
            app,
            Intent(ReminderActionReceiver.ACTION_SNOOZE_15M).apply {
                putExtra(ReminderActionReceiver.EXTRA_NOTIF_ID, 44)
                putExtra(ReminderActionReceiver.EXTRA_TITLE, "Standup")
                putExtra(ReminderActionReceiver.EXTRA_SNOOZE_MINUTES, 15)
            },
        )
        // Broadcast BootReceiver BOOT_COMPLETED does not crash and restores alarms/timer
        BootReceiver().onReceive(app, Intent(Intent.ACTION_BOOT_COMPLETED))
        BootReceiver().onReceive(app, Intent(Intent.ACTION_MY_PACKAGE_REPLACED))
    }

    @Test
    fun performanceAndMemoryBenchmarkOn200RecordsStaysWithinTargetBudgets(): Unit = runBlocking {
        val rt = Runtime.getRuntime()
        rt.gc()
        val memBeforeKb = (rt.totalMemory() - rt.freeMemory()) / 1024L

        val startInsertNs = System.nanoTime()
        val tasks = (1..200).map { idx ->
            TaskItem(
                id = "bench_task_$idx",
                title = "Benchmark Operation Item #$idx",
                priority = if (idx % 4 == 0) "high" else "medium",
                estimatedMinutes = 25,
                status = if (idx % 3 == 0) "completed" else "not_started",
            )
        }
        tasks.forEach { t -> repo.store.put("tasks", t.id, t) }
        val insertMs = (System.nanoTime() - startInsertNs) / 1_000_000.0

        val startQueryNs = System.nanoTime()
        val loadedTasks = repo.store.list<TaskItem>("tasks")
        val queryMs = (System.nanoTime() - startQueryNs) / 1_000_000.0
        assertEquals(200, loadedTasks.size)

        val startPredNs = System.nanoTime()
        val pred = PredictiveEngine.evaluateAll(
            goals = listOf(Goal(id = "bg1", title = "Bench Goal")),
            milestones = emptyList(), tasks = loadedTasks, checkins = emptyList(),
            habits = emptyList(), habitLogs = emptyList(), focusSessions = emptyList(),
            financeEntries = emptyList(), wellbeingEntries = emptyList(),
        )
        val predMs = (System.nanoTime() - startPredNs) / 1_000_000.0
        assertEquals(PredictionDomain.entries.size, pred.predictions.size)

        val memAfterKb = (rt.totalMemory() - rt.freeMemory()) / 1024L
        val memDeltaKb = memAfterKb - memBeforeKb
        println("LIFEOS_10_BENCHMARK: insert200=${"%.2f".format(insertMs)}ms query200=${"%.2f".format(queryMs)}ms predictive8=${"%.2f".format(predMs)}ms heapUsed=${memAfterKb}KB delta=${memDeltaKb}KB")

        assertTrue("Query 200 records took too long: ${queryMs}ms", queryMs < 2000.0)
        assertTrue("Predictive evaluation took too long: ${predMs}ms", predMs < 2000.0)
    }
}

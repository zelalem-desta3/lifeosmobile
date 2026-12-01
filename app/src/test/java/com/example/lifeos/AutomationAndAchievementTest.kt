package com.example.lifeos

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.lifeos.data.db.AutomationExecutionEntity
import com.example.lifeos.data.db.AutomationWorkflowEntity
import com.example.lifeos.data.db.LifeosDatabase
import com.example.lifeos.data.repository.LifeosRepository
import com.example.lifeos.domain.AutomationAction
import com.example.lifeos.domain.AutomationActionType
import com.example.lifeos.domain.AutomationCondition
import com.example.lifeos.domain.AutomationConditionType
import com.example.lifeos.domain.AutomationTriggerEvent
import com.example.lifeos.domain.AutomationTriggerType
import com.example.lifeos.domain.FeatureRecord
import com.example.lifeos.domain.Goal
import com.example.lifeos.domain.Habit
import com.example.lifeos.domain.HabitLog
import com.example.lifeos.domain.Milestone
import com.example.lifeos.domain.TaskItem
import com.example.lifeos.domain.achievement.AchievementEngine
import com.example.lifeos.domain.automation.AutomationEvaluator
import com.example.lifeos.domain.todayDateKey
import com.example.lifeos.domain.usecase.AutomationEngineUseCase
import com.example.lifeos.sync.AutomationWorker
import androidx.work.ListenableWorker
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import java.time.LocalDate
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AutomationAndAchievementTest {

    @Test
    fun automationConditionsLoopPreventionDuplicateBlockingApprovalAndRetryRecoveryWork(): Unit = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(ctx, LifeosDatabase::class.java).allowMainThreadQueries().build()
        val repo = LifeosRepository(ctx, db)
        val useCase = AutomationEngineUseCase(repo)
        val now = 1_780_000_000_000L

        // 1. Condition evaluator checks
        val condEvent = AutomationTriggerEvent(
            eventId = "ev_cond",
            triggerType = AutomationTriggerType.NEW_FINANCIAL_TRANSACTION,
            priority = "high",
            completionStatus = "logged",
            goalProgressPct = 35.0,
            availableMinutes = 90,
            transactionAmount = 420.0,
            sourceTitle = "Unexpected repair invoice",
            timestampMs = now,
        )
        assertTrue(
            AutomationEvaluator.matchesAllConditions(
                listOf(
                    AutomationCondition(AutomationConditionType.PRIORITY_AT_LEAST, "high"),
                    AutomationCondition(AutomationConditionType.BUDGET_THRESHOLD_EXCEEDED, "250"),
                    AutomationCondition(AutomationConditionType.GOAL_PROGRESS_BELOW, "50"),
                    AutomationCondition(AutomationConditionType.AVAILABLE_TIME_AT_LEAST, "60"),
                    AutomationCondition(AutomationConditionType.COMPLETION_STATUS, "logged"),
                    AutomationCondition(AutomationConditionType.CUSTOM_FIELD_MATCH, "invoice"),
                ),
                condEvent,
            ),
        )
        assertFalse(
            AutomationEvaluator.matchesAllConditions(
                listOf(AutomationCondition(AutomationConditionType.BUDGET_THRESHOLD_EXCEEDED, "500")),
                condEvent,
            ),
        )

        // 2. Loop prevention check
        assertTrue(AutomationEvaluator.wouldCauseLoop("wf_auto_1", condEvent.copy(originWorkflowId = "wf_auto_1")))
        assertTrue(AutomationEvaluator.wouldCauseLoop("wf_auto_2", condEvent.copy(recursionDepth = AutomationEvaluator.MAX_RECURSION_DEPTH)))
        assertFalse(AutomationEvaluator.wouldCauseLoop("wf_auto_2", condEvent))

        // 3. Create approval-gated workflow & verify dedup + approval gating + permission revocation
        val wf = AutomationWorkflowEntity(
            id = "wf_test_auto",
            name = "Test Recovery Flow",
            description = "Creates a follow-up task and report",
            triggerType = AutomationTriggerType.TASK_OVERDUE.name,
            conditionsJson = AutomationEvaluator.encodeConditions(listOf(AutomationCondition(AutomationConditionType.PRIORITY_AT_LEAST, "high"))),
            actionsJson = AutomationEvaluator.encodeActions(
                listOf(
                    AutomationAction(AutomationActionType.CREATE_TASK, title = "Recover Missed Priority", priority = "high"),
                    AutomationAction(AutomationActionType.GENERATE_REPORT, title = "Overdue Audit Report"),
                ),
            ),
            enabled = true,
            userPermitted = true,
            requireApproval = true,
            maxRunsPerDay = 5,
            cooldownMinutes = 60,
            createdAt = now,
            updatedAt = now,
        )
        repo.saveAutomationWorkflow(wf)

        val overdueEvent = AutomationTriggerEvent(
            eventId = "ev_1",
            triggerType = AutomationTriggerType.TASK_OVERDUE,
            sourceRecordId = "task_99",
            sourceTitle = "Ship security audit",
            priority = "critical",
            timestampMs = now,
        )
        val firstBatch = useCase.processTriggerEvent(overdueEvent).filter { it.workflowId == wf.id }
        assertEquals(1, firstBatch.size)
        val exec1 = firstBatch.first()
        assertEquals("PENDING_APPROVAL", exec1.status)

        // Same trigger inside cooldown bucket must be atomically blocked by dedupKey unique index
        val duplicateBatch = useCase.processTriggerEvent(overdueEvent.copy(eventId = "ev_2", timestampMs = now + 5_000L))
            .filter { it.workflowId == wf.id }
        assertTrue(duplicateBatch.isEmpty())

        // Revoking user permission blocks approving the pending execution
        repo.saveAutomationWorkflow(wf.copy(userPermitted = false))
        val deniedResult = useCase.approvePendingExecution(exec1.id)
        assertTrue(deniedResult.isFailure)

        // Restoring permission lets approval execute real tasks + reports
        repo.saveAutomationWorkflow(wf.copy(userPermitted = true))
        val approved = useCase.approvePendingExecution(exec1.id)
        assertTrue(approved.isSuccess)
        assertEquals("SUCCEEDED", approved.getOrThrow().status)
        assertTrue(repo.store.list<TaskItem>("tasks").any { it.title == "Recover Missed Priority" })
        assertTrue(repo.store.list<FeatureRecord>("knowledge_notes").any { it.fields["title"] == "Overdue Audit Report" })

        // 4. Retry recovery from RETRY_WAIT -> SUCCEEDED
        val retryExec = AutomationExecutionEntity(
            id = "exec_retry_1",
            workflowId = wf.id,
            dedupKey = "${wf.id}__RETRY_TEST",
            triggerEventId = "ev_retry",
            status = "RETRY_WAIT",
            attempts = 1,
            maxAttempts = 3,
            nextRetryAt = now - 1_000L,
            errorMessage = "Transient storage lock",
            createdAt = now - 10_000L,
            updatedAt = now - 10_000L,
        )
        repo.dao.upsertAutomationExecution(retryExec)
        val retriedCount = useCase.processDueRetries(now)
        assertEquals(1, retriedCount)
        val recovered = repo.dao.listAutomationExecutions(50).first { it.id == "exec_retry_1" }
        assertEquals("SUCCEEDED", recovered.status)
        assertEquals(2, recovered.attempts)

        db.close()
    }

    @Test
    fun achievementsEnforceDailyAntiOverworkCapsAndRewardGraceRecoveryOffline() {
        val now = 1_780_000_000_000L
        val today = todayDateKey(now)
        val habit = Habit(id = "h1", title = "Daily Reading", active = true, startedAt = today)

        // Spamming 20 tasks in a single day should yield the exact same XP as 5 tasks due to MAX_TASK_XP_PER_DAY
        val fiveTasks = (1..5).map { i ->
            TaskItem(id = "t_$i", title = "Task $i", status = "completed", priority = "high", completedAt = now)
        }
        val twentyTasks = (1..20).map { i ->
            TaskItem(id = "t_$i", title = "Task $i", status = "completed", priority = "high", completedAt = now)
        }
        // Excessive 240m focus in one day caps daily focus XP at 180m (staying below 300m lifetime badge threshold)
        val focus240SingleDay = listOf(
            FeatureRecord(id = "f1", createdAt = now, fields = mapOf("date" to today, "minutes" to "240")),
        )
        val focus180SingleDay = listOf(
            FeatureRecord(id = "f1", createdAt = now, fields = mapOf("date" to today, "minutes" to "180")),
        )

        val res5 = AchievementEngine.evaluate(
            goals = emptyList(),
            milestones = emptyList(),
            tasks = fiveTasks,
            habits = listOf(habit),
            habitLogs = emptyList(),
            focusSessions = focus180SingleDay,
            existingUnlocked = emptyList(),
            nowMillis = now,
        )
        val res20 = AchievementEngine.evaluate(
            goals = emptyList(),
            milestones = emptyList(),
            tasks = twentyTasks,
            habits = listOf(habit),
            habitLogs = emptyList(),
            focusSessions = focus240SingleDay,
            existingUnlocked = emptyList(),
            nowMillis = now,
        )

        assertEquals(res5.dashboard.totalXp, res20.dashboard.totalXp)
        assertTrue(res5.dashboard.antiOverworkNote.contains("5 tasks/day"))

        // Completing a goal, milestone, and using Grace Recovery unlocks badges & challenges
        val logs = listOf(
            HabitLog(id = "hl1", habitId = "h1", dateKey = today, timingStatus = "recovered", createdAt = now),
        )
        val goals = listOf(Goal(id = "g1", title = "Ship 9.0", status = "completed", completedAt = now))
        val milestones = (1..5).map { idx ->
            Milestone(id = "m_$idx", goalId = "g1", title = "M$idx", completed = true, completedAt = now)
        }
        val evolved = AchievementEngine.evaluate(
            goals = goals,
            milestones = milestones,
            tasks = fiveTasks,
            habits = listOf(habit),
            habitLogs = logs,
            focusSessions = focus180SingleDay,
            existingUnlocked = emptyList(),
            nowMillis = now,
        )
        val unlockedKeys = evolved.newlyUnlocked.map { it.achievementKey }.toSet()
        assertTrue("FIRST_GOAL_COMPLETED" in unlockedKeys)
        assertTrue("MILESTONE_5" in unlockedKeys)
        assertTrue("GRACE_RECOVERY_1" in unlockedKeys)
        assertTrue("ZERO_OVERDUE" in unlockedKeys)
        assertTrue(evolved.dashboard.level >= 2)
        assertTrue(evolved.dashboard.challenges.any { it.id == "wk_priority" && it.completed })
        assertTrue(evolved.dashboard.challenges.any { it.id == "mo_milestone" && it.completed })
    }

    @Test
    fun automationWorkerDetectsMissedHabitsAndRespectsDedup(): Unit = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        WorkManagerTestInitHelper.initializeTestWorkManager(ctx)
        val db = LifeosDatabase.getInstance(ctx)
        db.lifeosDao().wipeAllTables()
        val repo = LifeosRepository(ctx, db)
        repo.ensureStarterWorkflows()

        val startedThreeDaysAgo = LocalDate.now().minusDays(3).toString()
        repo.store.put(
            "habits",
            "h_worker_missed",
            Habit(id = "h_worker_missed", title = "Evening Mobility", active = true, cadence = "daily", startedAt = startedThreeDaysAgo),
        )

        val worker1 = TestListenableWorkerBuilder<AutomationWorker>(ctx).build()
        val result1 = worker1.doWork()
        assertEquals(ListenableWorker.Result.success(), result1)

        val missedExecs1 = db.lifeosDao().listAutomationExecutions(50).filter { it.workflowId == "wf_habit_miss_recovery" }
        assertEquals(1, missedExecs1.size)

        // Re-running worker immediately must not duplicate the execution due to dedupKey
        val worker2 = TestListenableWorkerBuilder<AutomationWorker>(ctx).build()
        val result2 = worker2.doWork()
        assertEquals(ListenableWorker.Result.success(), result2)

        val missedExecs2 = db.lifeosDao().listAutomationExecutions(50).filter { it.workflowId == "wf_habit_miss_recovery" }
        assertEquals(1, missedExecs2.size)
        db.lifeosDao().wipeAllTables()
    }
}

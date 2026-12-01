package com.example.lifeos

import android.Manifest
import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.lifeos.data.db.LifeosDatabase
import com.example.lifeos.data.repository.LifeosRepository
import com.example.lifeos.device.DeviceIntegrationService
import com.example.lifeos.domain.FeatureRecord
import com.example.lifeos.domain.Goal
import com.example.lifeos.domain.Habit
import com.example.lifeos.domain.TaskItem
import com.example.lifeos.domain.VoiceActionType
import com.example.lifeos.domain.VoiceExecutionResult
import com.example.lifeos.domain.VoiceIntentKind
import com.example.lifeos.domain.VoiceSettings
import com.example.lifeos.domain.todayDateKey
import com.example.lifeos.domain.usecase.VoiceCommandUseCase
import com.example.lifeos.domain.voice.VoiceIntentParser
import com.example.lifeos.timer.FocusTimerManager
import com.example.lifeos.ui.navigation.Route
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import java.time.LocalDate
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class VoiceAndDeviceTest {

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
    fun parsesQuestionsCommandsAndConfirmationsAccurately() {
        val focus = VoiceIntentParser.parse("Start a 45-minute focus session on Architecture")
        assertEquals(VoiceIntentKind.COMMAND, focus.kind)
        assertEquals(VoiceActionType.START_FOCUS, focus.actionType)
        assertEquals(45, focus.durationMinutes)

        val goal = VoiceIntentParser.parse("Create goal Master Distributed Systems by 2026-12-30")
        assertEquals(VoiceIntentKind.CONFIRMATION_REQUIRED, goal.kind)
        assertEquals(VoiceActionType.CREATE_GOAL, goal.actionType)
        assertEquals("2026-12-30", goal.dueDate)

        val question = VoiceIntentParser.parse("What should I work on next?")
        assertEquals(VoiceIntentKind.QUESTION, question.kind)
        assertEquals(VoiceActionType.ASK_COACH, question.actionType)

        val nav = VoiceIntentParser.parse("Open Digital Twin")
        assertEquals(VoiceActionType.NAVIGATE, nav.actionType)
        assertEquals("digital_twin", nav.targetRouteKey)
    }

    @Test
    fun voiceCommandUseCaseExecutesFocusTaskGoalWithConfirmationHabitAndJournal() = runBlocking {
        val uc = VoiceCommandUseCase(repo)
        val settings = VoiceSettings(confirmGoalCreation = true, saveVoiceJournalsToSecondBrain = true)

        // 1. Focus timer command creates real running session
        val focusRes = uc.handleTranscript("Start a 45-minute focus session", settings)
        assertTrue(focusRes is VoiceExecutionResult.Executed)
        assertTrue(FocusTimerManager.state.value.isRunning)
        assertEquals(45, FocusTimerManager.state.value.totalMinutes)

        // 2. Task creation command saves real task
        val taskRes = uc.handleTranscript("Create task Finish quarterly audit tomorrow high priority", settings)
        assertTrue(taskRes is VoiceExecutionResult.Executed)
        val tasks = repo.store.list<TaskItem>("tasks")
        assertEquals(1, tasks.size)
        assertEquals("high", tasks.first().priority)

        // 3. Goal creation requires confirmation first, does NOT write prematurely
        val goalPending = uc.handleTranscript("Create goal Launch Beta App by 2026-12-15", settings)
        assertTrue(goalPending is VoiceExecutionResult.NeedsConfirmation)
        assertTrue(repo.store.list<Goal>("goals").isEmpty())

        // After confirmation -> Goal is persisted
        val confirmed = uc.executeParsed((goalPending as VoiceExecutionResult.NeedsConfirmation).intent, settings, confirmed = true)
        assertTrue(confirmed is VoiceExecutionResult.Executed)
        assertEquals(1, repo.store.list<Goal>("goals").size)

        // 4. Habit check-in logs habit
        repo.store.put("habits", "h1", Habit(id = "h1", title = "Morning Walk"))
        val habRes = uc.handleTranscript("Check in habit Morning Walk", settings)
        assertTrue(habRes is VoiceExecutionResult.Executed)
        assertEquals(1, repo.store.list<com.example.lifeos.domain.HabitLog>("habit_logs").size)

        // 5. Voice journal saves both journal & Second Brain note
        val journalRes = uc.handleTranscript("Journal Clear head after evening walk", settings)
        assertTrue(journalRes is VoiceExecutionResult.Executed)
        assertEquals(1, repo.store.list<com.example.lifeos.domain.FeatureRecord>("voice_journals").size)
        assertEquals(1, repo.store.list<com.example.lifeos.domain.FeatureRecord>("knowledge_notes").size)
        assertTrue(repo.dao.listVoiceHistory(20).size >= 5)
    }

    @Test
    fun deviceIntegrationsHandleDeniedAndGrantedPermissionsGracefully() {
        val shadowApp = Shadows.shadowOf(app)
        shadowApp.denyPermissions(
            Manifest.permission.READ_CALENDAR,
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        )
        val svc = DeviceIntegrationService(app)
        val deniedSnapshot = svc.collectSnapshot(ttsReady = false)
        assertEquals(8, deniedSnapshot.statuses.size)
        assertFalse(deniedSnapshot.statuses.first { it.id == "calendar" }.permissionGranted)
        assertTrue(deniedSnapshot.calendarEvents.isEmpty())
        assertTrue(deniedSnapshot.statuses.all { it.degradedFallback.isNotBlank() })

        shadowApp.grantPermissions(Manifest.permission.READ_CALENDAR, Manifest.permission.RECORD_AUDIO)
        val grantedSnapshot = svc.collectSnapshot(ttsReady = true)
        assertTrue(grantedSnapshot.statuses.first { it.id == "calendar" }.permissionGranted)
        assertTrue(grantedSnapshot.statuses.first { it.id == "speech" }.permissionGranted)
    }

    @Test
    fun voiceRoutesAllTargetsSafelyHandlesEmptyTaskAndComputesTodayScopedBriefing() = runBlocking {
        // 1. Empty "add task" / "create task" does not throw NPE and rejects cleanly
        val emptyAdd = VoiceIntentParser.parse("add task")
        assertEquals(VoiceActionType.CREATE_TASK, emptyAdd.actionType)
        assertEquals("", emptyAdd.title)
        val uc = VoiceCommandUseCase(repo)
        val emptyRes = uc.handleTranscript("create task", VoiceSettings())
        assertTrue(emptyRes is VoiceExecutionResult.Rejected)

        // 2. "Remind me to ..." parses as CREATE_TASK with due date
        val remind = VoiceIntentParser.parse("Remind me to file expenses tomorrow", baseDate = LocalDate.of(2026, 6, 1))
        assertEquals(VoiceActionType.CREATE_TASK, remind.actionType)
        assertEquals("file expenses", remind.title)
        assertEquals("2026-06-02", remind.dueDate)

        // 3. All voice navigation targets resolve to real non-Today routes
        assertEquals(Route.AutomationStudio, resolveVoiceRoute(VoiceIntentParser.parse("Open automation").targetRouteKey!!))
        assertEquals(Route.CareerLearning, resolveVoiceRoute(VoiceIntentParser.parse("Open career").targetRouteKey!!))
        assertEquals(Route.DeviceIntegrations, resolveVoiceRoute(VoiceIntentParser.parse("Open device integrations").targetRouteKey!!))
        assertEquals(Route.LibraryList, resolveVoiceRoute(VoiceIntentParser.parse("Open library").targetRouteKey!!))
        assertEquals(Route.Wisdom, resolveVoiceRoute(VoiceIntentParser.parse("Open wisdom").targetRouteKey!!))
        assertEquals(Route.Calendar, resolveVoiceRoute(VoiceIntentParser.parse("Open calendar").targetRouteKey!!))
        assertEquals(Route.Decisions, resolveVoiceRoute(VoiceIntentParser.parse("Open decision lab").targetRouteKey!!))
        assertEquals(Route.VoiceAssistant, resolveVoiceRoute(VoiceIntentParser.parse("Open voice assistant").targetRouteKey!!))

        // 4. Daily briefing counts ONLY today's completed tasks and includes today's focus minutes
        val now = System.currentTimeMillis()
        val today = todayDateKey(now)
        val tenDaysAgo = now - 10L * 86_400_000L
        repo.store.put("tasks", "old_done", TaskItem(id = "old_done", title = "Old Done", status = "completed", completedAt = tenDaysAgo))
        repo.store.put("tasks", "today_done", TaskItem(id = "today_done", title = "Today Done", status = "completed", completedAt = now))
        repo.store.put("focus_sessions", "f_today", FeatureRecord(id = "f_today", createdAt = now, fields = mapOf("date" to today, "minutes" to "50")))

        val brief = uc.handleTranscript("Give me my daily briefing", VoiceSettings())
        assertTrue(brief is VoiceExecutionResult.Executed)
        val spoken = (brief as VoiceExecutionResult.Executed).spokenMessage
        assertTrue("Expected 1 task completed today in: $spoken", spoken.contains("1 task(s) completed today"))
        assertTrue("Expected 50m focus logged in: $spoken", spoken.contains("50m of focus logged"))
    }
}

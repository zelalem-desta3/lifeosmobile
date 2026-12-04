package com.example.lifeos

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import com.example.lifeos.data.db.AutomationWorkflowEntity
import com.example.lifeos.data.db.LifeosDatabase
import com.example.lifeos.data.remote.AiPlatformService
import com.example.lifeos.data.remote.ExternalIntegrationsClient
import com.example.lifeos.data.remote.LifeosApiClient
import com.example.lifeos.data.repository.LifeosRepository
import com.example.lifeos.domain.AiPlatformPrefs
import com.example.lifeos.domain.AiProviderConfig
import com.example.lifeos.domain.AiProviderType
import com.example.lifeos.domain.AutomationAction
import com.example.lifeos.domain.AutomationActionType
import com.example.lifeos.domain.AutomationTriggerType
import com.example.lifeos.domain.BookHighlight
import com.example.lifeos.domain.BookProgress
import com.example.lifeos.domain.Goal
import com.example.lifeos.domain.IntelligencePrivacyConfig
import com.example.lifeos.domain.LearningResource
import com.example.lifeos.domain.Milestone
import com.example.lifeos.domain.SubTaskItem
import com.example.lifeos.domain.TaskItem
import com.example.lifeos.domain.action.ActionExecutionEngine
import com.example.lifeos.domain.integrations.ConnectedAccountRecord
import com.example.lifeos.domain.integrations.EmailIntelligenceEngine
import com.example.lifeos.domain.integrations.EmailMessageRecord
import com.example.lifeos.domain.integrations.ExternalCalendarEvent
import com.example.lifeos.domain.integrations.IntegrationProvider
import com.example.lifeos.domain.integrations.TimeBlockRecord
import com.example.lifeos.domain.library.BookDiscoveryClient
import com.example.lifeos.domain.library.CuratedLibraryCatalog
import com.example.lifeos.domain.todayDateKey
import com.example.lifeos.domain.tools.UniversalToolRegistry
import com.example.lifeos.domain.usecase.AutomationEngineUseCase
import com.example.lifeos.ui.screens.BookReaderScreen
import com.example.lifeos.ui.screens.IntegrationsCenterScreen
import com.example.lifeos.ui.screens.LibraryListScreen
import com.example.lifeos.ui.screens.LocalCalendarScreen
import com.example.lifeos.ui.screens.PlannerScreen
import com.example.lifeos.ui.theme.LifeosTheme
import com.example.lifeos.ui.theme.ThemeMode
import com.example.lifeos.ui.viewmodel.LifeosIntegrationsDelegate
import com.example.lifeos.ui.viewmodel.LifeosViewModel
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.InetSocketAddress
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LifeosUltimateUpgradeTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var app: Application
    private lateinit var db: LifeosDatabase
    private lateinit var repo: LifeosRepository
    private var server: HttpServer? = null

    @Before
    fun setup() {
        app = ApplicationProvider.getApplicationContext()
        WorkManagerTestInitHelper.initializeTestWorkManager(app)
        db = Room.inMemoryDatabaseBuilder(app, LifeosDatabase::class.java).allowMainThreadQueries().build()
        repo = LifeosRepository(app, db)
    }

    @After
    fun teardown() {
        server?.stop(0)
        repo.secureStorage.wipeAllSecrets()
        db.close()
    }

    private fun waitUntilIdle(timeoutMillis: Long = 8000L, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMillis
        while (!condition()) {
            if (System.currentTimeMillis() > deadline) {
                throw AssertionError("Condition not met within $timeoutMillis ms")
            }
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            composeRule.waitForIdle()
            runBlocking { kotlinx.coroutines.delay(25L) }
        }
    }

    @Test
    fun actionExecutionEngineHandlesDependenciesRecurrenceChecklistsAndGoalPlans(): Unit = runBlocking {
        val vm = LifeosViewModel(app)
        val today = todayDateKey()

        val t1Id = vm.addTask("Setup Network Lab", dueAt = today, estimatedMinutes = 45, contextTag = "@deep")
        val t2Id = vm.addTask(
            title = "Run Packet Capture Audit",
            dueAt = today,
            estimatedMinutes = 30,
            dependsOnTaskIds = listOf(t1Id),
            recurrence = "weekly",
            subtasks = listOf(SubTaskItem("sub1", "Capture 100 packets"), SubTaskItem("sub2", "Export summary")),
        )

        val allAfterAdd = vm.store.list<TaskItem>("tasks")
        val t2 = allAfterAdd.first { it.id == t2Id }
        assertTrue(ActionExecutionEngine.isTaskBlocked(t2, allAfterAdd))
        assertEquals(listOf("Setup Network Lab"), ActionExecutionEngine.blockingTitles(t2, allAfterAdd))

        vm.toggleTaskSubtask(t2, "sub1")
        val t2Updated = vm.store.get<TaskItem>(t2Id)!!
        assertTrue(t2Updated.subtasks.first { it.id == "sub1" }.done)

        val t1 = allAfterAdd.first { it.id == t1Id }
        vm.completeTask(t1, loggedActualMinutes = 40)
        val afterT1Done = vm.store.list<TaskItem>("tasks")
        assertFalse(ActionExecutionEngine.isTaskBlocked(afterT1Done.first { it.id == t2Id }, afterT1Done))
        assertEquals(40, afterT1Done.first { it.id == t1Id }.actualMinutes)

        // Completing weekly recurring task spawns next occurrence 7 days later
        vm.completeTask(afterT1Done.first { it.id == t2Id }, loggedActualMinutes = 28)
        val afterT2Done = vm.store.list<TaskItem>("tasks")
        val spawned = afterT2Done.filter { it.title == "Run Packet Capture Audit" && it.status == "not_started" }
        assertEquals(1, spawned.size)
        assertEquals(LocalDate.parse(today).plusWeeks(1).toString(), spawned.first().dueAt)

        // Generate & apply AI Goal Execution Architect plan
        val plan = ActionExecutionEngine.generateExecutionPlan(
            prompt = "Master Kotlin Coroutines & Flow and become a full-stack developer in 4 weeks",
        )
        val goalId = vm.applyActionExecutionPlan(plan)
        assertNotNull(vm.store.get<Goal>(goalId))
        assertTrue(vm.store.list<Milestone>("milestones").any { it.goalId == goalId })
        assertTrue(vm.store.list<TaskItem>("tasks").count { it.goalId == goalId } >= 4)
        assertTrue(vm.store.list<LearningResource>("learning_resources").isNotEmpty())
    }

    @Test
    fun externalIntegrationsPkceSyncDedupAutomationAndConfirmedSendWorkEndToEnd(): Unit = runBlocking {
        var sentSubject = ""
        val localServer = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        localServer.createContext("/oauth/token") { ex ->
            val bytes = """{"access_token":"ya29.test_access_token_123","refresh_token":"1//test_refresh_456"}""".toByteArray()
            ex.responseHeaders.add("Content-Type", "application/json")
            ex.sendResponseHeaders(200, bytes.size.toLong())
            ex.responseBody.use { it.write(bytes) }
        }
        localServer.createContext("/gmail/v1/users/me/messages/send") { ex ->
            sentSubject = ex.requestBody.bufferedReader().readText()
            val bytes = """{"id":"sent_msg_1"}""".toByteArray()
            ex.responseHeaders.add("Content-Type", "application/json")
            ex.sendResponseHeaders(200, bytes.size.toLong())
            ex.responseBody.use { it.write(bytes) }
        }
        localServer.createContext("/gmail/v1/users/me/messages/gm_101") { ex ->
            val bytes = """
                {
                  "id": "gm_101",
                  "snippet": "Urgent: please confirm Q4 architecture proposal by tomorrow at 2:00 pm?",
                  "labelIds": ["INBOX", "UNREAD"],
                  "payload": {
                    "headers": [
                      {"name": "From", "value": "Alex Rivera <alex@company.com>"},
                      {"name": "Subject", "value": "Urgent: Review Q4 Architecture Meeting"},
                      {"name": "To", "value": "me@company.com"}
                    ],
                    "parts": [{"filename": "q4_spec.pdf"}]
                  }
                }
            """.trimIndent().toByteArray()
            ex.responseHeaders.add("Content-Type", "application/json")
            ex.sendResponseHeaders(200, bytes.size.toLong())
            ex.responseBody.use { it.write(bytes) }
        }
        localServer.createContext("/gmail/v1/users/me/messages") { ex ->
            val bytes = """{"messages":[{"id":"gm_101"}],"nextPageToken":"cursor_2"}""".toByteArray()
            ex.responseHeaders.add("Content-Type", "application/json")
            ex.sendResponseHeaders(200, bytes.size.toLong())
            ex.responseBody.use { it.write(bytes) }
        }
        localServer.start()
        server = localServer
        val port = localServer.address.port

        val client = ExternalIntegrationsClient(
            secureStorage = repo.secureStorage,
            gmailApiBase = "http://127.0.0.1:$port/gmail/v1",
            googleTokenUrl = "http://127.0.0.1:$port/oauth/token",
        )
        val autoUseCase = AutomationEngineUseCase(repo)
        val delegate = LifeosIntegrationsDelegate(repo, autoUseCase, client)

        // Install IMPORTANT_EMAIL_RECEIVED automation workflow
        val nowMs = System.currentTimeMillis()
        repo.saveAutomationWorkflow(
            AutomationWorkflowEntity(
                id = "wf_email_triage_test",
                name = "Important Email Proposal",
                description = "Create proposal when important email arrives",
                triggerType = AutomationTriggerType.IMPORTANT_EMAIL_RECEIVED.name,
                conditionsJson = "[]",
                actionsJson = """[{"type":"ANALYZE_EMAIL_AND_PROPOSE","title":"Review Email"}]""",
                enabled = true,
                userPermitted = true,
                requireApproval = false,
                createdAt = nowMs,
                updatedAt = nowMs,
            ),
        )

        val session = delegate.preparePkceConnect(IntegrationProvider.GMAIL, "me@company.com", "client-id-123")
        assertTrue(session.authorizeUrl.contains("code_challenge_method=S256"))
        assertTrue(session.authorizeUrl.contains("state=${session.state}"))

        // State mismatch rejected
        val badState = delegate.completePkceAuthorization("auth_code_xyz", state = "wrong_state")
        assertTrue(badState.isFailure)

        // Valid state succeeds and stores token exclusively in EncryptedSharedPreferences
        val accRes = delegate.completePkceAuthorization("auth_code_xyz", state = session.state)
        assertTrue(accRes.isSuccess)
        val acc = accRes.getOrThrow()
        assertEquals("ya29.test_access_token_123", repo.secureStorage.getIntegrationAccessToken(acc.id))
        val rawRecordJson = repo.dao.listCollection("connected_accounts").first().dataJson
        assertFalse(rawRecordJson.contains("ya29.test_access_token_123"))

        // First sync imports & analyzes email + fires automation proposal
        val log1 = delegate.syncAccount(acc)
        assertEquals("SUCCEEDED", log1.status)
        assertEquals(1, log1.newCount)
        assertEquals(0, log1.duplicateSkipped)

        val emails = repo.store.list<EmailMessageRecord>("email_messages")
        assertEquals(1, emails.size)
        val msg = emails.first()
        assertTrue(msg.isImportant)
        assertTrue(msg.unansweredNeedsReply)
        assertTrue(msg.attachmentNames.contains("q4_spec.pdf"))
        assertTrue(msg.extractedDeadlines.isNotEmpty())
        assertTrue(repo.dao.listAutomationExecutions(10).any { it.workflowId == "wf_email_triage_test" && it.status == "SUCCEEDED" })

        // Re-sync deduplicates same externalMessageId
        val log2 = delegate.syncAccount(acc)
        assertEquals(0, log2.newCount)
        assertEquals(1, log2.duplicateSkipped)

        // Convert to task & event
        val createdTask = delegate.convertEmailToTask(msg)
        assertNotNull(repo.store.get<TaskItem>(createdTask.id))
        val createdEvent = delegate.convertEmailToCalendarEvent(msg)
        assertNotNull(repo.store.get<ExternalCalendarEvent>(createdEvent.id))

        // Send email explicit confirmation gate
        val deniedSend = delegate.sendEmailWithConfirmation(acc, "alex@company.com", "Re: Q4", "Confirmed", msg.id, explicitUserConfirmation = false)
        assertTrue(deniedSend.isFailure)
        val allowedSend = delegate.sendEmailWithConfirmation(acc, "alex@company.com", "Re: Q4", "Confirmed", msg.id, explicitUserConfirmation = true)
        assertTrue(allowedSend.isSuccess)
        assertTrue(sentSubject.contains("raw"))
    }

    @Test
    fun libraryCuratedCategoriesOnlineDiscoveryAndAnthropicProviderWork(): Unit = runBlocking {
        val localServer = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        localServer.createContext("/books/v1/volumes") { ex ->
            val bytes = """
                {
                  "items": [{
                    "id": "gb_ddia_1",
                    "volumeInfo": {
                      "title": "Designing Distributed Systems",
                      "authors": ["Brendan Burns"],
                      "description": "Patterns and paradigms for scalable reliable services.",
                      "categories": ["Computers"],
                      "averageRating": 4.7,
                      "publishedDate": "2018-02-20",
                      "previewLink": "https://books.google.com/preview/gb_ddia_1"
                    }
                  }]
                }
            """.trimIndent().toByteArray()
            ex.responseHeaders.add("Content-Type", "application/json")
            ex.sendResponseHeaders(200, bytes.size.toLong())
            ex.responseBody.use { it.write(bytes) }
        }
        localServer.createContext("/openlib/search.json") { ex ->
            val bytes = """
                {
                  "docs": [{
                    "key": "/works/OL123W",
                    "title": "Clean Architecture",
                    "author_name": ["Robert C. Martin"],
                    "first_publish_year": 2017,
                    "ratings_average": 4.6
                  }]
                }
            """.trimIndent().toByteArray()
            ex.responseHeaders.add("Content-Type", "application/json")
            ex.sendResponseHeaders(200, bytes.size.toLong())
            ex.responseBody.use { it.write(bytes) }
        }
        localServer.createContext("/anthropic/v1/messages") { ex ->
            assertEquals("sk-ant-test-key", ex.requestHeaders.getFirst("x-api-key"))
            assertEquals("2023-06-01", ex.requestHeaders.getFirst("anthropic-version"))
            val bytes = """
                {
                  "content": [{"type": "text", "text": "Focus on your highest-leverage 90m block first."}],
                  "usage": {"input_tokens": 90, "output_tokens": 18}
                }
            """.trimIndent().toByteArray()
            ex.responseHeaders.add("Content-Type", "application/json")
            ex.sendResponseHeaders(200, bytes.size.toLong())
            ex.responseBody.use { it.write(bytes) }
        }
        localServer.start()
        server = localServer
        val port = localServer.address.port

        // 1. Curated 12 categories coverage
        val merged = CuratedLibraryCatalog.mergedBooks(emptyList(), emptyList())
        val coveredCategories = merged.map { it.category }.toSet()
        assertEquals(12, CuratedLibraryCatalog.categories.size)
        CuratedLibraryCatalog.categories.forEach { cat ->
            assertTrue("Category missing: $cat", cat in coveredCategories)
        }

        // 2. BookDiscoveryClient parses Google Books + Open Library
        val discovery = BookDiscoveryClient(
            googleBooksApiBase = "http://127.0.0.1:$port/books/v1",
            openLibraryApiBase = "http://127.0.0.1:$port/openlib",
        )
        val onlineBooks = discovery.searchOnline("Distributed").getOrThrow()
        assertEquals(2, onlineBooks.size)
        assertTrue(onlineBooks.any { it.sourceProvider == "Google Books" && it.rating == 4.7 })
        assertTrue(onlineBooks.any { it.sourceProvider == "Open Library" && it.publishedYear == 2017 })

        // 3. Anthropic provider connection test & chat
        val platform = AiPlatformService(repo, UniversalToolRegistry(repo))
        val claudeProv = AiProviderConfig(
            id = "anthropic_claude",
            type = AiProviderType.ANTHROPIC,
            displayName = "Anthropic Claude",
            baseUrl = "http://127.0.0.1:$port/anthropic/v1",
            model = "claude-3-5-haiku-latest",
            enabled = true,
            priority = 1,
        )
        platform.savePrefs(
            AiPlatformPrefs(
                activeProviderId = claudeProv.id,
                enableFallbackChain = false,
                providers = listOf(claudeProv),
            ),
        )
        val conn = platform.testProviderConnection(claudeProv, apiKeyOverride = "sk-ant-test-key")
        assertTrue(conn.reachable)
        val chatRes = platform.chat(
            systemPrompt = "Coach",
            history = emptyList(),
            userPrompt = "What next?",
            privacy = IntelligencePrivacyConfig(),
            apiKeyOverrides = mapOf("anthropic_claude" to "sk-ant-test-key"),
        )
        assertEquals(AiProviderType.ANTHROPIC, chatRes.usedProviderType)
        assertTrue(chatRes.text.contains("90m block"))
        assertEquals(90, chatRes.promptTokens)
        assertEquals(18, chatRes.completionTokens)
    }

    @Test
    fun scheduleConflictDetectionAndCloudSessionSecurityWork(): Unit = runBlocking {
        val date = todayDateKey()
        val startMs = LocalDate.parse(date).atTime(9, 30).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val endMs = startMs + 3_600_000L
        val conflicts = EmailIntelligenceEngine.detectScheduleConflicts(
            dateKey = date,
            tasks = emptyList(),
            blocks = listOf(TimeBlockRecord("b1", "90m Deep Coding", date, startHour = 9, durationMinutes = 90)),
            externalEvents = listOf(ExternalCalendarEvent("e1", "acc1", "ev1", IntegrationProvider.GOOGLE_CALENDAR, "Architecture Sync", startMs, endMs, date)),
        )
        assertEquals(1, conflicts.size)
        assertTrue(conflicts.first().itemA.contains("90m Deep Coding") || conflicts.first().itemB.contains("90m Deep Coding"))

        val localServer = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        localServer.createContext("/api/v1/auth/sessions") { ex ->
            val bytes = when (ex.requestMethod) {
                "GET" -> """{"data":{"sessions":[{"id":"sess_1","device":"Pixel 8","ip":"10.0.0.2","current":true},{"id":"sess_2","device":"Web Browser","ip":"10.0.0.5","current":false}]}}""".toByteArray()
                "DELETE" -> """{"data":{"revoked":true}}""".toByteArray()
                else -> "{}".toByteArray()
            }
            ex.responseHeaders.add("Content-Type", "application/json")
            ex.sendResponseHeaders(200, bytes.size.toLong())
            ex.responseBody.use { it.write(bytes) }
        }
        localServer.createContext("/api/v1/account") { ex ->
            val bytes = """{"data":{"deleted":true}}""".toByteArray()
            ex.responseHeaders.add("Content-Type", "application/json")
            ex.sendResponseHeaders(200, bytes.size.toLong())
            ex.responseBody.use { it.write(bytes) }
        }
        localServer.start()
        server = localServer
        val port = localServer.address.port

        val api = LifeosApiClient(app, repo.secureStorage)
        api.configureBaseUrl("http://127.0.0.1:$port/api/v1").getOrThrow()
        repo.secureStorage.saveSessionTokens("jwt_at", "jwt_rt", "user@lifeos.dev")

        val sessions = api.listActiveSessions().getOrThrow()
        assertEquals(2, sessions.size)
        assertTrue(api.revokeSession("sess_2").isSuccess)
        assertTrue(api.deleteCloudAccount().isSuccess)
        assertFalse(api.hasActiveSession())
    }

    @Test
    fun plannerUiKanbanTimelineAndArchitectWork() {
        val vm = LifeosViewModel(app)
        composeRule.setContent {
            LifeosTheme(mode = ThemeMode.DARK) {
                PlannerScreen(vm = vm)
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("planner_mode_kanban").performScrollTo().performClick()
        composeRule.onNodeWithTag("planner_mode_timeline").performScrollTo().performClick()
        composeRule.onNodeWithTag("planner_mode_tasks").performScrollTo().performClick()
        composeRule.onNodeWithTag("planner_ai_assistant_btn").performScrollTo().performClick()
        composeRule.onNodeWithText("AI Action Execution Architect").assertIsDisplayed()
        composeRule.onNodeWithText("Close").performClick()
    }

    @Test
    fun integrationsCenterTriageAndEmailToTaskWork() {
        val vm = LifeosViewModel(app)
        composeRule.setContent {
            LifeosTheme(mode = ThemeMode.DARK) {
                IntegrationsCenterScreen(vm = vm, onBack = {})
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("integrations_paste_triage_btn").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("triage_sender_input").performScrollTo().performTextReplacement("boss@acme.com")
        composeRule.onNodeWithTag("triage_subject_input").performScrollTo().performTextReplacement("Urgent Sprint Deadline")
        composeRule.onNodeWithTag("triage_body_input").performScrollTo().performTextReplacement("Please confirm deployment plan by tomorrow?")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("triage_submit_btn").assertIsEnabled().performClick()
        waitUntilIdle { vm.emailMessages.value.any { it.subject == "Urgent Sprint Deadline" } }
        val triaged = vm.emailMessages.value.first { it.subject == "Urgent Sprint Deadline" }
        composeRule.onNodeWithTag("email_to_task_${triaged.id}").performScrollTo().performClick()
        waitUntilIdle {
            runBlocking { vm.store.list<TaskItem>("tasks").any { it.title.contains("Urgent Sprint Deadline") } } &&
                vm.emailMessages.value.firstOrNull { it.id == triaged.id }?.convertedTaskId != null
        }
    }

    @Test
    fun bookReaderSurfaceAndHighlightPersist() {
        val vm = LifeosViewModel(app)
        composeRule.setContent {
            LifeosTheme(mode = ThemeMode.DARK) {
                BookReaderScreen(vm = vm, bookId = "curated_atomic_habits", onBack = {})
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("reader_surface_sepia").performScrollTo().performClick()
        composeRule.onNodeWithTag("reader_highlight_input").performScrollTo().performTextInput("Never miss twice")
        composeRule.onNodeWithTag("reader_highlight_add").performScrollTo().performClick()
        waitUntilIdle {
            vm.bookProgressList.value.firstOrNull { it.id == "curated_atomic_habits" }
                ?.highlights?.any { it.excerpt == "Never miss twice" } == true
        }
    }

    @Test
    fun calendarTimeBlockBuilderWorks() {
        val vm = LifeosViewModel(app)
        composeRule.setContent {
            LifeosTheme(mode = ThemeMode.DARK) {
                LocalCalendarScreen(vm = vm, onNavigate = {}, onBack = {})
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("cal_toggle_block_builder").performScrollTo().performClick()
        composeRule.onNodeWithTag("cal_timeblock_title").performScrollTo().performTextInput("Deep Kernel Study")
        composeRule.onNodeWithTag("cal_timeblock_add_btn").performScrollTo().performClick()
        waitUntilIdle { vm.timeBlocks.value.any { it.title == "Deep Kernel Study" && it.durationMinutes == 90 } }
    }
}

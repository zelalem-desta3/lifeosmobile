package com.example.lifeos

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import com.example.lifeos.data.db.LifeosDatabase
import com.example.lifeos.data.repository.LifeosRepository
import com.example.lifeos.data.security.SecureStorage
import com.example.lifeos.domain.AgentPermissionConfig
import com.example.lifeos.domain.CareerObjective
import com.example.lifeos.domain.DecisionCriterion
import com.example.lifeos.domain.DecisionOption
import com.example.lifeos.domain.DecisionRecord
import com.example.lifeos.domain.FeatureRecord
import com.example.lifeos.domain.FocusRoomPreset
import com.example.lifeos.domain.Goal
import com.example.lifeos.domain.Habit
import com.example.lifeos.domain.IntelligencePrivacyConfig
import com.example.lifeos.domain.SkillItem
import com.example.lifeos.domain.TaskItem
import com.example.lifeos.domain.UniversalToolRequest
import com.example.lifeos.domain.lifex.AutomationMarketplaceCatalog
import com.example.lifeos.domain.tools.UniversalToolRegistry
import com.example.lifeos.timer.FocusTimerManager
import com.example.lifeos.ui.screens.AccountScreen
import com.example.lifeos.ui.screens.AchievementsScreen
import com.example.lifeos.ui.screens.AutomationStudioScreen
import com.example.lifeos.ui.screens.DecisionLabScreen
import com.example.lifeos.ui.screens.FeatureModuleScreen
import com.example.lifeos.ui.screens.FocusScreen
import com.example.lifeos.ui.theme.LifeosTheme
import com.example.lifeos.ui.theme.ThemeMode
import com.example.lifeos.ui.viewmodel.LifeosViewModel
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.net.InetSocketAddress

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LifeosAllNewToolsVerificationTest {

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
        FocusTimerManager.reset(app)
    }

    @After
    fun teardown() {
        server?.stop(0)
        FocusTimerManager.reset(app)
        SecureStorage(app).wipeAllSecrets()
        repo.secureStorage.wipeAllSecrets()
        db.close()
    }

    private fun waitUntilIdle(timeoutMillis: Long = 5000L, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMillis
        while (!condition()) {
            if (System.currentTimeMillis() > deadline) {
                throw AssertionError("Condition not met within $timeoutMillis ms")
            }
            ShadowLooper.idleMainLooper()
            composeRule.waitForIdle()
            Thread.sleep(20L)
        }
    }

    @Test
    fun all27UniversalToolsExecuteEndToEndCleanly(): Unit = runBlocking {
        val registry = UniversalToolRegistry(repo)
        assertEquals(27, registry.specs.size)

        val privacy = IntelligencePrivacyConfig()
        val perms = AgentPermissionConfig()

        // Seed prerequisites
        val goalId = repo.store.put("goals", "g_all_1", Goal(id = "g_all_1", title = "Distributed Architecture", priority = "high"))
        val taskId = repo.store.put("tasks", "t_all_1", TaskItem(id = "t_all_1", title = "Audit Raft Log", priority = "high", goalId = goalId))
        repo.store.put("habits", "h_all_1", Habit(id = "h_all_1", title = "Deep Reading", active = true))
        repo.store.put("career_objectives", "co_all_1", CareerObjective(id = "co_all_1", title = "Staff Engineer", targetRole = "Staff Engineer", requiredSkills = listOf("Kotlin")))
        repo.store.put("skills_inventory", "sk_all_1", SkillItem(id = "sk_all_1", name = "Kotlin", currentLevel = 2, targetLevel = 5))
        repo.store.put("execution_projects", "pr_all_1", FeatureRecord(id = "pr_all_1", fields = mapOf("title" to "LIFEOS Sync Engine"), status = "In Progress"))
        repo.ensureStarterWorkflows()

        suspend fun runAndAssertSuccess(toolId: String, params: Map<String, String> = emptyMap(), confirmed: Boolean = true) {
            val out = registry.execute(
                request = UniversalToolRequest(toolId = toolId, callerType = "COACH", params = params, confirmed = confirmed),
                privacy = privacy,
                perms = perms,
            )
            assertEquals("Expected $toolId to succeed but got ${out.status}: ${out.outputText}", "SUCCEEDED", out.status)
        }

        runAndAssertSuccess("goal.list")
        runAndAssertSuccess("goal.create", mapOf("title" to "Complete Tool Verification", "priority" to "high", "targetDate" to "2026-12-31"))
        runAndAssertSuccess("task.list_ranked", mapOf("limit" to "5"))
        runAndAssertSuccess("task.create", mapOf("title" to "Verify New Task Tool", "priority" to "medium", "estimatedMinutes" to "20"))
        runAndAssertSuccess("task.complete", mapOf("taskId" to taskId))
        assertEquals("completed", repo.store.get<TaskItem>(taskId)?.status)

        runAndAssertSuccess("habit.checkin", mapOf("habitTitle" to "Deep Reading"))
        assertTrue(repo.store.list<com.example.lifeos.domain.HabitLog>("habit_logs").isNotEmpty())

        runAndAssertSuccess("focus.start", mapOf("minutes" to "30", "intention" to "Tool Check Focus"))
        assertTrue(FocusTimerManager.state.value.isRunning)
        runAndAssertSuccess("focus.pause")
        assertTrue(FocusTimerManager.state.value.isPaused)
        runAndAssertSuccess("focus.resume")
        assertTrue(FocusTimerManager.state.value.isRunning)
        FocusTimerManager.pause(app)

        runAndAssertSuccess("finance.log_entry", mapOf("title" to "Cloud Server", "amount" to "45.5", "kind" to "Expense", "category" to "Infra"))
        runAndAssertSuccess("finance.summary")
        runAndAssertSuccess("finance.health")

        runAndAssertSuccess("note.create", mapOf("title" to "Tool Audit Note", "body" to "All tools verified", "tags" to "audit,tools"))
        val createdNoteId = repo.store.list<FeatureRecord>("knowledge_notes").first { it.fields["title"] == "Tool Audit Note" }.id
        runAndAssertSuccess("knowledge.search", mapOf("query" to "Distributed"))
        runAndAssertSuccess("knowledge.link", mapOf("fromId" to createdNoteId, "toId" to goalId, "relationType" to "supports"))

        runAndAssertSuccess("milestone.create", mapOf("goalId" to goalId, "title" to "Verified Milestone", "targetDate" to "2026-11-30"))
        runAndAssertSuccess("checkin.log", mapOf("goalId" to goalId, "status" to "on_track", "nextAction" to "Proceed"))
        runAndAssertSuccess("decision.list")
        runAndAssertSuccess("wellbeing.log", mapOf("energy" to "5", "stress" to "2", "sleepHours" to "8.0"))
        runAndAssertSuccess("predictive.evaluate")
        runAndAssertSuccess("career.skill_gaps")
        runAndAssertSuccess("memory.save", mapOf("content" to "User runs morning verification sprints", "category" to "habit"))
        runAndAssertSuccess("memory.recall", mapOf("query" to "verification"))
        runAndAssertSuccess("system.diagnostics")
        runAndAssertSuccess("project.summary")
        runAndAssertSuccess("security.posture")
        runAndAssertSuccess("automation.status")

        val executedToolIds = repo.dao.listUniversalToolExecutions(100)
            .filter { it.status == "SUCCEEDED" }
            .map { it.toolId }
            .toSet()
        val missing = registry.specs.map { it.toolId }.filter { it !in executedToolIds }
        assertTrue("All 27 tools must succeed, missing: $missing", missing.isEmpty())
    }

    @Test
    fun focusRoomsDecisionArenaWealthMissionsEnergyRecoveryDailyMissionsAndMarketplaceWorkInUi(): Unit = runBlocking {
        val appDb = LifeosDatabase.getInstance(app)
        val appDao = appDb.lifeosDao()
        appDao.wipeAllTables()

        val vm = LifeosViewModel(app)
        try {
            // Seed Decision for Decision Arena + Wealth Mission + Wellbeing for Energy Recovery + Completed Tasks/Goals for Daily Mission claim
            val crit = DecisionCriterion("c1", "Upside", 9)
            val dec = DecisionRecord(
                id = "dec_arena_check_1",
                title = "Select Architecture Path",
                context = "Compare clean offline-first SQLite sync vs manual export",
                status = "Evaluating",
                criteria = listOf(crit),
                options = listOf(
                    DecisionOption(id = "o1", name = "Auto Cloud Merge", scores = mapOf("c1" to 9)),
                    DecisionOption(id = "o2", name = "Manual Export", scores = mapOf("c1" to 5)),
                ),
            )
            vm.saveDecision(dec)
            vm.saveWealthMission("Safety Reserve", "RUNWAY", 5000.0, 1500.0, 350.0)
            vm.saveFeatureRecord(
                "wellbeing_checkins",
                FeatureRecord(
                    id = "wb_check_1",
                    fields = mapOf("energy" to "2", "stress" to "5", "sleep" to "5.0"),
                    status = "Needs attention",
                ),
            )
            // Complete 3 tasks today to unlock daily sprint mission claim
            val today = com.example.lifeos.domain.todayDateKey()
            repeat(3) { i ->
                val tid = vm.addTask("Mission Task ${i + 1}", dueAt = today)
                val t = vm.store.get<TaskItem>(tid)!!
                vm.completeTask(t)
            }

            val screen = androidx.compose.runtime.mutableStateOf("focus")
            composeRule.setContent {
                LifeosTheme(mode = ThemeMode.DARK, reducedMotion = true) {
                    when (screen.value) {
                        "focus" -> FocusScreen(vm = vm, onNavigate = {}, onBack = {})
                        "decision" -> DecisionLabScreen(vm = vm, onNavigate = {}, onBack = {})
                        "finance" -> FeatureModuleScreen(vm = vm, featureId = "finance", onNavigate = {}, onBack = {})
                        "wellbeing" -> FeatureModuleScreen(vm = vm, featureId = "wellbeing", onNavigate = {}, onBack = {})
                        "achievements" -> AchievementsScreen(vm = vm, onBack = {})
                        else -> AutomationStudioScreen(vm = vm, onBack = {})
                    }
                }
            }

            // 1. Focus Rooms UI
            composeRule.onNodeWithTag("focus_rooms_card").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("focus_room_${FocusRoomPreset.CODING_LAB.key}").performScrollTo().performClick()
            waitUntilIdle { vm.focusRoomConfig.value.roomKey == FocusRoomPreset.CODING_LAB.key }

            // 2. Decision Arena UI
            composeRule.runOnIdle { screen.value = "decision" }
            waitUntilIdle { vm.decisions.value.any { it.id == dec.id } }
            composeRule.onNodeWithTag("dec_arena_${dec.id}").performScrollTo().assertIsDisplayed()
            assertEquals(2, vm.evaluateDecisionArena(dec).size)

            // 3. Wealth Builder Missions UI (+100 contribution)
            composeRule.runOnIdle { screen.value = "finance" }
            waitUntilIdle { vm.wealthMissions.value.isNotEmpty() }
            val wmId = vm.wealthMissions.value.first().id
            composeRule.onNodeWithTag("wealth_builder_card").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("wealth_contrib_$wmId").performScrollTo().performClick()
            waitUntilIdle { vm.wealthMissions.value.first { it.id == wmId }.currentAmount == 1600.0 }

            // 4. Energy & Burnout Recovery UI + Report
            composeRule.runOnIdle { screen.value = "wellbeing" }
            composeRule.onNodeWithTag("energy_recovery_card").performScrollTo().assertIsDisplayed()
            assertTrue(vm.analyzeEnergyRecovery().recommendations.isNotEmpty())

            // 5. Daily Missions Claim UI + Life RPG
            composeRule.runOnIdle { screen.value = "achievements" }
            val execMissionId = "dm_exec_$today"
            composeRule.onNodeWithTag("daily_mission_$execMissionId").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("dm_claim_$execMissionId").performScrollTo().performClick()
            waitUntilIdle { vm.missionClaims.value.any { it.missionId == execMissionId } }

            // 6. Automation Marketplace Install UI
            composeRule.runOnIdle { screen.value = "automation" }
            val firstTplId = AutomationMarketplaceCatalog.templates.first().id
            composeRule.onNodeWithTag("auto_marketplace_section").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("auto_install_$firstTplId").performScrollTo().performClick()
            waitUntilIdle { vm.automationWorkflows.value.any { it.id == "mkt_$firstTplId" } }
        } finally {
            appDao.wipeAllTables()
        }
    }

    @Test
    fun accountScreenLoginMfaAndOauthAutomaticallyMergeLocalSqliteWithCloud(): Unit = runBlocking {
        val appDb = LifeosDatabase.getInstance(app)
        val appDao = appDb.lifeosDao()
        val appStore = com.example.lifeos.data.db.LifeosStore(appDao)
        val secure = SecureStorage(app)
        appDao.wipeAllTables()
        secure.wipeAllSecrets()

        val pushedIds = mutableListOf<String>()
        var mfaMode = false

        val localServer = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        localServer.createContext("/health") { ex ->
            val bytes = """{"ok":true}""".toByteArray()
            ex.sendResponseHeaders(200, bytes.size.toLong())
            ex.responseBody.use { it.write(bytes) }
        }
        localServer.createContext("/api/v1/auth/oauth/providers") { ex ->
            val bytes = """{"data":{"providers":[{"id":"github","label":"GitHub"}]}}""".toByteArray()
            ex.sendResponseHeaders(200, bytes.size.toLong())
            ex.responseBody.use { it.write(bytes) }
        }
        localServer.createContext("/api/v1/auth/login") { ex ->
            val bytes = if (mfaMode) {
                """{"data":{"requiresMfa":true,"mfaToken":"mfa_tok_merge"}}"""
            } else {
                """{"data":{"accessToken":"acc_ui_1","refreshToken":"ref_ui_1","user":{"email":"ui-merge@lifeos.app","displayName":"UI Tester"}}}"""
            }.toByteArray()
            ex.sendResponseHeaders(200, bytes.size.toLong())
            ex.responseBody.use { it.write(bytes) }
        }
        localServer.createContext("/api/v1/auth/login/mfa") { ex ->
            // Notice: no user object returned -> verifies LifeosApiClient preserves pendingMfaEmail
            val bytes = """{"data":{"accessToken":"acc_mfa_1","refreshToken":"ref_mfa_1"}}""".toByteArray()
            ex.sendResponseHeaders(200, bytes.size.toLong())
            ex.responseBody.use { it.write(bytes) }
        }
        localServer.createContext("/api/v1/auth/oauth/exchange") { ex ->
            val bytes = """{"data":{"accessToken":"acc_oauth_1","refreshToken":"ref_oauth_1","user":{"email":"oauth-user@lifeos.app"}}}""".toByteArray()
            ex.sendResponseHeaders(200, bytes.size.toLong())
            ex.responseBody.use { it.write(bytes) }
        }
        localServer.createContext("/api/v1/sync/pull") { ex ->
            val bytes = """
                {
                  "data": {
                    "records": [
                      {
                        "id": "cloud_note_1",
                        "collection": "knowledge_notes",
                        "createdAt": 1000,
                        "updatedAt": 50000,
                        "data": {"id":"cloud_note_1","fields":{"title":"Synced Cloud Note","body":"From cloud"},"status":"Captured"}
                      }
                    ]
                  }
                }
            """.trimIndent().toByteArray()
            ex.sendResponseHeaders(200, bytes.size.toLong())
            ex.responseBody.use { it.write(bytes) }
        }
        localServer.createContext("/api/v1/sync/push") { ex ->
            val obj = JSONObject(ex.requestBody.bufferedReader().readText())
            pushedIds += obj.optString("id")
            val bytes = """{"data":{"rev":"rev-${pushedIds.size}"}}""".toByteArray()
            ex.sendResponseHeaders(200, bytes.size.toLong())
            ex.responseBody.use { it.write(bytes) }
        }
        localServer.start()
        server = localServer
        val port = localServer.address.port

        try {
            // Seed pre-existing offline local task
            appStore.put("tasks", "pre_login_local_task", TaskItem(id = "pre_login_local_task", title = "Pre-login Local Task"))
            val vm = LifeosViewModel(app)
            assertTrue(vm.updateServerUrl("http://127.0.0.1:$port/api/v1").isSuccess)

            // 1. AccountScreen UI login triggers merge & shows Sync Card
            composeRule.setContent {
                LifeosTheme(mode = ThemeMode.DARK, reducedMotion = true) {
                    AccountScreen(vm = vm, onNavigate = {}, onBack = {})
                }
            }
            composeRule.onNodeWithTag("account_email_input").performScrollTo().performTextInput("ui-merge@lifeos.app")
            composeRule.onNodeWithTag("account_pass_input").performScrollTo().performTextInput("SecretPass123!")
            composeRule.onNodeWithTag("account_submit_btn").performScrollTo().performClick()

            waitUntilIdle {
                vm.sessionEmail.value == "ui-merge@lifeos.app" &&
                    vm.lastSyncSummary.value != null &&
                    runBlocking { appStore.get<FeatureRecord>("cloud_note_1") != null }
            }
            assertTrue(pushedIds.contains("pre_login_local_task"))
            composeRule.onNodeWithTag("account_sync_card").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("account_sync_now_btn").performScrollTo().assertIsDisplayed()

            // 2. Sign out, switch to MFA mode where server omits user.email -> verify email preserved & merge runs
            vm.logoutServer()
            pushedIds.clear()
            mfaMode = true
            val loginMfa = vm.loginServer("mfa-user@lifeos.app", "SecretPass123!")
            assertTrue(loginMfa.getOrThrow().requiresMfa)
            val mfaRes = vm.verifyMfa("654321")
            assertTrue(mfaRes.isSuccess)
            assertEquals("mfa-user@lifeos.app", vm.sessionEmail.value)
            assertTrue(pushedIds.contains("pre_login_local_task"))

            // 3. Sign out, test OAuth exchange -> verify auto-sync & merge runs
            vm.logoutServer()
            pushedIds.clear()
            val oauthRes = vm.exchangeOauthCode("oauth_code_123")
            assertTrue(oauthRes.isSuccess)
            assertEquals("oauth-user@lifeos.app", vm.sessionEmail.value)
            assertTrue(pushedIds.contains("pre_login_local_task"))
            assertFalse(appStore.list<TaskItem>("tasks").isEmpty())
        } finally {
            appDao.wipeAllTables()
            secure.wipeAllSecrets()
        }
    }
}

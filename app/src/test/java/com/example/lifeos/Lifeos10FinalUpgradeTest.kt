package com.example.lifeos

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import com.example.lifeos.data.db.AutomationWorkflowEntity
import com.example.lifeos.data.db.LifeosDatabase
import com.example.lifeos.data.remote.AiPlatformService
import com.example.lifeos.data.remote.LifeosApiClient
import com.example.lifeos.data.repository.LifeosRepository
import com.example.lifeos.domain.AgentId
import com.example.lifeos.domain.AgentPermissionConfig
import com.example.lifeos.domain.AgentTool
import com.example.lifeos.domain.AiModelCapabilities
import com.example.lifeos.domain.AiPlatformPrefs
import com.example.lifeos.domain.AiProposal
import com.example.lifeos.domain.AiProviderConfig
import com.example.lifeos.domain.AiProviderType
import com.example.lifeos.domain.AutomationAction
import com.example.lifeos.domain.AutomationActionType
import com.example.lifeos.domain.AutomationTriggerEvent
import com.example.lifeos.domain.AutomationTriggerType
import com.example.lifeos.domain.CareerObjective
import com.example.lifeos.domain.Checkin
import com.example.lifeos.domain.DecisionRecord
import com.example.lifeos.domain.FeatureRecord
import com.example.lifeos.domain.Goal
import com.example.lifeos.domain.Habit
import com.example.lifeos.domain.HabitLog
import com.example.lifeos.domain.IntelligencePrivacyConfig
import com.example.lifeos.domain.KnowledgeNodeType
import com.example.lifeos.domain.Milestone
import com.example.lifeos.domain.UniversalToolRequest
import com.example.lifeos.domain.VaultIndexItem
import com.example.lifeos.domain.VaultSecret
import com.example.lifeos.domain.VoiceActionType
import com.example.lifeos.domain.VoiceExecutionResult
import com.example.lifeos.domain.VoiceSettings
import com.example.lifeos.domain.agent.AgentWorkspaceSnapshot
import com.example.lifeos.domain.agent.MultiAgentOrchestrator
import com.example.lifeos.domain.automation.AutomationEvaluator
import com.example.lifeos.domain.dateKeyFromMillis
import com.example.lifeos.domain.predictive.PredictiveEngine
import com.example.lifeos.domain.todayDateKey
import com.example.lifeos.domain.tools.UniversalToolRegistry
import com.example.lifeos.domain.usecase.AutomationEngineUseCase
import com.example.lifeos.domain.usecase.VoiceCommandUseCase
import com.example.lifeos.domain.voice.VoiceIntentParser
import com.example.lifeos.timer.FocusTimerManager
import com.example.lifeos.ui.viewmodel.LifeosViewModel
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.InetSocketAddress
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Lifeos10FinalUpgradeTest {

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
        repo.secureStorage.wipeAllSecrets()
        db.close()
    }

    @Test
    fun apiClientRefreshesTokenOn401AndValidatesConnectionUrl(): Unit = runBlocking {
        val refreshCalls = AtomicInteger(0)
        val pullCalls = AtomicInteger(0)

        val localServer = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        localServer.createContext("/api/v1/auth/refresh") { ex ->
            refreshCalls.incrementAndGet()
            val body = ex.requestBody.bufferedReader().readText()
            assertTrue(body.contains("refresh-tok-1"))
            val resp = """{"accessToken":"new-tok-2","refreshToken":"refresh-tok-2","user":{"email":"u@lifeos.dev"}}""".toByteArray()
            ex.responseHeaders.add("Content-Type", "application/json")
            ex.sendResponseHeaders(200, resp.size.toLong())
            ex.responseBody.use { it.write(resp) }
        }
        localServer.createContext("/api/v1/sync/pull") { ex ->
            val attempt = pullCalls.incrementAndGet()
            val auth = ex.requestHeaders.getFirst("Authorization").orEmpty()
            if (auth == "Bearer old-tok-1") {
                val bytes = """{"error":"expired"}""".toByteArray()
                ex.sendResponseHeaders(401, bytes.size.toLong())
                ex.responseBody.use { it.write(bytes) }
            } else {
                assertEquals("Bearer new-tok-2", auth)
                val bytes = """{"ok":true,"attempt":$attempt}""".toByteArray()
                ex.responseHeaders.add("Content-Type", "application/json")
                ex.sendResponseHeaders(200, bytes.size.toLong())
                ex.responseBody.use { it.write(bytes) }
            }
        }
        localServer.start()
        server = localServer
        val port = localServer.address.port

        val client = LifeosApiClient(app, repo.secureStorage)
        // 1. Missing scheme fails cleanly with actionable guidance
        val badConn = client.testConnection("localhost:4000")
        assertFalse(badConn.first)
        assertTrue(badConn.second.contains("http://") || badConn.second.contains("https://"))

        // 2. 401 Unauthorized triggers refresh + transparent retry
        assertTrue(client.configureBaseUrl("http://127.0.0.1:$port/api/v1").isSuccess)
        repo.secureStorage.saveSessionTokens("old-tok-1", "refresh-tok-1", "u@lifeos.dev")
        val pullRes = client.requestJson("GET", "/sync/pull")
        assertTrue(pullRes.isSuccess)
        assertEquals(1, refreshCalls.get())
        assertEquals(2, pullCalls.get())
        assertEquals("new-tok-2", repo.secureStorage.getAccessToken())
        assertEquals("refresh-tok-2", repo.secureStorage.getRefreshToken())
    }

    @Test
    fun aiPlatformEnforcesHttpsKeylessLocalToolConfirmGatingCapabilitiesAndRedaction(): Unit = runBlocking {
        var lastRequestBody = ""
        val localServer = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        localServer.createContext("/v1/models") { ex ->
            val bytes = """{"data":[{"id":"llama3.2"}]}""".toByteArray()
            ex.responseHeaders.add("Content-Type", "application/json")
            ex.sendResponseHeaders(200, bytes.size.toLong())
            ex.responseBody.use { it.write(bytes) }
        }
        localServer.createContext("/v1/chat/completions") { ex ->
            lastRequestBody = ex.requestBody.bufferedReader().readText()
            assertNull(ex.requestHeaders.getFirst("Authorization"))
            val resp = """
                {
                  "choices": [{
                    "message": {
                      "content": "Proposing your new goal cleanly.",
                      "tool_calls": [{
                        "function": {
                          "name": "goal.create",
                          "arguments": "{\"title\":\"Launch Personal OS\",\"priority\":\"high\",\"targetDate\":\"2026-12-31\"}"
                        }
                      }]
                    }
                  }],
                  "usage": {"prompt_tokens": 50, "completion_tokens": 20}
                }
            """.trimIndent().toByteArray()
            ex.responseHeaders.add("Content-Type", "application/json")
            ex.sendResponseHeaders(200, resp.size.toLong())
            ex.responseBody.use { it.write(resp) }
        }
        localServer.createContext("/leak/chat/completions") { ex ->
            val bytes = """{"error":"rejected key sk-SecretLeakedToken1234567890"}""".toByteArray()
            ex.sendResponseHeaders(401, bytes.size.toLong())
            ex.responseBody.use { it.write(bytes) }
        }
        localServer.start()
        server = localServer
        val port = localServer.address.port

        val platform = AiPlatformService(repo, UniversalToolRegistry(repo))

        // 1. Plain http remote URL rejected
        val insecureRemote = AiProviderConfig(
            id = "bad_remote",
            type = AiProviderType.OPENAI_COMPATIBLE,
            displayName = "Insecure",
            baseUrl = "http://api.openai.com/v1",
            model = "gpt-4o-mini",
        )
        val probeBad = platform.testProviderConnection(insecureRemote, apiKeyOverride = "sk-remote12345")
        assertFalse(probeBad.reachable)
        assertTrue(probeBad.message.contains("HTTPS", ignoreCase = true))

        // 2. Keyless local http OpenAI-compatible works AND goal.create queues PENDING proposal without bypassing confirmation
        val localKeyless = AiProviderConfig(
            id = "ollama_local",
            type = AiProviderType.OPENAI_COMPATIBLE,
            displayName = "Ollama Local",
            baseUrl = "http://127.0.0.1:$port/v1",
            model = "llama3.2",
            enabled = true,
            priority = 1,
        )
        assertTrue(platform.testProviderConnection(localKeyless).reachable)
        platform.savePrefs(AiPlatformPrefs(activeProviderId = localKeyless.id, enableFallbackChain = false, enableStructuredToolCalling = true, providers = listOf(localKeyless)))

        val resp = platform.chat(
            systemPrompt = "You are LIFEOS.",
            history = emptyList(),
            userPrompt = "Create Launch Personal OS goal",
            privacy = IntelligencePrivacyConfig(),
        )
        assertNull(resp.error)
        assertEquals("CONFIRMATION_REQUIRED", resp.toolTraces.first().status)
        assertTrue(repo.store.list<Goal>("goals").none { it.title == "Launch Personal OS" })
        assertTrue(repo.store.list<AiProposal>("ai_proposals").any { it.actionType == "CREATE_GOAL" && it.status == "PENDING" && it.title == "Launch Personal OS" })

        // 3. supportsToolCalling = false suppresses tool block injection & tool execution
        val noToolsProv = localKeyless.copy(
            capabilities = AiModelCapabilities(supportsToolCalling = false),
        )
        platform.savePrefs(AiPlatformPrefs(activeProviderId = noToolsProv.id, enableFallbackChain = false, enableStructuredToolCalling = true, providers = listOf(noToolsProv)))
        val respNoTools = platform.chat("System", emptyList(), "Hello", IntelligencePrivacyConfig())
        assertFalse(lastRequestBody.contains("UNIVERSAL_TOOLS_CATALOG"))
        assertTrue(respNoTools.toolTraces.isEmpty())

        // 4. Error redaction hides secret API keys from persisted AI usage logs
        val leakProv = localKeyless.copy(id = "leak_prov", baseUrl = "http://127.0.0.1:$port/leak")
        platform.savePrefs(AiPlatformPrefs(activeProviderId = leakProv.id, enableFallbackChain = false, providers = listOf(leakProv)))
        platform.chat("System", emptyList(), "Trigger error", IntelligencePrivacyConfig(), apiKeyOverrides = mapOf("leak_prov" to "sk-SecretLeakedToken1234567890"))
        val logs = repo.dao.listAiUsageLogs(10)
        assertTrue(logs.any { !it.success && !it.errorMessage.contains("SecretLeakedToken") })
    }

    @Test
    fun universalToolRegistryExecutesSevenNewToolsAndValidatesDates(): Unit = runBlocking {
        val registry = UniversalToolRegistry(repo)
        assertEquals(27, registry.specs.size)

        // Date validation on dueAt
        val badDate = registry.execute(UniversalToolRequest("task.create", mapOf("title" to "Test Task", "dueAt" to "next-tuesday")))
        assertEquals("VALIDATION_FAILED", badDate.status)

        val g = Goal(id = "g_tools_1", title = "Master Kotlin", status = "active")
        repo.store.put("goals", g.id, g)
        repo.store.put("decisions", "d_1", DecisionRecord(id = "d_1", title = "Pick Architecture", status = "Decided"))

        // 1. milestone.create
        val msOut = registry.execute(UniversalToolRequest("milestone.create", mapOf("goalId" to g.id, "title" to "Finish Phase 1", "targetDate" to "2026-12-15")))
        assertEquals("SUCCEEDED", msOut.status)
        assertTrue(repo.store.list<Milestone>("milestones").any { it.title == "Finish Phase 1" && it.targetDate == "2026-12-15" })

        // 2. checkin.log
        val ckOut = registry.execute(UniversalToolRequest("checkin.log", mapOf("goalId" to g.id, "status" to "on_track", "nextAction" to "Write tests")))
        assertEquals("SUCCEEDED", ckOut.status)
        assertTrue(repo.store.list<Checkin>("checkins").any { it.goalId == g.id && it.nextAction == "Write tests" })

        // 3. focus.resume (start -> pause -> resume)
        FocusTimerManager.setDurationMinutes(app, 25)
        FocusTimerManager.startOrResume(app)
        FocusTimerManager.pause(app)
        assertTrue(FocusTimerManager.state.value.isPaused)
        val resumeOut = registry.execute(UniversalToolRequest("focus.resume"))
        assertEquals("SUCCEEDED", resumeOut.status)
        assertTrue(FocusTimerManager.state.value.isRunning)

        // 4. note.create
        val noteOut = registry.execute(UniversalToolRequest("note.create", mapOf("title" to "Architecture Notes", "content" to "Universal registry covers 23 tools.", "tags" to "arch,lifeos")))
        assertEquals("SUCCEEDED", noteOut.status)
        val noteId = noteOut.structuredData["noteId"]!!

        // 5. knowledge.link
        val linkOut = registry.execute(
            UniversalToolRequest(
                "knowledge.link",
                mapOf("fromId" to noteId, "fromType" to KnowledgeNodeType.NOTE.key, "toId" to g.id, "toType" to KnowledgeNodeType.GOAL.key, "relation" to "SUPPORTS"),
            ),
        )
        assertEquals("SUCCEEDED", linkOut.status)
        assertTrue(repo.dao.listKnowledgeEdges().any { it.fromId == noteId && it.toId == g.id })

        // 6. decision.list
        val decOut = registry.execute(UniversalToolRequest("decision.list"))
        assertEquals("SUCCEEDED", decOut.status)
        assertEquals("1", decOut.structuredData["count"])

        // 7. wellbeing.log
        val wbOut = registry.execute(UniversalToolRequest("wellbeing.log", mapOf("energy" to "5", "stress" to "2", "sleepHours" to "7.5")))
        assertEquals("SUCCEEDED", wbOut.status)
        assertTrue(repo.store.list<FeatureRecord>("wellbeing_checkins").any { it.fields["energy"] == "5" && it.fields["sleep"] == "7.5" })
    }

    @Test
    fun voiceCommandWellbeingAndFocusResumeRouteThroughTools(): Unit = runBlocking {
        val habitParsed = VoiceIntentParser.parse("Did my reading habit")
        assertEquals(VoiceActionType.CHECKIN_HABIT, habitParsed.actionType)
        assertTrue(habitParsed.title.contains("reading", ignoreCase = true))

        val wbParsed = VoiceIntentParser.parse("Log wellbeing energy 5 stress 2 sleep 8")
        assertEquals(VoiceActionType.LOG_WELLBEING, wbParsed.actionType)
        assertEquals(5, wbParsed.wellbeingEnergy)
        assertEquals(2, wbParsed.wellbeingStress)
        assertEquals(8.0, wbParsed.wellbeingSleepHours ?: 0.0, 0.01)

        val registry = UniversalToolRegistry(repo)
        val voiceUc = VoiceCommandUseCase(repo, registry)
        val wbRes = voiceUc.handleTranscript(
            transcript = "Log wellbeing energy 4 stress 3 sleep 7.5",
            settings = VoiceSettings(confirmGoalCreation = false),
            confirmed = false,
            privacy = IntelligencePrivacyConfig(),
        )
        assertTrue(wbRes is VoiceExecutionResult.Executed)
        assertTrue(repo.store.list<FeatureRecord>("wellbeing_checkins").any { it.fields["energy"] == "4" && it.fields["stress"] == "3" })

        FocusTimerManager.setDurationMinutes(app, 20)
        FocusTimerManager.startOrResume(app)
        FocusTimerManager.pause(app)
        val resResume = voiceUc.handleTranscript(
            transcript = "Resume focus",
            settings = VoiceSettings(confirmGoalCreation = false),
            confirmed = false,
            privacy = IntelligencePrivacyConfig(),
        )
        assertTrue(resResume is VoiceExecutionResult.Executed)
        assertTrue(FocusTimerManager.state.value.isRunning)
    }

    @Test
    fun multiAgentFinanceResearchHabitEmitRealToolsAndProposals(): Unit = runBlocking {
        val now = System.currentTimeMillis()
        val g = Goal(id = "g_agent", title = "Career Systems Mastery", status = "active")
        val h = Habit(id = "h_low", title = "Evening Stretch", active = true, startedAt = dateKeyFromMillis(now - 10 * 86_400_000L))
        val finNeg = FeatureRecord(
            id = "fin_1",
            createdAt = now,
            status = "expense",
            fields = mapOf("title" to "Overspend", "amount" to "1500", "date" to todayDateKey(now)),
        )
        val note = FeatureRecord(id = "n_1", createdAt = now, fields = mapOf("title" to "Systems Study", "content" to "Distributed consensus"))
        val obj = CareerObjective(id = "co_1", title = "Staff Engineer", targetRole = "Staff Engineer", requiredSkills = listOf("Architecture"))
        val pred = PredictiveEngine.evaluateAll(
            goals = listOf(g), milestones = emptyList(), tasks = emptyList(), checkins = emptyList(),
            habits = listOf(h), habitLogs = emptyList(), focusSessions = emptyList(),
            financeEntries = listOf(finNeg), wellbeingEntries = emptyList(), careerObjectives = listOf(obj),
        )
        val snapshot = AgentWorkspaceSnapshot(
            goals = listOf(g), milestones = emptyList(), tasks = emptyList(), checkins = emptyList(),
            habits = listOf(h), habitLogs = emptyList(), focusSessions = emptyList(),
            financeEntries = listOf(finNeg), wellbeingEntries = emptyList(), knowledgeNotes = listOf(note),
            careerObjectives = listOf(obj), skills = emptyList(), roadmaps = emptyList(), predictiveReport = pred,
        )

        val result = MultiAgentOrchestrator.orchestrate(
            objective = "Fix cashflow, habit streak, and research links",
            snapshot = snapshot,
            privacy = IntelligencePrivacyConfig(),
            perms = AgentPermissionConfig(allowToolProposals = true, maxToolsPerAgentRun = 4),
        )

        val finReport = result.plan.contributions.first { it.agent == AgentId.FINANCE }
        assertTrue(finReport.toolCalls.any { it.tool == AgentTool.PROPOSE_TASKS && it.authorized })
        assertTrue(result.plan.proposals.any { it.actionType == "CREATE_TASKS" && it.sourceContext.contains("Finance", ignoreCase = true) })

        val resReport = result.plan.contributions.first { it.agent == AgentId.RESEARCH }
        assertTrue(resReport.toolCalls.any { it.tool == AgentTool.LINK_KNOWLEDGE_EDGE && it.authorized })
        assertTrue(resReport.handoffNotes.isNotEmpty())

        val habReport = result.plan.contributions.first { it.agent == AgentId.HABIT }
        assertTrue(habReport.toolCalls.any { it.tool == AgentTool.READ_PREDICTIONS && it.authorized })
        assertTrue(habReport.toolCalls.any { it.tool == AgentTool.PROPOSE_HABIT && it.authorized })
        assertTrue(result.plan.proposals.any { it.actionType == "CREATE_HABIT" })
    }

    @Test
    fun automationNotifyUserDispatchesSafelyAndVaultUpdateIncrementsVersion(): Unit = runBlocking {
        val now = System.currentTimeMillis()
        val wf = AutomationWorkflowEntity(
            id = "wf_notify_1",
            name = "Notify on Task Done",
            triggerType = AutomationTriggerType.TASK_COMPLETED.name,
            conditionsJson = AutomationEvaluator.encodeConditions(emptyList()),
            actionsJson = AutomationEvaluator.encodeActions(listOf(AutomationAction(AutomationActionType.NOTIFY_USER, "Milestone Check: Task finished!"))),
            enabled = true,
            userPermitted = true,
            requireApproval = false,
            createdAt = now,
            updatedAt = now,
        )
        repo.saveAutomationWorkflow(wf)
        val uc = AutomationEngineUseCase(repo)
        val runs = uc.processTriggerEvent(
            AutomationTriggerEvent("ev_notify_1", AutomationTriggerType.TASK_COMPLETED, sourceTitle = "Ship Phase 10"),
        )
        assertEquals(1, runs.size)
        assertEquals("SUCCEEDED", runs.first().status)
        assertTrue(runs.first().resultSummary.contains("Notification", ignoreCase = true))

        // ViewModel updateVaultItem preserves id/createdAt and bumps version
        val vm = LifeosViewModel(app)
        val errCreate = vm.createVaultItem("API Token", "API Key", VaultSecret("Cloud", "dev", "secret-v1", "old note"))
        assertNull(errCreate)
        val created = vm.store.list<VaultIndexItem>("vault").first { it.title == "API Token" }
        assertEquals(1, created.version)

        val errUpdate = vm.updateVaultItem(created, "API Token Updated", "API Key", VaultSecret("Cloud", "dev", "secret-v2", "rotated"))
        assertNull(errUpdate)
        val updated = vm.store.get<VaultIndexItem>(created.id)!!
        assertEquals("API Token Updated", updated.title)
        assertEquals(2, updated.version)
        assertEquals(created.createdAt, updated.createdAt)
        assertEquals("secret-v2", vm.secureStorage.getVaultSecret(created.id)?.secret)
    }
}

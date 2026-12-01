package com.example.lifeos

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import com.example.lifeos.data.db.ConflictStrategy
import com.example.lifeos.domain.AgentPermissionConfig
import com.example.lifeos.domain.DataScope
import com.example.lifeos.domain.FeatureRecord
import com.example.lifeos.domain.LifeXFeatureFlag
import com.example.lifeos.domain.Outcome
import com.example.lifeos.domain.TaskItem
import com.example.lifeos.domain.UniversalToolRequest
import com.example.lifeos.domain.lifex.SkillTreeEngine
import com.example.lifeos.os.LifeosMissionWidgetProvider
import com.example.lifeos.os.LifeosQuickSettingsTileService
import com.example.lifeos.ui.screens.AchievementsScreen
import com.example.lifeos.ui.screens.AiMissionControlScreen
import com.example.lifeos.ui.screens.DiscoveryEngineScreen
import com.example.lifeos.ui.screens.LifeTimelineScreen
import com.example.lifeos.ui.screens.PersonalUniverseScreen
import com.example.lifeos.ui.screens.ResearchRadarScreen
import com.example.lifeos.ui.screens.SettingsScreen
import com.example.lifeos.ui.screens.SkillTreeScreen
import com.example.lifeos.ui.theme.LifeosTheme
import com.example.lifeos.ui.theme.ThemeMode
import com.example.lifeos.ui.viewmodel.LifeosViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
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
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LifeosXAcceptanceTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var app: Application
    private lateinit var vm: LifeosViewModel
    private lateinit var testScope: CoroutineScope
    private val jobs = mutableListOf<Job>()

    @Before
    fun setup() {
        app = ApplicationProvider.getApplicationContext()
        WorkManagerTestInitHelper.initializeTestWorkManager(app)
        vm = LifeosViewModel(app)
        testScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        listOf(
            vm.goals,
            vm.milestones,
            vm.tasks,
            vm.evidence,
            vm.habits,
            vm.habitLogs,
            vm.focusSessions,
            vm.financeEntries,
            vm.knowledgeNotes,
            vm.decisions,
            vm.skillsInventory,
            vm.learningRoadmaps,
            vm.careerObjectives,
            vm.agentPermissions,
            vm.universalToolExecutions,
            vm.executionOutcomes,
            vm.featureFlagsX,
            vm.rollbackCheckpoints,
            vm.skillNodeProgress,
            vm.missionClaims,
            vm.researchTopics,
            vm.researchDiscoveries,
            vm.wealthMissions,
            vm.unlockedAchievements,
        ).forEach { flow ->
            jobs += testScope.launch { flow.collect() }
        }
        runBlocking {
            vm.toggleFeatureFlag(LifeXFeatureFlag.PERSONAL_UNIVERSE, true)
            vm.toggleFeatureFlag(LifeXFeatureFlag.SKILL_TREE, true)
            vm.updateAgentPermissions(AgentPermissionConfig())
        }
    }

    @After
    fun teardown() {
        jobs.forEach { it.cancel() }
        jobs.clear()
        testScope.cancel()
        vm.secureStorage.wipeAllSecrets()
    }

    private fun waitUntilIdle(timeoutMillis: Long = 6000L, condition: () -> Boolean) {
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
    fun osCapabilitiesAppNameAndPureAndroidCompatibilityAreConfigured() {
        assertEquals("lifeos", app.getString(R.string.app_name))

        val pm = app.packageManager
        val widgetInfo = pm.getReceiverInfo(
            ComponentName(app, LifeosMissionWidgetProvider::class.java),
            PackageManager.GET_META_DATA,
        )
        assertNotNull(widgetInfo)

        val tileInfo = pm.getServiceInfo(
            ComponentName(app, LifeosQuickSettingsTileService::class.java),
            PackageManager.GET_META_DATA,
        )
        assertEquals("android.permission.BIND_QUICK_SETTINGS_TILE", tileInfo.permission)

        LifeosMissionWidgetProvider.syncSnapshot(app, 84, "Audit network topology")
        val prefs = app.getSharedPreferences(LifeosMissionWidgetProvider.WIDGET_PREFS, Context.MODE_PRIVATE)
        assertEquals(84, prefs.getInt("os_score", -1))
        assertEquals("Audit network topology", prefs.getString("top_mission", ""))

        val hasGms = runCatching {
            Class.forName("com.google.android.gms.common.GoogleApiAvailability")
            true
        }.getOrDefault(false)
        assertFalse("Pure Android / HMS compatibility requires zero Play Services dependency", hasGms)
    }

    @Test
    fun demoA_taskCompletionCascadesMilestonesGoalsEvidenceAndLifeRpgXp(): Unit = runBlocking {
        val beforeXp = vm.computeLifeRpgProfile().totalXp
        val goalId = vm.createGoal(
            title = "Ship Resilient Architecture",
            description = "End-to-end milestone cascade verification",
            category = "career",
            priority = "high",
            motivation = null,
            targetDate = "2026-12-31",
            outcome = Outcome(targetValue = 100.0, currentValue = 0.0, unit = "%"),
        )
        val milestoneId = vm.addMilestone(goalId, "Complete Core Refactor", "2026-09-01")
        val taskId = vm.addTask(
            title = "Refactor domain engine",
            priority = "high",
            estimatedMinutes = 45,
            goalId = goalId,
            milestoneId = milestoneId,
        )

        waitUntilIdle {
            vm.goals.value.any { it.id == goalId } &&
                vm.milestones.value.any { it.id == milestoneId } &&
                vm.tasks.value.any { it.id == taskId }
        }

        val createdTask = vm.tasks.value.first { it.id == taskId }
        vm.completeTask(createdTask)

        waitUntilIdle {
            vm.milestones.value.firstOrNull { it.id == milestoneId }?.completed == true &&
                (vm.goals.value.firstOrNull { it.id == goalId }?.outcome?.currentValue ?: 0.0) > 0.0
        }

        val afterProfile = vm.computeLifeRpgProfile()
        assertTrue("Life RPG XP must rise strictly from real outcome completion", afterProfile.totalXp > beforeXp)
        assertTrue(vm.evidence.value.any { it.goalId == goalId })
        assertTrue(vm.executionOutcomes.value.any { it.actualOutcome == "COMPLETED" })

        composeRule.setContent {
            LifeosTheme(mode = ThemeMode.DARK) {
                AchievementsScreen(vm = vm, onBack = {})
            }
        }
        composeRule.onNodeWithTag("life_rpg_hero_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("weekly_campaign_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("achievements_header_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("achievement_museum_card").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun demoB_skillTreeMasterySyncsInventoryRoadmapsOutcomesAndCareerWorld(): Unit = runBlocking {
        val beforeCareerScore = vm.buildPersonalUniverse().worlds
            .first { it.title.contains("Career", ignoreCase = true) }
            .luminosityScore

        composeRule.setContent {
            LifeosTheme(mode = ThemeMode.DARK) {
                SkillTreeScreen(vm = vm, onNavigate = {}, onBack = {})
            }
        }

        composeRule.onNodeWithTag("skill_tree_canvas_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("skill_open_prog_clean_arch").performScrollTo().performClick()

        // Answer all quiz questions for prog_clean_arch correctly (index 1 for both) and submit lab proof
        composeRule.onNodeWithTag("quiz_opt_q_prog_1_1").performScrollTo().performClick()
        composeRule.onNodeWithTag("quiz_opt_q_prog_2_1").performScrollTo().performClick()
        composeRule.onNodeWithTag("skill_lab_input")
            .performScrollTo()
            .performTextInput("Extracted deterministic scoring rules into pure domain package.")
        composeRule.onNodeWithTag("skill_submit_assessment_btn").performClick()

        waitUntilIdle {
            vm.skillNodeProgress.value.any { it.nodeId == "prog_clean_arch" && it.passed } &&
                vm.skillsInventory.value.any { it.name == "Kotlin & Software Architecture" } &&
                vm.learningRoadmaps.value.isNotEmpty()
        }

        val node = SkillTreeEngine.catalog.first { it.id == "prog_clean_arch" }
        val progress = vm.skillNodeProgress.value.first { it.nodeId == node.id }
        assertEquals(100, progress.quizScorePct)
        assertTrue(vm.executionOutcomes.value.any { it.sourceType == "skill_assessment" })

        val afterCareerScore = vm.buildPersonalUniverse().worlds
            .first { it.title.contains("Career", ignoreCase = true) }
            .luminosityScore
        assertTrue("Career world score must increase after passing mastery lab", afterCareerScore > beforeCareerScore)
    }

    @Test
    fun demoC_universalToolRegistryEnforcesPermissionsAndMissionControlDisplaysLiveTelemetry(): Unit = runBlocking {
        // Revoke FINANCE scope to prove authorization enforcement
        vm.updateAgentPermissions(
            AgentPermissionConfig(
                authorizedScopes = setOf(DataScope.GOALS, DataScope.TASKS, DataScope.HABITS),
            ),
        )
        waitUntilIdle { DataScope.FINANCE !in vm.agentPermissions.value.authorizedScopes }

        val allowedOutcome = vm.executeUniversalTool(
            UniversalToolRequest(
                toolId = "task.create",
                callerType = "AGENT",
                callerId = "mission_control",
                params = mapOf("title" to "Review telemetry output", "priority" to "high"),
                confirmed = true,
            ),
        )
        assertEquals("SUCCEEDED", allowedOutcome.status)

        val financeBeforeCount = vm.financeEntries.value.size
        val deniedOutcome = vm.executeUniversalTool(
            UniversalToolRequest(
                toolId = "finance.log_entry",
                callerType = "AGENT",
                callerId = "mission_control",
                params = mapOf("title" to "Unauthorized transfer", "amount" to "500"),
                confirmed = true,
            ),
        )
        assertEquals("DENIED", deniedOutcome.status)
        assertEquals("Denied financial tool must not mutate finance_entries", financeBeforeCount, vm.financeEntries.value.size)
        assertTrue(
            "Denied financial tool must not write Unauthorized transfer",
            vm.financeEntries.value.none { it.fields["title"] == "Unauthorized transfer" },
        )

        waitUntilIdle { vm.universalToolExecutions.value.size >= 2 }

        composeRule.setContent {
            LifeosTheme(mode = ThemeMode.DARK) {
                AiMissionControlScreen(vm = vm, onNavigate = {}, onBack = {})
            }
        }
        composeRule.onNodeWithTag("mc_hud_overview").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("mc_run_tool_btn").performScrollTo().performClick()
        waitUntilIdle { vm.universalToolExecutions.value.any { it.toolId == "task.list_ranked" } }

        val firstExecId = vm.universalToolExecutions.value.first().id
        composeRule.onNodeWithTag("mc_tool_exec_$firstExecId").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun demoD_personalUniverseSynthesizesAllSixWorldsFromLiveRecords(): Unit = runBlocking {
        val baseline = vm.buildPersonalUniverse()
        assertEquals(6, baseline.worlds.size)
        assertEquals(6, baseline.crossWorldEdges.size)

        vm.createGoal(
            title = "Build Emergency Runway",
            description = "Save 6 months expenses",
            category = "finance",
            priority = "high",
            motivation = null,
            targetDate = "2027-01-01",
            outcome = Outcome(targetValue = 6000.0, currentValue = 0.0, unit = "USD"),
        )
        vm.saveWealthMission("Runway Vault", "RUNWAY", 6000.0, 2400.0, 400.0)
        val topicId = vm.saveResearchTopic("Distributed Systems Consensus", "Engineering", null, "high")
        vm.addResearchDiscovery(topicId, "Raft Safety Invariant", "Leader completeness prevents stale commits")

        waitUntilIdle {
            vm.wealthMissions.value.isNotEmpty() &&
                vm.researchTopics.value.isNotEmpty() &&
                vm.researchDiscoveries.value.isNotEmpty()
        }

        val updated = vm.buildPersonalUniverse()
        assertTrue(updated.totalCosmicPower > baseline.totalCosmicPower)

        composeRule.setContent {
            LifeosTheme(mode = ThemeMode.DARK) {
                PersonalUniverseScreen(vm = vm, onNavigate = {}, onBack = {})
            }
        }
        composeRule.onNodeWithTag("universe_constellation_canvas_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("universe_canvas_box").assertIsDisplayed()
        composeRule.onNodeWithTag("universe_world_chip_wealth").performScrollTo().performClick()
        composeRule.onNodeWithTag("universe_inspector_card").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun demoE_discoveryEngineTimelineAndResearchRadarConnectRealRecords(): Unit = runBlocking {
        val gId = vm.createGoal(
            title = "Zero-Trust Cybersecurity Architecture",
            description = "Protect local keys",
            category = "career",
            priority = "high",
            motivation = null,
            targetDate = "2026-12-31",
            outcome = Outcome(targetValue = 100.0, currentValue = 0.0, unit = "%"),
        )
        vm.saveFeatureRecord(
            "knowledge_notes",
            FeatureRecord(
                id = "note_cyber_1",
                fields = mapOf(
                    "title" to "Cybersecurity Architecture Patterns",
                    "body" to "Hardware keystore protection and authenticated AES encryption keep secrets resilient.",
                ),
                status = "Captured",
            ),
        )
        val tId = vm.saveResearchTopic("Zero-Trust Cybersecurity Auditing", "Security", gId, "high")
        vm.addResearchDiscovery(tId, "Keystore Attestation", "Hardware-backed keys mitigate credential extraction")

        waitUntilIdle {
            vm.knowledgeNotes.value.any { it.id == "note_cyber_1" } &&
                vm.researchTopics.value.any { it.id == tId }
        }

        val discoveries = vm.discoverCrossRecordInsights()
        assertTrue("Discovery Engine must surface cross-record conceptual links", discoveries.isNotEmpty())
        assertTrue(discoveries.any { it.sharedConcepts.any { term -> term.contains("cybersecurity") } })

        val activeScreen = mutableStateOf("discovery")
        composeRule.setContent {
            LifeosTheme(mode = ThemeMode.DARK) {
                when (activeScreen.value) {
                    "discovery" -> DiscoveryEngineScreen(vm = vm, onNavigate = {}, onBack = {})
                    "timeline" -> LifeTimelineScreen(vm = vm, onBack = {})
                    else -> ResearchRadarScreen(vm = vm, onNavigate = {}, onBack = {})
                }
            }
        }
        val firstDisc = discoveries.first()
        composeRule.onNodeWithTag("discovery_card_${firstDisc.id}").performScrollTo().assertIsDisplayed()

        // Verify Timeline replay screen across horizons
        composeRule.runOnIdle { activeScreen.value = "timeline" }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("timeline_horizon_year").performScrollTo().performClick()
        composeRule.onNodeWithTag("timeline_horizon_day").performScrollTo().performClick()

        // Verify Research Radar interactive screen
        composeRule.runOnIdle { activeScreen.value = "radar" }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("radar_topic_card_$tId").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun demoF_portableOfflineImportAndAes256EncryptedBackupRoundTrip(): Unit = runBlocking {
        val icsSample = """
            BEGIN:VCALENDAR
            VERSION:2.0
            BEGIN:VEVENT
            SUMMARY:Deploy Firewall Audit Rules
            DTSTART:20260715T090000Z
            END:VEVENT
            END:VCALENDAR
        """.trimIndent()

        val icsResult = vm.importPortableFile(icsSample, "schedule.ics")
        assertTrue(icsResult.isSuccess)

        val mdSample = """
            # Network Defense Study Notes
            Zero-trust segmentation minimizes lateral movement across subnets.
            - [ ] Configure strict firewall egress filtering
        """.trimIndent()

        val mdResult = vm.importPortableFile(mdSample, "defense_notes.md")
        assertTrue(mdResult.isSuccess)

        waitUntilIdle {
            vm.tasks.value.any { it.title.contains("Deploy Firewall Audit Rules") } &&
                vm.tasks.value.any { it.title.contains("Configure strict firewall egress filtering") } &&
                vm.knowledgeNotes.value.any { it.fields["title"]?.contains("Network Defense") == true }
        }

        // Verify AES-256-GCM encrypted export & restore round-trip
        val encryptedRes = vm.exportEncryptedBackup("StrongPassphrase!2026")
        assertTrue(encryptedRes.isSuccess)
        val cipherPayload = encryptedRes.getOrThrow()
        assertTrue(vm.isEncryptedBackupPayload(cipherPayload))

        val (decryptedJson, report) = vm.decryptAndValidateBackup(cipherPayload, "StrongPassphrase!2026")
        assertNotNull(decryptedJson)
        assertTrue(report.valid)

        val importedTask = vm.tasks.value.first { it.title.contains("Deploy Firewall Audit Rules") }
        vm.deleteTask(importedTask.id)
        waitUntilIdle { vm.tasks.value.none { it.id == importedTask.id } }

        val importBackRes = vm.importMaybeEncryptedBackup(cipherPayload, "StrongPassphrase!2026", ConflictStrategy.OVERWRITE_LOCAL)
        assertTrue(importBackRes.isSuccess)
        assertTrue(importBackRes.getOrThrow() >= 3)
        waitUntilIdle { vm.tasks.value.any { it.id == importedTask.id } }
    }

    @Test
    fun demoG_featureFlagIsolationSafelyDegradesScreenWithoutBreakingCore(): Unit = runBlocking {
        vm.toggleFeatureFlag(LifeXFeatureFlag.PERSONAL_UNIVERSE, enabled = false)
        waitUntilIdle { !vm.featureFlagsX.value.isEnabled(LifeXFeatureFlag.PERSONAL_UNIVERSE) }

        composeRule.setContent {
            LifeosTheme(mode = ThemeMode.DARK) {
                PersonalUniverseScreen(vm = vm, onNavigate = {}, onBack = {})
            }
        }
        composeRule.onNodeWithTag("feature_disabled_card_personal_universe").assertIsDisplayed()

        // Core Task + Goal CRUD remains 100% functional while LIFEOS X module is disabled
        val gId = vm.createGoal("Core Operational Resilience", "", "personal", "high", null, null, null)
        val tId = vm.addTask("Verify core persistence during flag isolation", goalId = gId)
        waitUntilIdle { vm.goals.value.any { it.id == gId } && vm.tasks.value.any { it.id == tId } }
        val coreTask: TaskItem = vm.tasks.value.first { it.id == tId }
        vm.completeTask(coreTask)
        waitUntilIdle { vm.tasks.value.first { it.id == tId }.status == "completed" }
    }

    @Test
    fun demoH_rollbackCheckpointAndInvalidImportResilienceWorkCleanly(): Unit = runBlocking {
        val initialFlags = vm.featureFlagsX.value
        assertTrue(initialFlags.isEnabled(LifeXFeatureFlag.SKILL_TREE))

        vm.toggleFeatureFlag(LifeXFeatureFlag.SKILL_TREE, enabled = false)
        waitUntilIdle { !vm.featureFlagsX.value.isEnabled(LifeXFeatureFlag.SKILL_TREE) }

        val restored = vm.restoreLatestRollbackCheckpoint()
        assertNotNull(restored)
        waitUntilIdle { vm.featureFlagsX.value.isEnabled(LifeXFeatureFlag.SKILL_TREE) }

        // Malformed import payloads fail safely without corrupting Room
        val existingTaskCount = vm.tasks.value.size
        val badIcs = vm.importPortableFile("NOT A VALID CALENDAR", "broken.ics")
        assertTrue(badIcs.isFailure)
        val badJson = vm.importPortableFile("{ invalid json !!!", "broken.json")
        assertTrue(badJson.isFailure)
        assertEquals(existingTaskCount, vm.tasks.value.size)

        // Verify SettingsScreen renders Portable Import & Feature Flag Governance UI
        composeRule.setContent {
            LifeosTheme(mode = ThemeMode.DARK) {
                SettingsScreen(vm = vm, onNavigate = {}, onBack = {})
            }
        }
        composeRule.onNodeWithTag("settings_portable_import_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_feature_flags_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_rollback_btn").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("flag_switch_personal_universe").performScrollTo().assertIsDisplayed()
    }
}

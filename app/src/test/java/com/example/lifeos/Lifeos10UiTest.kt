package com.example.lifeos

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import com.example.lifeos.data.db.ConflictStrategy
import com.example.lifeos.domain.Goal
import com.example.lifeos.ui.screens.AutomationStudioScreen
import com.example.lifeos.ui.screens.CoachScreen
import com.example.lifeos.ui.screens.CommandCenterScreen
import com.example.lifeos.ui.screens.DecisionLabScreen
import com.example.lifeos.ui.screens.SettingsScreen
import com.example.lifeos.ui.theme.LifeosTheme
import com.example.lifeos.ui.theme.ThemeMode
import com.example.lifeos.ui.viewmodel.LifeosViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Lifeos10UiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var app: Application
    private lateinit var vm: LifeosViewModel

    @Before
    fun setup() {
        app = ApplicationProvider.getApplicationContext()
        WorkManagerTestInitHelper.initializeTestWorkManager(app)
        vm = LifeosViewModel(app)
    }

    private fun waitUntilIdle(timeoutMillis: Long = 5000L, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMillis
        while (!condition()) {
            if (System.currentTimeMillis() > deadline) {
                throw AssertionError("Condition still not satisfied after $timeoutMillis ms")
            }
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            composeRule.waitForIdle()
            Thread.sleep(20L)
        }
    }

    @Test
    fun commandCenterCustomizationAndKillSwitchPersist() {
        composeRule.setContent {
            LifeosTheme(mode = ThemeMode.DARK) {
                CommandCenterScreen(vm = vm, onNavigate = {}, onBack = {})
            }
        }

        // Open customize panel & hide WEEKLY_TREND
        composeRule.onNodeWithTag("cc_customize_btn").performClick()
        composeRule.onNodeWithTag("cc_customize_panel").assertIsDisplayed()
        composeRule.onNodeWithTag("cc_vis_WEEKLY_TREND").performScrollTo().performClick()

        waitUntilIdle {
            com.example.lifeos.domain.CommandCenterWidgetId.WEEKLY_TREND in vm.commandCenterLayout.value.hiddenWidgets
        }

        // Toggle Emergency Kill Switch directly from Automation Guard widget
        composeRule.onNodeWithTag("cc_kill_switch_btn").performScrollTo().performClick()
        waitUntilIdle { vm.automationEmergencyDisabled.value }
        assertTrue(vm.automationEmergencyDisabled.value)
    }

    @Test
    fun automationStudio10DisplaysVersionDryRunDialogAndEmergencySwitch() {
        composeRule.setContent {
            LifeosTheme(mode = ThemeMode.DARK) {
                AutomationStudioScreen(vm = vm, onBack = {})
            }
        }

        waitUntilIdle { vm.automationWorkflows.value.isNotEmpty() }
        val firstWfId = vm.automationWorkflows.value.first().id

        composeRule.onNodeWithTag("auto_emergency_switch").performScrollTo().performClick()
        waitUntilIdle { vm.automationEmergencyDisabled.value }

        composeRule.onNodeWithTag("auto_wf_$firstWfId").performScrollTo()
        composeRule.onNodeWithTag("auto_dryrun_$firstWfId").performScrollTo().performClick()
        waitUntilIdle {
            composeRule.onAllNodesWithTag("auto_dryrun_dialog").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("auto_dryrun_dialog").assertIsDisplayed()
    }

    @Test
    fun coachScreenProviderHubAndMemoryConsolePersistMemory() {
        composeRule.setContent {
            LifeosTheme(mode = ThemeMode.DARK) {
                CoachScreen(vm = vm, onNavigate = {})
            }
        }

        composeRule.onNodeWithTag("coach_provider_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("coach_provider_openai_custom").performScrollTo().performClick()
        waitUntilIdle {
            vm.aiPlatformPrefs.value.activeProviderId == "openai_custom"
        }

        composeRule.onNodeWithTag("coach_memory_btn").performScrollTo().performClick()
        composeRule.onNodeWithTag("coach_memory_console").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("coach_memory_input").performScrollTo().performTextInput("Prefer quiet mornings before 10am")
        composeRule.onNodeWithTag("coach_memory_save_btn").performScrollTo().performClick()

        waitUntilIdle {
            vm.aiMemories.value.any { it.content.contains("quiet mornings") }
        }
        assertTrue(vm.aiMemories.value.any { it.content.contains("quiet mornings") })
    }

    @Test
    fun decisionLabWeightStepperAdjustsCriterionWeight() {
        composeRule.setContent {
            LifeosTheme(mode = ThemeMode.DARK) {
                DecisionLabScreen(vm = vm, onNavigate = {}, onBack = {})
            }
        }

        composeRule.onNodeWithTag("decision_toggle_editor").performClick()
        composeRule.onNodeWithTag("dec_new_crit_plus").performScrollTo().performClick()
        composeRule.onNodeWithTag("dec_new_crit_plus").performClick()
        composeRule.onNodeWithTag("dec_new_crit_minus").performClick()
        composeRule.onNodeWithTag("dec_new_crit_input").performScrollTo().performTextInput("Team Velocity")
        composeRule.onNodeWithTag("dec_add_crit_btn").performScrollTo().performClick()
        composeRule.onNodeWithText("Team Velocity (wt 6/10)").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun settingsScreenSyncConflictStrategyEncryptedDialogAndSecureWipeWork() {
        runBlocking {
            vm.repo.store.put("goals", "g_before_wipe", Goal(id = "g_before_wipe", title = "Goal Before Wipe"))
        }

        composeRule.setContent {
            LifeosTheme(mode = ThemeMode.DARK) {
                SettingsScreen(vm = vm, onNavigate = {}, onBack = {})
            }
        }

        // Two-way auto-merge row and Sync & Merge Now button are displayed without Keep Local / Overwrite Local buttons
        composeRule.onNodeWithTag("settings_sync_strategy_row").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_sync_now_btn").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_sync_strategy_keep_local").assertDoesNotExist()
        composeRule.onNodeWithTag("settings_sync_strategy_overwrite_local").assertDoesNotExist()

        // Encrypted Export passphrase prompt opens
        composeRule.onNodeWithTag("settings_export_encrypted_btn").performScrollTo().performClick()
        composeRule.onNodeWithTag("backup_encrypt_passphrase_input").assertIsDisplayed()
        composeRule.onNodeWithText("Cancel").performClick()

        // Secure Data Wipe confirmation gate
        composeRule.onNodeWithTag("settings_wipe_all_btn").performScrollTo().performClick()
        composeRule.onNodeWithTag("settings_wipe_confirm_input").performTextInput("WIPE")
        composeRule.onNodeWithTag("settings_wipe_confirm_btn").performClick()

        waitUntilIdle {
            runBlocking { vm.store.list<Goal>("goals").isEmpty() }
        }
        assertTrue(runBlocking { vm.store.list<Goal>("goals").isEmpty() })
    }
}

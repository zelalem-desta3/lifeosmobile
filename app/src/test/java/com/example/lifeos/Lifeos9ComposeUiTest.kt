package com.example.lifeos

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import com.example.lifeos.domain.Goal
import com.example.lifeos.ui.screens.DigitalTwinScreen
import com.example.lifeos.ui.screens.SystemHealthScreen
import com.example.lifeos.ui.screens.VoiceAssistantScreen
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
class Lifeos9ComposeUiTest {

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

    @Test
    fun voiceAssistantScreenRequiresConfirmationAndExecutesGoalCreation() {
        composeRule.setContent {
            LifeosTheme(mode = ThemeMode.DARK) {
                VoiceAssistantScreen(
                    vm = vm,
                    onNavigateKey = {},
                    onBack = {},
                )
            }
        }

        composeRule.onNodeWithTag("voice_command_input")
            .performScrollTo()
            .performTextInput("Create goal Launch Lifeos Nine by 2026-12-30")
        composeRule.onNodeWithTag("voice_execute_btn")
            .performScrollTo()
            .performClick()

        composeRule.waitUntil(timeoutMillis = 3000) {
            vm.voicePendingConfirmation.value != null
        }

        composeRule.onNodeWithTag("voice_confirm_card")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("voice_confirm_yes_btn")
            .performScrollTo()
            .performClick()

        composeRule.waitUntil(timeoutMillis = 3000) {
            runBlocking { vm.store.list<Goal>("goals").any { it.title.contains("Launch Lifeos Nine", ignoreCase = true) } }
        }
        val persistedGoals = runBlocking { vm.store.list<Goal>("goals") }
        assertTrue(persistedGoals.any { it.title.contains("Launch Lifeos Nine", ignoreCase = true) })
    }

    @Test
    fun digitalTwinScreenSavesScenarioWithoutMutatingRealRecords() {
        val initialGoalCount = runBlocking { vm.store.list<Goal>("goals").size }
        composeRule.setContent {
            LifeosTheme(mode = ThemeMode.DARK) {
                DigitalTwinScreen(vm = vm, onBack = {})
            }
        }

        composeRule.onNodeWithTag("twin_result_card")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("twin_save_name_input")
            .performScrollTo()
            .performTextInput("Deep Work Sprint Plan")
        composeRule.onNodeWithTag("twin_save_btn")
            .performScrollTo()
            .performClick()

        composeRule.waitUntil(timeoutMillis = 5000) {
            runBlocking { vm.repo.dao.listDigitalTwinScenarios().any { it.name == "Deep Work Sprint Plan" } }
        }
        val persistedScenarios = runBlocking { vm.repo.dao.listDigitalTwinScenarios() }
        assertTrue(persistedScenarios.any { it.name == "Deep Work Sprint Plan" })
        val afterGoalCount = runBlocking { vm.store.list<Goal>("goals").size }
        assertEquals(initialGoalCount, afterGoalCount)
    }

    @Test
    fun systemHealthScreenDisplaysLiveChecksAndSummary() {
        composeRule.setContent {
            LifeosTheme(mode = ThemeMode.DARK) {
                SystemHealthScreen(vm = vm, onBack = {})
            }
        }

        composeRule.waitUntil(timeoutMillis = 3000) {
            vm.healthDashboard.value != null
        }

        composeRule.onNodeWithTag("health_summary_card").assertIsDisplayed()
        composeRule.onNodeWithTag("health_check_db_integrity").performScrollTo().assertIsDisplayed()
    }
}

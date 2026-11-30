package com.example.lifeos.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Assignment
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.outlined.Timeline
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material.icons.outlined.Wallet
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.lifeos.ui.components.Eyebrow
import com.example.lifeos.ui.components.LifeosCard
import com.example.lifeos.ui.components.LifeosScrollScreen
import com.example.lifeos.ui.components.MutedText
import com.example.lifeos.ui.components.TitleText
import com.example.lifeos.ui.navigation.Route
import com.example.lifeos.ui.theme.LocalLifeosColors

private data class MoreNavItem(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val route: Route,
    val tag: String,
)

@Composable
fun MoreScreen(onNavigate: (Route) -> Unit) {
    val autonomousNine = listOf(
        MoreNavItem("Voice Intelligence", "Speak commands, focus timer, journaling & spoken briefings", Icons.Outlined.Mic, Route.VoiceAssistant, "more_voice"),
        MoreNavItem("Multi-Agent Council", "Unified orchestration across 8 specialized intelligence agents", Icons.Outlined.Hub, Route.AgentOrchestrator, "more_agents"),
        MoreNavItem("Predictive Intelligence", "8 statistical risk & completion probability models", Icons.Outlined.TrendingUp, Route.Predictions, "more_predictions"),
        MoreNavItem("Personal Knowledge Graph", "Explore 11 record types, visual links & semantic discovery", Icons.Outlined.AccountTree, Route.KnowledgeGraph, "more_knowledge_graph"),
        MoreNavItem("Automation Studio", "Trigger-condition-action workflows with retry & loop safety", Icons.Outlined.Bolt, Route.AutomationStudio, "more_automation"),
        MoreNavItem("Personal Digital Twin", "Simulate 7 future domains safely without modifying records", Icons.Outlined.AutoFixHigh, Route.DigitalTwin, "more_digital_twin"),
        MoreNavItem("Career & Learning", "Objectives, skill gaps, roadmaps, certs, portfolio & jobs", Icons.Outlined.WorkOutline, Route.CareerLearning, "more_career_learning"),
        MoreNavItem("Device Integrations", "Calendar, Speech, TTS, Usage Stats, BT Audio & Location", Icons.Outlined.Devices, Route.DeviceIntegrations, "more_devices"),
        MoreNavItem("Achievements & XP", "Sustainable XP, levels, personal records & challenges", Icons.Outlined.EmojiEvents, Route.Achievements, "more_achievements"),
        MoreNavItem("System Health & Diagnostics", "11 health checks, crash monitor, recovery & redacted export", Icons.Outlined.HealthAndSafety, Route.SystemHealth, "more_system_health"),
    )

    val coreTools = listOf(
        MoreNavItem("Command Center", "Unified Personal Operating Dashboard & alerts", Icons.Outlined.Explore, Route.CommandCenter, "more_command_center"),
        MoreNavItem("Global Search & Second Brain", "Semantic search, tags, summaries & 1-tap actions", Icons.Outlined.Search, Route.SecondBrainSearch, "more_global_search"),
        MoreNavItem("Notification & Sound Center", "7 categories, volume, quiet hours & OS channels", Icons.Outlined.NotificationsActive, Route.NotificationCenter, "more_notif_center"),
        MoreNavItem("Habits", "Custom recurrence, recovery, dependencies & diagnostics", Icons.Outlined.Repeat, Route.Habits, "more_habits"),
        MoreNavItem("Calendar Agenda", "Offline day timeline & upcoming events", Icons.Outlined.CalendarMonth, Route.Calendar, "more_calendar"),
        MoreNavItem("Decision Lab", "Offline weighted decision matrix & bias check", Icons.Outlined.Analytics, Route.Decisions, "more_decisions"),
        MoreNavItem("Insights", "Daily to Yearly analytics, Operating Score & burn-up", Icons.Outlined.Insights, Route.Insights, "more_insights"),
        MoreNavItem("Questionnaires", "22 structured templates + AI diagnosis", Icons.Outlined.Assignment, Route.QuestionnairesList, "more_questionnaires"),
        MoreNavItem("Book Library", "The Inner Edge & 7 curated summaries", Icons.Outlined.MenuBook, Route.LibraryList, "more_library"),
        MoreNavItem("Wisdom Toolkit", "10 Advisors, Fear Setting, Models & 25 Biases", Icons.Outlined.Psychology, Route.Wisdom, "more_wisdom"),
        MoreNavItem("34 Workspaces", "Scholarships, jobs, debts, travel & more", Icons.Outlined.FolderCopy, Route.WorkspacesList, "more_workspaces"),
    )

    val modules = listOf(
        MoreNavItem("AI Strategy Studio", "Turn ambition into executable strategy", Icons.Outlined.AutoAwesome, Route.FeatureModule("strategist"), "more_strategist"),
        MoreNavItem("Finance Intelligence", "Cash flow totals, category charts & budgets", Icons.Outlined.Wallet, Route.FeatureModule("finance"), "more_finance"),
        MoreNavItem("Second Brain Notes", "Capture, tag and apply ideas", Icons.Outlined.LibraryBooks, Route.FeatureModule("knowledge"), "more_knowledge"),
        MoreNavItem("Skill Development", "Deliberate practice & proficiency", Icons.Outlined.School, Route.FeatureModule("skills"), "more_skills"),
        MoreNavItem("Project Execution", "Deliverables, subtasks & blockers", Icons.Outlined.Layers, Route.FeatureModule("projects"), "more_projects"),
        MoreNavItem("Time & Focus", "Custom presets (up to 24h), recovery & stats", Icons.Outlined.Timer, Route.FocusTimer, "more_focus"),
        MoreNavItem("Life Balance", "Energy, stress & sleep averages + burnout watch", Icons.Outlined.Spa, Route.FeatureModule("wellbeing"), "more_wellbeing"),
        MoreNavItem("Future Simulator", "Compound projections 1–50 years", Icons.Outlined.Timeline, Route.FutureSimulator, "more_simulator"),
        MoreNavItem("Secure Vault", "Biometric encrypted secrets store", Icons.Outlined.Lock, Route.Vault, "more_vault"),
    )

    val cloud = listOf(
        MoreNavItem("Account & Sync", "Sign in & background sync with LIFEOS server", Icons.Outlined.AccountCircle, Route.Account, "more_account"),
        MoreNavItem("Cloud Goals", "Server-synced goal portfolio", Icons.Outlined.CloudSync, Route.CloudGoals, "more_cloud_goals"),
        MoreNavItem("Cloud AI Coach", "Server-assisted contextual coach", Icons.Outlined.AutoAwesome, Route.CloudCoach, "more_cloud_coach"),
        MoreNavItem("Cloud Planner", "Schedule & reschedule cloud tasks", Icons.Outlined.CalendarMonth, Route.ServerPlanner, "more_server_planner"),
        MoreNavItem("Outcome Analytics", "Server analytics summary", Icons.Outlined.Insights, Route.Analytics, "more_analytics"),
        MoreNavItem("Server Questionnaires", "Server-backed questionnaire submissions", Icons.Outlined.Assignment, Route.ServerQuestionnaires, "more_server_q"),
    )

    LifeosScrollScreen {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TitleText("More")
            androidx.compose.material3.IconButton(
                onClick = { onNavigate(Route.Settings) },
                modifier = Modifier.testTag("more_settings_icon"),
            ) {
                Icon(Icons.Outlined.Settings, contentDescription = "Settings", tint = LocalLifeosColors.current.accent)
            }
        }

        Eyebrow("Autonomous Intelligence (9.0)")
        autonomousNine.forEach { item -> MoreRowCard(item, onNavigate) }

        Spacer(Modifier.height(4.dp))
        Eyebrow("Core systems")
        coreTools.forEach { item -> MoreRowCard(item, onNavigate) }

        Spacer(Modifier.height(4.dp))
        Eyebrow("LifeOS Modules")
        modules.forEach { item -> MoreRowCard(item, onNavigate) }

        Spacer(Modifier.height(4.dp))
        Eyebrow("Optional Self-Hosted Server")
        cloud.forEach { item -> MoreRowCard(item, onNavigate) }

        Spacer(Modifier.height(4.dp))
        Eyebrow("System")
        MoreRowCard(
            MoreNavItem("Settings", "Themes, AI privacy, celebrations, backups & integrity", Icons.Outlined.Settings, Route.Settings, "more_settings_card"),
            onNavigate,
        )
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun MoreRowCard(item: MoreNavItem, onNavigate: (Route) -> Unit) {
    val c = LocalLifeosColors.current
    LifeosCard(
        onClick = { onNavigate(item.route) },
        modifier = Modifier.testTag(item.tag),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(item.icon, contentDescription = item.title, tint = c.accent, modifier = Modifier.size(22.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = item.title, style = MaterialTheme.typography.titleMedium, color = c.text)
                MutedText(item.subtitle)
            }
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = c.muted)
        }
    }
}

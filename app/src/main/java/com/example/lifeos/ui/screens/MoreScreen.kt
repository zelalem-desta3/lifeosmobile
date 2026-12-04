package com.example.lifeos.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.Timeline
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material.icons.outlined.Wallet
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.outlined.RocketLaunch
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.lifeos.domain.FeatureFlagsConfig
import com.example.lifeos.domain.LifeXFeatureFlag
import com.example.lifeos.ui.components.EmptyState
import com.example.lifeos.ui.components.FilterChipPill
import com.example.lifeos.ui.components.LifeosCard
import com.example.lifeos.ui.components.LifeosScrollScreen
import com.example.lifeos.ui.components.LifeosSearchBar
import com.example.lifeos.ui.components.ModuleIconBadge
import com.example.lifeos.ui.components.MutedText
import com.example.lifeos.ui.components.SectionHeader
import com.example.lifeos.ui.components.StatusPill
import com.example.lifeos.ui.components.TitleText
import com.example.lifeos.ui.navigation.Route
import com.example.lifeos.ui.theme.LocalLifeosColors
import com.example.lifeos.ui.viewmodel.LifeosViewModel

private enum class MoreCategory(val label: String, val tag: String) {
    ALL("All", "more_cat_all"),
    LIFEX("LIFEOS X", "more_cat_lifex"),
    AI("Intelligence", "more_cat_ai"),
    CORE("Core OS", "more_cat_core"),
    MODULES("Modules", "more_cat_modules"),
    CLOUD("Cloud", "more_cat_cloud"),
}

private data class MoreNavItem(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val route: Route,
    val tag: String,
    val category: MoreCategory,
    val featureFlag: LifeXFeatureFlag? = null,
    val tintColor: @Composable () -> Color,
)

@Composable
fun MoreScreen(
    onNavigate: (Route) -> Unit,
    vm: LifeosViewModel? = null,
) {
    val c = LocalLifeosColors.current
    val flagsState = vm?.featureFlagsX?.collectAsStateWithLifecycle()?.value ?: FeatureFlagsConfig()
    var query by remember { mutableStateOf("") }
    var selectedCat by remember { mutableStateOf(MoreCategory.ALL) }

    val allItems = remember {
        listOf(
            // LIFEOS X Experience & Engagement
            MoreNavItem("Personal Universe", "Interactive 6-world cosmic map & causal life links", Icons.Outlined.Public, Route.PersonalUniverse, "more_universe", MoreCategory.LIFEX, LifeXFeatureFlag.PERSONAL_UNIVERSE) { Color(0xFF38BDF8) },
            MoreNavItem("AI Mission Control", "Live JARVIS-style agent HUD, tool telemetry & approvals", Icons.Outlined.RocketLaunch, Route.AiMissionControl, "more_mission_control", MoreCategory.LIFEX, LifeXFeatureFlag.AI_MISSION_CONTROL) { Color(0xFF3EE6A0) },
            MoreNavItem("Skill Tree & Mastery Lab", "Interactive lessons, hands-on labs & graded mastery quizzes", Icons.Outlined.School, Route.SkillTree, "more_skill_tree", MoreCategory.LIFEX, LifeXFeatureFlag.SKILL_TREE) { Color(0xFF5EEAD4) },
            MoreNavItem("Life RPG, Missions & Museum", "Levels, domain orbs, daily missions & curated honors", Icons.Outlined.EmojiEvents, Route.Achievements, "more_life_rpg", MoreCategory.LIFEX, LifeXFeatureFlag.LIFE_RPG) { Color(0xFFA78BFA) },
            MoreNavItem("Discovery Engine", "Hidden thematic links across notes, goals & books", Icons.Outlined.AutoAwesome, Route.DiscoveryEngine, "more_discovery", MoreCategory.LIFEX, LifeXFeatureFlag.DISCOVERY_ENGINE) { c.accent },
            MoreNavItem("Life Timeline & Replay", "Replay completed goals, skills, tasks & finance by horizon", Icons.Outlined.Timeline, Route.LifeTimeline, "more_timeline", MoreCategory.LIFEX, LifeXFeatureFlag.LIFE_TIMELINE) { c.info },
            MoreNavItem("Personal Research Radar", "Track research subjects, findings & project digests", Icons.Outlined.Radar, Route.ResearchRadar, "more_research_radar", MoreCategory.LIFEX, LifeXFeatureFlag.RESEARCH_RADAR) { c.warn },

            // Intelligence / 9.0
            MoreNavItem("Voice Intelligence", "Speak commands, focus timer, journaling & spoken briefings", Icons.Outlined.Mic, Route.VoiceAssistant, "more_voice", MoreCategory.AI) { c.accent },
            MoreNavItem("Multi-Agent Council", "Unified orchestration across 24 specialized intelligence agents", Icons.Outlined.Hub, Route.AgentOrchestrator, "more_agents", MoreCategory.AI) { c.info },
            MoreNavItem("Predictive Intelligence", "8 statistical risk & completion probability models", Icons.Outlined.TrendingUp, Route.Predictions, "more_predictions", MoreCategory.AI) { c.warn },
            MoreNavItem("Personal Knowledge Graph", "Explore 11 record types, visual links & semantic discovery", Icons.Outlined.AccountTree, Route.KnowledgeGraph, "more_knowledge_graph", MoreCategory.AI) { c.accent },
            MoreNavItem("Automation Studio", "Trigger-condition-action workflows, marketplace & safety", Icons.Outlined.Bolt, Route.AutomationStudio, "more_automation", MoreCategory.AI) { c.warn },
            MoreNavItem("Personal Digital Twin", "Simulate 7 future domains & 4-resource tradeoffs safely", Icons.Outlined.AutoFixHigh, Route.DigitalTwin, "more_digital_twin", MoreCategory.AI) { c.info },
            MoreNavItem("Life Experiments Lab", "Hypothesis testing, daily measurements & outcome charts", Icons.Outlined.Science, Route.ExperimentsLab, "more_experiments_lab", MoreCategory.AI) { c.accent },
            MoreNavItem("Opportunity Intelligence", "Verified live grants/jobs, fit scoring & application funnel", Icons.Outlined.WorkOutline, Route.OpportunityHub, "more_opportunity_hub", MoreCategory.AI) { c.warn },
            MoreNavItem("Career & Learning", "Objectives, skill gaps, roadmaps, certs, portfolio & jobs", Icons.Outlined.WorkOutline, Route.CareerLearning, "more_career_learning", MoreCategory.AI) { c.accent },
            MoreNavItem("Device Integrations", "OS Widget, Quick Settings Tile, Speech, TTS & Location", Icons.Outlined.Devices, Route.DeviceIntegrations, "more_devices", MoreCategory.AI) { c.info },
            MoreNavItem("Achievements & XP", "Sustainable XP, levels, personal records & challenges", Icons.Outlined.EmojiEvents, Route.Achievements, "more_achievements", MoreCategory.AI) { c.warn },
            MoreNavItem("System Health & Diagnostics", "11 health checks, crash monitor, recovery & redacted export", Icons.Outlined.HealthAndSafety, Route.SystemHealth, "more_system_health", MoreCategory.AI) { c.accent },

            // Core OS
            MoreNavItem("Command Center", "Unified Personal Operating Dashboard & alerts", Icons.Outlined.Explore, Route.CommandCenter, "more_command_center", MoreCategory.CORE) { c.accent },
            MoreNavItem("Developer & IT Ops Center", "GitHub repos, API lab, IPv4/IPv6 VLANs, hosts, SecOps & deploys", Icons.Outlined.Terminal, Route.DevOpsCenter, "more_devops_center", MoreCategory.CORE) { c.info },
            MoreNavItem("Document Intelligence Studio", "Upload PDF/DOCX/XLSX/PPTX, diff versions & Writing Studio", Icons.Outlined.Description, Route.DocumentStudio, "more_document_studio", MoreCategory.CORE) { c.accent },
            MoreNavItem("Connected Accounts & Email", "Gmail, Outlook, Calendar OAuth PKCE & AI Inbox Triage", Icons.Outlined.CloudSync, Route.IntegrationsCenter, "more_integrations_center", MoreCategory.CORE) { c.accent },
            MoreNavItem("Global Search & Second Brain", "Semantic search, tags, summaries & 1-tap actions", Icons.Outlined.Search, Route.SecondBrainSearch, "more_global_search", MoreCategory.CORE) { c.info },
            MoreNavItem("Notification & Sound Center", "7 categories, volume, quiet hours & OS channels", Icons.Outlined.NotificationsActive, Route.NotificationCenter, "more_notif_center", MoreCategory.CORE) { c.warn },
            MoreNavItem("Habits", "Custom recurrence, recovery, dependencies & diagnostics", Icons.Outlined.Repeat, Route.Habits, "more_habits", MoreCategory.CORE) { c.accent },
            MoreNavItem("Calendar Agenda", "Multi-timezone agenda, time blocks & external sync", Icons.Outlined.CalendarMonth, Route.Calendar, "more_calendar", MoreCategory.CORE) { c.info },
            MoreNavItem("Meeting Intelligence", "Agenda, prep checklists, consented transcripts & action extraction", Icons.Outlined.Assignment, Route.MeetingIntelligence, "more_meeting_intelligence", MoreCategory.CORE) { c.accent },
            MoreNavItem("Decision Lab", "Offline weighted decision matrix & bias check", Icons.Outlined.Analytics, Route.Decisions, "more_decisions", MoreCategory.CORE) { c.warn },
            MoreNavItem("Insights", "Daily to Yearly analytics, Operating Score & burn-up", Icons.Outlined.Insights, Route.Insights, "more_insights", MoreCategory.CORE) { c.accent },
            MoreNavItem("Questionnaires", "22 structured templates + AI diagnosis", Icons.Outlined.Assignment, Route.QuestionnairesList, "more_questionnaires", MoreCategory.CORE) { c.info },
            MoreNavItem("Book Library", "22 curated categories, online discovery & SM-2 flashcards", Icons.Outlined.MenuBook, Route.LibraryList, "more_library", MoreCategory.CORE) { c.warn },
            MoreNavItem("Wisdom Toolkit", "10 Advisors, Fear Setting, Models & 25 Biases", Icons.Outlined.Psychology, Route.Wisdom, "more_wisdom", MoreCategory.CORE) { c.accent },
            MoreNavItem("34 Workspaces", "Scholarships, jobs, debts, travel & more", Icons.Outlined.FolderCopy, Route.WorkspacesList, "more_workspaces", MoreCategory.CORE) { c.info },

            // LifeOS Modules
            MoreNavItem("AI Strategy Studio", "Turn ambition into executable strategy", Icons.Outlined.AutoAwesome, Route.FeatureModule("strategist"), "more_strategist", MoreCategory.MODULES) { c.accent },
            MoreNavItem("Finance Intelligence", "Cash flow totals, category charts & budgets", Icons.Outlined.Wallet, Route.FeatureModule("finance"), "more_finance", MoreCategory.MODULES) { c.accent },
            MoreNavItem("Second Brain Notes", "Capture, tag and apply ideas", Icons.Outlined.LibraryBooks, Route.FeatureModule("knowledge"), "more_knowledge", MoreCategory.MODULES) { c.info },
            MoreNavItem("Skill Development", "Deliberate practice & proficiency", Icons.Outlined.School, Route.FeatureModule("skills"), "more_skills", MoreCategory.MODULES) { c.warn },
            MoreNavItem("Project Execution", "Deliverables, subtasks & blockers", Icons.Outlined.Layers, Route.FeatureModule("projects"), "more_projects", MoreCategory.MODULES) { c.info },
            MoreNavItem("Time & Focus", "Custom presets (up to 24h), recovery & stats", Icons.Outlined.Timer, Route.FocusTimer, "more_focus", MoreCategory.MODULES) { c.accent },
            MoreNavItem("Life Balance", "Energy, stress & sleep averages + burnout watch", Icons.Outlined.Spa, Route.FeatureModule("wellbeing"), "more_wellbeing", MoreCategory.MODULES) { c.accent },
            MoreNavItem("Future Simulator", "Compound projections 1–50 years", Icons.Outlined.Timeline, Route.FutureSimulator, "more_simulator", MoreCategory.MODULES) { c.info },
            MoreNavItem("Secure Vault", "Biometric encrypted secrets store", Icons.Outlined.Lock, Route.Vault, "more_vault", MoreCategory.MODULES) { c.warn },

            // Optional Cloud
            MoreNavItem("Account & Sync", "Sign in & background sync with LIFEOS server", Icons.Outlined.AccountCircle, Route.Account, "more_account", MoreCategory.CLOUD) { c.info },
            MoreNavItem("Cloud Goals", "Server-synced goal portfolio", Icons.Outlined.CloudSync, Route.CloudGoals, "more_cloud_goals", MoreCategory.CLOUD) { c.info },
            MoreNavItem("Cloud AI Coach", "Server-assisted contextual coach", Icons.Outlined.AutoAwesome, Route.CloudCoach, "more_cloud_coach", MoreCategory.CLOUD) { c.accent },
            MoreNavItem("Cloud Planner", "Schedule & reschedule cloud tasks", Icons.Outlined.CalendarMonth, Route.ServerPlanner, "more_server_planner", MoreCategory.CLOUD) { c.info },
            MoreNavItem("Outcome Analytics", "Server analytics summary", Icons.Outlined.Insights, Route.Analytics, "more_analytics", MoreCategory.CLOUD) { c.accent },
            MoreNavItem("Server Questionnaires", "Server-backed questionnaire submissions", Icons.Outlined.Assignment, Route.ServerQuestionnaires, "more_server_q", MoreCategory.CLOUD) { c.info },
        )
    }

    val settingsItem = remember {
        MoreNavItem(
            title = "Settings",
            subtitle = "Themes, accent colors, reduced motion, AI privacy & backups",
            icon = Icons.Outlined.Settings,
            route = Route.Settings,
            tag = "more_settings_card",
            category = MoreCategory.CORE,
            tintColor = { c.accent },
        )
    }

    val q = query.trim().lowercase()
    val filtered = remember(allItems, q, selectedCat) {
        allItems.filter { item ->
            val catMatch = selectedCat == MoreCategory.ALL || item.category == selectedCat
            val textMatch = q.isEmpty() ||
                item.title.lowercase().contains(q) ||
                item.subtitle.lowercase().contains(q)
            catMatch && textMatch
        }
    }

    LifeosScrollScreen(maxContentWidth = 840.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                TitleText("More")
                MutedText("${allItems.size + 1} LIFEOS modules & tools")
            }
            IconButton(
                onClick = { onNavigate(Route.Settings) },
                modifier = Modifier.size(48.dp).testTag("more_settings_icon"),
            ) {
                Icon(Icons.Outlined.Settings, contentDescription = "Settings", tint = c.accent)
            }
        }

        LifeosSearchBar(
            query = query,
            onQueryChange = { query = it },
            placeholder = "Filter modules, tools, or workflows…",
            testTag = "more_search_input",
        )

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MoreCategory.entries.forEach { cat ->
                FilterChipPill(
                    label = cat.label,
                    selected = selectedCat == cat,
                    onClick = { selectedCat = cat },
                    testTag = cat.tag,
                )
            }
        }

        if (filtered.isEmpty() && (q.isNotEmpty() && !"settings themes accent".contains(q))) {
            EmptyState(
                title = "No matching modules",
                hint = "Clear your search filter or switch to All categories.",
                actionLabel = "Reset filter",
                onAction = {
                    query = ""
                    selectedCat = MoreCategory.ALL
                },
            )
        } else {
            val sections = listOf(
                MoreCategory.LIFEX to "LIFEOS X Experience & Mastery",
                MoreCategory.AI to "Autonomous Intelligence",
                MoreCategory.CORE to "Core Operating Systems",
                MoreCategory.MODULES to "LifeOS Modules",
                MoreCategory.CLOUD to "Optional Self-Hosted Server",
            )
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val twoCol = maxWidth >= 600.dp
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    sections.forEach { (cat, heading) ->
                        val items = filtered.filter { it.category == cat }
                        if (items.isNotEmpty()) {
                            SectionHeader(
                                title = heading,
                                subtitle = "${items.size} tool${if (items.size == 1) "" else "s"}",
                            )
                            if (twoCol) {
                                items.chunked(2).forEach { pair ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        pair.forEach { item ->
                                            val disabled = item.featureFlag?.let { !flagsState.isEnabled(it) } == true
                                            MoreRowCard(item, disabled, onNavigate, modifier = Modifier.weight(1f))
                                        }
                                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                                    }
                                }
                            } else {
                                items.forEach { item ->
                                    val disabled = item.featureFlag?.let { !flagsState.isEnabled(it) } == true
                                    MoreRowCard(item, disabled, onNavigate)
                                }
                            }
                        }
                    }

                    if (selectedCat == MoreCategory.ALL || q.isEmpty() || settingsItem.title.lowercase().contains(q) || settingsItem.subtitle.lowercase().contains(q)) {
                        SectionHeader(title = "System & Preferences")
                        MoreRowCard(settingsItem, false, onNavigate)
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun MoreRowCard(
    item: MoreNavItem,
    isFlagDisabled: Boolean,
    onNavigate: (Route) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalLifeosColors.current
    val tint = item.tintColor()
    LifeosCard(
        onClick = { onNavigate(item.route) },
        contentPadding = PaddingValues(14.dp),
        modifier = modifier.testTag(item.tag),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ModuleIconBadge(
                icon = item.icon,
                tint = tint,
                containerColor = tint.copy(alpha = 0.13f),
                size = 42.dp,
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = c.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (isFlagDisabled) {
                        StatusPill("Disabled", tone = "warn")
                    } else if (item.category == MoreCategory.CLOUD) {
                        StatusPill("Server", tone = "info")
                    }
                }
                Text(
                    text = item.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = c.muted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = "Open ${item.title}",
                tint = c.muted,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

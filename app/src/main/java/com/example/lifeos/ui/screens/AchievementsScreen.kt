package com.example.lifeos.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.lifeos.domain.LifeXFeatureFlag
import com.example.lifeos.domain.lifex.SkillTreeEngine
import com.example.lifeos.ui.components.Eyebrow
import com.example.lifeos.ui.components.LifeosCard
import com.example.lifeos.ui.components.LifeosScrollScreen
import com.example.lifeos.ui.components.LifeosTopBar
import com.example.lifeos.ui.components.MetricTile
import com.example.lifeos.ui.components.ModuleIconBadge
import com.example.lifeos.ui.components.MutedText
import com.example.lifeos.ui.components.ObsidianHudCard
import com.example.lifeos.ui.components.PrimaryBtn
import com.example.lifeos.ui.components.ProgressBar
import com.example.lifeos.ui.components.SectionHeader
import com.example.lifeos.ui.components.StatusPill
import com.example.lifeos.ui.theme.LocalLifeosColors
import com.example.lifeos.ui.viewmodel.LifeosViewModel
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun AchievementsScreen(
    vm: LifeosViewModel,
    onBack: () -> Unit,
) {
    val c = LocalLifeosColors.current
    val scope = rememberCoroutineScope()
    val featureFlags by vm.featureFlagsX.collectAsStateWithLifecycle()
    val goals by vm.goals.collectAsStateWithLifecycle()
    val milestones by vm.milestones.collectAsStateWithLifecycle()
    val tasks by vm.tasks.collectAsStateWithLifecycle()
    val habits by vm.habits.collectAsStateWithLifecycle()
    val habitLogs by vm.habitLogs.collectAsStateWithLifecycle()
    val focus by vm.focusSessions.collectAsStateWithLifecycle()
    val finance by vm.financeEntries.collectAsStateWithLifecycle()
    val wealthMissions by vm.wealthMissions.collectAsStateWithLifecycle()
    val skillProgress by vm.skillNodeProgress.collectAsStateWithLifecycle()
    val missionClaims by vm.missionClaims.collectAsStateWithLifecycle()
    val wellbeing by vm.wellbeingEntries.collectAsStateWithLifecycle()
    val reflections by vm.dailyReflections.collectAsStateWithLifecycle()
    val unlocked by vm.unlockedAchievements.collectAsStateWithLifecycle()

    val dashboard = remember(goals, milestones, tasks, habits, habitLogs, focus, unlocked) {
        vm.evaluateAchievementsDashboard()
    }
    val rpgProfile = remember(
        goals, milestones, tasks, habits, habitLogs, focus, finance,
        wealthMissions, skillProgress, missionClaims, wellbeing, reflections,
    ) {
        vm.computeLifeRpgProfile()
    }
    val unlockedCount = dashboard.achievements.count { it.unlocked }
    val rec = dashboard.personalRecords
    val showRpg = featureFlags.isEnabled(LifeXFeatureFlag.LIFE_RPG)
    val showMissions = featureFlags.isEnabled(LifeXFeatureFlag.DAILY_MISSIONS)
    val showMuseum = featureFlags.isEnabled(LifeXFeatureFlag.ACHIEVEMENT_MUSEUM)

    Scaffold(
        containerColor = c.bg,
        topBar = {
            LifeosTopBar(
                title = "Life RPG & Achievements",
                subtitle = if (showRpg) "${rpgProfile.rankTitle} · LV ${rpgProfile.level} · ${rpgProfile.totalXp} XP" else "Level ${dashboard.level} · ${dashboard.totalXp} XP",
                onBack = onBack,
            )
        },
    ) { padding ->
        LifeosScrollScreen(modifier = Modifier.fillMaxSize().padding(padding), maxContentWidth = 840.dp) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile(
                    label = "Total XP",
                    value = "${if (showRpg) rpgProfile.totalXp else dashboard.totalXp}",
                    deltaText = "LV ${if (showRpg) rpgProfile.level else dashboard.level}",
                    deltaPositive = true,
                    icon = Icons.Outlined.Bolt,
                    accentColor = c.accent,
                    modifier = Modifier.weight(1f),
                )
                MetricTile(
                    label = "Best Streak",
                    value = "${rec.longestHabitStreak}d",
                    deltaText = "${rec.totalFocusMinutes}m focus",
                    icon = Icons.Outlined.LocalFireDepartment,
                    accentColor = c.warn,
                    modifier = Modifier.weight(1f),
                )
                MetricTile(
                    label = "Badges",
                    value = "$unlockedCount/${dashboard.achievements.size}",
                    icon = Icons.Outlined.WorkspacePremium,
                    accentColor = c.info,
                    modifier = Modifier.weight(1f),
                )
            }

            if (showRpg) {
                ObsidianHudCard(glowColor = Color(0xFFA78BFA), testTag = "life_rpg_hero_card") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Eyebrow("LIFE RPG · REAL OUTCOME PROGRESSION", color = Color(0xFFA78BFA))
                            Text(
                                "${rpgProfile.rankTitle} · Level ${rpgProfile.level}",
                                style = MaterialTheme.typography.titleMedium,
                                color = if (c.isDark) Color.White else c.text,
                            )
                        }
                        StatusPill("${rpgProfile.xpIntoLevel}/${rpgProfile.xpNeededForLevel} XP", "accent")
                    }
                    // Pathforge-inspired Radial Skill/Domain Orb Network
                    Box(Modifier.fillMaxWidth().height(190.dp)) {
                        Canvas(Modifier.fillMaxSize()) {
                            val cx = size.width / 2f
                            val cy = size.height / 2f
                            val orbitR = minOf(size.width, size.height) * 0.36f
                            val orbColors = listOf(
                                Color(0xFF34D399),
                                Color(0xFF38BDF8),
                                Color(0xFFA78BFA),
                                Color(0xFFF59E0B),
                                Color(0xFFEC4899),
                            )
                            drawRect(
                                brush = Brush.radialGradient(
                                    colors = listOf(Color(0xFF1A1333), Color(0xFF070912)),
                                    center = Offset(cx, cy),
                                    radius = maxOf(size.width, size.height) * 0.7f,
                                ),
                            )
                            drawCircle(Color(0xFFA78BFA).copy(alpha = 0.25f), radius = 26.dp.toPx(), center = Offset(cx, cy))
                            drawCircle(Color(0xFFA78BFA), radius = 16.dp.toPx(), center = Offset(cx, cy))
                            drawCircle(Color.White.copy(alpha = 0.75f), radius = 19.dp.toPx(), center = Offset(cx, cy), style = Stroke(width = 1.5.dp.toPx()))

                            rpgProfile.domainStats.forEachIndexed { idx, stat ->
                                val angle = (-PI / 2.0) + idx * (2.0 * PI / rpgProfile.domainStats.size.coerceAtLeast(1))
                                val ox = cx + (orbitR * cos(angle)).toFloat()
                                val oy = cy + (orbitR * sin(angle)).toFloat()
                                val col = orbColors[idx % orbColors.size]
                                drawLine(col.copy(alpha = 0.7f), start = Offset(cx, cy), end = Offset(ox, oy), strokeWidth = 2.dp.toPx())
                                drawCircle(col.copy(alpha = 0.24f), radius = 18.dp.toPx(), center = Offset(ox, oy))
                                drawCircle(col, radius = (9f + stat.fractionToNext * 5f).dp.toPx(), center = Offset(ox, oy))
                            }
                        }
                    }
                    rpgProfile.domainStats.forEach { stat ->
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${stat.label} · LV ${stat.level}", style = MaterialTheme.typography.labelMedium, color = if (c.isDark) Color(0xFFE2E8F0) else c.text)
                                Text("${stat.xp} XP", style = MaterialTheme.typography.labelMedium, color = c.accent)
                            }
                            ProgressBar(fraction = stat.fractionToNext)
                        }
                    }
                    MutedText(rpgProfile.ethicsGuardNote)
                }
            }

            if (showMissions) {
                SectionHeader("Weekly Campaign", subtitle = "+${rpgProfile.weeklyCampaign.xpBonus} XP Bonus")
                LifeosCard(accentBorder = c.info, stripeColor = c.info, testTag = "weekly_campaign_card") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(rpgProfile.weeklyCampaign.title, style = MaterialTheme.typography.titleMedium, color = c.text, modifier = Modifier.weight(1f))
                        StatusPill("${rpgProfile.weeklyCampaign.stepsDone}/${rpgProfile.weeklyCampaign.stepsTarget}", "info")
                    }
                    MutedText(rpgProfile.weeklyCampaign.description)
                    ProgressBar(fraction = rpgProfile.weeklyCampaign.fraction, color = c.info)
                }

                SectionHeader("Daily Missions", subtitle = "${rpgProfile.dailyMissions.count { it.completed }}/${rpgProfile.dailyMissions.size} ready")
                val claimedIds = remember(missionClaims) { missionClaims.map { it.missionId }.toSet() }
                rpgProfile.dailyMissions.forEach { mission ->
                    val claimed = mission.id in claimedIds
                    LifeosCard(
                        accentBorder = if (mission.completed) c.accent else c.line,
                        stripeColor = if (mission.completed) c.accent else c.info,
                        testTag = "daily_mission_${mission.id}",
                    ) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            StatusPill(mission.category, "info")
                            StatusPill(
                                label = when {
                                    claimed -> "Claimed (+${mission.xpReward} XP)"
                                    mission.completed -> "Completed (+${mission.xpReward} XP)"
                                    else -> "${mission.current}/${mission.target}"
                                },
                                tone = if (mission.completed || claimed) "accent" else "neutral",
                            )
                        }
                        Text(mission.title, style = MaterialTheme.typography.titleSmall, color = c.text)
                        MutedText(mission.adaptiveReason)
                        ProgressBar(fraction = mission.fraction)
                        if (mission.completed && !claimed) {
                            PrimaryBtn(
                                label = "Claim +${mission.xpReward} XP",
                                icon = Icons.Outlined.CheckCircle,
                                onClick = { scope.launch { vm.claimDailyMission(mission) } },
                                testTag = "dm_claim_${mission.id}",
                            )
                        }
                    }
                }
            }

            LifeosCard(
                accentBorder = c.accent,
                backgroundColor = c.focusBg,
                stripeColor = c.accent,
                elevated = true,
                testTag = "achievements_header_card",
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ModuleIconBadge(icon = Icons.Outlined.EmojiEvents)
                    Column(Modifier.weight(1f)) {
                        Eyebrow("LEVEL ${dashboard.level}")
                        Text(
                            "Next level: ${dashboard.xpInCurrentLevel} / ${dashboard.xpForNextLevel} XP",
                            style = MaterialTheme.typography.titleMedium,
                            color = c.text,
                        )
                    }
                    StatusPill("${dashboard.totalXp} XP", "accent")
                }
                ProgressBar(fraction = dashboard.xpInCurrentLevel.toFloat() / dashboard.xpForNextLevel.coerceAtLeast(1).toFloat())
                MutedText(dashboard.antiOverworkNote)
            }

            if (showMuseum) {
                val masteredLabs = remember(skillProgress) {
                    skillProgress.filter { it.passed }.mapNotNull { sp ->
                        SkillTreeEngine.catalog.firstOrNull { it.id == sp.nodeId }?.title
                    }
                }
                val completedGoalTitles = remember(goals) { goals.filter { it.status == "completed" }.map { it.title } }
                LifeosCard(accentBorder = c.warnLine, stripeColor = c.warn, testTag = "achievement_museum_card") {
                    Eyebrow("ACHIEVEMENT MUSEUM GALLERY", color = c.warn)
                    Text(
                        "${unlockedCount} Earned Badges · ${completedGoalTitles.size} Completed Goal(s) · ${masteredLabs.size} Mastered Labs",
                        style = MaterialTheme.typography.titleSmall,
                        color = c.text,
                    )
                    if (completedGoalTitles.isNotEmpty()) {
                        MutedText("Milestone Trophies: ${completedGoalTitles.take(4).joinToString(" · ")}")
                    }
                    if (masteredLabs.isNotEmpty()) {
                        MutedText("Mastery Certificates: ${masteredLabs.take(4).joinToString(" · ")}")
                    }
                    if (completedGoalTitles.isEmpty() && masteredLabs.isEmpty()) {
                        MutedText("Complete real goals or pass Skill Tree Mastery Labs to curate permanent artifacts in your museum.")
                    }
                }
            }

            LifeosCard {
                Eyebrow("PERSONAL RECORDS")
                Text("Longest Habit Streak: ${rec.longestHabitStreak} day(s)", style = MaterialTheme.typography.bodyMedium, color = c.text)
                Text("Total Deep Focus: ${rec.totalFocusMinutes} min", style = MaterialTheme.typography.bodyMedium, color = c.text)
                Text("Completed Goals: ${rec.completedGoalsCount} · Today's Score: ${rec.highestDailyScore}%", style = MaterialTheme.typography.bodyMedium, color = c.text)
                Text("Grace Recoveries: ${rec.gracefulRecoveriesCount}", style = MaterialTheme.typography.bodyMedium, color = c.text)
            }

            SectionHeader(title = "Weekly & Monthly Challenges", subtitle = "${dashboard.challenges.size} active")
            dashboard.challenges.forEach { ch ->
                LifeosCard(stripeColor = if (ch.completed) c.accent else c.info, testTag = "challenge_${ch.id}") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        StatusPill(ch.timeframe, "info")
                        StatusPill(if (ch.completed) "Completed (+${ch.xpReward} XP)" else "${ch.current}/${ch.target}", if (ch.completed) "accent" else "neutral")
                    }
                    Text(ch.title, style = MaterialTheme.typography.titleSmall, color = c.text)
                    ProgressBar(fraction = ch.fraction)
                }
            }

            SectionHeader(
                title = "Achievement Badges",
                subtitle = "$unlockedCount of ${dashboard.achievements.size} unlocked",
            )
            dashboard.achievements.forEach { ach ->
                LifeosCard(
                    accentBorder = if (ach.unlocked) c.accent else c.line,
                    stripeColor = if (ach.unlocked) c.accent else null,
                    testTag = "achievement_${ach.key}",
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        StatusPill(ach.category, "info")
                        StatusPill(if (ach.unlocked) "Unlocked (+${ach.xp} XP)" else ach.progressLabel, if (ach.unlocked) "accent" else "neutral")
                    }
                    Text(ach.title, style = MaterialTheme.typography.titleMedium, color = c.text)
                    MutedText(ach.description)
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

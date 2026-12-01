package com.example.lifeos.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.lifeos.ui.components.Eyebrow
import com.example.lifeos.ui.components.LifeosCard
import com.example.lifeos.ui.components.LifeosScrollScreen
import com.example.lifeos.ui.components.LifeosTopBar
import com.example.lifeos.ui.components.MetricTile
import com.example.lifeos.ui.components.ModuleIconBadge
import com.example.lifeos.ui.components.MutedText
import com.example.lifeos.ui.components.ProgressBar
import com.example.lifeos.ui.components.SectionHeader
import com.example.lifeos.ui.components.StatusPill
import com.example.lifeos.ui.theme.LocalLifeosColors
import com.example.lifeos.ui.viewmodel.LifeosViewModel

@Composable
fun AchievementsScreen(
    vm: LifeosViewModel,
    onBack: () -> Unit,
) {
    val c = LocalLifeosColors.current
    val goals by vm.goals.collectAsStateWithLifecycle()
    val milestones by vm.milestones.collectAsStateWithLifecycle()
    val tasks by vm.tasks.collectAsStateWithLifecycle()
    val habits by vm.habits.collectAsStateWithLifecycle()
    val habitLogs by vm.habitLogs.collectAsStateWithLifecycle()
    val focus by vm.focusSessions.collectAsStateWithLifecycle()
    val unlocked by vm.unlockedAchievements.collectAsStateWithLifecycle()

    val dashboard = remember(goals, milestones, tasks, habits, habitLogs, focus, unlocked) {
        vm.evaluateAchievementsDashboard()
    }
    val unlockedCount = dashboard.achievements.count { it.unlocked }
    val rec = dashboard.personalRecords

    Scaffold(
        containerColor = c.bg,
        topBar = {
            LifeosTopBar(
                title = "Achievements & XP",
                subtitle = "Level ${dashboard.level} · ${dashboard.totalXp} XP",
                onBack = onBack,
            )
        },
    ) { padding ->
        LifeosScrollScreen(modifier = Modifier.fillMaxSize().padding(padding), maxContentWidth = 840.dp) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile(
                    label = "Total XP",
                    value = "${dashboard.totalXp}",
                    deltaText = "Level ${dashboard.level}",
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

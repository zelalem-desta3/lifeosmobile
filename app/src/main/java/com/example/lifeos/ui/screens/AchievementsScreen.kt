package com.example.lifeos.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import com.example.lifeos.ui.components.MutedText
import com.example.lifeos.ui.components.ProgressBar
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

    Scaffold(
        containerColor = c.bg,
        topBar = { LifeosTopBar(title = "Achievements & XP", onBack = onBack) },
    ) { padding ->
        LifeosScrollScreen(modifier = Modifier.fillMaxSize().padding(padding)) {
            LifeosCard(accentBorder = c.accent, backgroundColor = c.focusBg, testTag = "achievements_header_card") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Eyebrow("LEVEL ${dashboard.level}")
                    StatusPill("${dashboard.totalXp} XP", "accent")
                }
                Text(
                    "Progress to Level ${dashboard.level + 1}: ${dashboard.xpInCurrentLevel} / ${dashboard.xpForNextLevel} XP",
                    style = MaterialTheme.typography.titleMedium,
                    color = c.text,
                )
                ProgressBar(fraction = dashboard.xpInCurrentLevel.toFloat() / dashboard.xpForNextLevel.coerceAtLeast(1).toFloat())
                MutedText(dashboard.antiOverworkNote)
            }

            LifeosCard {
                Eyebrow("PERSONAL RECORDS")
                val rec = dashboard.personalRecords
                Text("Longest Habit Streak: ${rec.longestHabitStreak} day(s)", style = MaterialTheme.typography.bodyMedium, color = c.text)
                Text("Total Deep Focus: ${rec.totalFocusMinutes} min", style = MaterialTheme.typography.bodyMedium, color = c.text)
                Text("Completed Goals: ${rec.completedGoalsCount} · Today's Score: ${rec.highestDailyScore}%", style = MaterialTheme.typography.bodyMedium, color = c.text)
                Text("Grace Recoveries: ${rec.gracefulRecoveriesCount}", style = MaterialTheme.typography.bodyMedium, color = c.text)
            }

            Eyebrow("WEEKLY & MONTHLY CHALLENGES")
            dashboard.challenges.forEach { ch ->
                LifeosCard(testTag = "challenge_${ch.id}") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        StatusPill(ch.timeframe, "info")
                        StatusPill(if (ch.completed) "Completed (+${ch.xpReward} XP)" else "${ch.current}/${ch.target}", if (ch.completed) "accent" else "neutral")
                    }
                    Text(ch.title, style = MaterialTheme.typography.titleSmall, color = c.text)
                    ProgressBar(fraction = ch.fraction)
                }
            }

            Eyebrow("ACHIEVEMENT BADGES (${dashboard.achievements.count { it.unlocked }}/${dashboard.achievements.size})")
            dashboard.achievements.forEach { ach ->
                LifeosCard(
                    accentBorder = if (ach.unlocked) c.accent else c.line,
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

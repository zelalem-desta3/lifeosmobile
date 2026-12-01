package com.example.lifeos.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.lifeos.domain.LifeXFeatureFlag
import com.example.lifeos.domain.SkillAssessmentOutcome
import com.example.lifeos.domain.SkillDomain
import com.example.lifeos.domain.SkillTreeNode
import com.example.lifeos.domain.lifex.SkillTreeEngine
import com.example.lifeos.ui.components.Eyebrow
import com.example.lifeos.ui.components.FeatureFlagGuard
import com.example.lifeos.ui.components.FilterChipPill
import com.example.lifeos.ui.components.LifeosCard
import com.example.lifeos.ui.components.LifeosScrollScreen
import com.example.lifeos.ui.components.LifeosTextField
import com.example.lifeos.ui.components.LifeosTopBar
import com.example.lifeos.ui.components.MetricTile
import com.example.lifeos.ui.components.MutedText
import com.example.lifeos.ui.components.ObsidianHudCard
import com.example.lifeos.ui.components.PrimaryBtn
import com.example.lifeos.ui.components.ProgressBar
import com.example.lifeos.ui.components.SecondaryBtn
import com.example.lifeos.ui.components.StatusPill
import com.example.lifeos.ui.navigation.Route
import com.example.lifeos.ui.theme.LocalLifeosColors
import com.example.lifeos.ui.viewmodel.LifeosViewModel
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun SkillTreeScreen(
    vm: LifeosViewModel,
    onNavigate: (Route) -> Unit,
    onBack: () -> Unit,
) {
    FeatureFlagGuard(
        vm = vm,
        flag = LifeXFeatureFlag.SKILL_TREE,
        title = "Skill Tree & Mastery Lab",
        onBack = onBack,
    ) {
        val c = LocalLifeosColors.current
        val scope = rememberCoroutineScope()
        val progressList by vm.skillNodeProgress.collectAsStateWithLifecycle()
        val skills by vm.skillsInventory.collectAsStateWithLifecycle()

        var selectedDomain by remember { mutableStateOf(SkillDomain.PROGRAMMING) }
        var activeAssessmentNode by remember { mutableStateOf<SkillTreeNode?>(null) }
        var lastOutcome by remember { mutableStateOf<SkillAssessmentOutcome?>(null) }

        val progressMap = remember(progressList) { progressList.associateBy { it.nodeId } }
        val domainNodes = remember(selectedDomain) {
            SkillTreeEngine.catalog.filter { it.domain == selectedDomain }.sortedBy { it.tier }
        }
        val domainMastery = remember(selectedDomain, progressList) {
            SkillTreeEngine.domainMasteryPct(selectedDomain, progressList)
        }
        val totalMastered = remember(progressList) { progressList.count { it.passed } }
        val totalXpEarned = remember(progressList) { progressList.sumOf { it.xpEarned } }

        Scaffold(
            containerColor = c.bg,
            topBar = {
                LifeosTopBar(
                    title = "Skill Tree & Mastery Lab",
                    subtitle = "$totalMastered/${SkillTreeEngine.catalog.size} nodes mastered · $totalXpEarned XP",
                    onBack = onBack,
                )
            },
        ) { padding ->
            LifeosScrollScreen(modifier = Modifier.fillMaxSize().padding(padding), maxContentWidth = 860.dp) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricTile("Mastered", "$totalMastered/${SkillTreeEngine.catalog.size}", icon = Icons.Outlined.School, accentColor = c.accent, modifier = Modifier.weight(1f))
                    MetricTile("${selectedDomain.label}", "$domainMastery%", icon = Icons.Outlined.Psychology, accentColor = c.info, modifier = Modifier.weight(1f))
                    MetricTile("Tracked Skills", "${skills.size}", accentColor = c.warn, modifier = Modifier.weight(1f))
                }

                // Midnight-Teal Orbital Hex Blueprint Canvas (matching design reference #2)
                ObsidianHudCard(glowColor = Color(0xFF5EEAD4), testTag = "skill_tree_canvas_card") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Eyebrow("${selectedDomain.label.uppercase()} CIRCUIT MAP", color = Color(0xFF5EEAD4))
                        StatusPill("$domainMastery% Domain Mastery", "accent")
                    }
                    Box(Modifier.fillMaxWidth().height(160.dp)) {
                        Canvas(Modifier.fillMaxSize()) {
                            drawRect(
                                brush = Brush.linearGradient(
                                    colors = listOf(Color(0xFF061522), Color(0xFF0A1F31)),
                                    start = Offset.Zero,
                                    end = Offset(size.width, size.height),
                                ),
                            )
                            val count = domainNodes.size.coerceAtLeast(1)
                            val positions = domainNodes.mapIndexed { idx, node ->
                                val xFrac = (idx + 1f) / (count + 1f)
                                val yFrac = if (idx % 2 == 0) 0.44f else 0.58f
                                node to Offset(size.width * xFrac, size.height * yFrac)
                            }
                            // Circuit connectors
                            for (i in 0 until positions.size - 1) {
                                val (n1, p1) = positions[i]
                                val (n2, p2) = positions[i + 1]
                                val unlocked = SkillTreeEngine.isNodeUnlocked(n2, progressMap)
                                drawLine(
                                    color = if (unlocked) Color(0xFF5EEAD4).copy(alpha = 0.8f) else Color(0xFF334155),
                                    start = p1,
                                    end = p2,
                                    strokeWidth = 2.5.dp.toPx(),
                                )
                            }
                            // Hex nodes
                            positions.forEach { (node, center) ->
                                val passed = progressMap[node.id]?.passed == true
                                val unlocked = SkillTreeEngine.isNodeUnlocked(node, progressMap)
                                val radius = if (passed) 26.dp.toPx() else 22.dp.toPx()
                                val hexPath = Path().apply {
                                    for (k in 0 until 6) {
                                        val ang = (PI / 3.0 * k) - PI / 6.0
                                        val px = center.x + (radius * cos(ang)).toFloat()
                                        val py = center.y + (radius * sin(ang)).toFloat()
                                        if (k == 0) moveTo(px, py) else lineTo(px, py)
                                    }
                                    close()
                                }
                                val fillCol = when {
                                    passed -> Color(0xFF14B8A6).copy(alpha = 0.55f)
                                    unlocked -> Color(0xFF0E7490).copy(alpha = 0.45f)
                                    else -> Color(0xFF1E293B).copy(alpha = 0.7f)
                                }
                                val strokeCol = when {
                                    passed -> Color(0xFF5EEAD4)
                                    unlocked -> Color(0xFF38BDF8)
                                    else -> Color(0xFF475569)
                                }
                                drawPath(hexPath, color = fillCol)
                                drawPath(hexPath, color = strokeCol, style = Stroke(width = 2.dp.toPx()))
                            }
                        }
                    }
                    ProgressBar(fraction = domainMastery / 100f, color = Color(0xFF5EEAD4))
                }

                // Domain Tabs
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SkillDomain.entries.forEach { dom ->
                        FilterChipPill(
                            label = dom.label,
                            selected = selectedDomain == dom,
                            onClick = { selectedDomain = dom },
                            testTag = "skill_domain_${dom.key}",
                        )
                    }
                }

                lastOutcome?.let { outcome ->
                    LifeosCard(
                        accentBorder = if (outcome.passedNow) c.accent else c.warn,
                        stripeColor = if (outcome.passedNow) c.accent else c.warn,
                        testTag = "skill_last_outcome_card",
                    ) {
                        Eyebrow(if (outcome.passedNow) "ASSESSMENT MASTERED" else "ASSESSMENT FEEDBACK")
                        Text(outcome.summary, style = MaterialTheme.typography.bodyMedium, color = c.text)
                    }
                }

                domainNodes.forEach { node ->
                    val prog = progressMap[node.id]
                    val unlocked = SkillTreeEngine.isNodeUnlocked(node, progressMap)
                    val passed = prog?.passed == true
                    LifeosCard(
                        accentBorder = when {
                            passed -> c.accent
                            unlocked -> c.info
                            else -> c.line
                        },
                        stripeColor = when {
                            passed -> c.accent
                            unlocked -> c.info
                            else -> c.muted
                        },
                        testTag = "skill_node_${node.id}",
                    ) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            StatusPill("Tier ${node.tier} · ${node.estimatedMinutes}m", "info")
                            StatusPill(
                                label = when {
                                    passed -> "Mastered (${prog?.quizScorePct ?: 100}%)"
                                    unlocked -> "+${node.xpReward} XP"
                                    else -> "Locked"
                                },
                                tone = if (passed) "accent" else if (unlocked) "info" else "neutral",
                            )
                        }
                        Text(node.title, style = MaterialTheme.typography.titleMedium, color = c.text)
                        Text(node.lessonSummary, style = MaterialTheme.typography.bodySmall, color = c.sub)
                        MutedText("Practical Lab: ${node.labPrompt}")
                        MutedText("Syncs Skill Inventory: ${node.linkedSkillName}")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PrimaryBtn(
                                label = when {
                                    passed -> "Review & Retake"
                                    unlocked -> "Open Lesson & Quiz"
                                    else -> "Requires Tier ${node.tier - 1}"
                                },
                                icon = if (passed) Icons.Outlined.CheckCircle else if (unlocked) Icons.Outlined.Quiz else Icons.Outlined.Lock,
                                enabled = unlocked,
                                onClick = { activeAssessmentNode = node },
                                testTag = "skill_open_${node.id}",
                            )
                            SecondaryBtn(
                                label = "Career Roadmaps",
                                onClick = { onNavigate(Route.CareerLearning) },
                                testTag = "skill_career_btn_${node.id}",
                            )
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }

        activeAssessmentNode?.let { node ->
            SkillAssessmentDialog(
                node = node,
                existingSubmission = progressMap[node.id]?.labSubmission ?: "",
                onDismiss = { activeAssessmentNode = null },
                onSubmit = { answers, labNote ->
                    scope.launch {
                        val res = vm.submitSkillAssessment(node, answers, labNote)
                        lastOutcome = res
                        activeAssessmentNode = null
                    }
                },
            )
        }
    }
}

@Composable
private fun SkillAssessmentDialog(
    node: SkillTreeNode,
    existingSubmission: String,
    onDismiss: () -> Unit,
    onSubmit: (Map<String, Int>, String) -> Unit,
) {
    val c = LocalLifeosColors.current
    val answers = remember(node.id) { mutableStateMapOf<String, Int>() }
    var labNote by remember(node.id) { mutableStateOf(existingSubmission) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        title = {
            Column {
                Eyebrow("MASTERY LAB & QUIZ")
                Text(node.title, style = MaterialTheme.typography.titleMedium, color = c.text)
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(node.lessonSummary, style = MaterialTheme.typography.bodySmall, color = c.sub)
                node.quiz.forEachIndexed { qIdx, q ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("${qIdx + 1}. ${q.prompt}", style = MaterialTheme.typography.labelLarge, color = c.text)
                        q.options.forEachIndexed { oIdx, opt ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { answers[q.id] = oIdx }
                                    .testTag("quiz_opt_${q.id}_$oIdx"),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(
                                    selected = answers[q.id] == oIdx,
                                    onClick = { answers[q.id] = oIdx },
                                )
                                Text(opt, style = MaterialTheme.typography.bodySmall, color = c.text)
                            }
                        }
                    }
                }
                LifeosTextField(
                    value = labNote,
                    onValueChange = { labNote = it },
                    label = "Practical Lab Reflection (12+ chars)",
                    placeholder = node.labPrompt,
                    singleLine = false,
                    minLines = 2,
                    testTag = "skill_lab_input",
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSubmit(answers.toMap(), labNote) },
                modifier = Modifier.testTag("skill_submit_assessment_btn"),
            ) {
                Text("Submit Assessment", color = c.accent)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = c.muted)
            }
        },
    )
}

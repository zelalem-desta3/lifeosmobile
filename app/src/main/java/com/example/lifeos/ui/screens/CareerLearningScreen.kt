package com.example.lifeos.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.lifeos.domain.CareerObjective
import com.example.lifeos.domain.CertificationItem
import com.example.lifeos.domain.InterviewPrepItem
import com.example.lifeos.domain.JobApplication
import com.example.lifeos.domain.LearningResource
import com.example.lifeos.domain.LearningRoadmap
import com.example.lifeos.domain.PortfolioProject
import com.example.lifeos.domain.SkillItem
import com.example.lifeos.ui.components.EmptyState
import com.example.lifeos.ui.components.Eyebrow
import com.example.lifeos.ui.components.FilterChipPill
import com.example.lifeos.ui.components.LifeosCard
import com.example.lifeos.ui.components.LifeosScrollScreen
import com.example.lifeos.ui.components.LifeosTextField
import com.example.lifeos.ui.components.LifeosTopBar
import com.example.lifeos.ui.components.MutedText
import com.example.lifeos.ui.components.PrimaryBtn
import com.example.lifeos.ui.components.ProgressBar
import com.example.lifeos.ui.components.SecondaryBtn
import com.example.lifeos.ui.components.StatusPill
import com.example.lifeos.ui.navigation.Route
import com.example.lifeos.ui.theme.LocalLifeosColors
import com.example.lifeos.ui.viewmodel.LifeosViewModel
import kotlinx.coroutines.launch
import java.util.UUID

@Composable
fun CareerLearningScreen(
    vm: LifeosViewModel,
    onNavigate: (Route) -> Unit,
    onBack: () -> Unit,
) {
    val c = LocalLifeosColors.current
    val scope = rememberCoroutineScope()

    val objectives by vm.careerObjectives.collectAsStateWithLifecycle()
    val skills by vm.skillsInventory.collectAsStateWithLifecycle()
    val roadmaps by vm.learningRoadmaps.collectAsStateWithLifecycle()
    val certs by vm.certifications.collectAsStateWithLifecycle()
    val resources by vm.learningResources.collectAsStateWithLifecycle()
    val projects by vm.portfolioProjects.collectAsStateWithLifecycle()
    val prepItems by vm.interviewPrepItems.collectAsStateWithLifecycle()
    val apps by vm.jobApplications.collectAsStateWithLifecycle()

    val gaps = remember(objectives, skills) { vm.analyzeSkillGaps() }
    val analytics = remember(objectives, skills, roadmaps, certs, prepItems, apps) { vm.computeCareerAnalytics() }

    val tabs = listOf("Objectives & Gaps", "Skills & Roadmaps", "Certs & Portfolio", "Interview & Jobs")
    var tabIdx by remember { mutableIntStateOf(0) }
    var dialogKind by remember { mutableStateOf<String?>(null) }

    Scaffold(
        containerColor = c.bg,
        topBar = {
            LifeosTopBar(
                title = "Career & Learning",
                onBack = onBack,
                actions = {
                    IconButton(onClick = { dialogKind = "objective" }, modifier = Modifier.testTag("career_quick_add")) {
                        Icon(Icons.Outlined.Add, contentDescription = "Add Objective", tint = c.accent)
                    }
                },
            )
        },
    ) { padding ->
        LifeosScrollScreen(modifier = Modifier.fillMaxSize().padding(padding)) {
            LifeosCard(accentBorder = c.accentDim) {
                Eyebrow("CAREER & LEARNING ANALYTICS")
                Text(
                    "${analytics.activeObjectives} active objective(s) · ${analytics.openSkillGaps} skill gap(s) · ${analytics.totalPracticeHours}h practiced",
                    style = MaterialTheme.typography.titleMedium,
                    color = c.text,
                )
                MutedText("Avg proficiency ${analytics.averageProficiency}/5 · Roadmap ${analytics.roadmapProgressPct}% · Interview readiness ${analytics.interviewReadinessPct}% · ${analytics.activeApplications} active apps")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SecondaryBtn(
                        label = "Auto-Link Knowledge Graph",
                        icon = Icons.Outlined.AutoAwesome,
                        onClick = {
                            scope.launch {
                                val linked = vm.autoLinkCareerKnowledgeGraph()
                                vm.showMessage("Created $linked cross-module Knowledge Graph link(s).")
                            }
                        },
                        testTag = "career_autolink_btn",
                    )
                }
            }

            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                tabs.forEachIndexed { idx, label ->
                    FilterChipPill(label, tabIdx == idx, { tabIdx = idx }, testTag = "career_tab_$idx")
                }
            }

            when (tabIdx) {
                0 -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PrimaryBtn("Add Objective", icon = Icons.Outlined.Add, onClick = { dialogKind = "objective" }, testTag = "career_add_obj_btn")
                        SecondaryBtn("Add Skill", onClick = { dialogKind = "skill" }, testTag = "career_add_skill_btn")
                    }
                    if (objectives.isEmpty()) {
                        EmptyState("No career objectives", "Define a target role and required skills to generate skill gap analyses and execution plans.")
                    } else {
                        objectives.forEach { obj ->
                            LifeosCard(testTag = "career_obj_${obj.id}") {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(obj.title, style = MaterialTheme.typography.titleMedium, color = c.text, modifier = Modifier.weight(1f))
                                    IconButton(onClick = { scope.launch { vm.deleteCareerObjective(obj.id) } }) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete", tint = c.muted)
                                    }
                                }
                                MutedText("Role: ${obj.targetRole.ifBlank { "Unspecified" }} · Required: ${obj.requiredSkills.joinToString()}")
                                SecondaryBtn(
                                    label = "Convert to Goal & Tasks Proposal",
                                    icon = Icons.Outlined.AutoAwesome,
                                    onClick = {
                                        scope.launch {
                                            val queued = vm.convertCareerObjectiveToProposals(obj)
                                            vm.showMessage("Queued $queued approval-gated proposals in Coach.")
                                            onNavigate(Route.Coach)
                                        }
                                    },
                                    testTag = "career_convert_${obj.id}",
                                )
                            }
                        }
                    }
                    Eyebrow("SKILL GAP ANALYSIS (${gaps.size})")
                    if (gaps.isEmpty()) {
                        MutedText("No open skill gaps detected.")
                    } else {
                        gaps.forEach { g ->
                            LifeosCard {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(g.skillName, style = MaterialTheme.typography.titleSmall, color = c.text)
                                    StatusPill("L${g.currentLevel} -> L${g.targetLevel} (~${g.estimatedHoursToClose}h)", "warn")
                                }
                                MutedText("Objective: ${g.linkedObjectiveTitle}")
                            }
                        }
                    }
                }

                1 -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PrimaryBtn("Add Skill", icon = Icons.Outlined.Add, onClick = { dialogKind = "skill" })
                        SecondaryBtn("Add Roadmap", onClick = { dialogKind = "roadmap" })
                    }
                    skills.forEach { s ->
                        LifeosCard {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${s.name} (${s.category})", style = MaterialTheme.typography.titleMedium, color = c.text)
                                StatusPill("L${s.currentLevel}/${s.targetLevel}", if (s.currentLevel >= s.targetLevel) "accent" else "info")
                            }
                            ProgressBar(fraction = s.currentLevel / 5f)
                            MutedText("${s.practiceHoursLogged}h practiced")
                        }
                    }
                    Eyebrow("LEARNING ROADMAPS (${roadmaps.size})")
                    roadmaps.forEach { rm ->
                        LifeosCard {
                            Text(rm.title, style = MaterialTheme.typography.titleMedium, color = c.text)
                            MutedText("${rm.completedHours}/${rm.estimatedTotalHours}h · Phases: ${rm.phases.joinToString(" -> ")}")
                        }
                    }
                }

                2 -> {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PrimaryBtn("Add Cert", icon = Icons.Outlined.Add, onClick = { dialogKind = "cert" })
                        SecondaryBtn("Add Resource", onClick = { dialogKind = "resource" })
                        SecondaryBtn("Add Project", onClick = { dialogKind = "project" })
                    }
                    certs.forEach { cert ->
                        LifeosCard {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(cert.title, style = MaterialTheme.typography.titleMedium, color = c.text)
                                StatusPill(cert.status, if (cert.status == "Earned") "accent" else "info")
                            }
                            MutedText("${cert.issuer} · Readiness ${cert.readinessPct}%")
                        }
                    }
                    resources.forEach { res ->
                        LifeosCard {
                            Text("${res.title} (${res.kind})", style = MaterialTheme.typography.titleSmall, color = c.text)
                            MutedText("${res.relatedSkill} · ${res.progressPct}%")
                        }
                    }
                    projects.forEach { pr ->
                        LifeosCard {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(pr.title, style = MaterialTheme.typography.titleMedium, color = c.text)
                                StatusPill(pr.status, "accent")
                            }
                            MutedText("${pr.stack} · ${pr.outcomeProof}")
                        }
                    }
                }

                else -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PrimaryBtn("Add Interview Prep", icon = Icons.Outlined.Add, onClick = { dialogKind = "prep" })
                        SecondaryBtn("Add Job App", onClick = { dialogKind = "job" })
                    }
                    prepItems.forEach { q ->
                        LifeosCard {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(q.question, style = MaterialTheme.typography.titleSmall, color = c.text, modifier = Modifier.weight(1f))
                                StatusPill("Conf ${q.confidenceScore}/5", "info")
                            }
                            if (q.starNotes.isNotBlank()) MutedText(q.starNotes)
                        }
                    }
                    apps.forEach { appItem ->
                        LifeosCard {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${appItem.company} — ${appItem.role}", style = MaterialTheme.typography.titleMedium, color = c.text)
                                StatusPill(appItem.stage, if (appItem.stage == "Offer") "accent" else "info")
                            }
                            if (appItem.notes.isNotBlank()) MutedText(appItem.notes)
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    dialogKind?.let { kind ->
        var f1 by remember { mutableStateOf("") }
        var f2 by remember { mutableStateOf("") }
        var f3 by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { dialogKind = null },
            containerColor = c.surface,
            title = { Text("Add ${kind.replaceFirstChar { it.uppercase() }}", color = c.text) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LifeosTextField(
                        f1,
                        { f1 = it },
                        when (kind) {
                            "objective" -> "Objective title"
                            "skill" -> "Skill name"
                            "roadmap" -> "Roadmap title"
                            "cert" -> "Certification title"
                            "resource" -> "Resource title"
                            "project" -> "Portfolio project title"
                            "prep" -> "Interview question"
                            else -> "Company"
                        },
                        testTag = "career_dialog_f1",
                    )
                    LifeosTextField(
                        f2,
                        { f2 = it },
                        when (kind) {
                            "objective" -> "Target role"
                            "skill" -> "Current level (1-5)"
                            "roadmap" -> "Phases (comma-separated)"
                            "cert" -> "Issuer"
                            "resource" -> "Kind (Course/Book/Docs)"
                            "project" -> "Tech stack"
                            "prep" -> "STAR / technical notes"
                            else -> "Role"
                        },
                        testTag = "career_dialog_f2",
                    )
                    LifeosTextField(
                        f3,
                        { f3 = it },
                        when (kind) {
                            "objective" -> "Required skills (comma-separated)"
                            "skill" -> "Target level (1-5)"
                            "roadmap" -> "Estimated total hours"
                            "cert" -> "Readiness % (0-100)"
                            "resource" -> "Related skill"
                            "project" -> "Outcome proof"
                            "prep" -> "Confidence (1-5)"
                            else -> "Stage (Wishlist/Applied/Interview/Offer)"
                        },
                        testTag = "career_dialog_f3",
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = f1.isNotBlank(),
                    onClick = {
                        scope.launch {
                            when (kind) {
                                "objective" -> vm.saveCareerObjective(
                                    CareerObjective(
                                        id = UUID.randomUUID().toString(),
                                        title = f1.trim(),
                                        targetRole = f2.trim(),
                                        requiredSkills = f3.split(",").map { it.trim() }.filter { it.isNotEmpty() },
                                    ),
                                )
                                "skill" -> vm.saveSkillItem(
                                    SkillItem(
                                        id = UUID.randomUUID().toString(),
                                        name = f1.trim(),
                                        currentLevel = f2.toIntOrNull()?.coerceIn(1, 5) ?: 2,
                                        targetLevel = f3.toIntOrNull()?.coerceIn(1, 5) ?: 4,
                                    ),
                                )
                                "roadmap" -> vm.saveLearningRoadmap(
                                    LearningRoadmap(
                                        id = UUID.randomUUID().toString(),
                                        title = f1.trim(),
                                        phases = f2.split(",").map { it.trim() }.filter { it.isNotEmpty() },
                                        estimatedTotalHours = f3.toIntOrNull()?.coerceIn(5, 1000) ?: 40,
                                    ),
                                )
                                "cert" -> vm.saveCertification(
                                    CertificationItem(
                                        id = UUID.randomUUID().toString(),
                                        title = f1.trim(),
                                        issuer = f2.trim(),
                                        readinessPct = f3.toIntOrNull()?.coerceIn(0, 100) ?: 25,
                                    ),
                                )
                                "resource" -> vm.saveLearningResource(
                                    LearningResource(
                                        id = UUID.randomUUID().toString(),
                                        title = f1.trim(),
                                        kind = f2.ifBlank { "Course" },
                                        relatedSkill = f3.trim(),
                                    ),
                                )
                                "project" -> vm.savePortfolioProject(
                                    PortfolioProject(
                                        id = UUID.randomUUID().toString(),
                                        title = f1.trim(),
                                        stack = f2.trim(),
                                        outcomeProof = f3.trim(),
                                    ),
                                )
                                "prep" -> vm.saveInterviewPrep(
                                    InterviewPrepItem(
                                        id = UUID.randomUUID().toString(),
                                        question = f1.trim(),
                                        starNotes = f2.trim(),
                                        confidenceScore = f3.toIntOrNull()?.coerceIn(1, 5) ?: 3,
                                    ),
                                )
                                else -> vm.saveJobApplication(
                                    JobApplication(
                                        id = UUID.randomUUID().toString(),
                                        company = f1.trim(),
                                        role = f2.trim().ifBlank { "Engineer" },
                                        stage = f3.trim().ifBlank { "Applied" },
                                    ),
                                )
                            }
                        }
                        dialogKind = null
                    },
                ) { Text("Save", color = c.accent) }
            },
            dismissButton = { TextButton(onClick = { dialogKind = null }) { Text("Cancel", color = c.muted) } },
        )
    }
}

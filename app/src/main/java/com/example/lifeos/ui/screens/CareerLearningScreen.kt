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
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import com.example.lifeos.domain.todayDateKey
import com.example.lifeos.ui.components.EmptyState
import com.example.lifeos.ui.components.Eyebrow
import com.example.lifeos.ui.components.FilterChipPill
import com.example.lifeos.ui.components.LifeosCard
import com.example.lifeos.ui.components.LifeosScrollScreen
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
    var editingObjective by remember { mutableStateOf<CareerObjective?>(null) }

    Scaffold(
        containerColor = c.bg,
        topBar = {
            LifeosTopBar(
                title = "Career & Learning",
                subtitle = "${analytics.activeObjectives} objectives · ${analytics.openSkillGaps} gaps · ${analytics.activeApplications} apps",
                onBack = onBack,
                actions = {
                    IconButton(
                        onClick = { editingObjective = null; dialogKind = "objective" },
                        modifier = Modifier.testTag("career_quick_add"),
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = "Add Objective", tint = c.accent)
                    }
                },
            )
        },
    ) { padding ->
        LifeosScrollScreen(modifier = Modifier.fillMaxSize().padding(padding), maxContentWidth = 840.dp) {
            LifeosCard(accentBorder = c.accentDim, stripeColor = c.accent) {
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
                        PrimaryBtn("Add Objective", icon = Icons.Outlined.Add, onClick = { editingObjective = null; dialogKind = "objective" }, testTag = "career_add_obj_btn")
                        SecondaryBtn("Add Skill", onClick = { editingObjective = null; dialogKind = "skill" }, testTag = "career_add_skill_btn")
                    }
                    if (objectives.isEmpty()) {
                        EmptyState("No career objectives", "Define a target role and required skills to generate skill gap analyses and execution plans.")
                    } else {
                        objectives.forEach { obj ->
                            LifeosCard(stripeColor = c.accent, testTag = "career_obj_${obj.id}") {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(obj.title, style = MaterialTheme.typography.titleMedium, color = c.text, modifier = Modifier.weight(1f))
                                    Row {
                                        IconButton(
                                            onClick = { editingObjective = obj; dialogKind = "objective" },
                                            modifier = Modifier.testTag("career_edit_obj_${obj.id}"),
                                        ) {
                                            Icon(Icons.Outlined.Edit, contentDescription = "Edit Objective", tint = c.sub)
                                        }
                                        IconButton(onClick = { scope.launch { vm.deleteCareerObjective(obj.id) } }) {
                                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete Objective", tint = c.muted)
                                        }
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
                        PrimaryBtn("Add Skill", icon = Icons.Outlined.Add, onClick = { dialogKind = "skill" }, testTag = "career_tab1_add_skill_btn")
                        SecondaryBtn("Add Roadmap", onClick = { dialogKind = "roadmap" }, testTag = "career_tab1_add_roadmap_btn")
                    }
                    if (skills.isEmpty()) {
                        EmptyState("No skills tracked", "Add core skills to measure practice hours and level up.")
                    } else {
                        skills.forEach { s ->
                            LifeosCard(
                                stripeColor = if (s.currentLevel >= s.targetLevel) c.accent else c.info,
                                testTag = "career_skill_${s.id}",
                            ) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("${s.name} (${s.category})", style = MaterialTheme.typography.titleMedium, color = c.text, modifier = Modifier.weight(1f))
                                    StatusPill("L${s.currentLevel}/${s.targetLevel}", if (s.currentLevel >= s.targetLevel) "accent" else "info")
                                    IconButton(
                                        onClick = { scope.launch { vm.deleteSkillItem(s.id) } },
                                        modifier = Modifier.testTag("career_del_skill_${s.id}"),
                                    ) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete Skill", tint = c.muted)
                                    }
                                }
                                ProgressBar(fraction = s.currentLevel / 5f)
                                MutedText("${s.practiceHoursLogged}h practiced")
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    SecondaryBtn(
                                        label = "+1h Practice",
                                        onClick = {
                                            scope.launch {
                                                vm.saveSkillItem(s.copy(practiceHoursLogged = s.practiceHoursLogged + 1, updatedAt = System.currentTimeMillis()))
                                                vm.showMessage("Logged +1h practice for ${s.name}.")
                                            }
                                        },
                                        testTag = "career_skill_practice_${s.id}",
                                    )
                                    SecondaryBtn(
                                        label = "Lv +1",
                                        enabled = s.currentLevel < 5,
                                        onClick = {
                                            scope.launch {
                                                val nextLv = (s.currentLevel + 1).coerceAtMost(5)
                                                vm.saveSkillItem(s.copy(currentLevel = nextLv, updatedAt = System.currentTimeMillis()))
                                            }
                                        },
                                        testTag = "career_skill_levelup_${s.id}",
                                    )
                                }
                            }
                        }
                    }
                    Eyebrow("LEARNING ROADMAPS (${roadmaps.size})")
                    roadmaps.forEach { rm ->
                        LifeosCard(testTag = "career_rm_${rm.id}") {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(rm.title, style = MaterialTheme.typography.titleMedium, color = c.text, modifier = Modifier.weight(1f))
                                IconButton(
                                    onClick = { scope.launch { vm.deleteLearningRoadmap(rm.id) } },
                                    modifier = Modifier.testTag("career_del_rm_${rm.id}"),
                                ) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete Roadmap", tint = c.muted)
                                }
                            }
                            ProgressBar(fraction = (rm.completedHours.toFloat() / rm.estimatedTotalHours.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f))
                            MutedText("${rm.completedHours}/${rm.estimatedTotalHours}h · Phases: ${rm.phases.joinToString(" -> ")}")
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                SecondaryBtn(
                                    label = "+2h Study",
                                    enabled = rm.completedHours < rm.estimatedTotalHours,
                                    onClick = {
                                        scope.launch {
                                            val nextH = (rm.completedHours + 2).coerceAtMost(rm.estimatedTotalHours)
                                            vm.saveLearningRoadmap(rm.copy(completedHours = nextH, updatedAt = System.currentTimeMillis()))
                                        }
                                    },
                                    testTag = "career_rm_progress_${rm.id}",
                                )
                                SecondaryBtn(
                                    label = "+ Study Task",
                                    onClick = {
                                        scope.launch {
                                            vm.addTask(title = "Study: ${rm.title}", estimatedMinutes = 45, dueAt = todayDateKey())
                                            vm.showMessage("Added study task for ${rm.title}.")
                                        }
                                    },
                                    testTag = "career_rm_task_${rm.id}",
                                )
                            }
                        }
                    }
                }

                2 -> {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PrimaryBtn("Add Cert", icon = Icons.Outlined.Add, onClick = { dialogKind = "cert" }, testTag = "career_add_cert_btn")
                        SecondaryBtn("Add Resource", onClick = { dialogKind = "resource" }, testTag = "career_add_resource_btn")
                        SecondaryBtn("Add Project", onClick = { dialogKind = "project" }, testTag = "career_add_project_btn")
                    }
                    certs.forEach { cert ->
                        LifeosCard(
                            stripeColor = if (cert.status == "Earned") c.accent else c.info,
                            testTag = "career_cert_${cert.id}",
                        ) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(cert.title, style = MaterialTheme.typography.titleMedium, color = c.text, modifier = Modifier.weight(1f))
                                StatusPill(cert.status, if (cert.status == "Earned") "accent" else "info")
                                IconButton(onClick = { scope.launch { vm.deleteCertification(cert.id) } }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete Certification", tint = c.muted)
                                }
                            }
                            MutedText("${cert.issuer} · Readiness ${cert.readinessPct}%")
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (cert.readinessPct < 100) {
                                    SecondaryBtn(
                                        label = "+15% Ready",
                                        onClick = {
                                            scope.launch {
                                                val nextPct = (cert.readinessPct + 15).coerceAtMost(100)
                                                val nextStatus = if (nextPct == 100) "Earned" else cert.status
                                                vm.saveCertification(cert.copy(readinessPct = nextPct, status = nextStatus, updatedAt = System.currentTimeMillis()))
                                            }
                                        },
                                        testTag = "career_cert_progress_${cert.id}",
                                    )
                                }
                                if (cert.status != "Earned") {
                                    SecondaryBtn(
                                        label = "Mark Earned",
                                        onClick = {
                                            scope.launch {
                                                vm.saveCertification(cert.copy(readinessPct = 100, status = "Earned", updatedAt = System.currentTimeMillis()))
                                            }
                                        },
                                        testTag = "career_cert_earn_${cert.id}",
                                    )
                                }
                            }
                        }
                    }
                    resources.forEach { res ->
                        LifeosCard(testTag = "career_res_${res.id}") {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("${res.title} (${res.kind})", style = MaterialTheme.typography.titleSmall, color = c.text, modifier = Modifier.weight(1f))
                                IconButton(onClick = { scope.launch { vm.deleteLearningResource(res.id) } }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete Resource", tint = c.muted)
                                }
                            }
                            MutedText("${res.relatedSkill} · ${res.progressPct}%")
                            if (res.progressPct < 100) {
                                SecondaryBtn(
                                    label = "+25% Done",
                                    onClick = {
                                        scope.launch {
                                            vm.saveLearningResource(res.copy(progressPct = (res.progressPct + 25).coerceAtMost(100), updatedAt = System.currentTimeMillis()))
                                        }
                                    },
                                    testTag = "career_res_progress_${res.id}",
                                )
                            }
                        }
                    }
                    projects.forEach { pr ->
                        val stages = listOf("Planned", "Building", "Shipped")
                        val nextStage = stages[(stages.indexOf(pr.status).takeIf { it >= 0 } ?: 0).let { (it + 1) % stages.size }]
                        LifeosCard(testTag = "career_proj_${pr.id}") {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(pr.title, style = MaterialTheme.typography.titleMedium, color = c.text, modifier = Modifier.weight(1f))
                                StatusPill(pr.status, "accent")
                                IconButton(onClick = { scope.launch { vm.deletePortfolioProject(pr.id) } }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete Project", tint = c.muted)
                                }
                            }
                            MutedText("${pr.stack} · ${pr.outcomeProof}")
                            SecondaryBtn(
                                label = "Set $nextStage",
                                onClick = {
                                    scope.launch {
                                        vm.savePortfolioProject(pr.copy(status = nextStage, updatedAt = System.currentTimeMillis()))
                                    }
                                },
                                testTag = "career_proj_stage_${pr.id}",
                            )
                        }
                    }
                }

                else -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PrimaryBtn("Add Interview Prep", icon = Icons.Outlined.Add, onClick = { dialogKind = "prep" }, testTag = "career_add_prep_btn")
                        SecondaryBtn("Add Job App", onClick = { dialogKind = "job" }, testTag = "career_add_job_btn")
                    }
                    prepItems.forEach { q ->
                        LifeosCard(testTag = "career_prep_${q.id}") {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(q.question, style = MaterialTheme.typography.titleSmall, color = c.text, modifier = Modifier.weight(1f))
                                StatusPill("Conf ${q.confidenceScore}/5", "info")
                                IconButton(onClick = { scope.launch { vm.deleteInterviewPrep(q.id) } }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete Prep Question", tint = c.muted)
                                }
                            }
                            if (q.starNotes.isNotBlank()) MutedText(q.starNotes)
                            if (q.confidenceScore < 5) {
                                SecondaryBtn(
                                    label = "Conf +1",
                                    onClick = {
                                        scope.launch {
                                            vm.saveInterviewPrep(
                                                q.copy(
                                                    confidenceScore = (q.confidenceScore + 1).coerceAtMost(5),
                                                    updatedAt = System.currentTimeMillis(),
                                                ),
                                            )
                                        }
                                    },
                                    testTag = "career_prep_conf_${q.id}",
                                )
                            }
                        }
                    }
                    apps.forEach { appItem ->
                        val jobStages = listOf("Wishlist", "Applied", "Interview", "Offer", "Closed")
                        val nextStage = jobStages[(jobStages.indexOf(appItem.stage).takeIf { it >= 0 } ?: 1).let { (it + 1) % jobStages.size }]
                        LifeosCard(
                            stripeColor = if (appItem.stage == "Offer") c.accent else c.info,
                            testTag = "career_job_${appItem.id}",
                        ) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("${appItem.company} — ${appItem.role}", style = MaterialTheme.typography.titleMedium, color = c.text, modifier = Modifier.weight(1f))
                                StatusPill(appItem.stage, if (appItem.stage == "Offer") "accent" else "info")
                                IconButton(onClick = { scope.launch { vm.deleteJobApplication(appItem.id) } }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete Job Application", tint = c.muted)
                                }
                            }
                            if (appItem.notes.isNotBlank()) MutedText(appItem.notes)
                            SecondaryBtn(
                                label = "Advance → $nextStage",
                                onClick = {
                                    scope.launch {
                                        vm.saveJobApplication(appItem.copy(stage = nextStage, updatedAt = System.currentTimeMillis()))
                                    }
                                },
                                testTag = "career_job_stage_${appItem.id}",
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    dialogKind?.let { kind ->
        CareerEntryDialog(
            kind = kind,
            editingObjective = editingObjective,
            vm = vm,
            onDismiss = {
                dialogKind = null
                editingObjective = null
            },
            onLaunchSave = { block -> scope.launch { block() } },
        )
    }
}

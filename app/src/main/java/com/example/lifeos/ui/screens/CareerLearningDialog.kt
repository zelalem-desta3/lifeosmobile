package com.example.lifeos.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.lifeos.domain.CareerObjective
import com.example.lifeos.domain.CertificationItem
import com.example.lifeos.domain.InterviewPrepItem
import com.example.lifeos.domain.JobApplication
import com.example.lifeos.domain.LearningResource
import com.example.lifeos.domain.LearningRoadmap
import com.example.lifeos.domain.PortfolioProject
import com.example.lifeos.domain.SkillItem
import com.example.lifeos.ui.components.LifeosTextField
import com.example.lifeos.ui.theme.LocalLifeosColors
import com.example.lifeos.ui.viewmodel.LifeosViewModel
import java.util.UUID

@Composable
internal fun CareerEntryDialog(
    kind: String,
    editingObjective: CareerObjective?,
    vm: LifeosViewModel,
    onDismiss: () -> Unit,
    onLaunchSave: (suspend () -> Unit) -> Unit,
) {
    val c = LocalLifeosColors.current
    var f1 by remember(kind, editingObjective?.id) { mutableStateOf(editingObjective?.title.orEmpty()) }
    var f2 by remember(kind, editingObjective?.id) { mutableStateOf(editingObjective?.targetRole.orEmpty()) }
    var f3 by remember(kind, editingObjective?.id) {
        mutableStateOf(editingObjective?.requiredSkills?.joinToString(", ").orEmpty())
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        title = {
            Text(
                if (editingObjective != null && kind == "objective") "Edit Objective"
                else "Add ${kind.replaceFirstChar { it.uppercase() }}",
                color = c.text,
            )
        },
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
                    val now = System.currentTimeMillis()
                    onLaunchSave {
                        when (kind) {
                            "objective" -> vm.saveCareerObjective(
                                editingObjective?.copy(
                                    title = f1.trim(),
                                    targetRole = f2.trim(),
                                    requiredSkills = f3.split(",").map { it.trim() }.filter { it.isNotEmpty() },
                                    updatedAt = now,
                                ) ?: CareerObjective(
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
                    onDismiss()
                },
                modifier = Modifier.testTag("career_dialog_save"),
            ) { Text("Save", color = c.accent) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = c.muted) } },
    )
}

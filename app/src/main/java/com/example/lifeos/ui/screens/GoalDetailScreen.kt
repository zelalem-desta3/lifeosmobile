package com.example.lifeos.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.lifeos.data.remote.GeminiClient
import com.example.lifeos.domain.Milestone
import com.example.lifeos.domain.StageState
import com.example.lifeos.domain.checkinStreak
import com.example.lifeos.domain.computeStages
import com.example.lifeos.domain.diagnoseGoal
import com.example.lifeos.domain.goalBurnUp
import com.example.lifeos.domain.lifecycleCompletion
import com.example.lifeos.domain.nextLifecycleStep
import com.example.lifeos.domain.previewReschedule
import com.example.lifeos.notifications.ReminderScheduler
import com.example.lifeos.ui.components.BurnUpChart
import com.example.lifeos.ui.components.DangerBtn
import com.example.lifeos.ui.components.Eyebrow
import com.example.lifeos.ui.components.FilterChipPill
import com.example.lifeos.ui.components.LifeosCard
import com.example.lifeos.ui.components.LifeosConfirmDialog
import com.example.lifeos.ui.components.LifeosScrollScreen
import com.example.lifeos.ui.components.LifeosTextField
import com.example.lifeos.ui.components.LifeosTopBar
import com.example.lifeos.ui.components.MetricTile
import com.example.lifeos.ui.components.MutedText
import com.example.lifeos.ui.components.PrimaryBtn
import com.example.lifeos.ui.components.ProgressBar
import com.example.lifeos.ui.components.SecondaryBtn
import com.example.lifeos.ui.components.SectionHeader
import com.example.lifeos.ui.components.StatusPill
import com.example.lifeos.ui.navigation.Route
import com.example.lifeos.ui.theme.LocalLifeosColors
import com.example.lifeos.ui.viewmodel.LifeosViewModel
import kotlinx.coroutines.launch

@Composable
fun GoalDetailScreen(
    vm: LifeosViewModel,
    goalId: String,
    onBack: () -> Unit,
    onNavigate: (Route) -> Unit,
) {
    val c = LocalLifeosColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val goals by vm.goals.collectAsStateWithLifecycle()
    val milestones by vm.milestones.collectAsStateWithLifecycle()
    val tasks by vm.tasks.collectAsStateWithLifecycle()
    val evidence by vm.evidence.collectAsStateWithLifecycle()
    val checkins by vm.checkins.collectAsStateWithLifecycle()
    val reminders by vm.reminders.collectAsStateWithLifecycle()
    val coachMessages by vm.coachMessages.collectAsStateWithLifecycle()

    val goal = remember(goals, goalId) { goals.firstOrNull { it.id == goalId } }
    if (goal == null) {
        Scaffold(
            containerColor = c.bg,
            topBar = { LifeosTopBar("Goal", onBack = onBack) },
        ) { padding ->
            Column(modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
                MutedText("Goal not found.")
            }
        }
        return
    }

    val ownMilestones = remember(milestones, goalId) { milestones.filter { it.goalId == goalId } }
    val ownTasks = remember(tasks, goalId) { tasks.filter { it.goalId == goalId } }
    val ownEvidence = remember(evidence, goalId) { evidence.filter { it.goalId == goalId }.sortedByDescending { it.createdAt } }
    val ownCheckins = remember(checkins, goalId) { checkins.filter { it.goalId == goalId } }
    val ownReminders = remember(reminders, goalId) { reminders.filter { it.refId == goalId && !it.cancelled } }
    val ownReviews = remember(coachMessages, goalId) { coachMessages.count { it.goalId == goalId && it.role == "assistant" } }

    val streak = remember(ownCheckins) { checkinStreak(ownCheckins) }
    val diag = remember(goal, ownTasks, ownCheckins) { diagnoseGoal(goal, ownTasks, ownCheckins) }
    val burn = remember(goal, ownEvidence, ownTasks) { goalBurnUp(goal, ownEvidence, ownTasks, System.currentTimeMillis()) }
    val stages = remember(goal, ownMilestones, ownTasks, ownEvidence, ownCheckins, streak, diag, ownReminders, ownReviews) {
        computeStages(
            goal = goal,
            milestones = ownMilestones,
            tasks = ownTasks,
            evidenceCount = ownEvidence.size,
            checkinCount = ownCheckins.size,
            checkinStreak = streak,
            diagnosisHealthy = diag.healthy,
            reminderCount = ownReminders.size,
            reviewCount = ownReviews,
        )
    }
    val nextStep = remember(stages, goal.status) { nextLifecycleStep(stages, goal.status) }
    val lifecyclePct = remember(stages) { lifecycleCompletion(stages) }
    val reschedulePreview = remember(ownTasks) { previewReschedule(ownTasks) }

    var newMilestoneTitle by remember { mutableStateOf("") }
    var newMilestoneDate by remember { mutableStateOf("") }
    var editingMilestone by remember { mutableStateOf<Milestone?>(null) }
    var newTaskTitle by remember { mutableStateOf("") }
    var evValue by remember { mutableStateOf("") }
    var evNote by remember { mutableStateOf("") }
    var checkinNext by remember { mutableStateOf("") }
    var showCompleteDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var completionError by remember { mutableStateOf<String?>(null) }
    var aiReviewMsg by remember { mutableStateOf<String?>(null) }
    var remHour by remember { mutableStateOf("9") }
    var remRepeat by remember { mutableStateOf("daily") }

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            val h = remHour.toIntOrNull()?.coerceIn(0, 23) ?: 9
            scope.launch { vm.addReminder(goal.title, goal.id, h, 0, remRepeat) }
        }
    }

    Scaffold(
        containerColor = c.bg,
        topBar = {
            LifeosTopBar(
                title = goal.title,
                subtitle = "${goal.category} · $lifecyclePct% lifecycle",
                onBack = onBack,
                actions = {
                    IconButton(
                        onClick = { onNavigate(Route.EditGoal(goal.id)) },
                        modifier = Modifier.size(48.dp).testTag("goal_detail_edit_icon"),
                    ) {
                        Icon(Icons.Outlined.Edit, contentDescription = "Edit goal", tint = c.accent)
                    }
                },
            )
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            LifeosScrollScreen(maxContentWidth = 840.dp) {
                // Header Summary, Bento Metrics & Burn-Up
                LifeosCard(elevated = true) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Eyebrow(goal.category)
                        StatusPill(goal.status.uppercase(), tone = if (goal.status == "completed") "accent" else "neutral")
                    }
                    goal.description?.let { Text(it, style = MaterialTheme.typography.bodyLarge, color = c.text) }
                    goal.motivation?.let { MutedText("Why: $it") }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetricTile("Lifecycle", "$lifecyclePct%", accentColor = c.accent, modifier = Modifier.weight(1f))
                        MetricTile("Streak", "${streak}d", accentColor = c.info, modifier = Modifier.weight(1f))
                        MetricTile("Evidence", "${ownEvidence.size}", accentColor = c.warn, modifier = Modifier.weight(1f))
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        MutedText("9-Stage Progress")
                        MutedText(burn.label)
                    }
                    ProgressBar(lifecyclePct / 100f)
                    if (burn.mode != "none") {
                        BurnUpChart(burn)
                    }
                }

                // Next Lifecycle Step
                nextStep?.let { st ->
                    LifeosCard(
                        accentBorder = if (st.state == StageState.ATTENTION) c.warn else c.accentDim,
                        stripeColor = if (st.state == StageState.ATTENTION) c.warn else c.accent,
                        backgroundColor = c.focusBg,
                    ) {
                        Eyebrow("NEXT LIFECYCLE STAGE: ${st.label}")
                        Text(st.hint, style = MaterialTheme.typography.bodyLarge, color = c.text)
                    }
                }

                // Diagnosis & Recovery Plan
                if (!diag.healthy) {
                    LifeosCard(accentBorder = c.warnLine, stripeColor = c.warn, backgroundColor = c.warnBg) {
                        Eyebrow("Diagnosis & Recovery", color = c.warn)
                        diag.findings.forEach { f -> MutedText("• ${f.detail}") }
                        if (reschedulePreview.isNotEmpty()) {
                            Text("Preview rescheduling ${reschedulePreview.size} overdue task(s):", style = MaterialTheme.typography.bodyMedium, color = c.text)
                            reschedulePreview.take(4).forEach { ch ->
                                MutedText("→ ${ch.title} → ${ch.afterDueAt.take(10)}")
                            }
                            PrimaryBtn(
                                label = "Apply Recovery Schedule",
                                onClick = { scope.launch { vm.applyReschedule(reschedulePreview) } },
                                testTag = "goal_apply_recovery",
                            )
                        }
                    }
                }

                // Lifecycle 9-Stage Grid Summary
                LifeosCard {
                    Eyebrow("9-Stage Lifecycle")
                    stages.chunked(3).forEach { row ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { s ->
                                val tone = when (s.state) {
                                    StageState.DONE -> "accent"
                                    StageState.ATTENTION -> "warn"
                                    StageState.ACTIVE -> "info"
                                    StageState.EMPTY -> "neutral"
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    StatusPill(s.label, tone = tone)
                                    MutedText(s.metric)
                                }
                            }
                        }
                    }
                }

                // Visual Vertical Milestone Timeline
                SectionHeader(
                    title = "Milestone timeline (${ownMilestones.size})",
                    subtitle = "${ownMilestones.count { it.completed }} completed",
                )
                LifeosCard {
                    ownMilestones.forEachIndexed { idx, m ->
                        val isLast = idx == ownMilestones.lastIndex
                        Row(
                            modifier = Modifier.fillMaxWidth().testTag("goal_milestone_${m.id}"),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(
                                    modifier = Modifier
                                        .padding(top = 12.dp)
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(if (m.completed) c.accent else c.surface2)
                                        .border(1.5.dp, if (m.completed) c.accent else c.line, CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (m.completed) {
                                        Icon(Icons.Outlined.Check, contentDescription = null, tint = c.onAccent, modifier = Modifier.size(14.dp))
                                    }
                                }
                                if (!isLast) {
                                    Box(
                                        modifier = Modifier
                                            .width(2.dp)
                                            .height(26.dp)
                                            .background(if (m.completed) c.accentDim else c.line),
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    IconButton(onClick = { scope.launch { vm.toggleMilestone(m) } }) {
                                        Icon(
                                            imageVector = if (m.completed) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                            contentDescription = "Toggle milestone ${m.title}",
                                            tint = if (m.completed) c.accent else c.muted,
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = m.title,
                                            color = if (m.completed) c.muted else c.text,
                                            style = MaterialTheme.typography.bodyLarge,
                                        )
                                        m.targetDate?.takeIf { it.isNotBlank() }?.let { dt ->
                                            MutedText("Target: $dt")
                                        }
                                    }
                                }
                                Row {
                                    IconButton(
                                        onClick = { editingMilestone = m },
                                        modifier = Modifier.testTag("goal_edit_milestone_${m.id}"),
                                    ) {
                                        Icon(Icons.Outlined.Edit, contentDescription = "Edit milestone ${m.title}", tint = c.sub)
                                    }
                                    IconButton(onClick = { scope.launch { vm.deleteMilestone(m.id) } }) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete milestone", tint = c.bad)
                                    }
                                }
                            }
                        }
                    }
                    LifeosTextField(
                        value = newMilestoneTitle,
                        onValueChange = { newMilestoneTitle = it },
                        label = "Add milestone",
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "goal_add_milestone_input",
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        LifeosTextField(
                            value = newMilestoneDate,
                            onValueChange = { newMilestoneDate = it },
                            label = "Target date (YYYY-MM-DD)",
                            placeholder = "Optional",
                            modifier = Modifier.weight(1f),
                            testTag = "goal_add_milestone_date",
                        )
                        SecondaryBtn(
                            label = "Add",
                            enabled = newMilestoneTitle.trim().isNotEmpty(),
                            onClick = {
                                scope.launch {
                                    vm.addMilestone(goal.id, newMilestoneTitle, newMilestoneDate.trim().takeIf { it.isNotEmpty() })
                                    newMilestoneTitle = ""
                                    newMilestoneDate = ""
                                }
                            },
                            testTag = "goal_add_milestone_btn",
                        )
                    }
                }

                // Tasks under Goal
                SectionHeader("Tasks (${ownTasks.size})")
                LifeosCard {
                    ownTasks.forEach { t ->
                        val done = t.status == "completed"
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                IconButton(onClick = { scope.launch { if (done) vm.reopenTask(t) else vm.completeTask(t) } }) {
                                    Icon(
                                        imageVector = if (done) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                        contentDescription = "Toggle task ${t.title}",
                                        tint = if (done) c.accent else c.muted,
                                    )
                                }
                                Text(text = t.title, color = if (done) c.muted else c.text)
                            }
                            IconButton(onClick = { scope.launch { vm.deleteTask(t.id) } }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete task", tint = c.bad)
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        LifeosTextField(
                            value = newTaskTitle,
                            onValueChange = { newTaskTitle = it },
                            label = "Add action",
                            modifier = Modifier.weight(1f),
                            testTag = "goal_add_task_input",
                        )
                        SecondaryBtn(
                            label = "Add",
                            enabled = newTaskTitle.trim().isNotEmpty(),
                            onClick = {
                                scope.launch {
                                    vm.addTask(title = newTaskTitle, goalId = goal.id)
                                    newTaskTitle = ""
                                }
                            },
                            testTag = "goal_add_task_btn",
                        )
                    }
                }

                // Measured Evidence
                SectionHeader("Evidence & Measurements (${ownEvidence.size})")
                LifeosCard {
                    ownEvidence.take(5).forEach { ev ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                if (ev.value != null) {
                                    Text("${ev.value} ${ev.unit ?: goal.outcome?.unit.orEmpty()}", color = c.accent, style = MaterialTheme.typography.titleMedium)
                                }
                                ev.note?.let { Text(it, color = c.text, style = MaterialTheme.typography.bodyMedium) }
                            }
                            IconButton(onClick = { scope.launch { vm.deleteEvidence(ev) } }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete evidence", tint = c.bad)
                            }
                        }
                    }
                    LifeosTextField(
                        value = evValue,
                        onValueChange = { evValue = it },
                        label = "Measured value (${goal.outcome?.unit ?: "optional"})",
                        keyboardType = KeyboardType.Decimal,
                        testTag = "goal_evidence_value",
                    )
                    LifeosTextField(
                        value = evNote,
                        onValueChange = { evNote = it },
                        label = "Evidence note",
                        placeholder = "What changed or what did you verify?",
                        testTag = "goal_evidence_note",
                    )
                    SecondaryBtn(
                        label = "Log Evidence",
                        enabled = evValue.isNotBlank() || evNote.isNotBlank(),
                        onClick = {
                            scope.launch {
                                vm.addEvidence(goal.id, evNote, evValue.toDoubleOrNull())
                                evValue = ""
                                evNote = ""
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "goal_add_evidence_btn",
                    )
                }

                // Daily Check-in & Reminders
                SectionHeader("Daily Check-in & Reminders")
                LifeosCard {
                    MutedText("Check-in streak: $streak day(s) · Total check-ins: ${ownCheckins.size}")
                    LifeosTextField(
                        value = checkinNext,
                        onValueChange = { checkinNext = it },
                        label = "Today's check-in next action",
                        testTag = "goal_checkin_input",
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SecondaryBtn(
                            label = "On track",
                            onClick = { scope.launch { vm.saveCheckin(goal.id, "on_track", checkinNext); checkinNext = "" } },
                            modifier = Modifier.weight(1f),
                            testTag = "goal_checkin_ontrack",
                        )
                        SecondaryBtn(
                            label = "Behind",
                            onClick = { scope.launch { vm.saveCheckin(goal.id, "behind", checkinNext); checkinNext = "" } },
                            modifier = Modifier.weight(1f),
                            testTag = "goal_checkin_behind",
                        )
                    }

                    Spacer(Modifier.height(4.dp))
                    Eyebrow("Reminders (${ownReminders.size})")
                    ownReminders.forEach { r ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("${r.title} · ${r.repeat} (${r.fireAt.take(16)})", color = c.text)
                            IconButton(onClick = { scope.launch { vm.deleteReminder(r.id) } }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Cancel reminder", tint = c.bad)
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        LifeosTextField(
                            value = remHour,
                            onValueChange = { remHour = it },
                            label = "Hour (0-23)",
                            keyboardType = KeyboardType.Number,
                            modifier = Modifier.weight(1f),
                        )
                        FilterChipPill(
                            label = remRepeat,
                            selected = true,
                            onClick = { remRepeat = if (remRepeat == "daily") "weekly" else if (remRepeat == "weekly") "none" else "daily" },
                        )
                    }
                    SecondaryBtn(
                        label = "Schedule Notification Reminder",
                        icon = Icons.Outlined.NotificationsActive,
                        onClick = {
                            if (ReminderScheduler.hasNotificationPermission(context)) {
                                val h = remHour.toIntOrNull()?.coerceIn(0, 23) ?: 9
                                scope.launch { vm.addReminder(goal.title, goal.id, h, 0, remRepeat) }
                            } else {
                                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "goal_schedule_reminder_btn",
                    )
                }

                // AI Coach Goal Review
                LifeosCard {
                    Eyebrow("AI Goal Review")
                    if (aiReviewMsg != null) {
                        Text(aiReviewMsg ?: "", style = MaterialTheme.typography.bodyMedium, color = c.text)
                    }
                    SecondaryBtn(
                        label = "Ask Coach to review this goal",
                        onClick = {
                            scope.launch {
                                val res = vm.askCoach(
                                    prompt = "Review my goal \"${goal.title}\" (${burn.label}). Give me one concrete next step.",
                                    goalId = goal.id,
                                )
                                aiReviewMsg = when (res) {
                                    is GeminiClient.AskResult.Success -> res.text
                                    is GeminiClient.AskResult.Failure -> res.message
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "goal_ai_review_btn",
                    )
                }

                // Goal Status Transitions
                LifeosCard {
                    Eyebrow("Manage Goal State")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (goal.status == "active") {
                            PrimaryBtn(
                                label = "Complete Goal",
                                onClick = { showCompleteDialog = true },
                                modifier = Modifier.weight(1f),
                                testTag = "goal_complete_btn",
                            )
                            SecondaryBtn(
                                label = "Archive",
                                onClick = { scope.launch { vm.setGoalStatus(goal.id, "archived") } },
                                testTag = "goal_archive_btn",
                            )
                        } else {
                            PrimaryBtn(
                                label = "Reopen Goal",
                                onClick = { scope.launch { vm.setGoalStatus(goal.id, "active") } },
                                modifier = Modifier.weight(1f),
                                testTag = "goal_reopen_btn",
                            )
                        }
                    }
                    DangerBtn(
                        label = "Delete Goal",
                        onClick = { showDeleteConfirm = true },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "goal_delete_btn",
                    )
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    if (showDeleteConfirm) {
        LifeosConfirmDialog(
            title = "Delete Goal?",
            body = "Are you sure you want to permanently delete \"${goal.title}\"? Linked tasks will remain in Planner.",
            confirmLabel = "Delete",
            isDanger = true,
            confirmTestTag = "goal_delete_confirm_btn",
            onConfirm = {
                showDeleteConfirm = false
                scope.launch {
                    vm.deleteGoal(goal.id)
                    onBack()
                }
            },
            onDismiss = { showDeleteConfirm = false },
        )
    }

    if (showCompleteDialog) {
        GoalCompleteDialog(
            onDismiss = {
                showCompleteDialog = false
                completionError = null
            },
            error = completionError,
            onConfirm = { reason ->
                scope.launch {
                    val res = vm.completeGoal(goal.id, reason)
                    if (res.isSuccess) {
                        showCompleteDialog = false
                        completionError = null
                    } else {
                        completionError = "Please write brief evidence confirming the outcome was achieved."
                    }
                }
            },
        )
    }

    editingMilestone?.let { ms ->
        GoalMilestoneEditDialog(
            milestone = ms,
            onDismiss = { editingMilestone = null },
            onSave = { newTitle, newDate ->
                scope.launch { vm.updateMilestone(ms, newTitle, newDate) }
                editingMilestone = null
            },
        )
    }
}

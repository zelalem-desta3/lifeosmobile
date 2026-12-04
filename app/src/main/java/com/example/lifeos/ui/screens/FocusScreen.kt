package com.example.lifeos.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.lifeos.audio.SoundEngine
import com.example.lifeos.audio.SoundPreset
import com.example.lifeos.domain.CelebrationCategory
import com.example.lifeos.domain.dateKeyFromMillis
import com.example.lifeos.domain.todayDateKey
import com.example.lifeos.notifications.ReminderScheduler
import com.example.lifeos.timer.FocusTimerManager
import com.example.lifeos.ui.components.EmptyState
import com.example.lifeos.ui.components.Eyebrow
import com.example.lifeos.ui.components.FilterChipPill
import com.example.lifeos.ui.components.LifeosCard
import com.example.lifeos.ui.components.LifeosScrollScreen
import com.example.lifeos.ui.components.LifeosTextField
import com.example.lifeos.ui.components.LifeosTopBar
import com.example.lifeos.ui.components.MetricTile
import com.example.lifeos.ui.components.MutedText
import com.example.lifeos.ui.components.PrimaryBtn
import com.example.lifeos.ui.components.ProgressBar
import com.example.lifeos.ui.components.QuietBtn
import com.example.lifeos.ui.components.SecondaryBtn
import com.example.lifeos.ui.components.StatusPill
import com.example.lifeos.ui.navigation.Route
import com.example.lifeos.ui.theme.JetBrainsMonoFamily
import com.example.lifeos.ui.theme.LocalLifeosColors
import com.example.lifeos.ui.theme.LocalReducedMotion
import com.example.lifeos.ui.theme.tabular
import com.example.lifeos.ui.viewmodel.LifeosViewModel
import com.example.lifeos.domain.FocusRoomPreset
import com.example.lifeos.domain.LifeXFeatureFlag
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun FocusScreen(
    vm: LifeosViewModel,
    onNavigate: (Route) -> Unit,
    onBack: () -> Unit,
) {
    val c = LocalLifeosColors.current
    val reducedMotion = LocalReducedMotion.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val timerState by FocusTimerManager.state.collectAsStateWithLifecycle()
    val sessions by vm.focusSessions.collectAsStateWithLifecycle()
    val customPresets by vm.focusPresets.collectAsStateWithLifecycle()
    val goals by vm.goals.collectAsStateWithLifecycle()
    val audioPrefs by vm.audioPrefs.collectAsStateWithLifecycle()
    val featureFlags by vm.featureFlagsX.collectAsStateWithLifecycle()
    val roomConfig by vm.focusRoomConfig.collectAsStateWithLifecycle()
    val timeBlocks by vm.timeBlocks.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) { FocusTimerManager.syncFromDisk(context) }

    LaunchedEffect(timerState.justCompletedLabel) {
        val label = timerState.justCompletedLabel
        if (!label.isNullOrBlank()) {
            vm.evaluateAndTriggerCelebration(
                category = CelebrationCategory.FOCUS_COMPLETE,
                refId = label,
                title = "Focus Sprint Complete!",
                subtitle = "Logged \"$label\". Keep your winning streak going!",
            )
            FocusTimerManager.clearJustCompleted()
        }
    }

    val presets = listOf(15, 25, 50, 90, 120)
    var customMinutesText by remember(timerState.totalMinutes) { mutableStateOf(timerState.totalMinutes.toString()) }
    var intentionDraft by remember(timerState.intention) { mutableStateOf(timerState.intention) }
    var noteDraft by remember(timerState.note) { mutableStateOf(timerState.note) }
    var linkedGoalId by remember(timerState.linkedGoalId) { mutableStateOf(timerState.linkedGoalId) }

    val (validatedMins, validationError) = remember(customMinutesText) {
        FocusTimerManager.validateDurationInput(customMinutesText)
    }

    val totalSeconds = timerState.totalSeconds.coerceAtLeast(1)
    val progress = (1f - (timerState.remainingSeconds.toFloat() / totalSeconds.toFloat())).coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else 450),
        label = "focus_ring_progress",
    )
    val ringProgress = if (reducedMotion) progress else animatedProgress
    val hrs = timerState.remainingSeconds / 3600
    val mins = (timerState.remainingSeconds % 3600) / 60
    val secs = timerState.remainingSeconds % 60
    val clockDisplay = if (hrs > 0) "$hrs:${mins.toString().padStart(2, '0')}:${secs.toString().padStart(2, '0')}"
    else "${mins.toString().padStart(2, '0')}:${secs.toString().padStart(2, '0')}"

    val activeGoals = remember(goals) { goals.filter { it.status == "active" } }
    val todayKey = remember { todayDateKey() }
    val weekCutoff = remember { System.currentTimeMillis() - 7 * 86_400_000L }
    val focusTodayMins = remember(sessions, todayKey) {
        sessions.filter { (it.fields["date"] ?: dateKeyFromMillis(it.createdAt)) == todayKey }
            .sumOf { it.fields["minutes"]?.toIntOrNull() ?: 0 }
    }
    val focus7dMins = remember(sessions, weekCutoff) {
        sessions.filter { it.createdAt >= weekCutoff }.sumOf { it.fields["minutes"]?.toIntOrNull() ?: 0 }
    }
    val focusTotalMins = remember(sessions) { sessions.sumOf { it.fields["minutes"]?.toIntOrNull() ?: 0 } }
    val avgMins = if (sessions.isNotEmpty()) focusTotalMins / sessions.size else 0
    val openTodayBlocks = remember(timeBlocks, todayKey) {
        timeBlocks.filter { it.dateKey == todayKey && !it.completed }
    }
    var selectedBlockId by remember { mutableStateOf<String?>(null) }

    var hasNotifPerm by remember { mutableStateOf(ReminderScheduler.hasNotificationPermission(context)) }
    var ignoringBattery by remember { mutableStateOf(ReminderScheduler.isIgnoringBatteryOptimizations(context)) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasNotifPerm = ReminderScheduler.hasNotificationPermission(context)
                ignoringBattery = ReminderScheduler.isIgnoringBatteryOptimizations(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Scaffold(
        containerColor = c.bg,
        topBar = { LifeosTopBar(title = "Time & Focus", subtitle = "Deep work telemetry & soundscapes", onBack = onBack) },
    ) { padding ->
        LifeosScrollScreen(modifier = Modifier.fillMaxSize().padding(padding), maxContentWidth = 840.dp) {
            if (!hasNotifPerm || !ignoringBattery) {
                LifeosCard(accentBorder = c.warnLine, stripeColor = c.warn) {
                    Eyebrow("BACKGROUND RELIABILITY CHECK", color = c.warn)
                    MutedText(
                        buildString {
                            if (!hasNotifPerm) append("Notification permission is off. ")
                            if (!ignoringBattery) append("Battery optimization may pause long alarms or background sessions on some devices.")
                        },
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!hasNotifPerm) QuietBtn("Notification Center", icon = Icons.Outlined.NotificationsActive, onClick = { onNavigate(Route.NotificationCenter) }, testTag = "focus_open_notif_center")
                        if (!ignoringBattery) QuietBtn("Battery Settings", onClick = { ReminderScheduler.openBatteryOptimizationSettings(context) }, testTag = "focus_battery_settings")
                    }
                }
            }

            if (featureFlags.isEnabled(LifeXFeatureFlag.FOCUS_ROOMS)) {
                val activeRoom = roomConfig.preset
                LifeosCard(accentBorder = c.info, stripeColor = c.info, testTag = "focus_rooms_card") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Eyebrow("IMMERSIVE FOCUS ROOMS")
                        StatusPill("${activeRoom.defaultMinutes}m Preset", "info")
                    }
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FocusRoomPreset.entries.forEach { preset ->
                            FilterChipPill(
                                label = preset.title.substringBefore(" "),
                                selected = roomConfig.roomKey == preset.key,
                                onClick = {
                                    scope.launch {
                                        vm.saveFocusRoomConfig(roomConfig.copy(roomKey = preset.key))
                                        if (!timerState.isRunning) {
                                            customMinutesText = preset.defaultMinutes.toString()
                                            FocusTimerManager.setDurationMinutes(context, preset.defaultMinutes)
                                        }
                                        if (intentionDraft.isBlank()) {
                                            intentionDraft = preset.title
                                            FocusTimerManager.updateMeta(context, preset.title, noteDraft, linkedGoalId)
                                        }
                                        if (roomConfig.ambientCueEnabled) {
                                            SoundEngine.playPreset(
                                                context,
                                                if (preset == FocusRoomPreset.RESEARCH_SANCTUARY || preset == FocusRoomPreset.CALM_READING) SoundPreset.MEDITATION_BELL else SoundPreset.SOFT_CHIME,
                                            )
                                        }
                                    }
                                },
                                testTag = "focus_room_${preset.key}",
                            )
                        }
                    }
                    Text(activeRoom.title, style = MaterialTheme.typography.titleSmall, color = c.text)
                    MutedText("${activeRoom.subtitle} · ${activeRoom.soundDescription}")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChipPill(
                            label = if (roomConfig.ambientCueEnabled) "Acoustic Cue On" else "Acoustic Cue Off",
                            selected = roomConfig.ambientCueEnabled,
                            onClick = { scope.launch { vm.saveFocusRoomConfig(roomConfig.copy(ambientCueEnabled = !roomConfig.ambientCueEnabled)) } },
                            testTag = "focus_room_ambient_toggle",
                        )
                        FilterChipPill(
                            label = if (roomConfig.breathingPacerEnabled) "Breathing Pacer On" else "Breathing Pacer Off",
                            selected = roomConfig.breathingPacerEnabled,
                            onClick = { scope.launch { vm.saveFocusRoomConfig(roomConfig.copy(breathingPacerEnabled = !roomConfig.breathingPacerEnabled)) } },
                            testTag = "focus_room_breathing_toggle",
                        )
                    }
                }
            }

            LifeosCard(accentBorder = c.accent, stripeColor = c.accent, testTag = "focus_ultradian_card") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Eyebrow("90M ULTRADIAN PROTOCOL")
                        Text("90m Deep Work + 20m Recovery Cycle", style = MaterialTheme.typography.titleMedium, color = c.text)
                        MutedText("Matches human ultradian attention rhythm for sustained deep cognitive output.")
                    }
                    StatusPill("90m + 20m", "accent")
                }
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrimaryBtn(
                        label = "Launch 90m Ultradian",
                        icon = Icons.Outlined.PlayArrow,
                        onClick = {
                            if (!timerState.isRunning) {
                                customMinutesText = "90"
                                FocusTimerManager.setDurationMinutes(context, 90)
                                val nextIntention = intentionDraft.ifBlank { "90m Ultradian Deep Work" }
                                intentionDraft = nextIntention
                                FocusTimerManager.updateMeta(context, nextIntention, noteDraft, linkedGoalId)
                                FocusTimerManager.startOrResume(context)
                                vm.showMessage("Started 90m Ultradian Deep Work sprint.")
                            } else {
                                vm.showMessage("A focus timer is already running.")
                            }
                        },
                        testTag = "focus_ultradian_launch_btn",
                    )
                    SecondaryBtn(
                        label = "20m Recovery",
                        icon = Icons.Outlined.Timer,
                        onClick = {
                            if (!timerState.isRunning) {
                                customMinutesText = "20"
                                FocusTimerManager.setDurationMinutes(context, 20)
                                val nextIntention = "20m Ultradian Recovery"
                                intentionDraft = nextIntention
                                FocusTimerManager.updateMeta(context, nextIntention, noteDraft, null)
                                FocusTimerManager.startOrResume(context)
                            }
                        },
                        testTag = "focus_ultradian_recovery_btn",
                    )
                }
            }

            LifeosCard(accentBorder = c.accentDim, backgroundColor = c.focusBg, stripeColor = c.accent, elevated = true) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Eyebrow("PERSISTENT DEEP WORK TIMER")
                    StatusPill(
                        label = when {
                            timerState.isRunning -> "Running in background"
                            timerState.isPaused -> "Paused"
                            else -> "Ready"
                        },
                        tone = if (timerState.isRunning) "accent" else "info",
                    )
                }

                // Circular Focus Progress Ring Hero
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(204.dp)
                            .testTag("focus_progress_ring"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Canvas(modifier = Modifier.size(204.dp)) {
                            val strokeW = 12.dp.toPx()
                            val inset = strokeW / 2f + 4.dp.toPx()
                            val arcSize = Size(this.size.width - inset * 2, this.size.height - inset * 2)
                            drawArc(
                                color = c.surface2,
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                topLeft = Offset(inset, inset),
                                size = arcSize,
                                style = Stroke(width = strokeW, cap = StrokeCap.Round),
                            )
                            drawArc(
                                color = c.accent,
                                startAngle = -90f,
                                sweepAngle = ringProgress * 360f,
                                useCenter = false,
                                topLeft = Offset(inset, inset),
                                size = arcSize,
                                style = Stroke(width = strokeW, cap = StrokeCap.Round),
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = clockDisplay,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = if (hrs > 0) 32.sp else 42.sp,
                                style = MaterialTheme.typography.displayMedium.tabular(),
                                color = c.accent,
                            )
                            Text(
                                text = "${(progress * 100f).roundToInt()}% · ${timerState.totalMinutes}m block",
                                style = MaterialTheme.typography.labelSmall.tabular(),
                                color = c.muted,
                            )
                        }
                    }
                }

                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    presets.forEach { m ->
                        FilterChipPill("${m}m", timerState.totalMinutes == m, {
                            if (!timerState.isRunning) {
                                customMinutesText = m.toString()
                                FocusTimerManager.setDurationMinutes(context, m)
                            }
                        }, testTag = "focus_preset_$m")
                    }
                }

                if (customPresets.isNotEmpty()) {
                    Text("Saved Custom Presets", style = MaterialTheme.typography.labelMedium, color = c.sub)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        customPresets.forEach { cp ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                FilterChipPill("${cp.label} (${cp.minutes}m)", timerState.totalMinutes == cp.minutes, {
                                    if (!timerState.isRunning) {
                                        customMinutesText = cp.minutes.toString()
                                        FocusTimerManager.setDurationMinutes(context, cp.minutes)
                                    }
                                }, testTag = "focus_custom_preset_${cp.id}")
                                IconButton(onClick = { scope.launch { vm.deleteFocusPreset(cp.id) } }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete preset", tint = c.muted)
                                }
                            }
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    LifeosTextField(
                        value = customMinutesText,
                        onValueChange = { raw -> customMinutesText = raw.filter { it.isDigit() }.take(4) },
                        label = "Custom min (1–${FocusTimerManager.MAX_CUSTOM_MINUTES})",
                        keyboardType = KeyboardType.Number,
                        modifier = Modifier.weight(1f),
                        testTag = "focus_custom_min_input",
                    )
                    SecondaryBtn(
                        label = "Set",
                        enabled = !timerState.isRunning && validatedMins != null,
                        onClick = { validatedMins?.let { FocusTimerManager.setDurationMinutes(context, it) } },
                        testTag = "focus_custom_min_apply",
                    )
                    IconButton(
                        onClick = {
                            val m = validatedMins ?: timerState.totalMinutes
                            scope.launch {
                                vm.addFocusPreset(intentionDraft.ifBlank { "${m}m Block" }, m)
                                vm.showMessage("Saved ${m}m preset.")
                            }
                        },
                        enabled = validatedMins != null,
                        modifier = Modifier.testTag("focus_save_preset_btn"),
                    ) {
                        Icon(Icons.Outlined.BookmarkAdd, contentDescription = "Save preset", tint = c.accent)
                    }
                }
                if (validationError != null) {
                    Text(validationError, color = c.badText, style = MaterialTheme.typography.bodySmall)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SecondaryBtn("-5m", { FocusTimerManager.adjustRemainingMinutes(context, -5) }, testTag = "focus_minus5_btn")
                    SecondaryBtn("+5m", { FocusTimerManager.adjustRemainingMinutes(context, 5) }, testTag = "focus_plus5_btn")
                }

                ProgressBar(fraction = progress)
                MutedText("Timestamp-backed persistence survives backgrounding and app restarts without duplicate logs.")

                LifeosTextField(intentionDraft, { intentionDraft = it; FocusTimerManager.updateMeta(context, it, noteDraft, linkedGoalId) }, "Focus intention", placeholder = "What single outcome are you finishing?", testTag = "focus_title_input")
                LifeosTextField(noteDraft, { noteDraft = it; FocusTimerManager.updateMeta(context, intentionDraft, it, linkedGoalId) }, "Session notes (optional)", placeholder = "Key progress or blocker discovered", singleLine = false, minLines = 2, testTag = "focus_note_input")

                if (activeGoals.isNotEmpty()) {
                    Text("Link to goal (optional)", style = MaterialTheme.typography.labelMedium, color = c.sub)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChipPill("None", linkedGoalId == null, { linkedGoalId = null; FocusTimerManager.updateMeta(context, intentionDraft, noteDraft, null) }, testTag = "focus_goal_none")
                        activeGoals.take(8).forEach { g ->
                            FilterChipPill(g.title.take(22), linkedGoalId == g.id, { linkedGoalId = g.id; FocusTimerManager.updateMeta(context, intentionDraft, noteDraft, g.id) }, testTag = "focus_goal_${g.id}")
                        }
                    }
                }

                if (openTodayBlocks.isNotEmpty()) {
                    Text("Link today's Time Block (completes on Finish)", style = MaterialTheme.typography.labelMedium, color = c.sub)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChipPill("None", selectedBlockId == null, { selectedBlockId = null })
                        openTodayBlocks.forEach { blk ->
                            FilterChipPill(
                                label = "${blk.startHour.toString().padStart(2, '0')}:00 ${blk.title.take(18)}",
                                selected = selectedBlockId == blk.id,
                                onClick = {
                                    selectedBlockId = blk.id
                                    if (intentionDraft.isBlank()) {
                                        intentionDraft = blk.title
                                        FocusTimerManager.updateMeta(context, blk.title, noteDraft, blk.linkedGoalId ?: linkedGoalId)
                                    }
                                },
                                testTag = "focus_link_block_${blk.id}",
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrimaryBtn(
                        label = when {
                            timerState.isRunning -> "Pause"
                            timerState.isPaused -> "Resume"
                            else -> "Start"
                        },
                        icon = if (timerState.isRunning) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                        onClick = { if (timerState.isRunning) FocusTimerManager.pause(context) else FocusTimerManager.startOrResume(context) },
                        modifier = Modifier.weight(1f),
                        testTag = "focus_start_pause_btn",
                    )
                    SecondaryBtn("Reset", icon = Icons.Outlined.RestartAlt, onClick = { FocusTimerManager.reset(context) }, testTag = "focus_reset_btn")
                    SecondaryBtn(
                        label = "Finish",
                        icon = Icons.Outlined.CheckCircle,
                        onClick = {
                            val elapsedMins = ((timerState.totalSeconds - timerState.remainingSeconds) / 60).coerceAtLeast(1)
                            FocusTimerManager.finishAndLogNow(context)
                            selectedBlockId?.let { bid ->
                                openTodayBlocks.firstOrNull { it.id == bid }?.let { blk ->
                                    scope.launch { vm.completeTimeBlock(blk, elapsedMins) }
                                }
                                selectedBlockId = null
                            }
                        },
                        testTag = "focus_log_now_btn",
                    )
                }
            }

            // Focus Statistics Bento Card
            LifeosCard {
                Eyebrow("FOCUS STATISTICS")
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricTile("Today", "${focusTodayMins}m", accentColor = c.accent, modifier = Modifier.weight(1f))
                    MetricTile("7 Days", "${focus7dMins}m", accentColor = c.info, modifier = Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricTile("All Time", "${focusTotalMins}m", accentColor = c.warn, modifier = Modifier.weight(1f))
                    MetricTile("Avg (${sessions.size})", "${avgMins}m", accentColor = c.sub, modifier = Modifier.weight(1f))
                }
            }

            LifeosCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Eyebrow("COMPLETION SOUND")
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SecondaryBtn("Test", icon = Icons.Outlined.VolumeUp, onClick = { SoundEngine.playPreset(context, audioPrefs.focusSound, audioPrefs.customFocusUri) }, testTag = "focus_test_sound_btn")
                        QuietBtn("All Audio", onClick = { onNavigate(Route.NotificationCenter) }, testTag = "focus_sound_center_btn")
                    }
                }
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SoundPreset.entries.filter { it != SoundPreset.CUSTOM }.forEach { preset ->
                        FilterChipPill(preset.label, audioPrefs.focusSound == preset, {
                            vm.updateAudioPrefs { it.copy(focusSound = preset) }
                            SoundEngine.playPreset(context, preset, audioPrefs.customFocusUri)
                        }, testTag = "focus_sound_${preset.key}")
                    }
                }
            }

            Eyebrow("RECENT SESSIONS (${sessions.size})")
            val sorted = remember(sessions) { sessions.sortedByDescending { it.createdAt } }
            if (sorted.isEmpty()) {
                EmptyState("No focus sessions yet", "Pick a preset or enter custom minutes (1–1440) and protect uninterrupted attention.", Icons.Outlined.Timer)
            } else {
                sorted.forEach { rec ->
                    val goalName = rec.fields["goalId"]?.let { gid -> goals.firstOrNull { it.id == gid }?.title }
                    LifeosCard(testTag = "focus_history_${rec.id}") {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(rec.fields["title"] ?: "Focus Sprint", style = MaterialTheme.typography.titleMedium, color = c.text, modifier = Modifier.weight(1f))
                            StatusPill("${rec.fields["minutes"] ?: "25"} min", "accent")
                        }
                        if (goalName != null) MutedText("Goal: $goalName")
                        rec.fields["note"]?.takeIf { it.isNotBlank() }?.let { MutedText(it) }
                        MutedText(rec.fields["date"] ?: dateKeyFromMillis(rec.createdAt))
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}


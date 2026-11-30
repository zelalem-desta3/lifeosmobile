package com.example.lifeos.domain

import kotlinx.serialization.Serializable
import java.time.LocalDate
import kotlin.math.max
import kotlin.math.min

@Serializable
data class SchedulePreferences(
    val workStartHour: Int = 9,
    val workEndHour: Int = 17,
    val breakBufferMinutes: Int = 10,
    val maxDailyMinutes: Int = 360,
    val peakEnergyWindow: String = "morning", // morning | afternoon | evening
) {
    fun capacityMinutesPerDay(): Int {
        val window = ((workEndHour - workStartHour).coerceIn(1, 16)) * 60
        return min(window, maxDailyMinutes.coerceIn(60, 720))
    }
}

@Serializable
data class ScheduleSlot(
    val taskId: String,
    val title: String,
    val dateKey: String,
    val startHour: Int,
    val durationMinutes: Int,
    val priority: String,
    val reason: String,
    val isManualOverride: Boolean = false,
)

@Serializable
data class ScheduleConflict(
    val dateKey: String,
    val message: String,
    val severity: String = "warn", // warn | high
)

data class SmartSchedulePlan(
    val slots: List<ScheduleSlot>,
    val conflicts: List<ScheduleConflict>,
    val availableTodayMinutes: Int,
    val scheduledTodayMinutes: Int,
    val changesToApply: List<ScheduledTaskUpdate>,
)

data class ScheduledTaskUpdate(
    val taskId: String,
    val title: String,
    val newDueDate: String,
    val newStartHour: Int,
    val reason: String,
)

object SmartScheduler {
    private val PRIORITY_WEIGHT = mapOf("critical" to 0, "high" to 1, "medium" to 2, "low" to 3)

    fun buildSmartSchedule(
        tasks: List<TaskItem>,
        goals: List<Goal>,
        milestones: List<Milestone>,
        habits: List<Habit>,
        wellbeingSummary: WellbeingSummary,
        prefs: SchedulePreferences = SchedulePreferences(),
        today: LocalDate = LocalDate.now(),
        horizonDays: Int = 7,
    ): SmartSchedulePlan {
        val openTasks = tasks.filter { !isClosedTask(it) }
        val goalsById = goals.associateBy { it.id }
        val milestonesById = milestones.associateBy { it.id }

        // Adapt capacity conservatively when burnout risk is elevated
        val baseCap = prefs.capacityMinutesPerDay()
        val effectiveCap = if (wellbeingSummary.burnoutRisk) (baseCap * 0.70).toInt().coerceAtLeast(60) else baseCap

        // Respect manual schedule pins & already-slotted tasks first
        val manualOrPinned = openTasks.filter { it.isManualSchedule && !it.dueAt.isNullOrBlank() }
        val dayMinutesUsed = mutableMapOf<String, Int>()
        val dayHourBusy = mutableMapOf<String, MutableSet<Int>>()
        val slots = mutableListOf<ScheduleSlot>()
        val conflicts = mutableListOf<ScheduleConflict>()

        manualOrPinned.forEach { t ->
            val dk = t.dueAt?.take(10) ?: today.toString()
            val dur = (t.estimatedMinutes ?: 30).coerceIn(10, 240)
            val hr = (t.scheduledStartHour ?: prefs.workStartHour).coerceIn(0, 23)
            dayMinutesUsed[dk] = (dayMinutesUsed[dk] ?: 0) + dur
            val set = dayHourBusy.getOrPut(dk) { mutableSetOf() }
            if (!set.add(hr)) {
                conflicts.add(ScheduleConflict(dk, "Time slot conflict at ${hr.toString().padStart(2, '0')}:00 on $dk (${t.title}).", "high"))
            }
            slots.add(ScheduleSlot(t.id, t.title, dk, hr, dur, t.priority, "Pinned manually", isManualOverride = true))
        }

        // Factor due habits into busy minutes on each day of the horizon
        (0 until horizonDays).forEach { offset ->
            val d = today.plusDays(offset.toLong())
            val dk = d.toString()
            val habitMins = habits.filter { isHabitDueOnDate(it, d) }.sumOf {
                if (it.measurementMethod == "minutes") (it.target?.toInt() ?: 15) else 15
            }
            dayMinutesUsed[dk] = (dayMinutesUsed[dk] ?: 0) + habitMins
        }

        // Sort remaining unpinned tasks by overdue -> goal urgency -> priority -> incomplete milestone dependency
        val todayMillis = today.atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        val candidates = openTasks.filter { !it.isManualSchedule }.sortedWith { a, b ->
            val ao = if (isOverdue(a, todayMillis)) 0 else 1
            val bo = if (isOverdue(b, todayMillis)) 0 else 1
            if (ao != bo) return@sortedWith ao - bo
            val pa = PRIORITY_WEIGHT[a.priority] ?: 3
            val pb = PRIORITY_WEIGHT[b.priority] ?: 3
            if (pa != pb) return@sortedWith pa - pb
            val ga = goalsById[a.goalId]?.targetDate ?: "9999-12-31"
            val gb = goalsById[b.goalId]?.targetDate ?: "9999-12-31"
            if (ga != gb) return@sortedWith ga.compareTo(gb)
            val ma = milestonesById[a.milestoneId]?.targetDate ?: "9999-12-31"
            val mb = milestonesById[b.milestoneId]?.targetDate ?: "9999-12-31"
            ma.compareTo(mb)
        }

        val updates = mutableListOf<ScheduledTaskUpdate>()
        val energyHour = when (prefs.peakEnergyWindow) {
            "afternoon" -> max(prefs.workStartHour, 13)
            "evening" -> max(prefs.workStartHour, 17)
            else -> prefs.workStartHour
        }

        candidates.forEach { task ->
            val dur = (task.estimatedMinutes ?: 30).coerceIn(10, 240)
            val currentDue = task.dueAt?.take(10)
            val isDelayed = isOverdue(task, todayMillis) || currentDue == null
            var chosenDay = currentDue?.takeIf { !isDelayed && it >= today.toString() }
            if (chosenDay == null) {
                for (offset in 0 until horizonDays) {
                    val candKey = today.plusDays(offset.toLong()).toString()
                    val used = dayMinutesUsed[candKey] ?: 0
                    if (used + dur <= effectiveCap) {
                        chosenDay = candKey
                        break
                    }
                }
                if (chosenDay == null) {
                    chosenDay = today.plusDays((horizonDays - 1).toLong()).toString()
                    conflicts.add(ScheduleConflict(chosenDay, "Capacity exceeded when recovering \"${task.title}\"; consider deferring low-priority tasks."))
                }
            }

            val busyHours = dayHourBusy.getOrPut(chosenDay) { mutableSetOf() }
            val preferredRange = if (task.priority in listOf("critical", "high")) {
                (energyHour until prefs.workEndHour).toList() + (prefs.workStartHour until energyHour).toList()
            } else {
                (prefs.workStartHour until prefs.workEndHour).toList()
            }
            val freeHour = preferredRange.firstOrNull { it !in busyHours }
                ?: task.scheduledStartHour
                ?: prefs.workStartHour
            busyHours.add(freeHour)
            dayMinutesUsed[chosenDay] = (dayMinutesUsed[chosenDay] ?: 0) + dur + prefs.breakBufferMinutes

            val reason = buildString {
                if (isOverdue(task, todayMillis)) append("Overdue recovery · ")
                if (task.priority in listOf("critical", "high")) append("Matched to ${prefs.peakEnergyWindow} energy")
                else append("Balanced inside ${prefs.workStartHour}:00–${prefs.workEndHour}:00 window")
                if (wellbeingSummary.burnoutRisk) append(" (70% recovery cap)")
            }.trimEnd(' ', '·')

            slots.add(ScheduleSlot(task.id, task.title, chosenDay, freeHour, dur, task.priority, reason))
            if (task.dueAt?.take(10) != chosenDay || task.scheduledStartHour != freeHour) {
                updates.add(ScheduledTaskUpdate(task.id, task.title, chosenDay, freeHour, reason))
            }
        }

        val todayKey = today.toString()
        val usedToday = dayMinutesUsed[todayKey] ?: 0
        if (usedToday > effectiveCap) {
            conflicts.add(ScheduleConflict(todayKey, "Today is overbooked ($usedToday / $effectiveCap min available).", "high"))
        }

        return SmartSchedulePlan(
            slots = slots.sortedWith(compareBy({ it.dateKey }, { it.startHour })),
            conflicts = conflicts.distinctBy { it.dateKey + it.message },
            availableTodayMinutes = (effectiveCap - usedToday).coerceAtLeast(0),
            scheduledTodayMinutes = usedToday,
            changesToApply = updates,
        )
    }
}

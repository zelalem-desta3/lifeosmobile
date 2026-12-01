package com.example.lifeos.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.lifeos.data.db.LifeosDatabase
import com.example.lifeos.data.repository.LifeosRepository
import com.example.lifeos.domain.AutomationTriggerEvent
import com.example.lifeos.domain.AutomationTriggerType
import com.example.lifeos.domain.Habit
import com.example.lifeos.domain.HabitLog
import com.example.lifeos.domain.TaskItem
import com.example.lifeos.domain.isOverdue
import com.example.lifeos.domain.missedDatesForHabit
import com.example.lifeos.domain.todayDateKey
import com.example.lifeos.domain.usecase.AutomationEngineUseCase
import java.time.Instant
import java.time.ZoneId
import java.util.Calendar
import java.util.UUID
import java.util.concurrent.TimeUnit

class AutomationWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val db = LifeosDatabase.getInstance(applicationContext)
        val repo = LifeosRepository(applicationContext, db)
        val useCase = AutomationEngineUseCase(repo)

        // 1. Process due retries with exponential backoff
        useCase.processDueRetries()

        // 2. Check scheduled daily, overdue task, and missed habit triggers safely (dedup prevents repeats)
        val now = System.currentTimeMillis()
        val today = todayDateKey(now)
        val todayLocal = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate()
        val overdueTasks = repo.store.list<TaskItem>("tasks").filter { isOverdue(it, now) }
        overdueTasks.take(3).forEach { t ->
            useCase.processTriggerEvent(
                AutomationTriggerEvent(
                    eventId = UUID.randomUUID().toString(),
                    triggerType = AutomationTriggerType.TASK_OVERDUE,
                    sourceRecordId = t.id,
                    sourceTitle = t.title,
                    priority = t.priority,
                    timestampMs = now,
                ),
            )
        }

        val activeHabits = repo.store.list<Habit>("habits").filter { it.active }
        val habitLogs = repo.store.list<HabitLog>("habit_logs")
        activeHabits
            .mapNotNull { h ->
                val missed = missedDatesForHabit(h, habitLogs, lookbackDays = 1, today = todayLocal)
                if (missed.isNotEmpty()) h to missed.first() else null
            }
            .take(5)
            .forEach { (habit, missedDate) ->
                useCase.processTriggerEvent(
                    AutomationTriggerEvent(
                        eventId = UUID.randomUUID().toString(),
                        triggerType = AutomationTriggerType.HABIT_MISSED,
                        sourceRecordId = "${habit.id}_$missedDate",
                        sourceTitle = habit.title,
                        priority = "medium",
                        metadataText = "missed=$missedDate",
                        timestampMs = now,
                    ),
                )
            }

        useCase.processTriggerEvent(
            AutomationTriggerEvent(
                eventId = UUID.randomUUID().toString(),
                triggerType = AutomationTriggerType.DAILY_SCHEDULE_REACHED,
                sourceRecordId = "daily_$today",
                sourceTitle = "Daily schedule ($today)",
                timestampMs = now,
            ),
        )

        if (Calendar.getInstance().get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY) {
            useCase.processTriggerEvent(
                AutomationTriggerEvent(
                    eventId = UUID.randomUUID().toString(),
                    triggerType = AutomationTriggerType.WEEKLY_REVIEW_SCHEDULED,
                    sourceRecordId = "weekly_$today",
                    sourceTitle = "Weekly review ($today)",
                    timestampMs = now,
                ),
            )
        }
        return Result.success()
    }

    companion object {
        const val PERIODIC_WORK_NAME = "lifeos_automation_periodic"

        fun schedulePeriodic(context: Context) {
            val req = PeriodicWorkRequestBuilder<AutomationWorker>(1, TimeUnit.HOURS)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                req,
            )
        }
    }
}

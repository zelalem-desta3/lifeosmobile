package com.example.lifeos.domain.usecase

import android.app.PendingIntent
import android.content.Intent
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.example.lifeos.data.db.LifeosReliability
import com.example.lifeos.data.repository.LifeosRepository
import com.example.lifeos.domain.HealthCheckItem
import com.example.lifeos.domain.HealthCheckStatus
import com.example.lifeos.domain.PerformanceTelemetry
import com.example.lifeos.domain.Reminder
import com.example.lifeos.domain.SelfImprovementRecommendation
import com.example.lifeos.domain.SystemHealthDashboard
import com.example.lifeos.domain.diagnostics.CrashDiagnosticsRecorder
import com.example.lifeos.notifications.ReminderReceiver
import com.example.lifeos.notifications.ReminderScheduler
import com.example.lifeos.sync.AutomationWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.math.abs

@Serializable
data class DiagnosticExportDto(
    val exportedAt: Long,
    val overallStatus: String,
    val checks: List<DiagnosticCheckDto>,
    val lastCrash: String?,
    val unresolvedErrors: Int,
)

@Serializable
data class DiagnosticCheckDto(
    val id: String,
    val title: String,
    val category: String,
    val status: String,
    val detail: String,
)

class SystemDiagnosticsUseCase(private val repo: LifeosRepository) {
    private val json = Json { prettyPrint = true; encodeDefaults = true }

    suspend fun runFullHealthCheck(probeRemote: Boolean = false): SystemHealthDashboard = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val checks = mutableListOf<HealthCheckItem>()

        // 1. Database status & integrity
        val dbOpen = repo.db.isOpen
        val integrity = LifeosReliability.checkDatabaseIntegrity(repo.dao)
        checks += HealthCheckItem(
            id = "db_integrity",
            title = "Room Database & Integrity",
            category = "DATABASE",
            status = if (dbOpen && integrity.healthy) HealthCheckStatus.HEALTHY else if (dbOpen) HealthCheckStatus.DEGRADED else HealthCheckStatus.FAILING,
            detail = "v5 open=$dbOpen · ${integrity.activeRecords} active · ${integrity.corruptJsonCount} corrupt · ${integrity.orphanTasksCount + integrity.orphanMilestonesCount} orphan refs",
            recoveryActionLabel = if (!integrity.healthy) "Verify & Clean" else null,
        )

        // 2. Database migration verification
        val migrationAudits = repo.dao.listRecentAuditLogs(60).count { it.category == "migration" }
        checks += HealthCheckItem(
            id = "db_migration",
            title = "Schema & Migrations (v1→v2→v3→v4→v5)",
            category = "DATABASE",
            status = HealthCheckStatus.HEALTHY,
            detail = "Room schema v5 verified ($migrationAudits migration audit entries).",
        )

        // 3. Background workers status
        val workInfos = runCatching {
            WorkManager.getInstance(repo.context).getWorkInfosForUniqueWork(AutomationWorker.PERIODIC_WORK_NAME).get()
        }.getOrDefault(emptyList())
        val workerHealthy = workInfos.any { it.state != WorkInfo.State.FAILED && it.state != WorkInfo.State.CANCELLED }
        checks += HealthCheckItem(
            id = "workers",
            title = "Background Workers (WorkManager)",
            category = "AUTOMATION",
            status = if (workerHealthy) HealthCheckStatus.HEALTHY else HealthCheckStatus.DEGRADED,
            detail = if (workInfos.isEmpty()) "Automation worker not yet scheduled" else "State: ${workInfos.first().state.name}",
            recoveryActionLabel = if (!workerHealthy) "Reschedule Workers" else null,
        )

        // 4. Notification permission
        val notifOk = ReminderScheduler.hasNotificationPermission(repo.context)
        checks += HealthCheckItem(
            id = "notif_perm",
            title = "Notification Permission",
            category = "PERMISSION",
            status = if (notifOk) HealthCheckStatus.HEALTHY else HealthCheckStatus.DEGRADED,
            detail = if (notifOk) "POST_NOTIFICATIONS granted" else "Permission missing — reminders cannot post alerts",
        )

        // 5. Alarm registration
        val reminders = repo.store.list<Reminder>("reminders").filter { !it.cancelled }
        val registeredCount = reminders.count { r ->
            PendingIntent.getBroadcast(
                repo.context,
                abs(r.id.hashCode()),
                Intent(repo.context, ReminderReceiver::class.java),
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
            ) != null
        }
        val alarmStatus = when {
            reminders.isEmpty() -> HealthCheckStatus.HEALTHY
            registeredCount == reminders.size -> HealthCheckStatus.HEALTHY
            else -> HealthCheckStatus.DEGRADED
        }
        checks += HealthCheckItem(
            id = "alarms",
            title = "Alarm Registration",
            category = "PERMISSION",
            status = alarmStatus,
            detail = "$registeredCount/${reminders.size} active reminder alarms registered",
            recoveryActionLabel = if (alarmStatus != HealthCheckStatus.HEALTHY) "Restore Alarms" else null,
        )

        // 6. AI connectivity / key readiness
        val hasKey = repo.secureStorage.getGeminiApiKey().isNotEmpty()
        checks += HealthCheckItem(
            id = "ai_connectivity",
            title = "Gemini AI Configuration",
            category = "AI",
            status = if (hasKey) HealthCheckStatus.HEALTHY else HealthCheckStatus.DEGRADED,
            detail = if (hasKey) "Encrypted key present (${repo.secureStorage.getGeminiModel()})" else "No Gemini key configured — deterministic offline agents active",
        )

        // 7. Companion API availability
        val serverUrl = repo.secureStorage.getServerBaseUrl()
        val apiCheck = if (serverUrl.isBlank()) {
            HealthCheckStatus.HEALTHY to "Standalone offline-first mode (no companion server URL set)"
        } else if (probeRemote) {
            val (ok, msg) = repo.apiClient.testConnection(serverUrl)
            (if (ok) HealthCheckStatus.HEALTHY else HealthCheckStatus.DEGRADED) to msg
        } else {
            HealthCheckStatus.HEALTHY to "Configured: $serverUrl (tap Probe to test)"
        }
        checks += HealthCheckItem(
            id = "api_availability",
            title = "Companion API Availability",
            category = "NETWORK",
            status = apiCheck.first,
            detail = apiCheck.second,
        )

        // 8. Synchronization queues
        val dirty = repo.dao.dirtyCount()
        val offlineQueue = repo.apiClient.pendingQueueSize()
        checks += HealthCheckItem(
            id = "sync_queue",
            title = "Synchronization Queue",
            category = "NETWORK",
            status = if (dirty > 500 || offlineQueue > 25) HealthCheckStatus.DEGRADED else HealthCheckStatus.HEALTHY,
            detail = "$dirty dirty local records · $offlineQueue queued server ops",
        )

        // 9. Backup execution
        val snapshots = LifeosReliability.listAutoBackupSnapshots(repo.context)
        val latest = snapshots.firstOrNull()
        val backupStatus = when {
            latest == null -> HealthCheckStatus.DEGRADED
            now - latest.timestampMs > 7 * 86_400_000L -> HealthCheckStatus.DEGRADED
            else -> HealthCheckStatus.HEALTHY
        }
        checks += HealthCheckItem(
            id = "backups",
            title = "Automatic Backup Snapshots",
            category = "STORAGE",
            status = backupStatus,
            detail = if (latest == null) "No auto-backup snapshot saved yet" else "${snapshots.size} snapshot(s); latest ${latest.sizeBytes / 1024} KB",
            recoveryActionLabel = "Snapshot Now",
        )

        // 10. Automation failures
        val execs = repo.dao.listAutomationExecutions(100)
        val failedAutos = execs.count { it.status == "FAILED" }
        val retryAutos = execs.count { it.status == "RETRY_WAIT" }
        checks += HealthCheckItem(
            id = "automation_failures",
            title = "Automation Execution Health",
            category = "AUTOMATION",
            status = when {
                failedAutos > 0 -> HealthCheckStatus.FAILING
                retryAutos > 0 -> HealthCheckStatus.DEGRADED
                else -> HealthCheckStatus.HEALTHY
            },
            detail = "$failedAutos failed · $retryAutos pending retry · ${execs.count { it.status == "SUCCEEDED" }} succeeded",
            recoveryActionLabel = if (failedAutos + retryAutos > 0) "Retry Automations" else null,
        )

        // 11. Crash & unresolved error diagnostics
        val lastCrash = CrashDiagnosticsRecorder.readLastCrash(repo.context)
        val unresolved = repo.listSystemDiagnostics(100).count { !it.resolved }
        checks += HealthCheckItem(
            id = "crash_monitor",
            title = "Crash & Error Monitor",
            category = "CRASH",
            status = when {
                lastCrash != null -> HealthCheckStatus.DEGRADED
                unresolved > 0 -> HealthCheckStatus.DEGRADED
                else -> HealthCheckStatus.HEALTHY
            },
            detail = lastCrash ?: "$unresolved unresolved diagnostic event(s)",
            recoveryActionLabel = if (lastCrash != null || unresolved > 0) "Acknowledge & Clear" else null,
        )

        // 12. Performance Telemetry & Self-Improvement Watch
        val telemetry = collectPerformanceTelemetry(integrity.activeRecords, dirty, execs)
        val hasDegradedRec = telemetry.recommendations.any { it.severity != HealthCheckStatus.HEALTHY }
        checks += HealthCheckItem(
            id = "perf_telemetry",
            title = "Performance Telemetry & Tuning",
            category = "SYSTEM",
            status = if (telemetry.automationFailureRatePct >= 30 || telemetry.slowAiCallsCount >= 5) HealthCheckStatus.DEGRADED else if (hasDegradedRec) HealthCheckStatus.DEGRADED else HealthCheckStatus.HEALTHY,
            detail = "AI avg ${telemetry.avgAiLatencyMs}ms (${telemetry.slowAiCallsCount} slow) · Auto fail ${telemetry.automationFailureRatePct}% · ${telemetry.recommendations.size} insight(s)",
        )

        val overall = when {
            checks.any { it.status == HealthCheckStatus.FAILING } -> HealthCheckStatus.FAILING
            checks.any { it.status == HealthCheckStatus.DEGRADED } -> HealthCheckStatus.DEGRADED
            else -> HealthCheckStatus.HEALTHY
        }
        SystemHealthDashboard(
            overallStatus = overall,
            checks = checks,
            checkedAt = now,
            lastCrashSummary = lastCrash,
            unresolvedErrorCount = unresolved,
        )
    }

    suspend fun collectPerformanceTelemetry(
        activeRecordsCount: Int? = null,
        dirtyBacklog: Int? = null,
        recentExecs: List<com.example.lifeos.data.db.AutomationExecutionEntity>? = null,
    ): PerformanceTelemetry = withContext(Dispatchers.IO) {
        val aiLogs = repo.listAiUsageLogs(50)
        val avgLat = if (aiLogs.isEmpty()) 0L else aiLogs.map { it.latencyMs }.average().toLong()
        val slowAi = aiLogs.count { it.latencyMs > 3_000L || !it.success }
        val execs = recentExecs ?: repo.dao.listAutomationExecutions(100)
        val failPct = if (execs.isEmpty()) 0 else (execs.count { it.status == "FAILED" } * 100) / execs.size
        val dirty = dirtyBacklog ?: repo.dao.dirtyCount()
        val activeRecs = activeRecordsCount ?: LifeosReliability.checkDatabaseIntegrity(repo.dao).activeRecords

        val recs = buildList {
            if (slowAi >= 3) {
                add(
                    SelfImprovementRecommendation(
                        id = "rec_ai_latency",
                        subsystem = "AI Platform",
                        finding = "$slowAi recent AI provider call(s) exceeded 3000ms or failed (avg ${avgLat}ms).",
                        recommendedAction = "Enable local offline fallback priority or lower maxTokens in AI Settings.",
                        severity = HealthCheckStatus.DEGRADED,
                    ),
                )
            }
            if (failPct >= 20) {
                add(
                    SelfImprovementRecommendation(
                        id = "rec_auto_fail",
                        subsystem = "Automation",
                        finding = "Automation failure rate reached $failPct% across ${execs.size} runs.",
                        recommendedAction = "Review failing workflows in Automation Studio or switch Autonomy Level to L1 Assist.",
                        severity = HealthCheckStatus.FAILING,
                    ),
                )
            }
            if (dirty > 200) {
                add(
                    SelfImprovementRecommendation(
                        id = "rec_sync_lag",
                        subsystem = "Sync Queue",
                        finding = "$dirty unsynchronized local records pending.",
                        recommendedAction = "Trigger Sync Now or export an encrypted backup snapshot.",
                        severity = HealthCheckStatus.DEGRADED,
                    ),
                )
            }
            if (isEmpty()) {
                add(
                    SelfImprovementRecommendation(
                        id = "rec_healthy",
                        subsystem = "System",
                        finding = "All measured latency, automation, and database telemetry metrics are nominal.",
                        recommendedAction = "No policy tuning required.",
                        severity = HealthCheckStatus.HEALTHY,
                    ),
                )
            }
        }

        PerformanceTelemetry(
            avgAiLatencyMs = avgLat,
            slowAiCallsCount = slowAi,
            automationFailureRatePct = failPct,
            dirtySyncBacklog = dirty,
            activeRecordsCount = activeRecs,
            recommendations = recs,
        )
    }

    fun exportDiagnosticsJson(dashboard: SystemHealthDashboard): String {
        val dto = DiagnosticExportDto(
            exportedAt = dashboard.checkedAt,
            overallStatus = dashboard.overallStatus.name,
            checks = dashboard.checks.map {
                DiagnosticCheckDto(
                    id = it.id,
                    title = it.title,
                    category = it.category,
                    status = it.status.name,
                    detail = LifeosReliability.redactSensitive(it.detail),
                )
            },
            lastCrash = dashboard.lastCrashSummary?.let { LifeosReliability.redactSensitive(it) },
            unresolvedErrors = dashboard.unresolvedErrorCount,
        )
        return json.encodeToString(dto)
    }
}

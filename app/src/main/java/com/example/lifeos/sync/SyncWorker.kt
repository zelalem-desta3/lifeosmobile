package com.example.lifeos.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.lifeos.data.db.ConflictStrategy
import com.example.lifeos.data.db.LifeosDao
import com.example.lifeos.data.db.LifeosDatabase
import com.example.lifeos.data.db.LifeosReliability
import com.example.lifeos.data.db.MetaEntity
import com.example.lifeos.data.db.RecordEntity
import com.example.lifeos.data.remote.LifeosApiClient
import com.example.lifeos.data.security.SecureStorage
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import java.time.Instant
import java.util.concurrent.TimeUnit

data class SyncCycleSummary(
    val reachable: Boolean,
    val offlineOpsFlushed: Int,
    val pushed: Int,
    val totalDirty: Int,
    val pulled: Int,
    val conflictsResolved: Int,
    val conflictStrategy: ConflictStrategy,
    val message: String,
    val authenticated: Boolean = true,
    val pushFailed: Int = 0,
    val pullSucceeded: Boolean = true,
    val errorMessage: String? = null,
)

object SyncEngine {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun runSyncCycle(
        dao: LifeosDao,
        api: LifeosApiClient,
        strategyOverride: ConflictStrategy? = null,
        forceFullPull: Boolean = false,
    ): SyncCycleSummary {
        val strategyName = dao.getMeta("sync.conflict_strategy")
        val strategy = strategyOverride ?: runCatching {
            if (!strategyName.isNullOrBlank()) ConflictStrategy.valueOf(strategyName) else ConflictStrategy.NEWEST_WINS
        }.getOrDefault(ConflictStrategy.NEWEST_WINS)

        val (reachable, msg) = api.testConnection()
        if (!reachable) {
            LifeosReliability.logAudit(dao, "sync", "warn", "Sync deferred (server unreachable): $msg")
            return SyncCycleSummary(
                reachable = false,
                offlineOpsFlushed = 0,
                pushed = 0,
                totalDirty = dao.dirtyCount(),
                pulled = 0,
                conflictsResolved = 0,
                conflictStrategy = strategy,
                message = msg,
                pullSucceeded = false,
                errorMessage = msg,
            )
        }

        if (!api.hasActiveSession()) {
            val authMsg = "Sign in to your cloud account to sync & merge local records."
            return SyncCycleSummary(
                reachable = true,
                offlineOpsFlushed = 0,
                pushed = 0,
                totalDirty = dao.dirtyCount(),
                pulled = 0,
                conflictsResolved = 0,
                conflictStrategy = strategy,
                message = authMsg,
                authenticated = false,
                pullSucceeded = false,
                errorMessage = authMsg,
            )
        }

        // Detect first-time account link or account switch so existing local SQLite data merges cleanly
        val currentEmail = api.sessionEmail().trim().lowercase()
        val prevAccount = dao.getMeta("sync.last_account_email")?.trim()?.lowercase().orEmpty()
        val neverSyncedBefore = prevAccount.isBlank() && dao.getMeta("last_sync_pull_ms").isNullOrBlank()
        val accountChanged = (currentEmail.isNotBlank() && prevAccount != currentEmail) || neverSyncedBefore
        if (accountChanged) {
            dao.upsertMeta(MetaEntity("last_sync_pull_ms", "0"))
            dao.markAllSyncableRecordsDirty()
            if (currentEmail.isNotBlank()) {
                dao.upsertMeta(MetaEntity("sync.last_account_email", currentEmail))
            }
        }

        val flushedOps = api.flushOfflineQueue()

        // Step 1: Pull remote records BEFORE pushing so newer cloud items aren't blindly clobbered
        // and non-overlapping local + cloud items merge into a unified SQLite dataset.
        var pulled = 0
        var conflicts = 0
        var pullSucceeded = false
        var pullError: String? = null
        val lastPull = if (forceFullPull || accountChanged) 0L else dao.getMeta("last_sync_pull_ms")?.toLongOrNull() ?: 0L
        val pullRes = api.requestJson("GET", "/sync/pull?since=$lastPull")
        if (pullRes.isSuccess) {
            pullSucceeded = true
            val pullEl = pullRes.getOrNull()
            val items = when (pullEl) {
                is JsonArray -> pullEl
                is JsonObject -> (pullEl["records"] as? JsonArray)
                    ?: (pullEl["items"] as? JsonArray)
                    ?: (pullEl["changes"] as? JsonArray)
                    ?: emptyList()
                else -> emptyList()
            }
            val existingById = dao.listAllRaw().associateBy { it.id }
            val toUpsert = mutableListOf<RecordEntity>()
            val now = System.currentTimeMillis()
            for (el in items) {
                val obj = runCatching { el.jsonObject }.getOrNull() ?: continue
                val id = (obj["id"] as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() } ?: continue
                val col = (obj["collection"] as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() } ?: continue
                if (col == "vault") continue
                val remoteUpdated = parseEpochMillis(obj["updatedAt"] ?: obj["updated_at"]) ?: now
                val remoteCreated = parseEpochMillis(obj["createdAt"] ?: obj["created_at"])
                val remoteDeleted = parseEpochMillis(obj["deletedAt"] ?: obj["deleted_at"])
                val remoteRev = (obj["rev"] as? JsonPrimitive)?.content
                val dataEl = obj["data"] ?: continue
                val local = existingById[id]

                val acceptRemote = when {
                    local == null -> true
                    strategy == ConflictStrategy.KEEP_LOCAL && local.dirty == 1 -> {
                        conflicts++
                        false
                    }
                    strategy == ConflictStrategy.KEEP_LOCAL -> remoteUpdated > local.updatedAt
                    strategy == ConflictStrategy.OVERWRITE_LOCAL -> {
                        if (local.dirty == 1) conflicts++
                        true
                    }
                    else -> { // NEWEST_WINS
                        if (local.dirty == 1) {
                            conflicts++
                        }
                        remoteUpdated > local.updatedAt
                    }
                }
                if (acceptRemote) {
                    toUpsert.add(
                        RecordEntity(
                            id = id,
                            collection = col,
                            dataJson = dataEl.toString(),
                            createdAt = remoteCreated ?: local?.createdAt ?: remoteUpdated,
                            updatedAt = remoteUpdated,
                            deletedAt = remoteDeleted,
                            dirty = 0,
                            syncedAt = now,
                            rev = remoteRev,
                        ),
                    )
                }
            }
            if (toUpsert.isNotEmpty()) {
                dao.upsertRecordsTransactionally(toUpsert)
                pulled = toUpsert.size
            }
            dao.upsertMeta(MetaEntity("last_sync_pull_ms", now.toString()))
        } else {
            pullError = pullRes.exceptionOrNull()?.message ?: "Cloud pull failed."
        }

        // Step 2: Push all remaining dirty local SQLite records (local-only + local-winning conflicts)
        val dirtyRecords = dao.listAllRaw().filter { it.dirty == 1 && it.collection != "vault" }
        var pushed = 0
        var pushFailed = 0
        var lastPushError: String? = null
        for (rec in dirtyRecords) {
            val payloadMap = buildMap<String, kotlinx.serialization.json.JsonElement> {
                put("id", JsonPrimitive(rec.id))
                put("collection", JsonPrimitive(rec.collection))
                put("createdAt", JsonPrimitive(rec.createdAt))
                put("updatedAt", JsonPrimitive(rec.updatedAt))
                put("deletedAt", JsonPrimitive(rec.deletedAt))
                if (!rec.rev.isNullOrBlank()) put("rev", JsonPrimitive(rec.rev))
                put("data", runCatching { json.parseToJsonElement(rec.dataJson) }.getOrDefault(JsonObject(emptyMap())))
            }
            val payload = JsonObject(payloadMap).toString()
            val res = api.requestJson("POST", "/sync/push", payload)
            if (res.isSuccess) {
                val now = System.currentTimeMillis()
                dao.upsertRecord(
                    rec.copy(
                        dirty = 0,
                        syncedAt = now,
                        rev = (res.getOrNull()?.jsonObject?.get("rev") as? JsonPrimitive)?.content ?: rec.rev,
                    ),
                )
                pushed++
            } else {
                pushFailed++
                if (lastPushError == null) lastPushError = res.exceptionOrNull()?.message
            }
        }

        val combinedError = listOfNotNull(pullError, lastPushError).joinToString(" · ").takeIf { it.isNotBlank() }
        val summaryText = if (combinedError == null) {
            "Synced & merged ($strategy): queued $flushedOps, pushed $pushed/${dirtyRecords.size}, pulled $pulled, conflicts=$conflicts"
        } else {
            "Sync partial ($strategy): pushed $pushed/${dirtyRecords.size}, pulled $pulled — $combinedError"
        }
        LifeosReliability.logAudit(
            dao = dao,
            category = "sync",
            severity = if (combinedError == null) "info" else "warn",
            message = summaryText,
        )
        return SyncCycleSummary(
            reachable = true,
            offlineOpsFlushed = flushedOps,
            pushed = pushed,
            totalDirty = dirtyRecords.size,
            pulled = pulled,
            conflictsResolved = conflicts,
            conflictStrategy = strategy,
            message = summaryText,
            authenticated = true,
            pushFailed = pushFailed,
            pullSucceeded = pullSucceeded,
            errorMessage = combinedError,
        )
    }

    private fun parseEpochMillis(el: JsonElement?): Long? {
        val raw = (el as? JsonPrimitive)?.content?.trim()?.takeIf { it.isNotEmpty() && it != "null" } ?: return null
        return raw.toLongOrNull() ?: runCatching { Instant.parse(raw).toEpochMilli() }.getOrNull()
    }
}

class SyncWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val secure = SecureStorage(applicationContext)
        if (secure.getAccessToken().isEmpty() && secure.getRefreshToken().isEmpty()) {
            return Result.success()
        }
        val api = LifeosApiClient(applicationContext, secure)
        val dao = LifeosDatabase.getInstance(applicationContext).lifeosDao()
        val summary = SyncEngine.runSyncCycle(dao, api)
        if (!summary.authenticated) return Result.success()
        if (!summary.reachable || !summary.pullSucceeded || summary.pushFailed > 0) return Result.retry()
        return if (summary.pushed == summary.totalDirty || summary.totalDirty == 0) Result.success() else Result.retry()
    }

    companion object {
        private const val PERIODIC_WORK_NAME = "lifeos_periodic_sync"
        private const val ONE_TIME_WORK_NAME = "lifeos_immediate_sync"

        fun schedulePeriodic(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val req = PeriodicWorkRequestBuilder<SyncWorker>(6, TimeUnit.HOURS)
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                req,
            )
        }

        fun enqueueNow(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val req = OneTimeWorkRequestBuilder<SyncWorker>()
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                ONE_TIME_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                req,
            )
        }
    }
}

class AutoBackupWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val dao = LifeosDatabase.getInstance(applicationContext).lifeosDao()
        LifeosReliability.createAutoBackupSnapshot(applicationContext, com.example.lifeos.data.db.LifeosStore(dao))
        return Result.success()
    }

    companion object {
        private const val PERIODIC_BACKUP_NAME = "lifeos_periodic_autobackup"

        fun scheduleDaily(context: Context) {
            val req = PeriodicWorkRequestBuilder<AutoBackupWorker>(24, TimeUnit.HOURS)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                PERIODIC_BACKUP_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                req,
            )
        }
    }
}

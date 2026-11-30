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
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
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
)

object SyncEngine {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun runSyncCycle(
        dao: LifeosDao,
        api: LifeosApiClient,
        strategyOverride: ConflictStrategy? = null,
    ): SyncCycleSummary {
        val strategyName = dao.getMeta("sync.conflict_strategy")
        val strategy = strategyOverride ?: runCatching {
            if (!strategyName.isNullOrBlank()) ConflictStrategy.valueOf(strategyName) else ConflictStrategy.NEWEST_WINS
        }.getOrDefault(ConflictStrategy.NEWEST_WINS)

        val (reachable, msg) = api.testConnection()
        if (!reachable) {
            LifeosReliability.logAudit(dao, "sync", "warn", "Sync deferred (server unreachable): $msg")
            return SyncCycleSummary(false, 0, 0, dao.dirtyCount(), 0, 0, strategy, msg)
        }

        val flushedOps = api.flushOfflineQueue()

        val dirtyRecords = dao.listAllRaw().filter { it.dirty == 1 }
        var pushed = 0
        for (rec in dirtyRecords) {
            val payload = JsonObject(
                mapOf(
                    "id" to JsonPrimitive(rec.id),
                    "collection" to JsonPrimitive(rec.collection),
                    "updatedAt" to JsonPrimitive(rec.updatedAt),
                    "deletedAt" to JsonPrimitive(rec.deletedAt),
                    "data" to runCatching { json.parseToJsonElement(rec.dataJson) }.getOrDefault(JsonObject(emptyMap())),
                ),
            ).toString()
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
            }
        }

        var pulled = 0
        var conflicts = 0
        val lastPull = dao.getMeta("last_sync_pull_ms")?.toLongOrNull() ?: 0L
        val pullRes = api.requestJson("GET", "/sync/pull?since=$lastPull")
        if (pullRes.isSuccess) {
            val root = pullRes.getOrNull()?.jsonObject
            val items = (root?.get("records") as? JsonArray).orEmpty()
            val existingById = dao.listAllRaw().associateBy { it.id }
            val toUpsert = mutableListOf<RecordEntity>()
            val now = System.currentTimeMillis()
            for (el in items) {
                val obj = runCatching { el.jsonObject }.getOrNull() ?: continue
                val id = (obj["id"] as? JsonPrimitive)?.content ?: continue
                val col = (obj["collection"] as? JsonPrimitive)?.content ?: continue
                val remoteUpdated = (obj["updatedAt"] as? JsonPrimitive)?.content?.toLongOrNull() ?: now
                val remoteDeleted = (obj["deletedAt"] as? JsonPrimitive)?.content?.toLongOrNull()
                val remoteRev = (obj["rev"] as? JsonPrimitive)?.content
                val dataEl = obj["data"] ?: continue
                val local = existingById[id]

                val acceptRemote = when {
                    local == null -> true
                    strategy == ConflictStrategy.KEEP_LOCAL && local.dirty == 1 -> {
                        conflicts++
                        false
                    }
                    strategy == ConflictStrategy.OVERWRITE_LOCAL -> {
                        if (local.dirty == 1) conflicts++
                        true
                    }
                    else -> { // NEWEST_WINS
                        if (local.dirty == 1) {
                            conflicts++
                            remoteUpdated > local.updatedAt
                        } else {
                            remoteUpdated > local.updatedAt
                        }
                    }
                }
                if (acceptRemote) {
                    toUpsert.add(
                        RecordEntity(
                            id = id,
                            collection = col,
                            dataJson = dataEl.toString(),
                            createdAt = (obj["createdAt"] as? JsonPrimitive)?.content?.toLongOrNull() ?: local?.createdAt ?: remoteUpdated,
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
        }

        val summaryText = "Sync finished ($strategy): queued $flushedOps, pushed $pushed/${dirtyRecords.size}, pulled $pulled, conflicts resolved=$conflicts"
        LifeosReliability.logAudit(dao = dao, category = "sync", severity = "info", message = summaryText)
        return SyncCycleSummary(true, flushedOps, pushed, dirtyRecords.size, pulled, conflicts, strategy, summaryText)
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
        if (!summary.reachable) return Result.retry()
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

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
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val restCollectionMappings: List<Pair<String, List<String>>> = listOf(
        "goals" to listOf("/goals"),
        "tasks" to listOf("/planner/tasks", "/tasks"),
        "habits" to listOf("/habits"),
        "decisions" to listOf("/decisions"),
        "questionnaires" to listOf("/questionnaires/submissions"),
        "coach_messages" to listOf("/coach/history"),
    )

    suspend fun runSyncCycle(
        dao: LifeosDao,
        api: LifeosApiClient,
        strategyOverride: ConflictStrategy? = null,
        forceFullPull: Boolean = false,
    ): SyncCycleSummary {
        // Default to Two-Way Merge (NEWEST_WINS) for cloud sync so both local and cloud records
        // stay merged & copied both places instead of getting blocked by Keep Local / Overwrite Local.
        val strategy = strategyOverride ?: ConflictStrategy.NEWEST_WINS

        val (reachable, msg) = api.testConnection()
        val onlyHealthEndpointMismatch = !reachable && msg.startsWith("The server answered")
        if (!reachable && !onlyHealthEndpointMismatch) {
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
        val lastPull = if (forceFullPull || accountChanged) 0L else dao.getMeta("last_sync_pull_ms")?.toLongOrNull() ?: 0L

        // Step 1: Try standard /sync/pull?since=...
        val pullResp = api.requestJsonDetailed("GET", "/sync/pull?since=$lastPull")
        if (pullResp.result.isSuccess) {
            val pulledRecords = extractPulledRecords(pullResp.result.getOrNull())
            val (pulled, pullConflicts) = mergePulledIntoLocal(dao, pulledRecords, strategy)
            val now = System.currentTimeMillis()
            dao.upsertMeta(MetaEntity("last_sync_pull_ms", now.toString()))

            val pushOutcome = pushDirtyRecords(dao, api, strategy, pulled, pullConflicts, flushedOps)
            return buildFinalSummary(
                dao = dao,
                strategy = strategy,
                flushedOps = flushedOps,
                pushed = pushOutcome.pushed,
                totalDirty = pushOutcome.totalDirty,
                pulled = pushOutcome.pulled,
                conflicts = pushOutcome.conflicts,
                pushFailed = pushOutcome.pushFailed,
                pullSucceeded = true,
                errorMessage = pushOutcome.errorMessage,
                modeLabel = null,
            )
        }

        // Step 2: If /sync/pull isn't mounted on this server (404/405/501), try unified POST /sync
        if (pullResp.statusCode in setOf(404, 405, 501)) {
            val dirtyBeforeUnified = dao.listAllRaw().filter { it.dirty == 1 && it.collection != "vault" }
            val unifiedBody = JsonObject(
                mapOf(
                    "since" to JsonPrimitive(lastPull),
                    "records" to JsonArray(dirtyBeforeUnified.map { buildRecordPushJson(it) }),
                ),
            ).toString()
            val unifiedResp = api.requestJsonDetailed("POST", "/sync", unifiedBody)
            if (unifiedResp.result.isSuccess) {
                val now = System.currentTimeMillis()
                val pulledRecords = extractPulledRecords(unifiedResp.result.getOrNull())
                val (pulled, conflicts) = mergePulledIntoLocal(dao, pulledRecords, strategy)
                dirtyBeforeUnified.forEach { rec ->
                    dao.upsertRecord(rec.copy(dirty = 0, syncedAt = now))
                }
                dao.upsertMeta(MetaEntity("last_sync_pull_ms", now.toString()))
                return buildFinalSummary(
                    dao = dao,
                    strategy = strategy,
                    flushedOps = flushedOps,
                    pushed = dirtyBeforeUnified.size,
                    totalDirty = dirtyBeforeUnified.size,
                    pulled = pulled,
                    conflicts = conflicts,
                    pushFailed = 0,
                    pullSucceeded = true,
                    errorMessage = null,
                    modeLabel = "unified sync",
                )
            }

            // Step 3: Companion server exposes REST endpoints (/goals, /planner/tasks, /habits, /decisions, etc.)
            if (unifiedResp.statusCode in setOf(404, 405, 501)) {
                return runRestCollectionMerge(dao, api, strategy, flushedOps)
            }
            if (unifiedResp.statusCode == 0) {
                return buildUnreachableSummary(dao, strategy, msg)
            }
        }

        if (pullResp.statusCode == 0) {
            return buildUnreachableSummary(dao, strategy, msg)
        }

        val err = pullResp.result.exceptionOrNull()?.message ?: "Could not sync with server."
        return buildFinalSummary(
            dao = dao,
            strategy = strategy,
            flushedOps = flushedOps,
            pushed = 0,
            totalDirty = dao.dirtyCount(),
            pulled = 0,
            conflicts = 0,
            pushFailed = 0,
            pullSucceeded = false,
            errorMessage = err,
            modeLabel = null,
        )
    }

    private suspend fun buildUnreachableSummary(
        dao: LifeosDao,
        strategy: ConflictStrategy,
        msg: String,
    ): SyncCycleSummary {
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

    private data class PushOutcome(
        val pushed: Int,
        val totalDirty: Int,
        val pushedFailedIds: Set<String>,
        val pushFailed: Int,
        val pulled: Int,
        val conflicts: Int,
        val errorMessage: String?,
    )

    private suspend fun pushDirtyRecords(
        dao: LifeosDao,
        api: LifeosApiClient,
        strategy: ConflictStrategy,
        initialPulled: Int,
        initialConflicts: Int,
        flushedOps: Int,
    ): PushOutcome {
        val dirtyRecords = dao.listAllRaw().filter { it.dirty == 1 && it.collection != "vault" }
        if (dirtyRecords.isEmpty()) {
            return PushOutcome(0, 0, emptySet(), 0, initialPulled, initialConflicts, null)
        }
        var pushed = 0
        var pushFailed = 0
        val failedIds = mutableSetOf<String>()
        var lastPushError: String? = null
        var useBatchMode = false
        var endpointMissing = false

        for (rec in dirtyRecords) {
            if (useBatchMode || endpointMissing) break
            val payload = buildRecordPushJson(rec).toString()
            val res = api.requestJsonDetailed("POST", "/sync/push", payload)
            if (res.result.isSuccess) {
                val now = System.currentTimeMillis()
                dao.upsertRecord(
                    rec.copy(
                        dirty = 0,
                        syncedAt = now,
                        rev = (res.result.getOrNull() as? JsonObject)?.get("rev")?.let { (it as? JsonPrimitive)?.content } ?: rec.rev,
                    ),
                )
                pushed++
            } else if (res.statusCode in setOf(400, 422) && pushed == 0) {
                // Server may require batch format: { "records": [...] }
                useBatchMode = true
                break
            } else if (res.statusCode in setOf(404, 405, 501) && pushed == 0) {
                endpointMissing = true
                break
            } else {
                pushFailed++
                failedIds += rec.id
                if (lastPushError == null) lastPushError = res.result.exceptionOrNull()?.message
            }
        }

        if (useBatchMode) {
            val batchPayload = JsonObject(
                mapOf("records" to JsonArray(dirtyRecords.map { buildRecordPushJson(it) })),
            ).toString()
            val batchRes = api.requestJsonDetailed("POST", "/sync/push", batchPayload)
            if (batchRes.result.isSuccess) {
                val now = System.currentTimeMillis()
                dirtyRecords.forEach { rec ->
                    dao.upsertRecord(rec.copy(dirty = 0, syncedAt = now))
                }
                pushed = dirtyRecords.size
            } else if (batchRes.statusCode in setOf(404, 405, 501)) {
                endpointMissing = true
            } else {
                pushFailed = dirtyRecords.size
                lastPushError = batchRes.result.exceptionOrNull()?.message
            }
        }

        if (endpointMissing) {
            val restOutcome = pushDirtyViaRestEndpoints(dao, api, dirtyRecords)
            return PushOutcome(
                pushed = restOutcome.first,
                totalDirty = dirtyRecords.size,
                pushedFailedIds = emptySet(),
                pushFailed = restOutcome.second,
                pulled = initialPulled,
                conflicts = initialConflicts,
                errorMessage = restOutcome.third,
            )
        }

        return PushOutcome(pushed, dirtyRecords.size, failedIds, pushFailed, initialPulled, initialConflicts, lastPushError)
    }

    private suspend fun pushDirtyViaRestEndpoints(
        dao: LifeosDao,
        api: LifeosApiClient,
        dirtyRecords: List<RecordEntity>,
    ): Triple<Int, Int, String?> {
        var pushed = 0
        var failed = 0
        var lastError: String? = null
        val mapByCollection = restCollectionMappings.toMap()
        val resolvedPaths = mutableMapOf<String, String?>()

        for (rec in dirtyRecords) {
            if (rec.deletedAt != null) continue
            val candidates = mapByCollection[rec.collection] ?: continue
            val endpoint = resolvedPaths.getOrPut(rec.collection) {
                candidates.firstOrNull { path ->
                    val probe = api.requestJsonDetailed("GET", path)
                    probe.statusCode !in setOf(404, 405, 501)
                }
            } ?: continue

            val payload = buildRestItemPayload(rec)
            val postRes = api.requestJsonDetailed("POST", endpoint, payload)
            if (postRes.result.isSuccess) {
                val now = System.currentTimeMillis()
                val remoteId = (postRes.result.getOrNull() as? JsonObject)?.let {
                    ((it["id"] ?: it["_id"]) as? JsonPrimitive)?.content
                }
                dao.upsertRecord(rec.copy(dirty = 0, syncedAt = now, rev = remoteId ?: rec.rev))
                pushed++
            } else if (postRes.statusCode !in setOf(404, 405, 501)) {
                failed++
                if (lastError == null) lastError = postRes.result.exceptionOrNull()?.message
            }
        }
        return Triple(pushed, failed, lastError)
    }

    private suspend fun runRestCollectionMerge(
        dao: LifeosDao,
        api: LifeosApiClient,
        strategy: ConflictStrategy,
        flushedOps: Int,
    ): SyncCycleSummary {
        var pulled = 0
        var pushed = 0
        var conflicts = 0
        var pushFailed = 0
        var totalEligibleDirty = 0
        var anyEndpointResponded = false
        var hardError: String? = null
        val now = System.currentTimeMillis()

        for ((collection, paths) in restCollectionMappings) {
            var activePath: String? = null
            var getOutcome: LifeosApiClient.DetailedHttpResponse? = null
            for (p in paths) {
                val resp = api.requestJsonDetailed("GET", p)
                if (resp.statusCode in setOf(404, 405, 501)) continue
                activePath = p
                getOutcome = resp
                break
            }
            if (activePath == null || getOutcome == null) continue

            if (!getOutcome.result.isSuccess) {
                if (getOutcome.statusCode in setOf(401, 403, 0) && hardError == null) {
                    hardError = getOutcome.result.exceptionOrNull()?.message ?: "Sync error (${getOutcome.statusCode})"
                }
                continue
            }

            anyEndpointResponded = true
            val pulledItems = extractPulledRecords(getOutcome.result.getOrNull(), defaultCollection = collection)
            val existingInCol = dao.listAllRaw().filter { it.collection == collection }
            val existingById = existingInCol.associateBy { it.id }
            val existingByClientId = existingInCol.mapNotNull { rec ->
                val cid = extractJsonString(rec.dataJson, "clientId") ?: rec.rev
                cid?.let { it to rec }
            }.toMap()
            val existingByFingerprint = existingInCol.mapNotNull { rec ->
                recordFingerprint(collection, rec.dataJson)?.let { fp -> fp to rec }
            }.toMap()

            val toUpsert = mutableListOf<RecordEntity>()
            val matchedLocalIds = mutableSetOf<String>()

            for (item in pulledItems) {
                val remoteClientId = (item.dataObj["clientId"] as? JsonPrimitive)?.content
                val local = existingById[item.id]
                    ?: remoteClientId?.let { existingById[it] }
                    ?: existingByClientId[item.id]
                    ?: recordFingerprint(collection, item.dataObj.toString())?.let { existingByFingerprint[it] }

                if (local != null) {
                    matchedLocalIds += local.id
                    if (item.updatedAt > local.updatedAt && local.dirty == 0) {
                        val merged = mergeJsonNonDestructively(item.dataObj, local.dataJson)
                        toUpsert.add(
                            local.copy(
                                dataJson = merged.toString(),
                                updatedAt = item.updatedAt,
                                deletedAt = item.deletedAt,
                                dirty = 0,
                                syncedAt = now,
                                rev = item.rev ?: item.id,
                            ),
                        )
                        pulled++
                        conflicts++
                    } else if (local.dirty == 1) {
                        conflicts++
                        if (strategy == ConflictStrategy.OVERWRITE_LOCAL ||
                            (strategy == ConflictStrategy.NEWEST_WINS && item.updatedAt > local.updatedAt)
                        ) {
                            val merged = mergeJsonNonDestructively(item.dataObj, local.dataJson)
                            toUpsert.add(
                                local.copy(
                                    dataJson = merged.toString(),
                                    updatedAt = item.updatedAt,
                                    deletedAt = item.deletedAt,
                                    dirty = 0,
                                    syncedAt = now,
                                    rev = item.rev ?: item.id,
                                ),
                            )
                            pulled++
                        }
                    }
                } else {
                    toUpsert.add(
                        RecordEntity(
                            id = item.id,
                            collection = collection,
                            dataJson = item.dataObj.toString(),
                            createdAt = item.createdAt ?: item.updatedAt,
                            updatedAt = item.updatedAt,
                            deletedAt = item.deletedAt,
                            dirty = 0,
                            syncedAt = now,
                            rev = item.rev ?: item.id,
                        ),
                    )
                    pulled++
                }
            }

            if (toUpsert.isNotEmpty()) {
                dao.upsertRecordsTransactionally(toUpsert)
            }

            val updatedIds = toUpsert.filter { it.dirty == 0 }.map { it.id }.toSet()
            val localToPush = dao.listAllRaw().filter {
                it.collection == collection && it.deletedAt == null && it.dirty == 1 && it.id !in updatedIds
            }
            totalEligibleDirty += localToPush.size
            for (rec in localToPush) {
                // If already matched by fingerprint on server, mark synced without duplicating
                val alreadyOnServer = rec.id in matchedLocalIds && rec.syncedAt != null
                if (alreadyOnServer) {
                    dao.upsertRecord(rec.copy(dirty = 0, syncedAt = now))
                    continue
                }
                val postRes = api.requestJsonDetailed("POST", activePath, buildRestItemPayload(rec))
                if (postRes.result.isSuccess) {
                    val remoteId = (postRes.result.getOrNull() as? JsonObject)?.let {
                        ((it["id"] ?: it["_id"]) as? JsonPrimitive)?.content
                    }
                    dao.upsertRecord(rec.copy(dirty = 0, syncedAt = now, rev = remoteId ?: rec.rev))
                    pushed++
                } else {
                    pushFailed++
                    if (hardError == null) hardError = postRes.result.exceptionOrNull()?.message
                }
            }
        }

        if (!anyEndpointResponded && hardError == null) {
            return SyncCycleSummary(
                reachable = true,
                offlineOpsFlushed = flushedOps,
                pushed = 0,
                totalDirty = dao.dirtyCount(),
                pulled = 0,
                conflictsResolved = 0,
                conflictStrategy = strategy,
                message = "Signed in. This server does not expose sync endpoints yet; local SQLite data is kept safely on device.",
                authenticated = true,
                pushFailed = 0,
                pullSucceeded = true,
                errorMessage = null,
            )
        }

        dao.upsertMeta(MetaEntity("last_sync_pull_ms", now.toString()))
        return buildFinalSummary(
            dao = dao,
            strategy = strategy,
            flushedOps = flushedOps,
            pushed = pushed,
            totalDirty = totalEligibleDirty,
            pulled = pulled,
            conflicts = conflicts,
            pushFailed = pushFailed,
            pullSucceeded = hardError == null,
            errorMessage = hardError,
            modeLabel = "two-way sync",
        )
    }

    private data class PulledRecord(
        val id: String,
        val collection: String,
        val createdAt: Long?,
        val updatedAt: Long,
        val deletedAt: Long?,
        val rev: String?,
        val dataObj: JsonObject,
    )

    private fun extractPulledRecords(el: JsonElement?, defaultCollection: String? = null): List<PulledRecord> {
        if (el == null) return emptyList()
        val now = System.currentTimeMillis()
        val out = mutableListOf<PulledRecord>()

        fun parseItem(item: JsonElement, fallbackCollection: String?) {
            val obj = runCatching { item.jsonObject }.getOrNull() ?: return
            val rawData = (obj["data"] as? JsonObject) ?: (obj["payload"] as? JsonObject) ?: obj
            val id = ((obj["id"] ?: obj["_id"] ?: obj["recordId"] ?: rawData["id"] ?: rawData["_id"]) as? JsonPrimitive)
                ?.content?.takeIf { it.isNotBlank() } ?: return
            val col = ((obj["collection"] ?: obj["collectionName"] ?: obj["type"]) as? JsonPrimitive)
                ?.content?.takeIf { it.isNotBlank() } ?: fallbackCollection ?: return
            if (col == "vault") return
            val remoteUpdated = parseEpochMillis(obj["updatedAt"] ?: obj["updated_at"] ?: rawData["updatedAt"] ?: rawData["updated_at"]) ?: now
            val remoteCreated = parseEpochMillis(obj["createdAt"] ?: obj["created_at"] ?: rawData["createdAt"] ?: rawData["created_at"])
            val remoteDeleted = parseEpochMillis(obj["deletedAt"] ?: obj["deleted_at"] ?: rawData["deletedAt"] ?: rawData["deleted_at"])
            val remoteRev = ((obj["rev"] ?: rawData["rev"]) as? JsonPrimitive)?.content
            val cleanedMap = rawData.toMutableMap().apply {
                if (!containsKey("id")) put("id", JsonPrimitive(id))
            }
            out += PulledRecord(
                id = id,
                collection = col,
                createdAt = remoteCreated,
                updatedAt = remoteUpdated,
                deletedAt = remoteDeleted,
                rev = remoteRev,
                dataObj = JsonObject(cleanedMap),
            )
        }

        when (el) {
            is JsonArray -> el.forEach { parseItem(it, defaultCollection) }
            is JsonObject -> {
                val listKeys = listOf("records", "items", "changes", "documents", "goals", "tasks", "habits", "decisions", "submissions", "messages")
                val directArray = listKeys.firstNotNullOfOrNull { k -> el[k] as? JsonArray }
                if (directArray != null) {
                    directArray.forEach { parseItem(it, defaultCollection) }
                } else {
                    val mapContainer = (el["collections"] as? JsonObject) ?: el
                    mapContainer.entries.forEach { (k, v) ->
                        if (v is JsonArray && k != "vault") {
                            v.forEach { parseItem(it, defaultCollection ?: k) }
                        }
                    }
                }
            }
            else -> {}
        }
        return out
    }

    private suspend fun mergePulledIntoLocal(
        dao: LifeosDao,
        items: List<PulledRecord>,
        strategy: ConflictStrategy,
    ): Pair<Int, Int> {
        if (items.isEmpty()) return 0 to 0
        val existingById = dao.listAllRaw().associateBy { it.id }
        val toUpsert = mutableListOf<RecordEntity>()
        var pulled = 0
        var conflicts = 0
        val now = System.currentTimeMillis()

        for (item in items) {
            val local = existingById[item.id]
            val acceptRemote = when {
                local == null -> true
                strategy == ConflictStrategy.KEEP_LOCAL && local.dirty == 1 -> {
                    conflicts++
                    false
                }
                strategy == ConflictStrategy.KEEP_LOCAL -> item.updatedAt > local.updatedAt
                strategy == ConflictStrategy.OVERWRITE_LOCAL -> {
                    if (local.dirty == 1) conflicts++
                    true
                }
                else -> { // NEWEST_WINS (Two-Way Merge)
                    if (local.dirty == 1) conflicts++
                    item.updatedAt > local.updatedAt
                }
            }
            if (acceptRemote) {
                val mergedObj = if (local != null) {
                    mergeJsonNonDestructively(item.dataObj, local.dataJson)
                } else {
                    item.dataObj
                }
                toUpsert.add(
                    RecordEntity(
                        id = item.id,
                        collection = item.collection,
                        dataJson = mergedObj.toString(),
                        createdAt = item.createdAt ?: local?.createdAt ?: item.updatedAt,
                        updatedAt = item.updatedAt,
                        deletedAt = item.deletedAt,
                        dirty = 0,
                        syncedAt = now,
                        rev = item.rev,
                    ),
                )
            } else if (local != null && local.dirty == 1) {
                // Local version won the conflict: enrich any missing blank fields from remote so nothing is lost
                val localObj = runCatching { json.parseToJsonElement(local.dataJson).jsonObject }.getOrNull()
                if (localObj != null) {
                    val mergedLocal = mergeJsonNonDestructively(localObj, item.dataObj.toString())
                    if (mergedLocal.toString() != local.dataJson) {
                        toUpsert.add(local.copy(dataJson = mergedLocal.toString()))
                    }
                }
            }
        }
        if (toUpsert.isNotEmpty()) {
            dao.upsertRecordsTransactionally(toUpsert)
            pulled = toUpsert.count { it.dirty == 0 }
        }
        return pulled to conflicts
    }

    private fun mergeJsonNonDestructively(winner: JsonObject, fallbackJson: String): JsonObject {
        val fallbackObj = runCatching { json.parseToJsonElement(fallbackJson).jsonObject }.getOrNull() ?: return winner
        val merged = winner.toMutableMap()
        for ((k, v) in fallbackObj.entries) {
            val cur = merged[k]
            val curEmpty = cur == null ||
                (cur is JsonPrimitive && (cur.content.isBlank() || cur.content == "null")) ||
                (cur is JsonArray && cur.isEmpty())
            val fallbackHasValue = !(v is JsonPrimitive && (v.content.isBlank() || v.content == "null")) &&
                !(v is JsonArray && v.isEmpty())
            if (curEmpty && fallbackHasValue) {
                merged[k] = v
            }
        }
        return JsonObject(merged)
    }

    private fun buildRecordPushJson(rec: RecordEntity): JsonObject {
        val payloadMap = buildMap<String, JsonElement> {
            put("id", JsonPrimitive(rec.id))
            put("collection", JsonPrimitive(rec.collection))
            put("createdAt", JsonPrimitive(rec.createdAt))
            put("updatedAt", JsonPrimitive(rec.updatedAt))
            if (rec.deletedAt != null) put("deletedAt", JsonPrimitive(rec.deletedAt))
            if (!rec.rev.isNullOrBlank()) put("rev", JsonPrimitive(rec.rev))
            put("data", runCatching { json.parseToJsonElement(rec.dataJson) }.getOrDefault(JsonObject(emptyMap())))
        }
        return JsonObject(payloadMap)
    }

    private fun buildRestItemPayload(rec: RecordEntity): String {
        val parsed = runCatching { json.parseToJsonElement(rec.dataJson).jsonObject }.getOrDefault(JsonObject(emptyMap()))
        val out = parsed.toMutableMap()
        out["id"] = JsonPrimitive(rec.id)
        out["clientId"] = JsonPrimitive(rec.id)
        out["createdAt"] = JsonPrimitive(rec.createdAt)
        out["updatedAt"] = JsonPrimitive(rec.updatedAt)
        if (rec.collection == "coach_messages" && !out.containsKey("prompt")) {
            val content = (out["content"] as? JsonPrimitive)?.content
            if (!content.isNullOrBlank()) out["prompt"] = JsonPrimitive(content)
        }
        return JsonObject(out).toString()
    }

    private fun extractJsonString(rawJson: String, key: String): String? = runCatching {
        (json.parseToJsonElement(rawJson).jsonObject[key] as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() }
    }.getOrNull()

    private fun recordFingerprint(collection: String, rawJson: String): String? {
        val obj = runCatching { json.parseToJsonElement(rawJson).jsonObject }.getOrNull() ?: return null
        return when (collection) {
            "goals", "tasks", "habits", "decisions" -> {
                val title = ((obj["title"] ?: obj["name"]) as? JsonPrimitive)?.content?.trim()?.lowercase()
                    ?.takeIf { it.isNotBlank() } ?: return null
                "$collection:$title"
            }
            "coach_messages" -> {
                val role = (obj["role"] as? JsonPrimitive)?.content?.trim()?.lowercase().orEmpty()
                val text = ((obj["content"] ?: obj["prompt"]) as? JsonPrimitive)?.content?.trim()?.lowercase()
                    ?.takeIf { it.isNotBlank() } ?: return null
                "coach:$role:$text"
            }
            else -> null
        }
    }

    private suspend fun buildFinalSummary(
        dao: LifeosDao,
        strategy: ConflictStrategy,
        flushedOps: Int,
        pushed: Int,
        totalDirty: Int,
        pulled: Int,
        conflicts: Int,
        pushFailed: Int,
        pullSucceeded: Boolean,
        errorMessage: String?,
        modeLabel: String?,
    ): SyncCycleSummary {
        val summaryText = if (errorMessage == null) {
            if (pushed == 0 && pulled == 0 && flushedOps == 0) {
                "Synced & merged: cloud and local SQLite are up to date."
            } else {
                val prefix = if (modeLabel != null) "Synced & merged ($modeLabel)" else "Synced & merged"
                "$prefix: uploaded $pushed, downloaded $pulled" + if (conflicts > 0) ", merged $conflicts" else "."
            }
        } else {
            "Sync could not complete: $errorMessage"
        }
        LifeosReliability.logAudit(
            dao = dao,
            category = "sync",
            severity = if (errorMessage == null) "info" else "warn",
            message = summaryText,
        )
        return SyncCycleSummary(
            reachable = true,
            offlineOpsFlushed = flushedOps,
            pushed = pushed,
            totalDirty = totalDirty,
            pulled = pulled,
            conflictsResolved = conflicts,
            conflictStrategy = strategy,
            message = summaryText,
            authenticated = true,
            pushFailed = pushFailed,
            pullSucceeded = pullSucceeded,
            errorMessage = errorMessage,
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

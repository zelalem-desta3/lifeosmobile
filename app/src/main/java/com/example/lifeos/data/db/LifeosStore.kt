package com.example.lifeos.data.db

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import java.util.UUID

@Serializable
data class BackupPayload(
    val version: Int = 1,
    val exportedAt: Long,
    val collections: Map<String, List<JsonElement>> = emptyMap(),
)

class LifeosStore(@PublishedApi internal val dao: LifeosDao) {
    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = true
    }

    fun dirtyCountFlow(): Flow<Int> = dao.observeDirtyCount()

    fun observeMeta(key: String): Flow<String?> = dao.observeMeta(key)

    suspend fun getMeta(key: String): String? = dao.getMeta(key)

    suspend fun setMeta(key: String, value: String) {
        dao.upsertMeta(MetaEntity(key = key, value = value))
    }

    inline fun <reified T> observeList(collection: String): Flow<List<T>> =
        dao.observeCollection(collection).map { list ->
            list.mapNotNull { entity ->
                runCatching { decodeWithTimestamps<T>(entity) }.getOrNull()
            }
        }

    suspend inline fun <reified T> list(collection: String): List<T> =
        dao.listCollection(collection).mapNotNull { entity ->
            runCatching { decodeWithTimestamps<T>(entity) }.getOrNull()
        }

    suspend inline fun <reified T> get(id: String): T? {
        val entity = dao.getById(id) ?: return null
        return runCatching { decodeWithTimestamps<T>(entity) }.getOrNull()
    }

    inline fun <reified T> decodeWithTimestamps(entity: RecordEntity): T {
        val obj = json.parseToJsonElement(entity.dataJson).jsonObject.toMutableMap()
        obj["id"] = JsonPrimitive(entity.id)
        obj["createdAt"] = JsonPrimitive(entity.createdAt)
        obj["updatedAt"] = JsonPrimitive(entity.updatedAt)
        if (entity.deletedAt != null) obj["deletedAt"] = JsonPrimitive(entity.deletedAt)
        return json.decodeFromJsonElement(kotlinx.serialization.serializer<T>(), JsonObject(obj))
    }

    suspend inline fun <reified T> put(
        collection: String,
        id: String?,
        value: T,
        existingCreatedAt: Long? = null,
    ): String {
        val now = System.currentTimeMillis()
        val finalId = id ?: UUID.randomUUID().toString()
        val raw = dao.getRawById(finalId)
        val createdAt = existingCreatedAt ?: raw?.createdAt ?: now
        val obj = json.encodeToJsonElement(kotlinx.serialization.serializer<T>(), value).jsonObject.toMutableMap()
        obj["id"] = JsonPrimitive(finalId)
        obj["createdAt"] = JsonPrimitive(createdAt)
        obj["updatedAt"] = JsonPrimitive(now)
        obj.remove("deletedAt")
        dao.upsertRecord(
            RecordEntity(
                id = finalId,
                collection = collection,
                dataJson = JsonObject(obj).toString(),
                createdAt = createdAt,
                updatedAt = now,
                deletedAt = null,
                dirty = 1,
                syncedAt = raw?.syncedAt,
                rev = raw?.rev,
            ),
        )
        return finalId
    }

    suspend fun remove(id: String) {
        dao.softDeleteRecord(id, System.currentTimeMillis())
    }

    /** Export non-secret collections to JSON. Vault secrets stay excluded for device security. */
    suspend fun exportAllJson(): String {
        val all = dao.listAllRaw().filter { it.deletedAt == null && it.collection != "vault" }
        val grouped = mutableMapOf<String, MutableList<JsonElement>>()
        for (row in all) {
            val obj = json.parseToJsonElement(row.dataJson).jsonObject.toMutableMap()
            obj["id"] = JsonPrimitive(row.id)
            obj["createdAt"] = JsonPrimitive(row.createdAt)
            obj["updatedAt"] = JsonPrimitive(row.updatedAt)
            grouped.getOrPut(row.collection) { mutableListOf() }.add(JsonObject(obj))
        }
        return json.encodeToString(
            BackupPayload(
                version = 1,
                exportedAt = System.currentTimeMillis(),
                collections = grouped,
            ),
        )
    }

    /** Timestamp conflict resolution via validated import with transactional batch write. */
    suspend fun importAllJson(rawJson: String, strategy: ConflictStrategy = ConflictStrategy.NEWEST_WINS): Int {
        return LifeosReliability.importValidatedBackup(dao, rawJson, strategy).getOrThrow()
    }

    fun observeAuditLogs(limit: Int = 40): Flow<List<AuditLogEntity>> = dao.observeRecentAuditLogs(limit)

    suspend fun logAudit(category: String, severity: String, message: String, details: String = "") {
        LifeosReliability.logAudit(dao, category, severity, message, details)
    }
}

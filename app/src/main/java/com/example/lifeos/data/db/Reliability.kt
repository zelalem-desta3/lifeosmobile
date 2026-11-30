package com.example.lifeos.data.db

import android.content.Context
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import java.io.File
import java.util.UUID

enum class ConflictStrategy { NEWEST_WINS, KEEP_LOCAL, OVERWRITE_LOCAL }

data class BackupValidationReport(
    val valid: Boolean,
    val version: Int,
    val exportedAt: Long,
    val totalRecords: Int,
    val collectionCounts: Map<String, Int>,
    val errors: List<String>,
)

data class DatabaseIntegrityReport(
    val healthy: Boolean,
    val activeRecords: Int,
    val deletedRecords: Int,
    val dirtyRecords: Int,
    val corruptJsonCount: Int,
    val orphanTasksCount: Int,
    val orphanMilestonesCount: Int,
    val notes: List<String>,
)

data class AutoBackupSnapshot(
    val fileName: String,
    val timestampMs: Long,
    val sizeBytes: Long,
)

object LifeosReliability {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val secretPatterns = listOf(
        Regex("AIza[0-9A-Za-z_\\-]{20,}"),
        Regex("Bearer\\s+[A-Za-z0-9._\\-]{10,}", RegexOption.IGNORE_CASE),
        Regex("(x-goog-api-key|api_?key|token|password|secret)[\"':=\\s]+[^\\s,\"'}]+", RegexOption.IGNORE_CASE),
    )

    fun redactSensitive(raw: String): String {
        var out = raw
        secretPatterns.forEach { rx ->
            out = out.replace(rx, "[REDACTED]")
        }
        return out.take(1000)
    }

    suspend fun logAudit(
        dao: LifeosDao,
        category: String,
        severity: String,
        message: String,
        details: String = "",
    ) {
        runCatching {
            dao.insertAuditLog(
                AuditLogEntity(
                    id = UUID.randomUUID().toString(),
                    createdAt = System.currentTimeMillis(),
                    category = category,
                    severity = severity,
                    message = redactSensitive(message).take(220),
                    details = redactSensitive(details),
                ),
            )
            val thirtyDaysAgo = System.currentTimeMillis() - 30L * 86_400_000L
            dao.pruneAuditLogs(thirtyDaysAgo)
        }
    }

    fun validateBackupJson(rawJson: String): BackupValidationReport {
        if (rawJson.isBlank()) {
            return BackupValidationReport(false, 0, 0L, 0, emptyMap(), listOf("Backup payload is empty."))
        }
        val payload = runCatching { json.decodeFromString<BackupPayload>(rawJson) }.getOrElse { err ->
            return BackupValidationReport(false, 0, 0L, 0, emptyMap(), listOf("Invalid JSON structure: ${err.message}"))
        }
        val errors = mutableListOf<String>()
        if (payload.version !in 1..5) errors.add("Unsupported backup version ${payload.version}.")
        if (payload.exportedAt <= 0L) errors.add("Missing export timestamp.")
        val counts = linkedMapOf<String, Int>()
        var total = 0
        payload.collections.forEach { (col, items) ->
            if (col == "vault") {
                errors.add("Backup contains vault collection; vault entries will be skipped for security.")
                return@forEach
            }
            var validInCol = 0
            items.forEachIndexed { idx, el ->
                val obj = runCatching { el.jsonObject }.getOrNull()
                val id = (obj?.get("id") as? JsonPrimitive)?.content
                if (obj == null || id.isNullOrBlank()) {
                    errors.add("$col[$idx] is missing a valid string id.")
                } else {
                    validInCol++
                }
            }
            counts[col] = validInCol
            total += validInCol
        }
        return BackupValidationReport(
            valid = errors.none { !it.contains("vault") } && total >= 0,
            version = payload.version,
            exportedAt = payload.exportedAt,
            totalRecords = total,
            collectionCounts = counts,
            errors = errors,
        )
    }

    suspend fun importValidatedBackup(
        dao: LifeosDao,
        rawJson: String,
        strategy: ConflictStrategy = ConflictStrategy.NEWEST_WINS,
    ): Result<Int> {
        val report = validateBackupJson(rawJson)
        if (!report.valid) {
            return Result.failure(IllegalArgumentException(report.errors.firstOrNull() ?: "Invalid backup file."))
        }
        val payload = json.decodeFromString<BackupPayload>(rawJson)
        val batch = mutableListOf<RecordEntity>()
        for ((collection, items) in payload.collections) {
            if (collection == "vault") continue
            for (el in items) {
                val obj = el.jsonObject
                val id = (obj["id"] as? JsonPrimitive)?.content ?: continue
                val updatedAt = (obj["updatedAt"] as? JsonPrimitive)?.content?.toLongOrNull() ?: System.currentTimeMillis()
                val createdAt = (obj["createdAt"] as? JsonPrimitive)?.content?.toLongOrNull() ?: updatedAt
                val existing = dao.getRawById(id)
                val shouldWrite = when (strategy) {
                    ConflictStrategy.KEEP_LOCAL -> existing == null
                    ConflictStrategy.NEWEST_WINS -> existing == null || updatedAt > existing.updatedAt
                    ConflictStrategy.OVERWRITE_LOCAL -> true
                }
                if (shouldWrite) {
                    batch.add(
                        RecordEntity(
                            id = id,
                            collection = collection,
                            dataJson = obj.toString(),
                            createdAt = createdAt,
                            updatedAt = updatedAt,
                            deletedAt = null,
                            dirty = 1,
                        ),
                    )
                }
            }
        }
        if (batch.isNotEmpty()) {
            dao.upsertRecordsTransactionally(batch)
        }
        logAudit(dao, "backup", "info", "Restored ${batch.size} records ($strategy)", "Total in file: ${report.totalRecords}")
        return Result.success(batch.size)
    }

    suspend fun checkDatabaseIntegrity(dao: LifeosDao): DatabaseIntegrityReport {
        val all = dao.listAllRaw()
        val active = all.filter { it.deletedAt == null }
        val deleted = all.size - active.size
        val dirty = all.count { it.dirty == 1 }

        var corruptJson = 0
        val goalIds = mutableSetOf<String>()
        val activeTasks = mutableListOf<JsonObject>()
        val activeMilestones = mutableListOf<JsonObject>()

        active.forEach { row ->
            val obj = runCatching { json.parseToJsonElement(row.dataJson).jsonObject }.getOrNull()
            if (obj == null) {
                corruptJson++
            } else {
                when (row.collection) {
                    "goals" -> goalIds.add(row.id)
                    "tasks" -> activeTasks.add(obj)
                    "milestones" -> activeMilestones.add(obj)
                }
            }
        }
        val orphanTasks = activeTasks.count { t ->
            val gid = (t["goalId"] as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() }
            gid != null && gid !in goalIds
        }
        val orphanMilestones = activeMilestones.count { m ->
            val gid = (m["goalId"] as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() }
            gid != null && gid !in goalIds
        }
        val notes = buildList {
            if (corruptJson > 0) add("$corruptJson records have unreadable JSON payloads.")
            if (orphanTasks > 0) add("$orphanTasks tasks point to missing or deleted goals.")
            if (orphanMilestones > 0) add("$orphanMilestones milestones point to missing or deleted goals.")
            if (isEmpty()) add("All ${active.size} active records passed schema and reference checks.")
        }
        val report = DatabaseIntegrityReport(
            healthy = corruptJson == 0 && orphanTasks == 0 && orphanMilestones == 0,
            activeRecords = active.size,
            deletedRecords = deleted,
            dirtyRecords = dirty,
            corruptJsonCount = corruptJson,
            orphanTasksCount = orphanTasks,
            orphanMilestonesCount = orphanMilestones,
            notes = notes,
        )
        logAudit(
            dao,
            "integrity",
            if (report.healthy) "info" else "warn",
            if (report.healthy) "Integrity check passed (${active.size} active)" else "Integrity issues detected",
            notes.joinToString("; "),
        )
        return report
    }

    suspend fun createAutoBackupSnapshot(context: Context, store: LifeosStore): Result<AutoBackupSnapshot> = runCatching {
        val dir = File(context.applicationContext.filesDir, "auto_backups").apply { mkdirs() }
        val payload = store.exportAllJson()
        val now = System.currentTimeMillis()
        val file = File(dir, "lifeos_auto_$now.json")
        file.writeText(payload, Charsets.UTF_8)
        // Retain only the latest 5 automatic snapshots
        dir.listFiles()?.sortedByDescending { it.lastModified() }?.drop(5)?.forEach { it.delete() }
        val snap = AutoBackupSnapshot(file.name, now, file.length())
        logAudit(store.dao, "backup", "info", "Automatic backup snapshot saved (${file.length() / 1024} KB)")
        snap
    }

    fun listAutoBackupSnapshots(context: Context): List<AutoBackupSnapshot> {
        val dir = File(context.applicationContext.filesDir, "auto_backups")
        if (!dir.exists()) return emptyList()
        return dir.listFiles()
            ?.filter { it.isFile && it.name.endsWith(".json") }
            ?.sortedByDescending { it.lastModified() }
            ?.map { AutoBackupSnapshot(it.name, it.lastModified(), it.length()) }
            .orEmpty()
    }

    fun readAutoBackupSnapshot(context: Context, fileName: String): String? {
        val dir = File(context.applicationContext.filesDir, "auto_backups")
        val target = File(dir, fileName)
        if (!target.exists() || !target.canonicalPath.startsWith(dir.canonicalPath)) return null
        return runCatching { target.readText(Charsets.UTF_8) }.getOrNull()
    }

    suspend fun exportEncryptedBackup(store: LifeosStore, passphrase: String): Result<String> {
        val plain = store.exportAllJson()
        return com.example.lifeos.data.security.BackupCrypto.encryptBackup(plain, passphrase).also { res ->
            if (res.isSuccess) {
                logAudit(store.dao, "backup", "info", "Exported AES-256-GCM encrypted backup")
            }
        }
    }

    fun decryptBackupPayload(rawPayload: String, passphrase: String? = null): Result<String> {
        return if (com.example.lifeos.data.security.BackupCrypto.isEncryptedBackup(rawPayload)) {
            if (passphrase.isNullOrEmpty()) {
                Result.failure(IllegalArgumentException("This backup is encrypted. Enter the passphrase to decrypt."))
            } else {
                com.example.lifeos.data.security.BackupCrypto.decryptBackup(rawPayload, passphrase)
            }
        } else {
            Result.success(rawPayload)
        }
    }

    suspend fun importMaybeEncryptedBackup(
        dao: LifeosDao,
        rawPayload: String,
        passphrase: String? = null,
        strategy: ConflictStrategy = ConflictStrategy.NEWEST_WINS,
    ): Result<Int> {
        val plain = decryptBackupPayload(rawPayload, passphrase).getOrElse { return Result.failure(it) }
        return importValidatedBackup(dao, plain, strategy)
    }

    fun wipeLocalBackupArtifacts(context: Context) {
        val dir = File(context.applicationContext.filesDir, "auto_backups")
        if (dir.exists()) dir.deleteRecursively()
        val offlineQueue = File(context.applicationContext.filesDir, "lifeos-offline-queue.json")
        if (offlineQueue.exists()) offlineQueue.delete()
    }
}

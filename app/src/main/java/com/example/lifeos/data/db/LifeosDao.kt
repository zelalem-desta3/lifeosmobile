package com.example.lifeos.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface LifeosDao {
    @Query("SELECT * FROM records WHERE collection = :collection AND deletedAt IS NULL ORDER BY updatedAt DESC")
    fun observeCollection(collection: String): Flow<List<RecordEntity>>

    @Query("SELECT * FROM records WHERE collection = :collection AND deletedAt IS NULL ORDER BY updatedAt DESC")
    suspend fun listCollection(collection: String): List<RecordEntity>

    @Query("SELECT * FROM records WHERE id = :id AND deletedAt IS NULL LIMIT 1")
    suspend fun getById(id: String): RecordEntity?

    @Query("SELECT * FROM records WHERE id = :id LIMIT 1")
    suspend fun getRawById(id: String): RecordEntity?

    @Query("SELECT * FROM records")
    suspend fun listAllRaw(): List<RecordEntity>

    @Query("SELECT COUNT(*) FROM records WHERE dirty = 1")
    fun observeDirtyCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM records WHERE dirty = 1")
    suspend fun dirtyCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecord(record: RecordEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecords(records: List<RecordEntity>)

    @Transaction
    suspend fun upsertRecordsTransactionally(records: List<RecordEntity>) {
        upsertRecords(records)
    }

    @Query("UPDATE records SET deletedAt = :deletedAt, updatedAt = :deletedAt, dirty = 1 WHERE id = :id")
    suspend fun softDeleteRecord(id: String, deletedAt: Long)

    @Query("SELECT value FROM meta WHERE key = :key LIMIT 1")
    fun observeMeta(key: String): Flow<String?>

    @Query("SELECT value FROM meta WHERE key = :key LIMIT 1")
    suspend fun getMeta(key: String): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMeta(meta: MetaEntity)

    @Query("SELECT * FROM audit_logs ORDER BY createdAt DESC LIMIT :limit")
    fun observeRecentAuditLogs(limit: Int = 50): Flow<List<AuditLogEntity>>

    @Query("SELECT * FROM audit_logs ORDER BY createdAt DESC LIMIT :limit")
    suspend fun listRecentAuditLogs(limit: Int = 50): List<AuditLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAuditLog(entry: AuditLogEntity)

    @Query("DELETE FROM audit_logs WHERE createdAt < :olderThanMs")
    suspend fun pruneAuditLogs(olderThanMs: Long)
}

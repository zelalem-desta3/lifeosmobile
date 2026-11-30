package com.example.lifeos.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "records",
    indices = [
        Index(value = ["collection"]),
        Index(value = ["dirty"]),
    ],
)
data class RecordEntity(
    @PrimaryKey val id: String,
    val collection: String,
    val dataJson: String,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
    val dirty: Int = 1,
    val syncedAt: Long? = null,
    val rev: String? = null,
)

@Entity(tableName = "meta")
data class MetaEntity(
    @PrimaryKey val key: String,
    val value: String,
)

@Entity(
    tableName = "audit_logs",
    indices = [
        Index(value = ["createdAt"]),
        Index(value = ["category"]),
    ],
)
data class AuditLogEntity(
    @PrimaryKey val id: String,
    val createdAt: Long,
    val category: String, // sync | backup | migration | ai | integrity | error
    val severity: String, // info | warn | error
    val message: String,
    val details: String = "",
)

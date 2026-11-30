package com.example.lifeos.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [RecordEntity::class, MetaEntity::class, AuditLogEntity::class],
    version = 2,
    exportSchema = false,
)
abstract class LifeosDatabase : RoomDatabase() {
    abstract fun lifeosDao(): LifeosDao

    companion object {
        @Volatile
        private var INSTANCE: LifeosDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `audit_logs` (
                        `id` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `category` TEXT NOT NULL,
                        `severity` TEXT NOT NULL,
                        `message` TEXT NOT NULL,
                        `details` TEXT NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_audit_logs_createdAt` ON `audit_logs` (`createdAt`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_audit_logs_category` ON `audit_logs` (`category`)")
            }
        }

        fun getInstance(context: Context): LifeosDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    LifeosDatabase::class.java,
                    "lifeos.db",
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

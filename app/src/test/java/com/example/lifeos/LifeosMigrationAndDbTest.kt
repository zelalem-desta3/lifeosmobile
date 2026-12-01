package com.example.lifeos

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import com.example.lifeos.data.db.LifeosDatabase
import com.example.lifeos.data.db.LifeosReliability
import com.example.lifeos.data.db.LifeosStore
import com.example.lifeos.data.repository.LifeosRepository
import com.example.lifeos.domain.Goal
import com.example.lifeos.domain.diagnostics.CrashDiagnosticsRecorder
import com.example.lifeos.domain.usecase.SystemDiagnosticsUseCase
import com.example.lifeos.timer.FocusTimerManager
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LifeosMigrationAndDbTest {

    @Test
    fun roomMigration2To3PreservesExistingRecordsAndAddsNewTables(): Unit = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_test_${System.nanoTime()}.db"
        ctx.deleteDatabase(dbName)

        // 1. Create a v2 database manually with legacy records, meta, and audit_logs
        val v2Helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(ctx)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(2) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `records` (
                                `id` TEXT NOT NULL,
                                `collection` TEXT NOT NULL,
                                `dataJson` TEXT NOT NULL,
                                `createdAt` INTEGER NOT NULL,
                                `updatedAt` INTEGER NOT NULL,
                                `deletedAt` INTEGER,
                                `dirty` INTEGER NOT NULL,
                                `syncedAt` INTEGER,
                                `rev` TEXT,
                                PRIMARY KEY(`id`)
                            )
                            """.trimIndent(),
                        )
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_records_collection` ON `records` (`collection`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_records_dirty` ON `records` (`dirty`)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `meta` (`key` TEXT NOT NULL, `value` TEXT NOT NULL, PRIMARY KEY(`key`))")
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

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
                })
                .build(),
        )
        v2Helper.writableDatabase.apply {
            execSQL(
                """
                INSERT INTO records (id, collection, dataJson, createdAt, updatedAt, deletedAt, dirty, syncedAt, rev)
                VALUES ('goal_legacy_1', 'goals', '{"id":"goal_legacy_1","title":"Preserve Legacy Goal","category":"career","priority":"high","status":"active","createdAt":1000,"updatedAt":1000}', 1000, 1000, NULL, 1, NULL, NULL)
                """.trimIndent(),
            )
            execSQL("INSERT INTO meta (`key`, `value`) VALUES ('theme.mode', 'dark')")
            close()
        }

        // 2. Open with Room v5 + MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5
        val roomDb = Room.databaseBuilder(ctx, LifeosDatabase::class.java, dbName)
            .addMigrations(
                LifeosDatabase.MIGRATION_1_2,
                LifeosDatabase.MIGRATION_2_3,
                LifeosDatabase.MIGRATION_3_4,
                LifeosDatabase.MIGRATION_4_5,
            )
            .allowMainThreadQueries()
            .build()

        val store = LifeosStore(roomDb.lifeosDao())
        val migratedGoal = store.get<Goal>("goal_legacy_1")
        assertNotNull(migratedGoal)
        assertEquals("Preserve Legacy Goal", migratedGoal?.title)
        assertEquals("dark", store.getMeta("theme.mode"))

        // Verify v4 tables & columns are functional
        val integrity = LifeosReliability.checkDatabaseIntegrity(roomDb.lifeosDao())
        assertTrue(integrity.healthy)
        assertEquals(1, integrity.activeRecords)

        roomDb.close()
        ctx.deleteDatabase(dbName)
    }

    @Test
    fun roomMigration3To4PreservesWorkflowsAddsVersionColumnAndWipesCleanly(): Unit = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_v3_v4_${System.nanoTime()}.db"
        ctx.deleteDatabase(dbName)

        val v3Helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(ctx)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(3) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("CREATE TABLE IF NOT EXISTS `records` (`id` TEXT NOT NULL, `collection` TEXT NOT NULL, `dataJson` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `deletedAt` INTEGER, `dirty` INTEGER NOT NULL, `syncedAt` INTEGER, `rev` TEXT, PRIMARY KEY(`id`))")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_records_collection` ON `records` (`collection`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_records_dirty` ON `records` (`dirty`)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `meta` (`key` TEXT NOT NULL, `value` TEXT NOT NULL, PRIMARY KEY(`key`))")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `audit_logs` (`id` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `category` TEXT NOT NULL, `severity` TEXT NOT NULL, `message` TEXT NOT NULL, `details` TEXT NOT NULL, PRIMARY KEY(`id`))")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_audit_logs_createdAt` ON `audit_logs` (`createdAt`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_audit_logs_category` ON `audit_logs` (`category`)")
                        LifeosDatabase.MIGRATION_2_3.migrate(db)
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
                })
                .build(),
        )
        v3Helper.writableDatabase.apply {
            execSQL(
                """
                INSERT INTO automation_workflows (id, name, description, triggerType, conditionsJson, actionsJson, enabled, userPermitted, requireApproval, maxRunsPerDay, cooldownMinutes, createdAt, updatedAt, deletedAt)
                VALUES ('wf_v3_1', 'Legacy Daily Brief', 'desc', 'TASK_COMPLETED', '[]', '[]', 1, 1, 0, 5, 15, 1000, 1000, NULL)
                """.trimIndent(),
            )
            close()
        }

        val roomDb = Room.databaseBuilder(ctx, LifeosDatabase::class.java, dbName)
            .addMigrations(
                LifeosDatabase.MIGRATION_1_2,
                LifeosDatabase.MIGRATION_2_3,
                LifeosDatabase.MIGRATION_3_4,
                LifeosDatabase.MIGRATION_4_5,
            )
            .allowMainThreadQueries()
            .build()

        val dao = roomDb.lifeosDao()
        val workflows = dao.listAutomationWorkflows()
        assertEquals(1, workflows.size)
        assertEquals("Legacy Daily Brief", workflows.first().name)
        assertEquals(1, workflows.first().version)

        // Verify v4 tables accept reads/writes
        dao.upsertAiMemory(
            com.example.lifeos.data.db.AiMemoryEntity(
                id = "mem_1",
                content = "Prefers morning focus blocks",
                createdAt = 1000L,
                updatedAt = 1000L,
            ),
        )
        assertEquals(1, dao.listAiMemories().size)

        // Verify atomic full wipe
        dao.wipeAllTables()
        assertTrue(dao.listAutomationWorkflows().isEmpty())
        assertTrue(dao.listAiMemories().isEmpty())

        roomDb.close()
        ctx.deleteDatabase(dbName)
    }

    @Test
    fun systemDiagnosticsRedactsApiKeysAndEvaluatesAllSubsystems(): Unit = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        WorkManagerTestInitHelper.initializeTestWorkManager(ctx)
        val db = Room.inMemoryDatabaseBuilder(ctx, LifeosDatabase::class.java).allowMainThreadQueries().build()
        val repo = LifeosRepository(ctx, db)
        repo.secureStorage.saveGeminiApiKey("AIzaSyTestSecretKey1234567890")
        repo.logSystemDiagnostic("NETWORK", "ERROR", "IOException", "Failed request with key=AIzaSyTestSecretKey1234567890")

        val diagUseCase = SystemDiagnosticsUseCase(repo)
        val dashboard = diagUseCase.runFullHealthCheck(probeRemote = false)
        assertEquals(12, dashboard.checks.size)

        val exported = diagUseCase.exportDiagnosticsJson(dashboard)
        assertFalse(exported.contains("AIzaSyTestSecretKey1234567890"))
        assertFalse(LifeosReliability.redactSensitive("Bearer super_secret_token_999").contains("super_secret_token_999"))

        repo.secureStorage.clearGeminiApiKey()
        db.close()
    }

    @Test
    fun focusTimerRestoresStateFromDiskAcrossProcessRestart() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        FocusTimerManager.reset(ctx)
        FocusTimerManager.setDurationMinutes(ctx, 45)
        FocusTimerManager.updateMeta(ctx, "Deep Spec Writing", "", null)
        FocusTimerManager.startOrResume(ctx)

        // Simulate app restart re-reading SharedPreferences
        FocusTimerManager.syncFromDisk(ctx)
        val state = FocusTimerManager.state.value
        assertTrue(state.isRunning)
        assertEquals(45, state.totalMinutes)
        assertEquals("Deep Spec Writing", state.intention)
        FocusTimerManager.reset(ctx)
    }

    @Test
    fun roomMigration4To5PreservesAiMemoriesAndAddsExecutionOutcomes(): Unit = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_v4_v5_${System.nanoTime()}.db"
        ctx.deleteDatabase(dbName)

        val v4Helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(ctx)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(4) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("CREATE TABLE IF NOT EXISTS `records` (`id` TEXT NOT NULL, `collection` TEXT NOT NULL, `dataJson` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `deletedAt` INTEGER, `dirty` INTEGER NOT NULL, `syncedAt` INTEGER, `rev` TEXT, PRIMARY KEY(`id`))")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_records_collection` ON `records` (`collection`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_records_dirty` ON `records` (`dirty`)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `meta` (`key` TEXT NOT NULL, `value` TEXT NOT NULL, PRIMARY KEY(`key`))")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `audit_logs` (`id` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `category` TEXT NOT NULL, `severity` TEXT NOT NULL, `message` TEXT NOT NULL, `details` TEXT NOT NULL, PRIMARY KEY(`id`))")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_audit_logs_createdAt` ON `audit_logs` (`createdAt`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_audit_logs_category` ON `audit_logs` (`category`)")
                        LifeosDatabase.MIGRATION_2_3.migrate(db)
                        LifeosDatabase.MIGRATION_3_4.migrate(db)
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
                })
                .build(),
        )
        v4Helper.writableDatabase.apply {
            execSQL(
                """
                INSERT INTO ai_memory (id, content, category, tags, sourceType, importance, privacySensitive, createdAt, updatedAt, deletedAt)
                VALUES ('mem_v4_1', 'Prefer deep work 8am-11am', 'preference', 'focus', 'manual', 4, 0, 1000, 1000, NULL)
                """.trimIndent(),
            )
            close()
        }

        val roomDb = Room.databaseBuilder(ctx, LifeosDatabase::class.java, dbName)
            .addMigrations(
                LifeosDatabase.MIGRATION_1_2,
                LifeosDatabase.MIGRATION_2_3,
                LifeosDatabase.MIGRATION_3_4,
                LifeosDatabase.MIGRATION_4_5,
            )
            .allowMainThreadQueries()
            .build()

        val dao = roomDb.lifeosDao()
        val mems = dao.listAiMemories()
        assertEquals(1, mems.size)
        assertEquals("PREFERENCE", mems.first().memoryTier)
        assertEquals(0.85, mems.first().confidence, 0.01)

        dao.insertExecutionOutcome(
            com.example.lifeos.data.db.ExecutionOutcomeEntity(
                id = "out_1",
                sourceType = "task",
                domain = "productivity",
                actionTitle = "Complete Architecture Doc",
                actualOutcome = "COMPLETED",
                adherenceScore = 1.0,
                createdAt = 2000L,
            ),
        )
        assertEquals(1, dao.listExecutionOutcomes(10).size)

        dao.wipeAllTables()
        assertTrue(dao.listExecutionOutcomes(10).isEmpty())

        roomDb.close()
        ctx.deleteDatabase(dbName)
    }
}

package com.example.lifeos.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        RecordEntity::class,
        MetaEntity::class,
        AuditLogEntity::class,
        KnowledgeEdgeEntity::class,
        AutomationWorkflowEntity::class,
        AutomationExecutionEntity::class,
        DigitalTwinScenarioEntity::class,
        VoiceHistoryEntity::class,
        AgentAuditEntity::class,
        AchievementRecordEntity::class,
        SystemDiagnosticEntity::class,
        AiMemoryEntity::class,
        AiUsageLogEntity::class,
        UniversalToolExecutionEntity::class,
        ExecutionOutcomeEntity::class,
    ],
    version = 5,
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

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `knowledge_edges` (
                        `id` TEXT NOT NULL,
                        `fromId` TEXT NOT NULL,
                        `fromType` TEXT NOT NULL,
                        `toId` TEXT NOT NULL,
                        `toType` TEXT NOT NULL,
                        `relationType` TEXT NOT NULL,
                        `label` TEXT NOT NULL,
                        `strength` REAL NOT NULL,
                        `notes` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `deletedAt` INTEGER,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_knowledge_edges_fromId` ON `knowledge_edges` (`fromId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_knowledge_edges_toId` ON `knowledge_edges` (`toId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_knowledge_edges_relationType` ON `knowledge_edges` (`relationType`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `automation_workflows` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `triggerType` TEXT NOT NULL,
                        `conditionsJson` TEXT NOT NULL,
                        `actionsJson` TEXT NOT NULL,
                        `enabled` INTEGER NOT NULL,
                        `userPermitted` INTEGER NOT NULL,
                        `requireApproval` INTEGER NOT NULL,
                        `maxRunsPerDay` INTEGER NOT NULL,
                        `cooldownMinutes` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `deletedAt` INTEGER,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_automation_workflows_triggerType` ON `automation_workflows` (`triggerType`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_automation_workflows_enabled` ON `automation_workflows` (`enabled`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `automation_executions` (
                        `id` TEXT NOT NULL,
                        `workflowId` TEXT NOT NULL,
                        `dedupKey` TEXT NOT NULL,
                        `triggerEventId` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `attempts` INTEGER NOT NULL,
                        `maxAttempts` INTEGER NOT NULL,
                        `nextRetryAt` INTEGER NOT NULL,
                        `resultSummary` TEXT NOT NULL,
                        `errorMessage` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_automation_executions_workflowId` ON `automation_executions` (`workflowId`)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_automation_executions_dedupKey` ON `automation_executions` (`dedupKey`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_automation_executions_status` ON `automation_executions` (`status`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `digital_twin_scenarios` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `domain` TEXT NOT NULL,
                        `baselineJson` TEXT NOT NULL,
                        `assumptionsJson` TEXT NOT NULL,
                        `simulationResultJson` TEXT NOT NULL,
                        `horizonDays` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `deletedAt` INTEGER,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_digital_twin_scenarios_domain` ON `digital_twin_scenarios` (`domain`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_digital_twin_scenarios_updatedAt` ON `digital_twin_scenarios` (`updatedAt`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `voice_history` (
                        `id` TEXT NOT NULL,
                        `transcript` TEXT NOT NULL,
                        `intentType` TEXT NOT NULL,
                        `actionName` TEXT NOT NULL,
                        `parsedActionJson` TEXT NOT NULL,
                        `responseText` TEXT NOT NULL,
                        `requiresConfirmation` INTEGER NOT NULL,
                        `confirmed` INTEGER NOT NULL,
                        `executed` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_voice_history_createdAt` ON `voice_history` (`createdAt`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `agent_audit_logs` (
                        `id` TEXT NOT NULL,
                        `runId` TEXT NOT NULL,
                        `agentName` TEXT NOT NULL,
                        `actionType` TEXT NOT NULL,
                        `authorized` INTEGER NOT NULL,
                        `inputSummary` TEXT NOT NULL,
                        `outputSummary` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `durationMs` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_agent_audit_logs_runId` ON `agent_audit_logs` (`runId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_agent_audit_logs_agentName` ON `agent_audit_logs` (`agentName`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_agent_audit_logs_createdAt` ON `agent_audit_logs` (`createdAt`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `achievements` (
                        `id` TEXT NOT NULL,
                        `achievementKey` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `xpAwarded` INTEGER NOT NULL,
                        `unlockedAt` INTEGER NOT NULL,
                        `evidenceSummary` TEXT NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_achievements_achievementKey` ON `achievements` (`achievementKey`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_achievements_unlockedAt` ON `achievements` (`unlockedAt`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `system_diagnostics` (
                        `id` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `severity` TEXT NOT NULL,
                        `errorClass` TEXT NOT NULL,
                        `message` TEXT NOT NULL,
                        `recoverySuggestion` TEXT NOT NULL,
                        `resolved` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_system_diagnostics_createdAt` ON `system_diagnostics` (`createdAt`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_system_diagnostics_category` ON `system_diagnostics` (`category`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_system_diagnostics_resolved` ON `system_diagnostics` (`resolved`)")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `automation_workflows` ADD COLUMN `version` INTEGER NOT NULL DEFAULT 1")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `ai_memory` (
                        `id` TEXT NOT NULL,
                        `content` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `tags` TEXT NOT NULL,
                        `sourceType` TEXT NOT NULL,
                        `importance` INTEGER NOT NULL,
                        `privacySensitive` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `deletedAt` INTEGER,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_ai_memory_category` ON `ai_memory` (`category`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_ai_memory_createdAt` ON `ai_memory` (`createdAt`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `ai_usage_logs` (
                        `id` TEXT NOT NULL,
                        `providerId` TEXT NOT NULL,
                        `providerType` TEXT NOT NULL,
                        `model` TEXT NOT NULL,
                        `promptTokens` INTEGER NOT NULL,
                        `completionTokens` INTEGER NOT NULL,
                        `estimatedCostUsd` REAL NOT NULL,
                        `latencyMs` INTEGER NOT NULL,
                        `success` INTEGER NOT NULL,
                        `errorMessage` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_ai_usage_logs_providerId` ON `ai_usage_logs` (`providerId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_ai_usage_logs_createdAt` ON `ai_usage_logs` (`createdAt`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `universal_tool_executions` (
                        `id` TEXT NOT NULL,
                        `toolId` TEXT NOT NULL,
                        `callerType` TEXT NOT NULL,
                        `callerId` TEXT NOT NULL,
                        `authorized` INTEGER NOT NULL,
                        `dedupKey` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `durationMs` INTEGER NOT NULL,
                        `inputSummary` TEXT NOT NULL,
                        `outputSummary` TEXT NOT NULL,
                        `errorMessage` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_universal_tool_executions_toolId` ON `universal_tool_executions` (`toolId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_universal_tool_executions_status` ON `universal_tool_executions` (`status`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_universal_tool_executions_createdAt` ON `universal_tool_executions` (`createdAt`)")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `ai_memory` ADD COLUMN `memoryTier` TEXT NOT NULL DEFAULT 'PREFERENCE'")
                db.execSQL("ALTER TABLE `ai_memory` ADD COLUMN `confidence` REAL NOT NULL DEFAULT 0.85")
                db.execSQL("ALTER TABLE `ai_memory` ADD COLUMN `sourceRef` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `ai_memory` ADD COLUMN `expiresAt` INTEGER")
                db.execSQL("ALTER TABLE `ai_memory` ADD COLUMN `consolidatedFromIds` TEXT NOT NULL DEFAULT ''")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_ai_memory_memoryTier` ON `ai_memory` (`memoryTier`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `execution_outcomes` (
                        `id` TEXT NOT NULL,
                        `planId` TEXT NOT NULL,
                        `sourceType` TEXT NOT NULL,
                        `domain` TEXT NOT NULL,
                        `actionTitle` TEXT NOT NULL,
                        `predictedSuccessProb` REAL NOT NULL,
                        `actualOutcome` TEXT NOT NULL,
                        `deltaMinutes` INTEGER NOT NULL,
                        `adherenceScore` REAL NOT NULL,
                        `reflectionNote` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_execution_outcomes_domain` ON `execution_outcomes` (`domain`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_execution_outcomes_createdAt` ON `execution_outcomes` (`createdAt`)")
            }
        }

        fun getInstance(context: Context): LifeosDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    LifeosDatabase::class.java,
                    "lifeos.db",
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

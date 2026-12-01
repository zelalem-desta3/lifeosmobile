# LIFEOS Database Migration Guide (v4 -> v5)

## Schema Version

- **Database Class**: `com.example.lifeos.data.db.LifeosDatabase`
- **Current Version**: `5`
- **Migration Path Preserved**: `v1 -> v2 -> v3 -> v4 -> v5` (`MIGRATION_1_2`, `MIGRATION_2_3`, `MIGRATION_3_4`, `MIGRATION_4_5`)

## Changes in `MIGRATION_4_5`

### 1. Extended `ai_memory` (`AiMemoryEntity`)
Added non-destructive columns with backward-compatible defaults so existing v4 memories preserve cleanly:
- `memoryTier TEXT NOT NULL DEFAULT 'PREFERENCE'`
- `confidence REAL NOT NULL DEFAULT 0.85`
- `sourceRef TEXT NOT NULL DEFAULT ''`
- `expiresAt INTEGER` (nullable TTL timestamp for `SHORT_TERM` entries)
- `consolidatedFromIds TEXT NOT NULL DEFAULT ''`
- Index: `index_ai_memory_memoryTier` on `ai_memory(memoryTier)`

### 2. New Table `execution_outcomes` (`ExecutionOutcomeEntity`)
Stores closed-loop execution adherence telemetry for `OutcomeLearningEngine`:
- Columns: `id` (PK), `planId`, `sourceType`, `domain`, `actionTitle`, `predictedSuccessProb`, `actualOutcome`, `deltaMinutes`, `adherenceScore`, `reflectionNote`, `createdAt`
- Indexes: `index_execution_outcomes_domain` and `index_execution_outcomes_createdAt`

### 3. Atomic Wipe Coverage
`LifeosDao.wipeAllTables()` clears `execution_outcomes` via `deleteAllExecutionOutcomes()` alongside all existing tables.

### 4. Financial Sub-Collections (`records` table)
Structured Finance Intelligence sub-records reuse the existing versioned `records` JSON store collections without schema churn:
- `finance_budgets`
- `finance_savings`
- `finance_debts`
- `finance_recurring`

# LIFEOS X Architecture

## Platform Overview

LIFEOS X evolves the offline-first, Android-first, Huawei-compatible personal productivity system into a unified Personal Intelligence Operating System without breaking existing Room persistence, navigation routes, or privacy guarantees.

## 6-Layer Central Intelligence Architecture

1. **Personal Data Foundation (Layer 1)**
   - Unified local Room (`LifeosDatabase` v5) storage across Goals, Milestones, Tasks, Habits, Habit Logs, Focus Sessions, Finance (`finance_entries`, `finance_budgets`, `finance_savings`, `finance_debts`, `finance_recurring`), Wellbeing, Second Brain Notes, Execution Projects, Decisions, Career & Learning records, Knowledge Graph edges, and Execution Outcomes.
   - Zero GMS/Firebase dependency; operates standalone offline with optional user-configured Gemini, OpenAI-compatible HTTP, or local deterministic intelligence.

2. **5-Tier AI Memory Engine (Layer 2)**
   - `AiMemoryEngine` stores and recalls memories across five tiers: `SHORT_TERM`, `LONG_TERM`, `EPISODIC`, `SEMANTIC`, and `PREFERENCE`.
   - Includes automatic TTL expiration pruning (`expiresAt`), cosine-similarity deduplication & consolidation (`consolidateMemories` into `LONG_TERM` with confidence boost and provenance tracking via `consolidatedFromIds`), and inline user correction (`correctMemory`).

3. **Reasoning & Planning Engine (Layer 3)**
   - `ReasoningEngine` performs deterministic 4-phase analysis (`EVIDENCE`, `CONSTRAINT`, `SCENARIO_COMPARE`, `VERIFICATION`) respecting daily capacity, burnout risk (70% protective capacity cap), negative cash flow warnings, and autonomy guardrails.
   - Feeds structured `ReasoningTrace` directly into `CoachContextBuilder.buildWithIntelligence` and the Coach Reasoning drawer.

4. **15-Agent AI Workforce & Universal Tool Registry (Layer 4)**
   - `MultiAgentOrchestrator` coordinates 15 specialist agents led by `CHIEF_INTELLIGENCE`, alongside `STRATEGY`, `PRODUCTIVITY`, `FINANCE`, `CAREER`, `LEARNING`, `RESEARCH`, `KNOWLEDGE`, `HABIT`, `PROJECT_MANAGER`, `DECISION_ANALYST`, `SECURITY`, `AUTOMATION`, `SYSTEM_RELIABILITY`, and `ACCOUNTABILITY`.
   - Includes coroutine cooperative cancellation (`ensureActive`), transient tool retries, strict `AgentToolRegistry` scope enforcement, proposal validation (`CoachFormat.validateProposal`), and `UniversalToolRegistry` execution (`project.summary`, `security.posture`, `automation.status`, `finance.health`, plus core CRUD/query tools).

5. **Predictive, Twin, Career & Finance Intelligence Engines (Layer 5)**
   - `PredictiveEngine`: 10 statistical risk and trajectory domains (`PredictionDomain`), each reporting measured basis, uncertainty margin, `timePeriod`, and explicit `limitations`.
   - `DigitalTwinEngine`: Baseline vs. alternative sandbox with `simulateScenarioPack` producing Conservative, Expected, Ambitious, and User-Defined scenario comparisons, net monthly cash flow, debt payoff timeline, and sensitivity drivers.
   - `FinanceIntelligenceEngine`: Computes 0–100 financial health score, budget utilization, savings goal progress, debt payoff months, monthly recurring totals, 90-day net forecast, and statistical spending anomalies.
   - `CareerLearningEngine`: Evaluates skill gaps, career analytics, and career-goal alignment scoring.

6. **Outcome Learning & Telemetry Feedback Loop (Layer 6)**
   - `OutcomeLearningEngine` captures real execution outcomes (`ExecutionOutcomeEntity`) when tasks or workflows complete, computes adherence rates and time-delta calibration, detects fragile domains, and injects adaptation feedback back into Coach prompts and `ReasoningEngine`.
   - `SystemDiagnosticsUseCase` probes 12 health checks including `perf_telemetry` and surfaces read-only `SelfImprovementRecommendation` advisories from real latency, automation failure rate, and dirty sync backlog metrics.

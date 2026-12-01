# LIFEOS X Security, Privacy & Autonomy Control Plane

## 5-Level Autonomy Control Plane (`AutonomyPolicyEngine`)

Users govern all autonomous actions via `AutonomyState` (`L0..L4`) in Command Center and Automation Studio:
- **L0 · Observe Only**: Read-only diagnostics and manual coaching; zero autonomous writes.
- **L1 · Assist & Suggest** *(Default)*: Proposes structured cards and reminders for user review; never modifies records autonomously.
- **L2 · Bounded Safe Actions**: Permits automated daily briefings and safe task rescheduling within configured user caps.
- **L3 · Proactive Planning**: Permits proactive multi-agent planning suggestions and 2-minute habit fallback recovery.
- **L4 · Bounded Workflows**: Runs permitted low-risk workflows automatically within daily caps.

### Non-Bypassable Safety Invariants
1. **Emergency Stop (`emergencyStopped`)**: Immediately halts all non-read actions and synchronizes with `automationEmergencyDisabled`.
2. **Global Pause (`globalPaused`)**: Defers all background autonomous executions until resumed.
3. **Mandatory Confirmation Gates**: `FINANCIAL`, `SECURITY_OR_VAULT`, `DESTRUCTIVE`, and `GOAL_OR_MAJOR_CREATE` actions always require explicit user confirmation regardless of L0–L4 setting.

## Privacy & Device Revocation
- **Scoped Data & Tool Permissions**: Every tool call in `UniversalToolRegistry` and `MultiAgentOrchestrator` enforces both `IntelligencePrivacyConfig` module flags and `AgentPermissionConfig` authorized `DataScope` sets.
- **Local-Only Sensitive Memory**: `AiMemoryEntity` entries flagged `privacySensitive = true` are excluded from remote AI provider prompts.
- **Per-Adapter Device Revocation**: `DeviceIntegrationPrefs` enables users to revoke individual hardware/system adapters (`calendar`, `health_connect`, `speech`, `tts`, `usage_stats`, `notifications`, `bluetooth_audio`, `location_reminders`) directly inside `DeviceIntegrationsScreen`; revoked adapters skip Android OS queries and degrade cleanly to local fallbacks.
- **Encrypted Vault & Backup**: API keys remain in `EncryptedSharedPreferences`; backups support AES-GCM (`BackupCrypto`), and diagnostic exports pass through `LifeosReliability.redactSensitive(...)`.

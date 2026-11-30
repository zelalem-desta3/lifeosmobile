# LifeOS for Android

Native Android rewrite of **LifeOS** (`zelalem-desta3/lifeosmobile`) built with **Kotlin**, **Jetpack Compose**, **Material Design 3**, **Room**, and **EncryptedSharedPreferences**.

## Features

- **Today & Goals**: Daily focus view highlighting the highest-priority / overdue Next Best Action, Today's active habits strip, measurable outcome goals, 9-stage goal lifecycle tracking, milestones, evidence logs, check-ins, and automated overdue task rescheduling preview.
- **Planner**: Natural-language date parsing (`today`, `tomorrow`, `next week`, `15 May`, `YYYY-MM-DD`), task creation linked to goals, priority filtering, editing, and completion tracking.
- **Habits**: 21-, 42-, and 63-day habit journeys, streak tracking, minimum fallback actions, interactive 5-second start countdown, and 5-minute action rule timer.
- **Insights & Forecasts**: Weekly digest (wins, risks, stalled goal alerts, suggested actions), goal burn-up charts with trajectory forecasting, 14-week habit consistency heatmap, weekday breakdown, 8-week trend bars, peak completion hour smart reminder scheduling, and RFC 4180 CSV sharing (with formula-injection protection).
- **AI Coach & Settings**: On-device encrypted Gemini API key configuration, model selector, structured coaching reply cards (`NEXT ACTION`, `LIFEOS DATA`, `ASSUMPTION`, `ALTERNATIVES`, `QUESTION`, `ESTIMATED EFFORT`) with one-tap task capture, plus 4 theme modes (`Classic`, `Dark`, `Light`, `System`) and optional biometric App Lock.
- **Knowledge, Questionnaires & Workspaces**: Offline-bundled Book Library (`The Inner Edge` full condensed edition + 7 curated syntheses) with Newsreader serif reading view and progress tracking; Wisdom Toolkit (10 Advisors, Mental Models, 25 Cognitive Biases, Dark Tactics, Fear Setting, Burnout Dimensions, Schwartz Values, Four Horsemen & Shadow prompts); 22 conditional multi-section Questionnaires with draft autosave; and 34 structured Workspaces.
- **Focus, Future Simulator & Secure Vault**: Deep work focus timer (`15m`, `25m`, `50m`), 1–50 year compound Future Simulator with scenario comparison, and hardware-backed Secure Vault requiring biometric/device credential authentication.
- **Optional Companion Server**: Self-hosted endpoint configuration, connection test, sign-in/registration/MFA/OAuth deep-link callback (`lifeos://oauth`), plus JSON backup export/restore via Storage Access Framework.

## Tech Stack

- Kotlin + Jetpack Compose + Material 3 (`NavigationBar` / `NavigationRail`, `enableEdgeToEdge`)
- Type-safe Jetpack Navigation Compose (`kotlinx.serialization`)
- Room (`RecordEntity` & `MetaEntity`) + `EncryptedSharedPreferences` + Android `BiometricPrompt`
- Bundled assets in `app/src/main/assets/` (`books.json`, `templates.json`, `wisdom.json`, `workspaces.json`)

## Building

Open in Android Studio or build a debug APK with Gradle:

```bash
gradle :app:assembleDebug
```

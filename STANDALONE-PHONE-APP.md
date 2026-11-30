# LIFEOS mobile  -  standalone (no laptop, no server)

The phone app keeps all data in an on-device SQLite database. It needs no backend and no MongoDB.
Internet is used only for Gemini (coach, goal review, advisors).

## Get it on your phone (no laptop needed after the build)
EAS builds in Expo's cloud, so the phone never needs a laptop running a server.
1. Extract the ZIP and open a terminal in the extracted project folder.
2. Run `npm install`, then `npx expo start -c` to test in Expo Go.
3. For an installable APK, install EAS CLI with `npm i -g eas-cli`, sign in with `eas login`, then run `eas build -p android --profile preview`.
3. When the build finishes, open the link on your phone, download the APK and install it
   (allow "install unknown apps" for your browser when asked).
Local alternative: with Android SDK + JDK 17, `npx expo prebuild -p android` then `cd android && ./gradlew assembleRelease`.
For a quick try without a build: install Expo Go on the phone, run `pnpm --filter @lifeos/mobile start`, scan the QR (needs the computer once).

## First run
Settings -> paste your Gemini key (aistudio.google.com) once -> Save. It is saved in the phone's protected credential storage and never asked for again; it shows masked and locked until you tap "Change key". Keys saved by older builds are migrated from SQLite on first launch.

## What works offline
Goals, milestones, tasks, evidence, check-ins, recovery preview/apply, planner, habits, 33 questionnaires (autosave),
34 workspaces, wisdom reference, independent book library (The Inner Edge condensed to ~7%, 48 Laws of Power, How to Talk to Anyone, Atomic Habits, Rich Dad Poor Dad, Eat That Frog!, How to Win Friends and Influence People, The Four Agreements), White/Dark/Classic green/follow-phone themes, chapter progress, bookmarks and private reading notes, local reminders, backup/restore.
Offline coach questions are saved as "waiting to send" and sent with Retry when you are online.

## Sync to MongoDB Atlas (not built yet)
A phone cannot safely connect straight to Atlas (no supported mobile driver; credentials inside an app can be extracted).
Every record already stores `rev`, `dirty`, `deleted_at`, `synced_at`; `store.dirty()` and `store.markSynced()` are the outbox API.
Plan: deploy `apps/server` to a free host pointed at Atlas, add a `/sync` endpoint, and have the app push dirty rows when online.
Until then, use Settings -> Export backup.

## Verification status for this Library Upgrade candidate
| Check | Result |
|---|---|
| TypeScript/TSX syntax parse | 106 TypeScript/TSX files parsed; 0 syntax diagnostics |
| Book-data smoke checks | 8 books, unique IDs, 48 law entries, four agreements, four habit laws and 6.9% Inner Edge condensed edition checked with a local Node script |
| Gemini key-format smoke checks | Existing AIza and AQ. sample formats accepted; short and invalid-character samples rejected |
| Theme contrast calculation | Text, muted text, accent and status colors checked against all three palettes; calculated ratios exceed the configured test thresholds |
| Full Vitest suite | NOT RUN in this build environment; new RC10 unit tests added for Secure Vault validation and Future Simulator math |
| Full TypeScript typecheck | NOT RUN: React Native / Expo type dependencies are not installed |
| Expo Metro export / Android APK | NOT RUN: Expo dependencies are not installed |
| Real device, notifications, backup restore and live Gemini | NOT tested in this environment |
| Atlas two-way sync | Not implemented; backup/restore remains the current protection |

The checks above are limited to the named static and dependency-free smoke checks. They do not certify runtime behavior or a release build. Run `npm install`, `npm test`, `npm run typecheck`, and the EAS preview build in a network-enabled environment before distributing the APK.

## Not yet ported from the web app
Calendar view, analytics charts, file uploads, team/collaboration, and server-only features (auth, push, email).
Questionnaire templates can be viewed/answered but not yet created or edited on the phone.

## RC10 — Personal Operating System expansion

This release adds independent mobile workspaces accessible from More and the Command Center:

- Command Center: consolidated active goals, open/overdue tasks, projects, focus time, knowledge notes, and per-currency recorded cash-flow snapshots.
- AI Strategy Studio: locally saved strategy briefs (outcome, why, success measure, next action, obstacles, review date) with a shortcut to the existing AI Coach for critique.
- Finance Intelligence: local income/expense/transfer ledger with per-currency totals; it does not connect to banks or convert currencies.
- Second Brain: searchable local notes with source, tags, and application action.
- Skill Development: proficiency target, weekly practice target, evidence, and next practice task.
- Project Execution: project outcome, milestone, target date, blockers, and next action.
- Decision Intelligence: reuses the existing Decision Lab rather than creating a duplicate decision engine.
- Time & Focus: 15/25/50-minute in-app focus timer and locally saved session history. The timer is not guaranteed to run while the app is backgrounded or terminated.
- Life Balance: private self-reported energy, stress, sleep, movement, and reflection check-ins; not a medical assessment.
- Future Simulator: saved compound-growth scenarios with explicit fixed-rate/monthly-compounding assumptions and input validation; not a prediction or financial advice.
- Secure Vault: credentials are stored as protected values in iOS Keychain / Android Keystore-backed Expo SecureStore with authentication required. SQLite stores only titles and credential categories. Vault secrets are intentionally excluded from normal SQLite exports and do not sync. Device loss, uninstall, biometric-enrollment changes, or secure hardware reset can make entries unrecoverable; users should maintain an independent recovery plan.

### RC10 validation status

The changes are implemented in the RC9 source baseline and versioned as RC10 and include new unit tests for Secure Vault input limits and Future Simulator calculations. Full Expo/React Native typecheck, Vitest, Metro export, EAS/Android build, and physical-device security verification must be run after installing dependencies in the user's environment. Do not treat this archive as a production release until those checks pass.

- Gemini API credentials are now stored in OS-protected SecureStore rather than plaintext SQLite. On first RC10 launch, any key found in the previous RC SQLite metadata is migrated into SecureStore and the old metadata value is cleared.
